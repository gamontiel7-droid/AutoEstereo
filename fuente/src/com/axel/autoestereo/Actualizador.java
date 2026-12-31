package com.axel.autoestereo;

import android.app.PendingIntent;
import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;
import android.content.pm.PackageInstaller;
import android.net.Uri;
import android.os.Build;
import android.os.Handler;
import android.os.Looper;

import org.json.JSONObject;

import java.io.ByteArrayOutputStream;
import java.io.File;
import java.io.FileInputStream;
import java.io.FileOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.net.HttpURLConnection;
import java.net.URL;
import java.security.MessageDigest;

/** Busca sola la version nueva en el GitHub de Axel, la baja y la revisa. Android 10 exige que el toque Instalar lo de una persona. */
public final class Actualizador extends BroadcastReceiver {
    static final String REPO = "gamontiel7-droid/AutoEstereo", BASE = "https://raw.githubusercontent.com/" + REPO + "/main/";
    static volatile int nueva = 0;
    static volatile String nombre = "", mensaje = "";
    static volatile boolean lista;
    private static volatile boolean ocupado;
    private static int ofrecida = 0, tocada = 0;
    private static final Handler H = new Handler(Looper.getMainLooper());

    static int actual(Context c) { try { return c.getPackageManager().getPackageInfo(c.getPackageName(), 0).versionCode; } catch (Exception e) { return 0; } }
    static String version(Context c) { try { return c.getPackageManager().getPackageInfo(c.getPackageName(), 0).versionName; } catch (Exception e) { return "?"; } }
    static String boton(Context c) { return ocupado ? "Buscando…" : lista ? "Actualizar a " + nombre : "Versión " + version(c); }

    /** pedido: lo pidio Axel. Si no, trabaja callada. */
    static void buscar(Context c, final boolean pedido) {
        if (ocupado) return;
        ocupado = true;
        if (pedido) mensaje = "Buscando versión nueva…";
        final Context a = c.getApplicationContext();
        new Thread(new Runnable() { @Override public void run() {
            try {
                JSONObject j = new JSONObject(datos());
                String archivo = j.getString("archivo"), huella = j.getString("sha256");
                int n = j.getInt("codigo");
                if (!archivo.matches("[A-Za-z0-9._-]{1,60}\\.apk") || !huella.matches("[0-9a-fA-F]{64}")) throw new IOException("archivo");
                nombre = j.getString("nombre");
                if (n > actual(a)) {
                    File f = Paquete.archivo(a);
                    if (!f.exists() || !huella(leer(new FileInputStream(f), 30 << 20)).equalsIgnoreCase(huella)) {
                        byte[] b = bajar(BASE + archivo, 30 << 20);
                        if (!huella(b).equalsIgnoreCase(huella)) throw new IOException("incompleta");
                        FileOutputStream o = new FileOutputStream(f);
                        try { o.write(b); } finally { o.close(); }
                    }
                    lista = true;
                    mensaje = "Hay versión nueva: " + nombre;
                } else { lista = false; mensaje = pedido ? "Ya tienes la versión más nueva" : ""; }
                nueva = n;
            } catch (Exception e) { if (pedido) mensaje = "No pude buscar. Revisa el internet del estéreo."; }
            ocupado = false;
            if (pedido && lista) H.post(new Runnable() { @Override public void run() { instalar(a); } });
        } }, "version").start();
    }
    /** La ofrece una vez por version, solo cuando se esta viendo la app: nunca encima del mapa. */
    static void ofrecer(Context c) { if (lista && !ocupado && ofrecida != nueva && permiso(c)) { ofrecida = nueva; instalar(c); } }
    static boolean permiso(Context c) { return Build.VERSION.SDK_INT < 26 || c.getPackageManager().canRequestPackageInstalls(); }

