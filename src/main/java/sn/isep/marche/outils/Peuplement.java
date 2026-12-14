package sn.isep.marche.outils;

import java.math.BigDecimal;
import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.Statement;
import java.sql.Timestamp;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Random;
import sn.isep.marche.util.ConnectionPool;
import sn.isep.marche.util.MotDePasse;

/**
 * Programme de peuplement pour la campagne de charge : 50 vendeurs, 20 000 produits, 50 000 offres,
 * 10 000 commandes (+ 200 clients avec adresse), insertion par executeBatch().
 * Les identifiants sont attribues explicitement pour eviter une lecture des cles generees par ligne.
 * Usage : mvn exec:java -Dexec.mainClass=sn.isep.marche.outils.Peuplement
 */
public final class Peuplement {
    static final int VENDEURS = 50;
    static final int CLIENTS = 200;
    static final int PRODUITS = 20_000;
    static final int OFFRES = 50_000;
    static final int COMMANDES = 10_000;
    private static final int LOT = 2_000;

    private static final String[] MARQUES = {"TechOne", "Atelier Dakar", "Cuir Teranga", "Poterie Thies", "SahelWear",
        "Baobab", "Teranga Home", "NomadTech", "Kora", "Sunu"};
    private static final String[] MOTS = {"phone", "boubou", "sandale", "vase", "sac", "montre", "casque", "robe",
        "chaise", "lampe", "tapis", "bracelet", "ordinateur", "tablette", "chemise", "ceinture", "theiere", "enceinte"};
    private static final String[] COULEURS = {"rouge", "bleu", "vert", "noir", "blanc", "jaune", "marron"};
    private static final String[] TAILLES = {"S", "M", "L", "XL", "40", "42", "44"};

    private Peuplement() {}

    public static void main(String[] args) throws Exception {
        long debut = System.nanoTime();
        Random alea = new Random(42);
        String hash = MotDePasse.hacher("motdepasse123");   // un seul hash : PBKDF2 est volontairement lent
        try (Connection c = ConnectionPool.getInstance().emprunter()) {
            c.setAutoCommit(false);
            viderTables(c);
            insererCategories(c);
            insererUtilisateurs(c, hash);
            insererProduits(c, alea);
            insererOffres(c, alea);
            insererCommandes(c, alea);
            c.commit();
        }
        System.out.printf("Peuplement termine en %.1f s%n", (System.nanoTime() - debut) / 1e9);
        ConnectionPool.getInstance().fermerTout();
    }

    private static void viderTables(Connection c) throws Exception {
        try (Statement st = c.createStatement()) {
            st.execute("SET FOREIGN_KEY_CHECKS = 0");
            for (String t : new String[] {"avis", "evenement_suivi", "expedition", "paiement", "ligne_commande",
                "sous_commande", "commande", "ligne_panier", "panier", "mouvement_stock", "offre", "produit_attribut",
                "produit", "categorie", "adresse", "boutique", "utilisateur"}) {
                st.execute("TRUNCATE TABLE " + t);
            }
            st.execute("SET FOREIGN_KEY_CHECKS = 1");
        }
    }

    private static void insererCategories(Connection c) throws Exception {
        try (PreparedStatement ps = c.prepareStatement("INSERT INTO categorie (id, nom, parent_id, taux_commission) VALUES (?,?,?,?)")) {
            Object[][] cats = {{1, "Mode", null, null}, {2, "Electronique", null, "0.0800"}, {3, "Maison", null, null},
                {4, "Vetements", 1, null}, {5, "Chaussures", 1, null}, {6, "Telephones", 2, "0.0600"},
                {7, "Decoration", 3, null}, {8, "Accessoires", 1, null}, {9, "Audio", 2, null}, {10, "Cuisine", 3, null}};
            for (Object[] k : cats) {
                ps.setInt(1, (Integer) k[0]);
                ps.setString(2, (String) k[1]);
                if (k[2] == null) ps.setNull(3, java.sql.Types.BIGINT); else ps.setInt(3, (Integer) k[2]);
                ps.setBigDecimal(4, k[3] == null ? null : new BigDecimal((String) k[3]));
                ps.addBatch();
            }
            ps.executeBatch();
        }
    }

