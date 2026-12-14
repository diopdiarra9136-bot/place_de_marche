-- Plans d'execution a joindre au rapport (section Performance). Executer AVANT puis APRES perf_apres.sql.
USE place_de_marche;

-- 1. Recherche texte (FULLTEXT vs LIKE)
EXPLAIN SELECT o.id FROM offre o JOIN produit p ON p.id = o.produit_id JOIN boutique b ON b.id = o.boutique_id
 WHERE o.active = TRUE AND b.statut = 'VALIDEE' AND (p.nom LIKE '%phone%' OR p.description LIKE '%phone%')
 ORDER BY o.prix LIMIT 20;
EXPLAIN SELECT o.id FROM offre o JOIN produit p ON p.id = o.produit_id JOIN boutique b ON b.id = o.boutique_id
 WHERE o.active = TRUE AND b.statut = 'VALIDEE' AND MATCH(p.nom, p.description) AGAINST ('phone' IN NATURAL LANGUAGE MODE)
 ORDER BY o.prix LIMIT 20;

-- 2. Filtre categorie + marque
EXPLAIN SELECT p.id FROM produit p WHERE p.categorie_id = 6 AND p.marque = 'TechOne';

-- 3. Facette sur attribut
EXPLAIN SELECT pa.valeur, COUNT(*) FROM produit_attribut pa WHERE pa.cle = 'couleur' GROUP BY pa.valeur;

-- 4. Pagination : OFFSET profond vs keyset
EXPLAIN SELECT o.id FROM offre o ORDER BY o.id LIMIT 20 OFFSET 40000;
EXPLAIN SELECT o.id FROM offre o WHERE o.id > 40000 ORDER BY o.id LIMIT 20;

-- 5. Historique des commandes d'un client
EXPLAIN SELECT id FROM commande WHERE client_id = 12 ORDER BY date_creation DESC LIMIT 20;

-- 6. Sous-commandes a traiter d'un vendeur
EXPLAIN SELECT COUNT(*) FROM sous_commande WHERE boutique_id = 3 AND statut IN ('PAYEE','EN_PREPARATION');
