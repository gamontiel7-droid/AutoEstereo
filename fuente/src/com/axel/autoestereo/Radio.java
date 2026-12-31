package com.axel.autoestereo;

import android.content.Context;
import android.content.Intent;
import android.content.pm.ApplicationInfo;
import android.content.pm.PackageManager;
import android.content.pm.ResolveInfo;
import android.media.AudioManager;
import android.media.MediaPlayer;
import android.os.Handler;
import android.os.SystemClock;
import android.view.KeyEvent;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

/** Radio del estereo si la hay; si no, por internet. */
final class Radio {
    static final int NADA = 0, INTERNA = 1, INTERNET = 2;
    int fuente = NADA;
    private final Enlazado s;
    private final Solo solo;
    private final Handler h;
    private final AudioManager audio;
    private List<String[]> lista = new ArrayList<String[]>();
    private int cual = 0, malas = 0, turno = 0;
    private MediaPlayer toca;
    private boolean lista_, foco;
    private long desde;
    Radio(Enlazado s, Solo solo, Handler h) { this.s = s; this.solo = solo; this.h = h; audio = (AudioManager) s.getSystemService(Context.AUDIO_SERVICE); }

    private final AudioManager.OnAudioFocusChangeListener oye = new AudioManager.OnAudioFocusChangeListener() { @Override public void onAudioFocusChange(int c) {
        if (c == AudioManager.AUDIOFOCUS_LOSS) { foco = false; if (firme()) h.postDelayed(new Runnable() { @Override public void run() { if (fuente == INTERNET && !foco) pedirFoco(); } }, 1200); else parar(); } // empezo Spotify u otra app
        else volumen(c == AudioManager.AUDIOFOCUS_LOSS_TRANSIENT ? 0 : c == AudioManager.AUDIOFOCUS_LOSS_TRANSIENT_CAN_DUCK ? .15f : 1); // Alexia oye o habla: en vivo no se pausa, se calla
    } };

    private void volumen(float v) { if (toca != null) try { toca.setVolume(v, v); } catch (IllegalStateException e) { /* apenas carga */ } }
    private void pedirFoco() { foco = audio.requestAudioFocus(oye, AudioManager.STREAM_MUSIC, AudioManager.AUDIOFOCUS_GAIN) == AudioManager.AUDIOFOCUS_REQUEST_GRANTED; volumen(1); }
    private long hasta = 0, puesta = -99999;
    private String pedida = "";
    private boolean pausada; // lo ultimo que se pauso fue una estacion
    /** Se pidio la radio por voz hace poco. Alexia todavia cree que "la radio" es una cancion y manda Spotify: por un rato gana la radio. */
    boolean firme() { return SystemClock.elapsedRealtime() < hasta; }
    /** Lo que Axel le acaba de decir a Alexia. Si no es de radio, no pasa nada. */
    void oye(String dicho) {
        String v = Emisoras.voz(dicho);
        if (v == null) { hasta = 0; return; }
        if (v.equals(Emisoras.QUITA)) { if (fuente != NADA) parar(); return; }
        hasta = SystemClock.elapsedRealtime() + 30000;
        poner(v, true);
    }
    /** Verdadero: la orden era para la radio, o estorbaba mientras se esta poniendo. */
    boolean atiende(String o) {
        if (firme() && o.matches("abre|despierta|regresa|seguir|musica")) return true;
        if (fuente == NADA) return false;
        if (o.equals("siguiente") || o.equals("anterior")) { salto(o.equals("siguiente") ? 1 : -1); return true; }
        if (o.equals("pausa") || o.equals("parar")) { boolean i = fuente == INTERNET; parar(); pausada = i; solo.avisar("En pausa"); return true; }
        return fuente == INTERNET && (o.equals("seguir") || o.equals("musica"));
    }
    /** Sigue la misma estacion que se pauso. */
    boolean reanudar() { if (!pausada || lista.isEmpty()) return false; pausada = false; turno++; malas = 0; solo.cerebro.soltar(); tocar(); return true; }
    void apagar() { pausada = false; hasta = 0; if (fuente != NADA) parar(); }

