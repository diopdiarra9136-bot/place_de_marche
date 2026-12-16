#!/usr/bin/env bash
# Deploiement de l'application sur une machine cible.
# Usage : ./deploy/deployer.sh utilisateur@machine /chemin/distant
# Prerequis : Java 17 sur la machine cible, acces ssh, MySQL deja installe ailleurs.
set -euo pipefail

CIBLE="${1:?Usage: $0 utilisateur@machine /chemin/distant}"
DEST="${2:?Usage: $0 utilisateur@machine /chemin/distant}"

echo "== 1. Construction du JAR =="
mvn -q clean package -DskipTests
JAR=$(ls target/*.jar | grep -v original | head -n 1)
echo "JAR : $JAR"

echo "== 2. Copie vers $CIBLE:$DEST =="
ssh "$CIBLE" "mkdir -p '$DEST'"
scp "$JAR" "$CIBLE:$DEST/application.jar"
# La configuration n'est copiee que si elle n'existe pas deja sur la cible
if ! ssh "$CIBLE" "test -f '$DEST/config.properties'"; then
  scp deploy/config.exemple.properties "$CIBLE:$DEST/config.properties"
  echo "config.properties exemple copie : EDITEZ-LE (adresse MySQL, mot de passe)."
fi

echo "== 3. Lancement =="
echo "Sur la machine cible : cd $DEST && java -jar application.jar"
