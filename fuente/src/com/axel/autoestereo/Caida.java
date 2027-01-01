package com.axel.autoestereo;

import android.content.Context;
import android.content.SharedPreferences;

/** Si la pantalla se cierra sola: apunta por que y la regresa. Sin esto solo se podia adivinar. */
final class Caida {
    private static boolean puesto;
    /** Ya van 3 regresos en 10 minutos: se deja de insistir, para no quedarse prendiendo y apagando. */
    static boolean regresa(long ahora, long primera, int van) { return ahora - primera > 600000 || ahora < primera || van < 3; }
    static String corto(Throwable t) {
        while (t.getCause() != null && t.getCause() != t) t = t.getCause();
        String s = t.getClass().getSimpleName();
        for (StackTraceElement x : t.getStackTrace()) if (x.getClassName().startsWith("com.axel.")) return s + " en " + x.getFileName() + ":" + x.getLineNumber();
        return s;
    }
    private static String hora() { return new java.text.SimpleDateFormat("HH:mm", java.util.Locale.US).format(new java.util.Date()); }
    static void apunta(Context c, String que) { Enlazado.p(c).edit().putString("cierre", hora() + " " + que).apply(); }
    static String dice(Context c) { return c == null ? "?" : Enlazado.p(c).getString("cierre", "ninguno"); }

    /** Una falla se apunta y la app se vuelve a levantar, sin el letrero de "se detuvo". */
    static synchronized void cuidar(Context c) {
        if (puesto) return;
        puesto = true;
        final Context a = c.getApplicationContext();
        Thread.setDefaultUncaughtExceptionHandler(new Thread.UncaughtExceptionHandler() { @Override public void uncaughtException(Thread h, Throwable t) {
            try { Enlazado.p(a).edit().putString("cierre", hora() + " falla: " + corto(t)).putLong("fallo_en", System.currentTimeMillis()).commit(); } catch (Throwable x) { /* ni modo */ }
            android.os.Process.killProcess(android.os.Process.myPid());
            System.exit(10);
        } });
    }
    static void seVe(Context c, boolean si) { Enlazado.p(c).edit().putBoolean("seveia", si).apply(); }
    /** Android volvio a prender el servicio: lo habian cerrado. Dice si la pantalla estaba puesta y hay que regresarla. */
    static boolean volvio(Context c) {
        SharedPreferences p = Enlazado.p(c);
        long t = System.currentTimeMillis();
        if (t - p.getLong("fallo_en", 0) > 90000) apunta(c, "la cerró Android (memoria)");
        if (!p.getBoolean("seveia", false)) return false;
        long primera = p.getLong("vuelve_en", 0); int van = p.getInt("vuelve_n", 0);
        if (!regresa(t, primera, van)) return false;
        boolean otra = t - primera > 600000 || t < primera;
        p.edit().putLong("vuelve_en", otra ? t : primera).putInt("vuelve_n", otra ? 1 : van + 1).apply();
        return true;
    }
}
