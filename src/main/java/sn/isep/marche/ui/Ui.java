package sn.isep.marche.ui;

import java.awt.Component;
import java.util.function.Supplier;
import javax.swing.JOptionPane;
import javax.swing.SwingWorker;
import javax.swing.table.DefaultTableModel;
import sn.isep.marche.modele.MarcheException;
import sn.isep.marche.modele.MarcheException.DonneeInvalideException;

/** Aides communes : travail hors du thread graphique, messages d'erreur lisibles, tableaux non editables. */
final class Ui {
    private Ui() {}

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

    static DefaultTableModel modele(String... colonnes) {
        return new DefaultTableModel(colonnes, 0) {
            @Override public boolean isCellEditable(int r, int c) { return false; }
        };
    }
}
