package sn.isep.marche.dao;

import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Statement;
import java.util.ArrayList;
import java.util.List;
import sn.isep.marche.modele.Records.LignePanier;

public class PanierDaoJdbc implements PanierDao {

    @Override
    public long panierDuClient(Connection c, long clientId) throws SQLException {
        try (PreparedStatement ps = c.prepareStatement("SELECT id FROM panier WHERE client_id = ?")) {
            ps.setLong(1, clientId);
            try (ResultSet rs = ps.executeQuery()) { if (rs.next()) return rs.getLong(1); }
        }
        try (PreparedStatement ps = c.prepareStatement("INSERT INTO panier (client_id) VALUES (?)", Statement.RETURN_GENERATED_KEYS)) {
            ps.setLong(1, clientId);
            ps.executeUpdate();
            try (ResultSet rs = ps.getGeneratedKeys()) { rs.next(); return rs.getLong(1); }
        }
    }

    @Override
    public List<LignePanier> lignes(Connection c, long panierId) throws SQLException {
        String sql = "SELECT lp.offre_id, lp.quantite, CONCAT(p.nom, ' - ', b.nom) AS libelle, o.prix "
            + "FROM ligne_panier lp JOIN offre o ON o.id = lp.offre_id "
            + "JOIN produit p ON p.id = o.produit_id JOIN boutique b ON b.id = o.boutique_id "
            + "WHERE lp.panier_id = ? ORDER BY b.nom, p.nom";
        List<LignePanier> res = new ArrayList<>();
        try (PreparedStatement ps = c.prepareStatement(sql)) {
            ps.setLong(1, panierId);
            try (ResultSet rs = ps.executeQuery()) {
                while (rs.next()) res.add(new LignePanier(rs.getLong(1), rs.getInt(2), rs.getString(3), rs.getBigDecimal(4)));
            }
        }
        return res;
    }

    @Override
    public void definirQuantite(Connection c, long panierId, long offreId, int quantite) throws SQLException {
        String sql = "INSERT INTO ligne_panier (panier_id, offre_id, quantite) VALUES (?,?,?) "
            + "ON DUPLICATE KEY UPDATE quantite = VALUES(quantite)";
        try (PreparedStatement ps = c.prepareStatement(sql)) {
            ps.setLong(1, panierId);
            ps.setLong(2, offreId);
            ps.setInt(3, quantite);
            ps.executeUpdate();
        }
    }

    @Override
    public int quantiteDe(Connection c, long panierId, long offreId) throws SQLException {
        try (PreparedStatement ps = c.prepareStatement("SELECT quantite FROM ligne_panier WHERE panier_id = ? AND offre_id = ?")) {
            ps.setLong(1, panierId);
            ps.setLong(2, offreId);
            try (ResultSet rs = ps.executeQuery()) { return rs.next() ? rs.getInt(1) : 0; }
        }
    }

    @Override
    public void retirer(Connection c, long panierId, long offreId) throws SQLException {
        try (PreparedStatement ps = c.prepareStatement("DELETE FROM ligne_panier WHERE panier_id = ? AND offre_id = ?")) {
            ps.setLong(1, panierId);
            ps.setLong(2, offreId);
            ps.executeUpdate();
        }
    }

    @Override
    public void vider(Connection c, long panierId) throws SQLException {
        try (PreparedStatement ps = c.prepareStatement("DELETE FROM ligne_panier WHERE panier_id = ?")) {
            ps.setLong(1, panierId);
            ps.executeUpdate();
        }
    }
}
