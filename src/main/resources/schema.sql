-- =====================================================================
--  PLACE DE MARCHE MULTI-VENDEURS : BASE DE DONNEES MySQL 8 (commentee)
--  17 tables, en 6 groupes :
--    1. Les personnes      : utilisateur, adresse, boutique
--    2. Le catalogue       : categorie, produit, produit_attribut, offre
--    3. Le stock           : mouvement_stock
--    4. Le panier          : panier, ligne_panier
--    5. Les commandes      : commande, sous_commande, ligne_commande
--    6. Paiement, livraison, avis : paiement, expedition, evenement_suivi, avis
--  Execution : ce fichier cree la base puis les tables. Il supprime d'abord
--  les anciennes tables : ne pas le relancer sur des donnees a garder.
-- =====================================================================

CREATE DATABASE IF NOT EXISTS marketplace CHARACTER SET utf8mb4 COLLATE utf8mb4_unicode_ci;
USE marketplace;

-- On coupe la verification des cles etrangeres le temps de supprimer les tables
SET FOREIGN_KEY_CHECKS = 0;
DROP TABLE IF EXISTS avis, evenement_suivi, expedition, paiement, ligne_commande, sous_commande,
  commande, ligne_panier, panier, mouvement_stock, offre, produit_attribut, produit, categorie,
  adresse, boutique, utilisateur;
SET FOREIGN_KEY_CHECKS = 1;


-- =====================================================================
--  1. LES PERSONNES
-- =====================================================================

-- Tout le monde : clients, vendeurs et administrateurs (le role les distingue).
CREATE TABLE utilisateur (
  id                BIGINT AUTO_INCREMENT PRIMARY KEY,           -- numero unique
  nom               VARCHAR(100) NOT NULL,
  email             VARCHAR(150) NOT NULL UNIQUE,                -- un e-mail = un seul compte
  mot_de_passe_hash VARCHAR(255) NOT NULL,                       -- jamais le mot de passe en clair
  telephone         VARCHAR(30),
  role              ENUM('CLIENT','VENDEUR','ADMIN') NOT NULL DEFAULT 'CLIENT',
  date_creation     DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP
) ENGINE=InnoDB;

-- La boutique d'un vendeur. UNIQUE sur vendeur_id : un vendeur = une boutique.
CREATE TABLE boutique (
  id                      BIGINT AUTO_INCREMENT PRIMARY KEY,
  vendeur_id              BIGINT NOT NULL UNIQUE,
  nom                     VARCHAR(120) NOT NULL,
  description             TEXT,
  coordonnees_reversement VARCHAR(200),                          -- ou verser l'argent au vendeur
  statut                  ENUM('EN_ATTENTE','VALIDEE','SUSPENDUE') NOT NULL DEFAULT 'EN_ATTENTE',
  taux_commission         DECIMAL(5,4) NULL,                     -- taux propre au vendeur (ex. 0.0500 = 5 %), vide = pas de taux propre
  FOREIGN KEY (vendeur_id) REFERENCES utilisateur(id)
) ENGINE=InnoDB;

-- Les adresses de livraison d'un client (plusieurs possibles, une par defaut).
CREATE TABLE adresse (
  id         BIGINT AUTO_INCREMENT PRIMARY KEY,
  client_id  BIGINT NOT NULL,
  libelle    VARCHAR(80),                                        -- ex. "Domicile"
  rue        VARCHAR(200) NOT NULL,
  ville      VARCHAR(100) NOT NULL,
  par_defaut BOOLEAN NOT NULL DEFAULT FALSE,
  FOREIGN KEY (client_id) REFERENCES utilisateur(id) ON DELETE CASCADE   -- compte supprime = adresses supprimees
) ENGINE=InnoDB;


-- =====================================================================
--  2. LE CATALOGUE
-- =====================================================================

-- Les categories, en arbre : parent_id pointe vers la categorie du dessus
-- (ex. "Telephones" a pour parent "Electronique"). Vide = categorie racine.
CREATE TABLE categorie (
  id              BIGINT AUTO_INCREMENT PRIMARY KEY,
  nom             VARCHAR(100) NOT NULL,
  parent_id       BIGINT NULL,
  taux_commission DECIMAL(5,4) NULL,                             -- taux de la categorie, vide = on remonte au parent
  FOREIGN KEY (parent_id) REFERENCES categorie(id)
) ENGINE=InnoDB;

-- La fiche d'un produit : ni prix, ni stock (ils sont dans "offre").
CREATE TABLE produit (
  id            BIGINT AUTO_INCREMENT PRIMARY KEY,
  nom           VARCHAR(200) NOT NULL,
  description   TEXT,
  marque        VARCHAR(100),
  categorie_id  BIGINT NOT NULL,
  date_creation DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP,
  FOREIGN KEY (categorie_id) REFERENCES categorie(id),
  INDEX idx_produit_cat_marque (categorie_id, marque),           -- accelere le filtre categorie + marque
  FULLTEXT INDEX ft_produit (nom, description)                   -- accelere la recherche par mots
) ENGINE=InnoDB;