    private static void insererUtilisateurs(Connection c, String hash) throws Exception {
        try (PreparedStatement u = c.prepareStatement(
                 "INSERT INTO utilisateur (id, nom, email, mot_de_passe_hash, telephone, role) VALUES (?,?,?,?,?,?)");
             PreparedStatement b = c.prepareStatement(
                 "INSERT INTO boutique (id, vendeur_id, nom, description, coordonnees_reversement, statut) VALUES (?,?,?,?,?,'VALIDEE')");
             PreparedStatement a = c.prepareStatement(
                 "INSERT INTO adresse (client_id, libelle, rue, ville, par_defaut) VALUES (?, 'Domicile', 'Rue 1', 'Dakar', TRUE)")) {
            u.setLong(1, 1); u.setString(2, "Administrateur"); u.setString(3, "admin@marche.sn"); u.setString(4, hash);
            u.setString(5, "+221770000000"); u.setString(6, "ADMIN"); u.addBatch();
            for (int v = 1; v <= VENDEURS; v++) {
                long id = 1 + v;
                u.setLong(1, id); u.setString(2, "Vendeur " + v); u.setString(3, "vendeur" + v + "@marche.sn"); u.setString(4, hash);
                u.setString(5, "+22177" + String.format("%07d", v)); u.setString(6, "VENDEUR"); u.addBatch();
                b.setLong(1, v); b.setLong(2, id); b.setString(3, "Boutique " + v); b.setString(4, "Boutique de test " + v);
                b.setString(5, "Wave " + v); b.addBatch();
            }
            for (int k = 1; k <= CLIENTS; k++) {
                long id = 1 + VENDEURS + k;
                u.setLong(1, id); u.setString(2, "Client " + k); u.setString(3, "client" + k + "@marche.sn"); u.setString(4, hash);
                u.setString(5, "+22178" + String.format("%07d", k)); u.setString(6, "CLIENT"); u.addBatch();
                a.setLong(1, id); a.addBatch();
            }
            u.executeBatch(); b.executeBatch(); a.executeBatch();
        }
    }

    private static void insererProduits(Connection c, Random alea) throws Exception {
        try (PreparedStatement p = c.prepareStatement(
                 "INSERT INTO produit (id, nom, description, marque, categorie_id) VALUES (?,?,?,?,?)");
             PreparedStatement a = c.prepareStatement("INSERT INTO produit_attribut (produit_id, cle, valeur) VALUES (?,?,?)")) {
            for (int i = 1; i <= PRODUITS; i++) {
                String mot = MOTS[alea.nextInt(MOTS.length)];
                String mot2 = MOTS[alea.nextInt(MOTS.length)];
                p.setInt(1, i);
                p.setString(2, mot + " modele " + i);
                p.setString(3, "Article " + mot + " et " + mot2 + " de qualite, reference " + i);
                p.setString(4, MARQUES[alea.nextInt(MARQUES.length)]);
                p.setInt(5, 1 + alea.nextInt(10));
                p.addBatch();
                a.setInt(1, i); a.setString(2, "couleur"); a.setString(3, COULEURS[alea.nextInt(COULEURS.length)]); a.addBatch();
                a.setInt(1, i); a.setString(2, "taille"); a.setString(3, TAILLES[alea.nextInt(TAILLES.length)]); a.addBatch();
                if (i % LOT == 0) { p.executeBatch(); a.executeBatch(); }
            }
            p.executeBatch(); a.executeBatch();
        }
    }

    private static void insererOffres(Connection c, Random alea) throws Exception {
        try (PreparedStatement o = c.prepareStatement(
                "INSERT INTO offre (id, produit_id, boutique_id, etat, prix, stock_physique, stock_reserve, seuil_alerte, active, note_moyenne) "
                + "VALUES (?,?,?,?,?,?,0,5,TRUE,?)")) {
            for (int k = 0; k < OFFRES; k++) {
                int produit = (k % PRODUITS) + 1;
                int boutique = ((produit + (k / PRODUITS) * 17) % VENDEURS) + 1;   // distinct pour un meme produit
                o.setInt(1, k + 1);
                o.setInt(2, produit);
                o.setInt(3, boutique);
                o.setString(4, (k / PRODUITS) == 0 ? "NEUF" : (alea.nextBoolean() ? "NEUF" : "OCCASION"));
                o.setBigDecimal(5, BigDecimal.valueOf(500 + alea.nextInt(300_000)));
                o.setInt(6, 100 + alea.nextInt(900));
                o.setBigDecimal(7, BigDecimal.valueOf(alea.nextInt(51) / 10.0));
                o.addBatch();
                if ((k + 1) % LOT == 0) o.executeBatch();
            }
            o.executeBatch();
        }
        // RG-02 : un doublon (produit, boutique, etat) leverait une erreur d'unicite ; la formule ci-dessus l'evite
        // pour les 3 passes par produit (17 et 34 sont premiers avec 50 sauf diviseurs communs : verifie par la contrainte).
    }

