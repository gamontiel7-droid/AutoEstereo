package com.axel.autoestereo;

import android.Manifest;
import android.app.Activity;
import android.app.AlertDialog;
import android.content.DialogInterface;
import android.content.Intent;
import android.content.pm.PackageManager;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.net.Uri;
import android.os.Build;
import android.os.Bundle;
import android.os.Handler;
import android.provider.Settings;
import android.text.TextUtils;
import android.view.Gravity;
import android.view.View;
import android.widget.Button;
import android.widget.LinearLayout;
import android.widget.TextView;

import java.util.List;

/** Una sola pantalla: como va la conexion, que suena y los botones. */
public final class Principal extends Activity {
    static volatile boolean visible;
    private static final int TINTA = 0xFFEEF4FF, GRIS = 0xFF9FB0CC, BOTON = 0xFF1A2740, AZUL = 0xFF19B6D9, VERDE = 0xFF2ED573, AMBAR = 0xFFFFB703, ROJO = 0xFFFF5A5A;
    private final Handler h = new Handler();
    private TextView punto, conexion, titulo, aviso;
    private Button centro, falta, version, radio;
    private float u;
    private AlertDialog elegir;

    @Override protected void onCreate(Bundle b) {
        super.onCreate(b);
        try { Servicio.encender(this); } catch (RuntimeException e) { /* se intenta al regresar */ }
        android.util.DisplayMetrics m = getResources().getDisplayMetrics();
        u = Math.max(.55f, Math.min(Math.max(m.widthPixels, m.heightPixels) / 1024f, Math.min(m.widthPixels, m.heightPixels) / 456f));
        LinearLayout r = caja(true);
        r.setPadding(px(18), px(10), px(18), px(12));
        r.setBackgroundColor(0xFF0B1220);

        LinearLayout a = caja(false);
        a.setGravity(Gravity.CENTER_VERTICAL);
        punto = texto("●", 26, AMBAR); a.addView(punto);
        conexion = texto("", 21, TINTA); conexion.setPadding(px(10), 0, 0, 0); conexion.setSingleLine(true); conexion.setEllipsize(TextUtils.TruncateAt.END);
        a.addView(conexion, new LinearLayout.LayoutParams(0, -2, 1));
        a.addView(boton("Teléfonos", 18, BOTON, new Runnable() { @Override public void run() { telefonos(); } }), medida(150, 50));
        version = boton("", 18, BOTON, new Runnable() { @Override public void run() { Actualizador.instalar(Principal.this); } });
        a.addView(version, medida(220, 50));
        r.addView(a, new LinearLayout.LayoutParams(-1, px(56)));

        titulo = texto("", 32, TINTA); titulo.setTypeface(Typeface.DEFAULT_BOLD); titulo.setGravity(Gravity.CENTER); titulo.setMaxLines(2); titulo.setEllipsize(TextUtils.TruncateAt.END);
        r.addView(titulo, new LinearLayout.LayoutParams(-1, 0, 1));
        aviso = texto("", 21, GRIS); aviso.setGravity(Gravity.CENTER); aviso.setMaxLines(2);
        r.addView(aviso, new LinearLayout.LayoutParams(-1, px(56)));
        falta = boton("", 21, AMBAR, new Runnable() { @Override public void run() { arreglar(); } }); falta.setTextColor(0xFF1A1300);
        LinearLayout.LayoutParams fl = new LinearLayout.LayoutParams(-1, px(56)); fl.bottomMargin = px(8);
        r.addView(falta, fl);

        LinearLayout c = caja(false);
        fila(c, "−", "Bajar volumen", 1, BOTON, new Runnable() { @Override public void run() { Servicio s = Servicio.actual; if (s != null) s.volumen(false); } });
        fila(c, "⏮", "Anterior", 1, BOTON, new Runnable() { @Override public void run() { Servicio s = Servicio.actual; if (s != null) s.salto(-1); } });
        centro = fila(c, "▶", "Tocar o pausar", 1.5f, AZUL, new Runnable() { @Override public void run() { Servicio s = Servicio.actual; if (s != null) s.alternar(); pintar(); } });
        centro.setTextColor(0xFF06121F);
        fila(c, "⏭", "Siguiente", 1, BOTON, new Runnable() { @Override public void run() { Servicio s = Servicio.actual; if (s != null) s.salto(1); } });
        fila(c, "+", "Subir volumen", 1, BOTON, new Runnable() { @Override public void run() { Servicio s = Servicio.actual; if (s != null) s.volumen(true); } });
        r.addView(c, new LinearLayout.LayoutParams(-1, px(92)));

        LinearLayout d = caja(false);
        d.setPadding(0, px(10), 0, 0);
        fila(d, "Waze", "", 1, BOTON, new Runnable() { @Override public void run() { Servicio s = Servicio.actual; if (s != null) s.abrir(Mapas.WAZE, "Waze"); } });
        fila(d, "Spotify", "", 1, BOTON, new Runnable() { @Override public void run() { Servicio s = Servicio.actual; if (s != null) s.ponSpotify(); } });
        radio = fila(d, "Radio", "", 1, BOTON, new Runnable() { @Override public void run() { Servicio s = Servicio.actual; if (s != null) s.radio.poner(""); } });
        radio.setOnLongClickListener(new View.OnLongClickListener() { @Override public boolean onLongClick(View v) { cualRadio(); return true; } });
        for (int i = 0; i < 3; i++) ((Button) d.getChildAt(i)).setTextSize(0, px(24));
        r.addView(d, new LinearLayout.LayoutParams(-1, px(80)));
        setContentView(r);
    }
    @Override protected void onResume() { super.onResume(); visible = true; try { Servicio.encender(this); } catch (RuntimeException e) { /* sigue */ } h.post(vuelta); }
    @Override protected void onPause() { visible = false; h.removeCallbacks(vuelta); super.onPause(); }
    private final Runnable vuelta = new Runnable() { @Override public void run() { pintar(); if (hasWindowFocus()) Actualizador.ofrecer(Principal.this); h.postDelayed(this, 800); } };

