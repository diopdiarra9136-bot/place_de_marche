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
import sn.isep.marche.modele.Enums.StatutCommande;
import sn.isep.marche.modele.LigneCommande;
import sn.isep.marche.modele.SousCommande;
import sn.isep.marche.service.Services;
import sn.isep.marche.util.Formats;

/** Historique, detail, paiement differe, annulation, suivi des colis et avis (EF-18, EF-19, EF-27, EF-28). */
final class CommandesPanel extends JPanel implements Main.Rafraichissable {
    private final DefaultTableModel modele = Ui.modele("N°", "Date", "Statut", "Total", "Sous-commandes");
    private final JTable table = Ui.table(modele);
    private final List<Commande> commandes = new ArrayList<>();

    CommandesPanel(java.awt.Component parent) {
        super(new BorderLayout(6, 6));
        setBorder(new EmptyBorder(8, 8, 8, 8));
        add(new JScrollPane(table), BorderLayout.CENTER);
        JPanel actions = new JPanel(new FlowLayout(FlowLayout.LEFT, 6, 4));
        JButton detail = bouton("Detail et suivi", this::detail);
        JButton payer = bouton("Payer", this::payer);
        JButton annuler = bouton("Annuler", this::annuler);
        JButton avis = bouton("Donner un avis", this::avis);
        JButton facture = bouton("Facture (apercu)", this::facture);
        JButton maj = bouton("Actualiser", this::rafraichir);
        for (JButton b : new JButton[] {detail, payer, annuler, avis, facture, maj}) actions.add(b);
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
        int i = Ui.ligne(table);
        if (i < 0) { Ui.info(this, "Selectionnez une commande."); return null; }
        return commandes.get(i);
    }

    private void detail() {
        Commande c = choisie();
        if (c == null) return;
        Ui.async(this, () -> {
            StringBuilder sb = new StringBuilder("Commande " + c.getId() + " - " + c.getStatut() + " - " + Formats.montant(c.getTotal()) + "\n\n");
            for (SousCommande sc : c.getSousCommandes()) {
                sb.append("Vendeur ").append(sc.getNomBoutique()).append(" (sous-commande ").append(sc.getId()).append(", ")
                    .append(sc.getStatut()).append(")\n");
                for (LigneCommande l : sc.getLignes()) {
                    sb.append("   ligne ").append(l.getId()).append(" : ").append(l.getLibelle()).append(" x").append(l.getQuantite())
                        .append(" a ").append(Formats.montant(l.getPrixUnitaire())).append('\n');
                }
                Services.LIVRAISON.suivi(sc.getId()).forEach(e ->
                    sb.append("   suivi : ").append(e.type()).append(" le ").append(Formats.dateHeure(e.date())).append('\n'));
            }
            return sb.toString();
        }, texte -> JOptionPane.showMessageDialog(this, new JScrollPane(new JTextArea(texte, 16, 60)), "Detail", JOptionPane.PLAIN_MESSAGE));
    }

    private void payer() {
        Commande c = choisie();
        if (c == null) return;
        if (c.getStatut() != StatutCommande.EN_ATTENTE) { Ui.info(this, "Cette commande n'est pas en attente de paiement."); return; }
        String carte = JOptionPane.showInputDialog(this, "Numero de carte (mode test)", "Paiement", JOptionPane.QUESTION_MESSAGE);
        if (carte == null) return;
        Ui.async(this, () -> Services.PAIEMENTS.payer(c.getId(), carte), p -> {
            Ui.info(this, "Resultat du paiement : " + p.statutPaiement());
            rafraichir();
        });
    }

    private void facture() {
        Commande c = choisie();
        if (c == null) return;
        Ui.async(this, () -> Services.DOCUMENTS.facture(c.getId()), doc -> ApercuImpression.afficher(this, doc));
    }

    private void annuler() {
        Commande c = choisie();
        if (c == null) return;
        if (!Ui.confirmer(this, "Annuler la commande " + c.getId() + " ? Si elle est payee, vous serez rembourse.")) return;
        Ui.async(this, () -> Services.COMMANDES.annuler(c.getId()), x -> { Ui.info(this, "Commande annulee."); rafraichir(); });
    }

    private void avis() {
        Commande c = choisie();
        if (c == null) return;
        List<LigneCommande> lignes = new ArrayList<>();
        c.getSousCommandes().forEach(sc -> lignes.addAll(sc.getLignes()));
        if (lignes.isEmpty()) return;
        LigneCommande l = (LigneCommande) JOptionPane.showInputDialog(this, "Article a noter (doit etre livre)", "Avis",
            JOptionPane.QUESTION_MESSAGE, null, lignes.toArray(), lignes.get(0));
        if (l == null) return;
        String note = JOptionPane.showInputDialog(this, "Note de 1 a 5");
        if (note == null) return;
        String commentaire = JOptionPane.showInputDialog(this, "Commentaire (facultatif)");
        Ui.async(this, () -> {
            Services.LIVRAISON.donnerAvis(l.getId(), Integer.parseInt(note.trim()), commentaire);
            return true;
        }, ok -> Ui.info(this, "Merci pour votre avis."));
    }
}
