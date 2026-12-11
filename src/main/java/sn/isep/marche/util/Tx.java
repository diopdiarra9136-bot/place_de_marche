package sn.isep.marche.util;

import java.sql.Connection;
import java.sql.SQLException;
import sn.isep.marche.modele.MarcheException;

/**
 * Transactions JDBC explicites : setAutoCommit(false), commit, rollback.
 * Les exceptions metier (MarcheException) traversent telles quelles apres rollback.
 */
public final class Tx {
    private Tx() {}

    @FunctionalInterface
    public interface Travail<T> { T executer(Connection c) throws SQLException; }

    public static <T> T transaction(Travail<T> travail) {
        try (Connection c = ConnectionPool.getInstance().emprunter()) {
            c.setAutoCommit(false);
            try {
                T res = travail.executer(c);
                c.commit();
                return res;
            } catch (SQLException | RuntimeException e) {
                try { c.rollback(); } catch (SQLException ignore) { /* deja en echec */ }
                throw convertir(e);
            } finally {
                try { c.setAutoCommit(true); } catch (SQLException ignore) { /* connexion fermee */ }
            }
        } catch (SQLException e) {
            throw convertir(e);
        }
    }

    /** Lecture seule, hors transaction explicite. */
    public static <T> T lecture(Travail<T> travail) {
        try (Connection c = ConnectionPool.getInstance().emprunter()) {
            return travail.executer(c);
        } catch (SQLException e) {
            throw convertir(e);
        }
    }

    private static RuntimeException convertir(Exception e) {
        if (e instanceof MarcheException me) return me;
        if (e instanceof RuntimeException re) return re;
        return new MarcheException("Erreur d'acces aux donnees : " + e.getMessage(), e);
    }
}
