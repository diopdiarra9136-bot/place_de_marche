package sn.isep.marche.service;

import java.math.BigDecimal;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import sn.isep.marche.modele.Enums.StatutPaiement;
import sn.isep.marche.modele.MarcheException;

/**
 * Simulateur de passerelle (equivalent d'un mode test). Le moyen de paiement "4000000000000002"
 * simule un refus de carte ; tout autre moyen est accepte.
 */
public class PasserelleSimulee implements PasserellePaiement {
    public static final String CARTE_REFUSEE = "4000000000000002";

    private final Map<String, StatutPaiement> transactions = new ConcurrentHashMap<>();

    @Override
    public Transaction debiter(String referenceCommande, BigDecimal montant, String moyenPaiement) {
        if (montant == null || montant.signum() <= 0) throw new MarcheException("Montant de paiement invalide.");
        String id = "TX-" + UUID.randomUUID();
        StatutPaiement statut = CARTE_REFUSEE.equals(moyenPaiement) ? StatutPaiement.ECHEC : StatutPaiement.REUSSI;
        transactions.put(id, statut);
        return new Transaction(id, statut);
    }

    @Override
    public StatutPaiement consulter(String transactionId) {
        StatutPaiement s = transactions.get(transactionId);
        if (s == null) throw new MarcheException("Transaction inconnue de la passerelle : " + transactionId);
        return s;
    }

    @Override
    public void rembourser(String transactionId) {
        transactions.computeIfPresent(transactionId,
            (k, v) -> v == StatutPaiement.REUSSI ? StatutPaiement.REMBOURSE : v);
    }
}
