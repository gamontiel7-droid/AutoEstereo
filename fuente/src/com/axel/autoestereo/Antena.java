package com.axel.autoestereo;

import android.content.Context;
import android.content.SharedPreferences;
import android.net.wifi.ScanResult;
import android.net.wifi.WifiConfiguration;
import android.net.wifi.WifiInfo;
import android.net.wifi.WifiManager;
import android.os.Handler;
import android.os.SystemClock;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

/** Cuando el estereo se queda sin internet, busca las redes ABIERTAS de alrededor y se pasa a la mas potente que si navegue.
 *  Nunca entra a una red con contraseña, no llena registros, y no suelta al telefono por irse a otra red. */
final class Antena {
    static final int ESPERA = 25000, PRUEBA = 22000, CASTIGO = 10 * 60000, MINIMO = -78;
    private final Enlazado e;
    private final Map<String, Long> malas = new HashMap<String, Long>();
    private long sinDesde, proximo, barrido = -99999, probando;
    private String puesta = ""; // la red gratis en la que se entro
    private int idPuesta = -1;
    Antena(Enlazado e) { this.e = e; puesta = Enlazado.p(e).getString("gratis_red", ""); idPuesta = Enlazado.p(e).getInt("gratis_id", -1); }

    /** Sin candado: abierta para cualquiera. */
    static boolean abierta(String capacidades) { return !(capacidades == null ? "" : capacidades.toUpperCase(Locale.ROOT)).matches(".*(?:WEP|WPA|PSK|EAP|SAE|RSN).*"); }
    /** De las que se ven {nombre, senal}, la mas potente que no haya fallado hace poco. "" si ninguna sirve. */
    static String mejor(List<Object[]> vistas, Map<String, Long> malas, long ahora) {
        String r = ""; int n = MINIMO - 1;
        for (Object[] x : vistas) {
            String s = (String) x[0]; int k = (Integer) x[1]; Long m = malas.get(s);
            if (s == null || s.trim().isEmpty() || k <= n || m != null && ahora < m) continue;
            r = s; n = k;
        }
        return r;
    }
    static boolean activa(Context c) { return Enlazado.p(c).getBoolean("wifi_auto", true); }
    boolean enGratis() { return !puesta.isEmpty() && puesta.equals(actual()); }

    private WifiManager wifi() { return (WifiManager) e.getApplicationContext().getSystemService(Context.WIFI_SERVICE); }
    private static String limpio(String s) { return s == null ? "" : s.replaceAll("^\"|\"$", ""); }
    private String actual() { try { WifiInfo i = wifi().getConnectionInfo(); return i == null || i.getNetworkId() < 0 ? "" : limpio(i.getSSID()); } catch (RuntimeException x) { return ""; } }

    /** Se llama seguido; trabaja cada 5 segundos. */
    void tic() {
        long t = SystemClock.elapsedRealtime();
        if (t < proximo) return;
        proximo = t + 5000;
        if (!activa(e) || !e.conGps()) return;
        WifiManager w = wifi();
        if (w == null || !w.isWifiEnabled()) return;
        boolean hay = Solo.internet(e) && Senal.estado != Senal.SIN;
        if (probando > 0) {
            if (puesta.equals(actual()) && hay && (Senal.estado == Senal.BUENA || Senal.estado == Senal.LENTA)) { probando = 0; sinDesde = 0; e.solo.avisar("Internet por WiFi gratis: " + puesta); return; }
            if (t - probando < PRUEBA) { Senal.pronto(); return; }
            // No conecto, o pide registrarse: esa no sirve por un rato.
            malas.put(puesta, t + CASTIGO); probando = 0; dejar(w);
            return;
        }
        if (hay) { sinDesde = 0; if (e.libreDeRed() && enGratis() && t - barrido > 60000) { barrido = t; w.startScan(); if (propiaCerca(w)) dejar(w); } return; }
        // Con el telefono en la misma red no se mueve: perderlo seria peor que quedarse sin internet.
        if (!e.libreDeRed()) { sinDesde = 0; return; }
        if (sinDesde == 0) { sinDesde = t; return; }
        if (t - sinDesde < ESPERA) return;
        if (t - barrido > 35000) { barrido = t; w.startScan(); return; } // se lee en la siguiente vuelta
        if (!enGratis() && !actual().isEmpty() && propiaCerca(w) && t - sinDesde < 60000) return; // primero la oportunidad a la red de Axel
        List<Object[]> l = new ArrayList<Object[]>();
        for (ScanResult s : w.getScanResults()) if (abierta(s.capabilities)) l.add(new Object[]{s.SSID, s.level});
        if (enGratis()) { malas.put(puesta, t + CASTIGO); dejar(w); }
        String s = mejor(l, malas, t);
        if (!s.isEmpty()) entrar(w, s, t);
    }
    private void entrar(WifiManager w, String s, long t) {
        WifiConfiguration c = new WifiConfiguration();
        c.SSID = "\"" + s + "\"";
        c.allowedKeyManagement.set(WifiConfiguration.KeyMgmt.NONE);
        int id = w.addNetwork(c);
        if (id < 0) { malas.put(s, t + CASTIGO); return; }
        puesta = s; idPuesta = id; probando = t;
        Enlazado.p(e).edit().putString("gratis_red", s).putInt("gratis_id", id).apply();
        w.enableNetwork(id, true);
        Senal.pronto();
    }
    /** Olvida la red gratis y deja que Android regrese a las de Axel. */
    private void dejar(WifiManager w) {
        if (idPuesta >= 0) w.removeNetwork(idPuesta);
        idPuesta = -1; puesta = "";
        Enlazado.p(e).edit().remove("gratis_red").remove("gratis_id").apply();
        w.reconnect();
    }
    /** Hay cerca, con buena senal, una red que Axel ya tenia guardada: la de su telefono o su casa. */
    private boolean propiaCerca(WifiManager w) {
        try {
            List<WifiConfiguration> g = w.getConfiguredNetworks();
            if (g == null) return false;
            for (ScanResult s : w.getScanResults()) if (s.level > -72) for (WifiConfiguration c : g) if (c.networkId != idPuesta && limpio(c.SSID).equals(s.SSID)) return true;
        } catch (RuntimeException x) { /* no lo deja ver */ }
        return false;
    }
}
