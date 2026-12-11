package sn.isep.marche.dao;

import java.math.BigDecimal;
import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Statement;
import java.sql.Timestamp;
import java.sql.Types;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import sn.isep.marche.modele.Commande;
import sn.isep.marche.modele.Enums.StatutCommande;
import sn.isep.marche.modele.Enums.StatutSousCommande;
import sn.isep.marche.modele.LigneCommande;
import sn.isep.marche.modele.Records.Releve;
import sn.isep.marche.modele.SousCommande;

public class CommandeDaoJdbc implements CommandeDao {
    private static final String CMD_COLS = "id, client_id, adresse_id, statut, date_creation, total";

    @Override
    public long inserer(Connection c, Commande cmd) throws SQLException {
        try (PreparedStatement ps = c.prepareStatement(
                "INSERT INTO commande (client_id, adresse_id, statut, date_creation, total) VALUES (?,?,?,?,?)",
                Statement.RETURN_GENERATED_KEYS)) {
            ps.setLong(1, cmd.getClientId());
            if (cmd.getAdresseId() == null) ps.setNull(2, Types.BIGINT); else ps.setLong(2, cmd.getAdresseId());
            ps.setString(3, cmd.getStatut().name());
            ps.setTimestamp(4, Timestamp.valueOf(cmd.getDateCreation()));
            ps.setBigDecimal(5, cmd.getTotal());
            ps.executeUpdate();
            try (ResultSet rs = ps.getGeneratedKeys()) { rs.next(); cmd.setId(rs.getLong(1)); }
        }
        for (SousCommande sc : cmd.getSousCommandes()) {
            sc.setCommandeId(cmd.getId());
            try (PreparedStatement ps = c.prepareStatement(
                    "INSERT INTO sous_commande (commande_id, boutique_id, statut) VALUES (?,?,?)",
                    Statement.RETURN_GENERATED_KEYS)) {
                ps.setLong(1, cmd.getId());
                ps.setLong(2, sc.getBoutiqueId());
                ps.setString(3, sc.getStatut().name());
                ps.executeUpdate();
                try (ResultSet rs = ps.getGeneratedKeys()) { rs.next(); sc.setId(rs.getLong(1)); }
            }
            try (PreparedStatement ps = c.prepareStatement(
                    "INSERT INTO ligne_commande (sous_commande_id, offre_id, quantite, prix_unitaire, "
                    + "taux_commission, commission, montant_net) VALUES (?,?,?,?,?,?,?)")) {
                for (LigneCommande l : sc.getLignes()) {
                    ps.setLong(1, sc.getId());
                    ps.setLong(2, l.getOffreId());
                    ps.setInt(3, l.getQuantite());
                    ps.setBigDecimal(4, l.getPrixUnitaire());
                    ps.setBigDecimal(5, l.getTauxCommission());
                    ps.setBigDecimal(6, l.getCommission());
                    ps.setBigDecimal(7, l.getMontantNet());
                    ps.addBatch();
                }
                ps.executeBatch();
            }
        }
        return cmd.getId();
    }

    @Override
    public Optional<Commande> parId(Connection c, long id) throws SQLException {
        return charger(c, "SELECT " + CMD_COLS + " FROM commande WHERE id = ?", id);
    }

    @Override
    public Optional<Commande> parIdPourMiseAJour(Connection c, long id) throws SQLException {
        return charger(c, "SELECT " + CMD_COLS + " FROM commande WHERE id = ? FOR UPDATE", id);
    }

    private Optional<Commande> charger(Connection c, String sql, long id) throws SQLException {
        Commande cmd;
        try (PreparedStatement ps = c.prepareStatement(sql)) {
            ps.setLong(1, id);
            try (ResultSet rs = ps.executeQuery()) {
                if (!rs.next()) return Optional.empty();
                cmd = mapCommande(rs);
            }
        }
        chargerDetails(c, List.of(cmd));
        return Optional.of(cmd);
    }

