package sn.isep.marche.dao;

import java.math.BigDecimal;
import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Statement;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import sn.isep.marche.modele.Boutique;
import sn.isep.marche.modele.Enums.StatutBoutique;

public class BoutiqueDaoJdbc implements BoutiqueDao {
    private static final String COLS =
        "id, vendeur_id, nom, description, coordonnees_reversement, statut, taux_commission";

    @Override
    public long inserer(Connection c, Boutique b) throws SQLException {
        String sql = "INSERT INTO boutique (vendeur_id, nom, description, coordonnees_reversement, statut) VALUES (?,?,?,?,?)";
        try (PreparedStatement ps = c.prepareStatement(sql, Statement.RETURN_GENERATED_KEYS)) {
            ps.setLong(1, b.getVendeurId());
            ps.setString(2, b.getNom());
            ps.setString(3, b.getDescription());
            ps.setString(4, b.getCoordonneesReversement());
            ps.setString(5, b.getStatut().name());
            ps.executeUpdate();
            try (ResultSet rs = ps.getGeneratedKeys()) { rs.next(); b.setId(rs.getLong(1)); return b.getId(); }
        }
    }

    @Override
    public Optional<Boutique> parId(Connection c, long id) throws SQLException {
        return un(c, "SELECT " + COLS + " FROM boutique WHERE id = ?", id);
    }

    @Override
    public Optional<Boutique> parVendeur(Connection c, long vendeurId) throws SQLException {
        return un(c, "SELECT " + COLS + " FROM boutique WHERE vendeur_id = ?", vendeurId);
    }

    private Optional<Boutique> un(Connection c, String sql, long param) throws SQLException {
        try (PreparedStatement ps = c.prepareStatement(sql)) {
            ps.setLong(1, param);
            try (ResultSet rs = ps.executeQuery()) { return rs.next() ? Optional.of(map(rs)) : Optional.empty(); }
        }
    }

    @Override
    public List<Boutique> parStatut(Connection c, StatutBoutique statut) throws SQLException {
        try (PreparedStatement ps = c.prepareStatement("SELECT " + COLS + " FROM boutique WHERE statut = ? ORDER BY nom")) {
            ps.setString(1, statut.name());
            return liste(ps);
        }
    }

    @Override
    public List<Boutique> toutes(Connection c) throws SQLException {
        try (PreparedStatement ps = c.prepareStatement("SELECT " + COLS + " FROM boutique ORDER BY nom")) {
            return liste(ps);
        }
    }

    @Override
    public void majStatut(Connection c, long id, StatutBoutique statut) throws SQLException {
        try (PreparedStatement ps = c.prepareStatement("UPDATE boutique SET statut = ? WHERE id = ?")) {
            ps.setString(1, statut.name());
            ps.setLong(2, id);
            ps.executeUpdate();
        }
    }

    @Override
    public void majTaux(Connection c, long id, BigDecimal taux) throws SQLException {
        try (PreparedStatement ps = c.prepareStatement("UPDATE boutique SET taux_commission = ? WHERE id = ?")) {
            ps.setBigDecimal(1, taux);
            ps.setLong(2, id);
            ps.executeUpdate();
        }
    }

    @Override
    public int desactiverOffres(Connection c, long boutiqueId) throws SQLException {
        try (PreparedStatement ps = c.prepareStatement("UPDATE offre SET active = FALSE WHERE boutique_id = ?")) {
            ps.setLong(1, boutiqueId);
            return ps.executeUpdate();
        }
    }

    private List<Boutique> liste(PreparedStatement ps) throws SQLException {
        List<Boutique> res = new ArrayList<>();
        try (ResultSet rs = ps.executeQuery()) { while (rs.next()) res.add(map(rs)); }
        return res;
    }

    private static Boutique map(ResultSet rs) throws SQLException {
        Boutique b = new Boutique();
        b.setId(rs.getLong("id"));
        b.setVendeurId(rs.getLong("vendeur_id"));
        b.setNom(rs.getString("nom"));
        b.setDescription(rs.getString("description"));
        b.setCoordonneesReversement(rs.getString("coordonnees_reversement"));
        b.setStatut(StatutBoutique.valueOf(rs.getString("statut")));
        b.setTauxCommission(rs.getBigDecimal("taux_commission"));
        return b;
    }
}
