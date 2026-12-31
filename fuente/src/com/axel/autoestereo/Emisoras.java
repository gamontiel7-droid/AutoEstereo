package com.axel.autoestereo;

import org.json.JSONArray;
import org.json.JSONObject;

import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.net.HttpURLConnection;
import java.net.URL;
import java.net.URLEncoder;
import java.util.ArrayList;
import java.util.List;

/** Estaciones por internet, del directorio publico y gratis radio-browser.info. No pide cuenta. */
final class Emisoras {
    static final String[] SERVIDORES = {"https://de1.api.radio-browser.info", "https://fi1.api.radio-browser.info", "https://all.api.radio-browser.info", "http://de1.api.radio-browser.info"};

    /** Cada una: {nombre, liga}. Primero de Mexico; si no hay con ese nombre, de cualquier pais. */
    static List<String[]> buscar(String nombre) throws IOException {
        String q = "&hidebroken=true&order=clickcount&reverse=true&limit=25" + (nombre.isEmpty() ? "" : "&name=" + URLEncoder.encode(nombre, "UTF-8"));
        IOException mal = null;
        for (String s : SERVIDORES) try {
            List<String[]> l = leer(bajar(s + "/json/stations/search?countrycode=MX" + q));
            if (l.isEmpty() && !nombre.isEmpty()) l = leer(bajar(s + "/json/stations/search?" + q.substring(1)));
            return l;
        } catch (IOException e) { mal = e; }
        throw mal;
    }
    static List<String[]> leer(String t) throws IOException {
        List<String[]> r = new ArrayList<String[]>();
        try {
            JSONArray a = new JSONArray(t);
            for (int i = 0; i < a.length(); i++) {
                JSONObject j = a.getJSONObject(i);
                String u = j.optString("url_resolved"), n = j.optString("name").trim().replaceAll("\\s+", " ");
                if (u.isEmpty()) u = j.optString("url");
                if (!u.matches("https?://.+") || n.isEmpty()) continue;
                r.add(new String[]{n.length() > 60 ? n.substring(0, 60) : n, u});
            }
        } catch (org.json.JSONException e) { throw new IOException("lista"); }
        return r;
    }
    /** "la radio", "radio universal", "la estacion los 40": regresa el nombre ("" si no dijo cual) o null si no pidio radio. */
    static String pide(String dicho) {
        String t = java.text.Normalizer.normalize(dicho, java.text.Normalizer.Form.NFD).replaceAll("\\p{M}", "").toLowerCase(java.util.Locale.ROOT).trim();
        java.util.regex.Matcher m = java.util.regex.Pattern.compile("(?:el |la |una )?(?:radio|estacion|emisora)(?: de radio)?(?: (?:del estereo|interna|normal|fm|am))?(?: (.+))?").matcher(t);
        if (!m.matches()) return null;
        String n = m.group(1) == null ? "" : m.group(1).trim();
        return n.equals("ga ga") ? null : n; // esa es cancion
    }
    static final String QUITA = "-";
    /** De lo que oyo Alexia ("pon la radio", "sintoniza radio universal"): nombre, "" si no dijo cual, QUITA, o null si no es de radio. */
    static String voz(String dicho) {
        String t = java.text.Normalizer.normalize(dicho, java.text.Normalizer.Form.NFD).replaceAll("\\p{M}", "").toLowerCase(java.util.Locale.ROOT).replaceAll("[^a-z0-9. ]", " ").replaceAll("\\s+", " ").trim();
        t = t.replaceAll("^(?:(?:oye|ok|hey|alexa|alexia|por favor|ahora) )+", "").replaceAll(" (?:por favor|(?:en|de) (?:el|mi) (?:estereo|auto|coche|carro)|del (?:estereo|auto|coche|carro))$", "");
        if (t.matches("(?:quita|apaga|para|cierra|deten|calla)(?:me|le)?(?: a)?(?: la| el)? radio")) return QUITA;
        java.util.regex.Matcher m = java.util.regex.Pattern.compile("(?:(pon|ponme|ponle|sintoniza|sintonizame|toca|cambia a)|prende|prendeme|enciende|abre|abreme|quiero|quiero (?:oir|escuchar)|reproduce) (.+)").matcher(t);
        if (!m.matches()) return null;
        if (m.group(1) == null && !m.group(2).matches("(?:el |la |una )?radio\\b.*")) return null; // "abre una estacion de..." no es de radio
        if (m.group(2).matches(".*\\b(?:gasolina|metro|metrobus|tren|policia|servicio)\\b.*")) return null;
        return pide(m.group(2));
    }
    private static String bajar(String u) throws IOException {
        HttpURLConnection c = (HttpURLConnection) new URL(u).openConnection();
        try {
            c.setConnectTimeout(7000); c.setReadTimeout(10000);
            c.setRequestProperty("User-Agent", "AutoEstereo/1.0");
            if (c.getResponseCode() != 200) throw new IOException("codigo " + c.getResponseCode());
            InputStream in = c.getInputStream();
            ByteArrayOutputStream b = new ByteArrayOutputStream();
            byte[] x = new byte[8192]; int n;
            while ((n = in.read(x)) > 0) { b.write(x, 0, n); if (b.size() > 600000) throw new IOException("grande"); }
            return b.toString("UTF-8");
        } finally { c.disconnect(); }
    }
    private Emisoras() { }
}
