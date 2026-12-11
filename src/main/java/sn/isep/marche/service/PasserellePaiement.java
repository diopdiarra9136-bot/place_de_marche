package sn.isep.marche.service;

import java.math.BigDecimal;
import sn.isep.marche.modele.Enums.StatutPaiement;

/** Passerelle de paiement isolee derriere une interface (EF-20). Mode test uniquement. */
public interface PasserellePaiement {

    record Transaction(String id, StatutPaiement statut) {}

    /** Debite le moyen de paiement ; renvoie l'identifiant de transaction et le statut initial. */
    Transaction debiter(String referenceCommande, BigDecimal montant, String moyenPaiement);

    /** Consulte le statut d'une transaction aupres de la passerelle (EF-21). */
    StatutPaiement consulter(String transactionId);

    /** Rembourse integralement une transaction (EF-24). */
    void rembourser(String transactionId);
}
