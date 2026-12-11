package sn.isep.marche.dao;

import java.sql.Connection;
import java.sql.SQLException;
import java.util.Optional;
import sn.isep.marche.modele.Utilisateur;

public interface UtilisateurDao {
    long inserer(Connection c, Utilisateur u) throws SQLException;
    Optional<Utilisateur> parEmail(Connection c, String email) throws SQLException;
    Optional<Utilisateur> parId(Connection c, long id) throws SQLException;
    void changerRole(Connection c, long id, sn.isep.marche.modele.Enums.Role role) throws SQLException;
}
