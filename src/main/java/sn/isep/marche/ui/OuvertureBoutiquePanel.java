package sn.isep.marche.ui;

import java.awt.GridLayout;
import javax.swing.JButton;
import javax.swing.JLabel;
import javax.swing.JPanel;
import javax.swing.JTabbedPane;
import javax.swing.JTextField;
import javax.swing.border.EmptyBorder;
import sn.isep.marche.service.Services;

/** EF-02 : demande d'ouverture de boutique (le client devient vendeur, boutique EN_ATTENTE). */
final class OuvertureBoutiquePanel extends JPanel {
    OuvertureBoutiquePanel(java.awt.Component parent, JTabbedPane onglets) {
        super(new java.awt.GridBagLayout());
        JTextField nom = new JTextField(25), description = new JTextField(25), coordonnees = new JTextField(25);
        JPanel f = new JPanel(new GridLayout(0, 2, 8, 8));
        f.setBorder(new EmptyBorder(20, 20, 20, 20));
        f.add(new JLabel("Nom de la boutique")); f.add(nom);
        f.add(new JLabel("Description")); f.add(description);
        f.add(new JLabel("Coordonnees de reversement")); f.add(coordonnees);
        JButton ok = new JButton("Demander l'ouverture");
        f.add(new JLabel()); f.add(ok);
        ok.addActionListener(e -> Ui.async(this,
            () -> Services.BOUTIQUES.demanderOuverture(nom.getText(), description.getText(), coordonnees.getText()),
            b -> Ui.info(this, "Demande envoyee. Un administrateur doit valider votre boutique ; "
                + "reconnectez-vous ensuite pour acceder a l'espace vendeur.")));
        add(f);
    }
}
