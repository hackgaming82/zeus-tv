package com.zeus.launcher;

import android.app.Activity;
import android.app.PendingIntent;
import android.content.Context;
import android.content.Intent;
import android.content.SharedPreferences;
import android.content.pm.PackageInstaller;
import android.net.Uri;
import android.os.Build;
import android.os.Handler;
import android.os.Looper;
import android.provider.Settings;
import android.widget.Toast;

import org.json.JSONArray;
import org.json.JSONObject;

import java.io.ByteArrayOutputStream;
import java.io.InputStream;
import java.io.OutputStream;
import java.net.HttpURLConnection;
import java.net.URL;

/**
 * Mises a jour de Zeus par le Wi-Fi, depuis les "Releases" GitHub.
 * Verifie au plus une fois par heure (une seule petite requete), telecharge
 * l'APK seulement si la personne accepte, puis l'installe avec l'installateur d'Android.
 */
final class MajZeus {

    static final String DEPOT = "hackgaming82/zeus-tv";
    private static final String API = "https://api.github.com/repos/" + DEPOT + "/releases/latest";
    private static final long UN_JOUR = 60L * 60 * 1000;   // 1 h entre deux verifications

    private MajZeus() {
    }

    /** Version la plus recente publiee, ou null. Appeler hors du fil principal. */
    static String[] derniere() {
        HttpURLConnection c = null;
        try {
            c = (HttpURLConnection) new URL(API).openConnection();
            c.setConnectTimeout(8000);
            c.setReadTimeout(8000);
            c.setRequestProperty("Accept", "application/vnd.github+json");
            c.setRequestProperty("User-Agent", "ZeusTV");
            if (c.getResponseCode() != 200) return null;
            InputStream in = c.getInputStream();
            ByteArrayOutputStream b = new ByteArrayOutputStream();
            byte[] buf = new byte[8192];
            int n;
            while ((n = in.read(buf)) > 0) b.write(buf, 0, n);
            in.close();
            JSONObject o = new JSONObject(b.toString("UTF-8"));
            String version = o.optString("tag_name", "").replaceFirst("^[vV]", "");
            JSONArray assets = o.optJSONArray("assets");
            if (version.isEmpty() || assets == null) return null;
            for (int i = 0; i < assets.length(); i++) {
                JSONObject a = assets.getJSONObject(i);
                if (a.optString("name", "").equals("Zeus-TV.apk")) {
                    return new String[]{version, a.optString("browser_download_url")};
                }
            }
            for (int i = 0; i < assets.length(); i++) {
                JSONObject a = assets.getJSONObject(i);
                String nom = a.optString("name", "");
                if (nom.endsWith(".apk") && !nom.equals("Zeus-WiFi.apk")) {
                    return new String[]{version, a.optString("browser_download_url")};
                }
            }
        } catch (Exception ignore) {
        } finally {
            if (c != null) c.disconnect();
        }
        return null;
    }

    /** "1.10" > "1.9" */
    static boolean plusRecente(String distante, String locale) {
        try {
            String[] a = distante.split("\\.");
            String[] b = locale.split("\\.");
            for (int i = 0; i < Math.max(a.length, b.length); i++) {
                int x = i < a.length ? Integer.parseInt(a[i].replaceAll("\\D", "")) : 0;
                int y = i < b.length ? Integer.parseInt(b[i].replaceAll("\\D", "")) : 0;
                if (x != y) return x > y;
            }
        } catch (Exception ignore) {
        }
        return false;
    }

    static boolean dispo(SharedPreferences p) {
        if (BuildConfig.PLAY) return false;
        String v = p.getString("maj_version", "");
        return !v.isEmpty() && plusRecente(v, Theme.VERSION);
    }

    /** Verification discrete, au plus une fois par heure. */
    static void verifierEnFond(final SharedPreferences p, final Runnable apres, boolean forcer) {
        if (BuildConfig.PLAY) return;   // version Play Store : c'est le Play Store qui met Zeus a jour
        final long maintenant = System.currentTimeMillis();
        if (!forcer && maintenant - p.getLong("maj_verif", 0) < UN_JOUR) {
            if (apres != null) apres.run();
            return;
        }
        final Handler ui = new Handler(Looper.getMainLooper());
        new Thread(new Runnable() {
            @Override
            public void run() {
                String[] d = derniere();
                SharedPreferences.Editor e = p.edit().putLong("maj_verif", maintenant);
                if (d != null) e.putString("maj_version", d[0]).putString("maj_url", d[1]);
                e.apply();
                if (apres != null) ui.post(apres);
            }
        }).start();
    }

