package sn.isep.marche.service;

import java.math.BigDecimal;
import java.sql.Connection;
import java.sql.SQLException;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import sn.isep.marche.dao.BoutiqueDao;
import sn.isep.marche.dao.BoutiqueDaoJdbc;
import sn.isep.marche.dao.CommandeDao;
import sn.isep.marche.dao.CommandeDaoJdbc;
import sn.isep.marche.dao.OffreDao;
import sn.isep.marche.dao.OffreDaoJdbc;
import sn.isep.marche.dao.PaiementDao;
import sn.isep.marche.dao.PaiementDaoJdbc;
import sn.isep.marche.dao.PanierDao;
import sn.isep.marche.dao.PanierDaoJdbc;
import sn.isep.marche.dao.ProduitDao;
import sn.isep.marche.dao.ProduitDaoJdbc;
import sn.isep.marche.modele.Boutique;
import sn.isep.marche.modele.Categorie;
import sn.isep.marche.modele.Commande;
import sn.isep.marche.modele.Enums.Role;
import sn.isep.marche.modele.Enums.StatutBoutique;
import sn.isep.marche.modele.Enums.StatutCommande;
import sn.isep.marche.modele.Enums.StatutPaiement;
import sn.isep.marche.modele.Enums.StatutSousCommande;
import sn.isep.marche.modele.Enums.TypeMouvement;
import sn.isep.marche.modele.LigneCommande;
import sn.isep.marche.modele.MarcheException;
import sn.isep.marche.modele.MarcheException.AccesRefuseException;
import sn.isep.marche.modele.MarcheException.ConflitConcurrenceException;
import sn.isep.marche.modele.MarcheException.DonneeInvalideException;
import sn.isep.marche.modele.MarcheException.IntrouvableException;
import sn.isep.marche.modele.MarcheException.TransitionInterditeException;
import sn.isep.marche.modele.Offre;
import sn.isep.marche.modele.Records.LignePanier;
import sn.isep.marche.modele.Records.Paiement;
import sn.isep.marche.modele.SousCommande;
import sn.isep.marche.modele.Utilisateur;
import sn.isep.marche.util.Cache;
import sn.isep.marche.util.Config;
import sn.isep.marche.util.Journal;
import sn.isep.marche.util.Session;
import sn.isep.marche.util.Tx;

/**
 * Module E : EF-17 a EF-19 ; RG-03 a RG-07, RG-11 a RG-13.
 * Toute modification du stock se fait sous verrou pessimiste (SELECT ... FOR UPDATE) ET avec la
 * colonne version (UPDATE ... WHERE version = ?) : deux clients ne peuvent pas obtenir la derniere unite.
 */
public class CommandeService {
    private final CommandeDao commandes = new CommandeDaoJdbc();
    private final OffreDao offres = new OffreDaoJdbc();
    private final PanierDao paniers = new PanierDaoJdbc();
    private final BoutiqueDao boutiques = new BoutiqueDaoJdbc();
    private final ProduitDao produits = new ProduitDaoJdbc();
    private final PaiementDao paiements = new PaiementDaoJdbc();
    private final CatalogueService catalogue = new CatalogueService();
    private final PasserellePaiement passerelle;

    public CommandeService(PasserellePaiement passerelle) { this.passerelle = passerelle; }

    // ------------------------------------------------------------------
    // EF-17 : creation de la commande a partir du panier
    // ------------------------------------------------------------------

