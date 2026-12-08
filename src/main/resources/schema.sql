-- Place de marche multi-vendeurs : schema MySQL 8
CREATE DATABASE IF NOT EXISTS place_de_marche CHARACTER SET utf8mb4 COLLATE utf8mb4_unicode_ci;
USE place_de_marche;

SET FOREIGN_KEY_CHECKS = 0;
DROP TABLE IF EXISTS avis, evenement_suivi, expedition, paiement, ligne_commande, sous_commande,
  commande, ligne_panier, panier, mouvement_stock, offre, produit_attribut, produit, categorie,
  adresse, boutique, utilisateur;
SET FOREIGN_KEY_CHECKS = 1;

CREATE TABLE utilisateur (
  id BIGINT AUTO_INCREMENT PRIMARY KEY,
  nom VARCHAR(100) NOT NULL,
  email VARCHAR(150) NOT NULL UNIQUE,
  mot_de_passe_hash VARCHAR(255) NOT NULL,
  telephone VARCHAR(30),
  role ENUM('CLIENT','VENDEUR','ADMIN') NOT NULL DEFAULT 'CLIENT',
  date_creation DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP
) ENGINE=InnoDB;

CREATE TABLE boutique (
  id BIGINT AUTO_INCREMENT PRIMARY KEY,
  vendeur_id BIGINT NOT NULL UNIQUE,
  nom VARCHAR(120) NOT NULL,
  description TEXT,
  coordonnees_reversement VARCHAR(200),
  statut ENUM('EN_ATTENTE','VALIDEE','SUSPENDUE') NOT NULL DEFAULT 'EN_ATTENTE',
  taux_commission DECIMAL(5,4) NULL,
  FOREIGN KEY (vendeur_id) REFERENCES utilisateur(id)
) ENGINE=InnoDB;

CREATE TABLE adresse (
  id BIGINT AUTO_INCREMENT PRIMARY KEY,
  client_id BIGINT NOT NULL,
  libelle VARCHAR(80),
  rue VARCHAR(200) NOT NULL,
  ville VARCHAR(100) NOT NULL,
  par_defaut BOOLEAN NOT NULL DEFAULT FALSE,
  FOREIGN KEY (client_id) REFERENCES utilisateur(id) ON DELETE CASCADE
) ENGINE=InnoDB;

-- Auto-association : arbre de categories
CREATE TABLE categorie (
  id BIGINT AUTO_INCREMENT PRIMARY KEY,
  nom VARCHAR(100) NOT NULL,
  parent_id BIGINT NULL,
  taux_commission DECIMAL(5,4) NULL,
  FOREIGN KEY (parent_id) REFERENCES categorie(id)
) ENGINE=InnoDB;

CREATE TABLE produit (
  id BIGINT AUTO_INCREMENT PRIMARY KEY,
  nom VARCHAR(200) NOT NULL,
  description TEXT,
  marque VARCHAR(100),
  categorie_id BIGINT NOT NULL,
  date_creation DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP,
  FOREIGN KEY (categorie_id) REFERENCES categorie(id),
  INDEX idx_produit_cat_marque (categorie_id, marque),
  FULLTEXT INDEX ft_produit (nom, description)
) ENGINE=InnoDB;

CREATE TABLE produit_attribut (
  produit_id BIGINT NOT NULL,
  cle VARCHAR(50) NOT NULL,
  valeur VARCHAR(100) NOT NULL,
  PRIMARY KEY (produit_id, cle),
  FOREIGN KEY (produit_id) REFERENCES produit(id) ON DELETE CASCADE,
  INDEX idx_attr_cle_valeur (cle, valeur)
) ENGINE=InnoDB;

-- RG-02 : une offre par (produit, boutique, etat) ; RG-07 : colonne version
CREATE TABLE offre (
  id BIGINT AUTO_INCREMENT PRIMARY KEY,
  produit_id BIGINT NOT NULL,
  boutique_id BIGINT NOT NULL,
  etat ENUM('NEUF','OCCASION') NOT NULL,
  prix DECIMAL(12,2) NOT NULL CHECK (prix >= 0),
  stock_physique INT NOT NULL DEFAULT 0 CHECK (stock_physique >= 0),
  stock_reserve INT NOT NULL DEFAULT 0 CHECK (stock_reserve >= 0),
  seuil_alerte INT NOT NULL DEFAULT 5,
  active BOOLEAN NOT NULL DEFAULT TRUE,
  version INT NOT NULL DEFAULT 0,
  note_moyenne DECIMAL(3,2) NOT NULL DEFAULT 0,
  date_creation DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP,
  FOREIGN KEY (produit_id) REFERENCES produit(id),
  FOREIGN KEY (boutique_id) REFERENCES boutique(id),
  UNIQUE KEY uq_offre (produit_id, boutique_id, etat),
  CHECK (stock_reserve <= stock_physique),
  INDEX idx_offre_filtre (active, prix),
  INDEX idx_offre_boutique (boutique_id, active)
) ENGINE=InnoDB;

CREATE TABLE mouvement_stock (
  id BIGINT AUTO_INCREMENT PRIMARY KEY,
  offre_id BIGINT NOT NULL,
  type ENUM('ENTREE','SORTIE','RESERVATION','LIBERATION','AJUSTEMENT') NOT NULL,
  quantite INT NOT NULL,
  date_mouvement DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP,
  FOREIGN KEY (offre_id) REFERENCES offre(id),
  INDEX idx_mvt_offre (offre_id, date_mouvement)
) ENGINE=InnoDB;

