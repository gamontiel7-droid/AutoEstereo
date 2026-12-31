package com.axel.autoestereo;

import android.app.Notification;
import android.app.NotificationChannel;
import android.app.NotificationManager;
import android.app.PendingIntent;
import android.app.Service;
import android.content.Context;
import android.content.Intent;
import android.content.SharedPreferences;
import android.media.AudioManager;
import android.net.ConnectivityManager;
import android.net.DhcpInfo;
import android.net.NetworkInfo;
import android.net.Uri;
import android.net.wifi.WifiManager;
import android.os.Build;
import android.os.Handler;
import android.os.IBinder;
import android.os.Looper;
import android.os.PowerManager;
import android.os.SystemClock;
import android.provider.Settings;

import org.json.JSONObject;

import java.net.URLEncoder;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;

/** Recibe lo que ordena Alexia y lo hace en el estereo: musica, radio y mapa. Nada mas. */
public final class Servicio extends Service implements Enlace.Casa {
    static final String VIEJA = "com.axel.alexia.estereo";
    static volatile Servicio actual;
    Enlace enlace;
    Musica musica;
    Spotify spotify;
    Radio radio;
    volatile int llamada;
    volatile String aviso = "";
    private long avisoHora, otraVersion;
    private volatile String cuento = "&s=0&f=0&n=";
    private String nombres;
    private String pendiente = "";
    private String mapa = "";
    private boolean veia = true;
    private Entrar entrar;
    private AudioManager audio;
    private WifiManager.WifiLock wifi;
    private WifiManager.MulticastLock multi;
    private PowerManager.WakeLock cpu;
    private final Handler h = new Handler(Looper.getMainLooper());

    static SharedPreferences p(Context c) { return c.getSharedPreferences("auto", MODE_PRIVATE); }
    static void encender(Context c) { Intent i = new Intent(c, Servicio.class); if (Build.VERSION.SDK_INT >= 26) c.startForegroundService(i); else c.startService(i); }
    static boolean puede(Context c) { return Build.VERSION.SDK_INT < 23 || Settings.canDrawOverlays(c); }
    static boolean hayRed(Context c) {
        ConnectivityManager m = (ConnectivityManager) c.getSystemService(CONNECTIVITY_SERVICE);
        NetworkInfo n = m == null ? null : m.getActiveNetworkInfo();
        return n != null && n.isConnected();
    }
    static boolean hay(Context c, String paquete) { try { c.getPackageManager().getPackageInfo(paquete, 0); return true; } catch (android.content.pm.PackageManager.NameNotFoundException e) { return false; } }

    @Override public IBinder onBind(Intent i) { return null; }
    @Override public int onStartCommand(Intent i, int f, int n) {
        startForeground(1, nota());
        if (actual == null) {
            actual = this;
            audio = (AudioManager) getSystemService(AUDIO_SERVICE);
            candados();
            int v = p(this).getInt("vol_antes", -1); // se apago con la musica bajita
            if (v >= 0) { p(this).edit().remove("vol_antes").apply(); volumen(v); }
            spotify = new Spotify(this); musica = new Musica(spotify); radio = new Radio(this, h); entrar = new Entrar(this);
            enlace = new Enlace(this, 8788); enlace.arrancar();
            otraVersion = SystemClock.elapsedRealtime() + 40000;
            h.postDelayed(new Runnable() { @Override public void run() { spotify.despertar(); } }, 8000); // que ya este listo cuando se pida
            h.post(tic);
        }
        return START_STICKY;
    }
    @Override public void onDestroy() {
        actual = null; h.removeCallbacksAndMessages(null); subir();
        if (enlace != null) enlace.cerrar();
        if (radio != null) radio.parar();
        if (spotify != null) spotify.soltar();
        if (entrar != null) entrar.salir();
        try { if (wifi != null) wifi.release(); if (multi != null) multi.release(); if (cpu != null) cpu.release(); } catch (RuntimeException e) { /* ya */ }
        super.onDestroy();
    }
    /** El estereo va enchufado al coche: el WiFi no se duerme, para no perder al telefono. */
    private void candados() {
        try {
            WifiManager w = (WifiManager) getApplicationContext().getSystemService(WIFI_SERVICE);
            wifi = w.createWifiLock(WifiManager.WIFI_MODE_FULL_HIGH_PERF, "autoestereo"); wifi.setReferenceCounted(false); wifi.acquire();
            multi = w.createMulticastLock("autoestereo"); multi.setReferenceCounted(false); multi.acquire();
            cpu = ((PowerManager) getSystemService(POWER_SERVICE)).newWakeLock(PowerManager.PARTIAL_WAKE_LOCK, "autoestereo:cpu"); cpu.setReferenceCounted(false); cpu.acquire();
        } catch (RuntimeException e) { /* algunos equipos no lo permiten */ }
    }
    private Notification nota() {
        Notification.Builder b;
        if (Build.VERSION.SDK_INT >= 26) {
            ((NotificationManager) getSystemService(NOTIFICATION_SERVICE)).createNotificationChannel(new NotificationChannel("activa", "Conexión con Alexia", NotificationManager.IMPORTANCE_LOW));
            b = new Notification.Builder(this, "activa");
        } else b = new Notification.Builder(this);
        return b.setSmallIcon(R.drawable.ic_nota).setContentTitle("Auto Estéreo").setContentText("Esperando órdenes de Alexia").setOngoing(true)
                .setContentIntent(PendingIntent.getActivity(this, 0, new Intent(this, Principal.class), Build.VERSION.SDK_INT >= 23 ? PendingIntent.FLAG_IMMUTABLE : 0)).build();
    }

