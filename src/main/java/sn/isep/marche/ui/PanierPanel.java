package sn.isep.marche.ui;

import java.awt.BorderLayout;
import java.awt.FlowLayout;
import java.util.List;
import javax.swing.JButton;
import javax.swing.JComboBox;
import javax.swing.JLabel;
import javax.swing.JOptionPane;
import javax.swing.JPanel;
import javax.swing.JScrollPane;
import javax.swing.JSpinner;
import javax.swing.JTable;
import javax.swing.JTextField;
import javax.swing.SpinnerNumberModel;
import javax.swing.border.EmptyBorder;
import javax.swing.table.DefaultTableModel;
import sn.isep.marche.modele.Commande;
import sn.isep.marche.modele.Records.Adresse;
import sn.isep.marche.modele.Records.LignePanier;
import sn.isep.marche.service.Services;
import sn.isep.marche.util.Formats;

/** Panier, adresses de livraison et validation de la commande (EF-04, EF-16, EF-17). Le paiement vient au jalon 3. */
final class PanierPanel extends JPanel implements Main.Rafraichissable {
    private final DefaultTableModel modele = Ui.modele("Offre", "Article", "Quantite", "Prix unitaire", "Sous-total");
    private final JTable table = new JTable(modele);
    private final JLabel total = new JLabel("Total : 0 FCFA");
    private final JComboBox<Adresse> adresses = new JComboBox<>();

    PanierPanel(java.awt.Component parent) {
        super(new BorderLayout(6, 6));
        setBorder(new EmptyBorder(8, 8, 8, 8));
        add(new JScrollPane(table), BorderLayout.CENTER);

        JPanel actions = new JPanel(new FlowLayout(FlowLayout.LEFT, 6, 4));
        JSpinner quantite = new JSpinner(new SpinnerNumberModel(1, 0, 99, 1));
        JButton modifier = new JButton("Changer la quantite");
        modifier.addActionListener(e -> {
            Long id = ligne();
            if (id != null) Ui.async(this, () -> { Services.PANIER.modifier(id, (Integer) quantite.getValue()); return true; }, ok -> rafraichir());
        });
        JButton retirer = new JButton("Retirer");
        retirer.addActionListener(e -> {
            Long id = ligne();
            if (id != null) Ui.async(this, () -> { Services.PANIER.retirer(id); return true; }, ok -> rafraichir());
        });
        actions.add(new JLabel("Quantite")); actions.add(quantite); actions.add(modifier); actions.add(retirer);

        JPanel livraison = new JPanel(new FlowLayout(FlowLayout.LEFT, 6, 4));
        livraison.add(new JLabel("Livraison"));
        livraison.add(adresses);
        JButton nouvelle = new JButton("Nouvelle adresse");
        nouvelle.addActionListener(e -> nouvelleAdresse());
        livraison.add(nouvelle);
        JButton commander = new JButton("Valider la commande");
        commander.addActionListener(e -> commander());
        livraison.add(commander);

        JPanel sud = new JPanel(new BorderLayout());
        JPanel lignes = new JPanel(new BorderLayout());
        lignes.add(actions, BorderLayout.WEST);
        lignes.add(total, BorderLayout.EAST);
        sud.add(lignes, BorderLayout.NORTH);
        sud.add(livraison, BorderLayout.SOUTH);
        add(sud, BorderLayout.SOUTH);
    }

    @Override public void rafraichir() {
        Ui.async(this, () -> new Object[] {Services.PANIER.contenu(), Services.AUTH.mesAdresses()}, r -> {
            @SuppressWarnings("unchecked") List<LignePanier> lignes = (List<LignePanier>) r[0];
            @SuppressWarnings("unchecked") List<Adresse> liste = (List<Adresse>) r[1];
            modele.setRowCount(0);
            java.math.BigDecimal somme = java.math.BigDecimal.ZERO;
            for (LignePanier l : lignes) {
                modele.addRow(new Object[] {l.offreId(), l.libelle(), l.quantite(), Formats.montant(l.prix()), Formats.montant(l.sousTotal())});
                somme = somme.add(l.sousTotal());
            }
            total.setText("Total : " + Formats.montant(somme));
            adresses.removeAllItems();
            liste.forEach(adresses::addItem);
        });
    }

    private Long ligne() {
        int i = table.getSelectedRow();
        if (i < 0) { Ui.info(this, "Selectionnez une ligne du panier."); return null; }
        return (Long) modele.getValueAt(i, 0);
    }

    private void nouvelleAdresse() {
        JTextField libelle = new JTextField("Domicile"), rue = new JTextField(), ville = new JTextField();
        Object[] champs = {"Libelle", libelle, "Rue", rue, "Ville", ville};
        if (JOptionPane.showConfirmDialog(this, champs, "Nouvelle adresse", JOptionPane.OK_CANCEL_OPTION) == JOptionPane.OK_OPTION) {
            Ui.async(this, () -> { Services.AUTH.ajouterAdresse(libelle.getText(), rue.getText(), ville.getText(), false); return true; },
                ok -> rafraichir());
        }
    }

    private void commander() {
        Adresse a = (Adresse) adresses.getSelectedItem();
        if (a == null) { Ui.info(this, "Ajoutez d'abord une adresse de livraison."); return; }
        Ui.async(this, () -> Services.COMMANDES.validerPanier(a.id()), (Commande cmd) -> {
            Ui.info(this, "Commande " + cmd.getId() + " creee : " + Formats.montant(cmd.getTotal())
                + ".\nLe stock est reserve 15 minutes. Le paiement sera disponible au jalon 3.");
            rafraichir();
        });
    }
}
