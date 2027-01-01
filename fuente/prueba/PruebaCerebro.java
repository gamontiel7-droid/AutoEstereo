package com.axel.autoestereo;
import java.util.*;
/** Un Spotify de mentira, lento como el del estereo, para probar las reglas. */
public class PruebaCerebro {
    static int mal = 0;
    static void ve(String n, boolean b, Object d) { System.out.println((b ? "bien " : "MAL  ") + n + (b ? "" : "  -> " + d)); if (!b) mal++; }
    static class Sp implements Cerebro.Mano {
        long t = 1000000; boolean abierto, dentro; long arranca = 40000, listoEn = -1; int est = -1; String cancion = "", vieja = "Vieja"; int abrio, plays, buscas, pausas, regresos; boolean ll, ot, sinred, sordo; String avis = "", ultimaBusca = "", conQue = "";
        void paso() { t += 1000; if (listoEn > 0 && t >= listoEn) { listoEn = -1; abierto = true; est = 0; cancion = vieja; if (conQue.startsWith("buscar")) { cancion = conQue; est = 1; } } }
        public long ahora() { return t; } public boolean listo() { return abierto; } public int suena() { return abierto ? est : -1; } public String titulo() { return abierto ? cancion : ""; }
        public boolean haz(String q, String v) { if (!abierto) return false; if (q.equals("play")) { plays++; if (!sinred) est = 1; } else if (q.equals("pausa")) { pausas++; est = 0; } else if (q.equals("buscar")) { buscas++; ultimaBusca = v; if (!sinred && !sordo) { cancion = v; est = 1; } } else if (q.equals("uri")) { cancion = v; est = 1; } else { cancion += "+"; est = 1; } return true; }
        public boolean directo() { return !teclas; } public void dudar() { dudas++; } boolean teclas; int dudas; public void despertar() { if (dentro && !abierto && listoEn < 0) listoEn = t + 2000; }
        public void abrir(String q, String v) { abrio++; if (abierto) { cancion = v; est = 1; return; } conQue = q + v; listoEn = t + arranca; } public void regresar() { regresos++; } public boolean llamada() { return ll; } public boolean otra() { return ot; } public void di(String a) { avis = a; }
    }
    static void corre(Cerebro m, Sp s, int seg) { for (int i = 0; i < seg; i++) { s.paso(); m.tic(); } }
    static Sp listo(boolean toca) { Sp s = new Sp(); s.abierto = true; s.est = toca ? 1 : 0; s.cancion = "Vieja"; return s; }
    public static void main(String[] z) {
        Sp s = new Sp(); Cerebro m = new Cerebro(s); m.buscar("cumbia"); boolean cargo = true; int k = 0;
        for (; k < 70; k++) { s.paso(); m.tic(); cargo &= m.aCargo(); }
        ve("cerrado y tarda 40 s: se abre UNA vez", s.abrio == 1, s.abrio); ve("todo ese rato Alexia sabe que el estereo se encarga (no al telefono)", cargo, ""); ve("termina sonando lo pedido", s.est == 1 && s.cancion.contains("cumbia"), s.cancion); ve("regresa al mapa una vez", s.regresos == 1, s.regresos);
        s = new Sp(); s.arranca = 100000; m = new Cerebro(s); m.play(); corre(m, s, 20); m.buscar("banda"); m.abre(); m.buscar("salsa"); corre(m, s, 120);
        ve("tarda 100 s y llegan mas ordenes: una sola apertura", s.abrio == 1, s.abrio); ve("gana la ultima orden", s.cancion.equals("salsa") && s.est == 1, s.cancion);
        s = new Sp(); s.dentro = true; m = new Cerebro(s); m.play(); corre(m, s, 10); ve("si enciende por dentro no se abre su pantalla", s.abrio == 0 && s.est == 1, s.abrio);
        s = listo(true); m = new Cerebro(s); m.buscar("rock"); corre(m, s, 15); ve("ya abierto: cambia de cancion sin abrir", s.abrio == 0 && s.cancion.equals("rock") && s.buscas == 1, s.buscas + s.cancion);
        s = listo(true); s.sordo = true; m = new Cerebro(s); m.buscar("rock"); corre(m, s, 60); ve("no acepta la busqueda: no se abre ni se cicla", s.abrio == 0 && s.buscas < 9 && !m.trabajando() && s.est == 1, s.buscas);
        s = listo(true); m = new Cerebro(s); corre(m, s, 3); s.est = 0; corre(m, s, 6); ve("se detiene sola: vuelve por el control", s.est == 1 && s.abrio == 0 && s.plays == 1, s.plays);
        int cortes = 0; for (int i = 0; i < 10; i++) { corre(m, s, 40); s.est = 0; corre(m, s, 6); cortes += s.est; } ve("se corta 10 veces en el viaje: vuelve las 10", cortes == 10 && s.abrio == 0, cortes);
        s = listo(true); m = new Cerebro(s); corre(m, s, 3); m.pausa(); corre(m, s, 300); ve("pausa pedida: se queda en pausa", s.est == 0 && s.plays == 0, s.plays);
        s = listo(true); m = new Cerebro(s); corre(m, s, 3); m.pausa(); s.est = 1; corre(m, s, 30); ve("la pausa se repite si no le hizo caso", s.est == 0, "");
        s = listo(true); m = new Cerebro(s); corre(m, s, 3); for (int i = 0; i < 3; i++) { s.est = 0; corre(m, s, 6); } corre(m, s, 60); ve("3 pausas seguidas en la app: se entiende que es a proposito", s.est == 0 && !m.quiere, s.plays);
        s = listo(true); m = new Cerebro(s); corre(m, s, 3); s.est = 0; s.sinred = true; corre(m, s, 300); int p = s.plays; s.sinred = false; corre(m, s, 40); ve("sin internet 5 min: insiste poco y vuelve al regresar", s.est == 1 && p < 25 && s.abrio == 0, p);
        s = listo(true); m = new Cerebro(s); corre(m, s, 3); s.ll = true; s.est = 0; corre(m, s, 120); boolean q = s.plays == 0; s.ll = false; corre(m, s, 8); ve("en llamada se calla; al colgar vuelve", q && s.est == 1, s.plays);
        s = listo(true); m = new Cerebro(s); corre(m, s, 3); s.ot = true; s.est = 0; corre(m, s, 60); s.ot = false; corre(m, s, 30); ve("puso otra app: no le pelea", s.plays == 0, s.plays);
        s = listo(true); m = new Cerebro(s); corre(m, s, 3); m.soltar(); corre(m, s, 60); ve("al pasar a la radio Spotify se queda callado", s.est == 0 && s.plays == 0, "");
        s = new Sp(); m = new Cerebro(s); m.play(); corre(m, s, 15); m.pausa(); corre(m, s, 20); s.est = s.abierto ? 1 : s.est; corre(m, s, 60); if (s.abierto) s.est = 1; corre(m, s, 3); ve("pausa mientras abria: cuando arranca se calla", s.est == 0 || s.pausas > 0, s.pausas);
        s = new Sp(); s.arranca = 9999999; m = new Cerebro(s); m.play(); corre(m, s, 900); ve("Spotify muerto: no se abre a cada rato y se rinde", s.abrio == 1 && !m.trabajando() && !m.aCargo(), s.abrio);
        s = listo(true); m = new Cerebro(s); corre(m, s, 3); s.abierto = false; s.est = -1; s.arranca = 20000; corre(m, s, 60); ve("Android cerro Spotify: se abre una vez y sigue", s.abrio == 1 && s.est == 1, s.abrio);
        s = listo(false); m = new Cerebro(s); corre(m, s, 5); s.est = 1; corre(m, s, 5); s.est = 0; corre(m, s, 6); ve("la puso Alexia por Spotify: tambien la cuida", s.est == 1, "");
        s = listo(false); m = new Cerebro(s); m.abre(); corre(m, s, 30); ve("Alexia pide abrir y ya esta abierto: no hace nada", s.abrio == 0 && s.plays == 0, s.abrio);
        s = listo(true); s.teclas = true; m = new Cerebro(s); m.buscar("rock"); corre(m, s, 30); ve("por teclas: busca abriendo una vez y regresa", s.abrio == 1 && s.regresos == 1 && s.cancion.equals("rock") && s.buscas == 0, s.abrio + " " + s.regresos);
        s.est = 0; corre(m, s, 8); ve("por teclas: el vigilante no abre nada", s.est == 1 && s.abrio == 1, s.abrio);
        s = new Sp(); s.teclas = true; m = new Cerebro(s); m.buscar("salsa"); corre(m, s, 70); ve("por teclas y cerrado 40 s: una apertura", s.abrio == 1 && s.est == 1 && s.regresos == 1, s.abrio);
        s = listo(true); s.teclas = true; m = new Cerebro(s); corre(m, s, 3); s.est = 0; s.sinred = true; corre(m, s, 120); ve("por teclas: si no hace caso, duda", s.dudas > 0 && s.abrio == 0, s.dudas);
        ve("lo que suena", Mando.calcula(true, true, true, 9000) == 1 && Mando.calcula(true, true, false, 9000) == 0 && Mando.calcula(true, false, true, 9000) == 0 && Mando.calcula(false, false, true, 0) == 1, "");
        String[][] r = {{"la radio", ""}, {"Radio Universal", "universal"}, {"la estación Los 40", "los 40"}, {"radio fm", ""}, {"Radiohead", null}, {"corridos", null}, {"radio ga ga", null}};
        for (String[] x : r) ve("pide " + x[0], Objects.equals(Emisoras.pide(x[0]), x[1]), Emisoras.pide(x[0]));
        ve("radio interna", Radio.puntos("com.syu.carradio", "x", "Radio", true) > 0 && Radio.puntos("tunein.player", "x", "TuneIn Radio", false) == 0 && Radio.puntos("com.android.settings", "x", "Ajustes", true) == 0, "");
        String Q = Emisoras.QUITA; String[][] w = {{"pon la radio", ""}, {"Alexa, pon la radio en el estéreo", ""}, {"Ponme radio Universal", "universal"}, {"sintoniza la estación Los 40", "los 40"}, {"sintoniza 92.1", null}, {"quita la radio", Q}, {"apágale a la radio", Q}, {"pon Radiohead", null}, {"pon cumbias", null}, {"llévame a una estación de gasolina", null}, {"quiero una estación de metro", null}, {"abre radio fórmula", "formula"}, {"busca la radio más barata", null}};
        for (String[] x : w) ve("voz: " + x[0], Objects.equals(Emisoras.voz(x[0]), x[1]), Emisoras.voz(x[0]));
        s = listo(true); m = new Cerebro(s); corre(m, s, 3); for (int i = 0; i < 6; i++) { s.ll = true; s.est = 0; corre(m, s, 4); s.ll = false; corre(m, s, 7); } ve("platicar seguido con Alexia no deja la musica muerta", s.est == 1 && m.quiere, "");
        ve("conexion: atorada 2 min se revive", Enlazado.atorada(false, Enlazado.LISTO, true, 121000) && !Enlazado.atorada(false, Enlazado.LISTO, true, 60000), ""); ve("conexion: eligiendo telefono no se le quita la pantalla", !Enlazado.atorada(false, Enlazado.ELEGIR, true, 999999) && Enlazado.atorada(false, Enlazado.ELEGIR, false, 61000), ""); ve("conexion: si eligio usarlo solo, se respeta", !Enlazado.atorada(true, Enlazado.SOLO, false, 999999), "");
        List<Object[]> v = new ArrayList<>(); v.add(new Object[]{"Cafe", -60}); v.add(new Object[]{"Plaza", -50}); v.add(new Object[]{"Lejos", -85}); v.add(new Object[]{"", -30}); Map<String, Long> ma = new HashMap<>();
        ve("wifi: la mas potente", Antena.mejor(v, ma, 0).equals("Plaza"), Antena.mejor(v, ma, 0)); ma.put("Plaza", 100L); ve("wifi: la que fallo se salta", Antena.mejor(v, ma, 50).equals("Cafe") && Antena.mejor(v, ma, 200).equals("Plaza"), ""); ma.put("Cafe", 100L); ve("wifi: muy debil no", Antena.mejor(v, ma, 50).isEmpty(), "");
        ve("wifi: solo abiertas", Antena.abierta("[ESS]") && !Antena.abierta("[WPA2-PSK-CCMP][RSN-PSK-CCMP][ESS]") && !Antena.abierta("[WEP][ESS]"), "");
        ve("fiesta: mezcla al final", Fiesta.toca(192000, 200000) && !Fiesta.toca(150000, 200000) && !Fiesta.toca(199500, 200000) && !Fiesta.toca(40000, 45000) && !Fiesta.toca(0, 0), ""); ve("fiesta: baja y sube", Fiesta.curva(0) == 1 && Fiesta.curva(2499) < .21f && Fiesta.curva(5000) == 1, "");
        ve("fiesta: voz", Fiesta.pide("pon música en modo fiesta") == 1 && Fiesta.pide("mezcla como un DJ") == 1 && Fiesta.pide("quita el modo fiesta") == 0 && Fiesta.pide("pon cumbias") == -1, ""); ve("foco: colores", Senal.foco(Senal.BUENA, false) == Senal.VERDE && Senal.foco(Senal.SIN, false) == Senal.ROJO && Senal.foco(Senal.BUENA, true) == Senal.NEGRO && Senal.foco(Senal.SIN, true) == Senal.NEGRO, "");
        ve("foco: intermitente", !Senal.intermite(Senal.BUENA, 100000, -1, 100000) && Senal.intermite(Senal.BUENA, 100000, 90000, 100000) && !Senal.intermite(Senal.BUENA, 200000, 90000, 200000) && Senal.intermite(Senal.SIN, 90000, 100000, 100000) && !Senal.intermite(Senal.SIN, 50000, 100000, 100000) && !Senal.intermite(Senal.SIN, -1, -1, 5000), "");
        ve("dj por voz", Fiesta.pide("pon el modo DJ") == 1 && Fiesta.pide("quita el modo dj") == 0, "");
        boolean fr = true; for (String[] f : Frases.TODAS) { fr &= f.length == 4; for (int w1 = 1; w1 < 4; w1++) fr &= Frases.busca(f[0], "es", Frases.IDS[w1]).equals(f[w1]) && Frases.busca(f[w1], Frases.IDS[w1], "es").equals(f[0]); } ve("frases de ida y vuelta", fr, ""); ve("frase sin acentos", Frases.busca("a donde va", "es", "en").equals("Where are you going?"), "");
        try { ve("traduccion", Interprete.saca(new org.json.JSONObject("{\"responseData\":{\"translatedText\":\"It&#39;s here\"},\"responseStatus\":200,\"quotaFinished\":false}")).equals("It's here"), ""); } catch (Exception x) { ve("traduccion", false, x); }
        try { Interprete.saca(new org.json.JSONObject("{\"responseStatus\":429}")); ve("cupo", false, ""); } catch (Exception x) { ve("cupo", "cupo".equals(x.getMessage()), x); }
        System.out.println(mal == 0 ? "MUSICA: TODO BIEN" : "MUSICA: HAY " + mal + " FALLAS"); System.exit(mal);
    }
}
