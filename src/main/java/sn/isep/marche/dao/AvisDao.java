package sn.isep.marche.dao;

import java.sql.Connection;
import java.sql.SQLException;
import java.util.List;
import sn.isep.marche.modele.Records.Avis;

public interface AvisDao {
    boolean existePourLigne(Connection c, long ligneCommandeId) throws SQLException;
    void inserer(Connection c, Avis avis) throws SQLException;
    List<Avis> parOffre(Connection c, long offreId, int limite) throws SQLException;
}
