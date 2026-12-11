package sn.isep.marche.dao;

import java.sql.Connection;
import java.sql.SQLException;
import java.util.List;
import java.util.Optional;
import sn.isep.marche.modele.Enums.TypeEvenement;
import sn.isep.marche.modele.Records.EvenementSuivi;
import sn.isep.marche.modele.Records.Expedition;

public interface ExpeditionDao {
    long inserer(Connection c, long sousCommandeId, String transporteur, String numeroSuivi) throws SQLException;
    Optional<Expedition> parSousCommande(Connection c, long sousCommandeId) throws SQLException;
    void ajouterEvenement(Connection c, long expeditionId, TypeEvenement type) throws SQLException;
    List<EvenementSuivi> evenements(Connection c, long expeditionId) throws SQLException;
    /** Suivi de tous les colis d'un client en une requete (EF-27). */
    List<Object[]> colisDuClient(Connection c, long clientId) throws SQLException;
}