    /**
     * Valide le panier : reserve le stock (RG-03, RG-07), fige les prix (RG-05), decoupe en
     * sous-commandes par vendeur (EF-17) et calcule les commissions (RG-08, RG-09). Tout ou rien.
     */
    public Commande validerPanier(Long adresseId) {
        Utilisateur u = Session.exiger(Role.CLIENT, Role.VENDEUR);
        if (adresseId == null) throw new DonneeInvalideException("adresse", "Choisissez une adresse de livraison.");
        List<Categorie> cats = catalogue.categories();
        BigDecimal tauxDefaut = Config.getDecimal("commission.defaut", "0.10");
        List<Offre> modifiees = new ArrayList<>();

        Commande cmd = Tx.transaction(c -> {
            verifierAdresse(c, adresseId, u.getId());
            long panierId = paniers.panierDuClient(c, u.getId());
            List<LignePanier> lignes = new ArrayList<>(paniers.lignes(c, panierId));
            if (lignes.isEmpty()) throw new MarcheException("Votre panier est vide.");
            lignes.sort(Comparator.comparing(LignePanier::offreId));   // ordre de verrouillage stable : pas d'interblocage

            Commande nouvelle = new Commande();
            nouvelle.setClientId(u.getId());
            nouvelle.setAdresseId(adresseId);
            Map<Long, SousCommande> parBoutique = new LinkedHashMap<>();
            Map<Long, Boutique> cacheBoutiques = new LinkedHashMap<>();

            for (LignePanier lp : lignes) {
                Offre o = offres.parIdPourMiseAJour(c, lp.offreId())          // RG-07 : verrou pessimiste
                    .orElseThrow(() -> new IntrouvableException("Offre introuvable."));
                Boutique b = cacheBoutiques.get(o.getBoutiqueId());
                if (b == null) {
                    b = boutiques.parId(c, o.getBoutiqueId()).orElseThrow();
                    cacheBoutiques.put(b.getId(), b);
                }
                if (!o.isActive() || b.getStatut() != StatutBoutique.VALIDEE) {
                    throw new MarcheException("\"" + o.getNomProduit() + "\" n'est plus disponible a la vente.");
                }
                o.reserver(lp.quantite());                                   // RG-03 : jamais negatif
                if (!offres.majStockOptimiste(c, o)) {                       // RG-07 : controle de version
                    throw new ConflitConcurrenceException("Le stock de \"" + o.getNomProduit()
                        + "\" vient d'etre modifie, veuillez reessayer.");
                }
                offres.journaliser(c, o.getId(), TypeMouvement.RESERVATION, lp.quantite());
                modifiees.add(o);

                LigneCommande l = new LigneCommande(o.getId(), lp.quantite(), o.getPrix()); // RG-05 : prix fige
                l.setLibelle(o.getNomProduit());
                Long categorieId = produits.parId(c, o.getProduitId()).orElseThrow().getCategorieId();
                l.calculerCommission(CalculCommission.tauxApplicable(                        // RG-08, RG-09
                    b.getTauxCommission(), tauxCategorie(cats, categorieId), tauxDefaut));

                SousCommande sc = parBoutique.computeIfAbsent(o.getBoutiqueId(), id -> {
                    SousCommande s = new SousCommande();
                    s.setBoutiqueId(id);
                    return s;
                });
                sc.getLignes().add(l);
            }
            nouvelle.getSousCommandes().addAll(parBoutique.values());
            nouvelle.calculerTotal();
            commandes.inserer(c, nouvelle);
            paniers.vider(c, panierId);
            return nouvelle;
        });
        modifiees.forEach(CatalogueService::alerterSiSousSeuil);
        Cache.global().invaliderPrefixe("facettes:");
        Journal.trace("EMAIL", "Confirmation de commande " + cmd.getId() + " envoyee a " + u.getEmail());
        return cmd;
    }

    /** RG-08 : taux de la categorie ou, a defaut, de la categorie parente la plus proche. */
    static BigDecimal tauxCategorie(List<Categorie> cats, Long categorieId) {
        Long courant = categorieId;
        int garde = 0;
        while (courant != null && garde++ < 20) {
            Categorie trouvee = null;
            for (Categorie c : cats) if (c.getId().equals(courant)) { trouvee = c; break; }
            if (trouvee == null) return null;
            if (trouvee.getTauxCommission() != null) return trouvee.getTauxCommission();
            courant = trouvee.getParentId();
        }
        return null;
    }

    private void verifierAdresse(Connection c, long adresseId, long clientId) throws SQLException {
        try (var ps = c.prepareStatement("SELECT 1 FROM adresse WHERE id = ? AND client_id = ?")) {
            ps.setLong(1, adresseId);
            ps.setLong(2, clientId);
            try (var rs = ps.executeQuery()) {
                if (!rs.next()) throw new DonneeInvalideException("adresse", "Adresse de livraison invalide.");
            }
        }
    }

    // ------------------------------------------------------------------
    // EF-19, EF-24, RG-11 : annulation
    // ------------------------------------------------------------------

    /**
     * Annule une commande tant qu'aucune sous-commande n'est expediee (RG-11). Si elle etait payee,
     * le stock est remis et un remboursement total est declenche (EF-24).
     */
    public Commande annuler(long commandeId) {
        Utilisateur u = Session.exiger(Role.CLIENT, Role.VENDEUR, Role.ADMIN);
        Commande res = Tx.transaction(c -> {
            Commande cm = commandes.parIdPourMiseAJour(c, commandeId)
                .orElseThrow(() -> new IntrouvableException("Commande introuvable."));
            if (u.getRole() != Role.ADMIN && !cm.getClientId().equals(u.getId())) {
                throw new AccesRefuseException("Cette commande ne vous appartient pas.");
            }
            if (!cm.annulable()) {                                           // RG-11
                throw new TransitionInterditeException(
                    "Annulation impossible : la commande est deja expediee, livree ou terminee.");
            }
            boolean payee = cm.getStatut() == StatutCommande.PAYEE;
            remettreStock(c, cm, payee);
            if (payee) rembourser(c, cm);
            commandes.majStatutSousCommandesDeCommande(c, commandeId, StatutSousCommande.ANNULEE);
            commandes.majStatut(c, commandeId, StatutCommande.ANNULEE);
            cm.setStatut(StatutCommande.ANNULEE);
            return cm;
        });
        Cache.global().invaliderPrefixe("facettes:");
        Journal.trace("EMAIL", "Annulation de la commande " + commandeId + " notifiee");
        return res;
    }

