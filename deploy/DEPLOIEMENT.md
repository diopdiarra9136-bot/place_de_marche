# Guide de deploiement

## Architecture cible
- Machine A (serveur) : MySQL 8, base `place_de_marche`.
- Machine B (poste utilisateur) : Java 17 + le JAR + `config.properties`.

## Etape 1 - MySQL sur la machine A
1. Installer MySQL 8 et executer `schema.sql` puis `data.sql`.
2. Creer un utilisateur a droits limites (pas root) :
   ```sql
   CREATE USER 'marketplace'@'%' IDENTIFIED BY 'un_mot_de_passe_solide';
   GRANT SELECT, INSERT, UPDATE, DELETE ON place_de_marche.* TO 'marketplace'@'%';
   ```
3. Autoriser le reseau : dans `my.ini` / `mysqld.cnf`, `bind-address = 0.0.0.0` ; ouvrir le port 3306 dans le pare-feu ; redemarrer MySQL.

## Etape 2 - Construire le JAR (poste de developpement)
`mvn clean package -DskipTests` : le plugin shade produit un JAR unique contenant les dependances (dans `target/`).

## Etape 3 - Configuration externe sur la machine B
Placer `config.properties` (modele : `deploy/config.exemple.properties`) dans le MEME dossier que le JAR et renseigner l'adresse IP de la machine A et le mot de passe. Ce fichier est lu depuis le dossier courant et a priorite sur celui du JAR.

## Etape 4 - Lancer
```
cd /dossier/de/l/application
java -jar application.jar
```
Le lancement doit se faire depuis le dossier qui contient `config.properties`.

## Etape 5 - Script automatique
`./deploy/deployer.sh utilisateur@machineB /opt/place_de_marche` construit le JAR, le copie par scp et depose une configuration d'exemple.

## Verification
Se connecter avec `fatou@marche.sn` / `motdepasse123`, rechercher un produit, passer une commande.
Si la connexion echoue : tester `mysql -h IP -u marketplace -p`, verifier pare-feu et bind-address.
