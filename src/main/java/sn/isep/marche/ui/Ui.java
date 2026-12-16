package sn.isep.marche.ui;

import java.awt.Component;
import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.function.Supplier;
import javax.swing.JOptionPane;
import javax.swing.JTable;
import javax.swing.SwingConstants;
import javax.swing.SwingWorker;
import javax.swing.table.DefaultTableCellRenderer;
import javax.swing.table.DefaultTableModel;
import sn.isep.marche.modele.MarcheException;
import sn.isep.marche.modele.MarcheException.DonneeInvalideException;
import sn.isep.marche.util.Formats;

/** Aides communes : travail hors du thread graphique, messages lisibles, tableaux non editables et triables. */
final class Ui {
    private static final DateTimeFormatter DATE_HEURE = DateTimeFormatter.ofPattern("dd/MM/yyyy HH:mm");
    private static final DateTimeFormatter DATE = DateTimeFormatter.ofPattern("dd/MM/yyyy");

    private Ui() {}

    /** Montant triable par valeur mais affiche "12 500 FCFA". */
    record Montant(BigDecimal valeur) implements Comparable<Montant> {
        @Override public int compareTo(Montant o) { return valeur.compareTo(o.valeur); }
        @Override public String toString() { return Formats.montant(valeur); }
    }

    /** Date triable chronologiquement mais affichee jj/mm/aaaa. */
    record Date(LocalDateTime valeur, boolean heure) implements Comparable<Date> {
        @Override public int compareTo(Date o) { return valeur.compareTo(o.valeur); }
        @Override public String toString() { return valeur.format(heure ? DATE_HEURE : DATE); }
    }

    /** Execute le travail dans un SwingWorker (l'interface ne gele pas) ; les erreurs deviennent des messages. */
    static <T> void async(Component parent, Supplier<T> travail, java.util.function.Consumer<T> succes) {
        new SwingWorker<T, Void>() {
            @Override protected T doInBackground() { return travail.get(); }
            @Override protected void done() {
                try {
                    succes.accept(get());
                } catch (java.util.concurrent.ExecutionException e) {
                    erreur(parent, e.getCause());
                } catch (InterruptedException e) {
                    Thread.currentThread().interrupt();
                }
            }
        }.execute();
    }

    static void erreur(Component parent, Throwable t) {
        String message;
        if (t instanceof DonneeInvalideException d) message = d.getMessage();
        else if (t instanceof MarcheException m) message = m.getMessage();
        else message = "Une erreur technique est survenue. Reessayez ; si cela persiste, contactez le support.";
        if (!(t instanceof MarcheException)) t.printStackTrace();
        JOptionPane.showMessageDialog(parent, message, "Operation impossible", JOptionPane.WARNING_MESSAGE);
    }

    static void info(Component parent, String message) {
        JOptionPane.showMessageDialog(parent, message, "Information", JOptionPane.INFORMATION_MESSAGE);
    }

    static boolean confirmer(Component parent, String question) {
        return JOptionPane.showConfirmDialog(parent, question, "Confirmation", JOptionPane.YES_NO_OPTION) == JOptionPane.YES_OPTION;
    }

    /**
     * Modele de tableau non editable. Les chaines "12 500 FCFA" et les dates ajoutees par addRow sont
     * converties en objets comparables : un clic sur l'en-tete trie par valeur et non par texte.
     */
    static DefaultTableModel modele(String... colonnes) {
        return new DefaultTableModel(colonnes, 0) {
            @Override public boolean isCellEditable(int r, int c) { return false; }

            @Override public void addRow(Object[] ligne) {
                Object[] v = ligne.clone();
                for (int i = 0; i < v.length; i++) {
                    if (v[i] instanceof String s && s.endsWith(" FCFA")) {
                        try { v[i] = new Montant(new BigDecimal(s.substring(0, s.length() - 5).replace(" ", "").replace(' ', ' ').replace(" ", ""))); }
                        catch (NumberFormatException ignore) { /* texte libre : laisse tel quel */ }
                    } else if (v[i] instanceof String s && s.matches("\\d{2}/\\d{2}/\\d{4}( \\d{2}:\\d{2})?")) {
                        boolean h = s.length() > 10;
                        v[i] = new Date(LocalDateTime.parse(h ? s : s + " 00:00", DATE_HEURE), h);
                    }
                }
                super.addRow(v);
            }

            @Override public Class<?> getColumnClass(int c) {
                for (int r = 0; r < getRowCount(); r++) {
                    Object o = getValueAt(r, c);
                    if (o != null) return o.getClass();
                }
                return Object.class;
            }
        };
    }

    /** Tableau triable (clic sur l'en-tete), montants et nombres alignes a droite. */
    static JTable table(DefaultTableModel modele) {
        JTable t = new JTable(modele);
        t.setAutoCreateRowSorter(true);
        t.setRowHeight(24);
        t.setFillsViewportHeight(true);
        DefaultTableCellRenderer droite = new DefaultTableCellRenderer();
        droite.setHorizontalAlignment(SwingConstants.RIGHT);
        t.setDefaultRenderer(Montant.class, droite);
        t.setDefaultRenderer(Long.class, droite);
        t.setDefaultRenderer(Integer.class, droite);
        return t;
    }

    /** Ligne selectionnee dans le modele (le tri change l'ordre affiche) ; -1 si aucune. */
    static int ligne(JTable t) {
        int v = t.getSelectedRow();
        return v < 0 ? -1 : t.convertRowIndexToModel(v);
    }
}