    /** Remboursement total : la passerelle est appelee dans la transaction, un echec annule tout. */
    private void rembourser(Connection c, Commande cm) throws SQLException {
        for (Paiement p : paiements.parCommande(c, cm.getId())) {
            if (p.statut() == StatutPaiement.REUSSI) {
                passerelle.rembourser(p.transactionId());
                paiements.majStatut(c, p.transactionId(), StatutPaiement.REMBOURSE);
            }
        }
    }

    /** Libere la reservation (commande impayee) ou remet les unites en stock (commande payee). */
    private void remettreStock(Connection c, Commande cm, boolean payee) throws SQLException {
        List<LigneCommande> lignes = new ArrayList<>();
        cm.getSousCommandes().forEach(sc -> lignes.addAll(sc.getLignes()));
        lignes.sort(Comparator.comparing(LigneCommande::getOffreId));
        for (LigneCommande l : lignes) {
            Offre o = offres.parIdPourMiseAJour(c, l.getOffreId()).orElseThrow();
            if (payee) {
                o.setStockPhysique(o.getStockPhysique() + l.getQuantite());
                offres.journaliser(c, o.getId(), TypeMouvement.ENTREE, l.getQuantite());
            } else {
                o.liberer(l.getQuantite());
                offres.journaliser(c, o.getId(), TypeMouvement.LIBERATION, l.getQuantite());
            }
            if (!offres.majStockOptimiste(c, o)) throw new ConflitConcurrenceException("Conflit de stock, reessayez.");
        }
    }

    // ------------------------------------------------------------------
    // RG-06 : expiration des commandes non payees
    // ------------------------------------------------------------------

    /** A appeler periodiquement (Timer de l'application). Renvoie le nombre de commandes expirees. */
    public int expirerCommandesImpayees() {
        LocalDateTime limite = LocalDateTime.now().minusMinutes(Config.getInt("commande.expiration.minutes", 15));
        List<Long> ids = Tx.lecture(c -> commandes.expirees(c, limite));
        int total = 0;
        for (long id : ids) {
            total += Tx.transaction(c -> {
                Commande cm = commandes.parIdPourMiseAJour(c, id).orElse(null);
                if (cm == null || cm.getStatut() != StatutCommande.EN_ATTENTE) return 0;   // payee entre-temps
                remettreStock(c, cm, false);
                commandes.majStatutSousCommandesDeCommande(c, id, StatutSousCommande.ANNULEE);
                commandes.majStatut(c, id, StatutCommande.EXPIREE);
                return 1;
            });
        }
        if (total > 0) Cache.global().invaliderPrefixe("facettes:");
        return total;
    }

    // ------------------------------------------------------------------
    // EF-18 : consultation
    // ------------------------------------------------------------------

    public List<Commande> mesCommandes(int page, int taille) {
        Utilisateur u = Session.exiger(Role.CLIENT, Role.VENDEUR);
        return Tx.lecture(c -> commandes.parClient(c, u.getId(), page, taille));
    }

    public Commande detail(long commandeId) {
        Utilisateur u = Session.exiger(Role.CLIENT, Role.VENDEUR, Role.ADMIN);
        Commande cm = Tx.lecture(c -> commandes.parId(c, commandeId))
            .orElseThrow(() -> new IntrouvableException("Commande introuvable."));
        if (u.getRole() != Role.ADMIN && !cm.getClientId().equals(u.getId())) {
            throw new AccesRefuseException("Cette commande ne vous appartient pas.");
        }
        return cm;
    }

    /** RG-15 : le vendeur ne voit que les sous-commandes de sa boutique. */
    public List<SousCommande> sousCommandesVendeur(StatutSousCommande filtre, int page, int taille) {
        Utilisateur u = Session.exiger(Role.VENDEUR);
        return Tx.lecture(c -> {
            Boutique b = boutiques.parVendeur(c, u.getId()).orElseThrow(() -> new IntrouvableException("Aucune boutique."));
            return commandes.sousCommandesDeBoutique(c, b.getId(), filtre, page, taille);
        });
    }

    /** RG-13 : PAYEE -> EN_PREPARATION, par le vendeur proprietaire. */
    public void preparer(long sousCommandeId) {
        Utilisateur u = Session.exiger(Role.VENDEUR);
        Tx.transaction(c -> {
            Boutique b = boutiques.parVendeur(c, u.getId()).orElseThrow(() -> new IntrouvableException("Aucune boutique."));
            SousCommande sc = commandes.sousCommandeParId(c, sousCommandeId)
                .orElseThrow(() -> new IntrouvableException("Sous-commande introuvable."));
            if (!sc.getBoutiqueId().equals(b.getId())) {
                throw new AccesRefuseException("Cette sous-commande n'appartient pas a votre boutique.");
            }
            sc.changerStatut(StatutSousCommande.EN_PREPARATION);          // leve TransitionInterditeException sinon
            commandes.majStatutSousCommande(c, sousCommandeId, sc.getStatut());
            return null;
        });
    }
}