    private final Runnable tic = new Runnable() { @Override public void run() {
        try {
            musica.tic();
            radio.tic();
            if (radio.fuente == Radio.INTERNA && spotify.suena() == 1) radio.fuente = Radio.NADA; // Alexia puso Spotify encima de la radio
            contar();
            if (!aviso.isEmpty() && SystemClock.elapsedRealtime() - avisoHora > 12000 && !musica.trabajando()) aviso = "";
            if (SystemClock.elapsedRealtime() > otraVersion) { otraVersion = SystemClock.elapsedRealtime() + (Actualizador.nueva == 0 ? 5 * 60000L : 3 * 3600000L); Actualizador.buscar(Servicio.this, false); }
            if (!pendiente.isEmpty() && (Principal.visible || puede(Servicio.this))) { String d = pendiente; pendiente = ""; navegar(d); }
        } catch (RuntimeException e) { /* un tropiezo no detiene al vigilante */ }
        h.postDelayed(this, 1000);
    } };
    void decir(String a) { aviso = a; avisoHora = SystemClock.elapsedRealtime(); }

    // ---------- Lo que ordena Alexia ----------

    @Override public void orden(final String z) { h.post(new Runnable() { @Override public void run() { try { hacer(z); } catch (RuntimeException e) { decir("No se pudo"); } contar(); } }); }
    void hacer(String z) {
        if (z.startsWith("p:")) { String q = z.substring(2).trim(), r = Emisoras.pide(q); if (q.isEmpty()) sonar(); else if (r != null) radio.poner(r); else { alSpotify(); decir("Va " + q); musica.buscar(q); } }
        else if (z.startsWith("d:")) { String u = z.substring(2); if (u.startsWith("spotify:")) p(this).edit().putString("sin_red", u).apply(); alSpotify(); decir("Va lo descargado"); musica.uri(p(this).getString("sin_red", "spotify:collection:tracks")); }
        else if (z.equals("r") || z.startsWith("r:")) { String n = z.length() > 2 ? z.substring(2).trim() : ""; if (n.equals("parar")) radio.parar(); else radio.poner(n); }
        else if (z.equals("m:seguir")) sonar();
        else if (z.equals("m:pausa")) alternar();
        else if (z.equals("m:parar")) callar();
        else if (z.equals("m:siguiente")) salto(1);
        else if (z.equals("m:anterior")) salto(-1);
        else if (z.equals("m:despierta")) spotify.despertar();
        else if (z.equals("m:abre") || z.equals("spotify")) musica.abre(); // si ya esta abierto no se vuelve a abrir
        else if (z.equals("sube") || z.equals("baja")) volumen(z.equals("sube"));
        else if (z.equals("destraba")) destraba();
        else if (z.equals("waze")) abrir(Mapas.WAZE, "Waze");
        else if (z.equals("maps")) abrir(Mapas.MAPS, "Google Maps");
        else if (z.equals("menu")) lanzar(new Intent(this, Principal.class));
        else if (z.equals("actualiza")) { lanzar(new Intent(this, Principal.class)); Actualizador.buscar(this, true); }
        else if (z.startsWith("wifi:")) red(z.substring(5));
    }
    private boolean eraRadio; // lo ultimo que se pauso fue una estacion por internet
    private void alSpotify() { eraRadio = false; if (radio.fuente != Radio.NADA) radio.parar(); if (!spotify.instalado()) decir("Este estéreo no tiene Spotify"); }
    void sonar() { if (radio.fuente == Radio.INTERNET) return; if (eraRadio) { eraRadio = false; radio.reanudar(); return; } ponSpotify(); }
    void ponSpotify() { alSpotify(); decir("Poniendo tu música…"); musica.play(); }
    void callar() { eraRadio = radio.fuente == Radio.INTERNET; if (radio.fuente != Radio.NADA) radio.parar(); musica.pausa(); decir("En pausa"); }
    void alternar() { if (radio.fuente == Radio.INTERNET) callar(); else if (radio.fuente == Radio.INTERNA) sonar(); else if (musica.trabajando() || spotify.suena() == 1) callar(); else sonar(); }
    void salto(int d) { if (radio.salto(d)) return; musica.salto(d > 0 ? "siguiente" : "anterior"); decir("Listo"); }
    boolean sonando() { return radio.suena() || spotify.suena() == 1; }
    String titulo() { return radio.fuente != Radio.NADA ? radio.nombre() : spotify.titulo(); }