    /** Telecharge et installe la nouvelle version (la tele demande une confirmation). */
    static final String MODULE_WIFI = "com.zeus.wifi";
    static final String URL_MODULE_WIFI =
            "https://github.com/" + DEPOT + "/releases/latest/download/Zeus-WiFi.apk";

    static boolean moduleWifi(Context c) {
        try {
            c.getPackageManager().getPackageInfo(MODULE_WIFI, 0);
            return true;
        } catch (Exception e) {
            return false;
        }
    }

    static void installerModuleWifi(Activity a) {
        if (BuildConfig.PLAY) return;
        installerUrl(a, URL_MODULE_WIFI, MODULE_WIFI, "le module Wi-Fi Zeus");
    }

    static void installer(final Activity a, final SharedPreferences p) {
        if (BuildConfig.PLAY) return;
        final String url = p.getString("maj_url", "");
        final String version = p.getString("maj_version", "");
        if (url.isEmpty()) return;
        installerUrl(a, url, a.getPackageName(), "Zeus " + version);
    }

    private static void installerUrl(final Activity a, final String url, final String paquet, String nom) {

        if (Build.VERSION.SDK_INT >= 26 && !a.getPackageManager().canRequestPackageInstalls()) {
            Toast.makeText(a, "Autorise Zeus à installer ses mises à jour, puis reviens avec Retour",
                    Toast.LENGTH_LONG).show();
            try {
                a.startActivity(new Intent(Settings.ACTION_MANAGE_UNKNOWN_APP_SOURCES,
                        Uri.parse("package:" + a.getPackageName())));
            } catch (Exception ignore) {
            }
            return;
        }

        Toast.makeText(a, "\u26A1 Téléchargement de " + nom + "...", Toast.LENGTH_LONG).show();
        final Context app = a.getApplicationContext();
        final Handler ui = new Handler(Looper.getMainLooper());
        new Thread(new Runnable() {
            @Override
            public void run() {
                PackageInstaller.Session session = null;
                try {
                    PackageInstaller pi = app.getPackageManager().getPackageInstaller();
                    PackageInstaller.SessionParams params =
                            new PackageInstaller.SessionParams(PackageInstaller.SessionParams.MODE_FULL_INSTALL);
                    params.setAppPackageName(paquet);
                    int id = pi.createSession(params);
                    session = pi.openSession(id);

                    HttpURLConnection c = (HttpURLConnection) new URL(url).openConnection();
                    c.setInstanceFollowRedirects(true);
                    c.setConnectTimeout(15000);
                    c.setReadTimeout(30000);
                    c.setRequestProperty("User-Agent", "ZeusTV");
                    long taille = c.getContentLength();
                    InputStream in = c.getInputStream();
                    OutputStream out = session.openWrite("zeus.apk", 0, taille > 0 ? taille : -1);
                    byte[] buf = new byte[65536];
                    int n;
                    while ((n = in.read(buf)) > 0) out.write(buf, 0, n);
                    session.fsync(out);
                    out.close();
                    in.close();
                    c.disconnect();

                    int flags = PendingIntent.FLAG_UPDATE_CURRENT;
                    if (Build.VERSION.SDK_INT >= 31) flags |= PendingIntent.FLAG_MUTABLE;
                    PendingIntent retour = PendingIntent.getBroadcast(app, id,
                            new Intent(app, MajReceiver.class), flags);
                    session.commit(retour.getIntentSender());
                    session.close();
                } catch (final Exception e) {
                    if (session != null) session.abandon();
                    ui.post(new Runnable() {
                        @Override
                        public void run() {
                            Toast.makeText(app, "Mise à jour impossible : vérifie le Wi-Fi et réessaie",
                                    Toast.LENGTH_LONG).show();
                        }
                    });
                }
            }
        }).start();
    }
}