-- Les caracteristiques d'un produit : couleur=rouge, taille=42, matiere=cuir...
-- Cle primaire (produit_id, cle) : un produit n'a qu'une valeur par caracteristique.
CREATE TABLE produit_attribut (
  produit_id BIGINT NOT NULL,
  cle        VARCHAR(50) NOT NULL,
  valeur     VARCHAR(100) NOT NULL,
  PRIMARY KEY (produit_id, cle),
  FOREIGN KEY (produit_id) REFERENCES produit(id) ON DELETE CASCADE,
  INDEX idx_attr_cle_valeur (cle, valeur)                        -- accelere les facettes (couleur : rouge (12)...)
) ENGINE=InnoDB;

-- L'OFFRE = un vendeur qui vend un produit, avec son prix et son stock.
-- Un meme produit peut avoir plusieurs offres (une par vendeur et par etat).
CREATE TABLE offre (
  id             BIGINT AUTO_INCREMENT PRIMARY KEY,
  produit_id     BIGINT NOT NULL,
  boutique_id    BIGINT NOT NULL,
  etat           ENUM('NEUF','OCCASION') NOT NULL,
  prix           DECIMAL(12,2) NOT NULL CHECK (prix >= 0),
  stock_physique INT NOT NULL DEFAULT 0 CHECK (stock_physique >= 0),   -- ce qui est dans l'entrepot
  stock_reserve  INT NOT NULL DEFAULT 0 CHECK (stock_reserve >= 0),    -- deja reserve par des commandes non payees
  seuil_alerte   INT NOT NULL DEFAULT 5,                               -- alerte quand le stock disponible descend a ce niveau
  active         BOOLEAN NOT NULL DEFAULT TRUE,                        -- le vendeur peut desactiver son offre
  version        INT NOT NULL DEFAULT 0,                               -- sert a eviter la survente (verrouillage optimiste)
  note_moyenne   DECIMAL(3,2) NOT NULL DEFAULT 0,
  date_creation  DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP,
  FOREIGN KEY (produit_id)  REFERENCES produit(id),
  FOREIGN KEY (boutique_id) REFERENCES boutique(id),
  UNIQUE KEY uq_offre (produit_id, boutique_id, etat),                 -- pas deux offres NEUF du meme produit chez le meme vendeur
  CHECK (stock_reserve <= stock_physique),                             -- on ne reserve jamais plus que le stock
  INDEX idx_offre_filtre (active, prix),
  INDEX idx_offre_boutique (boutique_id, active)
) ENGINE=InnoDB;


-- =====================================================================
--  3. LE STOCK
-- =====================================================================

-- Le journal du stock : chaque entree, sortie, reservation, liberation, ajustement.
CREATE TABLE mouvement_stock (
  id             BIGINT AUTO_INCREMENT PRIMARY KEY,
  offre_id       BIGINT NOT NULL,
  type           ENUM('ENTREE','SORTIE','RESERVATION','LIBERATION','AJUSTEMENT') NOT NULL,
  quantite       INT NOT NULL,
  date_mouvement DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP,
  FOREIGN KEY (offre_id) REFERENCES offre(id),
  INDEX idx_mvt_offre (offre_id, date_mouvement)
) ENGINE=InnoDB;


-- =====================================================================
--  4. LE PANIER
-- =====================================================================

-- Le panier d'un client (UNIQUE : un seul panier par client).
CREATE TABLE panier (
  id        BIGINT AUTO_INCREMENT PRIMARY KEY,
  client_id BIGINT NOT NULL UNIQUE,
  FOREIGN KEY (client_id) REFERENCES utilisateur(id)
) ENGINE=InnoDB;

-- Ce qu'il y a dans le panier : une offre + une quantite.
-- Un panier peut contenir des offres de plusieurs vendeurs.
CREATE TABLE ligne_panier (
  panier_id BIGINT NOT NULL,
  offre_id  BIGINT NOT NULL,
  quantite  INT NOT NULL CHECK (quantite > 0),
  PRIMARY KEY (panier_id, offre_id),                             -- une offre n'apparait qu'une fois par panier
  FOREIGN KEY (panier_id) REFERENCES panier(id) ON DELETE CASCADE,
  FOREIGN KEY (offre_id)  REFERENCES offre(id)
) ENGINE=InnoDB;


-- =====================================================================
--  5. LES COMMANDES
-- =====================================================================

-- La commande du client (un seul paiement pour tout).
CREATE TABLE commande (
  id            BIGINT AUTO_INCREMENT PRIMARY KEY,
  client_id     BIGINT NOT NULL,
  adresse_id    BIGINT NULL,
  statut        ENUM('EN_ATTENTE','PAYEE','EXPIREE','ANNULEE','LIVREE') NOT NULL DEFAULT 'EN_ATTENTE',
  date_creation DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP,
  total         DECIMAL(12,2) NOT NULL DEFAULT 0,
  FOREIGN KEY (client_id)  REFERENCES utilisateur(id),
  FOREIGN KEY (adresse_id) REFERENCES adresse(id),
  INDEX idx_commande_client (client_id, date_creation),
  INDEX idx_commande_statut (statut, date_creation)
) ENGINE=InnoDB;