    static void instalar(Context c) {
        if (!lista) { buscar(c, true); return; }
        final Context a = c.getApplicationContext();
        if (!permiso(a)) { mensaje = "Activa el permiso, regresa y toca otra vez"; pedirPermiso(a); return; }
        // Segundo toque con la misma version: el instalador normal del estereo, que enseña si algo fallo.
        boolean normal = tocada == nueva;
        tocada = nueva;
        mensaje = "Toca Instalar y espera un momento";
        if (normal) for (String x : new String[]{Intent.ACTION_INSTALL_PACKAGE, Intent.ACTION_VIEW}) try {
            a.startActivity(new Intent(x).setDataAndType(Paquete.LIGA, "application/vnd.android.package-archive").addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION | Intent.FLAG_ACTIVITY_NEW_TASK));
            return;
        } catch (RuntimeException e) { /* se prueba la otra forma */ }
        try {
            byte[] b = leer(new FileInputStream(Paquete.archivo(a)), 30 << 20);
            PackageInstaller i = a.getPackageManager().getPackageInstaller();
            PackageInstaller.SessionParams p = new PackageInstaller.SessionParams(PackageInstaller.SessionParams.MODE_FULL_INSTALL);
            p.setAppPackageName(a.getPackageName());
            p.setSize(b.length);
            if (Build.VERSION.SDK_INT >= 31) p.setRequireUserAction(PackageInstaller.SessionParams.USER_ACTION_NOT_REQUIRED);
            PackageInstaller.Session s = i.openSession(i.createSession(p));
            try {
                OutputStream o = s.openWrite("auto", 0, b.length);
                o.write(b); s.fsync(o); o.close();
                s.commit(PendingIntent.getBroadcast(a, 9, new Intent(a, Actualizador.class), PendingIntent.FLAG_UPDATE_CURRENT | (Build.VERSION.SDK_INT >= 31 ? PendingIntent.FLAG_MUTABLE : 0)).getIntentSender());
            } finally { s.close(); }
        } catch (Exception e) { mensaje = "No se pudo instalar. Toca otra vez."; }
    }
    static void pedirPermiso(Context c) { try { c.startActivity(new Intent(android.provider.Settings.ACTION_MANAGE_UNKNOWN_APP_SOURCES, Uri.parse("package:" + c.getPackageName())).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)); } catch (RuntimeException e) { mensaje = "Este estéreo no abrió ese permiso"; } }

    private static String huella(byte[] b) throws Exception { StringBuilder s = new StringBuilder(); for (byte x : MessageDigest.getInstance("SHA-256").digest(b)) s.append(String.format("%02x", x & 255)); return s.toString(); }
    /** La pagina normal tarda unos 5 minutos en enterarse de una version nueva; la primera direccion lo sabe en seguida. */
    private static String datos() throws IOException {
        String t = "t=" + System.currentTimeMillis();
        try { return new String(bajar("https://api.github.com/repos/" + REPO + "/contents/version.json?ref=main&" + t, 40000), "UTF-8"); }
        catch (IOException e) { return new String(bajar(BASE + "version.json?" + t, 40000), "UTF-8"); }
    }
    private static byte[] bajar(String u, int max) throws IOException {
        HttpURLConnection c = (HttpURLConnection) new URL(u).openConnection();
        try {
            c.setConnectTimeout(10000); c.setReadTimeout(30000); c.setUseCaches(false);
            if (u.startsWith("https://api.")) c.setRequestProperty("Accept", "application/vnd.github.raw+json");
            if (c.getResponseCode() != 200) throw new IOException("codigo " + c.getResponseCode());
            return leer(c.getInputStream(), max);
        } finally { c.disconnect(); }
    }
    private static byte[] leer(InputStream in, int max) throws IOException {
        try {
            ByteArrayOutputStream b = new ByteArrayOutputStream();
            byte[] x = new byte[16384]; int n;
            while ((n = in.read(x)) > 0) { b.write(x, 0, n); if (b.size() > max) throw new IOException("grande"); }
            return b.toByteArray();
        } finally { in.close(); }
    }

    @Override public void onReceive(final Context c, Intent i) {
        int e = i.getIntExtra(PackageInstaller.EXTRA_STATUS, PackageInstaller.STATUS_FAILURE);
        if (e == PackageInstaller.STATUS_PENDING_USER_ACTION) {
            Intent q = i.getParcelableExtra(Intent.EXTRA_INTENT);
            if (q != null) try { c.getApplicationContext().startActivity(q.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)); } catch (RuntimeException x) { mensaje = "Android no abrió la instalación. Toca otra vez."; }
        } else if (e == PackageInstaller.STATUS_FAILURE_ABORTED) mensaje = "Quedó pendiente la versión " + nombre;
        else if (e != PackageInstaller.STATUS_SUCCESS) mensaje = "No se instaló (" + e + "). Toca Actualizar otra vez.";
    }
}