    private void pintar() {
        Servicio s = Servicio.actual;
        if (s == null || s.enlace == null) { conexion.setText("Encendiendo…"); return; }
        int f = s.enlace.fase;
        punto.setTextColor(f == Enlace.LISTO ? VERDE : f == Enlace.BUSCANDO ? ROJO : AMBAR);
        pon(conexion, f == Enlace.LISTO ? "Conectado con Alexia en " + s.enlace.nombre : f == Enlace.PERMISO ? "Toca Permitir en " + s.enlace.nombre + " si ves el número " + s.enlace.numero : f == Enlace.ELEGIR ? "Hay varios teléfonos: toca Teléfonos" : "Buscando a Alexia…");
        String t = s.titulo();
        pon(titulo, t.isEmpty() ? "Pídele música a Alexia" : t);
        titulo.setTextColor(t.isEmpty() ? GRIS : TINTA);
        pon(aviso, !s.aviso.isEmpty() ? s.aviso : Actualizador.mensaje);
        pon(centro, s.sonando() || s.musica.trabajando() || s.radio.fuente == Radio.INTERNET ? "⏸" : "▶");
        pon(version, Actualizador.boton(this));
        radio.setBackground(fondo(s.radio.fuente != Radio.NADA ? 0xFF24608A : BOTON, 14));
        String q = queFalta();
        falta.setVisibility(q.isEmpty() ? View.GONE : View.VISIBLE);
        pon(falta, q);
    }
    private static void pon(TextView v, String t) { if (!t.contentEquals(v.getText())) v.setText(t); }

    // ---------- Permisos: uno a la vez, el mas importante primero ----------
    private String queFalta() {
        if (Servicio.hay(this, Servicio.VIEJA)) return "Quita la app vieja “Alexia Estéreo”: las dos pelean por la música. Toca aquí";
        if (!Spotify.permitido(this)) return "Paso 1: da acceso a notificaciones, para manejar Spotify. Toca aquí";
        if (!Servicio.puede(this)) return "Paso 2: permite aparecer encima, para abrir Waze sola. Toca aquí";
        if (Entrar.sirve(this) && !Entrar.permiso(this) && !Servicio.p(this).getBoolean("sin_ubi", false)) return "Paso 3: permite ubicación, para la red privada con tu teléfono. Toca aquí";
        if (!Actualizador.permiso(this)) return "Paso 4: permite instalar, para las actualizaciones. Toca aquí";
        return "";
    }
    private void arreglar() {
        Uri yo = Uri.parse("package:" + getPackageName());
        try {
            if (Servicio.hay(this, Servicio.VIEJA)) startActivity(new Intent(Intent.ACTION_DELETE, Uri.parse("package:" + Servicio.VIEJA)));
            else if (!Spotify.permitido(this)) startActivity(new Intent("android.settings.ACTION_NOTIFICATION_LISTENER_SETTINGS"));
            else if (!Servicio.puede(this)) startActivity(new Intent(Settings.ACTION_MANAGE_OVERLAY_PERMISSION, yo));
            else if (Entrar.sirve(this) && !Entrar.permiso(this) && !Servicio.p(this).getBoolean("sin_ubi", false)) requestPermissions(new String[]{Manifest.permission.ACCESS_FINE_LOCATION}, 3);
            else Actualizador.pedirPermiso(this);
        } catch (RuntimeException e) {
            Servicio s = Servicio.actual;
            if (s != null) s.decir("Este estéreo no abrió esa pantalla. Búscala en Ajustes del estéreo.");
        }
    }
    @Override public void onRequestPermissionsResult(int n, String[] p, int[] r) {
        // Es opcional: si dice que no, no se le vuelve a pedir y sigue por el WiFi normal.
        if (n == 3 && r.length > 0 && r[0] != PackageManager.PERMISSION_GRANTED && !shouldShowRequestPermissionRationale(Manifest.permission.ACCESS_FINE_LOCATION)) Servicio.p(this).edit().putBoolean("sin_ubi", true).apply();
    }

