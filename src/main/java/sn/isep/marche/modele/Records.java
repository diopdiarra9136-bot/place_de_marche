package sn.isep.marche.modele;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import sn.isep.marche.modele.Enums.StatutPaiement;
import sn.isep.marche.modele.Enums.TypeEvenement;

/** Petits objets immuables du domaine. */
public final class Records {
    private Records() {}

    public record Adresse(Long id, Long clientId, String libelle, String rue, String ville, boolean parDefaut) {
        @Override public String toString() { return libelle + " - " + rue + ", " + ville; }
    }
    public record LignePanier(Long offreId, int quantite, String libelle, BigDecimal prix) {
        public BigDecimal sousTotal() { return prix.multiply(BigDecimal.valueOf(quantite)); }
    }
    public record Paiement(Long id, Long commandeId, String transactionId, BigDecimal montant,
                           StatutPaiement statut, LocalDateTime date) {}
    public record Expedition(Long id, Long sousCommandeId, String transporteur, String numeroSuivi) {}
    public record EvenementSuivi(Long id, Long expeditionId, TypeEvenement type, LocalDateTime date) {}
    public record Avis(Long id, Long ligneCommandeId, Long clientId, Long offreId, int note, String commentaire) {}
    public record MouvementStock(Long offreId, Enums.TypeMouvement type, int quantite, LocalDateTime date) {}

    /** Ligne de releve vendeur (EF-23). */
    public record Releve(BigDecimal brut, BigDecimal commissions, BigDecimal net) {}
}
