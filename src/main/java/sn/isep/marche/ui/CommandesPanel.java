package sn.isep.marche.ui;

import java.awt.BorderLayout;
import java.awt.FlowLayout;
import java.util.ArrayList;
import java.util.List;
import javax.swing.JButton;
import javax.swing.JOptionPane;
import javax.swing.JPanel;
import javax.swing.JScrollPane;
import javax.swing.JTable;
import javax.swing.JTextArea;
import javax.swing.border.EmptyBorder;
import javax.swing.table.DefaultTableModel;
import sn.isep.marche.modele.Commande;
import sn.isep.marche.modele.LigneCommande;
import sn.isep.marche.modele.SousCommande;
import sn.isep.marche.service.Services;
import sn.isep.marche.util.Formats;

/** Historique, detail et annulation des commandes du client (EF-18, EF-19). */
final class CommandesPanel extends JPanel implements Main.Rafraichissable {
    private final DefaultTableModel modele = Ui.modele("N°", "Date", "Statut", "Total", "Sous-commandes");
    private final JTable table = new JTable(modele);
    private final List<Commande> commandes = new ArrayList<>();

    CommandesPanel(java.awt.Component parent) {
        super(new BorderLayout(6, 6));
        setBorder(new EmptyBorder(8, 8, 8, 8));
        add(new JScrollPane(table), BorderLayout.CENTER);
        JPanel actions = new JPanel(new FlowLayout(FlowLayout.LEFT, 6, 4));
        actions.add(bouton("Detail", this::detail));
        actions.add(bouton("Annuler la commande", this::annuler));
        actions.add(bouton("Actualiser", this::rafraichir));
        add(actions, BorderLayout.SOUTH);
        rafraichir();
    }

    private JButton bouton(String texte, Runnable action) {
        JButton b = new JButton(texte);
        b.addActionListener(e -> action.run());
        return b;
    }

    @Override public void rafraichir() {
        Ui.async(this, () -> Services.COMMANDES.mesCommandes(0, 50), liste -> {
            commandes.clear();
            commandes.addAll(liste);
            modele.setRowCount(0);
            for (Commande c : liste) {
                modele.addRow(new Object[] {c.getId(), Formats.dateHeure(c.getDateCreation()), c.getStatut(),
                    Formats.montant(c.getTotal()), c.getSousCommandes().size()});
            }
        });
    }

    private Commande choisie() {
        int i = table.getSelectedRow();
        if (i < 0) { Ui.info(this, "Selectionnez une commande."); return null; }
        return commandes.get(i);
    }

    private void detail() {
        Commande c = choisie();
        if (c == null) return;
        StringBuilder sb = new StringBuilder("Commande " + c.getId() + " - " + c.getStatut() + " - " + Formats.montant(c.getTotal()) + "\n\n");
        for (SousCommande sc : c.getSousCommandes()) {
            sb.append("Vendeur ").append(sc.getNomBoutique()).append(" (sous-commande ").append(sc.getId()).append(", ")
                .append(sc.getStatut()).append(")\n");
            for (LigneCommande l : sc.getLignes()) {
                sb.append("   ").append(l.getLibelle()).append(" x").append(l.getQuantite())
                    .append(" a ").append(Formats.montant(l.getPrixUnitaire())).append('\n');
            }
        }
        JOptionPane.showMessageDialog(this, new JScrollPane(new JTextArea(sb.toString(), 16, 60)), "Detail", JOptionPane.PLAIN_MESSAGE);
    }

    private void annuler() {
        Commande c = choisie();
        if (c == null) return;
        if (!Ui.confirmer(this, "Annuler la commande " + c.getId() + " ? Cette action est definitive.")) return;
        Ui.async(this, () -> Services.COMMANDES.annuler(c.getId()), x -> { Ui.info(this, "Commande annulee."); rafraichir(); });
    }
}
