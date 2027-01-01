package com.axel.autoestereo;

import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;
import android.content.IntentFilter;
import android.content.pm.PackageManager;
import android.media.AudioManager;
import android.net.ConnectivityManager;
import android.net.NetworkInfo;
import android.net.Uri;
import android.os.Build;
import android.os.Bundle;
import android.os.Handler;
import android.os.SystemClock;
import android.provider.MediaStore;
import android.speech.RecognitionListener;
import android.speech.RecognizerIntent;
import android.speech.SpeechRecognizer;
import android.view.KeyEvent;

import com.axel.alexia.Comandos;

import java.util.ArrayList;
import java.util.Locale;

/** El estereo sin telefono: usa su propio Spotify, Waze, Google Maps y microfono. No deja nada trabajando de fondo. */
final class Solo {
    private final Enlazado e;
    private final Handler h;
    private SpeechRecognizer rec;
    private int turno = 0;

    Solo(Enlazado e, Handler h) {
        this.e = e; this.h = h; mando = new Mando(e, h); radio = new Radio(e, this, h); fiesta = new Fiesta(e, h, mando);
        IntentFilter f = new IntentFilter();
        f.addAction("com.spotify.music.metadatachanged"); f.addAction("com.spotify.music.playbackstatechanged");
        e.registerReceiver(suena, f);
    }
    final Mando mando;
    final Fiesta fiesta;
    void cerrar() { fiesta.fin(); radio.apagar(); callar(); mando.nube.cerrar(); mando.cerrar(); try { e.unregisterReceiver(suena); } catch (RuntimeException x) { /* no estaba */ } }

    private final BroadcastReceiver suena = new BroadcastReceiver() { @Override public void onReceive(Context c, Intent i) {
        mando.oyo(i);
        String p = i.getStringExtra("track"), a = i.getStringExtra("artist");
        if ((e.fase == Enlazado.SOLO || e.porWifi) && p != null && radio.fuente == Radio.NADA) e.cancion = p + (a == null || a.isEmpty() ? "" : ", " + a);
    } };

    static boolean hayRed(Context c) {
        ConnectivityManager m = (ConnectivityManager) c.getSystemService(Context.CONNECTIVITY_SERVICE);
        NetworkInfo n = m == null ? null : m.getActiveNetworkInfo();
        return n != null && n.isConnected();
    }

    /** Hay WiFi y ademas llega a internet. */
    static boolean internet(Context c) {
        if (!hayRed(c)) return false;
        if (Senal.estado == Senal.BUENA || Senal.estado == Senal.LENTA) return true;
        if (Build.VERSION.SDK_INT >= 23) try {
            ConnectivityManager m = (ConnectivityManager) c.getSystemService(Context.CONNECTIVITY_SERVICE);
            android.net.NetworkCapabilities k = m.getNetworkCapabilities(m.getActiveNetwork());
            return k != null && k.hasCapability(android.net.NetworkCapabilities.NET_CAPABILITY_VALIDATED);
        } catch (RuntimeException x) { /* no se sabe */ }
        return Senal.estado != Senal.SIN;
    }

    void orden(String o) {
        if (o.equals("hablar")) escuchar();
        else if (o.equals("cancelar")) { callar(); e.aviso = ""; }
        else if (o.equals("remix")) Principal.panel = "musicateclado";
        else if (o.equals("dj")) fiesta.boton();
        else if (radio.atiende(o)) { /* la radio esta puesta y la orden era para ella */ }
        else if (o.equals("anterior")) tecla(KeyEvent.KEYCODE_MEDIA_PREVIOUS);
        else if (o.equals("siguiente")) tecla(KeyEvent.KEYCODE_MEDIA_NEXT);
        // Si suena otra cosa (un video, otra app), el boton manda en esa.
        else if (o.equals("pausa")) { if (!cerebro.trabajando() && mando.suena() != 1 && activa()) tecla(KeyEvent.KEYCODE_MEDIA_PAUSE); else if (cerebro.trabajando() || mando.suena() == 1) cerebro.alterna(); else seguir(); }
        else if (o.equals("parar")) e.sonido.parar(new Runnable() { @Override public void run() { if (!cerebro.trabajando() && mando.suena() != 1 && activa()) tecla(KeyEvent.KEYCODE_MEDIA_PAUSE); cerebro.pausa(); } });
        else if (o.equals("despierta")) mando.despertar();
        else if (o.equals("abre")) { if (!falta()) cerebro.abre(); } // si ya contesta, no se vuelve a abrir
        else if (o.equals("regresa")) { if (!cerebro.trabajando()) regresa(); } // si apenas va abriendo, regresa sola al terminar
        else if (o.equals("seguir") || o.equals("musica")) seguir();
        else if (o.equals("descargadas")) sinRed();
        else if (o.startsWith("sinred:")) { String u = o.substring(7); if (u.startsWith("spotify:")) Enlazado.p(e).edit().putString("sin_red", u).apply(); sinRed(); }
        else if (o.startsWith("poner:")) poner(o.substring(6));
    }

