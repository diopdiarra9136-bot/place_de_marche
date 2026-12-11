package sn.isep.marche.dao;

import java.math.BigDecimal;
import java.sql.Connection;
import java.sql.SQLException;
import java.util.List;
import java.util.Optional;
import sn.isep.marche.modele.Enums.StatutPaiement;
import sn.isep.marche.modele.Records.Paiement;

public interface PaiementDao {
    /**
     * RG-10 : insertion idempotente. Renvoie true si le paiement est nouveau, false si ce
     * transaction_id existait deja (INSERT IGNORE sur la contrainte UNIQUE).
     */
    boolean insererSiAbsent(Connection c, long commandeId, String transactionId, BigDecimal montant, StatutPaiement statut) throws SQLException;
    Optional<Paiement> parTransaction(Connection c, String transactionId) throws SQLException;
    List<Paiement> parCommande(Connection c, long commandeId) throws SQLException;
    void majStatut(Connection c, String transactionId, StatutPaiement statut) throws SQLException;
}
