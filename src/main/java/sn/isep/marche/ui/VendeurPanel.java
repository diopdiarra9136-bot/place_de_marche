package sn.isep.marche.ui;

import java.awt.BorderLayout;
import java.awt.FlowLayout;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import javax.swing.JButton;
import javax.swing.JComboBox;
import javax.swing.JLabel;
import javax.swing.JOptionPane;
import javax.swing.JPanel;
import javax.swing.JScrollPane;
import javax.swing.JTabbedPane;
import javax.swing.JTable;
import javax.swing.JTextField;
import javax.swing.border.EmptyBorder;
import javax.swing.table.DefaultTableModel;
import sn.isep.marche.modele.Categorie;
import sn.isep.marche.modele.Enums.EtatOffre;
import sn.isep.marche.modele.Enums.StatutSousCommande;
import sn.isep.marche.modele.Enums.TypeMouvement;
import sn.isep.marche.modele.Offre;
import sn.isep.marche.modele.Produit;
import sn.isep.marche.modele.Records.Releve;
import sn.isep.marche.modele.SousCommande;
import sn.isep.marche.service.ReleveService.TableauVendeur;
import sn.isep.marche.service.Services;
import sn.isep.marche.util.Formats;

/** Espace vendeur : tableau de bord, offres et stocks, sous-commandes, releve (EF-06 a EF-08, EF-13, EF-15, EF-23, EF-25, EF-31). */
final class VendeurPanel extends JPanel {

    VendeurPanel(java.awt.Component parent) {
        super(new BorderLayout());
        JTabbedPane onglets = new JTabbedPane();
        OffresPanel offres = new OffresPanel();
        SousCommandesPanel sousCommandes = new SousCommandesPanel();
        RelevePanel releve = new RelevePanel();
        onglets.addTab("Tableau de bord", new TableauPanel());
        onglets.addTab("Mes offres", offres);
        onglets.addTab("Sous-commandes", sousCommandes);
        onglets.addTab("Releve", releve);
        onglets.addChangeListener(e -> {
            if (onglets.getSelectedComponent() instanceof Main.Rafraichissable r) r.rafraichir();
        });
        add(onglets);
    }

    // ---------------------------------------------------------------

    private static final class TableauPanel extends JPanel implements Main.Rafraichissable {
        private final JLabel texte = new JLabel(" ");
        TableauPanel() {
            super(new FlowLayout(FlowLayout.LEFT, 16, 16));
            add(texte);
            rafraichir();
        }
        @Override public void rafraichir() {
            Ui.async(this, () -> Services.RELEVES.tableauVendeur(), (TableauVendeur t) -> texte.setText(
                "<html>Sous-commandes a traiter : <b>" + t.sousCommandesATraiter() + "</b><br>Offres sous le seuil d'alerte : <b>"
                + t.offresSousSeuil() + "</b><br>Chiffre d'affaires du mois : <b>" + Formats.montant(t.chiffreAffairesMois()) + "</b></html>"));
        }
    }

    // ---------------------------------------------------------------

    private static final class OffresPanel extends JPanel implements Main.Rafraichissable {
        private final DefaultTableModel modele = Ui.modele("Offre", "Produit", "Etat", "Prix", "Physique", "Reserve", "Disponible", "Seuil", "Active");
        private final JTable table = Ui.table(modele);

        OffresPanel() {
            super(new BorderLayout(6, 6));
            setBorder(new EmptyBorder(8, 8, 8, 8));
            add(new JScrollPane(table), BorderLayout.CENTER);
            JPanel actions = new JPanel(new FlowLayout(FlowLayout.LEFT, 6, 4));
            actions.add(bouton("Nouveau produit", this::nouveauProduit));
            actions.add(bouton("Publier une offre", this::publier));
            actions.add(bouton("Ajuster le stock", this::stock));
            actions.add(bouton("Changer le prix", this::prix));
            actions.add(bouton("Activer / desactiver", this::activation));
            add(actions, BorderLayout.SOUTH);
            rafraichir();
        }

        private JButton bouton(String t, Runnable r) { JButton b = new JButton(t); b.addActionListener(e -> r.run()); return b; }

        @Override public void rafraichir() {
            Ui.async(this, () -> Services.CATALOGUE.mesOffres(0, 50), liste -> {
                modele.setRowCount(0);
                for (Offre o : liste) {
                    modele.addRow(new Object[] {o.getId(), o.getNomProduit(), o.getEtat(), Formats.montant(o.getPrix()),
                        o.getStockPhysique(), o.getStockReserve(), o.stockDisponible(), o.getSeuilAlerte(), o.isActive() ? "oui" : "non"});
                }
            });
        }

