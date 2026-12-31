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
    private final Servicio s;
    private final Handler h;
    private final AudioManager audio;
    private List<String[]> lista = new ArrayList<String[]>();
    private int cual = 0, malas = 0, turno = 0;
    private MediaPlayer toca;
    private boolean lista_, foco;
    private long desde;
    Radio(Servicio s, Handler h) { this.s = s; this.h = h; audio = (AudioManager) s.getSystemService(Context.AUDIO_SERVICE); }

    private final AudioManager.OnAudioFocusChangeListener oye = new AudioManager.OnAudioFocusChangeListener() { @Override public void onAudioFocusChange(int c) {
        if (c == AudioManager.AUDIOFOCUS_LOSS) { foco = false; parar(); } // empezo Spotify u otra app
    } };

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
    void poner(String nombre) {
        String in = Servicio.p(s).getBoolean("radio_net", false) ? null : interna(s);
        if (nombre.isEmpty() && in != null) { abrirInterna(in); return; }
        if (!Servicio.hayRed(s)) { if (interna(s) != null) abrirInterna(interna(s)); else s.decir("Sin internet y este estéreo no trae app de radio"); return; }
        buscar(nombre);
    }
    private void abrirInterna(String in) {
        callar();
        s.musica.soltar();
        int i = in.indexOf('/');
        try { s.lanzar(new Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_LAUNCHER).setClassName(in.substring(0, i), in.substring(i + 1)).addFlags(Intent.FLAG_ACTIVITY_RESET_TASK_IF_NEEDED)); fuente = INTERNA; s.decir("Radio del estéreo"); }
        catch (RuntimeException e) { if (Servicio.hayRed(s)) buscar(""); else s.decir("No pude abrir la radio del estéreo"); }
    }
    private void buscar(final String nombre) {
        final int mio = ++turno;
        s.decir(nombre.isEmpty() ? "Buscando estaciones…" : "Buscando " + nombre + "…");
        new Thread(new Runnable() { @Override public void run() {
            List<String[]> l = null;
            try { l = Emisoras.buscar(nombre); } catch (Exception e) { /* l queda en null */ }
            final List<String[]> z = l;
            h.post(new Runnable() { @Override public void run() {
                if (mio != turno) return;
                if (z == null) { // el directorio no contesto: la ultima que se oyo
                    String u = Servicio.p(s).getString("radio_liga", "");
                    if (nombre.isEmpty() && !u.isEmpty()) { lista = new ArrayList<String[]>(); lista.add(new String[]{Servicio.p(s).getString("radio_nombre", "Radio"), u}); }
                    else { s.decir("No pude buscar estaciones. Revisa el internet del estéreo."); return; }
                } else if (z.isEmpty()) { s.decir("No encontré " + nombre); return; }
                else {
                    lista = z;
                    String u = Servicio.p(s).getString("radio_liga", "");
                    if (nombre.isEmpty() && !u.isEmpty()) { // sigue en la que estaba
                        for (int i = 0; i < lista.size(); i++) if (lista.get(i)[1].equals(u)) { lista.remove(i); break; }
                        lista.add(0, new String[]{Servicio.p(s).getString("radio_nombre", "Radio"), u});
                    }
                }
                cual = 0; malas = 0;
                s.musica.soltar();
                tocar();
            } });
        } }, "radio").start();
    }
    /** Sigue la misma estacion que se pauso. */
    void reanudar() { turno++; malas = 0; if (lista.isEmpty()) poner(""); else { s.musica.soltar(); tocar(); } }
    private void tocar() {
        soltar();
        if (lista.isEmpty()) return;
        final String[] e = lista.get(cual);
        fuente = INTERNET;
        desde = SystemClock.elapsedRealtime();
        if (!foco) foco = audio.requestAudioFocus(oye, AudioManager.STREAM_MUSIC, AudioManager.AUDIOFOCUS_GAIN) == AudioManager.AUDIOFOCUS_REQUEST_GRANTED;
        s.decir("Va " + e[0]);
        final MediaPlayer m = new MediaPlayer();
        toca = m;
        try {
            m.setAudioStreamType(AudioManager.STREAM_MUSIC);
            m.setWakeMode(s, android.os.PowerManager.PARTIAL_WAKE_LOCK);
            m.setDataSource(e[1]);
            m.setOnPreparedListener(new MediaPlayer.OnPreparedListener() { @Override public void onPrepared(MediaPlayer x) { if (toca != m) return; lista_ = true; malas = 0; m.start(); Servicio.p(s).edit().putString("radio_liga", e[1]).putString("radio_nombre", e[0]).apply(); s.decir("Listo"); } });
            m.setOnErrorListener(new MediaPlayer.OnErrorListener() { @Override public boolean onError(MediaPlayer x, int a, int b) { if (toca == m) falla(); return true; } });
            m.setOnCompletionListener(new MediaPlayer.OnCompletionListener() { @Override public void onCompletion(MediaPlayer x) { if (toca == m) falla(); } });
            m.prepareAsync();
        } catch (Exception x) { falla(); }
    }
    /** Si ya sonaba, se reconecta a la misma. Si nunca sono, se prueba la que sigue. */
    private void falla() {
        final boolean sonaba = lista_;
        soltar();
        if (!sonaba && Servicio.hayRed(s) && ++malas <= 6 && lista.size() > 1) cual = (cual + 1) % lista.size();
        else if (!sonaba && malas > 6) { s.decir("Las estaciones no contestan ahorita"); parar(); return; }
        final int mio = turno;
        h.postDelayed(new Runnable() { @Override public void run() { if (mio == turno && fuente == INTERNET && toca == null) tocar(); } }, Servicio.hayRed(s) ? 1500 : 6000);
    }
    /** Cada segundo: una estacion que se quedo cargando no se espera para siempre. */
    void tic() { if (fuente == INTERNET && toca != null && !lista_ && SystemClock.elapsedRealtime() - desde > 15000) falla(); }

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
        turno++;
        if (fuente == INTERNA) tecla(KeyEvent.KEYCODE_MEDIA_PAUSE);
        callar();
    }
    private void callar() { soltar(); fuente = NADA; if (foco) { foco = false; audio.abandonAudioFocus(oye); } }
    private void soltar() { lista_ = false; MediaPlayer m = toca; toca = null; if (m != null) m.release(); }
}
