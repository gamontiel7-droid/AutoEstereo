package com.axel.autoestereo;
import java.util.*;
/** Un Spotify de mentira, lento como el del estereo, para probar las reglas. */
public class PruebaCerebro {
    static int mal = 0;
    static void ve(String n, boolean b, Object d) { System.out.println((b ? "bien " : "MAL  ") + n + (b ? "" : "  -> " + d)); if (!b) mal++; }
    static class Sp implements Cerebro.Mano {
        long t = 1000000; boolean abierto, dentro, teclas; long arranca = 40000, listoEn = -1; int est = -1, plays, buscas, pausas, toques, dudas; String cancion = "", avis = ""; boolean ll, ot, sinred, sordo;
        void paso() { t += 1000; if (listoEn > 0 && t >= listoEn) { listoEn = -1; abierto = true; est = 0; cancion = "Vieja"; } }
        public long ahora() { return t; } public boolean listo() { return abierto; } public int suena() { return abierto ? est : -1; } public String titulo() { return abierto ? cancion : ""; }
        public boolean haz(String q, String v) { if (!abierto) { if (q.equals("play")) { toques++; if (dentro && listoEn < 0) listoEn = t + arranca; } return false; } if (q.equals("play")) { plays++; if (!sinred) est = 1; } else if (q.equals("pausa")) { pausas++; est = 0; } else if (q.equals("buscar")) { buscas++; if (!sinred && !sordo) { cancion = v; est = 1; } } else if (q.equals("uri")) { cancion = v; est = 1; } else { cancion += "+"; est = 1; } return true; }
        public void despertar() { } public boolean llamada() { return ll; } public boolean otra() { return ot; } public void di(String a) { avis = a; } public boolean directo() { return !teclas; } public void dudar() { dudas++; }
    }
    static void corre(Cerebro m, Sp s, int seg) { for (int i = 0; i < seg; i++) { s.paso(); m.tic(); } }
    static Sp listo(boolean toca) { Sp s = new Sp(); s.abierto = true; s.est = toca ? 1 : 0; s.cancion = "Vieja"; return s; }
    public static void main(String[] z) {
        Sp s = new Sp(); s.dentro = true; Cerebro m = new Cerebro(s); m.buscar("cumbia"); boolean cargo = true; for (int k = 0; k < 70; k++) { s.paso(); m.tic(); cargo &= m.aCargo(); }
        ve("dormido y tarda 40 s: despierta por dentro y pone lo pedido", s.est == 1 && s.cancion.equals("cumbia"), s.cancion); ve("todo ese rato Alexia sabe que el estereo se encarga", cargo, ""); ve("no lo atosiga", s.toques <= 6, s.toques);
        s = new Sp(); s.dentro = true; s.arranca = 100000; m = new Cerebro(s); m.play(); corre(m, s, 20); m.buscar("banda"); m.abre(); m.buscar("salsa"); corre(m, s, 120); ve("tarda 100 s y llegan mas ordenes: gana la ultima", s.cancion.equals("salsa") && s.est == 1, s.cancion);
        s = listo(true); m = new Cerebro(s); m.buscar("rock"); corre(m, s, 15); ve("ya abierto: cambia de cancion sin abrir", s.cancion.equals("rock") && s.buscas == 1, s.buscas);
        s = listo(true); s.sordo = true; m = new Cerebro(s); m.buscar("rock"); corre(m, s, 60); ve("no acepta la busqueda: no se abre ni se cicla", s.buscas < 9 && !m.trabajando() && s.est == 1, s.buscas);
        s = listo(true); m = new Cerebro(s); corre(m, s, 3); s.est = 0; corre(m, s, 6); ve("se detiene sola: vuelve por el control", s.est == 1 && s.plays == 1, s.plays);
        int cortes = 0; for (int i = 0; i < 10; i++) { corre(m, s, 40); s.est = 0; corre(m, s, 6); cortes += s.est; } ve("se corta 10 veces en el viaje: vuelve las 10", cortes == 10, cortes);
        s = listo(true); m = new Cerebro(s); corre(m, s, 3); m.pausa(); corre(m, s, 300); ve("pausa pedida: se queda en pausa", s.est == 0 && s.plays == 0, s.plays);
        s = listo(true); m = new Cerebro(s); corre(m, s, 3); m.pausa(); s.est = 1; corre(m, s, 30); ve("la pausa se repite si no le hizo caso", s.est == 0, "");
        s = listo(true); m = new Cerebro(s); corre(m, s, 3); for (int i = 0; i < 3; i++) { s.est = 0; corre(m, s, 6); } corre(m, s, 60); ve("3 pausas seguidas en la app: se entiende que es a proposito", s.est == 0 && !m.quiere, s.plays);
        s = listo(true); m = new Cerebro(s); corre(m, s, 3); s.est = 0; s.sinred = true; corre(m, s, 300); int p = s.plays; s.sinred = false; corre(m, s, 40); ve("sin internet 5 min: insiste poco y vuelve al regresar", s.est == 1 && p < 25, p);
        s = listo(true); m = new Cerebro(s); corre(m, s, 3); s.ll = true; s.est = 0; corre(m, s, 120); boolean q = s.plays == 0; s.ll = false; corre(m, s, 8); ve("en llamada se calla; al colgar vuelve", q && s.est == 1, s.plays);
        s = listo(true); m = new Cerebro(s); corre(m, s, 3); s.ot = true; s.est = 0; corre(m, s, 60); s.ot = false; corre(m, s, 30); ve("puso otra app: no le pelea", s.plays == 0, s.plays);
        s = listo(true); m = new Cerebro(s); corre(m, s, 3); m.soltar(); corre(m, s, 60); ve("al pasar a la radio Spotify se queda callado", s.est == 0 && s.plays == 0, "");
        s = new Sp(); s.dentro = true; m = new Cerebro(s); m.play(); corre(m, s, 15); m.pausa(); corre(m, s, 30); s.est = 1; corre(m, s, 8); ve("pausa mientras despertaba: cuando suena se calla", s.est == 0, s.pausas);
        s = new Sp(); m = new Cerebro(s); m.play(); corre(m, s, 900); ve("Spotify cerrado de verdad: avisa, no abre nada y se rinde", !m.trabajando() && !m.aCargo() && s.avis.contains("botón Spotify") && s.toques < 20, s.toques + s.avis);
        s.listoEn = s.t + 5000; m.buscar("rock"); corre(m, s, 20); ve("lo abre Axel a mano: entra lo pedido", s.est == 1 && s.cancion.equals("rock"), s.cancion);
        s = listo(false); m = new Cerebro(s); corre(m, s, 5); s.est = 1; corre(m, s, 5); s.est = 0; corre(m, s, 6); ve("la puso Alexia por Spotify: tambien la cuida", s.est == 1, "");
        s = listo(false); m = new Cerebro(s); m.abre(); corre(m, s, 30); ve("Alexia pide abrir y ya esta abierto: no hace nada", s.plays == 0, s.plays);
        s = listo(false); s.teclas = true; m = new Cerebro(s); m.buscar("rock"); corre(m, s, 30); ve("sin cuenta: suena lo que haya y dice que falta", s.est == 1 && s.buscas == 0 && s.avis.contains("Conectar Spotify"), s.avis);
        s = listo(true); s.teclas = true; m = new Cerebro(s); corre(m, s, 3); s.est = 0; s.sinred = true; corre(m, s, 120); ve("por teclas: si no hace caso, duda", s.dudas > 0, s.dudas);
        ve("Alexia manda abrir Spotify sola: no", !Enlazado.loPidio("Dijiste: pon cumbias", "spotify") && !Enlazado.loPidio("", "spotify") && !Enlazado.loPidio("Dijiste: pon música de spotify", "spotify"), ""); ve("Axel lo pide: si", Enlazado.loPidio("Dijiste: abre Spotify en el estéreo", "spotify") && Enlazado.loPidio("Dijiste: abre el menú", "menu"), "");
        Pulso pu = new Pulso(0); for (int i = 1; i <= 20; i++) pu.bien(i * 1000, 90); pu.mal(); ve("pulso: una falla no es inestable", !pu.inestable(21000), pu.dice()); ve("pulso: 5 s sin contestar si", pu.inestable(25500), ""); for (int i = 0; i < 4; i++) pu.mal(); ve("pulso: 5 de 20 si", pu.inestable(20500), pu.dice()); for (int i = 0; i < 20; i++) pu.bien(30000 + i, 90); ve("pulso: se recupera", !pu.inestable(30100) && pu.fallas() == 0, pu.dice());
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
