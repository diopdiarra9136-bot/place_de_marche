package sn.isep.marche.modele;

import java.math.BigDecimal;
import java.math.RoundingMode;

/** Ligne de commande : le prix est fige a la creation (RG-05). */
public class LigneCommande {
    private Long id;
    private Long sousCommandeId;
    private Long offreId;
    private int quantite;
    private BigDecimal prixUnitaire;
    private BigDecimal tauxCommission = BigDecimal.ZERO;
    private BigDecimal commission = BigDecimal.ZERO;
    private BigDecimal montantNet = BigDecimal.ZERO;
    private String libelle; // affichage

    public LigneCommande() {}
    public LigneCommande(Long offreId, int quantite, BigDecimal prixUnitaire) {
        this.offreId = offreId; this.quantite = quantite; this.prixUnitaire = prixUnitaire;
    }

    public BigDecimal sousTotal() {
        return prixUnitaire.multiply(BigDecimal.valueOf(quantite)).setScale(2, RoundingMode.HALF_UP);
    }

    /** RG-09 : commission = prix x quantite x taux ; net = sous-total - commission. */
    public void calculerCommission(BigDecimal taux) {
        this.tauxCommission = taux;
        this.commission = sousTotal().multiply(taux).setScale(2, RoundingMode.HALF_UP);
        this.montantNet = sousTotal().subtract(commission);
    }

    @Override public String toString() { return libelle + " x" + quantite; }

    public Long getId() { return id; }
    public void setId(Long id) { this.id = id; }
    public Long getSousCommandeId() { return sousCommandeId; }
    public void setSousCommandeId(Long s) { this.sousCommandeId = s; }
    public Long getOffreId() { return offreId; }
    public void setOffreId(Long o) { this.offreId = o; }
    public int getQuantite() { return quantite; }
    public void setQuantite(int q) { this.quantite = q; }
    public BigDecimal getPrixUnitaire() { return prixUnitaire; }
    public void setPrixUnitaire(BigDecimal p) { this.prixUnitaire = p; }
    public BigDecimal getTauxCommission() { return tauxCommission; }
    public void setTauxCommission(BigDecimal t) { this.tauxCommission = t; }
    public BigDecimal getCommission() { return commission; }
    public void setCommission(BigDecimal c) { this.commission = c; }
    public BigDecimal getMontantNet() { return montantNet; }
    public void setMontantNet(BigDecimal m) { this.montantNet = m; }
    public String getLibelle() { return libelle; }
    public void setLibelle(String l) { this.libelle = l; }
}
