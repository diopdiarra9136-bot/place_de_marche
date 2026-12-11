package sn.isep.marche.service;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.junit.jupiter.api.Assumptions.assumeTrue;

import java.math.BigDecimal;
import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicInteger;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import sn.isep.marche.modele.Commande;
import sn.isep.marche.modele.Enums.Role;
import sn.isep.marche.modele.Enums.StatutCommande;
import sn.isep.marche.modele.MarcheException;
import sn.isep.marche.modele.Utilisateur;
import sn.isep.marche.util.Cache;
import sn.isep.marche.util.ConnectionPool;
import sn.isep.marche.util.Session;

/**
 * Scenarios de bout en bout sur MySQL. Prerequis : schema.sql + data.sql appliques sur la base
 * "place_de_marche" et compte MySQL de config.properties. Si la base est injoignable, ces tests sont ignores.
 * Le jeu de donnees est reconstruit avant chaque test (tables videes puis remplies).
 */
class ScenariosBaseTest {
    private static boolean baseDisponible;
    private static final PasserelleSimulee PASSERELLE = new PasserelleSimulee();
    private static final CommandeService COMMANDES = new CommandeService(PASSERELLE);
    private static final PanierService PANIER = new PanierService();

    private long offreId;
    private long adresseId;
    private final long[] clients = new long[20];

    @BeforeAll
    static void connexion() {
        try (Connection c = ConnectionPool.getInstance().emprunter()) {
            baseDisponible = c.isValid(2);
        } catch (Exception e) {
            baseDisponible = false;
        }
    }

    @AfterAll
    static void fermer() { if (baseDisponible) ConnectionPool.getInstance().fermerTout(); }

    @BeforeEach
    void jeuDeDonnees() throws SQLException {
        assumeTrue(baseDisponible, "MySQL indisponible : scenarios ignores");
        Cache.global().vider();
        Session.fermer();
        try (Connection c = ConnectionPool.getInstance().emprunter()) {
            try (var st = c.createStatement()) {
                st.execute("SET FOREIGN_KEY_CHECKS = 0");
                for (String t : new String[] {"avis", "evenement_suivi", "expedition", "paiement", "ligne_commande",
                    "sous_commande", "commande", "ligne_panier", "panier", "mouvement_stock", "offre",
                    "produit_attribut", "produit", "categorie", "adresse", "boutique", "utilisateur"}) {
                    st.execute("TRUNCATE TABLE " + t);
                }
                st.execute("SET FOREIGN_KEY_CHECKS = 1");
                st.execute("INSERT INTO categorie (id, nom) VALUES (1, 'Test')");
                st.execute("INSERT INTO produit (id, nom, description, marque, categorie_id) VALUES (1, 'Article rare', 'unique', 'M', 1)");
                st.execute("INSERT INTO utilisateur (id, nom, email, mot_de_passe_hash, telephone, role) VALUES "
                    + "(100, 'Vendeur', 'v@t.sn', 'x', '+221770000001', 'VENDEUR')");
                st.execute("INSERT INTO boutique (id, vendeur_id, nom, coordonnees_reversement, statut) VALUES (1, 100, 'B1', 'w', 'VALIDEE')");
                st.execute("INSERT INTO offre (id, produit_id, boutique_id, etat, prix, stock_physique, seuil_alerte) "
                    + "VALUES (1, 1, 1, 'NEUF', 1000.00, 1, 0)");
                for (int i = 0; i < clients.length; i++) {
                    clients[i] = 200 + i;
                    st.execute("INSERT INTO utilisateur (id, nom, email, mot_de_passe_hash, telephone, role) VALUES ("
                        + clients[i] + ", 'C" + i + "', 'c" + i + "@t.sn', 'x', '+22177000" + (1000 + i) + "', 'CLIENT')");
                    st.execute("INSERT INTO adresse (id, client_id, libelle, rue, ville, par_defaut) VALUES ("
                        + (300 + i) + ", " + clients[i] + ", 'D', 'Rue', 'Dakar', TRUE)");
                }
            }
        }
        offreId = 1;
        adresseId = 300;
    }

    private static Utilisateur client(long id) {
        Utilisateur u = new Utilisateur();
        u.setId(id);
        u.setRole(Role.CLIENT);
        u.setEmail("c@t.sn");
        return u;
    }

    private void seConnecter(int indexClient) {
        Session.ouvrir(client(clients[indexClient]));
    }