    /** La app de radio que trae el estereo. Cada marca la llama distinto: se busca por nombre entre las instaladas. */
    static String interna(Context c) {
        PackageManager p = c.getPackageManager();
        String r = null; int mejor = 0;
        for (ResolveInfo x : p.queryIntentActivities(new Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_LAUNCHER), 0)) {
            ApplicationInfo a = x.activityInfo.applicationInfo;
            boolean fabrica = (a.flags & (ApplicationInfo.FLAG_SYSTEM | ApplicationInfo.FLAG_UPDATED_SYSTEM_APP)) != 0;
            int k = puntos(a.packageName, x.activityInfo.name, String.valueOf(x.loadLabel(p)), fabrica);
            if (k > mejor) { mejor = k; r = a.packageName + "/" + x.activityInfo.name; }
        }
        return r;
    }
    static int puntos(String paquete, String pantalla, String nombre, boolean fabrica) {
        if (!fabrica) return 0; // las que se bajan de la tienda son de internet, no la interna
        String n = nombre.toLowerCase(Locale.ROOT).trim(), q = (paquete + "/" + pantalla).toLowerCase(Locale.ROOT);
        int k = 0;
        if (n.equals("radio") || n.equals("fm") || n.equals("radio fm") || n.equals("fm radio") || n.equals("收音机")) k += 4;
        else if (n.matches(".*\\b(radio|fm)\\b.*")) k += 2;
        if (q.matches(".*(radio|fmradio|tuner).*")) k += 2;
        return k;
    }

    /** nombre vacio: la radio normal. Con nombre se busca esa estacion por internet: la interna no se puede sintonizar por nombre. */
    void poner(String nombre, boolean voz) {
        long t = SystemClock.elapsedRealtime();
        if (!voz && fuente != NADA && t - puesta < 60000 && (nombre.equals(pedida) || firme())) return; // la misma orden, repetida
        puesta = t; pedida = nombre; pausada = false;
        String in = Enlazado.p(s).getBoolean("radio_net", false) ? null : interna(s);
        if (nombre.isEmpty() && in != null) { abrirInterna(in); return; }
        // Las apps de radio de siempre, si tiene alguna instalada.
        if (nombre.isEmpty() && !Enlazado.p(s).getBoolean("radio_net", false) && s.radioConocida()) { callar(); solo.cerebro.soltar(); return; }
        if (!Solo.hayRed(s)) { if (interna(s) != null) abrirInterna(interna(s)); else solo.avisar("Sin internet y este estéreo no trae app de radio"); return; }
        buscar(nombre);
    }
    private void abrirInterna(String in) {
        callar();
        solo.cerebro.soltar();
        int i = in.indexOf('/');
        try { if (!s.lanzar(new Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_LAUNCHER).setClassName(in.substring(0, i), in.substring(i + 1)).addFlags(Intent.FLAG_ACTIVITY_RESET_TASK_IF_NEEDED))) return; fuente = INTERNA; solo.avisar("Radio del estéreo"); }
        catch (RuntimeException e) { if (!s.radioConocida()) { if (Solo.hayRed(s)) buscar(""); else solo.avisar("No pude abrir la radio del estéreo"); } }
    }
    private void buscar(final String nombre) {
        final int mio = ++turno;
        solo.avisar(nombre.isEmpty() ? "Buscando estaciones…" : "Buscando " + nombre + "…");
        new Thread(new Runnable() { @Override public void run() {
            List<String[]> l = null;
            try { l = Emisoras.buscar(nombre); } catch (Exception e) { /* l queda en null */ }
            final List<String[]> z = l;
            h.post(new Runnable() { @Override public void run() {
                if (mio != turno) return;
                if (z == null) { // el directorio no contesto: la ultima que se oyo
                    String u = Enlazado.p(s).getString("radio_liga", "");
                    if (nombre.isEmpty() && !u.isEmpty()) { lista = new ArrayList<String[]>(); lista.add(new String[]{Enlazado.p(s).getString("radio_nombre", "Radio"), u}); }
                    else { solo.avisar("No pude buscar estaciones. Revisa el internet del estéreo."); return; }
                } else if (z.isEmpty()) { solo.avisar("No encontré " + nombre); return; }
                else {
                    lista = z;
                    String u = Enlazado.p(s).getString("radio_liga", "");
                    if (nombre.isEmpty() && !u.isEmpty()) { // sigue en la que estaba
                        for (int i = 0; i < lista.size(); i++) if (lista.get(i)[1].equals(u)) { lista.remove(i); break; }
                        lista.add(0, new String[]{Enlazado.p(s).getString("radio_nombre", "Radio"), u});
                    }
                }
                cual = 0; malas = 0;
                solo.cerebro.soltar();
                tocar();
            } });
        } }, "radio").start();
    }
    private void tocar() {
        soltar();
        if (lista.isEmpty()) return;
        final String[] e = lista.get(cual);
        fuente = INTERNET;
        desde = SystemClock.elapsedRealtime();
        if (!foco) pedirFoco();
        solo.avisar("Va " + e[0]);
        final MediaPlayer m = new MediaPlayer();
        toca = m;
        try {
            m.setAudioStreamType(AudioManager.STREAM_MUSIC);
            m.setWakeMode(s, android.os.PowerManager.PARTIAL_WAKE_LOCK);
            m.setDataSource(e[1]);
            m.setOnPreparedListener(new MediaPlayer.OnPreparedListener() { @Override public void onPrepared(MediaPlayer x) { if (toca != m) return; lista_ = true; malas = 0; m.start(); Enlazado.p(s).edit().putString("radio_liga", e[1]).putString("radio_nombre", e[0]).apply(); solo.avisar("Listo"); } });
            m.setOnErrorListener(new MediaPlayer.OnErrorListener() { @Override public boolean onError(MediaPlayer x, int a, int b) { if (toca == m) falla(); return true; } });
            m.setOnCompletionListener(new MediaPlayer.OnCompletionListener() { @Override public void onCompletion(MediaPlayer x) { if (toca == m) falla(); } });
            m.prepareAsync();
        } catch (Exception x) { falla(); }
    }
    /** Si ya sonaba, se reconecta a la misma. Si nunca sono, se prueba la que sigue. */
    private void falla() {
        final boolean sonaba = lista_;
        soltar();
        if (!sonaba && Solo.hayRed(s) && ++malas <= 6 && lista.size() > 1) cual = (cual + 1) % lista.size();
        else if (!sonaba && malas > 6) { solo.avisar("Las estaciones no contestan ahorita"); parar(); return; }
        final int mio = turno;
        h.postDelayed(new Runnable() { @Override public void run() { if (mio == turno && fuente == INTERNET && toca == null) tocar(); } }, Solo.hayRed(s) ? 1500 : 6000);
    }
    /** Cada segundo: una estacion que se quedo cargando no se espera para siempre. */
    void tic() {
        if (fuente != NADA && solo.mando.suena() == 1) { if (firme() || SystemClock.elapsedRealtime() - puesta < 5000) { solo.cerebro.soltar(); solo.mando.haz("pausa", ""); } else if (fuente == INTERNA) fuente = NADA; }
        if (fuente == INTERNET && toca != null && !lista_ && SystemClock.elapsedRealtime() - desde > 15000) falla();
    }

    boolean salto(int d) {
        if (fuente == INTERNET && lista.size() > 1) { turno++; malas = 0; cual = (cual + d + lista.size()) % lista.size(); tocar(); return true; }
        if (fuente == INTERNA) { tecla(d > 0 ? KeyEvent.KEYCODE_MEDIA_NEXT : KeyEvent.KEYCODE_MEDIA_PREVIOUS); return true; }
        return fuente != NADA;
    }
    private void tecla(int k) {
        long t = SystemClock.uptimeMillis();
        try { audio.dispatchMediaKeyEvent(new KeyEvent(t, t, KeyEvent.ACTION_DOWN, k, 0)); audio.dispatchMediaKeyEvent(new KeyEvent(t, t, KeyEvent.ACTION_UP, k, 0)); } catch (RuntimeException e) { /* este estereo no deja */ }
    }
    String nombre() { return fuente == INTERNA ? "Radio del estéreo" : fuente == INTERNET && !lista.isEmpty() ? lista.get(cual)[0] : ""; }
    boolean suena() { try { return toca != null && lista_ && toca.isPlaying(); } catch (IllegalStateException e) { return false; } }
    void parar() {
        hasta = 0;
        turno++;
        if (fuente == INTERNA) tecla(KeyEvent.KEYCODE_MEDIA_PAUSE);
        callar();
    }
    private void callar() { soltar(); fuente = NADA; if (foco) { foco = false; audio.abandonAudioFocus(oye); } }
    private void soltar() { lista_ = false; MediaPlayer m = toca; toca = null; if (m != null) m.release(); }
}
