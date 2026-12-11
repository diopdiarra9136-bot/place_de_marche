package sn.isep.marche.dao;

import java.sql.Connection;
import java.sql.SQLException;
import java.util.List;
import sn.isep.marche.modele.Records.LignePanier;

public interface PanierDao {
    /** Renvoie l'id du panier du client, le creant au besoin. */
    long panierDuClient(Connection c, long clientId) throws SQLException;
    /** Lignes avec libelle et prix en une seule requete (jointure). */
    List<LignePanier> lignes(Connection c, long panierId) throws SQLException;
    void definirQuantite(Connection c, long panierId, long offreId, int quantite) throws SQLException;
    int quantiteDe(Connection c, long panierId, long offreId) throws SQLException;
    void retirer(Connection c, long panierId, long offreId) throws SQLException;
    void vider(Connection c, long panierId) throws SQLException;
}
