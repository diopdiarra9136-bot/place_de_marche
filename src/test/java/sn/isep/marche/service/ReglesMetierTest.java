package sn.isep.marche.service;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.math.BigDecimal;
import java.util.List;
import org.junit.jupiter.api.Test;
import sn.isep.marche.modele.Categorie;
import sn.isep.marche.modele.Commande;
import sn.isep.marche.modele.Enums.StatutCommande;
import sn.isep.marche.modele.Enums.StatutSousCommande;
import sn.isep.marche.modele.LigneCommande;
import sn.isep.marche.modele.MarcheException.DonneeInvalideException;
import sn.isep.marche.modele.MarcheException.StockInsuffisantException;
import sn.isep.marche.modele.MarcheException.TransitionInterditeException;
import sn.isep.marche.modele.Offre;
import sn.isep.marche.modele.SousCommande;
import sn.isep.marche.util.MotDePasse;

/** Tests des regles de gestion qui ne demandent pas de base de donnees. */
class ReglesMetierTest {

    private static Offre offre(int physique, int reserve) {
        Offre o = new Offre();
        o.setId(1L);
        o.setStockPhysique(physique);
        o.setStockReserve(reserve);
        return o;
    }

    // ---- RG-03 : stock ----

    @Test void stockDisponibleEstPhysiqueMoinsReserve() {
        assertEquals(7, offre(10, 3).stockDisponible());
    }

    @Test void reserverAugmenteLeReserveSansToucherAuPhysique() {
        Offre o = offre(10, 3);
        o.reserver(4);
        assertEquals(7, o.getStockReserve());
        assertEquals(10, o.getStockPhysique());
        assertEquals(3, o.stockDisponible());
    }

    @Test void reserverAuDelaDuDisponibleEstRefuse() {
        Offre o = offre(5, 4);
        assertThrows(StockInsuffisantException.class, () -> o.reserver(2));
        assertEquals(4, o.getStockReserve());   // aucun effet de bord
    }

    @Test void reserverLaDerniereUniteReussitPuisLaSuivanteEchoue() {
        Offre o = offre(1, 0);
        o.reserver(1);
        assertEquals(0, o.stockDisponible());
        assertThrows(StockInsuffisantException.class, () -> o.reserver(1));
    }

    @Test void decrementerAuPaiementRetireDuReserveEtDuPhysique() {
        Offre o = offre(10, 4);
        o.decrementer(4);
        assertEquals(0, o.getStockReserve());
        assertEquals(6, o.getStockPhysique());
    }

    @Test void libererRemetLeReserve() {
        Offre o = offre(10, 4);
        o.liberer(3);
        assertEquals(1, o.getStockReserve());
        assertThrows(IllegalArgumentException.class, () -> o.liberer(5));
    }

    // ---- RG-08 / RG-09 : commissions ----

    @Test void tauxDuVendeurPrimeSurCategorieEtDefaut() {
        BigDecimal t = CalculCommission.tauxApplicable(new BigDecimal("0.05"), new BigDecimal("0.08"), new BigDecimal("0.10"));
        assertEquals(new BigDecimal("0.05"), t);
    }

    @Test void tauxDeLaCategorieSinonDefaut() {
        assertEquals(new BigDecimal("0.08"),
            CalculCommission.tauxApplicable(null, new BigDecimal("0.08"), new BigDecimal("0.10")));
        assertEquals(new BigDecimal("0.10"),
            CalculCommission.tauxApplicable(null, null, new BigDecimal("0.10")));
    }

    @Test void commissionEtNetSontArrondisAuCentime() {
        // 3 x 1 999,99 = 5 999,97 ; 7 % -> 419,9979 -> 420,00 ; net = 5 579,97
        BigDecimal prix = new BigDecimal("1999.99");
        BigDecimal taux = new BigDecimal("0.07");
        assertEquals(new BigDecimal("420.00"), CalculCommission.commission(prix, 3, taux));
        assertEquals(new BigDecimal("5579.97"), CalculCommission.net(prix, 3, taux));
    }

    @Test void commissionPlusNetEgaleToujoursLeSousTotal() {
        BigDecimal prix = new BigDecimal("1234.56");
        for (int q = 1; q <= 20; q++) {
            LigneCommande l = new LigneCommande(1L, q, prix);
            l.calculerCommission(new BigDecimal("0.0875"));
            assertEquals(0, l.sousTotal().compareTo(l.getCommission().add(l.getMontantNet())), "quantite " + q);
        }
    }

    @Test void tauxDeLaCategorieParenteEstHerite() {
        List<Categorie> cats = List.of(
            new Categorie(2L, "Electronique", null, new BigDecimal("0.08")),
            new Categorie(6L, "Telephones", 2L, null));
        assertEquals(new BigDecimal("0.08"), CommandeService.tauxCategorie(cats, 6L));
        assertEquals(null, CommandeService.tauxCategorie(cats, 99L));
    }

    // ---- RG-13 : machine a etats des sous-commandes ----