    /** Charge sous-commandes et lignes pour plusieurs commandes en 2 requetes (IN). */
    private void chargerDetails(Connection c, List<Commande> commandes) throws SQLException {
        if (commandes.isEmpty()) return;
        Map<Long, Commande> parId = new HashMap<>();
        StringBuilder in = new StringBuilder();
        for (Commande cmd : commandes) { parId.put(cmd.getId(), cmd); in.append(in.length() == 0 ? "?" : ",?"); }
        Map<Long, SousCommande> scParId = new HashMap<>();
        try (PreparedStatement ps = c.prepareStatement(
                "SELECT sc.id, sc.commande_id, sc.boutique_id, sc.statut, b.nom FROM sous_commande sc "
                + "JOIN boutique b ON b.id = sc.boutique_id WHERE sc.commande_id IN (" + in + ") ORDER BY sc.id")) {
            int i = 1;
            for (Commande cmd : commandes) ps.setLong(i++, cmd.getId());
            try (ResultSet rs = ps.executeQuery()) {
                while (rs.next()) {
                    SousCommande sc = mapSousCommande(rs);
                    sc.setNomBoutique(rs.getString(5));
                    scParId.put(sc.getId(), sc);
                    parId.get(sc.getCommandeId()).getSousCommandes().add(sc);
                }
            }
        }
        if (scParId.isEmpty()) return;
        StringBuilder in2 = new StringBuilder();
        for (int k = 0; k < scParId.size(); k++) in2.append(k == 0 ? "?" : ",?");
        try (PreparedStatement ps = c.prepareStatement(
                "SELECT lc.id, lc.sous_commande_id, lc.offre_id, lc.quantite, lc.prix_unitaire, lc.taux_commission, "
                + "lc.commission, lc.montant_net, p.nom FROM ligne_commande lc JOIN offre o ON o.id = lc.offre_id "
                + "JOIN produit p ON p.id = o.produit_id WHERE lc.sous_commande_id IN (" + in2 + ") ORDER BY lc.id")) {
            int i = 1;
            for (Long scId : scParId.keySet()) ps.setLong(i++, scId);
            try (ResultSet rs = ps.executeQuery()) {
                while (rs.next()) {
                    LigneCommande l = new LigneCommande();
                    l.setId(rs.getLong(1));
                    l.setSousCommandeId(rs.getLong(2));
                    l.setOffreId(rs.getLong(3));
                    l.setQuantite(rs.getInt(4));
                    l.setPrixUnitaire(rs.getBigDecimal(5));
                    l.setTauxCommission(rs.getBigDecimal(6));
                    l.setCommission(rs.getBigDecimal(7));
                    l.setMontantNet(rs.getBigDecimal(8));
                    l.setLibelle(rs.getString(9));
                    scParId.get(l.getSousCommandeId()).getLignes().add(l);
                }
            }
        }
    }

    @Override
    public List<Commande> parClient(Connection c, long clientId, int page, int taille) throws SQLException {
        int t = Math.min(taille, 50);
        List<Commande> res = new ArrayList<>();
        try (PreparedStatement ps = c.prepareStatement("SELECT " + CMD_COLS
                + " FROM commande WHERE client_id = ? ORDER BY date_creation DESC, id DESC LIMIT ? OFFSET ?")) {
            ps.setLong(1, clientId);
            ps.setInt(2, t);
            ps.setInt(3, page * t);
            try (ResultSet rs = ps.executeQuery()) { while (rs.next()) res.add(mapCommande(rs)); }
        }
        chargerDetails(c, res);
        return res;
    }

    @Override
    public List<SousCommande> sousCommandesDeBoutique(Connection c, long boutiqueId, StatutSousCommande filtre,
                                                      int page, int taille) throws SQLException {
        int t = Math.min(taille, 50);
        String sql = "SELECT sc.id, sc.commande_id, sc.boutique_id, sc.statut, b.nom FROM sous_commande sc "
            + "JOIN boutique b ON b.id = sc.boutique_id WHERE sc.boutique_id = ? "
            + (filtre != null ? "AND sc.statut = ? " : "") + "ORDER BY sc.id DESC LIMIT ? OFFSET ?";
        List<SousCommande> res = new ArrayList<>();
        try (PreparedStatement ps = c.prepareStatement(sql)) {
            int i = 1;
            ps.setLong(i++, boutiqueId);
            if (filtre != null) ps.setString(i++, filtre.name());
            ps.setInt(i++, t);
            ps.setInt(i, page * t);
            try (ResultSet rs = ps.executeQuery()) {
                while (rs.next()) { SousCommande sc = mapSousCommande(rs); sc.setNomBoutique(rs.getString(5)); res.add(sc); }
            }
        }
        remplirLignes(c, res);
        return res;
    }

