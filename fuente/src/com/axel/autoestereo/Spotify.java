package com.axel.autoestereo;

import android.content.ComponentName;
import android.content.Intent;
import android.content.pm.ResolveInfo;
import android.media.AudioManager;
import android.media.MediaMetadata;
import android.media.browse.MediaBrowser;
import android.media.session.MediaController;
import android.media.session.MediaSessionManager;
import android.media.session.PlaybackState;
import android.net.Uri;
import android.os.Build;
import android.os.Bundle;
import android.os.SystemClock;
import android.provider.MediaStore;
import android.provider.Settings;

import java.util.List;

/** El control del Spotify de este estereo, como el de un reloj o el volante. No usa internet. */
final class Spotify implements Musica.Mano {
    private final Servicio s;
    private final AudioManager audio;
    private MediaBrowser puente;
    private MediaController propio, guardado;
    private long miradoEn = -9999, otroIntento;
    Spotify(Servicio s) { this.s = s; audio = (AudioManager) s.getSystemService(android.content.Context.AUDIO_SERVICE); }

    static boolean permitido(android.content.Context c) {
        String l = Settings.Secure.getString(c.getContentResolver(), "enabled_notification_listeners");
        return l != null && l.contains(new ComponentName(c, Permiso.class).flattenToString());
    }
    boolean instalado() { return s.getPackageManager().getLaunchIntentForPackage(Mapas.SPOTIFY) != null; }

    @Override public long ahora() { return SystemClock.elapsedRealtime(); }

    /** Lo enciende por dentro y se queda agarrado de el: asi Android no lo cierra y no hay que volverlo a abrir. */
    @Override public void despertar() {
        if (puente != null || ahora() < otroIntento) return;
        otroIntento = ahora() + 5000;
        try {
            List<ResolveInfo> l = s.getPackageManager().queryIntentServices(new Intent("android.media.browse.MediaBrowserService").setPackage(Mapas.SPOTIFY), 0);
            if (l.isEmpty()) return;
            puente = new MediaBrowser(s, new ComponentName(Mapas.SPOTIFY, l.get(0).serviceInfo.name), new MediaBrowser.ConnectionCallback() {
                @Override public void onConnected() { try { propio = puente == null ? null : new MediaController(s, puente.getSessionToken()); } catch (RuntimeException e) { propio = null; } miradoEn = -9999; }
                @Override public void onConnectionSuspended() { soltar(); }
                @Override public void onConnectionFailed() { soltar(); }
            }, null);
            puente.connect();
        } catch (RuntimeException e) { puente = null; }
    }
    void soltar() { propio = null; guardado = null; miradoEn = -9999; if (puente != null) { try { puente.disconnect(); } catch (RuntimeException e) { /* ya */ } puente = null; } }

    /** null: Spotify esta cerrado o falta el permiso. Se pregunta a Android una vez por segundo, no mas. */
    private MediaController control() {
        if (ahora() - miradoEn < 900) return guardado;
        miradoEn = ahora();
        guardado = propio;
        if (permitido(s)) try {
            for (MediaController x : ((MediaSessionManager) s.getSystemService(android.content.Context.MEDIA_SESSION_SERVICE)).getActiveSessions(new ComponentName(s, Permiso.class))) if (Mapas.SPOTIFY.equals(x.getPackageName())) { guardado = x; break; }
        } catch (RuntimeException e) { /* Android todavia no activa el permiso */ }
        return guardado;
    }
    @Override public boolean listo() { return control() != null; }
    @Override public int suena() {
        try {
            MediaController x = control();
            PlaybackState p = x == null ? null : x.getPlaybackState();
            if (p == null) return -1;
            int e = p.getState();
            return e == PlaybackState.STATE_PLAYING || e == PlaybackState.STATE_BUFFERING || e == PlaybackState.STATE_CONNECTING || e == PlaybackState.STATE_SKIPPING_TO_NEXT || e == PlaybackState.STATE_SKIPPING_TO_PREVIOUS ? 1 : 0;
        } catch (RuntimeException e) { return -1; }
    }
    @Override public String titulo() {
        try {
            MediaController x = control();
            MediaMetadata d = x == null ? null : x.getMetadata();
            if (d == null) return "";
            String t = d.getString(MediaMetadata.METADATA_KEY_TITLE), a = d.getString(MediaMetadata.METADATA_KEY_ARTIST);
            return t == null ? "" : t + (a == null || a.isEmpty() ? "" : "\n" + a);
        } catch (RuntimeException e) { return ""; }
    }
    @Override public boolean haz(String que, String valor) {
        MediaController x = control();
        if (x == null) return false;
        try {
            MediaController.TransportControls t = x.getTransportControls();
            if (que.equals("play")) t.play();
            else if (que.equals("pausa")) t.pause();
            else if (que.equals("siguiente")) t.skipToNext();
            else if (que.equals("anterior")) t.skipToPrevious();
            else if (que.equals("buscar")) { Bundle b = new Bundle(); b.putString(MediaStore.EXTRA_MEDIA_FOCUS, "vnd.android.cursor.item/*"); t.playFromSearch(valor, b); }
            else if (que.equals("uri") && Build.VERSION.SDK_INT >= 23) t.playFromUri(Uri.parse(valor), new Bundle());
            else return false;
            return true;
        } catch (RuntimeException e) { return false; }
    }
    @Override public void abrir(String que, String valor) {
        s.apuntar();
        Intent i = que.equals("buscar") ? new Intent(MediaStore.INTENT_ACTION_MEDIA_PLAY_FROM_SEARCH).setPackage(Mapas.SPOTIFY).putExtra(MediaStore.EXTRA_MEDIA_FOCUS, "vnd.android.cursor.item/*").putExtra(android.app.SearchManager.QUERY, valor)
                : que.equals("uri") ? new Intent(Intent.ACTION_VIEW, Uri.parse(valor)).setPackage(Mapas.SPOTIFY) : null;
        if (i != null) try { s.lanzar(i); return; } catch (RuntimeException e) { /* se abre normal */ }
        s.abrir(Mapas.SPOTIFY, "Spotify");
    }
    @Override public void regresar() { s.regresar(); }
    @Override public boolean llamada() { int m = audio.getMode(); return s.llamada > 0 || m == AudioManager.MODE_RINGTONE || m == AudioManager.MODE_IN_CALL || m == AudioManager.MODE_IN_COMMUNICATION; }
    @Override public boolean otra() { return audio.isMusicActive() && suena() != 1; }
    @Override public void di(String a) { s.decir(a); }
}
