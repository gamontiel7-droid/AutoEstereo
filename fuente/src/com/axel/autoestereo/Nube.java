package com.axel.autoestereo;

import org.json.JSONObject;

import java.net.InetAddress;
import java.net.ServerSocket;
import java.net.Socket;
import java.net.URLDecoder;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

/** La conexion oficial con la cuenta de Spotify (la app "Spoty Axel"): busca y toca en ESTE estereo sin abrir su pantalla. Nunca toca en otro aparato. */
final class Nube {
    interface Casa { String[] nombres(); /** Aqui se oye musica. */ boolean ruido(); void entro(boolean bien, String dice); }
    final SpotifyWeb web;
    private final SpotifyWeb.Almacen a;
    private final Casa c;
    private final ExecutorService ex = Executors.newSingleThreadExecutor();
    private volatile ServerSocket puerta;
    volatile String aparato = "", titulo = "", falla = "";
    /** Spotify ve a este estereo ahora. */
    volatile boolean aqui;
    volatile long va, dura, vaEn;
    private volatile boolean toca, mirando;
    private volatile String busca = "";
    private volatile long buscaEn = -99999, proximo;
    Nube(SpotifyWeb.Almacen a, Casa c) { this.a = a; this.c = c; web = new SpotifyWeb(a); aparato = a.leer("sp_este"); }
    private static long ya() { return System.nanoTime() / 1000000; }
    boolean conectada() { return web.conectado(); }
    boolean sabeCual() { return !aparato.isEmpty(); }
    void cerrar() { ex.shutdownNow(); cerrarPuerta(); }
    private void cerrarPuerta() { ServerSocket s = puerta; puerta = null; if (s != null) try { s.close(); } catch (java.io.IOException e) { /* ya */ } }

    // ---------- Entrar una vez: la contrasena solo la ve Spotify, en el navegador ----------
    String entrar() throws Exception {
        cerrarPuerta();
        final ServerSocket s = new ServerSocket(SpotifyWeb.PUERTO, 5, InetAddress.getByName("127.0.0.1"));
        s.setSoTimeout(600000);
        puerta = s;
        Thread t = new Thread(new Runnable() { @Override public void run() { esperar(s); } }, "spotify");
        t.setDaemon(true); t.start();
        return web.direccionEntrar(SpotifyWeb.PUERTO);
    }
    private void esperar(ServerSocket s) {
        try {
            while (puerta == s) {
                Socket k = s.accept();
                try {
                    k.setSoTimeout(5000);
                    String l = new java.io.BufferedReader(new java.io.InputStreamReader(k.getInputStream(), "UTF-8")).readLine();
                    if (l == null || !l.startsWith("GET /callback?")) { responde(k, "404 Not Found", ""); continue; }
                    Map<String, String> q = new LinkedHashMap<String, String>();
                    for (String x : l.split(" ")[1].substring(10).split("&")) { int i = x.indexOf('='); if (i > 0) q.put(x.substring(0, i), URLDecoder.decode(x.substring(i + 1), "UTF-8")); }
                    boolean bien = false; String dice;
                    try { web.terminarEntrada(q.get("code"), q.get("state")); bien = true; dice = "Listo. Spotify ya está conectado."; } catch (Exception e) { dice = q.containsKey("error") ? "No se dio el permiso." : e.getMessage(); }
                    responde(k, "200 OK", dice);
                    c.entro(bien, dice);
                    if (bien) { proximo = 0; cerrarPuerta(); return; }
                } finally { k.close(); }
            }
        } catch (java.io.IOException e) { /* se cerro o nadie entro */ } finally { if (puerta == s) cerrarPuerta(); }
    }
    private static void responde(Socket k, String c, String t) throws java.io.IOException {
        byte[] b = ("<!doctype html><meta charset=utf-8><meta name=viewport content='width=device-width'><body style='font:28px sans-serif;background:#0b1220;color:#fff;text-align:center;padding:40px'>" + t.replace("<", "") + "<p>Regresa a Auto Estéreo.").getBytes("UTF-8");
        k.getOutputStream().write(("HTTP/1.1 " + c + "\r\nContent-Type: text/html; charset=utf-8\r\nContent-Length: " + b.length + "\r\nConnection: close\r\n\r\n").getBytes("UTF-8")); k.getOutputStream().write(b); k.getOutputStream().flush();
    }

