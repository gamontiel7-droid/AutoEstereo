#!/bin/bash
# Arma ../AutoEstereo.apk, ../Linea.apk, ../version.json y ../linea.json. Uso: armar.sh "que cambio"  (antes, subir versionCode y versionName en AndroidManifest.xml)
# Necesita: apt-get install aapt dalvik-exchange zipalign apksigner, y android.jar de la API 34 (github.com/Sable/android-platforms).
# La llave de la firma NO va en el repositorio: se pone en llave/ (auto.jks y clave.txt). Sin la misma llave, el estereo no acepta la actualizacion.
set -e; cd "$(dirname "$0")"; J=${ANDROID_JAR:-/tmp/r/android-platforms/android-34/android.jar}
[ -f llave/auto.jks ] && [ -f llave/clave.txt ] || { echo "Falta la llave en fuente/llave/"; exit 1; }
CLAVE=$(cat llave/clave.txt); L=$PWD/llave/auto.jks
arma() { # carpeta, salida, api minima
  local B=$(mktemp -d); mkdir -p $B/gen $B/cls; cd "$1"
  aapt package -f -m -J $B/gen -M AndroidManifest.xml -S res -I $J
  javac -encoding UTF-8 -nowarn -source 8 -target 8 -bootclasspath $J -d $B/cls $(find $B/gen -name '*.java') $(find src -name '*.java')
  dalvik-exchange --dex --min-sdk-version=$3 --output=$B/classes.dex $B/cls
  aapt package -f -M AndroidManifest.xml -S res -I $J -F $B/a.apk; (cd $B && aapt add a.apk classes.dex >/dev/null)
  zipalign -f 4 $B/a.apk $B/b.apk
  apksigner sign --v4-signing-enabled false --ks $L --ks-pass pass:$CLAVE --min-sdk-version 21 --out "$2" $B/b.apk; apksigner verify --min-sdk-version 21 "$2"; cd - >/dev/null
}
R=$(cd .. && pwd)
arma . $R/AutoEstereo.apk 21
if [ -n "$LINEA" ] || [ ! -f $R/Linea.apk ]; then arma linea $R/Linea.apk 24; fi
CAMBIO="$1" python3 - <<'P'
import re,json,hashlib,os
m=open('AndroidManifest.xml',encoding='utf-8').read(); g=lambda k:re.search(k+'="([^"]+)"',m).group(1); h=lambda f:hashlib.sha256(open(f,'rb').read()).hexdigest()
try: v=json.load(open('../version.json',encoding='utf-8')).get('historia',[])
except Exception: v=[]
n={"codigo":int(g('versionCode')),"nombre":g('versionName'),"cambios":os.environ.get("CAMBIO","")}
v=[n]+[x for x in v if x['codigo']!=n['codigo']]
json.dump({"codigo":n['codigo'],"nombre":n['nombre'],"archivo":"AutoEstereo-"+n["nombre"]+".apk","sha256":h('../AutoEstereo.apk'),"cambios":n['cambios'],"historia":v[:12]},open('../version.json','w',encoding='utf-8'),ensure_ascii=False,indent=1)
import shutil; shutil.copy('../AutoEstereo.apk','../AutoEstereo-'+n['nombre']+'.apk') # nombre propio: asi GitHub nunca entrega una copia vieja
json.dump({"sha256":h('../Linea.apk')},open('../linea.json','w'))
P
ls -la $R/*.apk
