package sn.isep.marche.service;

import java.util.List;
import sn.isep.marche.dao.AvisDao;
import sn.isep.marche.dao.AvisDaoJdbc;
import sn.isep.marche.dao.BoutiqueDao;
import sn.isep.marche.dao.BoutiqueDaoJdbc;
import sn.isep.marche.dao.CommandeDao;
import sn.isep.marche.dao.CommandeDaoJdbc;
import sn.isep.marche.dao.ExpeditionDao;
import sn.isep.marche.dao.ExpeditionDaoJdbc;
import sn.isep.marche.dao.OffreDao;
import sn.isep.marche.dao.OffreDaoJdbc;
import sn.isep.marche.modele.Boutique;
import sn.isep.marche.modele.Commande;
import sn.isep.marche.modele.Enums.Role;
import sn.isep.marche.modele.Enums.StatutSousCommande;
import sn.isep.marche.modele.Enums.TypeEvenement;
import sn.isep.marche.modele.MarcheException;
import sn.isep.marche.modele.MarcheException.AccesRefuseException;
import sn.isep.marche.modele.MarcheException.DonneeInvalideException;
import sn.isep.marche.modele.MarcheException.IntrouvableException;
import sn.isep.marche.modele.Records.Avis;
import sn.isep.marche.modele.Records.EvenementSuivi;
import sn.isep.marche.modele.Records.Expedition;
import sn.isep.marche.modele.SousCommande;
import sn.isep.marche.modele.Utilisateur;
import sn.isep.marche.util.Cache;
import sn.isep.marche.util.Journal;
import sn.isep.marche.util.Session;
import sn.isep.marche.util.Tx;

/** Module G : EF-25 a EF-28 ; RG-12, RG-13, RG-14. */
public class LivraisonService {
    private final CommandeDao commandes = new CommandeDaoJdbc();
    private final ExpeditionDao expeditions = new ExpeditionDaoJdbc();
    private final BoutiqueDao boutiques = new BoutiqueDaoJdbc();
    private final OffreDao offres = new OffreDaoJdbc();
    private final AvisDao avis = new AvisDaoJdbc();
    private final Transporteur transporteur;

    public LivraisonService(Transporteur transporteur) { this.transporteur = transporteur; }

    /**
     * EF-25 : le vendeur cree l'expedition de sa sous-commande (EN_PREPARATION -> EXPEDIEE, RG-13).
     * Transporteur et numero de suivi par defaut : ceux du transporteur simule.
     */
    public Expedition creerExpedition(long sousCommandeId, String nomTransporteur, String numeroSuivi) {
        Utilisateur u = Session.exiger(Role.VENDEUR);
        String nom = (nomTransporteur == null || nomTransporteur.isBlank()) ? transporteur.nom() : nomTransporteur.trim();
        String numero = (numeroSuivi == null || numeroSuivi.isBlank()) ? transporteur.genererNumeroSuivi() : numeroSuivi.trim();
        Expedition exp = Tx.transaction(c -> {
            Boutique b = boutiques.parVendeur(c, u.getId()).orElseThrow(() -> new IntrouvableException("Aucune boutique."));
            SousCommande sc = commandes.sousCommandeParId(c, sousCommandeId)
                .orElseThrow(() -> new IntrouvableException("Sous-commande introuvable."));
            if (!sc.getBoutiqueId().equals(b.getId())) {
                throw new AccesRefuseException("Cette sous-commande n'appartient pas a votre boutique.");
            }
            sc.changerStatut(StatutSousCommande.EXPEDIEE);                       // RG-13
            commandes.majStatutSousCommande(c, sousCommandeId, StatutSousCommande.EXPEDIEE);
            long id = expeditions.inserer(c, sousCommandeId, nom, numero);
            expeditions.ajouterEvenement(c, id, TypeEvenement.PREPAREE);
            expeditions.ajouterEvenement(c, id, TypeEvenement.EXPEDIEE);
            return new Expedition(id, sousCommandeId, nom, numero);
        });
        Journal.trace("SMS", "Colis " + exp.numeroSuivi() + " expedie (sous-commande " + sousCommandeId + ")");
        return exp;
    }

