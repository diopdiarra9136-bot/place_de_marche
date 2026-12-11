package sn.isep.marche.modele;

import java.util.LinkedHashMap;
import java.util.Map;

public class Produit {
    private Long id;
    private String nom;
    private String description;
    private String marque;
    private Long categorieId;
    private Map<String, String> attributs = new LinkedHashMap<>();

    public Long getId() { return id; }
    public void setId(Long id) { this.id = id; }
    public String getNom() { return nom; }
    public void setNom(String nom) { this.nom = nom; }
    public String getDescription() { return description; }
    public void setDescription(String d) { this.description = d; }
    public String getMarque() { return marque; }
    public void setMarque(String m) { this.marque = m; }
    public Long getCategorieId() { return categorieId; }
    public void setCategorieId(Long c) { this.categorieId = c; }
    public Map<String, String> getAttributs() { return attributs; }
    public void setAttributs(Map<String, String> a) { this.attributs = a; }

    @Override public String toString() { return nom; }
}
