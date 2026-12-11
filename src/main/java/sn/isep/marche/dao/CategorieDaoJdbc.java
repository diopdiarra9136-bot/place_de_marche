package sn.isep.marche.dao;

import java.math.BigDecimal;
import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Statement;
import java.sql.Types;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import sn.isep.marche.modele.Categorie;

public class CategorieDaoJdbc implements CategorieDao {

    @Override
    public List<Categorie> toutes(Connection c) throws SQLException {
        List<Categorie> res = new ArrayList<>();
        try (PreparedStatement ps = c.prepareStatement(
                "SELECT id, nom, parent_id, taux_commission FROM categorie ORDER BY nom");
             ResultSet rs = ps.executeQuery()) {
            while (rs.next()) res.add(map(rs));
        }
        return res;
    }

    @Override
    public Optional<Categorie> parId(Connection c, long id) throws SQLException {
        try (PreparedStatement ps = c.prepareStatement(
                "SELECT id, nom, parent_id, taux_commission FROM categorie WHERE id = ?")) {
            ps.setLong(1, id);
            try (ResultSet rs = ps.executeQuery()) { return rs.next() ? Optional.of(map(rs)) : Optional.empty(); }
        }
    }

    @Override
    public long inserer(Connection c, Categorie cat) throws SQLException {
        try (PreparedStatement ps = c.prepareStatement(
                "INSERT INTO categorie (nom, parent_id, taux_commission) VALUES (?,?,?)", Statement.RETURN_GENERATED_KEYS)) {
            ps.setString(1, cat.getNom());
            if (cat.getParentId() == null) ps.setNull(2, Types.BIGINT); else ps.setLong(2, cat.getParentId());
            ps.setBigDecimal(3, cat.getTauxCommission());
            ps.executeUpdate();
            try (ResultSet rs = ps.getGeneratedKeys()) { rs.next(); cat.setId(rs.getLong(1)); return cat.getId(); }
        }
    }

    @Override
    public void majTaux(Connection c, long id, BigDecimal taux) throws SQLException {
        try (PreparedStatement ps = c.prepareStatement("UPDATE categorie SET taux_commission = ? WHERE id = ?")) {
            ps.setBigDecimal(1, taux);
            ps.setLong(2, id);
            ps.executeUpdate();
        }
    }

    private static Categorie map(ResultSet rs) throws SQLException {
        long parent = rs.getLong("parent_id");
        return new Categorie(rs.getLong("id"), rs.getString("nom"),
            rs.wasNull() ? null : parent, rs.getBigDecimal("taux_commission"));
    }
}
