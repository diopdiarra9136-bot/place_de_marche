package sn.isep.marche.util;

import java.io.FileInputStream;
import java.io.IOException;
import java.io.InputStream;
import java.math.BigDecimal;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Properties;

/**
 * Lecture de config.properties. Un fichier externe "config.properties" place a cote du JAR
 * (ou dans le dossier courant) a priorite sur celui du classpath (utile pour le deploiement).
 */
public final class Config {
    private static final Properties P = new Properties();

    static {
        try (InputStream in = Config.class.getResourceAsStream("/config.properties")) {
            if (in != null) P.load(in);
        } catch (IOException e) {
            throw new IllegalStateException("config.properties illisible", e);
        }
        Path externe = Path.of("config.properties");
        if (Files.exists(externe)) {
            try (InputStream in = new FileInputStream(externe.toFile())) {
                P.load(in);
            } catch (IOException e) {
                throw new IllegalStateException("config.properties externe illisible", e);
            }
        }
    }

    private Config() {}

    public static String get(String cle) { return P.getProperty(cle); }
    public static String get(String cle, String defaut) { return P.getProperty(cle, defaut); }
    public static int getInt(String cle, int defaut) {
        String v = P.getProperty(cle);
        return v == null ? defaut : Integer.parseInt(v.trim());
    }
    public static BigDecimal getDecimal(String cle, String defaut) {
        return new BigDecimal(P.getProperty(cle, defaut).trim());
    }
}
