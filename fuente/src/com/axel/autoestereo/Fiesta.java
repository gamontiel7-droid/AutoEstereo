package com.axel.autoestereo;

import android.content.Context;
import android.media.AudioManager;
import android.os.Handler;
import android.os.SystemClock;

/** Modo DJ: antes de que acabe la cancion la baja, entra la que sigue y la sube, como en un bar. */
final class Fiesta {
    static final int BAJA = 2500, SUBE = 2500;
    private final Enlazado e;
    private final Handler h;
    private final Mando mando;
    private final AudioManager audio;
    private int base = -1;
    private long inicio;
    private boolean salto;
    Fiesta(Enlazado e, Handler h, Mando mando) { this.e = e; this.h = h; this.mando = mando; audio = (AudioManager) e.getSystemService(Context.AUDIO_SERVICE); int v = Enlazado.p(e).getInt("vol_fiesta", -1); if (v >= 0) { base = v; fin(); } }

    /** Faltan pocos segundos. Si Spotify ya trae su propia mezcla, cambia antes y esto no estorba. */
    static boolean toca(long va, long dura) { return dura >= 60000 && va > 30000 && dura - va <= 8000 && dura - va >= 1500; }
    /** Cuanto volumen va, de .2 a 1. */
    static float curva(long ms) { return ms < BAJA ? 1 - .8f * ms / BAJA : Math.min(1, .2f + .8f * (ms - BAJA) / SUBE); }
    /** "modo fiesta", "como dj en un bar": 1. "quita el modo fiesta": 0. Nada de eso: -1. */
    static int pide(String dicho) {
        String t = java.text.Normalizer.normalize(dicho, java.text.Normalizer.Form.NFD).replaceAll("\\p{M}", "").toLowerCase(java.util.Locale.ROOT);
        if (!t.matches(".*\\b(?:modo (?:de )?(?:fiesta|antro|party|bar|dj|diyei|di jey)|como (?:un )?(?:dj|diyei)|como en (?:un |el )?(?:bar|antro))\\b.*")) return -1;
        return t.matches(".*\\b(?:quita|apaga|sal|desactiva|termina|cancela)\\w*\\b.*") ? 0 : 1;
    }
    boolean activa() { return e.fase == Enlazado.LISTO && (e.remix || e.dj) || Enlazado.p(e).getBoolean("fiesta", false); }
    boolean puesto() { return Enlazado.p(e).getBoolean("fiesta", false); }
    /** El boton. Con Alexia, el DJ es ella y aqui se mezcla; sin Alexia, el DJ es el estereo. */
    void boton() {
        if (e.fase == Enlazado.LISTO && !e.sinSenal) { if (puesto()) { poner(false); if (!e.dj) return; } e.orden("dj"); return; }
        boolean si = !puesto();
        poner(si);
        if (si && mando.suena() != 1) e.solo.orden("poner:éxitos para fiesta");
    }
    void poner(boolean si) { Enlazado.p(e).edit().putBoolean("fiesta", si).apply(); e.solo.avisar(si ? "Modo DJ: mezclo una canción con la otra" : "Modo DJ apagado"); }
    void tic() { if (base < 0 && activa() && e.modo == 0 && !e.sonido.ocupado() && mando.suena() == 1 && toca(mando.va(), mando.dura())) { base = audio.getStreamVolume(AudioManager.STREAM_MUSIC); Enlazado.p(e).edit().putInt("vol_fiesta", base).apply(); inicio = SystemClock.elapsedRealtime(); salto = false; h.post(paso); } }
    private final Runnable paso = new Runnable() { @Override public void run() {
        if (base < 0) return;
        long ms = SystemClock.elapsedRealtime() - inicio;
        if (!salto && (e.modo != 0 || e.llamada > 0 || mando.suena() != 1)) { fin(); return; } // Alexia o una llamada: se deja para la otra
        if (ms >= BAJA && !salto) { salto = true; mando.haz("siguiente", ""); }
        if (ms >= BAJA + SUBE) { fin(); return; }
        vol(Math.max(base > 0 ? 1 : 0, Math.round(base * curva(ms))));
        h.postDelayed(this, 200);
    } };
    void fin() { if (base < 0) return; int v = base; base = -1; Enlazado.p(e).edit().remove("vol_fiesta").apply(); vol(v); }
    private void vol(int v) { try { audio.setStreamVolume(AudioManager.STREAM_MUSIC, v, 0); } catch (RuntimeException x) { /* este estereo no deja */ } }
}
