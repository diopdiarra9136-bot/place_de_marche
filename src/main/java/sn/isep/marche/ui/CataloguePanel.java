package sn.isep.marche.ui;

import java.awt.BorderLayout;
import java.awt.FlowLayout;
import java.math.BigDecimal;
import java.util.Map;
import javax.swing.JButton;
import javax.swing.JCheckBox;
import javax.swing.JComboBox;
import javax.swing.JLabel;
import javax.swing.JPanel;
import javax.swing.JScrollPane;
import javax.swing.JSpinner;
import javax.swing.JTable;
import javax.swing.JTextArea;
import javax.swing.JTextField;
import javax.swing.SpinnerNumberModel;
import javax.swing.border.EmptyBorder;
import javax.swing.table.DefaultTableModel;
import sn.isep.marche.modele.Categorie;
import sn.isep.marche.modele.MarcheException.DonneeInvalideException;
import sn.isep.marche.modele.Recherche.Critere;
import sn.isep.marche.modele.Recherche.Resultat;
import sn.isep.marche.modele.Recherche.ResultatOffre;
import sn.isep.marche.modele.Recherche.Tri;
import sn.isep.marche.service.CatalogueService.FicheProduit;
import sn.isep.marche.service.Services;
import sn.isep.marche.util.Formats;

/** Recherche a facettes (EF-09 a EF-12) et fiche produit. Ajout au panier si connecte. */
final class CataloguePanel extends JPanel {
    private final boolean peutAcheter;
    private final PanierPanel panier;
    private final JTextField texte = new JTextField(16);
    private final JComboBox<Object> categorie = new JComboBox<>();
    private final JTextField prixMin = new JTextField(6);
    private final JTextField prixMax = new JTextField(6);
    private final JTextField marque = new JTextField(10);
    private final JCheckBox dispo = new JCheckBox("En stock");
    private final JComboBox<Tri> tri = new JComboBox<>(Tri.values());
    private final DefaultTableModel modele = Ui.modele("Offre", "Produit", "Marque", "Vendeur", "Etat", "Prix", "Stock", "Note");
    private final JTable table = Ui.table(modele);
    private final JTextArea facettes = new JTextArea(8, 22);
    private final JLabel pied = new JLabel(" ");
    private int page = 0;
    private Resultat dernier;

    CataloguePanel(boolean peutAcheter, PanierPanel panier) {
        super(new BorderLayout(6, 6));
        this.peutAcheter = peutAcheter;
        this.panier = panier;
        setBorder(new EmptyBorder(8, 8, 8, 8));

        JPanel filtres = new JPanel(new FlowLayout(FlowLayout.LEFT, 6, 4));
        filtres.add(new JLabel("Recherche"));
        filtres.add(texte);
        filtres.add(new JLabel("Categorie"));
        filtres.add(categorie);
        filtres.add(new JLabel("Prix"));
        filtres.add(prixMin);
        filtres.add(new JLabel("a"));
        filtres.add(prixMax);
        filtres.add(new JLabel("Marque"));
        filtres.add(marque);
        filtres.add(dispo);
        filtres.add(tri);
        JButton chercher = new JButton("Rechercher");
        chercher.addActionListener(e -> { page = 0; lancer(); });
        filtres.add(chercher);
        add(filtres, BorderLayout.NORTH);

        table.setAutoCreateRowSorter(false);
        add(new JScrollPane(table), BorderLayout.CENTER);

        facettes.setEditable(false);
        JPanel droite = new JPanel(new BorderLayout());
        droite.add(new JLabel("Facettes (nombre de resultats)"), BorderLayout.NORTH);
        droite.add(new JScrollPane(facettes), BorderLayout.CENTER);
        add(droite, BorderLayout.EAST);

        JPanel bas = new JPanel(new FlowLayout(FlowLayout.LEFT, 6, 4));
        JButton prec = new JButton("< Precedent");
        JButton suiv = new JButton("Suivant >");
        prec.addActionListener(e -> { if (page > 0) { page--; lancer(); } });
        suiv.addActionListener(e -> { if (dernier != null && page + 1 < dernier.nombrePages()) { page++; lancer(); } });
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

        categorie.addItem("(toutes)");
        Ui.async(this, () -> Services.CATALOGUE.categories(), cats -> cats.forEach(categorie::addItem));
        lancer();
    }

