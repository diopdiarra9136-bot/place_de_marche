package sn.isep.marche.ui;

import java.awt.BorderLayout;
import java.awt.GridLayout;
import javax.swing.JButton;
import javax.swing.JFrame;
import javax.swing.JLabel;
import javax.swing.JPanel;
import javax.swing.JPasswordField;
import javax.swing.JTabbedPane;
import javax.swing.JTextField;
import javax.swing.SwingUtilities;
import javax.swing.Timer;
import javax.swing.UIManager;
import javax.swing.border.EmptyBorder;
import sn.isep.marche.modele.Enums.Role;
import sn.isep.marche.modele.Utilisateur;
import sn.isep.marche.service.Services;
import sn.isep.marche.util.Session;

/** Point d'entree : mvn exec:java  (ou java -jar target/marketplace-1.0.0.jar). */
public final class Main {
    private Main() {}

    public static void main(String[] args) {
        SwingUtilities.invokeLater(() -> {
            Theme.appliquer();
            new Fenetre().setVisible(true);
        });
        // RG-06 : balayage des commandes impayees toutes les minutes
        Timer minuteur = new Timer(60_000, e -> new Thread(() -> {
            try { Services.COMMANDES.expirerCommandesImpayees(); } catch (RuntimeException ignore) { /* base indisponible */ }
        }, "expiration").start());
        minuteur.setInitialDelay(5_000);
        minuteur.start();
    }

    /** Fenetre principale : connexion / inscription, puis onglets selon le role. */
    static final class Fenetre extends JFrame {
        Fenetre() {
            super("Place de marche");
            setDefaultCloseOperation(EXIT_ON_CLOSE);
            setSize(1100, 700);
            setLocationRelativeTo(null);
            afficherConnexion();
        }

        void afficherConnexion() {
            Session.fermer();
            JTabbedPane onglets = new JTabbedPane();
            onglets.addTab("Connexion", panneauConnexion());
            onglets.addTab("Inscription", panneauInscription());
            onglets.addTab("Parcourir sans compte", new CataloguePanel(false, null));
            JPanel racine = new JPanel(new BorderLayout());
            racine.add(Theme.banniere("PLACE DE MARCHE", "Achetez et vendez en toute confiance", null), BorderLayout.NORTH);
            racine.add(onglets, BorderLayout.CENTER);
            setContentPane(racine);
            revalidate();
        }

        private JPanel panneauConnexion() {
            JTextField email = new JTextField(25);
            JPasswordField mdp = new JPasswordField(25);
            JButton ok = new JButton("Se connecter");
            JPanel formulaire = new JPanel(new GridLayout(0, 2, 8, 8));
            formulaire.add(new JLabel("E-mail"));
            formulaire.add(email);
            formulaire.add(new JLabel("Mot de passe"));
            formulaire.add(mdp);
            formulaire.add(new JLabel());
            formulaire.add(ok);
            ok.addActionListener(e -> Ui.async(this,
                () -> Services.AUTH.connecter(email.getText(), new String(mdp.getPassword())),
                u -> afficherEspace(u)));
            mdp.addActionListener(e -> ok.doClick());
            return centrer(formulaire);
        }

        private JPanel panneauInscription() {
            JTextField nom = new JTextField(25);
            JTextField email = new JTextField(25);
            JTextField tel = new JTextField(25);
            JPasswordField mdp = new JPasswordField(25);
            JButton ok = new JButton("Creer mon compte");
            JPanel f = new JPanel(new GridLayout(0, 2, 8, 8));
            f.add(new JLabel("Nom")); f.add(nom);
            f.add(new JLabel("E-mail")); f.add(email);
            f.add(new JLabel("Telephone")); f.add(tel);
            f.add(new JLabel("Mot de passe (8 caracteres min.)")); f.add(mdp);
            f.add(new JLabel()); f.add(ok);
            ok.addActionListener(e -> Ui.async(this,
                () -> Services.AUTH.inscrire(nom.getText(), email.getText(), new String(mdp.getPassword()), tel.getText()),
                u -> Ui.info(this, "Compte cree. Vous pouvez vous connecter.")));
            return centrer(f);
        }

        private static JPanel centrer(JPanel contenu) {
            JPanel p = new JPanel(new java.awt.GridBagLayout());
            contenu.setBorder(new EmptyBorder(20, 20, 20, 20));
            p.add(contenu);
            return p;
        }

        void afficherEspace(Utilisateur u) {
            JTabbedPane onglets = new JTabbedPane();
            if (u.getRole() == Role.ADMIN) {
                onglets.addTab("Boutiques", new AdminPanel(this));
                onglets.addTab("Catalogue", new CataloguePanel(false, null));
            } else {
                PanierPanel panier = new PanierPanel(this);
                onglets.addTab("Catalogue", new CataloguePanel(true, panier));
                onglets.addTab("Panier", panier);
                onglets.addTab("Mes commandes", new CommandesPanel(this));
                if (u.getRole() == Role.VENDEUR) onglets.addTab("Espace vendeur", new VendeurPanel(this));
                else onglets.addTab("Devenir vendeur", new OuvertureBoutiquePanel(this, onglets));
                onglets.addChangeListener(e -> {
                    if (onglets.getSelectedComponent() instanceof Rafraichissable r) r.rafraichir();
                });
            }
            JPanel droite = new JPanel(new BorderLayout(12, 0));
            JLabel qui = new JLabel(u.getNom() + " (" + u.getRole() + ")");
            qui.setForeground(java.awt.Color.WHITE);
            droite.add(qui, BorderLayout.WEST);
            JButton quitter = new JButton("Se deconnecter");
            quitter.setBackground(Theme.ORANGE);
            quitter.addActionListener(e -> afficherConnexion());
            droite.add(quitter, BorderLayout.EAST);
            JPanel haut = Theme.banniere("PLACE DE MARCHE", "Bienvenue, " + u.getNom(), droite);
            JPanel racine = new JPanel(new BorderLayout());
            racine.add(haut, BorderLayout.NORTH);
            racine.add(onglets, BorderLayout.CENTER);
            setContentPane(racine);
            revalidate();
        }
    }

    /** Onglets qui se rechargent quand on les ouvre. */
    interface Rafraichissable { void rafraichir(); }
}