    @Override public void destino(final String d) { h.post(new Runnable() { @Override public void run() { navegar(d); } }); }
    void navegar(String d) {
        String[] a = Mapas.leer(d);
        if (a == null) return;
        if (Build.VERSION.SDK_INT >= 29 && !Principal.visible && !puede(this)) { pendiente = d; decir("Llegó una dirección. Falta el permiso para abrirla sola."); return; }
        for (String[] x : new String[][]{a, Mapas.otra(a)}) if (x != null && getPackageManager().getLaunchIntentForPackage(x[0]) != null)
            try { lanzar(new Intent(Intent.ACTION_VIEW, Uri.parse(x[1])).setPackage(x[0])); mapa = x[0]; veia = false; decir("Listo, navegando"); return; } catch (RuntimeException e) { /* se prueba con la otra */ }
        decir("No pude abrir el mapa. Revisa que Waze esté instalado.");
    }
    void lanzar(Intent i) { startActivity(i.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)); }
    void abrir(String paquete, String nombre) {
        Intent i = getPackageManager().getLaunchIntentForPackage(paquete);
        if (i == null) { decir(nombre + " no está instalado en el estéreo"); return; }
        try { lanzar(i); if (paquete.equals(Mapas.WAZE) || paquete.equals(Mapas.MAPS)) mapa = paquete; } catch (RuntimeException e) { decir("No pude abrir " + nombre); }
    }
    /** Antes de abrir Spotify se apunta que se estaba viendo, para regresar ahi. */
    void apuntar() { veia = Principal.visible || mapa.isEmpty(); }
    void regresar() { try { if (veia) lanzar(new Intent(this, Principal.class)); else abrir(mapa, "Waze"); } catch (RuntimeException e) { /* se queda donde esta */ } }

    /** Alexia avisa en que red abierta esta el telefono, para que el estereo tenga el mismo internet. */
    private void red(String ssid) {
        if (Build.VERSION.SDK_INT < 29 || ssid.isEmpty() || ssid.equals(p(this).getString("wifi_sig", ""))) return;
        WifiManager w = (WifiManager) getApplicationContext().getSystemService(WIFI_SERVICE);
        p(this).edit().putString("wifi_sig", ssid).apply();
        List<android.net.wifi.WifiNetworkSuggestion> l = new ArrayList<android.net.wifi.WifiNetworkSuggestion>();
        l.add(new android.net.wifi.WifiNetworkSuggestion.Builder().setSsid(ssid).build());
        w.removeNetworkSuggestions(l); w.addNetworkSuggestions(l);
    }

    // ---------- Volumen ----------

    void volumen(boolean sube) {
        int v = p(this).getInt("vol_antes", -1), k = AudioManager.STREAM_MUSIC;
        if (v >= 0) { p(this).edit().putInt("vol_antes", Math.max(0, Math.min(audio.getStreamMaxVolume(k), v + (sube ? 2 : -2)))).apply(); decir("Listo"); return; } // Alexia esta oyendo: se aplica al terminar
        for (int i = 0; i < 2; i++) try { audio.adjustStreamVolume(k, sube ? AudioManager.ADJUST_RAISE : AudioManager.ADJUST_LOWER, AudioManager.FLAG_SHOW_UI); } catch (RuntimeException e) { decir("Este estéreo no me deja mover su volumen"); return; }
        decir("Volumen " + audio.getStreamVolume(k) + " de " + audio.getStreamMaxVolume(k));
    }
    private void volumen(int v) { try { audio.setStreamVolume(AudioManager.STREAM_MUSIC, v, 0); } catch (RuntimeException e) { /* el estereo no lo deja */ } }
    private void destraba() {
        int k = AudioManager.STREAM_MUSIC;
        try {
            if (Build.VERSION.SDK_INT >= 23) audio.adjustStreamVolume(k, AudioManager.ADJUST_UNMUTE, 0);
            int max = audio.getStreamMaxVolume(k);
            if (audio.getStreamVolume(k) * 6 < max) audio.setStreamVolume(k, Math.round(max * .4f), AudioManager.FLAG_SHOW_UI);
        } catch (RuntimeException e) { decir("Este estéreo no me deja mover su volumen"); }
    }
    /** Mientras Alexia oye o habla en el telefono, aqui solo se le baja a la musica. No se pausa: pausarla era lo que la dejaba muda. */
    private void bajar(int porciento) {
        if (p(this).getInt("vol_antes", -1) >= 0 || !sonando()) return;
        int v = audio.getStreamVolume(AudioManager.STREAM_MUSIC), n = Math.max(1, Math.round(v * porciento / 100f));
        if (n >= v) return;
        p(this).edit().putInt("vol_antes", v).apply();
        volumen(n);
    }
    private void subir() { int v = audio == null ? -1 : p(this).getInt("vol_antes", -1); if (v < 0) return; p(this).edit().remove("vol_antes").apply(); volumen(v); }

    // ---------- Lo que necesita la conexion ----------

    private void contar() { cuento = "&s=" + (sonando() || musica.aCargo() || radio.fuente == Radio.INTERNET ? 1 : 0) + "&f=0&n=" + nombres(); }
    /** Como puede llamarse este estereo en Spotify, para que Alexia lo reconozca. */
    private String nombres() {
        if (nombres != null) return nombres;
        StringBuilder n = new StringBuilder();
        String[] l = {null, null, Build.MODEL, Build.MANUFACTURER + " " + Build.MODEL, Build.BRAND + " " + Build.MODEL, Build.DEVICE};
        try { l[0] = Settings.Global.getString(getContentResolver(), "device_name"); } catch (RuntimeException e) { /* no lo tiene */ }
        try { l[1] = Settings.Secure.getString(getContentResolver(), "bluetooth_name"); } catch (RuntimeException e) { /* no lo deja ver */ }
        for (String x : l) if (x != null && !x.trim().isEmpty() && ("|" + n + "|").indexOf("|" + x.trim() + "|") < 0) n.append(n.length() == 0 ? "" : "|").append(x.trim().replace("|", " "));
        try { nombres = URLEncoder.encode(n.length() > 290 ? n.substring(0, 290) : n.toString(), "UTF-8"); } catch (java.io.UnsupportedEncodingException e) { nombres = ""; }
        return nombres;
    }
    @Override public String cuento() { return cuento; }
    @Override public String leer(String k) { return p(this).getString(k, ""); }
    @Override public void guardar(String k, String v) { if (v.isEmpty()) p(this).edit().remove(k).apply(); else p(this).edit().putString(k, v).apply(); }
    @Override public List<String> claves() { return new ArrayList<String>(p(this).getAll().keySet()); }
    @Override public Red.Telefono unir(String id) { return entrar.unir(id); }
    @Override public List<String> directas() {
        List<String> r = new ArrayList<String>();
        WifiManager w = (WifiManager) getApplicationContext().getSystemService(WIFI_SERVICE);
        DhcpInfo d = w == null ? null : w.getDhcpInfo();
        if (d != null && d.gateway != 0) r.add((d.gateway & 255) + "." + (d.gateway >> 8 & 255) + "." + (d.gateway >> 16 & 255) + "." + (d.gateway >> 24 & 255) + ":8787");
        for (Map.Entry<String, ?> x : p(this).getAll().entrySet()) if (x.getKey().startsWith("dir_") && !r.contains(String.valueOf(x.getValue())) && r.size() < 4) r.add(String.valueOf(x.getValue()));
        return r;
    }
    @Override public void estado(JSONObject j) {
        final int modo = j.optInt("modo"), fondo = j.optInt("fondo", 20);
        final boolean platica = j.optBoolean("platica") || j.optBoolean("bajito");
        llamada = j.optInt("llamada");
        h.post(new Runnable() { @Override public void run() { if (actual == null) return; if (modo != 0 || platica) bajar(platica ? Math.max(5, Math.min(60, fondo)) : 15); else subir(); } });
    }
    @Override public void perdido() { llamada = 0; h.post(new Runnable() { @Override public void run() { subir(); } }); }
}
