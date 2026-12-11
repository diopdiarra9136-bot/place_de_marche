package sn.isep.marche.service;

import java.math.BigDecimal;
import java.util.List;
import java.util.Map;
import sn.isep.marche.dao.AvisDao;
import sn.isep.marche.dao.AvisDaoJdbc;
import sn.isep.marche.dao.BoutiqueDao;
import sn.isep.marche.dao.BoutiqueDaoJdbc;
import sn.isep.marche.dao.CategorieDao;
import sn.isep.marche.dao.CategorieDaoJdbc;
import sn.isep.marche.dao.OffreDao;
import sn.isep.marche.dao.OffreDaoJdbc;
import sn.isep.marche.dao.ProduitDao;
import sn.isep.marche.dao.ProduitDaoJdbc;
import sn.isep.marche.modele.Boutique;
import sn.isep.marche.modele.Categorie;
import sn.isep.marche.modele.Enums.EtatOffre;
import sn.isep.marche.modele.Enums.Role;
import sn.isep.marche.modele.Enums.StatutBoutique;
import sn.isep.marche.modele.Enums.TypeMouvement;
import sn.isep.marche.modele.MarcheException;
import sn.isep.marche.modele.MarcheException.AccesRefuseException;
import sn.isep.marche.modele.MarcheException.DonneeInvalideException;
import sn.isep.marche.modele.MarcheException.IntrouvableException;
import sn.isep.marche.modele.MarcheException.StockInsuffisantException;
import sn.isep.marche.modele.Offre;
import sn.isep.marche.modele.Produit;
import sn.isep.marche.modele.Records.Avis;
import sn.isep.marche.modele.Records.MouvementStock;
import sn.isep.marche.modele.Utilisateur;
import sn.isep.marche.util.Cache;
import sn.isep.marche.util.Journal;
import sn.isep.marche.util.Session;
import sn.isep.marche.util.Tx;

/** Modules B (catalogue) et D (stocks) : EF-05 a EF-08, EF-13 a EF-15, RG-01 a RG-03, RG-15. */
public class CatalogueService {
    public static final String CLE_CATEGORIES = "categories";

    private final CategorieDao categories = new CategorieDaoJdbc();
    private final ProduitDao produits = new ProduitDaoJdbc();
    private final OffreDao offres = new OffreDaoJdbc();
    private final BoutiqueDao boutiques = new BoutiqueDaoJdbc();
    private final AvisDao avis = new AvisDaoJdbc();

    public record FicheProduit(Produit produit, List<Offre> offres, List<Avis> avis) {}

    // ---------- Categories (EF-05) ----------

    /** Arbre des categories, mis en cache (invalide a chaque modification). Visible par tous. */
    public List<Categorie> categories() {
        return Cache.global().obtenir(CLE_CATEGORIES, () -> Tx.lecture(categories::toutes));
    }

    public Categorie creerCategorie(String nom, Long parentId, BigDecimal taux) {
        Session.exiger(Role.ADMIN);
        String n = Validation.texteObligatoire("nom", nom, 100);
        BoutiqueService.verifierTaux(taux);
        Categorie cat = new Categorie(null, n, parentId, taux);
        Tx.transaction(c -> {
            if (parentId != null && categories.parId(c, parentId).isEmpty()) {
                throw new DonneeInvalideException("parent", "La categorie parente n'existe pas.");
            }
            categories.inserer(c, cat);
            return null;
        });
        Cache.global().invalider(CLE_CATEGORIES);
        return cat;
    }

    /** RG-08 : taux propre a une categorie (null pour le retirer). */
    public void definirTauxCategorie(long categorieId, BigDecimal taux) {
        Session.exiger(Role.ADMIN);
        BoutiqueService.verifierTaux(taux);
        Tx.transaction(c -> { categories.majTaux(c, categorieId, taux); return null; });
        Cache.global().invalider(CLE_CATEGORIES);
    }

    // ---------- Produits (EF-06) ----------

    public Produit creerProduit(String nom, String description, String marque, long categorieId,
                                Map<String, String> attributs) {
        Session.exiger(Role.VENDEUR, Role.ADMIN);
        Produit p = new Produit();
        p.setNom(Validation.texteObligatoire("nom", nom, 200));
        p.setDescription(description);
        p.setMarque(marque);
        p.setCategorieId(categorieId);
        if (attributs != null) p.getAttributs().putAll(attributs);
        Tx.transaction(c -> {
            if (categories.parId(c, categorieId).isEmpty()) {
                throw new DonneeInvalideException("categorie", "Categorie inconnue.");
            }
            produits.inserer(c, p);
            return null;
        });
        Cache.global().invaliderPrefixe("facettes:");
        return p;
    }

