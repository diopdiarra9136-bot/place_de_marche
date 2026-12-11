package sn.isep.marche.dao;

public package sn.isep.marche.dao;

import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Timestamp;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import sn.isep.marche.modele.Records.Adresse;

public class DocumentDaoJdbc implements DocumentDao {

    @Override
    public Optional<Adresse> adresse(Connection c, long adresseId) throws SQLException {
        try (PreparedStatement ps = c.prepareStatement(
                "SELECT id, client_id, libelle, rue, ville, par_defaut FROM adresse WHERE id = ?")) {
            ps.setLong(1, adresseId);
            try (ResultSet rs = ps.executeQuery()) {
                if (!rs.next()) return Optional.empty();
                return Optional.of(new Adresse(rs.getLong(1), rs.getLong(2), rs.getString(3), rs.getString(4),
                    rs.getString(5), rs.getBoolean(6)));
            }
        }
    }

    @Override
    public List<Object[]> lignesReleve(Connection c, long boutiqueId, LocalDateTime debut, LocalDateTime fin) throws SQLException {
        String sql = "SELECT cm.date_creation, cm.id, sc.id, SUM(lc.prix_unitaire * lc.quantite), "
            + "SUM(lc.commission), SUM(lc.montant_net) "
            + "FROM ligne_commande lc JOIN sous_commande sc ON sc.id = lc.sous_commande_id "
            + "JOIN commande cm ON cm.id = sc.commande_id "
            + "WHERE sc.boutique_id = ? AND sc.statut IN ('PAYEE','EN_PREPARATION','EXPEDIEE','LIVREE') "
            + "AND cm.date_creation >= ? AND cm.date_creation < ? "
            + "GROUP BY cm.date_creation, cm.id, sc.id ORDER BY cm.date_creation, sc.id LIMIT 500";
        List<Object[]> res = new ArrayList<>();
        try (PreparedStatement ps = c.prepareStatement(sql)) {
            ps.setLong(1, boutiqueId);
            ps.setTimestamp(2, Timestamp.valueOf(debut));
            ps.setTimestamp(3, Timestamp.valueOf(fin));
            try (ResultSet rs = ps.executeQuery()) {
                while (rs.next()) {
                    res.add(new Object[] {rs.getTimestamp(1).toLocalDateTime(), rs.getLong(2), rs.getLong(3),
                        rs.getBigDecimal(4), rs.getBigDecimal(5), rs.getBigDecimal(6)});
                }
            }
        }
        return res;
    }
} 
    

