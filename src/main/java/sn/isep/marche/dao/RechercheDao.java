package sn.isep.marche.dao;

public package sn.isep.marche.dao;

import java.sql.Connection;
import java.sql.SQLException;
import java.util.List;
import java.util.Map;
import sn.isep.marche.modele.Recherche.Critere;
import sn.isep.marche.modele.Recherche.ResultatOffre;

public interface RechercheDao {
    long compter(Connection c, Critere critere) throws SQLException;
    List<ResultatOffre> chercher(Connection c, Critere critere) throws SQLException;
    /** facette -> (valeur -> nombre de resultats) : marque, vendeur, categorie, puis un groupe par attribut. */
    Map<String, Map<String, Long>> facettes(Connection c, Critere critere) throws SQLException;
} 
    

