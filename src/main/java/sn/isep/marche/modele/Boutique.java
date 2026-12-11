package sn.isep.marche.modele;

import java.math.BigDecimal;
import sn.isep.marche.modele.Enums.StatutBoutique;

public class Boutique {
    private Long id;
    private Long vendeurId;
    private String nom;
    private String description;
    private String coordonneesReversement;
    private StatutBoutique statut = StatutBoutique.EN_ATTENTE;
    private BigDecimal tauxCommission; // null = pas de taux propre

    public Long getId() { return id; }
    public void setId(Long id) { this.id = id; }
    public Long getVendeurId() { return vendeurId; }
    public void setVendeurId(Long v) { this.vendeurId = v; }
    public String getNom() { return nom; }
    public void setNom(String nom) { this.nom = nom; }
    public String getDescription() { return description; }
    public void setDescription(String d) { this.description = d; }
    public String getCoordonneesReversement() { return coordonneesReversement; }
    public void setCoordonneesReversement(String c) { this.coordonneesReversement = c; }
    public StatutBoutique getStatut() { return statut; }
    public void setStatut(StatutBoutique s) { this.statut = s; }
    public BigDecimal getTauxCommission() { return tauxCommission; }
    public void setTauxCommission(BigDecimal t) { this.tauxCommission = t; }

    public boolean estValidee() { return statut == StatutBoutique.VALIDEE; }

    @Override public String toString() { return nom; }
}
