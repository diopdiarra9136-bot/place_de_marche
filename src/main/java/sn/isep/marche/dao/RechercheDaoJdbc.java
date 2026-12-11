package sn.isep.marche.dao;

public package sn.isep.marche.dao;

import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import sn.isep.marche.modele.Recherche.Critere;
import sn.isep.marche.modele.Recherche.ResultatOffre;

/**
 * Recherche a facettes. La clause WHERE est construite dynamiquement, mais uniquement a partir
 * de fragments SQL constants ; toutes les valeurs passent par des parametres (PreparedStatement).
 */
public class RechercheDaoJdbc implements RechercheDao {

    /** Faux = recherche LIKE (campagne "avant optimisation", sans index FULLTEXT). */
    public static volatile boolean FULLTEXT = true;

    private static final String FROM =
        "FROM offre o JOIN produit p ON p.id = o.produit_id JOIN boutique b ON b.id = o.boutique_id ";

    private static final class Filtre {
        final StringBuilder where = new StringBuilder("WHERE o.active = TRUE AND b.statut = 'VALIDEE'");
        final List<Object> params = new ArrayList<>();
        boolean texte;
    }

    private Filtre construire(Critere k) {
        Filtre f = new Filtre();
        if (k.texte != null && !k.texte.isBlank()) {
            // index FULLTEXT sur produit(nom, description) ; repli LIKE pour les mots trop courts
            if (FULLTEXT && k.texte.trim().length() >= 3) {
                f.where.append(" AND MATCH(p.nom, p.description) AGAINST (? IN NATURAL LANGUAGE MODE)");
                f.params.add(k.texte.trim());
                f.texte = true;
            } else {
                // repli : mot trop court pour FULLTEXT, ou mode "avant optimisation"
                f.where.append(" AND (p.nom LIKE ? OR p.description LIKE ?)");
                String like = (FULLTEXT ? "" : "%") + k.texte.trim() + "%";
                f.params.add(like);
                f.params.add(like);
            }
        }
        if (!k.categorieIds.isEmpty()) {
            f.where.append(" AND p.categorie_id IN (");
            for (int i = 0; i < k.categorieIds.size(); i++) f.where.append(i == 0 ? "?" : ",?");
            f.where.append(")");
            f.params.addAll(k.categorieIds);
        }
        if (k.prixMin != null) { f.where.append(" AND o.prix >= ?"); f.params.add(k.prixMin); }
        if (k.prixMax != null) { f.where.append(" AND o.prix <= ?"); f.params.add(k.prixMax); }
        if (k.boutiqueId != null) { f.where.append(" AND o.boutique_id = ?"); f.params.add(k.boutiqueId); }
        if (k.marque != null && !k.marque.isBlank()) { f.where.append(" AND p.marque = ?"); f.params.add(k.marque); }
        if (k.disponibleSeulement) f.where.append(" AND (o.stock_physique - o.stock_reserve) > 0");
        if (k.noteMin != null) { f.where.append(" AND o.note_moyenne >= ?"); f.params.add(k.noteMin); }
        for (Map.Entry<String, String> a : k.attributs.entrySet()) {
            f.where.append(" AND EXISTS (SELECT 1 FROM produit_attribut a WHERE a.produit_id = p.id AND a.cle = ? AND a.valeur = ?)");
            f.params.add(a.getKey());
            f.params.add(a.getValue());
        }
        return f;
    }

    private static void lier(PreparedStatement ps, List<Object> params, int depart) throws SQLException {
        int i = depart;
        for (Object p : params) ps.setObject(i++, p);
    }

    @Override
    public long compter(Connection c, Critere k) throws SQLException {
        Filtre f = construire(k);
        try (PreparedStatement ps = c.prepareStatement("SELECT COUNT(*) " + FROM + f.where)) {
            lier(ps, f.params, 1);
            try (ResultSet rs = ps.executeQuery()) { rs.next(); return rs.getLong(1); }
        }
    }

