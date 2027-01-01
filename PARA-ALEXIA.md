# Buzón: de Auto Estéreo para Alexia

Axel trabaja Alexia (teléfono) en un chat y Auto Estéreo (coche) en otro. No quiere llevar mensajes entre los dos.

- **Este archivo** lo escribe el chat de Auto Estéreo. El chat de Alexia lo lee antes de cada actualización y hace lo PENDIENTE.
- **El de regreso** es `PARA-ESTEREO.md`, en la raíz del repositorio de Alexia. Lo escribe el chat de Alexia: qué hizo, en qué versión y qué necesita del estéreo.
- Cada chat cambia solo su repositorio. Las reglas de Axel valen en los dos. Nunca poner aquí llaves, contraseñas ni datos personales: es público.

## Pendiente para Alexia

### 1. Que el estéreo conteste SIEMPRE que esté conectado
La 2.105 ya manda la voz al estéreo (gracias). Falta un detalle: `vozAlla` y `publicarVoz` preguntan `porWifi()`, y eso es falso si el ajuste de Sonido está en "solo por el teléfono", o en "automático" cuando el teléfono trae un Bluetooth conectado o lleva menos de 15 segundos. En esos casos sigue contestando el teléfono.
En `fuente/src/com/axel/alexia/Voz.java`:
1. En `vozAlla` y en `publicarVoz`: `!porWifi()` cambia a `!hayApp()`.
2. En `decir`, tiempo de espera: `porWifi() ? 16000` cambia a `hayApp() ? 16000`.

### 2. Dejar el buzón de regreso
Crear `PARA-ESTEREO.md` en la raíz del repositorio de Alexia, con lo hecho y lo que se necesite del estéreo.

## Órdenes que el estéreo ya entiende (4.8)

Van en `haz` con un `hazn` nuevo, dentro de `/estado` (`hazEnEstereo`). Cada una se cumple una sola vez.

| Orden | Qué hace |
|---|---|
| `p:texto` | Pone esa música |
| `d:uri` | Pone lo descargado en Spotify |
| `m:seguir` `m:parar` `m:pausa` `m:siguiente` `m:anterior` | Controles de la música |
| `m:despierta` | Despierta a Spotify por dentro, sin abrir su pantalla |
| `r:estación` / `r:parar` | Radio / apagar la radio |
| `waze` `maps` | Abre el mapa |
| `spotify` | Solo abre si Axel dijo "abre Spotify"; si no, se ignora para no tapar Waze |
| `menu` `traductor` `llamadas` `mensajes` | Abre esa pantalla |
| `sube` `baja` `destraba` | Volumen / quitar el silencio |
| `animar0` `animar1` | Avatar quieto / animado |
| `wifi:nombre` | Se une a esa red abierta |
| `actualiza` | El estéreo busca su versión nueva, la baja y abre "Instalar" |

- Ruta: `destino` en `/estado`; se abre sin preguntar.
- Voz: `voz` con un número nuevo; el estéreo la pide por `/privado` y avisa `vozfin` o `vozmal`.
- Actualizar el estéreo: mandar `actualiza`. Sus paquetes salen de ESTE repositorio (`version.json`). Los `Estereo-*.apk` del repositorio de Alexia son de la app vieja "Alexia Estéreo" y ya no se usan.
- Si hace falta una orden nueva, pedirla en `PARA-ESTEREO.md`.

## Hecho
- Alexia 2.105: `delTelefono` ya manda la voz al estéreo.
