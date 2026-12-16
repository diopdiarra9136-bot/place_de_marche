package sn.isep.marche.modele;

/** Enumerations metier regroupees (les statuts sont stockes en ENUM MySQL). */
public final class Enums {
    private Enums() {}

    public enum Role { CLIENT, VENDEUR, ADMIN }
    public enum StatutBoutique { EN_ATTENTE, VALIDEE, SUSPENDUE }
    public enum EtatOffre { NEUF, OCCASION }
    public enum TypeMouvement { ENTREE, SORTIE, RESERVATION, LIBERATION, AJUSTEMENT }
    public enum StatutCommande { EN_ATTENTE, PAYEE, EXPIREE, ANNULEE, LIVREE }
    public enum StatutPaiement { REUSSI, ECHEC, REMBOURSE }
    public enum TypeEvenement { PREPAREE, EXPEDIEE, EN_TRANSIT, LIVREE, ECHEC }

    /** RG-13 : EN_ATTENTE -> PAYEE -> EN_PREPARATION -> EXPEDIEE -> LIVREE. */
    public enum StatutSousCommande {
        EN_ATTENTE, PAYEE, EN_PREPARATION, EXPEDIEE, LIVREE, ANNULEE;

        public boolean peutPasserA(StatutSousCommande cible) {
            if (cible == ANNULEE) {
                return this != EXPEDIEE && this != LIVREE && this != ANNULEE;
            }
            return switch (this) {
                case EN_ATTENTE -> cible == PAYEE;
                case PAYEE -> cible == EN_PREPARATION;
                case EN_PREPARATION -> cible == EXPEDIEE;
                case EXPEDIEE -> cible == LIVREE;
                default -> false;
            };
        }
    }
}
