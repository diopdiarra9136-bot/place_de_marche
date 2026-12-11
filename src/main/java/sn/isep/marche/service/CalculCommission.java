package sn.isep.marche.service;

import java.math.BigDecimal;
import java.math.RoundingMode;

/** Regles RG-08 et RG-09, isolees pour etre testables sans base de donnees. */
public final class CalculCommission {
    private CalculCommission() {}

    /** RG-08 : taux du vendeur, sinon taux de la categorie, sinon taux par defaut (10 %). */
    public static BigDecimal tauxApplicable(BigDecimal tauxVendeur, BigDecimal tauxCategorie, BigDecimal tauxDefaut) {
        if (tauxVendeur != null) return tauxVendeur;
        if (tauxCategorie != null) return tauxCategorie;
        return tauxDefaut;
    }

    /** RG-09 : commission = prix unitaire x quantite x taux, arrondie a 2 decimales. */
    public static BigDecimal commission(BigDecimal prixUnitaire, int quantite, BigDecimal taux) {
        return prixUnitaire.multiply(BigDecimal.valueOf(quantite)).multiply(taux).setScale(2, RoundingMode.HALF_UP);
    }

    /** RG-09 : net vendeur = sous-total - commission. */
    public static BigDecimal net(BigDecimal prixUnitaire, int quantite, BigDecimal taux) {
        BigDecimal sousTotal = prixUnitaire.multiply(BigDecimal.valueOf(quantite)).setScale(2, RoundingMode.HALF_UP);
        return sousTotal.subtract(commission(prixUnitaire, quantite, taux));
    }
}
