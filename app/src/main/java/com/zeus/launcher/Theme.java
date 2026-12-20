package com.zeus.launcher;

import android.app.ActivityManager;
import android.content.Context;
import android.content.SharedPreferences;

/** Couleurs du theme Zeus et niveau d'animation selon la RAM de la tele. */
final class Theme {

    static final String AUTEUR = "Henzo";
    static final String VERSION = BuildConfig.VERSION_NAME;

    // Couleurs fixes (style Zeus IA)
    static final int FOND = 0xFF0B0A12;
    static final int CARTE = 0xFF16141F;
    static final int CARTE_FOCUS = 0xFF221C36;
    static final int BORD = 0x1AFFFFFF;
    static final int TEXTE_DOUX = 0xFF8E86A8;
    static final int CYAN = 0xFF22D3EE;
    static final int VERT = 0xFF22C55E;
    static final int GRIS = 0xFF52525B;

    // Themes : { accent, accent fonce, accent clair }
    static final String[] NOMS = {"Violet Zeus", "Cyan électrique", "Rouge foudre", "Or olympien"};
    private static final int[][] COULEURS = {
            {0xFF8B5CF6, 0xFF6D28D9, 0xFFC4B5FD},
            {0xFF22D3EE, 0xFF0E7490, 0xFFA5F3FC},
            {0xFFF43F5E, 0xFFBE123C, 0xFFFDA4AF},
            {0xFFF59E0B, 0xFFB45309, 0xFFFDE68A},
    };

    // Profils d'animation
    static final int ECO = 0;      // 1,5 Go et moins : aucune animation
    static final int LEGER = 1;    // 2 Go : animations essentielles
    static final int COMPLET = 2;  // 3 Go et plus : tout

    static long ramMo = 0;

    private Theme() {
    }

    static int index(SharedPreferences p) {
        int i = p.getInt("theme", 0);
        return (i < 0 || i >= NOMS.length) ? 0 : i;
    }

    static int accent(SharedPreferences p) {
        return COULEURS[index(p)][0];
    }

    static int fonce(SharedPreferences p) {
        return COULEURS[index(p)][1];
    }

    static int clair(SharedPreferences p) {
        return COULEURS[index(p)][2];
    }

    static int alpha(int couleur, int a) {
        return (couleur & 0x00FFFFFF) | (a << 24);
    }

    static int profil(Context c, SharedPreferences p) {
        try {
            ActivityManager am = (ActivityManager) c.getSystemService(Context.ACTIVITY_SERVICE);
            ActivityManager.MemoryInfo mi = new ActivityManager.MemoryInfo();
            am.getMemoryInfo(mi);
            ramMo = mi.totalMem / (1024 * 1024);
            String choix = p.getString("animations", "auto");
            if (choix.equals("on")) return COMPLET;
            if (choix.equals("off")) return ECO;
            // Les animations de Zeus sont legeres : seulement coupees sur les toutes petites teles.
            if (ramMo < 1200) return ECO;
            if (am.isLowRamDevice() || ramMo < 2600) return LEGER;
            return COMPLET;
        } catch (Exception e) {
            return LEGER;
        }
    }

    static String nomProfil(int profil) {
        return profil == ECO ? "éco" : profil == LEGER ? "léger" : "complet";
    }

    static String libelleAnimations(SharedPreferences p, int profil) {
        String c = p.getString("animations", "auto");
        if (c.equals("on")) return "Toujours";
        if (c.equals("off")) return "Jamais";
        return "Auto \u00B7 " + nomProfil(profil);
    }

    static void animationsSuivantes(SharedPreferences p) {
        String c = p.getString("animations", "auto");
        p.edit().putString("animations", c.equals("auto") ? "on" : c.equals("on") ? "off" : "auto").apply();
    }
}
