package com.axel.autoestereo;

import android.content.ComponentName;
import android.content.Context;
import android.content.Intent;
import android.content.pm.ResolveInfo;
import android.media.AudioManager;
import android.media.MediaMetadata;
import android.media.browse.MediaBrowser;
import android.media.session.MediaController;
import android.media.session.PlaybackState;
import android.net.Uri;
import android.os.Build;
import android.os.Bundle;
import android.os.Handler;
import android.os.SystemClock;
import android.view.KeyEvent;

import java.util.List;

/** El control del Spotify de este estereo, sin permisos delicados (no lee notificaciones).
 *  Directo: Spotify acepta la conexion y se maneja como desde un reloj. Por teclas: si no la acepta, como los botones del volante y sus avisos. */
final class Mando {
    private final Enlazado c;
    private MediaBrowser puente;
    private MediaController propio;
    private long otra = 0;
    private boolean negado; // Spotify no quiso la conexion directa
    // Lo que se sabe cuando va por teclas
    private boolean vivo = true, sabe, tocando; // mientras no haya prueba de que esta cerrado, se cree que esta abierto
    private long abiertoEn = -1, tecleado = -99999, cambio = -99999, lugar, lugarEn, largo;
    private String nombre = "";
    private final Handler h;
    private long pidio = 0;
    final Nube nube;
    Mando(Enlazado c, Handler h) { this.c = c; this.h = h; nube = new Nube(c.almacen(), c.casaNube()); }
    /** Con la cuenta conectada y con internet, las canciones se piden sin abrir la pantalla. */
    private boolean porNube() { return nube.conectada() && nube.sabeCual() && Senal.estado != Senal.SIN; }
    /** Hay prueba de que Spotify esta encendido aqui. */
    boolean seguro() { return propio != null || cambio > 0 || ruido() || nube.aqui; }
    void tic() { if (propio == null && nube.conectada() && Senal.estado != Senal.SIN) nube.mirar(ruido()); }

    static String modo(Enlazado e) { Mando m = e == null || e.solo == null ? null : e.solo.mando; return m == null ? "?" : m.propio != null ? "control directo" : m.nube.conectada() ? "tu cuenta" + (m.nube.aqui ? ", lista" : m.nube.sabeCual() ? ", dormido" : ", falta elegir estéreo") + (m.nube.falla.isEmpty() ? "" : " (" + m.nube.falla + ")") : m.negado ? "por teclas" + (m.sabe ? " con avisos" : "") : "conectando"; }
    boolean directo() { return propio != null || porNube() || !negado; }

    /** Enciende el servicio de musica de Spotify por dentro, sin abrir su pantalla, y se queda agarrado de el: asi Android no lo cierra. */
    void despertar() {
        long t = SystemClock.elapsedRealtime();
        if (puente != null || t < otra) return;
        otra = t + (negado ? 300000 : 5000);
        try {
            List<ResolveInfo> l = c.getPackageManager().queryIntentServices(new Intent("android.media.browse.MediaBrowserService").setPackage(Mapas.SPOTIFY), 0);
            if (l.isEmpty()) { negado = true; return; }
            puente = new MediaBrowser(c, new ComponentName(Mapas.SPOTIFY, l.get(0).serviceInfo.name), new MediaBrowser.ConnectionCallback() {
                @Override public void onConnected() { try { propio = puente == null ? null : new MediaController(c, puente.getSessionToken()); negado = propio == null; } catch (RuntimeException e) { propio = null; negado = true; } }
                @Override public void onConnectionSuspended() { cerrar(); }
                @Override public void onConnectionFailed() { cerrar(); negado = true; }
            }, null);
            pidio = t; puente.connect();
        } catch (RuntimeException e) { puente = null; negado = true; }
    }
    void cerrar() { propio = null; if (puente != null) { try { puente.disconnect(); } catch (RuntimeException e) { /* ya */ } puente = null; } }

