package sn.isep.marche.service;

import java.sql.SQLException;
import java.util.List;
import sn.isep.marche.dao.UtilisateurDao;
import sn.isep.marche.dao.UtilisateurDaoJdbc;
import sn.isep.marche.modele.Enums.Role;
import sn.isep.marche.modele.MarcheException;
import sn.isep.marche.modele.MarcheException.DonneeInvalideException;
import sn.isep.marche.modele.Records.Adresse;
import sn.isep.marche.modele.Utilisateur;
import sn.isep.marche.util.MotDePasse;
import sn.isep.marche.util.Session;
import sn.isep.marche.util.Tx;

/** EF-01, EF-04, RG-15. */
public class AuthService {
    private final UtilisateurDao dao = new UtilisateurDaoJdbc();

    /** EF-01 : inscription d'un client (e-mail unique, mot de passe hache avec sel). */
    public Utilisateur inscrire(String nom, String email, String motDePasse, String telephone) {
        String n = Validation.texteObligatoire("nom", nom, 100);
        String e = Validation.email(email);
        Validation.motDePasse(motDePasse);
        String tel = Validation.telephone(telephone);
        return Tx.transaction(c -> {
            if (dao.parEmail(c, e).isPresent()) {
                throw new DonneeInvalideException("email", "Cette adresse e-mail est deja utilisee.");
            }
            Utilisateur u = new Utilisateur();
            u.setNom(n);
            u.setEmail(e);
            u.setMotDePasseHash(MotDePasse.hacher(motDePasse));
            u.setTelephone(tel);
            u.setRole(Role.CLIENT);
            dao.inserer(c, u);
            return u;
        });
    }

    /** EF-01 : connexion ; l'utilisateur est conserve dans la session de l'application. */
    public Utilisateur connecter(String email, String motDePasse) {
        String e = Validation.email(email);
        if (motDePasse == null || motDePasse.isEmpty()) {
            throw new DonneeInvalideException("motDePasse", "Ce champ est obligatoire.");
        }
        Utilisateur u = Tx.lecture(c -> dao.parEmail(c, e)).orElse(null);
        // meme message pour e-mail inconnu et mot de passe faux : pas de fuite d'information
        if (u == null || !MotDePasse.verifier(motDePasse, u.getMotDePasseHash())) {
            throw new MarcheException("E-mail ou mot de passe incorrect.");
        }
        Session.ouvrir(u);
        return u;
    }

    public void deconnecter() { Session.fermer(); }

    // ---- EF-04 : adresses de livraison ----

    public List<Adresse> mesAdresses() {
        Utilisateur u = Session.exiger(Role.CLIENT, Role.VENDEUR);
        return Tx.lecture(c -> {
            List<Adresse> res = new java.util.ArrayList<>();
            try (var ps = c.prepareStatement(
                    "SELECT id, client_id, libelle, rue, ville, par_defaut FROM adresse WHERE client_id = ? ORDER BY par_defaut DESC, id")) {
                ps.setLong(1, u.getId());
                try (var rs = ps.executeQuery()) {
                    while (rs.next()) {
                        res.add(new Adresse(rs.getLong(1), rs.getLong(2), rs.getString(3), rs.getString(4),
                            rs.getString(5), rs.getBoolean(6)));
                    }
                }
            }
            return res;
        });
    }

    /** Ajoute une adresse ; si elle est par defaut, les autres cessent de l'etre (une seule par defaut). */
    public void ajouterAdresse(String libelle, String rue, String ville, boolean parDefaut) {
        Utilisateur u = Session.exiger(Role.CLIENT, Role.VENDEUR);
        String l = Validation.texteObligatoire("libelle", libelle, 80);
        String r = Validation.texteObligatoire("rue", rue, 200);
        String v = Validation.texteObligatoire("ville", ville, 100);
        Tx.transaction(c -> {
            boolean premiere;
            try (var ps = c.prepareStatement("SELECT COUNT(*) FROM adresse WHERE client_id = ?")) {
                ps.setLong(1, u.getId());
                try (var rs = ps.executeQuery()) { rs.next(); premiere = rs.getInt(1) == 0; }
            }
            boolean defaut = parDefaut || premiere;
            if (defaut) majParDefautFaux(c, u.getId());
            try (var ps = c.prepareStatement(
                    "INSERT INTO adresse (client_id, libelle, rue, ville, par_defaut) VALUES (?,?,?,?,?)")) {
                ps.setLong(1, u.getId());
                ps.setString(2, l);
                ps.setString(3, r);
                ps.setString(4, v);
                ps.setBoolean(5, defaut);
                ps.executeUpdate();
            }
            return null;
        });
    }

    public void definirAdresseParDefaut(long adresseId) {
        Utilisateur u = Session.exiger(Role.CLIENT, Role.VENDEUR);
        Tx.transaction(c -> {
            majParDefautFaux(c, u.getId());
            try (var ps = c.prepareStatement("UPDATE adresse SET par_defaut = TRUE WHERE id = ? AND client_id = ?")) {
                ps.setLong(1, adresseId);
                ps.setLong(2, u.getId());
                ps.executeUpdate();
            }
            return null;
        });
    }

    private static void majParDefautFaux(java.sql.Connection c, long clientId) throws SQLException {
        try (var ps = c.prepareStatement("UPDATE adresse SET par_defaut = FALSE WHERE client_id = ?")) {
            ps.setLong(1, clientId);
            ps.executeUpdate();
        }
    }
}
