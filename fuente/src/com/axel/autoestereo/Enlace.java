package com.axel.autoestereo;

import org.json.JSONObject;

import java.net.InetAddress;
import java.net.InterfaceAddress;
import java.net.NetworkInterface;
import java.security.KeyPair;
import java.security.SecureRandom;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

/** La conexion privada con Alexia: por la red local, sin internet y sin Bluetooth. Se reconecta sola. Habla igual que la app anterior del estereo. */
final class Enlace implements Runnable {
    interface Casa {
        String leer(String k);
        void guardar(String k, String v);
        List<String> claves();
        /** Lugares donde vale la pena preguntar directo: el que da la zona WiFi y los ultimos usados. */
        List<String> directas();
        /** Entra a la red privada que hace el telefono. Puede tardar. null: no se pudo. */
        Red.Telefono unir(String id);
        /** Lo que se le cuenta a Alexia del estereo: &s=1&f=0&n=... */
        String cuento();
        void estado(JSONObject j);
        void orden(String o);
        void destino(String d);
        void perdido();
    }
    static final int BUSCANDO = 0, ELEGIR = 1, PERMISO = 2, LISTO = 3;
    private final Casa c;
    private final int faro;
    volatile int fase = BUSCANDO;
    volatile String nombre = "", numero = "";
    volatile List<Red.Telefono> vistos = new ArrayList<Red.Telefono>();
    private volatile Red.Telefono elegido;
    private volatile boolean vivo = true;
    private volatile String direccion = "", llave = "";
    private long hazn, voz, redPedida;
    private String abierto = "";
    private final ExecutorService manda = Executors.newSingleThreadExecutor();
    private volatile String rechazo = "";
    private long rechazoHasta;
    private Thread hilo;

    Enlace(Casa c, int faro) { this.c = c; this.faro = faro; }
    void arrancar() { hilo = new Thread(this, "enlace"); hilo.setDaemon(true); hilo.start(); }
    void cerrar() { vivo = false; if (hilo != null) hilo.interrupt(); manda.shutdownNow(); }
    void elegir(Red.Telefono t) { rechazo = ""; elegido = t; }
    List<Red.Telefono> buscarTodos() { return new ArrayList<Red.Telefono>(Red.buscar(avisos(), c.directas(), 2500, faro).values()); }

    @Override public void run() {
        int nada = 0;
        while (vivo) try {
            Red.Telefono t = encontrar();
            if (t != null) { nada = 0; usar(t); continue; }
            if (fase == LISTO) fase = BUSCANDO;
            Thread.sleep(fase == ELEGIR ? 1000 : ++nada < 30 ? 2500 : 8000);
        } catch (InterruptedException e) { if (!vivo) return; }
        catch (RuntimeException e) { try { Thread.sleep(3000); } catch (InterruptedException x) { return; } }
    }

    private String llave(String id) { return c.leer("llave_" + id); }

    private Red.Telefono encontrar() throws InterruptedException {
        Red.Telefono e = elegido;
        if (e != null) { elegido = null; return e; }
        Map<String, Red.Telefono> l = Red.buscar(avisos(), c.directas(), 1500, faro);
        vistos = new ArrayList<Red.Telefono>(l.values());
        if (elegido != null) { e = elegido; elegido = null; return e; }
        Red.Telefono t = activo(l);
        if (t != null) return t;
        String s = c.leer("siempre");
        if (l.containsKey(s) && !llave(s).isEmpty()) return l.get(s);
        for (Red.Telefono x : l.values()) if (!llave(x.id).isEmpty()) return x;
        if (l.size() == 1) return vistos.get(0).id.equals(rechazo) && System.currentTimeMillis() < rechazoHasta ? null : vistos.get(0);
        if (l.size() > 1) { fase = ELEGIR; return null; }
        fase = BUSCANDO;
        // Sin red en comun: la red privada del telefono. Primero el de siempre.
        List<String> ids = new ArrayList<String>();
        for (String k : c.claves()) if (k.startsWith("rp_red_") && !llave(k.substring(7)).isEmpty()) { if (k.substring(7).equals(s)) ids.add(0, s); else ids.add(k.substring(7)); }
        for (String i : ids) { t = c.unir(i); if (t != null) return t; }
        return null;
    }
    /** De los telefonos ya permitidos, el que tiene a Alexia activa. */
    private Red.Telefono activo(Map<String, Red.Telefono> l) {
        Red.Telefono r = null;
        String s = c.leer("siempre");
        for (Red.Telefono t : l.values()) {
            String k = llave(t.id);
            if (k.isEmpty() || r != null && !t.id.equals(s)) continue;
            try {
                Red.Resultado x = Red.pedir("GET", t.direccion, "/estado", k);
                if (x.codigo == 200 && new JSONObject(x.cuerpo).optBoolean("activa", true)) r = t;
            } catch (Exception e) { /* ese no contesta */ }
        }
        return r;
    }

