USE place_de_marche;

-- Comptes de test : mot de passe = "motdepasse123" pour tous (hash PBKDF2 genere au 1er lancement par Amorce.java)
-- Les comptes sont crees par la classe sn.isep.marche.util.Amorce afin que le hash soit valide.

INSERT INTO categorie (id, nom, parent_id, taux_commission) VALUES
 (1, 'Mode', NULL, NULL),
 (2, 'Electronique', NULL, 0.0800),
 (3, 'Maison', NULL, NULL),
 (4, 'Vetements', 1, NULL),
 (5, 'Chaussures', 1, NULL),
 (6, 'Telephones', 2, 0.0600),
 (7, 'Decoration', 3, NULL);

INSERT INTO produit (id, nom, description, marque, categorie_id) VALUES
 (1, 'Boubou brode', 'Boubou traditionnel brode a la main', 'Atelier Dakar', 4),
 (2, 'Sandales cuir', 'Sandales en cuir artisanal', 'Cuir Teranga', 5),
 (3, 'Smartphone X1', 'Telephone 128 Go double SIM', 'TechOne', 6),
 (4, 'Vase en terre cuite', 'Vase decoratif fait main', 'Poterie Thies', 7);

INSERT INTO produit_attribut (produit_id, cle, valeur) VALUES
 (1, 'couleur', 'bleu'), (1, 'taille', 'L'),
 (2, 'couleur', 'marron'), (2, 'taille', '42'),
 (3, 'couleur', 'noir'), (4, 'matiere', 'terre cuite');
 SELECT email, role FROM place_de_marche.utilisateur;