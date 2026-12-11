package sn.isep.marche.service;

import java.math.BigDecimal;
import java.util.List;
import sn.isep.marche.dao.BoutiqueDao;
import sn.isep.marche.dao.BoutiqueDaoJdbc;
import sn.isep.marche.dao.UtilisateurDao;
import sn.isep.marche.dao.UtilisateurDaoJdbc;
import sn.isep.marche.modele.Boutique;
import sn.isep.marche.modele.Enums.Role;
import sn.isep.marche.modele.Enums.StatutBoutique;
import sn.isep.marche.modele.MarcheException;
import sn.isep.marche.modele.MarcheException.DonneeInvalideException;
import sn.isep.marche.modele.MarcheException.IntrouvableException;
import sn.isep.marche.modele.Utilisateur;
import sn.isep.marche.util.Cache;
import sn.isep.marche.util.Journal;
import sn.isep.marche.util.Session;
import sn.isep.marche.util.Tx;

/** EF-02, EF-03, RG-01. */
public class BoutiqueService {
    private final BoutiqueDao boutiques = new BoutiqueDaoJdbc();
    private final UtilisateurDao utilisateurs = new UtilisateurDaoJdbc();

    /** EF-02 : demande d'ouverture ; la boutique est EN_ATTENTE jusqu'a validation par l'administrateur. */
    public Boutique demanderOuverture(String nom, String description, String coordonnees) {
        Utilisateur u = Session.exiger(Role.CLIENT);
        String n = Validation.texteObligatoire("nom", nom, 120);
        String coord = Validation.texteObligatoire("coordonnees", coordonnees, 200);
        Boutique b = Tx.transaction(c -> {
            if (boutiques.parVendeur(c, u.getId()).isPresent()) {
                throw new DonneeInvalideException("nom", "Vous avez deja une boutique.");
            }
            Boutique nouvelle = new Boutique();
            nouvelle.setVendeurId(u.getId());
            nouvelle.setNom(n);
            nouvelle.setDescription(description);
            nouvelle.setCoordonneesReversement(coord);
            boutiques.inserer(c, nouvelle);
            utilisateurs.changerRole(c, u.getId(), Role.VENDEUR);
            return nouvelle;
        });
        u.setRole(Role.VENDEUR); // la session reflete le nouveau role
        Journal.trace("BOUTIQUE", "Demande d'ouverture : " + n + " (vendeur " + u.getId() + ")");
        return b;
    }

    public Boutique maBoutique() {
        Utilisateur u = Session.exiger(Role.VENDEUR);
        return Tx.lecture(c -> boutiques.parVendeur(c, u.getId()))
            .orElseThrow(() -> new IntrouvableException("Aucune boutique associee a votre compte."));
    }

    public List<Boutique> lister(StatutBoutique statut) {
        Session.exiger(Role.ADMIN);
        return Tx.lecture(c -> statut == null ? boutiques.toutes(c) : boutiques.parStatut(c, statut));
    }

    /** EF-03 : validation (EN_ATTENTE -> VALIDEE). */
    public void valider(long boutiqueId) {
        Session.exiger(Role.ADMIN);
        Tx.transaction(c -> {
            Boutique b = charger(c, boutiqueId);
            if (b.getStatut() != StatutBoutique.EN_ATTENTE) {
                throw new MarcheException("Seule une boutique en attente peut etre validee.");
            }
            boutiques.majStatut(c, boutiqueId, StatutBoutique.VALIDEE);
            return null;
        });
    }

    /** EF-03 + RG-01 : la suspension desactive toutes les offres de la boutique. */
    public int suspendre(long boutiqueId) {
        Session.exiger(Role.ADMIN);
        int offres = Tx.transaction(c -> {
            Boutique b = charger(c, boutiqueId);
            if (b.getStatut() != StatutBoutique.VALIDEE) {
                throw new MarcheException("Seule une boutique validee peut etre suspendue.");
            }
            boutiques.majStatut(c, boutiqueId, StatutBoutique.SUSPENDUE);
            return boutiques.desactiverOffres(c, boutiqueId);
        });
        Cache.global().vider();
        return offres;
    }

    /** EF-03 : reactivation. Les offres restent inactives : le vendeur les reactive lui-meme. */
    public void reactiver(long boutiqueId) {
        Session.exiger(Role.ADMIN);
        Tx.transaction(c -> {
            Boutique b = charger(c, boutiqueId);
            if (b.getStatut() != StatutBoutique.SUSPENDUE) {
                throw new MarcheException("Seule une boutique suspendue peut etre reactivee.");
            }
            boutiques.majStatut(c, boutiqueId, StatutBoutique.VALIDEE);
            return null;
        });
    }

    /** EF-17 / RG-08 : taux de commission propre a un vendeur (null pour le retirer). */
    public void definirTauxVendeur(long boutiqueId, BigDecimal taux) {
        Session.exiger(Role.ADMIN);
        verifierTaux(taux);
        Tx.transaction(c -> { boutiques.majTaux(c, boutiqueId, taux); return null; });
    }

    static void verifierTaux(BigDecimal taux) {
        if (taux != null && (taux.signum() < 0 || taux.compareTo(BigDecimal.ONE) > 0)) {
            throw new DonneeInvalideException("taux", "Le taux doit etre compris entre 0 et 1 (ex. 0,10 pour 10 %).");
        }
    }

    private Boutique charger(java.sql.Connection c, long id) throws java.sql.SQLException {
        return boutiques.parId(c, id).orElseThrow(() -> new IntrouvableException("Boutique introuvable."));
    }
}