    private void tecla(int k) {
        String q = k == KeyEvent.KEYCODE_MEDIA_PLAY ? "play" : k == KeyEvent.KEYCODE_MEDIA_PAUSE ? "pausa" : k == KeyEvent.KEYCODE_MEDIA_NEXT ? "siguiente" : "anterior";
        // Si suena otra cosa (el radio, un video), los botones siguen mandando en esa.
        if (mando.suena() == 1 || !activa()) { if (q.equals("siguiente") || q.equals("anterior")) { if (!falta()) cerebro.salto(q); return; } if (mando.haz(q, "")) return; }
        AudioManager m = (AudioManager) e.getSystemService(Context.AUDIO_SERVICE);
        long t = SystemClock.uptimeMillis();
        m.dispatchMediaKeyEvent(new KeyEvent(t, t, KeyEvent.ACTION_DOWN, k, 0));
        m.dispatchMediaKeyEvent(new KeyEvent(t, t, KeyEvent.ACTION_UP, k, 0));
    }

    // ---------- La musica: todo pasa por el cerebro, que cuida no estar abriendo Spotify ----------

    final Radio radio;
    final Cerebro cerebro = new Cerebro(new Cerebro.Mano() {
        @Override public long ahora() { return SystemClock.elapsedRealtime(); }
        @Override public boolean listo() { return mando.listo(); }
        @Override public int suena() { return mando.suena(); }
        @Override public String titulo() { return mando.titulo(); }
        @Override public boolean haz(String q, String v) { return mando.haz(q, v); }
        @Override public void despertar() { mando.despertar(); }
        @Override public void abrir(String q, String v) {
            apuntar(); mando.abierto();
            try {
                if (q.equals("buscar")) { e.lanzar(new Intent(MediaStore.INTENT_ACTION_MEDIA_PLAY_FROM_SEARCH).setPackage(Mapas.SPOTIFY).putExtra(MediaStore.EXTRA_MEDIA_FOCUS, "vnd.android.cursor.item/*").putExtra("query", v).putExtra(android.app.SearchManager.QUERY, v)); return; }
                if (q.equals("uri")) { e.lanzar(new Intent(Intent.ACTION_VIEW, Uri.parse(v)).setPackage(Mapas.SPOTIFY)); return; }
            } catch (RuntimeException x) { /* se abre normal */ }
            e.abrir(Mapas.SPOTIFY, "Spotify");
        }
        @Override public boolean directo() { return mando.directo(); }
        @Override public void dudar() { mando.dudar(); }
        @Override public void regresar() { regresa(); }
        @Override public boolean llamada() { int m = ((AudioManager) e.getSystemService(Context.AUDIO_SERVICE)).getMode(); return e.llamada > 0 || m == AudioManager.MODE_RINGTONE || m == AudioManager.MODE_IN_CALL || m == AudioManager.MODE_IN_COMMUNICATION || e.traduciendo || e.sonido != null && e.sonido.ocupado(); }
        @Override public boolean otra() { return mando.suena() != 1 && activa(); }
        @Override public void di(String a) { avisar(a); }
    });
    private final Runnable limpia = new Runnable() { @Override public void run() { if (e.aviso.equals(dicho)) e.aviso = ""; } };
    private String dicho = "";
    /** Confirma en pantalla y se quita solo. */
    void avisar(String a) { h.removeCallbacks(limpia); dicho = a; e.aviso = a; if (!a.isEmpty() && !cerebro.trabajando()) h.postDelayed(limpia, a.length() < 12 ? 3000 : 9000); }
    private long proximo = 0;
    void tic() { long t = SystemClock.elapsedRealtime(); if (t < proximo) return; proximo = t + 950; radio.tic(); mando.tic(); cerebro.tic(); fiesta.tic(); mantener(t); }
    private long calentar = SystemClock.elapsedRealtime() + 25000, sinRedDesde = 0;
    private boolean calentada, cambiada;
    /** Spotify siempre listo de fondo, y lo descargado si se va el internet. */
    private void mantener(long t) {
        if (t > calentar && !cerebro.trabajando()) {
            calentar = t + 60000;
            // Recien prendido el estereo y sin senales de Spotify: esta cerrado de verdad.
            boolean recien = t < 6 * 60000 && !calentada && !mando.seguro();
            if (recien) mando.dudar();
            if (!mando.listo()) {
                mando.despertar();
                // Al prender el estereo se abre una sola vez, para que ya este listo cuando se pida. Nunca encima del mapa.
                if (!calentada && instalado() && Principal.visible && e.llamada == 0 && !activa()) { calentada = true; cerebro.abre(); }
            } else calentada = true;
        }
        if (Senal.estado != Senal.SIN) { sinRedDesde = 0; cambiada = false; return; }
        if (sinRedDesde == 0) sinRedDesde = t;
        if (!cambiada && t - sinRedDesde > 15000 && cerebro.quiere && !cerebro.trabajando() && mando.suena() == 0 && !e.sonido.ocupado() && !e.traduciendo && e.llamada == 0) { cambiada = true; sinRed(); }
    }
    /** Lo que se le cuenta a Alexia. Mientras se esta logrando cuenta como que suena, para que no se lleve la musica al telefono. */
    boolean aCargo() { return activa() || cerebro.aCargo() || radio.fuente != Radio.NADA; }