    private void telefonos() {
        final Servicio s = Servicio.actual;
        if (s == null || isFinishing() || elegir != null && elegir.isShowing()) return;
        elegir = new AlertDialog.Builder(this).setTitle("Buscando teléfonos con Alexia…").setItems(new String[]{"Espera un momento"}, null).setNegativeButton("Cerrar", null).create();
        elegir.show();
        new Thread(new Runnable() { @Override public void run() {
            final List<Red.Telefono> l = s.enlace.buscarTodos();
            h.post(new Runnable() { @Override public void run() {
                if (isFinishing() || elegir == null || !elegir.isShowing()) return;
                elegir.dismiss();
                String[] n = new String[l.size()];
                for (int i = 0; i < n.length; i++) n[i] = l.get(i).nombre;
                AlertDialog.Builder b = new AlertDialog.Builder(Principal.this).setTitle(n.length == 0 ? "No encontré teléfonos" : "¿Con cuál me conecto?").setNegativeButton("Cerrar", null);
                if (n.length == 0) b.setMessage("Abre Alexia en tu teléfono y revisa que los dos estén en el mismo WiFi.");
                else b.setItems(n, new DialogInterface.OnClickListener() { @Override public void onClick(DialogInterface d, int i) { s.enlace.elegir(l.get(i)); } });
                elegir = b.show();
            } });
        } }).start();
    }
    private void cualRadio() {
        new AlertDialog.Builder(this).setTitle("¿Qué radio abre el botón?").setSingleChoiceItems(new String[]{"La del estéreo (si no hay, por internet)", "Siempre por internet"}, Servicio.p(this).getBoolean("radio_net", false) ? 1 : 0, new DialogInterface.OnClickListener() { @Override public void onClick(DialogInterface d, int i) { Servicio.p(Principal.this).edit().putBoolean("radio_net", i == 1).apply(); d.dismiss(); } }).show();
    }

    // ---------- Dibujo ----------
    private int px(float n) { return Math.round(n * u); }
    private LinearLayout caja(boolean v) { LinearLayout l = new LinearLayout(this); l.setOrientation(v ? LinearLayout.VERTICAL : LinearLayout.HORIZONTAL); l.setBaselineAligned(false); return l; }
    private TextView texto(String t, float n, int c) { TextView v = new TextView(this); v.setText(t); v.setTextSize(0, px(n)); v.setTextColor(c); return v; }
    private GradientDrawable fondo(int c, float r) { GradientDrawable g = new GradientDrawable(); g.setColor(c); g.setCornerRadius(px(r)); return g; }
    private LinearLayout.LayoutParams medida(float w, float a) { LinearLayout.LayoutParams l = new LinearLayout.LayoutParams(px(w), px(a)); l.leftMargin = px(10); return l; }
    private Button boton(String t, float n, int c, final Runnable r) {
        Button b = new Button(this);
        b.setText(t); b.setTextSize(0, px(n)); b.setTextColor(TINTA); b.setAllCaps(false); b.setBackground(fondo(c, 14)); b.setPadding(px(6), 0, px(6), 0); b.setMinWidth(0); b.setMinHeight(0); b.setMinimumWidth(0); b.setMinimumHeight(0); b.setStateListAnimator(null);
        b.setOnClickListener(new View.OnClickListener() { @Override public void onClick(View v) { r.run(); } });
        return b;
    }
    private Button fila(LinearLayout f, String t, String dice, float peso, int c, Runnable r) {
        Button b = boton(t, 38, c, r);
        if (!dice.isEmpty()) b.setContentDescription(dice);
        LinearLayout.LayoutParams l = new LinearLayout.LayoutParams(0, -1, peso);
        if (f.getChildCount() > 0) l.leftMargin = px(12);
        f.addView(b, l);
        return b;
    }
}