    /**
     * EF-26 : fait avancer le suivi d'un cran, comme le ferait le transporteur (simule).
     * A la livraison : sous-commande LIVREE, puis RG-12 (commande LIVREE si toutes le sont).
     */
    public TypeEvenement avancerSuivi(long sousCommandeId) {
        Session.exiger(Role.VENDEUR, Role.ADMIN);
        TypeEvenement nouveau = Tx.transaction(c -> {
            Expedition exp = expeditions.parSousCommande(c, sousCommandeId)
                .orElseThrow(() -> new MarcheException("Aucune expedition pour cette sous-commande."));
            List<EvenementSuivi> evts = expeditions.evenements(c, exp.id());
            TypeEvenement dernier = evts.isEmpty() ? null : evts.get(evts.size() - 1).type();
            TypeEvenement suivant = transporteur.evenementSuivant(dernier)
                .orElseThrow(() -> new MarcheException("Le parcours du colis est termine."));
            expeditions.ajouterEvenement(c, exp.id(), suivant);
            if (suivant == TypeEvenement.LIVREE) {
                SousCommande sc = commandes.sousCommandeParId(c, sousCommandeId).orElseThrow();
                sc.changerStatut(StatutSousCommande.LIVREE);                     // RG-13
                commandes.majStatutSousCommande(c, sousCommandeId, StatutSousCommande.LIVREE);
                Commande cm = commandes.parIdPourMiseAJour(c, sc.getCommandeId()).orElseThrow();
                cm.recalculerStatut();                                           // RG-12
                commandes.majStatut(c, cm.getId(), cm.getStatut());
            }
            return suivant;
        });
        Journal.trace("SMS", "Suivi sous-commande " + sousCommandeId + " : " + nouveau);
        return nouveau;
    }

    /** EF-27 : historique de suivi d'un colis, visible par son client, le vendeur concerne ou l'admin. */
    public List<EvenementSuivi> suivi(long sousCommandeId) {
        Utilisateur u = Session.exiger(Role.CLIENT, Role.VENDEUR, Role.ADMIN);
        return Tx.lecture(c -> {
            SousCommande sc = commandes.sousCommandeParId(c, sousCommandeId)
                .orElseThrow(() -> new IntrouvableException("Sous-commande introuvable."));
            if (u.getRole() != Role.ADMIN) {
                Commande cm = commandes.parId(c, sc.getCommandeId()).orElseThrow();
                boolean client = cm.getClientId().equals(u.getId());
                boolean vendeur = boutiques.parVendeur(c, u.getId()).map(b -> b.getId().equals(sc.getBoutiqueId())).orElse(false);
                if (!client && !vendeur) throw new AccesRefuseException("Ce colis ne vous concerne pas.");
            }
            Expedition exp = expeditions.parSousCommande(c, sousCommandeId).orElse(null);
            return exp == null ? List.<EvenementSuivi>of() : expeditions.evenements(c, exp.id());
        });
    }

    /** EF-27 : tous les colis du client (une requete). Colonnes : exp, sous-cmd, boutique, transporteur, suivi, dernier evt. */
    public List<Object[]> mesColis() {
        Utilisateur u = Session.exiger(Role.CLIENT, Role.VENDEUR);
        return Tx.lecture(c -> expeditions.colisDuClient(c, u.getId()));
    }

    /** EF-28, RG-14 : avis uniquement sur une ligne livree au client, une seule fois par ligne. */
    public void donnerAvis(long ligneCommandeId, int note, String commentaire) {
        Utilisateur u = Session.exiger(Role.CLIENT, Role.VENDEUR);
        if (note < 1 || note > 5) throw new DonneeInvalideException("note", "La note doit etre comprise entre 1 et 5.");
        if (commentaire != null && commentaire.length() > 2000) {
            throw new DonneeInvalideException("commentaire", "Maximum 2000 caracteres.");
        }
        Long offreId = Tx.transaction(c -> {
            long offre = commandes.offreDeLigneLivree(c, ligneCommandeId, u.getId())
                .orElseThrow(() -> new MarcheException("Vous ne pouvez noter qu'un article qui vous a ete livre."));
            if (avis.existePourLigne(c, ligneCommandeId)) {
                throw new MarcheException("Vous avez deja donne votre avis sur cet article.");
            }
            avis.inserer(c, new Avis(null, ligneCommandeId, u.getId(), offre, note, commentaire));
            offres.majNoteMoyenne(c, offre);
            return offre;
        });
        Cache.global().invaliderPrefixe("fiche:");
        Cache.global().invaliderPrefixe("facettes:");
        Journal.trace("AVIS", "Avis " + note + "/5 sur l'offre " + offreId);
    }
}
