#!/bin/bash
# Prueba, arma y sube. Uso: publicar.sh "que cambio". Solo cuando Axel diga.
set -e; cd "$(dirname "$0")"; ./probar.sh; ./armar.sh "$1"; cd ..; git add -A
git commit -m "Auto Estéreo $(grep -o 'versionName="[^"]*"' fuente/AndroidManifest.xml | head -1 | cut -d'"' -f2): $1"; git push origin main
