package sn.isep.marche.modele;

import sn.isep.marche.modele.Enums.Role;

public class Utilisateur {
    private Long id;
    private String nom;
    private String email;
    private String motDePasseHash;
    private String telephone;
    private Role role = Role.CLIENT;

    public Long getId() { return id; }
    public void setId(Long id) { this.id = id; }
    public String getNom() { return nom; }
    public void setNom(String nom) { this.nom = nom; }
    public String getEmail() { return email; }
    public void setEmail(String email) { this.email = email; }
    public String getMotDePasseHash() { return motDePasseHash; }
    public void setMotDePasseHash(String h) { this.motDePasseHash = h; }
    public String getTelephone() { return telephone; }
    public void setTelephone(String telephone) { this.telephone = telephone; }
    public Role getRole() { return role; }
    public void setRole(Role role) { this.role = role; }

    @Override public String toString() { return nom + " (" + role + ")"; }
}
