package sn.isep.marche.dao;

import java.math.BigDecimal;
import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import sn.isep.marche.modele.Enums.StatutPaiement;
import sn.isep.marche.modele.Records.Paiement;

public class PaiementDaoJdbc implements PaiementDao {
    private static final String COLS = "id, commande_id, transaction_id, montant, statut, date_paiement";

    @Override
    public boolean insererSiAbsent(Connection c, long commandeId, String transactionId, BigDecimal montant,
                                   StatutPaiement statut) throws SQLException {
        try (PreparedStatement ps = c.prepareStatement(
                "INSERT IGNORE INTO paiement (commande_id, transaction_id, montant, statut) VALUES (?,?,?,?)")) {
            ps.setLong(1, commandeId);
            ps.setString(2, transactionId);
            ps.setBigDecimal(3, montant);
            ps.setString(4, statut.name());
            return ps.executeUpdate() == 1;
        }
    }

    @Override
    public Optional<Paiement> parTransaction(Connection c, String transactionId) throws SQLException {
        try (PreparedStatement ps = c.prepareStatement("SELECT " + COLS + " FROM paiement WHERE transaction_id = ?")) {
            ps.setString(1, transactionId);
            try (ResultSet rs = ps.executeQuery()) { return rs.next() ? Optional.of(map(rs)) : Optional.empty(); }
        }
    }

    @Override
    public List<Paiement> parCommande(Connection c, long commandeId) throws SQLException {
        List<Paiement> res = new ArrayList<>();
        try (PreparedStatement ps = c.prepareStatement("SELECT " + COLS + " FROM paiement WHERE commande_id = ? ORDER BY id")) {
            ps.setLong(1, commandeId);
            try (ResultSet rs = ps.executeQuery()) { while (rs.next()) res.add(map(rs)); }
        }
        return res;
    }

    @Override
    public void majStatut(Connection c, String transactionId, StatutPaiement statut) throws SQLException {
        try (PreparedStatement ps = c.prepareStatement("UPDATE paiement SET statut = ? WHERE transaction_id = ?")) {
            ps.setString(1, statut.name());
            ps.setString(2, transactionId);
            ps.executeUpdate();
        }
    }

    private static Paiement map(ResultSet rs) throws SQLException {
        return new Paiement(rs.getLong(1), rs.getLong(2), rs.getString(3), rs.getBigDecimal(4),
            StatutPaiement.valueOf(rs.getString(5)), rs.getTimestamp(6).toLocalDateTime());
    }
}
