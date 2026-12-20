package com.zeus.launcher;

import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;
import android.content.pm.PackageInstaller;
import android.widget.Toast;

/** Reponse de l'installateur Android pendant une mise a jour de Zeus. */
public class MajReceiver extends BroadcastReceiver {

    @Override
    public void onReceive(Context c, Intent intent) {
        int statut = intent.getIntExtra(PackageInstaller.EXTRA_STATUS, -999);
        if (statut == PackageInstaller.STATUS_PENDING_USER_ACTION) {
            // La tele affiche "Mettre a jour cette application ?" : on ouvre l'ecran de confirmation.
            Intent confirmer = intent.getParcelableExtra(Intent.EXTRA_INTENT);
            if (confirmer != null) {
                confirmer.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
                try {
                    c.startActivity(confirmer);
                } catch (Exception ignore) {
                }
            }
        } else if (statut != PackageInstaller.STATUS_SUCCESS) {
            String msg = intent.getStringExtra(PackageInstaller.EXTRA_STATUS_MESSAGE);
            Toast.makeText(c, "Mise à jour annulée" + (msg != null ? " (" + msg + ")" : ""),
                    Toast.LENGTH_LONG).show();
        }
    }
}
