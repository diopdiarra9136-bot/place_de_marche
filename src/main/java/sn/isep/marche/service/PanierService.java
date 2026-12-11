package sn.isep.marche.service;

import java.math.BigDecimal;
import java.util.List;
import sn.isep.marche.dao.OffreDao;
import sn.isep.marche.dao.OffreDaoJdbc;
import sn.isep.marche.dao.PanierDao;
import sn.isep.marche.dao.PanierDaoJdbc;
import sn.isep.marche.modele.Enums.Role;
import sn.isep.marche.modele.MarcheException;
import sn.isep.marche.modele.MarcheException.IntrouvableException;
import sn.isep.marche.modele.MarcheException.StockInsuffisantException;
import sn.isep.marche.modele.Offre;
import sn.isep.marche.modele.Records.LignePanier;
import sn.isep.marche.modele.Utilisateur;
import sn.isep.marche.util.Session;
import sn.isep.marche.util.Tx;

/** EF-16, RG-04. Le panier peut contenir des offres de plusieurs vendeurs. */
public class PanierService {
    private final PanierDao paniers = new PanierDaoJdbc();
    private final OffreDao offres = new OffreDaoJdbc();

    public List<LignePanier> contenu() {
        Utilisateur u = Session.exiger(Role.CLIENT, Role.VENDEUR);
        return Tx.lecture(c -> paniers.lignes(c, paniers.panierDuClient(c, u.getId())));
    }

    public BigDecimal total() {
        return contenu().stream().map(LignePanier::sousTotal).reduce(BigDecimal.ZERO, BigDecimal::add);
    }

    /** Ajoute une quantite ; RG-04 : le total pour cette offre ne depasse pas le stock disponible. */
    public void ajouter(long offreId, int quantite) {
        Utilisateur u = Session.exiger(Role.CLIENT, Role.VENDEUR);
        Validation.positif("quantite", quantite);
        Tx.transaction(c -> {
            long panierId = paniers.panierDuClient(c, u.getId());
            int deja = paniers.quantiteDe(c, panierId, offreId);
            verifier(c, offreId, deja + quantite, u);
            paniers.definirQuantite(c, panierId, offreId, deja + quantite);
            return null;
        });
    }

    /** Remplace la quantite ; 0 retire la ligne. */
    public void modifier(long offreId, int quantite) {
        Utilisateur u = Session.exiger(Role.CLIENT, Role.VENDEUR);
        Validation.positifOuNul("quantite", quantite);
        Tx.transaction(c -> {
            long panierId = paniers.panierDuClient(c, u.getId());
            if (quantite == 0) {
                paniers.retirer(c, panierId, offreId);
            } else {
                verifier(c, offreId, quantite, u);
                paniers.definirQuantite(c, panierId, offreId, quantite);
            }
            return null;
        });
    }

    public void retirer(long offreId) {
        Utilisateur u = Session.exiger(Role.CLIENT, Role.VENDEUR);
        Tx.transaction(c -> { paniers.retirer(c, paniers.panierDuClient(c, u.getId()), offreId); return null; });
    }

    public void vider() {
        Utilisateur u = Session.exiger(Role.CLIENT, Role.VENDEUR);
        Tx.transaction(c -> { paniers.vider(c, paniers.panierDuClient(c, u.getId())); return null; });
    }

    private void verifier(java.sql.Connection c, long offreId, int quantiteTotale, Utilisateur u) throws java.sql.SQLException {
        Offre o = offres.parId(c, offreId).orElseThrow(() -> new IntrouvableException("Offre introuvable."));
        if (!o.isActive()) throw new MarcheException("Cette offre n'est plus disponible.");
        if (quantiteTotale > o.stockDisponible()) {                       // RG-04
            throw new StockInsuffisantException("Stock insuffisant : seulement " + o.stockDisponible()
                + " unite(s) disponible(s) pour \"" + o.getNomProduit() + "\".");
        }
    }
}
