package com.zeus.wifi;

import android.app.Activity;
import android.content.Context;
import android.content.Intent;
import android.net.wifi.WifiConfiguration;
import android.net.wifi.WifiManager;
import android.os.Build;
import android.os.Bundle;

/**
 * Connecte la tele a un reseau Wi-Fi demande par Zeus, sans fenetre grise.
 * Extras : "ssid", "mdp" (absent = reseau ouvert), "wpa3" (booleen).
 * Resultat : RESULT_OK si Android a accepte de basculer, sinon RESULT_CANCELED.
 */
public class Connecter extends Activity {

    @Override
    @SuppressWarnings("deprecation")
    protected void onCreate(Bundle b) {
        super.onCreate(b);
        int resultat = RESULT_CANCELED;
        try {
            Intent i = getIntent();
            String ssid = i.getStringExtra("ssid");
            String mdp = i.getStringExtra("mdp");
            boolean wpa3 = i.getBooleanExtra("wpa3", false);
            WifiManager wm = (WifiManager) getApplicationContext().getSystemService(Context.WIFI_SERVICE);
            if (ssid != null && wm != null) {
                if (!wm.isWifiEnabled()) wm.setWifiEnabled(true);
                WifiConfiguration c = new WifiConfiguration();
                c.SSID = "\"" + ssid + "\"";
                if (mdp == null || mdp.isEmpty()) {
                    c.allowedKeyManagement.set(WifiConfiguration.KeyMgmt.NONE);
                } else {
                    c.preSharedKey = "\"" + mdp + "\"";
                    if (wpa3 && Build.VERSION.SDK_INT >= 30) {
                        c.setSecurityParams(WifiConfiguration.SECURITY_TYPE_SAE);
                        c.preSharedKey = "\"" + mdp + "\"";
                    }
                }
                int id = wm.addNetwork(c);
                if (id != -1) {
                    wm.disconnect();
                    if (wm.enableNetwork(id, true)) {
                        wm.reconnect();
                        resultat = RESULT_OK;
                    }
                }
            }
        } catch (Exception ignore) {
        }
        setResult(resultat);
        finish();
    }
}
