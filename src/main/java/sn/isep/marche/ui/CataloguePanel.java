package sn.isep.marche.ui;

import java.awt.BorderLayout;
import java.awt.FlowLayout;
import javax.swing.JButton;
import javax.swing.JLabel;
import javax.swing.JOptionPane;
import javax.swing.JPanel;
import javax.swing.JScrollPane;
import javax.swing.JSpinner;
import javax.swing.JTable;
import javax.swing.JTextArea;
import javax.swing.SpinnerNumberModel;
import javax.swing.border.EmptyBorder;
import javax.swing.table.DefaultTableModel;
import sn.isep.marche.modele.Offre;
import sn.isep.marche.service.CatalogueService.FicheProduit;
import sn.isep.marche.service.Services;
import sn.isep.marche.util.Formats;

/**
 * Catalogue de base (module B) : liste paginee des offres en vente, fiche produit, ajout au panier.
 * La recherche a facettes (module C) remplacera ce panneau au jalon 3.
 */
final class CataloguePanel extends JPanel {
    private static final int TAILLE = 20;
    private final PanierPanel panier;
    private final DefaultTableModel modele = Ui.modele("Offre", "Produit", "Vendeur", "Etat", "Prix", "Stock");
    private final JTable table = new JTable(modele);
    private final java.util.List<Offre> offres = new java.util.ArrayList<>();
    private final JLabel pied = new JLabel(" ");
    private int page = 0;

    CataloguePanel(boolean peutAcheter, PanierPanel panier) {
        super(new BorderLayout(6, 6));
        this.panier = panier;
        setBorder(new EmptyBorder(8, 8, 8, 8));
        add(new JScrollPane(table), BorderLayout.CENTER);

        JPanel bas = new JPanel(new FlowLayout(FlowLayout.LEFT, 6, 4));
        JButton prec = new JButton("< Precedent");
        JButton suiv = new JButton("Suivant >");
        prec.addActionListener(e -> { if (page > 0) { page--; charger(); } });
        suiv.addActionListener(e -> { page++; charger(); });
        JButton fiche = new JButton("Voir la fiche");
        fiche.addActionListener(e -> voirFiche());
        bas.add(prec); bas.add(suiv); bas.add(pied); bas.add(fiche);
        if (peutAcheter) {
            JSpinner quantite = new JSpinner(new SpinnerNumberModel(1, 1, 99, 1));
            JButton ajouter = new JButton("Ajouter au panier");
            ajouter.addActionListener(e -> ajouter((Integer) quantite.getValue()));
            bas.add(new JLabel("Quantite")); bas.add(quantite); bas.add(ajouter);
        }
        add(bas, BorderLayout.SOUTH);
        charger();
    }

    private void charger() {
        int demandee = page;
        Ui.async(this, () -> Services.CATALOGUE.parcourir(demandee, TAILLE), liste -> {
            if (liste.isEmpty() && demandee > 0) { page = demandee - 1; pied.setText("Derniere page atteinte."); return; }
            offres.clear();
            offres.addAll(liste);
            modele.setRowCount(0);
            for (Offre o : liste) {
                modele.addRow(new Object[] {o.getId(), o.getNomProduit(), o.getNomBoutique(), o.getEtat(),
                    Formats.montant(o.getPrix()), o.stockDisponible()});
            }
            pied.setText("Page " + (page + 1) + " - " + liste.size() + " offre(s)");
        });
    }

    private Offre selectionnee() {
        int i = table.getSelectedRow();
        if (i < 0) { Ui.info(this, "Selectionnez d'abord une offre dans la liste."); return null; }
        return offres.get(i);
    }

    private void ajouter(int quantite) {
        Offre o = selectionnee();
        if (o == null) return;
        Ui.async(this, () -> { Services.PANIER.ajouter(o.getId(), quantite); return true; },
            ok -> { Ui.info(this, "Article ajoute au panier."); if (panier != null) panier.rafraichir(); });
    }

    private void voirFiche() {
        Offre o = selectionnee();
        if (o == null) return;
        Ui.async(this, () -> Services.CATALOGUE.fiche(o.getProduitId()), (FicheProduit f) -> {
            StringBuilder sb = new StringBuilder();
            sb.append(f.produit().getNom()).append("\n").append(f.produit().getDescription()).append("\n\n");
            f.produit().getAttributs().forEach((k, v) -> sb.append(k).append(" : ").append(v).append('\n'));
            sb.append("\nOffres disponibles :\n");
            f.offres().forEach(x -> sb.append("  - ").append(x.getNomBoutique()).append(" (").append(x.getEtat()).append(") ")
                .append(Formats.montant(x.getPrix())).append(" - stock ").append(x.stockDisponible()).append('\n'));
            JOptionPane.showMessageDialog(this, new JScrollPane(new JTextArea(sb.toString(), 16, 50)),
                f.produit().getNom(), JOptionPane.PLAIN_MESSAGE);
        });
    }
}
