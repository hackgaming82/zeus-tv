package com.zeus.launcher;

import android.accessibilityservice.AccessibilityService;
import android.content.Context;
import android.content.Intent;
import android.content.pm.ResolveInfo;
import android.os.SystemClock;
import android.provider.Settings;
import android.view.KeyEvent;
import android.view.accessibility.AccessibilityEvent;

import java.util.HashSet;
import java.util.Set;

/**
 * Fait ouvrir Zeus quand la tele affiche son accueil d'origine (bouton Home),
 * sans ordinateur ni ADB. Ne lit jamais le contenu de l'ecran : il regarde
 * seulement le nom de l'appli qui vient de s'afficher.
 */
public class ZeusAccueilService extends AccessibilityService {

    private final Set<String> accueils = new HashSet<>();
    private long dernier;

    static boolean actif(Context c) {
        try {
            String s = Settings.Secure.getString(c.getContentResolver(),
                    Settings.Secure.ENABLED_ACCESSIBILITY_SERVICES);
            return s != null && s.contains(c.getPackageName() + "/");
        } catch (Exception e) {
            return false;
        }
    }

    /** Zeus est-il deja l'accueil par defaut (teles qui laissent choisir) ? */
    static boolean accueilParDefaut(Context c) {
        try {
            ResolveInfo ri = c.getPackageManager().resolveActivity(
                    new Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_HOME), 0);
            return ri != null && ri.activityInfo != null
                    && c.getPackageName().equals(ri.activityInfo.packageName);
        } catch (Exception e) {
            return false;
        }
    }

    @Override
    protected void onServiceConnected() {
        super.onServiceConnected();
        majAccueils();
    }

    private void majAccueils() {
        accueils.clear();
        try {
            for (ResolveInfo ri : getPackageManager().queryIntentActivities(
                    new Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_HOME), 0)) {
                accueils.add(ri.activityInfo.packageName);
            }
        } catch (Exception ignore) {
        }
        accueils.add("com.google.android.apps.tv.launcherx");
        accueils.add("com.google.android.tvlauncher");
        accueils.add("com.google.android.leanbacklauncher");
        accueils.remove(getPackageName());
        accueils.remove("com.android.settings");
        accueils.remove("com.android.tv.settings");
        accueils.remove("com.android.tv.settings");
    }

    @Override
    public void onAccessibilityEvent(AccessibilityEvent e) {
        if (e == null || e.getEventType() != AccessibilityEvent.TYPE_WINDOW_STATE_CHANGED) return;
        CharSequence p = e.getPackageName();
        if (p == null || !accueils.contains(p.toString())) return;

        // Seulement l'ecran d'accueil lui-meme : on laisse la recherche vocale,
        // les reglages rapides, etc. de l'accueil d'origine fonctionner.
        CharSequence cl = e.getClassName();
        String classe = cl == null ? "" : cl.toString().toLowerCase();
        if (classe.contains("search") || classe.contains("voice") || classe.contains("dialog")
                || classe.contains("setting") || classe.contains("profile")) return;
        if (!(classe.contains("home") || classe.contains("main") || classe.contains("launcher"))) return;

        if (!getSharedPreferences("zeus", MODE_PRIVATE).getBoolean("home_zeus", true)) return;
        long maintenant = SystemClock.uptimeMillis();
        if (maintenant - dernier < 1200) return;
        dernier = maintenant;
        try {
            startActivity(new Intent(this, MainActivity.class)
                    .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_CLEAR_TOP
                            | Intent.FLAG_ACTIVITY_NO_ANIMATION));
        } catch (Exception ignore) {
        }
    }

    private VolumeZeus volume;

    /** Touches de volume : grande barre Zeus, un cran par appui. Toutes les autres touches passent. */
    @Override
    protected boolean onKeyEvent(KeyEvent e) {
        try {
            if (!VolumeZeus.actif(getSharedPreferences("zeus", MODE_PRIVATE))) return false;
            if (volume == null) volume = new VolumeZeus(this);
            return volume.touche(e);
        } catch (Exception ex) {
            return false;
        }
    }

    @Override
    public void onInterrupt() {
    }
}