    private boolean instalado() { return e.getPackageManager().getLaunchIntentForPackage(Mapas.SPOTIFY) != null; }
    private boolean activa() { return ((AudioManager) e.getSystemService(Context.AUDIO_SERVICE)).isMusicActive(); }
    private static final String GUARDADAS = "spotify:collection:tracks";
    private boolean abri; // se abrio la pantalla de Spotify: hay que regresar a lo que estaba viendo
    private boolean veia;
    private String mapa = Mapas.WAZE;
    private void apuntar() { if (abri) return; abri = true; veia = Principal.visible; if (!e.ultima.equals(Mapas.SPOTIFY)) mapa = e.ultima; }
    private void regresa() {
        if (!abri) return;
        abri = false;
        e.ultima = mapa;
        if (Mitad.dividida() || !veia) e.abrir(mapa, mapa.equals(Mapas.MAPS) ? "Google Maps" : "Waze"); else e.menu();
    }
    private boolean falta() { if (instalado()) return false; e.aviso = "Este estéreo no tiene Spotify"; return true; }
    /** Sigue con lo ultimo, o con la estacion si lo que se pauso fue la radio. */
    private void seguir() {
        if (radio.reanudar() || falta()) return;
        radio.apagar();
        e.aviso = "Poniendo tu música…";
        cerebro.play();
    }
    /** Lo descargado: la lista que eligio Axel para cuando no hay internet, y si no, sus canciones guardadas. */
    private void sinRed() {
        if (falta()) return;
        radio.apagar();
        e.aviso = internet(e) ? "Va lo descargado" : "Sin internet: pongo lo que tienes descargado";
        cerebro.uri(Enlazado.p(e).getString("sin_red", GUARDADAS));
    }
    private void poner(String que) {
        String r = Emisoras.pide(que);
        if (r != null) { radio.poner(r, false); return; }
        if (falta()) return;
        if (!internet(e)) { sinRed(); return; }
        radio.apagar();
        e.aviso = "Va " + que;
        cerebro.buscar(que);
    }

    // ---------- Escuchar con el microfono del estereo ----------

    private void callar() {
        turno++;
        if (rec != null) { rec.destroy(); rec = null; }
        e.modo = 0; e.oyendo = false;
    }