    // ---------- Offres (EF-07, EF-08) ----------

    /** EF-07, RG-01 (boutique validee), RG-02 (une offre par produit et par etat). */
    public Offre publierOffre(long produitId, EtatOffre etat, BigDecimal prix, int stock, int seuilAlerte) {
        Utilisateur u = Session.exiger(Role.VENDEUR);
        Validation.montantPositif("prix", prix);
        Validation.positifOuNul("stock", stock);
        Validation.positifOuNul("seuil", seuilAlerte);
        Offre o = Tx.transaction(c -> {
            Boutique b = boutiques.parVendeur(c, u.getId())
                .orElseThrow(() -> new IntrouvableException("Aucune boutique associee a votre compte."));
            if (b.getStatut() != StatutBoutique.VALIDEE) {            // RG-01
                throw new MarcheException("Votre boutique doit etre validee pour publier des offres.");
            }
            if (produits.parId(c, produitId).isEmpty()) {
                throw new IntrouvableException("Produit introuvable.");
            }
            if (offres.existe(c, produitId, b.getId(), etat.name())) {  // RG-02
                throw new DonneeInvalideException("etat",
                    "Vous avez deja une offre " + etat + " pour ce produit.");
            }
            Offre nouvelle = new Offre();
            nouvelle.setProduitId(produitId);
            nouvelle.setBoutiqueId(b.getId());
            nouvelle.setEtat(etat);
            nouvelle.setPrix(prix);
            nouvelle.setStockPhysique(stock);
            nouvelle.setSeuilAlerte(seuilAlerte);
            offres.inserer(c, nouvelle);
            if (stock > 0) offres.journaliser(c, nouvelle.getId(), TypeMouvement.ENTREE, stock);
            return nouvelle;
        });
        Cache.global().invaliderPrefixe("facettes:");
        Cache.global().invaliderPrefixe("fiche:");
        return o;
    }

    /** EF-08 : activation / desactivation par le vendeur proprietaire. RG-01 : boutique validee requise pour activer. */
    public void changerActivation(long offreId, boolean active) {
        Utilisateur u = Session.exiger(Role.VENDEUR);
        Tx.transaction(c -> {
            Offre o = offreDuVendeur(c, offreId, u);
            if (active) {
                Boutique b = boutiques.parId(c, o.getBoutiqueId()).orElseThrow();
                if (b.getStatut() != StatutBoutique.VALIDEE) {
                    throw new MarcheException("Boutique non validee : impossible d'activer une offre.");
                }
            }
            offres.majActive(c, offreId, active);
            return null;
        });
        Cache.global().invaliderPrefixe("facettes:");
        Cache.global().invalider("fiche:" + offreId);
    }

    public void changerPrix(long offreId, BigDecimal prix) {
        Utilisateur u = Session.exiger(Role.VENDEUR);
        Validation.montantPositif("prix", prix);
        Tx.transaction(c -> { offreDuVendeur(c, offreId, u); offres.majPrix(c, offreId, prix); return null; });
        Cache.global().invaliderPrefixe("facettes:");
        Cache.global().invaliderPrefixe("fiche:");
    }

    // ---------- Stocks (EF-13, EF-15) ----------