    private void usar(Red.Telefono t) throws InterruptedException {
        nombre = t.nombre; direccion = t.direccion; llave = llave(t.id);
        redPedida = 0; voz = 0;
        int cortes = 0, no = 0;
        long otro = 0;
        try {
            if (llave.isEmpty() && !permiso(t)) { rechazo = t.id; rechazoHasta = System.currentTimeMillis() + 300000; return; } // no se le insiste al telefono
            while (vivo && elegido == null) {
                try {
                    Red.Resultado r = Red.pedir("GET", direccion, "/estado?app=2&w=1" + c.cuento(), llave);
                    if (r.codigo == 401) { if (++no >= 2) { c.guardar("llave_" + t.id, ""); return; } Thread.sleep(500); continue; }
                    if (r.codigo != 200) throw new java.io.IOException("codigo");
                    no = 0; cortes = 0;
                    JSONObject j = new JSONObject(r.cuerpo);
                    if (fase != LISTO) {
                        fase = LISTO;
                        c.guardar("siempre", t.id);
                        if (!direccion.equals("192.168.49.1:8787")) c.guardar("dir_" + t.id, direccion);
                    }
                    leer(t.id, j);
                    // Este telefono quedo en pausa: el estereo se pasa solo al que tenga a Alexia activa.
                    if (!j.optBoolean("activa", true) && System.currentTimeMillis() > otro) {
                        otro = System.currentTimeMillis() + 4000;
                        Map<String, Red.Telefono> l = Red.buscar(avisos(), new ArrayList<String>(), 900, faro);
                        l.remove(t.id);
                        Red.Telefono x = activo(l);
                        if (x != null) { elegido = x; return; }
                    }
                    Thread.sleep(j.optInt("modo") != 0 ? 400 : 700);
                } catch (InterruptedException e) { throw e; }
                catch (Exception e) { if (++cortes >= 4) return; Thread.sleep(700); }
            }
        } finally { if (fase != ELEGIR) fase = BUSCANDO; numero = ""; llave = ""; c.perdido(); }
    }

    private void leer(String id, JSONObject j) {
        c.estado(j);
        // Alexia manda su voz para que suene aqui. Esta app no habla: se le contesta en seguida que la diga el telefono.
        long v = j.optLong("voz");
        if (v != 0 && v != voz) mandar("vozmal" + v);
        voz = v;
        // Cada orden trae su numero y se cumple una sola vez.
        long n = j.optLong("hazn");
        if (n != 0 && n != hazn) { hazn = n; String z = j.optString("haz"); if (!z.isEmpty()) c.orden(z); }
        String d = j.optString("destino");
        if (d.isEmpty()) abierto = "";
        else if (!d.equals(abierto) && Mapas.leer(d) != null) { abierto = d; c.destino(d); mandar("visto"); }
        if (j.optInt("rp") == 1 && c.leer("rp_red_" + id).isEmpty() && !j.optString("pub").isEmpty() && System.currentTimeMillis() - redPedida > 60000) { redPedida = System.currentTimeMillis(); pedirRed(id, j.optString("pub")); }
    }

    /** La clave de la red privada del telefono llega cifrada y se guarda. */
    private void pedirRed(String id, String pub) {
        try {
            KeyPair m = Cifra.nueva();
            byte[] k = Cifra.comun(m, pub, llave);
            Red.Resultado z = Red.pedir("POST", direccion, "/privado?k=" + Cifra.publica(m) + "&d=" + Cifra.cerrar(k, "{\"a\":\"red\"}"), llave);
            if (z.codigo != 200) return;
            JSONObject x = new JSONObject(Cifra.abrir(k, new JSONObject(z.cuerpo).getString("d")));
            if (!buenos(x.optString("red"), x.optString("clave"))) return;
            c.guardar("rp_clave_" + id, x.optString("clave"));
            c.guardar("rp_red_" + id, x.optString("red"));
        } catch (Exception e) { /* se vuelve a pedir al minuto */ }
    }
    static boolean buenos(String red, String clave) { return red.matches("DIRECT-[A-Za-z0-9]{2}[A-Za-z0-9-]{0,22}") && clave.matches("[0-9a-f]{24}"); }

    private void mandar(final String o) {
        final String d = direccion, k = llave;
        try { manda.execute(new Runnable() { @Override public void run() { for (int i = 0; i < 3; i++) try { if (Red.pedir("POST", d, "/orden?o=" + o, k).codigo > 0) return; } catch (Exception e) { /* otra vez */ } } }); } catch (RuntimeException e) { /* cerrando */ }
    }

    private boolean permiso(Red.Telefono t) throws InterruptedException {
        byte[] b = new byte[16];
        new SecureRandom().nextBytes(b);
        StringBuilder s = new StringBuilder();
        for (byte x : b) s.append(String.format("%02x", x & 255));
        numero = Red.numero(s.toString());
        fase = PERMISO;
        for (int i = 0; i < 100 && vivo && elegido == null; i++) {
            try {
                String k = Red.emparejar(t.direccion, s.toString(), "Auto Estéreo");
                if (k != null) {
                    if (!k.matches("[0-9a-f]{32}")) return false;
                    llave = k;
                    c.guardar("llave_" + t.id, k);
                    return true;
                }
            } catch (Exception e) { if (i > 5 && i % 5 == 0) return false; }
            Thread.sleep(1200);
        }
        return false;
    }

    private static List<InetAddress> avisos() {
        List<InetAddress> r = new ArrayList<InetAddress>();
        try {
            r.add(InetAddress.getByName("255.255.255.255"));
            for (NetworkInterface n : Collections.list(NetworkInterface.getNetworkInterfaces())) if (n.isUp() && !n.isLoopback())
                for (InterfaceAddress a : n.getInterfaceAddresses()) if (a.getBroadcast() != null) r.add(a.getBroadcast());
        } catch (Exception e) { /* con lo que haya */ }
        return r;
    }
}
