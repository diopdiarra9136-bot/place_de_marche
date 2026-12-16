package sn.isep.marche.service;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;
import sn.isep.marche.dao.BoutiqueDao;
import sn.isep.marche.dao.BoutiqueDaoJdbc;
import sn.isep.marche.dao.CommandeDao;
import sn.isep.marche.dao.CommandeDaoJdbc;
import sn.isep.marche.dao.DocumentDao;
import sn.isep.marche.dao.DocumentDaoJdbc;
import sn.isep.marche.dao.ExpeditionDao;
import sn.isep.marche.dao.ExpeditionDaoJdbc;
import sn.isep.marche.dao.UtilisateurDao;
import sn.isep.marche.dao.UtilisateurDaoJdbc;
import sn.isep.marche.modele.Boutique;
import sn.isep.marche.modele.Commande;
import sn.isep.marche.modele.Document;
import sn.isep.marche.modele.Document.Type;
import sn.isep.marche.modele.Enums.Role;
import sn.isep.marche.modele.Enums.StatutCommande;
import sn.isep.marche.modele.Enums.StatutSousCommande;
import sn.isep.marche.modele.LigneCommande;
import sn.isep.marche.modele.MarcheException;
import sn.isep.marche.modele.MarcheException.AccesRefuseException;
import sn.isep.marche.modele.MarcheException.DonneeInvalideException;
import sn.isep.marche.modele.MarcheException.IntrouvableException;
import sn.isep.marche.modele.Records.Adresse;
import sn.isep.marche.modele.Records.Expedition;
import sn.isep.marche.modele.Records.Releve;
import sn.isep.marche.modele.SousCommande;
import sn.isep.marche.modele.Utilisateur;
import sn.isep.marche.util.Formats;
import sn.isep.marche.util.Session;
import sn.isep.marche.util.Tx;

/** EF-32, EF-33 : construit les donnees des documents commerciaux (la mise en page est dans la couche ui). */
public class DocumentService {
    private final CommandeDao commandes = new CommandeDaoJdbc();
    private final BoutiqueDao boutiques = new BoutiqueDaoJdbc();
    private final UtilisateurDao utilisateurs = new UtilisateurDaoJdbc();
    private final ExpeditionDao expeditions = new ExpeditionDaoJdbc();
    private final DocumentDao documents = new DocumentDaoJdbc();

    /** Facture client d'une commande payee (le client proprietaire, ou l'administrateur). */
    public Document facture(long commandeId) {
        Utilisateur u = Session.exiger(Role.CLIENT, Role.VENDEUR, Role.ADMIN);
        return Tx.lecture(c -> {
            Commande cm = commandes.parId(c, commandeId).orElseThrow(() -> new IntrouvableException("Commande introuvable."));
            if (u.getRole() != Role.ADMIN && !cm.getClientId().equals(u.getId())) {
                throw new AccesRefuseException("Cette commande ne vous appartient pas.");
            }
            if (cm.getStatut() != StatutCommande.PAYEE && cm.getStatut() != StatutCommande.LIVREE) {
                throw new MarcheException("Pas de facture : la commande n'est pas payee.");
            }
            Utilisateur client = utilisateurs.parId(c, cm.getClientId()).orElseThrow();
            List<String> infos = new ArrayList<>();
            infos.add("Client : " + client.getNom() + " - " + client.getEmail());
            documents.adresse(c, cm.getAdresseId()).ifPresent(a -> infos.add("Livraison : " + a));
            infos.add("Commande n° " + cm.getId() + " du " + Formats.date(cm.getDateCreation()));
            List<String[]> lignes = new ArrayList<>();
            for (SousCommande sc : cm.getSousCommandes()) {
                for (LigneCommande l : sc.getLignes()) {
                    lignes.add(new String[] {sc.getNomBoutique(), l.getLibelle(), String.valueOf(l.getQuantite()),
                        Formats.montant(l.getPrixUnitaire()), Formats.montant(l.sousTotal())});
                }
            }
            List<String[]> totaux = new ArrayList<>();
            totaux.add(new String[] {"Nombre d'articles", String.valueOf(lignes.stream().mapToInt(l -> Integer.parseInt(l[2])).sum())});
            totaux.add(new String[] {"TOTAL PAYE", Formats.montant(cm.calculerTotal())});
            return new Document(Type.FACTURE, String.format("FAC-%06d", cm.getId()), LocalDateTime.now(), infos,
                List.of("Vendeur", "Article", "Qte", "Prix unitaire", "Sous-total"), lignes, totaux);
        });
    }

