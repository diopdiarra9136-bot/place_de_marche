-- Campagne "AVANT optimisation" : retire les index de performance (les index de cles etrangeres restent).
USE place_de_marche;
ALTER TABLE produit DROP INDEX idx_produit_cat_marque;
ALTER TABLE produit DROP INDEX ft_produit;
ALTER TABLE produit_attribut DROP INDEX idx_attr_cle_valeur;
ALTER TABLE offre DROP INDEX idx_offre_filtre;
ALTER TABLE offre DROP INDEX idx_offre_boutique;
ALTER TABLE commande DROP INDEX idx_commande_client;
ALTER TABLE commande DROP INDEX idx_commande_statut;
ALTER TABLE sous_commande DROP INDEX idx_sc_boutique;
ALTER TABLE mouvement_stock DROP INDEX idx_mvt_offre;
ALTER TABLE evenement_suivi DROP INDEX idx_evt_exp;
