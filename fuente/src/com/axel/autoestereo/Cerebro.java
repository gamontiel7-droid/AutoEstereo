package com.axel.autoestereo;

/**
 * El cerebro de la musica, sin nada de Android para poder probarlo.
 * Reglas: si Spotify contesta al control, SOLO se controla. Su pantalla se abre unicamente si esta cerrado del todo, y nunca dos veces seguidas.
 * Si la musica se para sola, se le da play por el control.
 */
final class Cerebro {
    interface Mano {
        long ahora();
        /** Spotify contesta al control. */
        boolean listo();
        /** 1 sonando (o cargando), 0 en pausa, -1 no se sabe. */
        int suena();
        String titulo();
        /** play, pausa, siguiente, anterior, buscar, uri. */
        boolean haz(String que, String valor);
        /** Lo enciende por dentro, sin pantalla. */
        void despertar();
        void abrir(String que, String valor);
        /** Falso: Spotify no acepta control directo; se maneja por teclas y las busquedas necesitan su pantalla. */
        boolean directo();
        /** No hace caso: ha de estar cerrado. */
        void dudar();
        /** Vuelve a lo que se estaba viendo antes de abrir Spotify. */
        void regresar();
        boolean llamada();
        /** Suena otra app que no es Spotify. */
        boolean otra();
        void di(String aviso);
    }
    static final long POR_DENTRO = 6000, ENTRE_ABRIR = 180000, PACIENCIA = 150000;
    private final Mano m;
    /** Axel quiere musica: mientras sea verdadero, el vigilante la mantiene viva. */
    boolean quiere;
    private static final String NADA = "encender";
    private String que, valor = "", antes = "";
    private String abiertaCon = "";
    private long callarHasta, desde, proximo, abierta = -ENTRE_ABRIR * 2, pausaEn = -99999, caida, otraDesde, revivio = -99999;
    private int veces, fallidas, seguidas;
    private boolean mandada, tocada, pantalla, repause = true, revivida;
    Cerebro(Mano m) { this.m = m; }

    boolean trabajando() { return que != null; }
    /** Lo que se le cuenta a Alexia: mientras se esta logrando, cuenta como que suena. Asi no se lleva la musica al telefono. */
    boolean aCargo() { return que != null && !que.equals(NADA) || m.suena() == 1 || quiere && caida > 0 && m.ahora() - caida < 90000; }

    void play() { pedir("play", ""); }
    void buscar(String t) { pedir("buscar", t); }
    void uri(String u) { pedir("uri", u); }
    private void pedir(String q, String v) {
        long t = m.ahora();
        callarHasta = 0; mandada = false; tocada = false;
        quiere = true; que = q; valor = v; desde = t; proximo = t; veces = 0; caida = 0; otraDesde = 0; fallidas = 0; seguidas = 0; revivida = false;
        antes = m.suena() == 1 ? m.titulo() : "";
        m.despertar();
        tic();
    }
    void pausa() {
        // Venia arrancando: cuando por fin suene, se calla.
        if (que != null && !m.listo()) callarHasta = m.ahora() + PACIENCIA;
        quiere = false; que = null; caida = 0; pausaEn = m.ahora(); repause = false; revivida = false;
        m.haz("pausa", "");
        volver();
    }
    void alterna() { if (m.suena() == 1 || que != null) pausa(); else play(); }
    void salto(String q) {
        if (!m.listo()) { play(); return; }
        m.haz(q, "");
        quiere = true; caida = 0;
    }
    /** Se cambio a la radio: Spotify se calla y el vigilante descansa. */
    void soltar() { if (m.suena() == 1 || que != null || quiere) pausa(); quiere = false; }
    /** Alexia pidio abrir Spotify. Si ya contesta, no hace falta. */
    void abre() {
        if (m.listo()) return;
        if (que == null) { boolean q = quiere; pedir(NADA, ""); quiere = q; } // solo hace falta que este encendido
    }

    private void volver() { if (pantalla) { pantalla = false; m.regresar(); } }
    private void listo(String aviso) { que = null; caida = 0; volver(); m.di(aviso); }

    /** Se llama cada segundo. */
    void tic() {
        long t = m.ahora();
        if (que != null) { cumplir(t); return; }
        vigilar(t);
    }

