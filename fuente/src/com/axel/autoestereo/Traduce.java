package com.axel.autoestereo;

import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.os.SystemClock;
import android.view.Gravity;
import android.view.View;
import android.widget.Button;
import android.widget.FrameLayout;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;

import org.json.JSONArray;
import org.json.JSONException;
import org.json.JSONObject;

/** El traductor en grande. Oye, traduce y habla el telefono; aqui solo se ve y se maneja. No se guarda nada. */
final class Traduce {
    private static final int TEXTO = 0xFFEEF4FF, SUAVE = 0xFFB6C5DE, VERDE = 0xFF1B8A4B, ROJO = 0xFFB3261E, MORADO = 0xFF6C3BD1;
    private final Principal p;
    private final Enlazado e;
    private final FrameLayout f;
    private final float u;
    private final TextView estado, idioma;
    private final Button grande, modo;
    private final LinearLayout hojas;
    private final ScrollView rollo;
    private final Orbe orbe;
    /** Sin Alexia: oye, traduce y habla este estereo. */
    final boolean aqui;
    private final Interprete motor;
    private boolean detecta, frases;
    private String otro = "Inglés";
    private boolean activo, platica, pidiendo, cerrado;
    private long pedida = 0;
    private int ultima = -1;
    private String antes = "";

    Traduce(Principal p, Enlazado e, LinearLayout raiz, int tapado) {
        this.p = p; this.e = e;
        aqui = !(e.fase == Enlazado.LISTO && e.puedePrivado());
        motor = aqui ? new Interprete(e) : null;
        final int W = raiz.getWidth(), H = raiz.getHeight() - tapado;
        boolean angosta = W < H * 1.4f;
        u = angosta ? Math.min(W / 430f, H / 456f) : Math.min(W / 1024f, H / 456f);
        raiz.setPadding(0, 0, 0, 0);
        f = new FrameLayout(p);
        LinearLayout.LayoutParams q = new LinearLayout.LayoutParams(-1, -1); q.topMargin = tapado;
        raiz.addView(f, q);
        Button cerrar = boton("Regresar", Principal.NORMAL, 20, new Runnable() { @Override public void run() { cerrar(); Principal.panel = ""; } });
        idioma = letra("Español  \u21c4  \u2026", angosta ? 17 : 21, TEXTO); idioma.setGravity(Gravity.CENTER); idioma.setTypeface(Typeface.DEFAULT_BOLD); idioma.setMaxLines(2);
        estado = letra("Conectando\u2026", angosta ? 17 : 21, SUAVE); estado.setGravity(Gravity.CENTER); estado.setMaxLines(angosta ? 2 : 4);
        modo = boton("", Principal.NORMAL, angosta ? 16 : 20, new Runnable() { @Override public void run() { pedir(aqui && !detecta ? "yo" : "platica", 0); } });
        modo.setMaxLines(2);
        grande = boton("", VERDE, angosta ? 20 : 28, new Runnable() { @Override public void run() { pedir(aqui && !detecta ? "otro" : activo ? "detener" : "empezar", 0); } });
        if (aqui) { idioma.setBackground(p.fondo(Principal.NORMAL)); idioma.setOnClickListener(new View.OnClickListener() { @Override public void onClick(View v) { idiomas(); } }); }
        rollo = new ScrollView(p);
        hojas = new LinearLayout(p); hojas.setOrientation(LinearLayout.VERTICAL);
        rollo.addView(hojas);
        orbe = new Orbe(p, true); orbe.paso = 60; orbe.muestra = Orbe.traje(); orbe.bailaMuestra = "traduce";
        float w = W / u, a = H / u;
        if (angosta) {
            en(cerrar, 10, 8, 120, 46); en(idioma, 136, 8, w - 146, 46);
            float ao = a > 500 ? 110 : 0; if (ao > 0) en(orbe, 10, 58, w - 20, ao);
            en(rollo, 10, 60 + ao, w - 20, a - 60 - ao - 168);
            en(estado, 10, a - 164, w - 20, 44);
            en(modo, 10, a - 116, w - 20, 44); en(grande, 10, a - 66, w - 20, 58);
        } else {
            float x = w - 330;
            en(rollo, 10, 8, x - 24, a - 16);
            en(cerrar, x, 8, 320, 52); en(idioma, x, 68, 320, 56);
            en(orbe, x, 122, 320, a - 122 - 188 - 52); en(estado, x, a - 188 - 52, 320, 52); estado.setMaxLines(2);
            en(modo, x, a - 182, 320, 74); en(grande, x, a - 100, 320, 92);
        }
        pintar();
        pedir("empezar", 0);
    }
    /** Al salir de aqui se deja de oir. */
    void cerrar() { if (cerrado) return; cerrado = true; if (aqui) { motor.cerrar(); return; } try { e.privado(new JSONObject().put("a", "traductor").put("q", "detener"), null); } catch (JSONException x) { /* no pasa */ } }