    // ---------- Cual de los aparatos es este ----------
    Map<String, String> aparatos() throws Exception { return web.mapa(); }
    void elegir(String id) { aparato = id; a.guardar("sp_este", id); proximo = 0; }
    /** Solo por nombre igual y sin repetirse: si hay duda, mejor preguntar que tocar en el telefono. */
    static String cual(Map<String, String> m, String[] nombres) {
        String r = "";
        for (Map.Entry<String, String> x : m.entrySet()) for (String n : nombres) if (n != null && n.trim().length() > 2 && n.trim().equalsIgnoreCase(x.getValue().trim())) { if (!r.isEmpty() && !r.equals(x.getKey())) return ""; r = x.getKey(); }
        return r;
    }
    private boolean ubicar() throws Exception {
        Map<String, String> m = web.mapa();
        if (aparato.isEmpty() || !m.containsKey(aparato)) { String q = cual(m, c.nombres()); if (!q.isEmpty()) elegir(q); }
        return aqui = !aparato.isEmpty() && m.containsKey(aparato);
    }

    /** Cada rato, mientras haga falta: que suena y por donde va. */
    void mirar(boolean seguido) {
        long t = ya();
        if (!conectada() || mirando || t < proximo) return;
        proximo = t + (seguido ? 6000 : 45000); mirando = true;
        correr(new Tarea() { @Override public void haz() throws Exception {
            try {
                JSONObject j = web.estado(), d = j == null ? null : j.optJSONObject("device"), x = j == null ? null : j.optJSONObject("item");
                boolean mio = d != null && d.optString("id").equals(aparato) && !aparato.isEmpty();
                if (mio) aqui = true; else ubicar();
                toca = mio && j.optBoolean("is_playing");
                if (mio && x != null) { org.json.JSONArray l = x.optJSONArray("artists"); titulo = x.optString("name") + (l == null || l.length() == 0 ? "" : ", " + l.optJSONObject(0).optString("name")); dura = x.optLong("duration_ms"); va = j.optLong("progress_ms"); vaEn = ya(); }
                falla = "";
            } finally { mirando = false; }
        } });
    }
    long va() { return vaEn == 0 ? 0 : va + (toca ? ya() - vaEn : 0); }

    /** Busca y toca aqui. La misma orden repetida no se hace dos veces. Falso: no se puede por este camino. */
    boolean buscar(final String que) {
        if (!conectada()) return false;
        long t = ya();
        if (que.equals(busca) && t - buscaEn < 20000) return true;
        busca = que; buscaEn = t;
        correr(new Tarea() { @Override public void haz() throws Exception {
            try {
                if (!ubicar()) { buscaEn = ya() - 17000; falla = aparato.isEmpty() ? "Falta elegir cuál es este estéreo en Spotify" : "Spotify todavía no ve a este estéreo"; return; }
                SpotifyWeb.Eleccion e = web.elegir(que, false);
                if (!que.equals(busca)) return; // ya pidio otra
                if (e == null) { falla = "No encontré " + que; return; }
                web.tocar(e, aparato);
                titulo = e.nombre; falla = ""; proximo = ya() + 3000;
            } catch (Exception x) { buscaEn = -99999; throw x; }
        } });
        return true;
    }
    /** play, pause, next, previous, solo en este estereo. */
    boolean mandar(final String cual) {
        if (!conectada() || !aqui || aparato.isEmpty()) return false;
        correr(new Tarea() { @Override public void haz() throws Exception { web.mando(cual, aparato); proximo = ya() + 1200; } });
        return true;
    }
    void olvida() { busca = ""; }
    private interface Tarea { void haz() throws Exception; }
    private void correr(final Tarea t) { try { ex.execute(new Runnable() { @Override public void run() { try { t.haz(); } catch (SpotifyWeb.Falla e) { falla = e.getMessage(); if (e.codigo == 404) aqui = false; if (e.codigo == 429) proximo = ya() + 60000; } catch (Exception e) { falla = "No hubo internet para Spotify"; } } }); } catch (RuntimeException e) { mirando = false; } }
}