        private Long offre() {
            int i = Ui.ligne(table);
            if (i < 0) { Ui.info(this, "Selectionnez une offre."); return null; }
            return (Long) modele.getValueAt(i, 0);
        }

        private void nouveauProduit() {
            JTextField nom = new JTextField(), description = new JTextField(), marque = new JTextField(), attributs = new JTextField();
            JComboBox<Categorie> cat = new JComboBox<>(Services.CATALOGUE.categories().toArray(new Categorie[0]));
            Object[] champs = {"Nom", nom, "Description", description, "Marque", marque, "Categorie", cat,
                "Attributs (cle=valeur, separes par des virgules)", attributs};
            if (JOptionPane.showConfirmDialog(this, champs, "Nouveau produit", JOptionPane.OK_CANCEL_OPTION) != JOptionPane.OK_OPTION) return;
            Map<String, String> attrs = new LinkedHashMap<>();
            for (String paire : attributs.getText().split(",")) {
                String[] kv = paire.split("=", 2);
                if (kv.length == 2 && !kv[0].isBlank()) attrs.put(kv[0].trim(), kv[1].trim());
            }
            Categorie c = (Categorie) cat.getSelectedItem();
            Ui.async(this, () -> Services.CATALOGUE.creerProduit(nom.getText(), description.getText(), marque.getText(), c.getId(), attrs),
                (Produit p) -> Ui.info(this, "Produit cree (n° " + p.getId() + "). Vous pouvez maintenant publier une offre."));
        }

        private void publier() {
            JTextField produit = new JTextField(), prix = new JTextField(), stock = new JTextField("0"), seuil = new JTextField("5");
            JComboBox<EtatOffre> etat = new JComboBox<>(EtatOffre.values());
            Object[] champs = {"N° du produit", produit, "Etat", etat, "Prix (FCFA)", prix, "Stock initial", stock, "Seuil d'alerte", seuil};
            if (JOptionPane.showConfirmDialog(this, champs, "Publier une offre", JOptionPane.OK_CANCEL_OPTION) != JOptionPane.OK_OPTION) return;
            Ui.async(this, () -> Services.CATALOGUE.publierOffre(Long.parseLong(produit.getText().trim()), (EtatOffre) etat.getSelectedItem(),
                    new BigDecimal(prix.getText().trim().replace(',', '.')), Integer.parseInt(stock.getText().trim()),
                    Integer.parseInt(seuil.getText().trim())),
                o -> { Ui.info(this, "Offre publiee."); rafraichir(); });
        }

        private void stock() {
            Long id = offre();
            if (id == null) return;
            JTextField delta = new JTextField("10");
            JComboBox<TypeMouvement> type = new JComboBox<>(new TypeMouvement[] {TypeMouvement.ENTREE, TypeMouvement.SORTIE, TypeMouvement.AJUSTEMENT});
            Object[] champs = {"Variation (negative pour retirer)", delta, "Motif", type};
            if (JOptionPane.showConfirmDialog(this, champs, "Ajuster le stock", JOptionPane.OK_CANCEL_OPTION) != JOptionPane.OK_OPTION) return;
            Ui.async(this, () -> Services.CATALOGUE.ajusterStock(id, Integer.parseInt(delta.getText().trim()), (TypeMouvement) type.getSelectedItem()),
                o -> rafraichir());
        }

        private void prix() {
            Long id = offre();
            if (id == null) return;
            String valeur = JOptionPane.showInputDialog(this, "Nouveau prix (FCFA)");
            if (valeur == null) return;
            Ui.async(this, () -> { Services.CATALOGUE.changerPrix(id, new BigDecimal(valeur.trim().replace(',', '.'))); return true; }, ok -> rafraichir());
        }

        private void activation() {
            Long id = offre();
            if (id == null) return;
            boolean active = "oui".equals(modele.getValueAt(Ui.ligne(table), 8));
            Ui.async(this, () -> { Services.CATALOGUE.changerActivation(id, !active); return true; }, ok -> rafraichir());
        }
    }

    // ---------------------------------------------------------------

    private static final class SousCommandesPanel extends JPanel implements Main.Rafraichissable {
        private final DefaultTableModel modele = Ui.modele("N°", "Commande", "Statut", "Articles", "Net a reverser");
        private final JTable table = Ui.table(modele);
        private final List<SousCommande> liste = new ArrayList<>();

