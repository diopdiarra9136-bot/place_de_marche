package sn.isep.marche.dao;

import java.math.BigDecimal;
import java.sql.Connection;
import java.sql.SQLException;
import java.util.List;
import java.util.Optional;
import sn.isep.marche.modele.Boutique;
import sn.isep.marche.modele.Enums.StatutBoutique;

public interface BoutiqueDao {
    long inserer(Connection c, Boutique b) throws SQLException;
    Optional<Boutique> parId(Connection c, long id) throws SQLException;
    Optional<Boutique> parVendeur(Connection c, long vendeurId) throws SQLException;
    List<Boutique> parStatut(Connection c, StatutBoutique statut) throws SQLException;
    List<Boutique> toutes(Connection c) throws SQLException;
    void majStatut(Connection c, long id, StatutBoutique statut) throws SQLException;
    void majTaux(Connection c, long id, BigDecimal taux) throws SQLException;
    /** RG-01 : la suspension desactive toutes les offres de la boutique. */
    int desactiverOffres(Connection c, long boutiqueId) throws SQLException;
}
