-- A executer en root, avant schema.sql si vous voulez le compte dedie de config.properties
CREATE USER IF NOT EXISTS 'place_de_marche'@'localhost' IDENTIFIED BY 'place_de_marche';
GRANT ALL PRIVILEGES ON place_de_marche.* TO 'place_de_marche'@'localhost';
FLUSH PRIVILEGES;