        SousCommandesPanel() {
            super(new BorderLayout(6, 6));
            setBorder(new EmptyBorder(8, 8, 8, 8));
            add(new JScrollPane(table), BorderLayout.CENTER);
            JPanel actions = new JPanel(new FlowLayout(FlowLayout.LEFT, 6, 4));
            actions.add(bouton("Mettre en preparation", () -> agir(id -> Services.COMMANDES.preparer(id))));
            actions.add(bouton("Expedier", () -> agir(id -> Services.LIVRAISON.creerExpedition(id, null, null))));
            actions.add(bouton("Faire avancer le suivi", () -> agir(id -> Services.LIVRAISON.avancerSuivi(id))));
            actions.add(bouton("Bon de preparation", () -> document(Services.DOCUMENTS::bonPreparation)));
            actions.add(bouton("Etiquette", () -> document(Services.DOCUMENTS::etiquette)));
            actions.add(bouton("Actualiser", this::rafraichir));
            add(actions, BorderLayout.SOUTH);
            rafraichir();
        }

        private JButton bouton(String t, Runnable r) { JButton b = new JButton(t); b.addActionListener(e -> r.run()); return b; }

        @Override public void rafraichir() {
            Ui.async(this, () -> Services.COMMANDES.sousCommandesVendeur(null, 0, 50), l -> {
                liste.clear();
                liste.addAll(l);
                modele.setRowCount(0);
                for (SousCommande sc : l) {
                    modele.addRow(new Object[] {sc.getId(), sc.getCommandeId(), sc.getStatut(), sc.getLignes().size(),
                        Formats.montant(sc.totalNet())});
                }
            });
        }

        private void agir(java.util.function.Consumer<Long> action) {
            int i = Ui.ligne(table);
            if (i < 0) { Ui.info(this, "Selectionnez une sous-commande."); return; }
            long id = liste.get(i).getId();
            Ui.async(this, () -> { action.accept(id); return true; }, ok -> rafraichir());
        }

        /** Construit le document hors du thread graphique, puis ouvre l'apercu avant impression. */
        private void document(java.util.function.Function<Long, sn.isep.marche.modele.Document> fabrique) {
            int i = Ui.ligne(table);
            if (i < 0) { Ui.info(this, "Selectionnez une sous-commande."); return; }
            long id = liste.get(i).getId();
            Ui.async(this, () -> fabrique.apply(id), doc -> ApercuImpression.afficher(this, doc));
        }
    }

    // ---------------------------------------------------------------

    private static final class RelevePanel extends JPanel implements Main.Rafraichissable {
        private final JTextField debut = new JTextField(LocalDate.now().withDayOfMonth(1).toString(), 10);
        private final JTextField fin = new JTextField(LocalDate.now().toString(), 10);
        private final JLabel resultat = new JLabel("Choisissez une periode (AAAA-MM-JJ).");

        RelevePanel() {
            super(new FlowLayout(FlowLayout.LEFT, 8, 8));
            add(new JLabel("Du")); add(debut); add(new JLabel("au")); add(fin);
            JButton ok = new JButton("Calculer");
            ok.addActionListener(e -> rafraichir());
            JButton imprimer = new JButton("Imprimer le releve (apercu)");
            imprimer.addActionListener(e -> {
                LocalDate d, f;
                try { d = date(debut); f = date(fin); } catch (sn.isep.marche.modele.MarcheException ex) { Ui.erreur(this, ex); return; }
                Ui.async(this, () -> Services.DOCUMENTS.releve(d, f), doc -> ApercuImpression.afficher(this, doc));
            });
            add(ok);
            add(imprimer);
            add(resultat);
        }

        private static LocalDate date(JTextField champ) {
            try {
                return LocalDate.parse(champ.getText().trim());
            } catch (java.time.format.DateTimeParseException e) {
                throw new sn.isep.marche.modele.MarcheException.DonneeInvalideException("periode",
                    "Date invalide : ecrivez AAAA-MM-JJ (par exemple 2026-12-01).");
            }
        }

        @Override public void rafraichir() {
            LocalDate d, f;
            try { d = date(debut); f = date(fin); } catch (sn.isep.marche.modele.MarcheException ex) { Ui.erreur(this, ex); return; }
            Ui.async(this, () -> Services.RELEVES.releve(d, f),
                (Releve r) -> resultat.setText("<html>Chiffre d'affaires brut : <b>" + Formats.montant(r.brut())
                    + "</b> - Commissions : <b>" + Formats.montant(r.commissions()) + "</b> - Net a reverser : <b>"
                    + Formats.montant(r.net()) + "</b></html>"));
        }
    }
}
