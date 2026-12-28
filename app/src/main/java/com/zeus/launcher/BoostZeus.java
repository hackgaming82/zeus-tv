package com.zeus.launcher;

import android.content.Context;
import android.content.SharedPreferences;
import android.os.Build;

import java.io.IOException;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Locale;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * Zeus Boost, version integree : les memes etapes que ZEUS_BOOST.bat, faites par la tele elle-meme
 * a travers son debogage reseau. Tout ce qui est change est note dans un journal pour pouvoir
 * tout annuler (le journal est aussi garde dans /data/local/tmp, hors des donnees de Zeus).
 */
final class BoostZeus {

    interface Suivi {
        void etape(String texte, boolean ok);
    }

    static final String JOURNAL = "/data/local/tmp/zeus_boost_journal.txt";
    private static final String ZEUS = "com.zeus.launcher";
    private static final String SERVICE = "com.zeus.launcher/com.zeus.launcher.ZeusAccueilService";

    /** Services Google TV / Android TV inutiles (aucun n'est necessaire au fonctionnement de la tele). */
    private static final String[] INUTILES = {"com.google.android.tvrecommendations",
            "com.google.android.leanbacklauncher.recommendations", "com.google.android.backdrop",
            "com.google.android.apps.tv.dreamx", "com.google.android.play.games", "com.google.android.feedback",
            "com.google.android.tv.bugreportsender", "com.google.android.marvin.talkback"};
    /** Accueils d'origine connus (les autres sont trouves sur la tele). */
    private static final String[] ACCUEILS = {"com.google.android.apps.tv.launcherx",
            "com.google.android.tvlauncher", "com.google.android.leanbacklauncher",
            "com.google.android.tungsten.setupwraith"};
    /** Jamais touches : reglages, tele, HDMI, telecommande, Bluetooth. */
    private static final String[] JAMAIS = {"com.android.tv.settings", "com.android.settings", ZEUS,
            "com.zeus.wifi"};
    /** Applis qu'on laisse tourner en fond (musique, VPN, claviers...). */
    private static final String[] GARDER_EN_FOND = {"zeus", "launcher", "keyboard", "ime", "inputmethod", "remote",
            "rcu", "cast", "vpn", "spotify", "music", "deezer", "radio", "podcast", "smarttube", "bluetooth"};

    private final Context c;
    private final AdbZeus adb;
    private final Suivi suivi;

    BoostZeus(Context c, AdbZeus adb, Suivi suivi) {
        this.c = c;
        this.adb = adb;
        this.suivi = suivi;
    }

    private String sh(String commande) {
        try {
            return adb.sh(commande);
        } catch (IOException e) {
            return "";
        }
    }

    private void noter(String type, String valeur) {
        sh("echo '" + type + " " + valeur.replace("'", "") + "' >> " + JOURNAL);
    }

    private boolean active(String paquetsActifs, String p) {
        return ("\n" + paquetsActifs + "\n").contains("\npackage:" + p + "\n");
    }

    // ================================================================== booster

