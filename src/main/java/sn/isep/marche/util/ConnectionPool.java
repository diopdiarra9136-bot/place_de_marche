package sn.isep.marche.util;

import java.sql.Connection;
import java.sql.DriverManager;
import java.sql.SQLException;
import java.util.concurrent.ArrayBlockingQueue;
import java.util.concurrent.BlockingQueue;
import java.util.concurrent.TimeUnit;

/**
 * Pool de connexions ecrit a la main (BlockingQueue). Les connexions rendues sont
 * "enveloppees" par un proxy dont close() remet la connexion dans le pool.
 * Si taille == 0, une connexion neuve est ouverte a chaque appel (mesure de reference).
 */
public final class ConnectionPool {
    private static ConnectionPool instance;

    private final String url;
    private final String user;
    private final String password;
    private final int taille;
    private final BlockingQueue<Connection> libres;

    private ConnectionPool(String url, String user, String password, int taille) {
        this.url = url; this.user = user; this.password = password; this.taille = taille;
        this.libres = new ArrayBlockingQueue<>(Math.max(1, taille));
        try {
            for (int i = 0; i < taille; i++) libres.add(ouvrir());
        } catch (SQLException e) {
            throw new IllegalStateException("Impossible d'initialiser le pool : " + e.getMessage(), e);
        }
    }

    public static synchronized ConnectionPool getInstance() {
        if (instance == null) {
            instance = new ConnectionPool(Config.get("db.url"), Config.get("db.user"),
                Config.get("db.password", ""), Config.getInt("db.pool.size", 10));
        }
        return instance;
    }

    /** Pour les tests de performance : pool de taille parametrable. */
    public static synchronized void reinitialiser(int taille) {
        if (instance != null) instance.fermerTout();
        instance = new ConnectionPool(Config.get("db.url"), Config.get("db.user"),
            Config.get("db.password", ""), taille);
    }

    private Connection ouvrir() throws SQLException {
        return DriverManager.getConnection(url, user, password);
    }

    /** Emprunte une connexion ; l'appelant doit la fermer (try-with-resources). */
    public Connection emprunter() throws SQLException {
        if (taille == 0) return ouvrir();
        try {
            Connection c = libres.poll(10, TimeUnit.SECONDS);
            if (c == null) throw new SQLException("Pool epuise : aucune connexion libre apres 10 s");
            if (c.isClosed() || !c.isValid(1)) c = ouvrir();
            return envelopper(c);
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            throw new SQLException("Attente de connexion interrompue", e);
        }
    }

    private Connection envelopper(Connection reelle) {
        return (Connection) java.lang.reflect.Proxy.newProxyInstance(
            Connection.class.getClassLoader(), new Class<?>[] {Connection.class},
            (proxy, methode, args) -> {
                if ("close".equals(methode.getName())) {
                    try {
                        if (!reelle.getAutoCommit()) { reelle.rollback(); reelle.setAutoCommit(true); }
                    } catch (SQLException ignore) { /* connexion cassee : sera remplacee */ }
                    libres.offer(reelle);
                    return null;
                }
                try {
                    return methode.invoke(reelle, args);
                } catch (java.lang.reflect.InvocationTargetException e) {
                    throw e.getCause();
                }
            });
    }

    public void fermerTout() {
        Connection c;
        while ((c = libres.poll()) != null) {
            try { c.close(); } catch (SQLException ignore) { /* rien */ }
        }
    }
}