    @Override
    public Optional<SousCommande> sousCommandeParId(Connection c, long id) throws SQLException {
        List<SousCommande> res = new ArrayList<>();
        try (PreparedStatement ps = c.prepareStatement(
                "SELECT sc.id, sc.commande_id, sc.boutique_id, sc.statut, b.nom FROM sous_commande sc "
                + "JOIN boutique b ON b.id = sc.boutique_id WHERE sc.id = ?")) {
            ps.setLong(1, id);
            try (ResultSet rs = ps.executeQuery()) {
                while (rs.next()) { SousCommande sc = mapSousCommande(rs); sc.setNomBoutique(rs.getString(5)); res.add(sc); }
            }
        }
        remplirLignes(c, res);
        return res.stream().findFirst();
    }

    private void remplirLignes(Connection c, List<SousCommande> scs) throws SQLException {
        if (scs.isEmpty()) return;
        Map<Long, SousCommande> map = new HashMap<>();
        StringBuilder in = new StringBuilder();
        for (SousCommande sc : scs) { map.put(sc.getId(), sc); in.append(in.length() == 0 ? "?" : ",?"); }
        try (PreparedStatement ps = c.prepareStatement(
                "SELECT lc.id, lc.sous_commande_id, lc.offre_id, lc.quantite, lc.prix_unitaire, lc.taux_commission, "
                + "lc.commission, lc.montant_net, p.nom FROM ligne_commande lc JOIN offre o ON o.id = lc.offre_id "
                + "JOIN produit p ON p.id = o.produit_id WHERE lc.sous_commande_id IN (" + in + ") ORDER BY lc.id")) {
            int i = 1;
            for (SousCommande sc : scs) ps.setLong(i++, sc.getId());
            try (ResultSet rs = ps.executeQuery()) {
                while (rs.next()) {
                    LigneCommande l = new LigneCommande();
                    l.setId(rs.getLong(1));
                    l.setSousCommandeId(rs.getLong(2));
                    l.setOffreId(rs.getLong(3));
                    l.setQuantite(rs.getInt(4));
                    l.setPrixUnitaire(rs.getBigDecimal(5));
                    l.setTauxCommission(rs.getBigDecimal(6));
                    l.setCommission(rs.getBigDecimal(7));
                    l.setMontantNet(rs.getBigDecimal(8));
                    l.setLibelle(rs.getString(9));
                    map.get(l.getSousCommandeId()).getLignes().add(l);
                }
            }
        }
    }

    @Override
    public void majStatut(Connection c, long commandeId, StatutCommande statut) throws SQLException {
        try (PreparedStatement ps = c.prepareStatement("UPDATE commande SET statut = ? WHERE id = ?")) {
            ps.setString(1, statut.name());
            ps.setLong(2, commandeId);
            ps.executeUpdate();
        }
    }

    @Override
    public void majStatutSousCommande(Connection c, long id, StatutSousCommande statut) throws SQLException {
        try (PreparedStatement ps = c.prepareStatement("UPDATE sous_commande SET statut = ? WHERE id = ?")) {
            ps.setString(1, statut.name());
            ps.setLong(2, id);
            ps.executeUpdate();
        }
    }

    @Override
    public void majStatutSousCommandesDeCommande(Connection c, long commandeId, StatutSousCommande statut) throws SQLException {
        try (PreparedStatement ps = c.prepareStatement("UPDATE sous_commande SET statut = ? WHERE commande_id = ?")) {
            ps.setString(1, statut.name());
            ps.setLong(2, commandeId);
            ps.executeUpdate();
        }
    }

    @Override
    public List<Long> expirees(Connection c, LocalDateTime avant) throws SQLException {
        List<Long> res = new ArrayList<>();
        try (PreparedStatement ps = c.prepareStatement(
                "SELECT id FROM commande WHERE statut = 'EN_ATTENTE' AND date_creation < ?")) {
            ps.setTimestamp(1, Timestamp.valueOf(avant));
            try (ResultSet rs = ps.executeQuery()) { while (rs.next()) res.add(rs.getLong(1)); }
        }
        return res;
    }