CREATE TABLE panier (
  id BIGINT AUTO_INCREMENT PRIMARY KEY,
  client_id BIGINT NOT NULL UNIQUE,
  FOREIGN KEY (client_id) REFERENCES utilisateur(id)
) ENGINE=InnoDB;

-- Association plusieurs-a-plusieurs panier <-> offre portee par une table
CREATE TABLE ligne_panier (
  panier_id BIGINT NOT NULL,
  offre_id BIGINT NOT NULL,
  quantite INT NOT NULL CHECK (quantite > 0),
  PRIMARY KEY (panier_id, offre_id),
  FOREIGN KEY (panier_id) REFERENCES panier(id) ON DELETE CASCADE,
  FOREIGN KEY (offre_id) REFERENCES offre(id)
) ENGINE=InnoDB;

CREATE TABLE commande (
  id BIGINT AUTO_INCREMENT PRIMARY KEY,
  client_id BIGINT NOT NULL,
  adresse_id BIGINT NULL,
  statut ENUM('EN_ATTENTE','PAYEE','EXPIREE','ANNULEE','LIVREE') NOT NULL DEFAULT 'EN_ATTENTE',
  date_creation DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP,
  total DECIMAL(12,2) NOT NULL DEFAULT 0,
  FOREIGN KEY (client_id) REFERENCES utilisateur(id),
  FOREIGN KEY (adresse_id) REFERENCES adresse(id),
  INDEX idx_commande_client (client_id, date_creation),
  INDEX idx_commande_statut (statut, date_creation)
) ENGINE=InnoDB;

CREATE TABLE sous_commande (
  id BIGINT AUTO_INCREMENT PRIMARY KEY,
  commande_id BIGINT NOT NULL,
  boutique_id BIGINT NOT NULL,
  statut ENUM('EN_ATTENTE','PAYEE','EN_PREPARATION','EXPEDIEE','LIVREE','ANNULEE') NOT NULL DEFAULT 'EN_ATTENTE',
  FOREIGN KEY (commande_id) REFERENCES commande(id) ON DELETE CASCADE,
  FOREIGN KEY (boutique_id) REFERENCES boutique(id),
  INDEX idx_sc_boutique (boutique_id, statut)
) ENGINE=InnoDB;

CREATE TABLE ligne_commande (
  id BIGINT AUTO_INCREMENT PRIMARY KEY,
  sous_commande_id BIGINT NOT NULL,
  offre_id BIGINT NOT NULL,
  quantite INT NOT NULL CHECK (quantite > 0),
  prix_unitaire DECIMAL(12,2) NOT NULL,
  taux_commission DECIMAL(5,4) NOT NULL,
  commission DECIMAL(12,2) NOT NULL,
  montant_net DECIMAL(12,2) NOT NULL,
  FOREIGN KEY (sous_commande_id) REFERENCES sous_commande(id) ON DELETE CASCADE,
  FOREIGN KEY (offre_id) REFERENCES offre(id)
) ENGINE=InnoDB;

-- RG-10 : idempotence grace a l'unicite de l'identifiant de transaction
CREATE TABLE paiement (
  id BIGINT AUTO_INCREMENT PRIMARY KEY,
  commande_id BIGINT NOT NULL,
  transaction_id VARCHAR(100) NOT NULL UNIQUE,
  montant DECIMAL(12,2) NOT NULL,
  statut ENUM('REUSSI','ECHEC','REMBOURSE') NOT NULL,
  date_paiement DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP,
  FOREIGN KEY (commande_id) REFERENCES commande(id)
) ENGINE=InnoDB;

CREATE TABLE expedition (
  id BIGINT AUTO_INCREMENT PRIMARY KEY,
  sous_commande_id BIGINT NOT NULL UNIQUE,
  transporteur VARCHAR(80) NOT NULL,
  numero_suivi VARCHAR(80) NOT NULL,
  FOREIGN KEY (sous_commande_id) REFERENCES sous_commande(id)
) ENGINE=InnoDB;

CREATE TABLE evenement_suivi (
  id BIGINT AUTO_INCREMENT PRIMARY KEY,
  expedition_id BIGINT NOT NULL,
  type ENUM('PREPAREE','EXPEDIEE','EN_TRANSIT','LIVREE','ECHEC') NOT NULL,
  date_evenement DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP,
  FOREIGN KEY (expedition_id) REFERENCES expedition(id) ON DELETE CASCADE,
  INDEX idx_evt_exp (expedition_id, date_evenement)
) ENGINE=InnoDB;

-- RG-14 : un seul avis par ligne de commande
CREATE TABLE avis (
  id BIGINT AUTO_INCREMENT PRIMARY KEY,
  ligne_commande_id BIGINT NOT NULL UNIQUE,
  client_id BIGINT NOT NULL,
  offre_id BIGINT NOT NULL,
  note TINYINT NOT NULL CHECK (note BETWEEN 1 AND 5),
  commentaire TEXT,
  date_avis DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP,
  FOREIGN KEY (ligne_commande_id) REFERENCES ligne_commande(id),
  FOREIGN KEY (client_id) REFERENCES utilisateur(id),
  FOREIGN KEY (offre_id) REFERENCES offre(id)
) ENGINE=InnoDB;


