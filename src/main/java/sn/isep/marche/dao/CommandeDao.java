package sn.isep.marche.dao;

import java.math.BigDecimal;
import java.sql.Connection;
import java.sql.SQLException;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;
import sn.isep.marche.modele.Commande;
import sn.isep.marche.modele.Enums.StatutCommande;
import sn.isep.marche.modele.Enums.StatutSousCommande;
import sn.isep.marche.modele.Records.Releve;
import sn.isep.marche.modele.SousCommande;

public interface CommandeDao {
    /** Insere la commande, ses sous-commandes et leurs lignes (executeBatch). */
    long inserer(Connection c, Commande cmd) throws SQLException;
    /** Charge commande + sous-commandes + lignes en 3 requetes (pas de N+1). */
    Optional<Commande> parId(Connection c, long id) throws SQLException;
    Optional<Commande> parIdPourMiseAJour(Connection c, long id) throws SQLException;
    List<Commande> parClient(Connection c, long clientId, int page, int taille) throws SQLException;
    List<SousCommande> sousCommandesDeBoutique(Connection c, long boutiqueId, StatutSousCommande filtre, int page, int taille) throws SQLException;
    Optional<SousCommande> sousCommandeParId(Connection c, long id) throws SQLException;
    void majStatut(Connection c, long commandeId, StatutCommande statut) throws SQLException;
    void majStatutSousCommande(Connection c, long sousCommandeId, StatutSousCommande statut) throws SQLException;
    void majStatutSousCommandesDeCommande(Connection c, long commandeId, StatutSousCommande statut) throws SQLException;
    /** Commandes EN_ATTENTE creees avant la date donnee (RG-06). */
    List<Long> expirees(Connection c, LocalDateTime avant) throws SQLException;
    /** Chiffre d'affaires brut / commissions / net d'une boutique sur une periode (sous-commandes payees ou au-dela). */
    Releve releve(Connection c, long boutiqueId, LocalDateTime debut, LocalDateTime fin) throws SQLException;
    BigDecimal commissionsPercues(Connection c) throws SQLException;
    long compterSousCommandesATraiter(Connection c, long boutiqueId) throws SQLException;
    /** Un client a-t-il recu (LIVREE) cette ligne ? Renvoie l'offre ou empty (RG-14). */
    Optional<Long> offreDeLigneLivree(Connection c, long ligneId, long clientId) throws SQLException;
}
