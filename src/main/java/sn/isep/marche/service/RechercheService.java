package sn.isep.marche.service;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import sn.isep.marche.dao.RechercheDao;
import sn.isep.marche.dao.RechercheDaoJdbc;
import sn.isep.marche.modele.Categorie;
import sn.isep.marche.modele.MarcheException.DonneeInvalideException;
import sn.isep.marche.modele.Recherche.Critere;
import sn.isep.marche.modele.Recherche.Resultat;
import sn.isep.marche.modele.Recherche.ResultatOffre;
import sn.isep.marche.util.Cache;
import sn.isep.marche.util.Tx;

/** Module C : EF-09 a EF-12. Accessible sans compte (visiteur). */
public class RechercheService {
    private final RechercheDao dao = new RechercheDaoJdbc();
    private final CatalogueService catalogue = new CatalogueService();

    /**
     * Recherche plein texte + filtres combinables + tri + pagination (taille max 50).
     * Le total et les comptages de facettes sont mis en cache (meme criteres hors pagination et tri).
     */
    public Resultat rechercher(Critere k) {
        if (k.prixMin != null && k.prixMax != null && k.prixMin.compareTo(k.prixMax) > 0) {
            throw new DonneeInvalideException("prix", "Le prix minimum depasse le prix maximum.");
        }
        if (k.page < 0) throw new DonneeInvalideException("page", "Page invalide.");
        int taille = k.tailleEffective();

        // categorie choisie -> elle-meme et toutes ses sous-categories
        Critere effectif = copierAvecDescendants(k);

        Long total = Cache.global().obtenir("facettes:total:" + effectif.cleFacettes(),
            () -> Tx.lecture(c -> dao.compter(c, effectif)));
        Map<String, Map<String, Long>> facettes = Cache.global().obtenir(effectif.cleFacettes(),
            () -> Tx.lecture(c -> dao.facettes(c, effectif)));
        List<ResultatOffre> offres = Tx.lecture(c -> dao.chercher(c, effectif));
        return new Resultat(offres, total, k.page, taille, facettes);
    }

    private Critere copierAvecDescendants(Critere k) {
        if (k.categorieIds.isEmpty()) return k;
        List<Categorie> toutes = catalogue.categories();
        List<Long> ids = new ArrayList<>(k.categorieIds);
        boolean ajout = true;
        while (ajout) {                       // descente dans l'arbre jusqu'a stabilisation
            ajout = false;
            for (Categorie c : toutes) {
                if (c.getParentId() != null && ids.contains(c.getParentId()) && !ids.contains(c.getId())) {
                    ids.add(c.getId());
                    ajout = true;
                }
            }
        }
        Critere copie = new Critere();
        copie.texte = k.texte; copie.categorieIds = ids; copie.prixMin = k.prixMin; copie.prixMax = k.prixMax;
        copie.boutiqueId = k.boutiqueId; copie.marque = k.marque; copie.attributs = k.attributs;
        copie.disponibleSeulement = k.disponibleSeulement; copie.noteMin = k.noteMin;
        copie.tri = k.tri; copie.page = k.page; copie.taille = k.taille;
        return copie;
    }
}