    /** Bon de preparation d'une sous-commande de la boutique du vendeur connecte. */
    public Document bonPreparation(long sousCommandeId) {
        Utilisateur u = Session.exiger(Role.VENDEUR);
        return Tx.lecture(c -> {
            Boutique b = boutiques.parVendeur(c, u.getId()).orElseThrow(() -> new IntrouvableException("Aucune boutique."));
            SousCommande sc = sousCommandeDe(c, sousCommandeId, b);
            if (sc.getStatut() == StatutSousCommande.EN_ATTENTE || sc.getStatut() == StatutSousCommande.ANNULEE) {
                throw new MarcheException("Pas de bon de preparation : la sous-commande n'est pas payee.");
            }
            List<String> infos = List.of("Boutique : " + b.getNom(),
                "Commande n° " + sc.getCommandeId() + " - sous-commande n° " + sc.getId(),
                "Statut : " + sc.getStatut());
            List<String[]> lignes = new ArrayList<>();
            int pieces = 0;
            for (LigneCommande l : sc.getLignes()) {
                lignes.add(new String[] {l.getLibelle(), String.valueOf(l.getQuantite()), "[   ]"});
                pieces += l.getQuantite();
            }
            return new Document(Type.BON_PREPARATION, String.format("BP-%06d", sc.getId()), LocalDateTime.now(), infos,
                List.of("Article", "Qte", "Prepare"), lignes,
                java.util.Collections.singletonList(new String[] {"Total pieces a preparer", String.valueOf(pieces)}));
        });
    }

    /** Etiquette d'expedition : disponible une fois l'expedition creee. */
    public Document etiquette(long sousCommandeId) {
        Utilisateur u = Session.exiger(Role.VENDEUR);
        return Tx.lecture(c -> {
            Boutique b = boutiques.parVendeur(c, u.getId()).orElseThrow(() -> new IntrouvableException("Aucune boutique."));
            SousCommande sc = sousCommandeDe(c, sousCommandeId, b);
            Expedition exp = expeditions.parSousCommande(c, sousCommandeId)
                .orElseThrow(() -> new MarcheException("Creez d'abord l'expedition (bouton Expedier)."));
            Commande cm = commandes.parId(c, sc.getCommandeId()).orElseThrow();
            Utilisateur client = utilisateurs.parId(c, cm.getClientId()).orElseThrow();
            Adresse adresse = documents.adresse(c, cm.getAdresseId()).orElseThrow(() -> new IntrouvableException("Adresse introuvable."));
            int pieces = sc.getLignes().stream().mapToInt(LigneCommande::getQuantite).sum();
            List<String> infos = List.of(
                "EXPEDITEUR : " + b.getNom(),
                "DESTINATAIRE : " + client.getNom() + (client.getTelephone() == null ? "" : " - " + client.getTelephone()),
                adresse.rue() + ", " + adresse.ville(),
                "TRANSPORTEUR : " + exp.transporteur(),
                "N° DE SUIVI : " + exp.numeroSuivi(),
                "Colis : " + pieces + " article(s) - sous-commande n° " + sc.getId());
            return new Document(Type.ETIQUETTE, exp.numeroSuivi(), LocalDateTime.now(), infos, List.of(), List.of(), List.of());
        });
    }

    /** Releve du vendeur connecte sur [debut ; fin] : une ligne par sous-commande, totaux brut / commissions / net. */
    public Document releve(LocalDate debut, LocalDate fin) {
        Utilisateur u = Session.exiger(Role.VENDEUR);
        if (debut == null || fin == null) throw new DonneeInvalideException("periode", "Indiquez la periode du releve.");
        if (fin.isBefore(debut)) throw new DonneeInvalideException("periode", "La date de fin precede la date de debut.");
        return Tx.lecture(c -> {
            Boutique b = boutiques.parVendeur(c, u.getId()).orElseThrow(() -> new IntrouvableException("Aucune boutique."));
            LocalDateTime d = debut.atStartOfDay();
            LocalDateTime f = fin.plusDays(1).atStartOfDay();
            List<String[]> lignes = new ArrayList<>();
            for (Object[] r : documents.lignesReleve(c, b.getId(), d, f)) {
                lignes.add(new String[] {Formats.date((LocalDateTime) r[0]), String.valueOf(r[1]), String.valueOf(r[2]),
                    Formats.montant((BigDecimal) r[3]), Formats.montant((BigDecimal) r[4]), Formats.montant((BigDecimal) r[5])});
            }
            Releve t = commandes.releve(c, b.getId(), d, f);
            List<String> infos = List.of("Boutique : " + b.getNom(),
                "Periode : du " + debut.format(java.time.format.DateTimeFormatter.ofPattern("dd/MM/yyyy"))
                    + " au " + fin.format(java.time.format.DateTimeFormatter.ofPattern("dd/MM/yyyy")),
                "Coordonnees de reversement : " + b.getCoordonneesReversement());
            return new Document(Type.RELEVE, String.format("REL-%03d-%s", b.getId(), debut.format(java.time.format.DateTimeFormatter.BASIC_ISO_DATE)),
                LocalDateTime.now(), infos, List.of("Date", "Commande", "Sous-cmd", "Brut", "Commission", "Net"), lignes,
                List.of(new String[] {"Chiffre d'affaires brut", Formats.montant(t.brut())},
                    new String[] {"Commissions de la plateforme", Formats.montant(t.commissions())},
                    new String[] {"NET A REVERSER", Formats.montant(t.net())}));
        });
    }

    private SousCommande sousCommandeDe(java.sql.Connection c, long id, Boutique b) throws java.sql.SQLException {
        SousCommande sc = commandes.sousCommandeParId(c, id).orElseThrow(() -> new IntrouvableException("Sous-commande introuvable."));
        if (!sc.getBoutiqueId().equals(b.getId())) {
            throw new AccesRefuseException("Cette sous-commande n'appartient pas a votre boutique.");
        }
        return sc;
    }
}