    private void cumplir(long t) {
        if (t < proximo) return;
        proximo = t + 1000;
        if (!m.listo()) {
            // Por teclas, el play a veces lo despierta sin abrir su pantalla.
            if (!tocada && !m.directo() && !que.equals(NADA)) { tocada = true; m.haz("play", ""); }
            if (t - desde < POR_DENTRO) return;
            if (t - abierta >= ENTRE_ABRIR) { abierta = t; desde = t; pantalla = true; abiertaCon = que + valor; m.di("Spotify estaba cerrado. Lo abro una vez y espero…"); m.abrir(que, valor); return; }
            if (t - desde > PACIENCIA) { quiere = false; listo("Spotify no respondió. Toca ▶ para intentar otra vez."); }
            return;
        }
        int s = m.suena();
        if (que.equals(NADA)) { listo(""); return; }
        if (veces == 0) {
            if (que.equals("play") && s == 1) { listo("Listo"); return; }
            // Se acaba de abrir ya con la cancion pedida: se le da tiempo antes de repetirsela.
            boolean ya = pantalla && abiertaCon.equals(que + valor);
            if (ya) mandada = true; else manda();
            veces = 1; proximo = t + (ya ? 5000 : 3000);
            return;
        }
        boolean nueva = que.equals("play") || !m.titulo().equals(antes);
        if (s == 1 && (nueva || veces >= 3)) { listo("Listo"); return; }
        if (veces >= 8) { listo(s == 1 ? "Listo" : "Sigo intentando…"); return; } // sigue el vigilante, sin reabrir
        // Se insiste por el control. A veces ya tiene la cancion y solo le falta el play.
        if (s != 1 && veces % 2 == 1) m.haz("play", ""); else if (s != 1 || m.directo()) manda();
        veces++;
        if (veces == 6 && s != 1 && !m.directo()) m.dudar();
        proximo = t + 3500;
    }

    /** Por teclas no se puede buscar: se abre su pantalla con la busqueda, una sola vez por orden, y luego puro play. */
    private void manda() {
        if (m.directo() || que.equals("play")) { m.haz(que, valor); return; }
        if (mandada) { m.haz("play", ""); return; }
        mandada = true; pantalla = true; abiertaCon = que + valor;
        m.abrir(que, valor);
    }

    private void vigilar(long t) {
        int s = m.suena();
        if (s == 1) {
            if (!quiere) {
                if (t < callarHasta) { callarHasta = 0; pausaEn = t; repause = false; m.haz("pausa", ""); return; }
                if (t - pausaEn < 4000) { if (!repause && t - pausaEn > 1500) { repause = true; m.haz("pausa", ""); } return; }
                quiere = true; seguidas = 0; // la puso Alexia por Spotify, o Axel con la mano
            }
            caida = 0; otraDesde = 0; fallidas = 0; revivida = revivida || revivio > 0 && t - revivio < 5000;
            return;
        }
        if (!quiere) return;
        if (m.llamada()) { caida = 0; seguidas = 0; revivida = false; return; } // la callo Alexia o una llamada: eso no es pausa de Axel
        if (m.otra()) { if (otraDesde == 0) otraDesde = t; if (t - otraDesde > 20000) { quiere = false; m.di(""); } caida = 0; return; }
        otraDesde = 0;
        if (caida == 0) {
            caida = t; proximo = t + 2500;
            // Revivio bien y enseguida la volvieron a pausar: a la tercera se entiende que es a proposito.
            if (revivida && t - revivio < 15000) seguidas++; else seguidas = 0;
            revivida = false;
            if (seguidas >= 2) { quiere = false; caida = 0; seguidas = 0; m.di("En pausa"); }
            return;
        }
        if (t < proximo) return;
        if (!m.listo()) { que = "play"; valor = ""; desde = t; veces = 0; proximo = t; m.despertar(); return; }
        m.haz("play", "");
        revivio = t;
        fallidas++;
        if (fallidas == 4 && !m.directo()) m.dudar();
        proximo = t + Math.min(30000, 3000L * fallidas); // sin internet no se le insiste a cada rato
    }
}
