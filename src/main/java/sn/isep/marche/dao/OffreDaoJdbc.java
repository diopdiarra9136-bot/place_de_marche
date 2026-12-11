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
import sn.isep.marche.modele.Enums.EtatOffre;
import sn.isep.marche.modele.Enums.TypeMouvement;
import sn.isep.marche.modele.Offre;
import sn.isep.marche.modele.Records.MouvementStock;

public class OffreDaoJdbc implements OffreDao {
    /** Une seule requete avec jointures : evite le N+1 sur les noms de produit et de boutique. */
    private static final String SELECT =
        "SELECT o.id, o.produit_id, o.boutique_id, o.etat, o.prix, o.stock_physique, o.stock_reserve, "
        + "o.seuil_alerte, o.active, o.version, p.nom AS nom_produit, b.nom AS nom_boutique "
        + "FROM offre o JOIN produit p ON p.id = o.produit_id JOIN boutique b ON b.id = o.boutique_id ";

    @Override
    public long inserer(Connection c, Offre o) throws SQLException {
        String sql = "INSERT INTO offre (produit_id, boutique_id, etat, prix, stock_physique, stock_reserve, seuil_alerte, active) "
            + "VALUES (?,?,?,?,?,?,?,?)";
        try (PreparedStatement ps = c.prepareStatement(sql, Statement.RETURN_GENERATED_KEYS)) {
            ps.setLong(1, o.getProduitId());
            ps.setLong(2, o.getBoutiqueId());
            ps.setString(3, o.getEtat().name());
            ps.setBigDecimal(4, o.getPrix());
            ps.setInt(5, o.getStockPhysique());
            ps.setInt(6, o.getStockReserve());
            ps.setInt(7, o.getSeuilAlerte());
            ps.setBoolean(8, o.isActive());
            ps.executeUpdate();
            try (ResultSet rs = ps.getGeneratedKeys()) { rs.next(); o.setId(rs.getLong(1)); return o.getId(); }
        }
    }

    @Override
    public Optional<Offre> parId(Connection c, long id) throws SQLException {
        try (PreparedStatement ps = c.prepareStatement(SELECT + "WHERE o.id = ?")) {
            ps.setLong(1, id);
            try (ResultSet rs = ps.executeQuery()) { return rs.next() ? Optional.of(map(rs)) : Optional.empty(); }
        }
    }

    @Override
    public Optional<Offre> parIdPourMiseAJour(Connection c, long id) throws SQLException {
        try (PreparedStatement ps = c.prepareStatement(SELECT + "WHERE o.id = ? FOR UPDATE")) {
            ps.setLong(1, id);
            try (ResultSet rs = ps.executeQuery()) { return rs.next() ? Optional.of(map(rs)) : Optional.empty(); }
        }
    }

    @Override
    public boolean majStockOptimiste(Connection c, Offre o) throws SQLException {
        String sql = "UPDATE offre SET stock_physique = ?, stock_reserve = ?, version = version + 1 "
            + "WHERE id = ? AND version = ?";
        try (PreparedStatement ps = c.prepareStatement(sql)) {
            ps.setInt(1, o.getStockPhysique());
            ps.setInt(2, o.getStockReserve());
            ps.setLong(3, o.getId());
            ps.setInt(4, o.getVersion());
            boolean ok = ps.executeUpdate() == 1;
            if (ok) o.setVersion(o.getVersion() + 1);
            return ok;
        }
    }

    @Override
    public void majPrix(Connection c, long id, BigDecimal prix) throws SQLException {
        try (PreparedStatement ps = c.prepareStatement("UPDATE offre SET prix = ? WHERE id = ?")) {
            ps.setBigDecimal(1, prix);
            ps.setLong(2, id);
            ps.executeUpdate();
        }
    }

    @Override
    public void majActive(Connection c, long id, boolean active) throws SQLException {
        try (PreparedStatement ps = c.prepareStatement("UPDATE offre SET active = ? WHERE id = ?")) {
            ps.setBoolean(1, active);
            ps.setLong(2, id);
            ps.executeUpdate();
        }
    }

    @Override
    public boolean existe(Connection c, long produitId, long boutiqueId, String etat) throws SQLException {
        try (PreparedStatement ps = c.prepareStatement(
                "SELECT 1 FROM offre WHERE produit_id = ? AND boutique_id = ? AND etat = ?")) {
            ps.setLong(1, produitId);
            ps.setLong(2, boutiqueId);
            ps.setString(3, etat);
            try (ResultSet rs = ps.executeQuery()) { return rs.next(); }
        }
    }

    @Override
    public List<Offre> parBoutique(Connection c, long boutiqueId, int page, int taille) throws SQLException {
        int t = Math.min(taille, 50);
        try (PreparedStatement ps = c.prepareStatement(SELECT + "WHERE o.boutique_id = ? ORDER BY o.id LIMIT ? OFFSET ?")) {
            ps.setLong(1, boutiqueId);
            ps.setInt(2, t);
            ps.setInt(3, page * t);
            return liste(ps);
        }
    }