    private void escuchar() {
        if (Build.VERSION.SDK_INT >= 23 && e.checkSelfPermission(android.Manifest.permission.RECORD_AUDIO) != PackageManager.PERMISSION_GRANTED) {
            Principal p = Principal.esta;
            if (p != null) p.requestPermissions(new String[]{android.Manifest.permission.RECORD_AUDIO}, 3); else e.menu();
            return;
        }
        if (!SpeechRecognizer.isRecognitionAvailable(e)) { e.aviso = "Este estéreo no tiene la voz de Google. Usa los botones."; return; }
        callar();
        final int mio = turno;
        e.aviso = ""; e.estado = "Te escucho…"; e.modo = 1; e.oyendo = true;
        rec = SpeechRecognizer.createSpeechRecognizer(e);
        rec.setRecognitionListener(new RecognitionListener() {
            @Override public void onReadyForSpeech(Bundle b) { }
            @Override public void onBeginningOfSpeech() { }
            @Override public void onRmsChanged(float v) { }
            @Override public void onBufferReceived(byte[] b) { }
            @Override public void onEndOfSpeech() { if (mio == turno) e.modo = 2; }
            @Override public void onEvent(int t, Bundle b) { }
            @Override public void onPartialResults(Bundle b) { }
            @Override public void onResults(Bundle b) {
                if (mio != turno) return;
                ArrayList<String> l = b.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION);
                callar();
                if (l == null || l.isEmpty()) e.aviso = "No te escuché"; else hacer(l.get(0));
            }
            @Override public void onError(int k) {
                if (mio != turno) return;
                callar();
                e.aviso = k == SpeechRecognizer.ERROR_NETWORK || k == SpeechRecognizer.ERROR_NETWORK_TIMEOUT || k == SpeechRecognizer.ERROR_SERVER ? "Sin internet no entiendo tu voz. Usa los botones." : k == SpeechRecognizer.ERROR_NO_MATCH || k == SpeechRecognizer.ERROR_SPEECH_TIMEOUT ? "No te escuché" : "El micrófono no respondió (" + k + ")";
            }
        });
        Intent i = new Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH).putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL, RecognizerIntent.LANGUAGE_MODEL_FREE_FORM)
                .putExtra(RecognizerIntent.EXTRA_LANGUAGE, "es-MX").putExtra(RecognizerIntent.EXTRA_CALLING_PACKAGE, e.getPackageName());
        if (Build.VERSION.SDK_INT >= 23 && !hayRed(e)) i.putExtra(RecognizerIntent.EXTRA_PREFER_OFFLINE, true);
        try { rec.startListening(i); } catch (RuntimeException x) { callar(); e.aviso = "No pude abrir el micrófono"; }
        h.postDelayed(new Runnable() { @Override public void run() { if (mio == turno) { callar(); e.aviso = "No te escuché"; } } }, 15000);
    }

    void hacer(String dicho) {
        int f = Fiesta.pide(dicho);
        if (f >= 0) { fiesta.poner(f == 1); Comandos.Orden d = Comandos.entender(dicho); if (f == 1 && d.tipo.equals(Comandos.DJ_SI) && !d.valor.isEmpty()) poner(d.valor); else if (f == 1 && mando.suena() != 1) poner("éxitos para fiesta"); return; }
        Comandos.Orden o = Comandos.entender(dicho);
        String t = o.tipo, v = o.valor;
        if (t.equals(Comandos.PONER) || t.equals(Comandos.REMIX) || t.equals(Comandos.DJ_SI)) { if (v.isEmpty()) seguir(); else poner(t.equals(Comandos.PONER) ? v : v + " mix"); }
        else if (t.equals(Comandos.SIGUIENTE)) orden("siguiente");
        else if (t.equals(Comandos.ANTERIOR)) orden("anterior");
        else if (t.equals(Comandos.PAUSA)) orden("parar");
        else if (t.equals(Comandos.SEGUIR)) seguir();
        else if (t.equals(Comandos.SUBE) || t.equals(Comandos.BAJA)) e.volumen(t.equals(Comandos.SUBE));
        else if (t.equals(Comandos.BUSCAR)) e.aviso = "Para buscar en internet usa tu teléfono. Aquí di: pon, y la canción";
        else if (t.equals(Comandos.MENU)) e.menu();
        else if (t.equals(Comandos.CANCELAR)) e.aviso = "";
        else if (t.equals(Comandos.WAZE) || t.equals(Comandos.MAPS)) {
            boolean g = t.equals(Comandos.MAPS);
            if (v.isEmpty()) e.hacer(g ? "maps" : "waze"); else { e.aviso = "Vamos a " + v; e.navegar(Mapas.enlace(v, usarGoogle(g, dicho, hayRed(e)))); }
        }
        else if (t.equals(Comandos.ABRIR) && v.contains("spotify")) e.abrir(Mapas.SPOTIFY, "Spotify");
        else if (t.equals(Comandos.ABRIR) && v.contains("productividad")) e.productividad();
        else e.aviso = "“" + dicho + "”: eso necesita tu teléfono";
    }

    /** Por nombre, Maps arranca la ruta y ademas tiene mapas descargados. Waze solo si lo pides y hay internet. */
    static boolean usarGoogle(boolean pidioMaps, String dicho, boolean red) { return pidioMaps || !red || !dicho.toLowerCase(Locale.ROOT).contains("waze"); }
}