-- La part de la commande qui revient a UN vendeur.
-- Une commande avec 2 vendeurs a 2 sous-commandes, chacune preparee et expediee separement.
CREATE TABLE sous_commande (
  id          BIGINT AUTO_INCREMENT PRIMARY KEY,
  commande_id BIGINT NOT NULL,
  boutique_id BIGINT NOT NULL,
  statut      ENUM('EN_ATTENTE','PAYEE','EN_PREPARATION','EXPEDIEE','LIVREE','ANNULEE') NOT NULL DEFAULT 'EN_ATTENTE',
  FOREIGN KEY (commande_id) REFERENCES commande(id) ON DELETE CASCADE,
  FOREIGN KEY (boutique_id) REFERENCES boutique(id),
  INDEX idx_sc_boutique (boutique_id, statut)
) ENGINE=InnoDB;

-- Un article achete. Le prix et la commission sont FIGES au moment de l'achat :
-- si le vendeur change son prix plus tard, la commande ne change pas.
CREATE TABLE ligne_commande (
  id               BIGINT AUTO_INCREMENT PRIMARY KEY,
  sous_commande_id BIGINT NOT NULL,
  offre_id         BIGINT NOT NULL,
  quantite         INT NOT NULL CHECK (quantite > 0),
  prix_unitaire    DECIMAL(12,2) NOT NULL,                       -- prix au moment de l'achat
  taux_commission  DECIMAL(5,4) NOT NULL,                        -- taux applique
  commission       DECIMAL(12,2) NOT NULL,                       -- prix x quantite x taux : la part de la plateforme
  montant_net      DECIMAL(12,2) NOT NULL,                       -- sous-total moins commission : la part du vendeur
  FOREIGN KEY (sous_commande_id) REFERENCES sous_commande(id) ON DELETE CASCADE,
  FOREIGN KEY (offre_id)         REFERENCES offre(id)
) ENGINE=InnoDB;


-- =====================================================================
--  6. PAIEMENT, LIVRAISON, AVIS
-- =====================================================================

-- Un paiement. transaction_id UNIQUE : si la passerelle envoie deux fois la meme
-- confirmation, la base refuse le doublon (le paiement n'est compte qu'une fois).
CREATE TABLE paiement (
  id             BIGINT AUTO_INCREMENT PRIMARY KEY,
  commande_id    BIGINT NOT NULL,
  transaction_id VARCHAR(100) NOT NULL UNIQUE,
  montant        DECIMAL(12,2) NOT NULL,
  statut         ENUM('REUSSI','ECHEC','REMBOURSE') NOT NULL,
  date_paiement  DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP,
  FOREIGN KEY (commande_id) REFERENCES commande(id)
) ENGINE=InnoDB;

-- L'envoi d'une sous-commande (UNIQUE : une expedition par sous-commande).
CREATE TABLE expedition (
  id               BIGINT AUTO_INCREMENT PRIMARY KEY,
  sous_commande_id BIGINT NOT NULL UNIQUE,
  transporteur     VARCHAR(80) NOT NULL,
  numero_suivi     VARCHAR(80) NOT NULL,
  FOREIGN KEY (sous_commande_id) REFERENCES sous_commande(id)
) ENGINE=InnoDB;

-- Les etapes du colis, avec la date de chacune (prepare, expedie, en transit, livre).
CREATE TABLE evenement_suivi (
  id             BIGINT AUTO_INCREMENT PRIMARY KEY,
  expedition_id  BIGINT NOT NULL,
  type           ENUM('PREPAREE','EXPEDIEE','EN_TRANSIT','LIVREE','ECHEC') NOT NULL,
  date_evenement DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP,
  FOREIGN KEY (expedition_id) REFERENCES expedition(id) ON DELETE CASCADE,
  INDEX idx_evt_exp (expedition_id, date_evenement)
) ENGINE=InnoDB;

-- L'avis d'un client apres livraison : note de 1 a 5.
-- UNIQUE sur ligne_commande_id : un seul avis par article achete.
CREATE TABLE avis (
  id                BIGINT AUTO_INCREMENT PRIMARY KEY,
  ligne_commande_id BIGINT NOT NULL UNIQUE,
  client_id         BIGINT NOT NULL,
  offre_id          BIGINT NOT NULL,
  note              TINYINT NOT NULL CHECK (note BETWEEN 1 AND 5),
  commentaire       TEXT,
  date_avis         DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP,
  FOREIGN KEY (ligne_commande_id) REFERENCES ligne_commande(id),
  FOREIGN KEY (client_id)         REFERENCES utilisateur(id),
  FOREIGN KEY (offre_id)          REFERENCES offre(id)
) ENGINE=InnoDB;
