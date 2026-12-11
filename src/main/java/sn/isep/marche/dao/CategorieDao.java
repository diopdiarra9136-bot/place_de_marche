package sn.isep.marche.dao;

import java.math.BigDecimal;
import java.sql.Connection;
import java.sql.SQLException;
import java.util.List;
import java.util.Optional;
import sn.isep.marche.modele.Categorie;

public interface CategorieDao {
    List<Categorie> toutes(Connection c) throws SQLException;
    Optional<Categorie> parId(Connection c, long id) throws SQLException;
    long inserer(Connection c, Categorie cat) throws SQLException;
    void majTaux(Connection c, long id, BigDecimal taux) throws SQLException;
}