    @Override
    public Releve releve(Connection c, long boutiqueId, LocalDateTime debut, LocalDateTime fin) throws SQLException {
        String sql = "SELECT COALESCE(SUM(lc.prix_unitaire * lc.quantite), 0), COALESCE(SUM(lc.commission), 0), "
            + "COALESCE(SUM(lc.montant_net), 0) FROM ligne_commande lc "
            + "JOIN sous_commande sc ON sc.id = lc.sous_commande_id JOIN commande cm ON cm.id = sc.commande_id "
            + "WHERE sc.boutique_id = ? AND sc.statut IN ('PAYEE','EN_PREPARATION','EXPEDIEE','LIVREE') "
            + "AND cm.date_creation >= ? AND cm.date_creation < ?";
        try (PreparedStatement ps = c.prepareStatement(sql)) {
            ps.setLong(1, boutiqueId);
            ps.setTimestamp(2, Timestamp.valueOf(debut));
            ps.setTimestamp(3, Timestamp.valueOf(fin));
            try (ResultSet rs = ps.executeQuery()) {
                rs.next();
                return new Releve(rs.getBigDecimal(1), rs.getBigDecimal(2), rs.getBigDecimal(3));
            }
        }
    }

    @Override
    public BigDecimal commissionsPercues(Connection c) throws SQLException {
        try (PreparedStatement ps = c.prepareStatement(
                "SELECT COALESCE(SUM(lc.commission), 0) FROM ligne_commande lc "
                + "JOIN sous_commande sc ON sc.id = lc.sous_commande_id "
                + "WHERE sc.statut IN ('PAYEE','EN_PREPARATION','EXPEDIEE','LIVREE')");
             ResultSet rs = ps.executeQuery()) {
            rs.next();
            return rs.getBigDecimal(1);
        }
    }

    @Override
    public long compterSousCommandesATraiter(Connection c, long boutiqueId) throws SQLException {
        try (PreparedStatement ps = c.prepareStatement(
                "SELECT COUNT(*) FROM sous_commande WHERE boutique_id = ? AND statut IN ('PAYEE','EN_PREPARATION')")) {
            ps.setLong(1, boutiqueId);
            try (ResultSet rs = ps.executeQuery()) { rs.next(); return rs.getLong(1); }
        }
    }

    @Override
    public Optional<Long> offreDeLigneLivree(Connection c, long ligneId, long clientId) throws SQLException {
        try (PreparedStatement ps = c.prepareStatement(
                "SELECT lc.offre_id FROM ligne_commande lc JOIN sous_commande sc ON sc.id = lc.sous_commande_id "
                + "JOIN commande cm ON cm.id = sc.commande_id "
                + "WHERE lc.id = ? AND cm.client_id = ? AND sc.statut = 'LIVREE'")) {
            ps.setLong(1, ligneId);
            ps.setLong(2, clientId);
            try (ResultSet rs = ps.executeQuery()) { return rs.next() ? Optional.of(rs.getLong(1)) : Optional.empty(); }
        }
    }

    private static Commande mapCommande(ResultSet rs) throws SQLException {
        Commande cmd = new Commande();
        cmd.setId(rs.getLong("id"));
        cmd.setClientId(rs.getLong("client_id"));
        long adr = rs.getLong("adresse_id");
        cmd.setAdresseId(rs.wasNull() ? null : adr);
        cmd.setStatut(StatutCommande.valueOf(rs.getString("statut")));
        cmd.setDateCreation(rs.getTimestamp("date_creation").toLocalDateTime());
        cmd.setTotal(rs.getBigDecimal("total"));
        return cmd;
    }

    private static SousCommande mapSousCommande(ResultSet rs) throws SQLException {
        SousCommande sc = new SousCommande();
        sc.setId(rs.getLong(1));
        sc.setCommandeId(rs.getLong(2));
        sc.setBoutiqueId(rs.getLong(3));
        sc.setStatut(StatutSousCommande.valueOf(rs.getString(4)));
        return sc;
    }
}
