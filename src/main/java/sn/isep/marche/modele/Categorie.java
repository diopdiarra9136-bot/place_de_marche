package sn.isep.marche.modele;

import java.math.BigDecimal;

public class Categorie {
    private Long id;
    private String nom;
    private Long parentId;
    private BigDecimal tauxCommission;

    public Categorie() {}
    public Categorie(Long id, String nom, Long parentId, BigDecimal taux) {
        this.id = id; this.nom = nom; this.parentId = parentId; this.tauxCommission = taux;
    }

    public Long getId() { return id; }
    public void setId(Long id) { this.id = id; }
    public String getNom() { return nom; }
    public void setNom(String nom) { this.nom = nom; }
    public Long getParentId() { return parentId; }
    public void setParentId(Long p) { this.parentId = p; }
    public BigDecimal getTauxCommission() { return tauxCommission; }
    public void setTauxCommission(BigDecimal t) { this.tauxCommission = t; }

    @Override public String toString() { return nom; }
}
