package sn.isep.marche.dao;

import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Statement;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import sn.isep.marche.modele.Enums.TypeEvenement;
import sn.isep.marche.modele.Records.EvenementSuivi;
import sn.isep.marche.modele.Records.Expedition;

public class ExpeditionDaoJdbc implements ExpeditionDao {

    @Override
    public long inserer(Connection c, long sousCommandeId, String transporteur, String numeroSuivi) throws SQLException {
        try (PreparedStatement ps = c.prepareStatement(
                "INSERT INTO expedition (sous_commande_id, transporteur, numero_suivi) VALUES (?,?,?)",
                Statement.RETURN_GENERATED_KEYS)) {
            ps.setLong(1, sousCommandeId);
            ps.setString(2, transporteur);
            ps.setString(3, numeroSuivi);
            ps.executeUpdate();
            try (ResultSet rs = ps.getGeneratedKeys()) { rs.next(); return rs.getLong(1); }
        }
    }

    @Override
    public Optional<Expedition> parSousCommande(Connection c, long sousCommandeId) throws SQLException {
        try (PreparedStatement ps = c.prepareStatement(
                "SELECT id, sous_commande_id, transporteur, numero_suivi FROM expedition WHERE sous_commande_id = ?")) {
            ps.setLong(1, sousCommandeId);
            try (ResultSet rs = ps.executeQuery()) {
                return rs.next() ? Optional.of(new Expedition(rs.getLong(1), rs.getLong(2), rs.getString(3), rs.getString(4)))
                                 : Optional.empty();
            }
        }
    }

    @Override
    public void ajouterEvenement(Connection c, long expeditionId, TypeEvenement type) throws SQLException {
        try (PreparedStatement ps = c.prepareStatement("INSERT INTO evenement_suivi (expedition_id, type) VALUES (?,?)")) {
            ps.setLong(1, expeditionId);
            ps.setString(2, type.name());
            ps.executeUpdate();
        }
    }

    @Override
    public List<EvenementSuivi> evenements(Connection c, long expeditionId) throws SQLException {
        List<EvenementSuivi> res = new ArrayList<>();
        try (PreparedStatement ps = c.prepareStatement(
                "SELECT id, expedition_id, type, date_evenement FROM evenement_suivi WHERE expedition_id = ? ORDER BY date_evenement, id")) {
            ps.setLong(1, expeditionId);
            try (ResultSet rs = ps.executeQuery()) {
                while (rs.next()) {
                    res.add(new EvenementSuivi(rs.getLong(1), rs.getLong(2), TypeEvenement.valueOf(rs.getString(3)),
                        rs.getTimestamp(4).toLocalDateTime()));
                }
            }
        }
        return res;
    }

    /** Colonnes : expeditionId, sousCommandeId, boutique, transporteur, numeroSuivi, dernier evenement. */
    @Override
    public List<Object[]> colisDuClient(Connection c, long clientId) throws SQLException {
        String sql = "SELECT e.id, sc.id, b.nom, e.transporteur, e.numero_suivi, "
            + "(SELECT ev.type FROM evenement_suivi ev WHERE ev.expedition_id = e.id ORDER BY ev.date_evenement DESC, ev.id DESC LIMIT 1) "
            + "FROM expedition e JOIN sous_commande sc ON sc.id = e.sous_commande_id "
            + "JOIN commande cm ON cm.id = sc.commande_id JOIN boutique b ON b.id = sc.boutique_id "
            + "WHERE cm.client_id = ? ORDER BY e.id DESC LIMIT 50";
        List<Object[]> res = new ArrayList<>();
        try (PreparedStatement ps = c.prepareStatement(sql)) {
            ps.setLong(1, clientId);
            try (ResultSet rs = ps.executeQuery()) {
                while (rs.next()) {
                    res.add(new Object[] {rs.getLong(1), rs.getLong(2), rs.getString(3), rs.getString(4),
                        rs.getString(5), rs.getString(6)});
                }
            }
        }
        return res;
    }
}
