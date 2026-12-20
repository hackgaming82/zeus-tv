package com.zeus.launcher;

import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;

/**
 * Recoit l'adresse du compte Google de la tele, envoyee par Zeus Boost (PC, via ADB).
 * Protege par la permission DUMP : seul l'outil ADB peut l'envoyer, aucune appli.
 * L'adresse reste sur la tele, Zeus ne l'envoie nulle part.
 */
public class CompteReceiver extends BroadcastReceiver {
    @Override
    public void onReceive(Context c, Intent i) {
        String email = i.getStringExtra("email");
        c.getSharedPreferences("zeus", Context.MODE_PRIVATE).edit()
                .putString("compte_email", email == null ? "" : email.trim()).apply();
    }
}
