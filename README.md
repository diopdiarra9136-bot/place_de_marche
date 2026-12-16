# Place de marche multi-vendeurs avec paiement en ligne

Projet ISEP Diamniadio - encadrant : Abdoulaye Mbaye.
Auteurs : Mame Diarra Diop et Fatou Ka.

Application de bureau Java 17 / Swing, JDBC pur (PreparedStatement), MySQL 8, Maven, JUnit 5.

## Prerequis
- JDK 17
- Maven 3.9+
- MySQL 8 (serveur demarre)
- Git

## 1. Creer la base
Dans MySQL Workbench (ou en ligne de commande), executer dans cet ordre :

1. `CREATE DATABASE place_de_marche CHARACTER SET utf8mb4;`
2. `CREATE USER 'marketplace'@'%' IDENTIFIED BY 'marketplace'; GRANT ALL ON place_de_marche.* TO 'marketplace'@'%';`
3. `USE place_de_marche;` puis le script `schema.sql` (tables)
4. puis `data.sql` (donnees de demonstration)

## 2. Configuration
Le fichier `config.properties` (dans `src/main/resources`) contient l'URL, l'utilisateur et le mot de passe MySQL.
Un fichier `config.properties` place dans le dossier courant a priorite (utile au deploiement).
Verifier que `db.url` pointe bien sur `place_de_marche`.

## 3. Commandes Maven
- Compiler : `mvn clean compile`
- Tests : `mvn clean test` (les scenarios sur base sont ignores si MySQL est absent)
- Couverture : `mvn verify` puis `target/site/jacoco/index.html`
- Lancer l'application : `mvn exec:java`
- Construire le JAR : `mvn clean package -DskipTests`, puis `java -jar target/<nom>.jar`

## 4. Comptes de test (mot de passe : `motdepasse123`)
| Role | Email |
|---|---|
| Administrateur | admin@marche.sn |
| Vendeur | awa@marche.sn, moussa@marche.sn |
| Client | fatou@marche.sn |

Carte refusee par la passerelle simulee : `4000000000000002`. Toute autre carte valide est acceptee.

## 5. Performance (jalon 4)
Voir `docs/LISEZMOI-J4.txt` : peuplement, injecteur de charge, scripts avant/apres, EXPLAIN.

## 6. Deploiement
Voir `deploy/DEPLOIEMENT.md` et `deploy/deployer.sh`.

## 7. Repartition du travail
| Jalon | Mame Diarra Diop | Fatou Ka |
|---|---|---|
| J1 conception | [a completer] | [a completer] |
| J2 coeur metier | [a completer] | [a completer] |
| J3 integrations | [a completer] | [a completer] |
| J4 performance | [a completer] | [a completer] |
| J5 rapport et soutenance | [a completer] | [a completer] |
