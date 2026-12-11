package sn.isep.marche.dao;

import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Statement;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import sn.isep.marche.modele.Produit;

public class ProduitDaoJdbc implements ProduitDao {

    @Override
    public long inserer(Connection c, Produit p) throws SQLException {
        try (PreparedStatement ps = c.prepareStatement(
                "INSERT INTO produit (nom, description, marque, categorie_id) VALUES (?,?,?,?)",
                Statement.RETURN_GENERATED_KEYS)) {
            ps.setString(1, p.getNom());
            ps.setString(2, p.getDescription());
            ps.setString(3, p.getMarque());
            ps.setLong(4, p.getCategorieId());
            ps.executeUpdate();
            try (ResultSet rs = ps.getGeneratedKeys()) { rs.next(); p.setId(rs.getLong(1)); }
        }
        if (!p.getAttributs().isEmpty()) {
            try (PreparedStatement ps = c.prepareStatement(
                    "INSERT INTO produit_attribut (produit_id, cle, valeur) VALUES (?,?,?)")) {
                for (Map.Entry<String, String> e : p.getAttributs().entrySet()) {
                    ps.setLong(1, p.getId());
                    ps.setString(2, e.getKey());
                    ps.setString(3, e.getValue());
                    ps.addBatch();
                }
                ps.executeBatch();
            }
        }
        return p.getId();
    }

    @Override
    public Optional<Produit> parId(Connection c, long id) throws SQLException {
        Produit p = null;
        try (PreparedStatement ps = c.prepareStatement(
                "SELECT id, nom, description, marque, categorie_id FROM produit WHERE id = ?")) {
            ps.setLong(1, id);
            try (ResultSet rs = ps.executeQuery()) { if (rs.next()) p = map(rs); }
        }
        if (p == null) return Optional.empty();
        try (PreparedStatement ps = c.prepareStatement("SELECT cle, valeur FROM produit_attribut WHERE produit_id = ?")) {
            ps.setLong(1, id);
            try (ResultSet rs = ps.executeQuery()) {
                while (rs.next()) p.getAttributs().put(rs.getString(1), rs.getString(2));
            }
        }
        return Optional.of(p);
    }

    @Override
    public List<Produit> tous(Connection c, int limite) throws SQLException {
        List<Produit> res = new ArrayList<>();
        try (PreparedStatement ps = c.prepareStatement(
                "SELECT id, nom, description, marque, categorie_id FROM produit ORDER BY nom LIMIT ?")) {
            ps.setInt(1, Math.min(limite, 50));
            try (ResultSet rs = ps.executeQuery()) { while (rs.next()) res.add(map(rs)); }
        }
        return res;
    }

    private static Produit map(ResultSet rs) throws SQLException {
        Produit p = new Produit();
        p.setId(rs.getLong("id"));
        p.setNom(rs.getString("nom"));
        p.setDescription(rs.getString("description"));
        p.setMarque(rs.getString("marque"));
        p.setCategorieId(rs.getLong("categorie_id"));
        return p;
    }
}
