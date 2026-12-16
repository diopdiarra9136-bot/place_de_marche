package sn.isep.marche.ui;

import java.awt.BorderLayout;
import java.awt.FlowLayout;
import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.List;
import javax.swing.JButton;
import javax.swing.JLabel;
import javax.swing.JOptionPane;
import javax.swing.JPanel;
import javax.swing.JScrollPane;
import javax.swing.JTable;
import javax.swing.border.EmptyBorder;
import javax.swing.table.DefaultTableModel;
import sn.isep.marche.modele.Boutique;
import sn.isep.marche.modele.Categorie;
import sn.isep.marche.service.ReleveService.TableauAdmin;
import sn.isep.marche.service.Services;
import sn.isep.marche.util.Formats;

/** Administrateur : moderation des boutiques, commissions, categories (EF-03, EF-05, RG-08, EF-31). */
final class AdminPanel extends JPanel {
    private final DefaultTableModel modele = Ui.modele("N°", "Boutique", "Statut", "Taux propre");
    private final JTable table = Ui.table(modele);
    private final List<Boutique> liste = new ArrayList<>();
    private final JLabel tableau = new JLabel(" ");

    AdminPanel(java.awt.Component parent) {
        super(new BorderLayout(6, 6));
        setBorder(new EmptyBorder(8, 8, 8, 8));
        add(tableau, BorderLayout.NORTH);
        add(new JScrollPane(table), BorderLayout.CENTER);
        JPanel actions = new JPanel(new FlowLayout(FlowLayout.LEFT, 6, 4));
        actions.add(bouton("Valider", () -> agir(id -> Services.BOUTIQUES.valider(id))));
        actions.add(bouton("Suspendre", this::suspendre));
        actions.add(bouton("Reactiver", () -> agir(id -> Services.BOUTIQUES.reactiver(id))));
        actions.add(bouton("Taux de la boutique", this::tauxBoutique));
        actions.add(bouton("Nouvelle categorie", this::categorie));
        actions.add(bouton("Taux d'une categorie", this::tauxCategorie));
        actions.add(bouton("Actualiser", this::rafraichir));
        add(actions, BorderLayout.SOUTH);
        rafraichir();
    }

    private JButton bouton(String t, Runnable r) { JButton b = new JButton(t); b.addActionListener(e -> r.run()); return b; }

    private void rafraichir() {
        Ui.async(this, () -> new Object[] {Services.BOUTIQUES.lister(null), Services.RELEVES.tableauAdmin()}, r -> {
            @SuppressWarnings("unchecked") List<Boutique> l = (List<Boutique>) r[0];
            TableauAdmin t = (TableauAdmin) r[1];
            liste.clear();
            liste.addAll(l);
            modele.setRowCount(0);
            for (Boutique b : l) {
                modele.addRow(new Object[] {b.getId(), b.getNom(), b.getStatut(),
                    b.getTauxCommission() == null ? "(defaut)" : b.getTauxCommission().multiply(BigDecimal.valueOf(100)).stripTrailingZeros().toPlainString() + " %"});
            }
            tableau.setText("Boutiques a valider : " + t.boutiquesAValider() + "   |   Commissions percues : " + Formats.montant(t.commissionsPercues()));
        });
    }

    private Boutique choisie() {
        int i = Ui.ligne(table);
        if (i < 0) { Ui.info(this, "Selectionnez une boutique."); return null; }
        return liste.get(i);
    }

    private void agir(java.util.function.Consumer<Long> action) {
        Boutique b = choisie();
        if (b == null) return;
        Ui.async(this, () -> { action.accept(b.getId()); return true; }, ok -> rafraichir());
    }

    private void suspendre() {
        Boutique b = choisie();
        if (b == null) return;
        if (!Ui.confirmer(this, "Suspendre la boutique \"" + b.getNom() + "\" ? Toutes ses offres seront desactivees.")) return;
        Ui.async(this, () -> { Services.BOUTIQUES.suspendre(b.getId()); return true; }, ok -> rafraichir());
    }

    private static BigDecimal pourcentage(String saisie) {
        if (saisie == null || saisie.isBlank()) return null;
        return new BigDecimal(saisie.trim().replace(',', '.')).divide(BigDecimal.valueOf(100));
    }

    private void tauxBoutique() {
        Boutique b = choisie();
        if (b == null) return;
        String s = JOptionPane.showInputDialog(this, "Taux de commission en % (vide pour retirer le taux propre)");
        if (s == null) return;
        Ui.async(this, () -> { Services.BOUTIQUES.definirTauxVendeur(b.getId(), pourcentage(s)); return true; }, ok -> rafraichir());
    }

    private void categorie() {
        String nom = JOptionPane.showInputDialog(this, "Nom de la categorie");
        if (nom == null) return;
        Categorie parent = (Categorie) JOptionPane.showInputDialog(this, "Categorie parente", "Nouvelle categorie",
            JOptionPane.QUESTION_MESSAGE, null, avecAucune(), null);
        Long parentId = parent == null || parent.getId() == null ? null : parent.getId();
        Ui.async(this, () -> Services.CATALOGUE.creerCategorie(nom, parentId, null), c -> Ui.info(this, "Categorie creee."));
    }

    private void tauxCategorie() {
        Categorie c = (Categorie) JOptionPane.showInputDialog(this, "Categorie", "Taux de commission",
            JOptionPane.QUESTION_MESSAGE, null, Services.CATALOGUE.categories().toArray(), null);
        if (c == null) return;
        String s = JOptionPane.showInputDialog(this, "Taux en % (vide pour retirer)");
        if (s == null) return;
        Ui.async(this, () -> { Services.CATALOGUE.definirTauxCategorie(c.getId(), pourcentage(s)); return true; }, ok -> Ui.info(this, "Taux enregistre."));
    }

    private static Categorie[] avecAucune() {
        List<Categorie> l = new ArrayList<>();
        l.add(new Categorie(null, "(aucune : categorie racine)", null, null));
        l.addAll(Services.CATALOGUE.categories());
        return l.toArray(new Categorie[0]);
    }
}
