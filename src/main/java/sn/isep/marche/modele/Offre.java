package sn.isep.marche.modele;

import java.math.BigDecimal;
import sn.isep.marche.modele.Enums.EtatOffre;
import sn.isep.marche.modele.MarcheException.StockInsuffisantException;

/** Offre d'un vendeur sur un produit (EF-07). Porte les regles de stock RG-03. */
public class Offre {
    private Long id;
    private Long produitId;
    private Long boutiqueId;
    private EtatOffre etat = EtatOffre.NEUF;
    private BigDecimal prix = BigDecimal.ZERO;
    private int stockPhysique;
    private int stockReserve;
    private int seuilAlerte = 5;
    private boolean active = true;
    private int version;
    // champs d'affichage (jointures)
    private String nomProduit;
    private String nomBoutique;

    /** RG-03 : disponible = physique - reserve, jamais negatif. */
    public int stockDisponible() { return Math.max(0, stockPhysique - stockReserve); }

    public void reserver(int qte) {
        if (qte <= 0) throw new IllegalArgumentException("Quantite invalide");
        if (qte > stockDisponible()) {
            throw new StockInsuffisantException("Stock insuffisant pour l'offre " + id
                + " (disponible : " + stockDisponible() + ", demande : " + qte + ")");
        }
        stockReserve += qte;
    }

    public void liberer(int qte) {
        if (qte <= 0 || qte > stockReserve) throw new IllegalArgumentException("Liberation invalide");
        stockReserve -= qte;
    }

    /** EF-14 : decrement definitif au paiement (la reservation devient une sortie). */
    public void decrementer(int qte) {
        if (qte <= 0 || qte > stockReserve) throw new IllegalArgumentException("Decrement invalide");
        stockReserve -= qte;
        stockPhysique -= qte;
    }

    public boolean sousSeuil() { return stockDisponible() <= seuilAlerte; }

    public Long getId() { return id; }
    public void setId(Long id) { this.id = id; }
    public Long getProduitId() { return produitId; }
    public void setProduitId(Long p) { this.produitId = p; }
    public Long getBoutiqueId() { return boutiqueId; }
    public void setBoutiqueId(Long b) { this.boutiqueId = b; }
    public EtatOffre getEtat() { return etat; }
    public void setEtat(EtatOffre e) { this.etat = e; }
    public BigDecimal getPrix() { return prix; }
    public void setPrix(BigDecimal p) { this.prix = p; }
    public int getStockPhysique() { return stockPhysique; }
    public void setStockPhysique(int s) { this.stockPhysique = s; }
    public int getStockReserve() { return stockReserve; }
    public void setStockReserve(int s) { this.stockReserve = s; }
    public int getSeuilAlerte() { return seuilAlerte; }
    public void setSeuilAlerte(int s) { this.seuilAlerte = s; }
    public boolean isActive() { return active; }
    public void setActive(boolean a) { this.active = a; }
    public int getVersion() { return version; }
    public void setVersion(int v) { this.version = v; }
    public String getNomProduit() { return nomProduit; }
    public void setNomProduit(String n) { this.nomProduit = n; }
    public String getNomBoutique() { return nomBoutique; }
    public void setNomBoutique(String n) { this.nomBoutique = n; }
}
