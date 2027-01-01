package com.axel.autoestereo;

/** Como va la conexion con el telefono. Una falla suelta no es inestable: el estereo es lento y a veces se le va una. */
final class Pulso {
    static final int CUANTAS = 20;
    /** Sin contestar tanto tiempo: 5 s se avisa, 10 s se prueba la red privada, 30 s se da por ido. */
    static final long AVISA = 5000, OTRA = 10000, IDO = 30000;
    private final boolean[] mal = new boolean[CUANTAS];
    private int i = 0, n = 0;
    private long bien, tarda = 0;
    Pulso(long t) { bien = t; }
    synchronized void bien(long t, long ms) { bien = t; tarda = tarda == 0 ? ms : (tarda * 7 + ms) / 8; pon(ms > 3000); }
    synchronized void mal() { pon(true); }
    private void pon(boolean m) { mal[i] = m; i = (i + 1) % CUANTAS; if (n < CUANTAS) n++; }
    synchronized int fallas() { int k = 0; for (int j = 0; j < n; j++) if (mal[j]) k++; return k; }
    synchronized long sin(long t) { return t - bien; }
    /** Amarillo: de las ultimas 20 veces fallaron 5 o mas, o lleva 5 segundos sin contestar. */
    synchronized boolean inestable(long t) { return sin(t) > AVISA || fallas() >= 5; }
    synchronized String dice() { return "fallas " + fallas() + " de " + n + ", tarda " + tarda + " ms"; }
    /** Cuanto esperar para volver a intentar: casi nada la primera vez. */
    static long espera(int cortes) { return cortes <= 1 ? 250 : cortes <= 3 ? 700 : 1500; }
}