    void booster() {
        int sdk = Build.VERSION.SDK_INT;

        // 1. Bouton Home -> Zeus (service d'accessibilite de Zeus)
        String acces = sh("settings get secure enabled_accessibility_services");
        if (!acces.contains(SERVICE)) {
            String nouv = acces.isEmpty() || acces.equals("null") ? SERVICE : acces + ":" + SERVICE;
            sh("settings put secure enabled_accessibility_services " + nouv);
            sh("settings put secure accessibility_enabled 1");
            noter("acces", "1");
        }
        suivi.etape("Bouton Home : ouvre Zeus", true);

        // 2. Autorisations de Zeus
        List<String> droits = new ArrayList<>();
        Collections.addAll(droits, "android.permission.WRITE_SECURE_SETTINGS",
                "android.permission.ACCESS_FINE_LOCATION", "android.permission.ACCESS_COARSE_LOCATION",
                "android.permission.GET_ACCOUNTS", "android.permission.CHANGE_CONFIGURATION");
        if (sdk >= 31) {
            droits.add("android.permission.BLUETOOTH_SCAN");
            droits.add("android.permission.BLUETOOTH_CONNECT");
        }
        int refus = 0;
        for (String d : droits) {
            if (!sh("pm grant " + ZEUS + " " + d).isEmpty()) refus++;
        }
        sh("appops set " + ZEUS + " WRITE_SETTINGS allow");
        sh("appops set " + ZEUS + " GET_USAGE_STATS allow");
        if (!BuildConfig.PLAY) sh("appops set " + ZEUS + " REQUEST_INSTALL_PACKAGES allow");
        StringBuilder liste = new StringBuilder();
        for (String d : droits) liste.append(liste.length() == 0 ? "" : ",").append(d);
        noter("droits", liste.toString());
        suivi.etape(refus == 0 ? "Zeus a toutes ses autorisations"
                : "Autorisations : " + refus + " refusée(s) par la télé", refus == 0);

        // 3. Compte Google (Android le cache aux applis ; l'adresse reste sur la tele)
        Matcher m = Pattern.compile("name=([^,\\s}]+@[^,\\s}]+),\\s*type=com\\.google").matcher(sh("dumpsys account"));
        if (m.find()) {
            c.getSharedPreferences("zeus", Context.MODE_PRIVATE).edit().putString("compte_email", m.group(1)).apply();
            suivi.etape("Compte Google reconnu", true);
        }

        // 4. Accueils d'origine coupes (ils ne tournent plus en fond)
        List<String> accueils = new ArrayList<>();
        Collections.addAll(accueils, ACCUEILS);
        for (String l : sh("cmd package query-activities --brief -a android.intent.action.MAIN "
                + "-c android.intent.category.HOME").split("\n")) {
            Matcher mm = Pattern.compile("^\\s*([a-zA-Z][\\w.]+)/").matcher(l);
            if (mm.find() && !accueils.contains(mm.group(1))) accueils.add(mm.group(1));
        }
        String actifs = sh("pm list packages -e");
        for (String p : accueils) {
            if (jamais(p) || !active(actifs, p)) continue;
            if (sh("pm disable-user --user 0 " + p).contains("disabled")) noter("appli", p);
        }
        sh("cmd package set-home-activity " + ZEUS + "/.MainActivity");
        suivi.etape("Accueil d'origine coupé", true);

        // 5. Ecran de veille Zeus
        String veille = sh("settings get secure screensaver_components");
        if (!veille.contains(ZEUS)) {
            noter("veille", veille.isEmpty() ? "null" : veille);
            sh("settings put secure screensaver_components " + ZEUS + "/" + ZEUS + ".ZeusVeille");
            sh("settings put secure screensaver_enabled 1");
        }
        suivi.etape("Écran de veille Zeus", true);

        // 6. Services inutiles
        int n = 0;
        for (String p : INUTILES) {
            if (!active(actifs, p)) continue;
            if (sh("pm disable-user --user 0 " + p).contains("disabled")) {
                noter("appli", p);
                n++;
            }
        }
        suivi.etape("Services inutiles coupés : " + n, true);

        // 7. Animations du systeme plus rapides
        for (String k : new String[]{"window_animation_scale", "transition_animation_scale", "animator_duration_scale"}) {
            sh("settings put global " + k + " 0.5");
        }
        noter("animations", "0.5");
        suivi.etape("Menus de la télé 2× plus rapides", true);

        // 8. Caches
        sh("pm trim-caches 999G");
        suivi.etape("Caches vidés", true);

        // 9. Applis : plus de fonctionnement en fond quand on ne s'en sert pas
        if (sdk >= 28) {
            n = 0;
            for (String l : sh("pm list packages -3").split("\n")) {
                String p = l.replace("package:", "").trim();
                if (p.isEmpty() || jamais(p) || garder(p)) continue;
                sh("cmd appops set " + p + " RUN_ANY_IN_BACKGROUND ignore");
                sh("am set-standby-bucket " + p + " rare");
                noter("fond", p);
                n++;
            }
            suivi.etape("Applis allégées (plus de fond inutile) : " + n, true);
        }

        // 10. Memoire
        long ram = Theme.ramMo;
        if (sdk >= 29 && ram > 0 && ram <= 3200) {
            int max = ram <= 2100 ? 12 : 20;
            sh("device_config put activity_manager max_cached_processes " + max);
            if (sdk >= 30) sh("device_config set_sync_disabled_for_tests persistent");
            noter("memoire", String.valueOf(max));
            suivi.etape("Mémoire mieux gérée (" + max + " applis gardées au lieu de 32)", true);
        }
        SharedPreferences p = c.getSharedPreferences("zeus", Context.MODE_PRIVATE);
        p.edit().putBoolean("boost_fait", true).putLong("boost_date", System.currentTimeMillis()).apply();
    }

