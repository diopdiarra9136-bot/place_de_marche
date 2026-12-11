package sn.isep.marche.util;

import java.math.BigDecimal;
import java.text.DecimalFormat;
import java.text.DecimalFormatSymbols;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.Locale;

/** Montants "12 500 FCFA" et dates jj/mm/aaaa. */
public final class Formats {
    private static final DateTimeFormatter DATE = DateTimeFormatter.ofPattern("dd/MM/yyyy");
    private static final DateTimeFormatter DATE_HEURE = DateTimeFormatter.ofPattern("dd/MM/yyyy HH:mm");

    private Formats() {}

    public static String montant(BigDecimal m) {
        if (m == null) return "";
        DecimalFormatSymbols s = new DecimalFormatSymbols(Locale.FRANCE);
        s.setGroupingSeparator(' ');
        return new DecimalFormat("#,##0", s).format(m) + " FCFA";
    }
    public static String date(LocalDateTime d) { return d == null ? "" : d.format(DATE); }
    public static String dateHeure(LocalDateTime d) { return d == null ? "" : d.format(DATE_HEURE); }
}
