package sn.isep.marche.ui;

import java.awt.BorderLayout;
import java.awt.Color;
import java.awt.Component;
import java.awt.Dimension;
import java.awt.FlowLayout;
import java.awt.Graphics;
import java.awt.Graphics2D;
import java.awt.print.PageFormat;
import java.awt.print.PrinterException;
import java.awt.print.PrinterJob;
import javax.swing.JButton;
import javax.swing.JDialog;
import javax.swing.JLabel;
import javax.swing.JPanel;
import javax.swing.JScrollPane;
import javax.swing.SwingUtilities;
import sn.isep.marche.modele.Document;

/**
 * Apercu avant impression obligatoire (EF-32). Le bouton Imprimer ouvre la boite de dialogue du systeme :
 * choisir "Microsoft Print to PDF" (Windows) ou "CUPS-PDF" enregistre le document en PDF (EF-33).
 * L'impression se deroule dans un SwingWorker : l'ecran ne se fige pas.
 */
final class ApercuImpression extends JDialog {
    private final ModeleImpression modele;
    private final PageFormat format = ModeleImpression.formatA4();
    private final JLabel numero = new JLabel();
    private final Feuille feuille = new Feuille();
    private int page = 0;

    static void afficher(Component parent, Document doc) {
        ApercuImpression d = new ApercuImpression(parent, new ModeleImpression(doc));
        d.setVisible(true);
    }

    private ApercuImpression(Component parent, ModeleImpression modele) {
        super(parent == null ? null : SwingUtilities.getWindowAncestor(parent),
            "Apercu avant impression - " + modele.document().type().titre(), ModalityType.APPLICATION_MODAL);
        this.modele = modele;
        setLayout(new BorderLayout());
        JScrollPane defilement = new JScrollPane(feuille);
        defilement.getViewport().setBackground(new Color(0x9AA3AD));
        add(defilement, BorderLayout.CENTER);

        JPanel barre = new JPanel(new FlowLayout(FlowLayout.CENTER, 8, 6));
        JButton precedente = new JButton("< Page precedente");
        JButton suivante = new JButton("Page suivante >");
        JButton imprimer = new JButton("Imprimer / Enregistrer en PDF...");
        JButton fermer = new JButton("Fermer");
        precedente.addActionListener(e -> aller(-1));
        suivante.addActionListener(e -> aller(1));
        imprimer.addActionListener(e -> imprimer());
        fermer.addActionListener(e -> dispose());
        barre.add(precedente);
        barre.add(numero);
        barre.add(suivante);
        barre.add(imprimer);
        barre.add(fermer);
        add(barre, BorderLayout.SOUTH);
        majNumero();
        setSize(680, 820);
        setLocationRelativeTo(parent);
    }

    private void aller(int delta) {
        int n = modele.nombrePages(format);
        page = Math.max(0, Math.min(n - 1, page + delta));
        majNumero();
        feuille.repaint();
    }

    private void majNumero() { numero.setText("Page " + (page + 1) + " / " + modele.nombrePages(format)); }

    private void imprimer() {
        PrinterJob job = PrinterJob.getPrinterJob();
        job.setJobName(modele.document().numero());
        job.setPrintable(modele, job.validatePage(format));
        if (!job.printDialog()) return;                       // l'utilisateur a annule
        Ui.async(this, () -> {
            try {
                job.print();
            } catch (PrinterException e) {
                throw new sn.isep.marche.modele.MarcheException("Impression impossible : " + e.getMessage(), e);
            }
            return true;
        }, ok -> Ui.info(this, "Document envoye a l'imprimante."));
    }

    /** Une feuille A4 blanche sur fond gris, dessinee par le meme modele que l'impression. */
    private final class Feuille extends JPanel {
        Feuille() { setPreferredSize(new Dimension((int) format.getWidth() + 40, (int) format.getHeight() + 40)); }

        @Override protected void paintComponent(Graphics g) {
            super.paintComponent(g);
            Graphics2D g2 = (Graphics2D) g.create();
            g2.translate(20, 20);
            g2.setColor(Color.WHITE);
            g2.fillRect(0, 0, (int) format.getWidth(), (int) format.getHeight());
            g2.setColor(Color.DARK_GRAY);
            g2.drawRect(0, 0, (int) format.getWidth(), (int) format.getHeight());
            modele.print(g2, format, page);
            g2.dispose();
        }
    }
}
