# Notas para continuar este proyecto

- Código en `fuente/`. Probar: `ALEXIA=ruta/del/repo/Alexia fuente/probar.sh`. Armar: subir `versionCode` y `versionName` en `AndroidManifest.xml` y correr `fuente/armar.sh "qué cambió"`. Publicar: subir juntos `AutoEstereo.apk` y `version.json`, y solo cuando Axel lo indique.
- La firma (carpeta `llave/`, con `auto.jks` y `clave.txt`) NO está aquí. Axel la guarda en `AutoEstereo-llave.zip`. Sin ella el estéreo no acepta actualizaciones. Nunca subirla.
- Reglas: la pantalla de Spotify se abre solo si está cerrado del todo y máximo una vez cada 3 minutos (`Musica.java`). Nunca se le manda a Alexia `f=1` (falló), porque con eso ella pasa la música al teléfono. Mientras se está logrando que suene se reporta `s=1`.
- Conexión igual que Alexia Estéreo: aviso UDP 8788, HTTP 8787, `GET /estado?app=2&w=1&s=&f=&n=` cada 0.7 s, llave en `X-Codigo`, red privada WiFi Direct. Sin Bluetooth.
- Órdenes que entiende (campo `haz`): `p:texto`, `d:uri`, `m:seguir|pausa|parar|siguiente|anterior|despierta|abre`, `sube`, `baja`, `destraba`, `waze`, `maps`, `spotify`, `menu`, `actualiza`, `wifi:red`, y nuevas para radio: `r:`, `r:nombre de estación`, `r:parar`. El mapa llega en `destino`.
