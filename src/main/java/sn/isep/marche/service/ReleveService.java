package sn.isep.marche.service;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;
import sn.isep.marche.dao.BoutiqueDao;
import sn.isep.marche.dao.BoutiqueDaoJdbc;
import sn.isep.marche.dao.CommandeDao;
import sn.isep.marche.dao.CommandeDaoJdbc;
import sn.isep.marche.dao.OffreDao;
import sn.isep.marche.dao.OffreDaoJdbc;
import sn.isep.marche.modele.Boutique;
import sn.isep.marche.modele.Enums.Role;
import sn.isep.marche.modele.Enums.StatutBoutique;
import sn.isep.marche.modele.MarcheException.DonneeInvalideException;
import sn.isep.marche.modele.MarcheException.IntrouvableException;
import sn.isep.marche.modele.Records.Releve;
import sn.isep.marche.modele.Utilisateur;
import sn.isep.marche.util.Session;
import sn.isep.marche.util.Tx;

/** EF-23 (releve vendeur) et EF-31 (tableaux de bord). */
public class ReleveService {
    public record TableauVendeur(long sousCommandesATraiter, int offresSousSeuil, BigDecimal chiffreAffairesMois) {}
    public record TableauAdmin(int boutiquesAValider, BigDecimal commissionsPercues) {}

    private final CommandeDao commandes = new CommandeDaoJdbc();
    private final BoutiqueDao boutiques = new BoutiqueDaoJdbc();
    private final OffreDao offres = new OffreDaoJdbc();

    /** EF-23 : CA brut, commissions et net a reverser sur [debut ; fin] (bornes incluses, jours). */
    public Releve releve(LocalDate debut, LocalDate fin) {
        Utilisateur u = Session.exiger(Role.VENDEUR);
        if (debut == null || fin == null) throw new DonneeInvalideException("periode", "Indiquez la periode du releve.");
        if (fin.isBefore(debut)) throw new DonneeInvalideException("periode", "La date de fin precede la date de debut.");
        return Tx.lecture(c -> {
            Boutique b = boutiques.parVendeur(c, u.getId()).orElseThrow(() -> new IntrouvableException("Aucune boutique."));
            return commandes.releve(c, b.getId(), debut.atStartOfDay(), fin.plusDays(1).atStartOfDay());
        });
    }

    /** EF-31 : tableau de bord vendeur. */
    public TableauVendeur tableauVendeur() {
        Utilisateur u = Session.exiger(Role.VENDEUR);
        LocalDate debutMois = LocalDate.now().withDayOfMonth(1);
        return Tx.lecture(c -> {
            Boutique b = boutiques.parVendeur(c, u.getId()).orElseThrow(() -> new IntrouvableException("Aucune boutique."));
            long aTraiter = commandes.compterSousCommandesATraiter(c, b.getId());
            int sousSeuil = offres.sousSeuil(c, b.getId()).size();
            Releve mois = commandes.releve(c, b.getId(), debutMois.atStartOfDay(), LocalDateTime.now().plusDays(1));
            return new TableauVendeur(aTraiter, sousSeuil, mois.brut());
        });
    }

    /** EF-31 : tableau de bord administrateur. */
    public TableauAdmin tableauAdmin() {
        Session.exiger(Role.ADMIN);
        return Tx.lecture(c -> new TableauAdmin(boutiques.parStatut(c, StatutBoutique.EN_ATTENTE).size(),
            commandes.commissionsPercues(c)));
    }
}
