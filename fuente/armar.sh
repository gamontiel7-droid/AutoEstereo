#!/bin/bash
# Arma ../AutoEstereo.apk y ../version.json. Uso: armar.sh "que cambio"
# Necesita: apt-get install aapt dalvik-exchange zipalign apksigner, y android.jar de la API 34 (github.com/Sable/android-platforms).
# La llave de la firma NO va en el repositorio: se pone en llave/ (auto.jks y clave.txt). Sin la misma llave, el estereo no acepta la actualizacion.
set -e; cd "$(dirname "$0")"; J=${ANDROID_JAR:-/tmp/r/android-platforms/android-34/android.jar}; B=$(mktemp -d); mkdir -p $B/gen $B/cls
[ -f llave/auto.jks ] && [ -f llave/clave.txt ] || { echo "Falta la llave en fuente/llave/"; exit 1; }
CLAVE=$(cat llave/clave.txt)
aapt package -f -m -J $B/gen -M AndroidManifest.xml -S res -I $J
javac -encoding UTF-8 -nowarn -source 8 -target 8 -bootclasspath $J -d $B/cls $B/gen/com/axel/autoestereo/R.java src/com/axel/autoestereo/*.java
dalvik-exchange --dex --min-sdk-version=21 --output=$B/classes.dex $B/cls
aapt package -f -M AndroidManifest.xml -S res -I $J -F $B/a.apk
(cd $B && aapt add a.apk classes.dex >/dev/null)
zipalign -f 4 $B/a.apk $B/b.apk
apksigner sign --ks llave/auto.jks --ks-pass pass:$CLAVE --min-sdk-version 21 --out ../AutoEstereo.apk $B/b.apk
rm -f ../AutoEstereo.apk.idsig
apksigner verify --min-sdk-version 21 ../AutoEstereo.apk
CAMBIO="$1" python3 - <<'P'
import re,json,hashlib,os
m=open('AndroidManifest.xml',encoding='utf-8').read(); g=lambda k:re.search(k+'="([^"]+)"',m).group(1)
json.dump({"codigo":int(g('versionCode')),"nombre":g('versionName'),"archivo":"AutoEstereo.apk","sha256":hashlib.sha256(open('../AutoEstereo.apk','rb').read()).hexdigest(),"cambios":os.environ.get("CAMBIO","")},open('../version.json','w',encoding='utf-8'),ensure_ascii=False,indent=1)
P
cat ../version.json; ls -la ../AutoEstereo.apk
