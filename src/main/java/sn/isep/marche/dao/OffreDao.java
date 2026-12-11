package sn.isep.marche.dao;

import java.math.BigDecimal;
import java.sql.Connection;
import java.sql.SQLException;
import java.util.List;
import java.util.Optional;
import sn.isep.marche.modele.Enums.TypeMouvement;
import sn.isep.marche.modele.Offre;
import sn.isep.marche.modele.Records.MouvementStock;

public interface OffreDao {
    long inserer(Connection c, Offre o) throws SQLException;
    Optional<Offre> parId(Connection c, long id) throws SQLException;
    /** Verrouillage pessimiste : SELECT ... FOR UPDATE (RG-07). */
    Optional<Offre> parIdPourMiseAJour(Connection c, long id) throws SQLException;
    /** Verrouillage optimiste : UPDATE ... WHERE id = ? AND version = ? ; renvoie false si conflit. */
    boolean majStockOptimiste(Connection c, Offre o) throws SQLException;
    void majPrix(Connection c, long id, BigDecimal prix) throws SQLException;
    void majActive(Connection c, long id, boolean active) throws SQLException;
    boolean existe(Connection c, long produitId, long boutiqueId, String etat) throws SQLException;
    List<Offre> parBoutique(Connection c, long boutiqueId, int page, int taille) throws SQLException;
    List<Offre> parProduit(Connection c, long produitId) throws SQLException;
    /** Pagination par curseur (keyset) : WHERE id > ? ORDER BY id LIMIT ? */
    List<Offre> pageKeyset(Connection c, long apresId, int taille) throws SQLException;
    /** Pagination classique LIMIT/OFFSET, pour la comparaison de performance. */
    List<Offre> pageOffset(Connection c, int offset, int taille) throws SQLException;
    /** Offres en vente (active, boutique validee), triees par nom puis prix : catalogue de base. */
    List<Offre> actives(Connection c, int page, int taille) throws SQLException;
    List<Offre> sousSeuil(Connection c, long boutiqueId) throws SQLException;
    void journaliser(Connection c, long offreId, TypeMouvement type, int quantite) throws SQLException;
    List<MouvementStock> historique(Connection c, long offreId, int limite) throws SQLException;
    void majNoteMoyenne(Connection c, long offreId) throws SQLException;
}
