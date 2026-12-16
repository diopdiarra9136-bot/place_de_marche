package sn.isep.marche.service;

import java.util.Optional;
import java.util.concurrent.atomic.AtomicLong;
import sn.isep.marche.modele.Enums.TypeEvenement;

/** Simule un transporteur : PREPAREE -> EXPEDIEE -> EN_TRANSIT -> LIVREE. */
public class TransporteurSimule implements Transporteur {
    private static final AtomicLong COMPTEUR = new AtomicLong(100_000);

    @Override public String nom() { return "TransSahel Express"; }

    @Override public String genererNumeroSuivi() { return "TSX" + COMPTEUR.incrementAndGet(); }

    @Override
    public Optional<TypeEvenement> evenementSuivant(TypeEvenement dernier) {
        if (dernier == null) return Optional.of(TypeEvenement.PREPAREE);
        return switch (dernier) {
            case PREPAREE -> Optional.of(TypeEvenement.EXPEDIEE);
            case EXPEDIEE -> Optional.of(TypeEvenement.EN_TRANSIT);
            case EN_TRANSIT -> Optional.of(TypeEvenement.LIVREE);
            case LIVREE, ECHEC -> Optional.empty();
        };
    }
}
