package sn.isep.marche.modele;

import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.List;
import sn.isep.marche.modele.Enums.StatutSousCommande;
import sn.isep.marche.modele.MarcheException.TransitionInterditeException;

/** Part d'une commande revenant a un vendeur (EF-17). Composition de LigneCommande. */
public class SousCommande {
    private Long id;
    private Long commandeId;
    private Long boutiqueId;
    private StatutSousCommande statut = StatutSousCommande.EN_ATTENTE;
    private final List<LigneCommande> lignes = new ArrayList<>();
    private String nomBoutique; // affichage

    /** RG-13 : toute transition hors de l'ordre prevu est refusee. */
    public void changerStatut(StatutSousCommande cible) {
        if (!statut.peutPasserA(cible)) {
            throw new TransitionInterditeException("Transition interdite : " + statut + " -> " + cible);
        }
        statut = cible;
    }

    public BigDecimal sousTotal() {
        return lignes.stream().map(LigneCommande::sousTotal).reduce(BigDecimal.ZERO, BigDecimal::add);
    }
    public BigDecimal totalCommission() {
        return lignes.stream().map(LigneCommande::getCommission).reduce(BigDecimal.ZERO, BigDecimal::add);
    }
    public BigDecimal totalNet() {
        return lignes.stream().map(LigneCommande::getMontantNet).reduce(BigDecimal.ZERO, BigDecimal::add);
    }

    public Long getId() { return id; }
    public void setId(Long id) { this.id = id; }
    public Long getCommandeId() { return commandeId; }
    public void setCommandeId(Long c) { this.commandeId = c; }
    public Long getBoutiqueId() { return boutiqueId; }
    public void setBoutiqueId(Long b) { this.boutiqueId = b; }
    public StatutSousCommande getStatut() { return statut; }
    public void setStatut(StatutSousCommande s) { this.statut = s; }
    public List<LigneCommande> getLignes() { return lignes; }
    public String getNomBoutique() { return nomBoutique; }
    public void setNomBoutique(String n) { this.nomBoutique = n; }
}
