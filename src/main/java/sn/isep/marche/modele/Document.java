package sn.isep.marche.modele;

import java.time.LocalDateTime;
import java.util.List;

/**
 * Document commercial pret a etre imprime (EF-32, EF-33) : en-tete, numero, date,
 * lignes d'informations, tableau et totaux. Aucun dessin ici : la couche ui s'en charge.
 */
public record Document(Type type, String numero, LocalDateTime date, List<String> infos,
                       List<String> colonnes, List<String[]> lignes, List<String[]> totaux) {

    public enum Type {
        FACTURE("FACTURE"), BON_PREPARATION("BON DE PREPARATION"), ETIQUETTE("ETIQUETTE D'EXPEDITION"), RELEVE("RELEVE VENDEUR");

        private final String titre;
        Type(String titre) { this.titre = titre; }
        public String titre() { return titre; }
    }
}
