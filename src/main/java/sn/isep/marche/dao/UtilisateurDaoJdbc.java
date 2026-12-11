package sn.isep.marche.dao;

import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Statement;
import java.util.Optional;
import sn.isep.marche.modele.Enums.Role;
import sn.isep.marche.modele.Utilisateur;

public class UtilisateurDaoJdbc implements UtilisateurDao {
    private static final String COLS = "id, nom, email, mot_de_passe_hash, telephone, role";

    @Override
    public long inserer(Connection c, Utilisateur u) throws SQLException {
        String sql = "INSERT INTO utilisateur (nom, email, mot_de_passe_hash, telephone, role) VALUES (?,?,?,?,?)";
        try (PreparedStatement ps = c.prepareStatement(sql, Statement.RETURN_GENERATED_KEYS)) {
            ps.setString(1, u.getNom());
            ps.setString(2, u.getEmail());
            ps.setString(3, u.getMotDePasseHash());
            ps.setString(4, u.getTelephone());
            ps.setString(5, u.getRole().name());
            ps.executeUpdate();
            try (ResultSet rs = ps.getGeneratedKeys()) {
                rs.next();
                u.setId(rs.getLong(1));
                return u.getId();
            }
        }
    }

    @Override
    public Optional<Utilisateur> parEmail(Connection c, String email) throws SQLException {
        try (PreparedStatement ps = c.prepareStatement("SELECT " + COLS + " FROM utilisateur WHERE email = ?")) {
            ps.setString(1, email);
            try (ResultSet rs = ps.executeQuery()) { return rs.next() ? Optional.of(map(rs)) : Optional.empty(); }
        }
    }

    @Override
    public Optional<Utilisateur> parId(Connection c, long id) throws SQLException {
        try (PreparedStatement ps = c.prepareStatement("SELECT " + COLS + " FROM utilisateur WHERE id = ?")) {
            ps.setLong(1, id);
            try (ResultSet rs = ps.executeQuery()) { return rs.next() ? Optional.of(map(rs)) : Optional.empty(); }
        }
    }

    @Override
    public void changerRole(Connection c, long id, Role role) throws SQLException {
        try (PreparedStatement ps = c.prepareStatement("UPDATE utilisateur SET role = ? WHERE id = ?")) {
            ps.setString(1, role.name());
            ps.setLong(2, id);
            ps.executeUpdate();
        }
    }

    private static Utilisateur map(ResultSet rs) throws SQLException {
        Utilisateur u = new Utilisateur();
        u.setId(rs.getLong("id"));
        u.setNom(rs.getString("nom"));
        u.setEmail(rs.getString("email"));
        u.setMotDePasseHash(rs.getString("mot_de_passe_hash"));
        u.setTelephone(rs.getString("telephone"));
        u.setRole(Role.valueOf(rs.getString("role")));
        return u;
    }
}
