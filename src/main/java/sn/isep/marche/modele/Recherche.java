package sn.isep.marche.modele;

public package sn.isep.marche.modele;

import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/** Criteres et resultat de la recherche a facettes (EF-09 a EF-12). */
public final class Recherche {
    private Recherche() {}

    public enum Tri { PERTINENCE, PRIX_CROISSANT, PRIX_DECROISSANT, NOUVEAUTE }

    public static class Critere {
        public String texte;
        public List<Long> categorieIds = new ArrayList<>();
        public BigDecimal prixMin;
        public BigDecimal prixMax;
        public Long boutiqueId;
        public String marque;
        public Map<String, String> attributs = new LinkedHashMap<>();
        public boolean disponibleSeulement;
        public BigDecimal noteMin;
        public Tri tri = Tri.PERTINENCE;
        public int page = 0;
        public int taille = 20;

        public int tailleEffective() { return Math.max(1, Math.min(taille, 50)); }

        /** Cle de cache stable pour les comptages de facettes. */
        public String cleFacettes() {
            return "facettes:" + texte + "|" + categorieIds + "|" + prixMin + "|" + prixMax + "|" + boutiqueId
                + "|" + marque + "|" + attributs + "|" + disponibleSeulement + "|" + noteMin;
        }
    }

    public record ResultatOffre(Long offreId, Long produitId, String nomProduit, String marque,
                                String nomBoutique, BigDecimal prix, int stockDisponible,
                                BigDecimal noteMoyenne, String etat) {}

    /** facettes : nom de facette -> (valeur -> nombre de resultats), ex. couleur -> {rouge=12, bleu=7}. */
    public record Resultat(List<ResultatOffre> offres, long total, int page, int taille,
                           Map<String, Map<String, Long>> facettes) {
        public int nombrePages() { return (int) Math.max(1, (total + taille - 1) / taille); }
    }
} 
    

