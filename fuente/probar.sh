#!/bin/bash
# Pruebas sin telefono ni estereo. Con ALEXIA=carpeta del repositorio de Alexia, tambien prueba la conexion contra su servidor de verdad.
cd "$(dirname "$0")"; J=${ANDROID_JAR:-/tmp/r/android-platforms/android-34/android.jar}; JS=/usr/share/java/com.android.json-android-10.0.0.jar; O=$(mktemp -d); mkdir -p $O/g $O/c $O/b $O/t $O/bs/android/util; M=0
printf 'package android.util; public class B { public static int len(String s) throws Exception { return s.getBytes("UTF-8").length; } }' > $O/bs/android/util/B.java; javac -d $O/b $O/bs/android/util/B.java
aapt package -f -m -J $O/g -M AndroidManifest.xml -S res -I $J
A=$ALEXIA/fuente/src/com/axel/alexia; X=""; [ -n "$ALEXIA" ] && X="$A/Control.java $A/Faro.java $A/Turno.java $A/Mapas.java $A/Destino.java $ALEXIA/fuente/prueba/FaroPrueba.java"
javac -encoding UTF-8 -nowarn -cp $JS:$J -d $O/c $(find $O/g -name '*.java') $(find src -name '*.java') $X 2>&1 | grep -v '^Note' && M=1
for f in prueba/*.java; do n=$(basename $f .java); case $n in PruebaRed|PruebaPrivado|PruebaMapas) [ -n "$ALEXIA" ] || continue;; esac
javac -encoding UTF-8 -nowarn -cp $O/b:$O/c:$JS:$J -d $O/t $f 2>$O/err || { echo "NO COMPILA $n: $(grep -A2 error $O/err | head -4)"; M=1; continue; }
p=$(grep -m1 '^package' $f | sed 's/package //;s/;.*//' | tr -d '\r'); s=$(timeout 90 java -Dfile.encoding=UTF-8 -Dstdout.encoding=UTF-8 -cp $O/t:$O/b:$O/c:$JS:$J ${p:+$p.}$n 2>&1); k=$?; echo "[$k] $n: $(echo "$s" | tail -1 | cut -c1-120)"; echo "$s" | grep -E '^(MAL|FALL)' | head; if [ $k != 0 ] || echo "$s" | grep -qE '^(MAL|FALLA)'; then M=1; fi; done
[ $M = 0 ] && echo "TODO BIEN" || echo "HAY FALLAS"; exit $M
