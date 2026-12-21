package com.zeus.wifi;

import android.app.Activity;
import android.content.Context;
import android.content.Intent;
import android.content.SharedPreferences;
import android.net.wifi.WifiConfiguration;
import android.net.wifi.WifiManager;
import android.os.Build;
import android.os.Bundle;

/**
 * Connecte la tele a un reseau Wi-Fi demande par Zeus, sans fenetre grise.
 * Extras : "ssid", "mdp" (absent = reseau ouvert, ou reseau deja connu si "connu" est vrai), "wpa3".
 * Resultat : RESULT_OK si Android bascule ; sinon RESULT_CANCELED avec l'extra "raison" :
 *   "inconnu" = on n'a pas ce reseau en memoire (il faut le mot de passe),
 *   "android" = reseau deja enregistre par les reglages d'Android : on n'a pas le droit d'y toucher,
 *   "echec"   = autre refus.
 */
public class Connecter extends Activity {

    @Override
    @SuppressWarnings("deprecation")
    protected void onCreate(Bundle b) {
        super.onCreate(b);
        int resultat = RESULT_CANCELED;
        String raison = "echec";
        try {
            Intent i = getIntent();
            String ssid = i.getStringExtra("ssid");
            String mdp = i.getStringExtra("mdp");
            boolean wpa3 = i.getBooleanExtra("wpa3", false);
            boolean connu = i.getBooleanExtra("connu", false);
            SharedPreferences ids = getSharedPreferences("reseaux", MODE_PRIVATE);
            WifiManager wm = (WifiManager) getApplicationContext().getSystemService(Context.WIFI_SERVICE);
            if (ssid != null && wm != null) {
                if (!wm.isWifiEnabled()) wm.setWifiEnabled(true);
                int id;
                if (connu) {
                    // Reseau deja cree par nous : on s'y reconnecte sans redemander le mot de passe
                    id = ids.getInt(ssid, -1);
                    if (id == -1) raison = "inconnu";
                } else {
                    WifiConfiguration c = new WifiConfiguration();
                    c.SSID = "\"" + ssid + "\"";
                    if (mdp == null || mdp.isEmpty()) {
                        c.allowedKeyManagement.set(WifiConfiguration.KeyMgmt.NONE);
                    } else {
                        if (wpa3 && Build.VERSION.SDK_INT >= 30) c.setSecurityParams(WifiConfiguration.SECURITY_TYPE_SAE);
                        c.preSharedKey = "\"" + mdp + "\"";
                    }
                    // On remplace notre ancienne version de ce reseau (mot de passe change...)
                    int ancien = ids.getInt(ssid, -1);
                    if (ancien != -1) wm.removeNetwork(ancien);
                    id = wm.addNetwork(c);
                    if (id == -1) raison = "android";
                    else {
                        ids.edit().putInt(ssid, id).apply();
                        wm.saveConfiguration();
                    }
                }
                if (id != -1) {
                    wm.disconnect();
                    if (wm.enableNetwork(id, true)) {
                        wm.reconnect();
                        resultat = RESULT_OK;
                    } else if (connu) {
                        // L'identifiant ne vaut plus rien (reseau oublie entre-temps)
                        ids.edit().remove(ssid).apply();
                        raison = "inconnu";
                    }
                }
            }
        } catch (Exception ignore) {
        }
        setResult(resultat, new Intent().putExtra("raison", raison));
        finish();
    }
}