    private void pedir(String q, int id) {
        if (cerrado) return;
        pedida = SystemClock.elapsedRealtime();
        if (aqui) { try { ver(motor.atender(q, id)); } catch (JSONException x) { /* no pasa */ } return; }
        pidiendo = true;
        if (!q.equals("ver")) pedida -= 500; // se ve pronto lo que cambio
        try { e.privado(new JSONObject().put("a", "traductor").put("q", q).put("id", id), new Enlazado.Respuesta() { @Override public void llego(JSONObject j) { pidiendo = false; if (!cerrado) ver(j); } }); } catch (JSONException x) { pidiendo = false; }
    }
    private void ver(JSONObject j) {
        if (j == null) { poner(estado, "Perd\u00ed el tel\u00e9fono. Sigo intentando\u2026"); return; }
        if (!j.has("traductor")) { poner(estado, "Actualiza Alexia en tu tel\u00e9fono para usar el traductor aqu\u00ed"); return; }
        activo = j.optBoolean("activo"); platica = j.optBoolean("platica");
        detecta = j.optBoolean("solo"); otro = j.optString("otro", otro);
        poner(idioma, j.optString("titulo"));
        JSONArray l = j.optJSONArray("l");
        int n = l == null ? 0 : l.length(), k = n == 0 ? 0 : l.optJSONArray(n - 1).optInt(0);
        if (k != ultima) {
            ultima = k;
            hojas.removeAllViews(); frases = false;
            for (int i = 0; i < n; i++) hoja(l.optJSONArray(i));
            rollo.post(new Runnable() { @Override public void run() { rollo.fullScroll(View.FOCUS_DOWN); } });
        }
        if (aqui && n == 0 && !frases) lista();
        String s = j.optString("estado");
        orbe.modo(s.startsWith("Hablando") ? Orbe.HABLANDO : activo ? Orbe.OYENDO : Orbe.ESPERA);
        poner(estado, !s.isEmpty() ? s : activo ? "Te escucho\u2026" : aqui ? "Toca qui\u00e9n va a hablar, o una frase" : n == 0 ? "Habla cerca del tel\u00e9fono" : "Detenido");
        pintar();
    }
    private void pintar() {
        String k = activo + "" + platica + detecta + otro;
        if (k.equals(antes)) return;
        antes = k;
        if (aqui && !detecta) {
            grande.setText(activo ? "Te escucho\u2026" : "Habla la otra persona\n(" + otro + ")"); grande.setMaxLines(2); grande.setBackground(p.fondo(VERDE));
            modo.setText("Hablo yo (espa\u00f1ol)"); modo.setBackground(p.fondo(0xFF1F5FA8));
            return;
        }
        grande.setText(activo ? "Detener" : "Empezar a traducir"); grande.setBackground(p.fondo(activo ? ROJO : VERDE));
        modo.setText(platica ? "Pl\u00e1tica ida y vuelta: en voz alta" : "Solo escrito: toca una frase para o\u00edrla"); modo.setBackground(p.fondo(platica ? MORADO : Principal.NORMAL));
    }
    private void hoja(JSONArray d) {
        final int id = d.optInt(0);
        boolean mio = d.optBoolean(3);
        LinearLayout c = new LinearLayout(p); c.setOrientation(LinearLayout.VERTICAL);
        GradientDrawable g = new GradientDrawable(); g.setColor(mio ? 0xFF1F5FA8 : Principal.NORMAL); g.setCornerRadius(16 * u); c.setBackground(g);
        int a = Math.round(14 * u), b = Math.round(8 * u); c.setPadding(a, b, a, b);
        c.addView(letra(d.optString(1), 16, mio ? 0xFFDBE9FF : SUAVE));
        c.addView(letra("\u25b6 " + d.optString(2), 27, TEXTO));
        c.setContentDescription("O\u00edr: " + d.optString(2));
        c.setOnClickListener(new View.OnClickListener() { @Override public void onClick(View v) { pedir("hablar", id); } });
        LinearLayout.LayoutParams q = new LinearLayout.LayoutParams(-1, -2); q.bottomMargin = b;
        if (mio) q.leftMargin = a * 2; else q.rightMargin = a * 2;
        hojas.addView(c, q);
    }
    /** Las frases guardadas: sirven sin internet. */
    private void lista() {
        frases = true; hojas.removeAllViews();
        String id = motor.cual();
        if (!Frases.trae(id)) { hojas.addView(letra("Las frases sin internet est\u00e1n en ingl\u00e9s, chino y franc\u00e9s", 18, SUAVE)); return; }
        hojas.addView(letra("Sin internet: toca una frase", 17, SUAVE));
        for (int i = 0; i < Frases.TODAS.length; i++) {
            final int k = i;
            Button b = boton(Frases.TODAS[i][0], Principal.NORMAL, 20, new Runnable() { @Override public void run() { pedir("frase", k); } });
            LinearLayout.LayoutParams q = new LinearLayout.LayoutParams(-1, Math.round(54 * u)); q.topMargin = Math.round(6 * u);
            hojas.addView(b, q);
        }
    }
    private void idiomas() {
        final int n = Interprete.IDIOMAS.length;
        String[] t = new String[n + 2];
        for (int i = 0; i < n; i++) t[i] = Interprete.IDIOMAS[i][1];
        t[n] = "Ver las frases sin internet"; t[n + 1] = motor.solo() ? "Dejar de detectar el idioma solo" : "Que detecte el idioma solo\u2026";
        new android.app.AlertDialog.Builder(p).setTitle("\u00bfQu\u00e9 idioma habla la otra persona?").setItems(t, new android.content.DialogInterface.OnClickListener() { @Override public void onClick(android.content.DialogInterface d, int i) {
            if (cerrado) return;
            if (i < n) { motor.elegir(Interprete.IDIOMAS[i][0]); if (ultima <= 0) lista(); pedir("ver", 0); }
            else if (i == n) lista();
            else if (motor.solo()) { pedir("detener", 0); Enlazado.p(p).edit().remove("gemini").apply(); pedir("ver", 0); }
            else llave();
        } }).show();
    }
    /** La llave la escribe Axel y se queda solo en este estereo. */
    private void llave() {
        final android.widget.EditText c = new android.widget.EditText(p);
        c.setHint("Llave de Gemini"); c.setSingleLine(true); c.setInputType(android.text.InputType.TYPE_CLASS_TEXT | android.text.InputType.TYPE_TEXT_VARIATION_VISIBLE_PASSWORD);
        new android.app.AlertDialog.Builder(p).setTitle("Detectar el idioma solo").setMessage("Escribe la misma llave gratis de Gemini que usas en Alexia. Se queda guardada solo en este est\u00e9reo.").setView(c)
            .setPositiveButton("Guardar", new android.content.DialogInterface.OnClickListener() { @Override public void onClick(android.content.DialogInterface d, int i) { String k = c.getText().toString().trim(); if (k.length() > 10 && !cerrado) { Enlazado.p(p).edit().putString("gemini", k).apply(); pedir("empezar", 0); } } })
            .setNegativeButton("Cancelar", null).show();
    }
    /** La llama la pantalla 3 veces por segundo. */
    void vuelta() {
        long t = SystemClock.elapsedRealtime() - pedida;
        if (!pidiendo && t > 800 || t > 9000) pedir("ver", 0);
    }
    private void en(View v, float x, float y, float w, float a) { p.en(f, v, x * u, y * u, w * u, a * u); }
    private Button boton(String t, int c, float s, Runnable r) { Button b = p.boton(t, c, TEXTO, 0, r); p.px(b, s * u); b.setPadding(0, 0, 0, 0); return b; }
    private TextView letra(String t, float s, int c) { TextView v = p.texto(t, 0, c); p.px(v, s * u); return v; }
    private static void poner(TextView v, String s) { if (!s.contentEquals(v.getText())) v.setText(s); }
}
