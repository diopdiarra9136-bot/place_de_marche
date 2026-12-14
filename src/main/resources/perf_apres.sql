-- Campagne "APRES optimisation" : (re)cree les index composites et FULLTEXT justifies par EXPLAIN.
USE place_de_marche;
ALTER TABLE produit ADD INDEX idx_produit_cat_marque (categorie_id, marque);
ALTER TABLE produit ADD FULLTEXT INDEX ft_produit (nom, description);
ALTER TABLE produit_attribut ADD INDEX idx_attr_cle_valeur (cle, valeur);
ALTER TABLE offre ADD INDEX idx_offre_filtre (active, prix);
ALTER TABLE offre ADD INDEX idx_offre_boutique (boutique_id, active);
ALTER TABLE commande ADD INDEX idx_commande_client (client_id, date_creation);
ALTER TABLE commande ADD INDEX idx_commande_statut (statut, date_creation);
ALTER TABLE sous_commande ADD INDEX idx_sc_boutique (boutique_id, statut);
ALTER TABLE mouvement_stock ADD INDEX idx_mvt_offre (offre_id, date_mouvement);
ALTER TABLE evenement_suivi ADD INDEX idx_evt_exp (expedition_id, date_evenement);
ANALYZE TABLE produit, produit_attribut, offre, commande, sous_commande;
