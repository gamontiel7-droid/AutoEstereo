package com.axel.autoestereo;

import java.net.HttpURLConnection;
import java.net.URL;

/** Mide si de verdad hay internet y que tan rapido contesta. Solo mientras se ve el menu, cada 20 segundos y sin gastar datos. */
final class Senal {
    static final int NO_SE = 0, SIN = 1, LENTA = 2, BUENA = 3;
    static volatile int estado = NO_SE;
    private static volatile boolean midiendo;
    private static volatile long otra = 0;

    static int color(int e) { return e == BUENA ? 0xFF2ED573 : e == LENTA ? 0xFFFFB703 : e == SIN ? 0xFFFF4D4D : 0xFF7C8AA5; }
    static String nombre(int e) { return e == BUENA ? "Con internet" : e == LENTA ? "Internet lento" : e == SIN ? "Sin internet" : "Revisando internet"; }
    // El foco es solo del internet: VERDE hay, ROJO no hay, NEGRO va y viene. Lo del telefono va en su recuadro.
    static final int VERDE = 0xFF2ED573, ROJO = 0xFFFF3B3B, NEGRO = 0xFF05070C, GRIS = 0xFF7C8AA5;
    private static long bien = -1, mal = -1;
    /** Intermitente: hubo y se fue hace poco, o apenas volvio despues de fallar. */
    static boolean intermite(int red, long bien, long mal, long t) { return red == SIN ? bien >= 0 && t - bien < 25000 : red != NO_SE && mal >= 0 && t - mal < 45000; }
    static synchronized void anota(boolean si, long t) { if (si) bien = t; else if (bien >= 0) mal = t; }
    static boolean intermite() { return intermite(estado, bien, mal, android.os.SystemClock.elapsedRealtime()); }
    static int foco(int red, boolean va) { return red == NO_SE ? GRIS : va ? NEGRO : red == SIN ? ROJO : VERDE; }
    static int foco() { return foco(estado, intermite()); }
    static String dice() { return estado == NO_SE ? "Revisando internet" : intermite() ? "El internet va y viene" : estado == SIN ? "Sin internet: uso lo descargado en Spotify" : estado == LENTA ? "Hay internet, pero lento" : "Hay internet"; }
    /** Que la siguiente medida sea ya. */
    static void pronto() { otra = 0; }
    static int calificar(int codigo, long ms) { return codigo != 204 ? SIN : ms > 1200 ? LENTA : BUENA; }

    static void medir(final boolean conectado, long ahora) {
        if (!conectado) { if (estado != SIN) anota(false, ahora); estado = SIN; otra = 0; return; }
        if (midiendo || ahora < otra) return;
        midiendo = true;
        otra = ahora + 10000;
        new Thread(new Runnable() { @Override public void run() {
            HttpURLConnection c = null;
            try {
                long t = System.nanoTime();
                c = (HttpURLConnection) new URL("http://connectivitycheck.gstatic.com/generate_204").openConnection();
                c.setConnectTimeout(5000); c.setReadTimeout(5000); c.setUseCaches(false); c.setInstanceFollowRedirects(false);
                int k = c.getResponseCode();
                estado = calificar(k, (System.nanoTime() - t) / 1000000);
            } catch (Exception e) { estado = SIN; }
            finally { if (c != null) c.disconnect(); anota(estado != SIN, android.os.SystemClock.elapsedRealtime()); midiendo = false; }
        } }, "senal").start();
    }
    private Senal() { }
}
