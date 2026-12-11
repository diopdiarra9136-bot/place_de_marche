package sn.isep.marche.dao;

import java.sql.Connection;
import java.sql.SQLException;
import java.util.List;
import java.util.Optional;
import sn.isep.marche.modele.Produit;

public interface ProduitDao {
    long inserer(Connection c, Produit p) throws SQLException;
    /** Charge le produit et ses attributs (2 requetes, pas de N+1). */
    Optional<Produit> parId(Connection c, long id) throws SQLException;
    List<Produit> tous(Connection c, int limite) throws SQLException;
}
