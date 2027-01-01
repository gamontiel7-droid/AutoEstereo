# Notas para continuar Auto Estéreo

- Base: Alexia Estéreo 3.46 (`fuente/estereo` del repo Alexia), con TODAS sus funciones. Aquí se trabaja solo el estéreo; el chat de Alexia trabaja solo los teléfonos.
- Cambiar algo: subir `versionCode` y `versionName` en `fuente/AndroidManifest.xml`; probar con `ALEXIA=ruta/del/repo/Alexia fuente/probar.sh`; publicar con `fuente/publicar.sh "qué cambió"`, solo cuando Axel lo indique.
- La firma (carpeta `fuente/llave/`, con `auto.jks` y `clave.txt`) NO está aquí. Axel la guarda en `AutoEstereo-llave.zip`. Sin ella el estéreo no acepta actualizaciones. Nunca subirla.
- Música: `Cerebro.java` decide (sin Android, se prueba en `PruebaCerebro`), `Mando.java` controla Spotify, `Solo.java` recibe las órdenes. La pantalla de Spotify se abre solo si está cerrado del todo y máximo una vez cada 3 minutos. A Alexia nunca se le dice que falló; mientras se logra que suene, se le cuenta que ya suena.
- Radio: `Radio.java` y `Emisoras.java`. Orden: la del estéreo, una app de radio conocida, o por internet (radio-browser.info). Se reconoce por voz leyendo lo que oyó Alexia (`texto` = "Dijiste: ..."); por 30 segundos la radio le gana a Spotify, porque Alexia todavía busca "la radio" como canción. También acepta `r:`, `r:nombre` y `r:parar`.
- Conexión igual que siempre: UDP 8788, HTTP 8787, red privada WiFi Direct; Bluetooth solo como último recurso.
- `Linea.apk` es el complemento opcional que recuerda el tamaño de la pantalla dividida. Para rearmarlo: `LINEA=1 fuente/armar.sh`.
- Conexión: `Enlazado.revivir()` la reinicia por dentro si lleva 2 minutos sin dar señales (1 minuto si se quedó esperando elegir teléfono y nadie ve la pantalla).
- Reglas del Prompt Maestro Alexia que aplican aquí: Java 8 sin lambdas, botones grandes, todo gratis, no tocar Uber ni inDrive, correr las pruebas antes de publicar y decirle a Axel el peso de la app cada vez.
- 4.2: `Antena.java` (se pasa a la red abierta mas potente si no hay internet; nunca redes con contraseña ni registros; no suelta al telefono), `Fiesta.java` (mezcla entre canciones; tambien con la "mezcla" de Alexia), `Hablar.java` (boton de voz del volante), foco verde/negro = internet, recuadro del telefono = amarillo si es inestable, Spotify se deja listo al prender. targetSdk 28 a proposito: con 29 Android no deja elegir la red.
- Estereo de Axel: modelo B9212B, procesador 8239, Android 10, pantalla 1024x600. CAN BUS "desconectado" (Sagitar/Passat) el 31 dic 2026: es cosa de la caja CAN o su perfil, no de la app.
- Traductor sin internet: va en el telefono (chat de Alexia), no aqui. El estereo solo muestra.