    @Test void parcoursNominalDeLaSousCommande() {
        SousCommande sc = new SousCommande();
        sc.changerStatut(StatutSousCommande.PAYEE);
        sc.changerStatut(StatutSousCommande.EN_PREPARATION);
        sc.changerStatut(StatutSousCommande.EXPEDIEE);
        sc.changerStatut(StatutSousCommande.LIVREE);
        assertEquals(StatutSousCommande.LIVREE, sc.getStatut());
    }

    @Test void uneTransitionQuiSauteUneEtapeEstRefusee() {
        SousCommande sc = new SousCommande();
        sc.changerStatut(StatutSousCommande.PAYEE);
        assertThrows(TransitionInterditeException.class, () -> sc.changerStatut(StatutSousCommande.EXPEDIEE));
        assertEquals(StatutSousCommande.PAYEE, sc.getStatut());
    }

    @Test void onNeRevientPasEnArriere() {
        SousCommande sc = new SousCommande();
        sc.setStatut(StatutSousCommande.EXPEDIEE);
        assertThrows(TransitionInterditeException.class, () -> sc.changerStatut(StatutSousCommande.EN_PREPARATION));
    }

    @Test void uneSousCommandeExpedieeNePeutPlusEtreAnnulee() {
        assertFalse(StatutSousCommande.EXPEDIEE.peutPasserA(StatutSousCommande.ANNULEE));
        assertTrue(StatutSousCommande.PAYEE.peutPasserA(StatutSousCommande.ANNULEE));
    }

    // ---- RG-11 / RG-12 ----

    private static Commande commandeAvec(StatutCommande statut, StatutSousCommande... statutsSc) {
        Commande c = new Commande();
        c.setStatut(statut);
        for (StatutSousCommande s : statutsSc) { SousCommande sc = new SousCommande(); sc.setStatut(s); c.getSousCommandes().add(sc); }
        return c;
    }

    @Test void commandeAnnulableTantQuAucuneSousCommandeNEstExpediee() {
        assertTrue(commandeAvec(StatutCommande.PAYEE, StatutSousCommande.PAYEE, StatutSousCommande.EN_PREPARATION).annulable());
        assertFalse(commandeAvec(StatutCommande.PAYEE, StatutSousCommande.PAYEE, StatutSousCommande.EXPEDIEE).annulable());
        assertFalse(commandeAvec(StatutCommande.ANNULEE, StatutSousCommande.ANNULEE).annulable());
    }

    @Test void commandeLivreeSeulementQuandToutesLesSousCommandesLeSont() {
        Commande c = commandeAvec(StatutCommande.PAYEE, StatutSousCommande.LIVREE, StatutSousCommande.EXPEDIEE);
        c.recalculerStatut();
        assertNotEquals(StatutCommande.LIVREE, c.getStatut());
        c.getSousCommandes().get(1).setStatut(StatutSousCommande.LIVREE);
        c.recalculerStatut();
        assertEquals(StatutCommande.LIVREE, c.getStatut());
    }

    @Test void totalDeLaCommandeEstLaSommeDesSousTotaux() {
        Commande c = new Commande();
        SousCommande a = new SousCommande();
        a.getLignes().add(new LigneCommande(1L, 2, new BigDecimal("1000.00")));
        SousCommande b = new SousCommande();
        b.getLignes().add(new LigneCommande(2L, 1, new BigDecimal("500.50")));
        c.getSousCommandes().add(a);
        c.getSousCommandes().add(b);
        assertEquals(new BigDecimal("2500.50"), c.calculerTotal());
    }

    // ---- RG-15 : mots de passe ----

    @Test void leMotDePasseEstHacheAvecUnSelDifferentACHaqueFois() {
        String h1 = MotDePasse.hacher("secret123");
        String h2 = MotDePasse.hacher("secret123");
        assertNotEquals(h1, h2);
        assertFalse(h1.contains("secret123"));
        assertTrue(MotDePasse.verifier("secret123", h1));
        assertTrue(MotDePasse.verifier("secret123", h2));
        assertFalse(MotDePasse.verifier("autre-mdp", h1));
        assertFalse(MotDePasse.verifier("secret123", "format-invalide"));
    }

    // ---- Validation des entrees ----

    @Test void validationEmailEtMotDePasse() {
        assertEquals("a@b.sn", Validation.email("  A@B.sn "));
        assertThrows(DonneeInvalideException.class, () -> Validation.email("pas-un-email"));
        assertThrows(DonneeInvalideException.class, () -> Validation.motDePasse("court"));
        assertThrows(DonneeInvalideException.class, () -> Validation.telephone("abc"));
        assertThrows(DonneeInvalideException.class, () -> Validation.texteObligatoire("nom", "  ", 10));
    }

    @Test void passerelleSimuleeAccepteOuRefuseSelonLeMoyen() {
        PasserelleSimulee p = new PasserelleSimulee();
        assertEquals(sn.isep.marche.modele.Enums.StatutPaiement.REUSSI,
            p.debiter("CMD-1", new BigDecimal("1000"), "4242424242424242").statut());
        assertEquals(sn.isep.marche.modele.Enums.StatutPaiement.ECHEC,
            p.debiter("CMD-2", new BigDecimal("1000"), PasserelleSimulee.CARTE_REFUSEE).statut());
    }
}
