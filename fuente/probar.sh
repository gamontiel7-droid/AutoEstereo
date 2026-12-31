#!/bin/bash
# Pruebas sin telefono ni estereo. Con ALEXIA=carpeta del repositorio de Alexia, tambien prueba la conexion contra su servidor de verdad.
cd "$(dirname "$0")"; J=${ANDROID_JAR:-/tmp/r/android-platforms/android-34/android.jar}; JS=/usr/share/java/com.android.json-android-10.0.0.jar; O=$(mktemp -d); mkdir -p $O/g $O/c $O/b $O/bs/android/util
printf 'package android.util; public class B { public static int len(String s) throws Exception { return s.getBytes("UTF-8").length; } }' > $O/bs/android/util/B.java; javac -d $O/b $O/bs/android/util/B.java
aapt package -f -m -J $O/g -M AndroidManifest.xml -S res -I $J
A=$ALEXIA/fuente/src/com/axel/alexia; X=""; [ -n "$ALEXIA" ] && X="$A/Control.java $A/Faro.java $A/Cifra.java $A/Turno.java $ALEXIA/fuente/prueba/FaroPrueba.java prueba/PruebaConexion.java"
javac -encoding UTF-8 -nowarn -cp $JS:$J -d $O/c $O/g/com/axel/autoestereo/R.java src/com/axel/autoestereo/*.java prueba/PruebaMusica.java $X 2>&1 | grep -v '^Note' 
M=0; java -Dfile.encoding=UTF-8 -Dstdout.encoding=UTF-8 -cp $O/b:$O/c:$JS:$J com.axel.autoestereo.PruebaMusica || M=1
[ -n "$ALEXIA" ] && { java -Dfile.encoding=UTF-8 -Dstdout.encoding=UTF-8 -cp $O/b:$O/c:$JS:$J com.axel.autoestereo.PruebaConexion || M=1; }
exit $M