    /**
     * EF-13 : le vendeur ajuste le stock physique de ses offres (delta positif = entree, negatif = sortie
     * manuelle). RG-03 : le stock physique ne peut pas passer sous le stock reserve.
     */
    public Offre ajusterStock(long offreId, int delta, TypeMouvement type) {
        Utilisateur u = Session.exiger(Role.VENDEUR);
        if (delta == 0) throw new DonneeInvalideException("quantite", "La variation ne peut pas etre nulle.");
        if (type != TypeMouvement.ENTREE && type != TypeMouvement.SORTIE && type != TypeMouvement.AJUSTEMENT) {
            throw new DonneeInvalideException("type", "Type de mouvement non autorise pour un ajustement manuel.");
        }
        Offre o = Tx.transaction(c -> {
            offreDuVendeur(c, offreId, u);
            Offre offre = offres.parIdPourMiseAJour(c, offreId).orElseThrow();       // verrou pessimiste
            int nouveau = offre.getStockPhysique() + delta;
            if (nouveau < offre.getStockReserve()) {
                throw new StockInsuffisantException("Stock invalide : " + nouveau + " en stock pour "
                    + offre.getStockReserve() + " unite(s) deja reservee(s).");
            }
            offre.setStockPhysique(nouveau);
            if (!offres.majStockOptimiste(c, offre)) throw new MarcheException("Conflit de mise a jour, reessayez.");
            offres.journaliser(c, offreId, type, Math.abs(delta));
            return offre;
        });
        alerterSiSousSeuil(o);
        Cache.global().invaliderPrefixe("facettes:");
        Cache.global().invalider("fiche:" + o.getProduitId());
        return o;
    }

    /** EF-15 : trace lorsque le stock disponible passe sous le seuil d'alerte. */
    static void alerterSiSousSeuil(Offre o) {
        if (o.sousSeuil()) {
            Journal.trace("ALERTE_STOCK", "Offre " + o.getId() + " (" + o.getNomProduit() + ") : stock disponible "
                + o.stockDisponible() + " <= seuil " + o.getSeuilAlerte());
        }
    }

    public List<Offre> mesOffres(int page, int taille) {
        Utilisateur u = Session.exiger(Role.VENDEUR);
        return Tx.lecture(c -> {
            Boutique b = boutiques.parVendeur(c, u.getId()).orElseThrow(() -> new IntrouvableException("Aucune boutique."));
            return offres.parBoutique(c, b.getId(), page, taille);
        });
    }

    public List<Offre> offresSousSeuil() {
        Utilisateur u = Session.exiger(Role.VENDEUR);
        return Tx.lecture(c -> {
            Boutique b = boutiques.parVendeur(c, u.getId()).orElseThrow(() -> new IntrouvableException("Aucune boutique."));
            return offres.sousSeuil(c, b.getId());
        });
    }

    public List<MouvementStock> historiqueStock(long offreId, int limite) {
        Utilisateur u = Session.exiger(Role.VENDEUR);
        return Tx.lecture(c -> { offreDuVendeur(c, offreId, u); return offres.historique(c, offreId, limite); });
    }

    // ---------- Consultation publique ----------

    /** Fiche produit : produit + offres actives + derniers avis, en 3 requetes, mise en cache (EF-09/NFR). */
    public FicheProduit fiche(long produitId) {
        return Cache.global().obtenir("fiche:" + produitId, () -> Tx.lecture(c -> {
            Produit p = produits.parId(c, produitId).orElseThrow(() -> new IntrouvableException("Produit introuvable."));
            List<Offre> liste = offres.parProduit(c, produitId);
            List<Avis> derniers = liste.isEmpty() ? List.of() : avis.parOffre(c, liste.get(0).getId(), 10);
            return new FicheProduit(p, liste, derniers);
        }));
    }

    /** Catalogue de base (module B) : offres en vente, 20 par page, sans compte necessaire. */
    public List<Offre> parcourir(int page, int taille) {
        if (page < 0) throw new DonneeInvalideException("page", "Page invalide.");
        return Tx.lecture(c -> offres.actives(c, page, taille));
    }

    /** Pagination par curseur (keyset) : a comparer a pageOffset dans le rapport de performance. */
    public List<Offre> pageKeyset(long apresId, int taille) { return Tx.lecture(c -> offres.pageKeyset(c, apresId, taille)); }
    public List<Offre> pageOffset(int offset, int taille) { return Tx.lecture(c -> offres.pageOffset(c, offset, taille)); }

    // ---------- Securite (RG-15) ----------

    /** RG-15 : un vendeur n'accede qu'a ses propres offres. */
    private Offre offreDuVendeur(java.sql.Connection c, long offreId, Utilisateur u) throws java.sql.SQLException {
        Offre o = offres.parId(c, offreId).orElseThrow(() -> new IntrouvableException("Offre introuvable."));
        Boutique b = boutiques.parVendeur(c, u.getId()).orElseThrow(() -> new AccesRefuseException("Aucune boutique."));
        if (!b.getId().equals(o.getBoutiqueId())) {
            throw new AccesRefuseException("Cette offre n'appartient pas a votre boutique.");
        }
        return o;
    }
}