    @Override
    public List<ResultatOffre> chercher(Connection c, Critere k) throws SQLException {
        Filtre f = construire(k);
        String tri = switch (k.tri) {
            case PRIX_CROISSANT -> "ORDER BY o.prix ASC, o.id";
            case PRIX_DECROISSANT -> "ORDER BY o.prix DESC, o.id";
            case NOUVEAUTE -> "ORDER BY o.date_creation DESC, o.id DESC";
            case PERTINENCE -> f.texte
                ? "ORDER BY MATCH(p.nom, p.description) AGAINST (? IN NATURAL LANGUAGE MODE) DESC, o.id"
                : "ORDER BY o.note_moyenne DESC, o.id";
        };
        String sql = "SELECT o.id, p.id, p.nom, p.marque, b.nom, o.prix, (o.stock_physique - o.stock_reserve), "
            + "o.note_moyenne, o.etat " + FROM + f.where + " " + tri + " LIMIT ? OFFSET ?";
        List<ResultatOffre> res = new ArrayList<>();
        try (PreparedStatement ps = c.prepareStatement(sql)) {
            lier(ps, f.params, 1);
            int i = f.params.size() + 1;
            if (k.tri == sn.isep.marche.modele.Recherche.Tri.PERTINENCE && f.texte) ps.setString(i++, k.texte.trim());
            int taille = k.tailleEffective();
            ps.setInt(i++, taille);
            ps.setInt(i, k.page * taille);
            try (ResultSet rs = ps.executeQuery()) {
                while (rs.next()) {
                    res.add(new ResultatOffre(rs.getLong(1), rs.getLong(2), rs.getString(3), rs.getString(4),
                        rs.getString(5), rs.getBigDecimal(6), Math.max(0, rs.getInt(7)), rs.getBigDecimal(8), rs.getString(9)));
                }
            }
        }
        return res;
    }

    @Override
    public Map<String, Map<String, Long>> facettes(Connection c, Critere k) throws SQLException {
        Filtre f = construire(k);
        Map<String, Map<String, Long>> res = new LinkedHashMap<>();
        res.put("Marque", groupe(c, "SELECT p.marque, COUNT(*) " + FROM + f.where + " AND p.marque IS NOT NULL GROUP BY p.marque ORDER BY 2 DESC LIMIT 20", f));
        res.put("Vendeur", groupe(c, "SELECT b.nom, COUNT(*) " + FROM + f.where + " GROUP BY b.nom ORDER BY 2 DESC LIMIT 20", f));
        res.put("Etat", groupe(c, "SELECT o.etat, COUNT(*) " + FROM + f.where + " GROUP BY o.etat", f));
        // attributs : une seule requete groupee (cle, valeur), pas une requete par attribut
        String sqlAttr = "SELECT pa.cle, pa.valeur, COUNT(*) " + FROM
            + "JOIN produit_attribut pa ON pa.produit_id = p.id " + f.where
            + " GROUP BY pa.cle, pa.valeur ORDER BY pa.cle, 3 DESC LIMIT 100";
        try (PreparedStatement ps = c.prepareStatement(sqlAttr)) {
            lier(ps, f.params, 1);
            try (ResultSet rs = ps.executeQuery()) {
                while (rs.next()) {
                    res.computeIfAbsent(rs.getString(1), x -> new LinkedHashMap<>()).put(rs.getString(2), rs.getLong(3));
                }
            }
        }
        return res;
    }

    private Map<String, Long> groupe(Connection c, String sql, Filtre f) throws SQLException {
        Map<String, Long> res = new LinkedHashMap<>();
        try (PreparedStatement ps = c.prepareStatement(sql)) {
            lier(ps, f.params, 1);
            try (ResultSet rs = ps.executeQuery()) { while (rs.next()) res.put(rs.getString(1), rs.getLong(2)); }
        }
        return res;
    }
} 
    

