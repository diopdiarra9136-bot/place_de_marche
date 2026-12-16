package sn.isep.marche.service;

import java.util.Optional;
import sn.isep.marche.modele.Enums.TypeEvenement;

/** Transporteur externe isole derriere une interface (EF-26). */
public interface Transporteur {
    String nom();
    String genererNumeroSuivi();
    /** Evenement suivant du colis apres le dernier connu ; vide si le parcours est termine. */
    Optional<TypeEvenement> evenementSuivant(TypeEvenement dernier);
}
