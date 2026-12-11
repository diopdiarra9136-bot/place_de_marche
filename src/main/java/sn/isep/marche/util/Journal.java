package sn.isep.marche.util;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardOpenOption;
import java.time.LocalDateTime;

/** Trace dans un fichier journal : alertes de stock, "envoi" d'e-mails / SMS (hors perimetre reel). */
public final class Journal {
    private static final Path FICHIER = Path.of(Config.get("journal.fichier", "journal.log"));

    private Journal() {}

    public static synchronized void trace(String categorie, String message) {
        String ligne = LocalDateTime.now() + " [" + categorie + "] " + message + System.lineSeparator();
        try {
            Files.writeString(FICHIER, ligne, StandardCharsets.UTF_8,
                StandardOpenOption.CREATE, StandardOpenOption.APPEND);
        } catch (IOException e) {
            System.err.println("Journal indisponible : " + e.getMessage());
        }
    }
}