    private int stock(String colonne) throws SQLException {
        try (Connection c = ConnectionPool.getInstance().emprunter();
             PreparedStatement ps = c.prepareStatement("SELECT " + colonne + " FROM offre WHERE id = 1");
             ResultSet rs = ps.executeQuery()) {
            rs.next();
            return rs.getInt(1);
        }
    }

    // ---- Parcours complet : panier -> commande (le paiement vient au jalon 3) ----

    @Test void parcoursPanierEtCommande() throws SQLException {
        try (Connection c = ConnectionPool.getInstance().emprunter(); var st = c.createStatement()) {
            st.execute("UPDATE offre SET stock_physique = 5 WHERE id = 1");
        }
        seConnecter(0);
        PANIER.ajouter(offreId, 2);
        Commande cmd = COMMANDES.validerPanier(adresseId);
        assertEquals(StatutCommande.EN_ATTENTE, cmd.getStatut());
        assertEquals(new BigDecimal("2000.00"), cmd.getTotal());
        assertEquals(2, stock("stock_reserve"));
        assertEquals(5, stock("stock_physique"));
        assertTrue(PANIER.contenu().isEmpty(), "le panier est vide apres validation");
    }

    // ---- RG-07 : deux clients, une seule unite ----

    @Test void deuxClientsSimultanesUneSeuleUnite() throws Exception {
        int n = clients.length;
        for (int i = 0; i < n; i++) {                          // chaque client a l'offre dans son panier
            seConnecter(i);
            PANIER.ajouter(offreId, 1);
        }
        ExecutorService pool = Executors.newFixedThreadPool(n);
        CountDownLatch depart = new CountDownLatch(1);
        AtomicInteger reussites = new AtomicInteger();
        AtomicInteger refus = new AtomicInteger();
        for (int i = 0; i < n; i++) {
            final int idx = i;
            pool.submit(() -> {
                Session.ouvrirPourThread(client(clients[idx]));
                try {
                    depart.await();
                    COMMANDES.validerPanier(adresseId + idx);
                    reussites.incrementAndGet();
                } catch (MarcheException e) {
                    refus.incrementAndGet();
                } catch (InterruptedException e) {
                    Thread.currentThread().interrupt();
                } finally {
                    Session.fermerPourThread();
                }
            });
        }
        depart.countDown();
        pool.shutdown();
        assertTrue(pool.awaitTermination(30, TimeUnit.SECONDS));
        assertEquals(1, reussites.get(), "une seule commande doit obtenir la derniere unite");
        assertEquals(n - 1, refus.get());
        assertEquals(1, stock("stock_reserve"));
        assertTrue(stock("stock_reserve") <= stock("stock_physique"), "jamais de survente");
    }

    // ---- RG-06 / RG-11 : expiration et annulation ----

    @Test void commandeImpayeeExpireEtLibereLeStock() throws SQLException {
        seConnecter(0);
        PANIER.ajouter(offreId, 1);
        Commande cmd = COMMANDES.validerPanier(adresseId);
        try (Connection c = ConnectionPool.getInstance().emprunter(); PreparedStatement ps = c.prepareStatement(
                "UPDATE commande SET date_creation = DATE_SUB(NOW(), INTERVAL 1 HOUR) WHERE id = ?")) {
            ps.setLong(1, cmd.getId());
            ps.executeUpdate();
        }
        assertEquals(1, COMMANDES.expirerCommandesImpayees());
        assertEquals(0, stock("stock_reserve"));
        assertEquals(StatutCommande.EXPIREE, COMMANDES.detail(cmd.getId()).getStatut());
    }

    @Test void annulationDUneCommandeNonPayeeLibereLeStock() throws SQLException {
        seConnecter(0);
        PANIER.ajouter(offreId, 1);
        Commande cmd = COMMANDES.validerPanier(adresseId);
        assertEquals(1, stock("stock_reserve"));

        COMMANDES.annuler(cmd.getId());
        assertEquals(0, stock("stock_reserve"), "la reservation est liberee");
        assertEquals(1, stock("stock_physique"));
        assertEquals(StatutCommande.ANNULEE, COMMANDES.detail(cmd.getId()).getStatut());
    }

    // ---- RG-04 : panier ----

    @Test void leVisiteurOuUnAutreRoleNePeutPasCommander() {
        Session.fermer();
        assertThrows(sn.isep.marche.modele.MarcheException.AccesRefuseException.class, () -> PANIER.ajouter(offreId, 1));
    }

    @Test void onNePeutPasMettreAuPanierPlusQueLeStockDisponible() {
        seConnecter(0);
        assertThrows(sn.isep.marche.modele.MarcheException.StockInsuffisantException.class, () -> PANIER.ajouter(offreId, 2));
    }
}