    private Critere critere() {
        Critere k = new Critere();
        k.texte = texte.getText();
        if (categorie.getSelectedItem() instanceof Categorie c) k.categorieIds.add(c.getId());
        k.prixMin = decimal("Prix minimum", prixMin.getText());
        k.prixMax = decimal("Prix maximum", prixMax.getText());
        k.marque = marque.getText();
        k.disponibleSeulement = dispo.isSelected();
        k.tri = (Tri) tri.getSelectedItem();
        k.page = page;
        k.taille = 20;
        return k;
    }

    private static BigDecimal decimal(String champ, String valeur) {
        if (valeur == null || valeur.isBlank()) return null;
        try { return new BigDecimal(valeur.trim().replace(',', '.')); }
        catch (NumberFormatException e) { throw new DonneeInvalideException(champ, champ + " invalide."); }
    }

    private void lancer() {
        Critere k;
        try { k = critere(); } catch (DonneeInvalideException e) { Ui.erreur(this, e); return; }
        Ui.async(this, () -> Services.RECHERCHE.rechercher(k), this::afficher);
    }

    private void afficher(Resultat r) {
        dernier = r;
        modele.setRowCount(0);
        for (ResultatOffre o : r.offres()) {
            modele.addRow(new Object[] {o.offreId(), o.nomProduit(), o.marque(), o.nomBoutique(), o.etat(),
                Formats.montant(o.prix()), o.stockDisponible(), o.noteMoyenne()});
        }
        StringBuilder sb = new StringBuilder();
        for (Map.Entry<String, Map<String, Long>> f : r.facettes().entrySet()) {
            if (f.getValue().isEmpty()) continue;
            sb.append(f.getKey()).append('\n');
            f.getValue().forEach((v, n) -> sb.append("  ").append(v).append(" (").append(n).append(")\n"));
        }
        facettes.setText(sb.toString());
        facettes.setCaretPosition(0);
        pied.setText(r.total() + " resultat(s) - page " + (r.page() + 1) + "/" + r.nombrePages());
    }

    private Long offreSelectionnee() {
        int ligne = Ui.ligne(table);
        if (ligne < 0) { Ui.info(this, "Selectionnez d'abord une offre dans la liste."); return null; }
        return (Long) modele.getValueAt(ligne, 0);
    }

    private void ajouter(int quantite) {
        Long id = offreSelectionnee();
        if (id == null) return;
        Ui.async(this, () -> { Services.PANIER.ajouter(id, quantite); return true; },
            ok -> { Ui.info(this, "Article ajoute au panier."); if (panier != null) panier.rafraichir(); });
    }

    private void voirFiche() {
        int ligne = Ui.ligne(table);
        if (ligne < 0) { Ui.info(this, "Selectionnez d'abord une offre dans la liste."); return; }
        String nom = (String) modele.getValueAt(ligne, 1);
        long offreId = (Long) modele.getValueAt(ligne, 0);
        ResultatOffre choisie = dernier.offres().stream().filter(o -> o.offreId() == offreId).findFirst().orElseThrow();
        Ui.async(this, () -> Services.CATALOGUE.fiche(choisie.produitId()), (FicheProduit f) -> {
            StringBuilder sb = new StringBuilder();
            sb.append(f.produit().getNom()).append("\n").append(f.produit().getDescription()).append("\n\n");
            f.produit().getAttributs().forEach((k, v) -> sb.append(k).append(" : ").append(v).append('\n'));
            sb.append("\nOffres disponibles :\n");
            f.offres().forEach(o -> sb.append("  - ").append(o.getNomBoutique()).append(" (").append(o.getEtat()).append(") ")
                .append(Formats.montant(o.getPrix())).append(" - stock ").append(o.stockDisponible()).append('\n'));
            sb.append("\nAvis recents : ").append(f.avis().isEmpty() ? "aucun" : "").append('\n');
            f.avis().forEach(a -> sb.append("  ").append(a.note()).append("/5 ").append(a.commentaire() == null ? "" : a.commentaire()).append('\n'));
            javax.swing.JOptionPane.showMessageDialog(this, new JScrollPane(new JTextArea(sb.toString(), 16, 50)), nom,
                javax.swing.JOptionPane.PLAIN_MESSAGE);
        });
    }
}