    // ================================================================== annuler

    /** @return false si aucun boost n'a ete trouve sur cette tele. */
    boolean annuler() {
        String journal = sh("cat " + JOURNAL + " 2>/dev/null");
        if (journal.isEmpty() || journal.contains("No such file")) return false;
        String[] lignes = journal.split("\n");
        for (int i = lignes.length - 1; i >= 0; i--) {
            String[] l = lignes[i].trim().split(" ", 2);
            if (l.length < 2) continue;
            String v = l[1].trim();
            switch (l[0]) {
                case "appli":
                    sh("cmd package install-existing " + v);
                    sh("pm enable " + v);
                    suivi.etape("Réactivé : " + v, true);
                    break;
                case "fond":
                    sh("cmd appops set " + v + " RUN_ANY_IN_BACKGROUND allow");
                    sh("am set-standby-bucket " + v + " active");
                    break;
                case "memoire":
                    sh("device_config delete activity_manager max_cached_processes");
                    sh("device_config set_sync_disabled_for_tests none");
                    suivi.etape("Mémoire : réglage d'origine", true);
                    break;
                case "veille":
                    if (v.equals("null")) sh("settings delete secure screensaver_components");
                    else sh("settings put secure screensaver_components " + v);
                    suivi.etape("Écran de veille d'origine", true);
                    break;
                case "animations":
                    for (String k : new String[]{"window_animation_scale", "transition_animation_scale",
                            "animator_duration_scale"}) {
                        sh("settings put global " + k + " 1");
                    }
                    suivi.etape("Animations : vitesse d'origine", true);
                    break;
                case "acces":
                    StringBuilder reste = new StringBuilder();
                    for (String s : sh("settings get secure enabled_accessibility_services").split(":")) {
                        if (s.isEmpty() || s.equals("null") || s.equals(SERVICE)) continue;
                        reste.append(reste.length() == 0 ? "" : ":").append(s);
                    }
                    if (reste.length() > 0) sh("settings put secure enabled_accessibility_services " + reste);
                    else sh("settings delete secure enabled_accessibility_services");
                    suivi.etape("Bouton Home : rendu à la télé", true);
                    break;
                case "droits":
                    // On garde les autorisations de Zeus tant qu'il est installe (elles ne changent rien a la tele)
                    break;
                default:
                    break;
            }
        }
        sh("rm " + JOURNAL);
        c.getSharedPreferences("zeus", Context.MODE_PRIVATE).edit().putBoolean("boost_fait", false).apply();
        return true;
    }

    /** Coupe le debogage reseau a la fin (recommande : personne d'autre ne peut s'en servir). */
    void couperDebogage() {
        try {
            adb.sh("settings put global adb_enabled 0");
        } catch (IOException ignore) {
            // la connexion se coupe d'elle-meme : c'est normal
        }
    }

    private static boolean jamais(String p) {
        String l = p.toLowerCase(Locale.ROOT);
        for (String j : JAMAIS) if (l.equals(j)) return true;
        // Tele, HDMI, telecommande, Bluetooth : jamais touches
        return l.contains("tvinput") || l.contains("hdmi") || l.contains("rcu") || l.contains("bluetooth")
                || l.contains("tv.settings") || l.endsWith(".tv");
    }

    private static boolean garder(String p) {
        String l = p.toLowerCase(Locale.ROOT);
        for (String g : GARDER_EN_FOND) if (l.contains(g)) return true;
        return false;
    }
}
