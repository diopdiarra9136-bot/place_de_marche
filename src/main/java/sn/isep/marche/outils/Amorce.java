package sn.isep.marche.outils;

import java.math.BigDecimal;
import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import sn.isep.marche.util.ConnectionPool;
import sn.isep.marche.util.MotDePasse;

/**
 * Cree les comptes de test (mot de passe : motdepasse123) et un petit catalogue de demonstration.
 * A lancer apres schema.sql et data.sql :  mvn exec:java -Dexec.mainClass=sn.isep.marche.outils.Amorce
 */
public final class Amorce {
    public static final String MOT_DE_PASSE = "motdepasse123";

    private Amorce() {}

    public static void main(String[] args) throws Exception {
        String hash = MotDePasse.hacher(MOT_DE_PASSE);
        try (Connection c = ConnectionPool.getInstance().emprunter()) {
            c.setAutoCommit(false);
            long admin = utilisateur(c, "Administrateur", "admin@marche.sn", hash, "+221770000000", "ADMIN");
            long vendeur1 = utilisateur(c, "Awa Ndiaye", "awa@marche.sn", hash, "+221771111111", "VENDEUR");
            long vendeur2 = utilisateur(c, "Moussa Fall", "moussa@marche.sn", hash, "+221772222222", "VENDEUR");
            long client = utilisateur(c, "Fatou Sow", "fatou@marche.sn", hash, "+221773333333", "CLIENT");
            long b1 = boutique(c, vendeur1, "Atelier Teranga", "Mode et artisanat", "Wave 77 111 11 11");
            long b2 = boutique(c, vendeur2, "TechDakar", "Electronique", "Orange Money 77 222 22 22");
            try (PreparedStatement ps = c.prepareStatement(
                    "INSERT INTO adresse (client_id, libelle, rue, ville, par_defaut) VALUES (?, 'Domicile', 'Rue 10 x 11, Medina', 'Dakar', TRUE)")) {
                ps.setLong(1, client);
                ps.executeUpdate();
            }
            offre(c, 1, b1, "NEUF", "45000", 20);
            offre(c, 2, b1, "NEUF", "12500", 15);
            offre(c, 3, b2, "NEUF", "185000", 8);
            offre(c, 3, b2, "OCCASION", "120000", 3);
            offre(c, 4, b1, "NEUF", "8000", 30);
            offre(c, 3, b1, "NEUF", "190000", 5);   // meme produit vendu par deux vendeurs (EF-07)
            c.commit();
            System.out.println("Comptes crees (mot de passe : " + MOT_DE_PASSE + ") :");
            System.out.println("  ADMIN   admin@marche.sn  (id " + admin + ")");
            System.out.println("  VENDEUR awa@marche.sn, moussa@marche.sn");
            System.out.println("  CLIENT  fatou@marche.sn");
        }
        ConnectionPool.getInstance().fermerTout();
    }

    private static long utilisateur(Connection c, String nom, String email, String hash, String tel, String role) throws Exception {
        try (PreparedStatement ps = c.prepareStatement(
                "INSERT INTO utilisateur (nom, email, mot_de_passe_hash, telephone, role) VALUES (?,?,?,?,?)",
                java.sql.Statement.RETURN_GENERATED_KEYS)) {
            ps.setString(1, nom); ps.setString(2, email); ps.setString(3, hash); ps.setString(4, tel); ps.setString(5, role);
            ps.executeUpdate();
            try (ResultSet rs = ps.getGeneratedKeys()) { rs.next(); return rs.getLong(1); }
        }
    }

    private static long boutique(Connection c, long vendeur, String nom, String desc, String coord) throws Exception {
        try (PreparedStatement ps = c.prepareStatement(
                "INSERT INTO boutique (vendeur_id, nom, description, coordonnees_reversement, statut) VALUES (?,?,?,?,'VALIDEE')",
                java.sql.Statement.RETURN_GENERATED_KEYS)) {
            ps.setLong(1, vendeur); ps.setString(2, nom); ps.setString(3, desc); ps.setString(4, coord);
            ps.executeUpdate();
            try (ResultSet rs = ps.getGeneratedKeys()) { rs.next(); return rs.getLong(1); }
        }
    }

    private static void offre(Connection c, long produit, long boutique, String etat, String prix, int stock) throws Exception {
        try (PreparedStatement ps = c.prepareStatement(
                "INSERT INTO offre (produit_id, boutique_id, etat, prix, stock_physique, seuil_alerte) VALUES (?,?,?,?,?,5)")) {
            ps.setLong(1, produit); ps.setLong(2, boutique); ps.setString(3, etat);
            ps.setBigDecimal(4, new BigDecimal(prix)); ps.setInt(5, stock);
            ps.executeUpdate();
        }
    }
}