    /** Los avisos que Spotify manda a las demas apps del aparato (en sus ajustes: "Estado de transmision del dispositivo"). */
    void oyo(Intent i) {
        vivo = true; cambio = SystemClock.elapsedRealtime();
        String t = i.getStringExtra("track"), a = i.getStringExtra("artist");
        if (t != null) nombre = t + (a == null || a.isEmpty() ? "" : ", " + a);
        int n = i.getIntExtra("length", 0);
        if (n > 0) largo = n < 10000 ? n * 1000L : n;
        if (i.hasExtra("playing")) { sabe = true; tocando = i.getBooleanExtra("playing", false); }
        if (i.hasExtra("playbackPosition")) { lugar = i.getIntExtra("playbackPosition", 0); lugarEn = cambio; } else if (t != null) { lugar = 0; lugarEn = cambio; }
    }
    /** Se abrio su pantalla: en lo que arranca todavia no contesta. */
    void abierto() { if (!vivo) abiertoEn = SystemClock.elapsedRealtime(); }
    /** No hace caso a las teclas: ha de estar cerrado. Sin internet no se puede saber. */
    void dudar() { if (propio == null && Senal.estado != Senal.SIN) { nube.olvida(); vivo = false; abiertoEn = -1; } }

    private boolean ruido() { return ((AudioManager) c.getSystemService(Context.AUDIO_SERVICE)).isMusicActive() && (c.solo == null || !c.solo.radio.suena()) && !c.traduciendo; }
    private boolean despierto() {
        long t = SystemClock.elapsedRealtime();
        if (!vivo && (abiertoEn > 0 && t - abiertoEn > 12000 || t - tecleado < 20000 && ruido())) { vivo = true; abiertoEn = -1; }
        return vivo;
    }
    boolean listo() {
        if (propio == null && !negado && puente != null && SystemClock.elapsedRealtime() - pidio > 4000) negado = true; // ni si ni no: se sigue por el otro camino
        return propio != null || (negado || porNube()) && despierto();
    }
    String titulo() {
        if (propio == null) return nube.conectada() && !nube.titulo.isEmpty() ? nube.titulo : nombre;
        try {
            MediaMetadata d = propio.getMetadata();
            String t = d == null ? null : d.getString(MediaMetadata.METADATA_KEY_TITLE), a = d == null ? null : d.getString(MediaMetadata.METADATA_KEY_ARTIST);
            return t == null ? "" : t + (a == null || a.isEmpty() ? "" : ", " + a);
        } catch (RuntimeException e) { return ""; }
    }
    /** -1 no se sabe, 0 en pausa, 1 sonando. */
    int suena() {
        if (propio == null) return !(negado || porNube()) || !despierto() ? -1 : calcula(sabe, tocando, ruido(), SystemClock.elapsedRealtime() - cambio);
        try { PlaybackState s = propio.getPlaybackState(); return s == null ? -1 : cargando(s.getState()) ? 1 : 0; } catch (RuntimeException e) { return -1; }
    }
    /** Con avisos se cree en ellos, salvo que diga que toca y no se oiga nada. Sin avisos, lo que se oye. */
    static int calcula(boolean sabe, boolean tocando, boolean ruido, long hace) { return (sabe ? tocando && (ruido || hace < 5000) : ruido) ? 1 : 0; }
    private static boolean cargando(int e) { return e == PlaybackState.STATE_PLAYING || e == PlaybackState.STATE_BUFFERING || e == PlaybackState.STATE_CONNECTING || e == PlaybackState.STATE_SKIPPING_TO_NEXT || e == PlaybackState.STATE_SKIPPING_TO_PREVIOUS; }
    /** Cuanto lleva la cancion y cuanto dura, en milisegundos. 0: no se sabe. */
    long va() {
        long t = SystemClock.elapsedRealtime();
        if (propio == null && nube.conectada() && nube.vaEn > 0) return nube.va();
        if (propio == null) return lugarEn == 0 ? 0 : lugar + (tocando ? t - lugarEn : 0);
        try {
            PlaybackState s = propio.getPlaybackState();
            if (s == null || s.getPosition() < 0) return 0;
            return s.getPosition() + (s.getState() == PlaybackState.STATE_PLAYING && s.getLastPositionUpdateTime() > 0 ? (long) ((t - s.getLastPositionUpdateTime()) * s.getPlaybackSpeed()) : 0);
        } catch (RuntimeException e) { return 0; }
    }
    long dura() {
        if (propio == null) return nube.conectada() && nube.dura > 0 ? nube.dura : largo;
        try { MediaMetadata d = propio.getMetadata(); return d == null ? 0 : d.getLong(MediaMetadata.METADATA_KEY_DURATION); } catch (RuntimeException e) { return 0; }
    }
    /** play, pausa, siguiente, anterior, buscar o uri. Falso: no se pudo por aqui. */
    boolean haz(String que, String valor) {
        if (propio == null) return porNube() ? lejos(que, valor) : negado && tecla(que);
        try {
            MediaController.TransportControls t = propio.getTransportControls();
            if (que.equals("play")) t.play();
            else if (que.equals("pausa")) t.pause();
            else if (que.equals("siguiente")) t.skipToNext();
            else if (que.equals("anterior")) t.skipToPrevious();
            else if (que.equals("buscar")) { Bundle b = new Bundle(); b.putString(android.provider.MediaStore.EXTRA_MEDIA_FOCUS, "vnd.android.cursor.item/*"); t.playFromSearch(valor, b); }
            else if (que.equals("uri") && Build.VERSION.SDK_INT >= 23) t.playFromUri(Uri.parse(valor), new Bundle());
            else return false;
            return true;
        } catch (RuntimeException e) { return false; }
    }
    private boolean lejos(final String que, String valor) {
        if (que.equals("buscar")) { if (!nube.aqui) tecla("play"); return nube.buscar(valor); } // si esta dormido, el play lo despierta
        if (que.equals("uri")) return false;
        if (que.equals("siguiente") || que.equals("anterior")) return nube.mandar(que.equals("siguiente") ? "next" : "previous") || tecla(que);
        // Play y pausa: primero la tecla, que es inmediata; si no hizo caso, por la cuenta.
        tecla(que);
        final boolean play = que.equals("play");
        h.postDelayed(new Runnable() { @Override public void run() { if (propio == null && ruido() != play) nube.mandar(play ? "play" : "pause"); } }, 2000);
        return true;
    }
    /** Como un boton del volante, pero derecho a Spotify: funciona aunque este en segundo plano. */
    private boolean tecla(String que) {
        int k = que.equals("play") ? KeyEvent.KEYCODE_MEDIA_PLAY : que.equals("pausa") ? KeyEvent.KEYCODE_MEDIA_PAUSE : que.equals("siguiente") ? KeyEvent.KEYCODE_MEDIA_NEXT : que.equals("anterior") ? KeyEvent.KEYCODE_MEDIA_PREVIOUS : 0;
        if (k == 0) return false;
        if (k != KeyEvent.KEYCODE_MEDIA_PAUSE) tecleado = SystemClock.elapsedRealtime();
        List<ResolveInfo> l = c.getPackageManager().queryBroadcastReceivers(new Intent(Intent.ACTION_MEDIA_BUTTON).setPackage(Mapas.SPOTIFY), 0);
        long t = SystemClock.uptimeMillis();
        for (int a = KeyEvent.ACTION_DOWN; a <= KeyEvent.ACTION_UP; a++) {
            KeyEvent v = new KeyEvent(t, t, a, k, 0);
            if (l.isEmpty()) ((AudioManager) c.getSystemService(Context.AUDIO_SERVICE)).dispatchMediaKeyEvent(v);
            else c.sendOrderedBroadcast(new Intent(Intent.ACTION_MEDIA_BUTTON).setComponent(new ComponentName(Mapas.SPOTIFY, l.get(0).activityInfo.name)).putExtra(Intent.EXTRA_KEY_EVENT, v), null);
        }
        return true;
    }
}
