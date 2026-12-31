package com.axel.autoestereo;

import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;

/** Al prender el estereo o al actualizarse, queda lista sola. */
public final class Arranque extends BroadcastReceiver {
    @Override public void onReceive(Context c, Intent i) {
        String a = i == null ? null : i.getAction();
        if (!Intent.ACTION_BOOT_COMPLETED.equals(a) && !Intent.ACTION_MY_PACKAGE_REPLACED.equals(a)) return;
        try { Servicio.encender(c); } catch (RuntimeException e) { return; }
        if (Servicio.puede(c)) try { c.startActivity(new Intent(c, Principal.class).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)); } catch (RuntimeException e) { /* se abre a mano */ }
    }
}