    private static void insererCommandes(Connection c, Random alea) throws Exception {
        Map<Integer, Integer> boutiqueDeOffre = new HashMap<>();
        long idSc = 1, idLigne = 1;
        try (PreparedStatement cm = c.prepareStatement(
                 "INSERT INTO commande (id, client_id, adresse_id, statut, date_creation, total) VALUES (?,?,?,?,?,?)");
             PreparedStatement sc = c.prepareStatement(
                 "INSERT INTO sous_commande (id, commande_id, boutique_id, statut) VALUES (?,?,?,?)");
             PreparedStatement lc = c.prepareStatement(
                 "INSERT INTO ligne_commande (id, sous_commande_id, offre_id, quantite, prix_unitaire, taux_commission, commission, montant_net) "
                 + "VALUES (?,?,?,?,?,?,?,?)")) {
            String[] statutsCmd = {"PAYEE", "PAYEE", "LIVREE", "LIVREE", "ANNULEE"};
            String[] statutsSc = {"PAYEE", "PAYEE", "LIVREE", "LIVREE", "ANNULEE"};
            for (int i = 1; i <= COMMANDES; i++) {
                int client = 1 + VENDEURS + 1 + alea.nextInt(CLIENTS);
                int pos = alea.nextInt(statutsCmd.length);
                LocalDateTime date = LocalDateTime.now().minusDays(alea.nextInt(120)).minusMinutes(alea.nextInt(1440));
                List<int[]> lignes = new ArrayList<>();           // {offre, quantite}
                int nb = 1 + alea.nextInt(3);
                for (int j = 0; j < nb; j++) lignes.add(new int[] {1 + alea.nextInt(OFFRES), 1 + alea.nextInt(3)});
                Map<Integer, List<int[]>> parBoutique = new HashMap<>();
                BigDecimal total = BigDecimal.ZERO;
                Map<Integer, BigDecimal> prix = new HashMap<>();
                for (int[] l : lignes) {
                    int boutique = boutiqueDeOffre.computeIfAbsent(l[0], o -> boutiqueDe(o));
                    parBoutique.computeIfAbsent(boutique, b -> new ArrayList<>()).add(l);
                    BigDecimal p = prix.computeIfAbsent(l[0], o -> BigDecimal.valueOf(500 + (o * 37L) % 300_000));
                    total = total.add(p.multiply(BigDecimal.valueOf(l[1])));
                }
                cm.setInt(1, i); cm.setInt(2, client); cm.setNull(3, java.sql.Types.BIGINT); cm.setString(4, statutsCmd[pos]);
                cm.setTimestamp(5, Timestamp.valueOf(date)); cm.setBigDecimal(6, total); cm.addBatch();
                for (Map.Entry<Integer, List<int[]>> e : parBoutique.entrySet()) {
                    sc.setLong(1, idSc); sc.setInt(2, i); sc.setInt(3, e.getKey()); sc.setString(4, statutsSc[pos]); sc.addBatch();
                    for (int[] l : e.getValue()) {
                        BigDecimal p = prix.get(l[0]);
                        BigDecimal sous = p.multiply(BigDecimal.valueOf(l[1]));
                        BigDecimal com = sous.multiply(new BigDecimal("0.10")).setScale(2, java.math.RoundingMode.HALF_UP);
                        lc.setLong(1, idLigne++); lc.setLong(2, idSc); lc.setInt(3, l[0]); lc.setInt(4, l[1]);
                        lc.setBigDecimal(5, p); lc.setBigDecimal(6, new BigDecimal("0.1000")); lc.setBigDecimal(7, com);
                        lc.setBigDecimal(8, sous.subtract(com)); lc.addBatch();
                    }
                    idSc++;
                }
                if (i % 500 == 0) { cm.executeBatch(); sc.executeBatch(); lc.executeBatch(); }
            }
            cm.executeBatch(); sc.executeBatch(); lc.executeBatch();
        }
    }

    /** Reproduit la formule d'affectation des boutiques de insererOffres (offre k+1 -> boutique). */
    private static int boutiqueDe(int idOffre) {
        int k = idOffre - 1;
        int produit = (k % PRODUITS) + 1;
        return ((produit + (k / PRODUITS) * 17) % VENDEURS) + 1;
    }
}
