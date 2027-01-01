package com.axel.autoestereo;

import android.app.Activity;
import android.os.Bundle;

/** El boton de voz del volante o del estereo: en vez del asistente de Google, le habla a Alexia. No enseña nada. */
public final class Hablar extends Activity {
    @Override protected void onCreate(Bundle b) {
        super.onCreate(b);
        Enlazado e = Enlazado.actual;
        if (e == null) try { Enlazado.encender(this); } catch (RuntimeException x) { /* se abre a mano */ }
        else { e.aviso = ""; e.orden(e.modo != 0 ? "cancelar" : "hablar"); }
        finish();
    }
}
