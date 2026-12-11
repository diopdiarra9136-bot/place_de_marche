package sn.isep.marche.dao;

import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.util.ArrayList;
import java.util.List;
import sn.isep.marche.modele.Records.Avis;

public class AvisDaoJdbc implements AvisDao {

    @Override
    public boolean existePourLigne(Connection c, long ligneCommandeId) throws SQLException {
        try (PreparedStatement ps = c.prepareStatement("SELECT 1 FROM avis WHERE ligne_commande_id = ?")) {
            ps.setLong(1, ligneCommandeId);
            try (ResultSet rs = ps.executeQuery()) { return rs.next(); }
        }
    }

    @Override
    public void inserer(Connection c, Avis a) throws SQLException {
        try (PreparedStatement ps = c.prepareStatement(
                "INSERT INTO avis (ligne_commande_id, client_id, offre_id, note, commentaire) VALUES (?,?,?,?,?)")) {
            ps.setLong(1, a.ligneCommandeId());
            ps.setLong(2, a.clientId());
            ps.setLong(3, a.offreId());
            ps.setInt(4, a.note());
            ps.setString(5, a.commentaire());
            ps.executeUpdate();
        }
    }

    @Override
    public List<Avis> parOffre(Connection c, long offreId, int limite) throws SQLException {
        List<Avis> res = new ArrayList<>();
        try (PreparedStatement ps = c.prepareStatement(
                "SELECT id, ligne_commande_id, client_id, offre_id, note, commentaire FROM avis "
                + "WHERE offre_id = ? ORDER BY id DESC LIMIT ?")) {
            ps.setLong(1, offreId);
            ps.setInt(2, Math.min(limite, 50));
            try (ResultSet rs = ps.executeQuery()) {
                while (rs.next()) {
                    res.add(new Avis(rs.getLong(1), rs.getLong(2), rs.getLong(3), rs.getLong(4), rs.getInt(5), rs.getString(6)));
                }
            }
        }
        return res;
    }
}