    @Override
    public List<Offre> parProduit(Connection c, long produitId) throws SQLException {
        try (PreparedStatement ps = c.prepareStatement(SELECT + "WHERE o.produit_id = ? AND o.active = TRUE ORDER BY o.prix")) {
            ps.setLong(1, produitId);
            return liste(ps);
        }
    }

    @Override
    public List<Offre> pageKeyset(Connection c, long apresId, int taille) throws SQLException {
        try (PreparedStatement ps = c.prepareStatement(SELECT + "WHERE o.id > ? ORDER BY o.id LIMIT ?")) {
            ps.setLong(1, apresId);
            ps.setInt(2, Math.min(taille, 50));
            return liste(ps);
        }
    }

    @Override
    public List<Offre> pageOffset(Connection c, int offset, int taille) throws SQLException {
        try (PreparedStatement ps = c.prepareStatement(SELECT + "ORDER BY o.id LIMIT ? OFFSET ?")) {
            ps.setInt(1, Math.min(taille, 50));
            ps.setInt(2, offset);
            return liste(ps);
        }
    }

    @Override
    public List<Offre> actives(Connection c, int page, int taille) throws SQLException {
        int t = Math.min(taille, 50);
        try (PreparedStatement ps = c.prepareStatement(SELECT
                + "WHERE o.active = TRUE AND b.statut = 'VALIDEE' ORDER BY p.nom, o.prix, o.id LIMIT ? OFFSET ?")) {
            ps.setInt(1, t);
            ps.setInt(2, page * t);
            return liste(ps);
        }
    }

    @Override
    public List<Offre> sousSeuil(Connection c, long boutiqueId) throws SQLException {
        try (PreparedStatement ps = c.prepareStatement(SELECT
                + "WHERE o.boutique_id = ? AND (o.stock_physique - o.stock_reserve) <= o.seuil_alerte ORDER BY o.id LIMIT 50")) {
            ps.setLong(1, boutiqueId);
            return liste(ps);
        }
    }

    @Override
    public void journaliser(Connection c, long offreId, TypeMouvement type, int quantite) throws SQLException {
        try (PreparedStatement ps = c.prepareStatement(
                "INSERT INTO mouvement_stock (offre_id, type, quantite) VALUES (?,?,?)")) {
            ps.setLong(1, offreId);
            ps.setString(2, type.name());
            ps.setInt(3, quantite);
            ps.executeUpdate();
        }
    }

    @Override
    public List<MouvementStock> historique(Connection c, long offreId, int limite) throws SQLException {
        List<MouvementStock> res = new ArrayList<>();
        try (PreparedStatement ps = c.prepareStatement(
                "SELECT type, quantite, date_mouvement FROM mouvement_stock WHERE offre_id = ? "
                + "ORDER BY date_mouvement DESC, id DESC LIMIT ?")) {
            ps.setLong(1, offreId);
            ps.setInt(2, Math.min(limite, 50));
            try (ResultSet rs = ps.executeQuery()) {
                while (rs.next()) {
                    res.add(new MouvementStock(offreId, TypeMouvement.valueOf(rs.getString(1)),
                        rs.getInt(2), rs.getTimestamp(3).toLocalDateTime()));
                }
            }
        }
        return res;
    }

    @Override
    public void majNoteMoyenne(Connection c, long offreId) throws SQLException {
        try (PreparedStatement ps = c.prepareStatement(
                "UPDATE offre SET note_moyenne = COALESCE((SELECT AVG(note) FROM avis WHERE offre_id = ?), 0) WHERE id = ?")) {
            ps.setLong(1, offreId);
            ps.setLong(2, offreId);
            ps.executeUpdate();
        }
    }

    private List<Offre> liste(PreparedStatement ps) throws SQLException {
        List<Offre> res = new ArrayList<>();
        try (ResultSet rs = ps.executeQuery()) { while (rs.next()) res.add(map(rs)); }
        return res;
    }

    private static Offre map(ResultSet rs) throws SQLException {
        Offre o = new Offre();
        o.setId(rs.getLong("id"));
        o.setProduitId(rs.getLong("produit_id"));
        o.setBoutiqueId(rs.getLong("boutique_id"));
        o.setEtat(EtatOffre.valueOf(rs.getString("etat")));
        o.setPrix(rs.getBigDecimal("prix"));
        o.setStockPhysique(rs.getInt("stock_physique"));
        o.setStockReserve(rs.getInt("stock_reserve"));
        o.setSeuilAlerte(rs.getInt("seuil_alerte"));
        o.setActive(rs.getBoolean("active"));
        o.setVersion(rs.getInt("version"));
        o.setNomProduit(rs.getString("nom_produit"));
        o.setNomBoutique(rs.getString("nom_boutique"));
        return o;
    }
}
