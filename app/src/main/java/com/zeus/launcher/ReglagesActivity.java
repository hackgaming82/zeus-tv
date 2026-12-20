package com.zeus.launcher;

import android.app.Activity;
import android.app.ActivityManager;
import android.app.AlertDialog;
import android.content.Context;
import android.content.Intent;
import android.content.SharedPreferences;
import android.content.pm.ApplicationInfo;
import android.content.pm.PackageManager;
import android.graphics.Color;
import android.graphics.Typeface;
import android.graphics.drawable.Drawable;
import android.graphics.drawable.GradientDrawable;
import android.graphics.drawable.LayerDrawable;
import android.os.Build;
import android.os.Bundle;
import android.os.Environment;
import android.os.StatFs;
import android.net.ConnectivityManager;
import android.net.NetworkInfo;
import android.provider.Settings;
import android.text.InputType;
import android.util.TypedValue;
import android.view.Gravity;
import android.view.View;
import android.view.animation.DecelerateInterpolator;
import android.view.animation.OvershootInterpolator;
import android.widget.EditText;
import android.widget.FrameLayout;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;
import android.widget.Toast;

import java.net.Inet4Address;
import java.net.InetAddress;
import java.net.NetworkInterface;
import java.text.SimpleDateFormat;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.Date;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Set;

/** Ecran "Réglages Zeus", dans le meme style que l'accueil. */
public class ReglagesActivity extends Activity {

    private SharedPreferences prefs;
    private int profil;
    private int acc, accFonce, accClair;
    private OrbeView orbe;
    private LinearLayout liste;
    private int index;
    private boolean nettoyage;
    private boolean parametres;
    private boolean dejaAffiche;

    /** Applis inutiles connues (services Google TV + applis partenaires preinstallees). */
    static final String[][] INUTILES = {
            {"com.google.android.tvrecommendations", "Recommandations TV (tournent en fond)"},
            {"com.google.android.leanbacklauncher.recommendations", "Recommandations de l'accueil"},
            {"com.google.android.backdrop", "Écran de veille Mode Ambiant"},
            {"com.google.android.apps.tv.dreamx", "Écran de veille Google TV"},
            {"com.google.android.play.games", "Google Play Jeux"},
            {"com.google.android.youtube.tvmusic", "YouTube Music"},
            {"com.google.android.youtube.tvkids", "YouTube Kids"},
            {"com.google.android.videos", "Google TV Films"},
            {"com.google.android.feedback", "Google Feedback"},
            {"com.google.android.tv.bugreportsender", "Rapports de bugs"},
            {"tv.pluto.android", "Pluto TV"},
            {"com.rakutentv.androidtv", "Rakuten TV"},
            {"com.tubitv", "Tubi"},
            {"com.zattoo.player", "Zattoo"},
            {"com.spotify.tv.android", "Spotify"},
            {"com.facebook.katana", "Facebook"},
            {"com.plexapp.android", "Plex"},
            {"com.molotov.android.tv", "Molotov"},
    };

    @Override
    protected void onCreate(Bundle etat) {
        super.onCreate(etat);
        prefs = getSharedPreferences("zeus", MODE_PRIVATE);
        profil = Theme.profil(this, prefs);
        acc = Theme.accent(prefs);
        accFonce = Theme.fonce(prefs);
        accClair = Theme.clair(prefs);
        nettoyage = "nettoyage".equals(getIntent().getStringExtra("mode"));
        parametres = "parametres".equals(getIntent().getStringExtra("mode"));
        setContentView(construire());
        remplir(etat != null ? etat.getString("focus") : getIntent().getStringExtra("focus"));
        if (!nettoyage && !parametres) {
            MajZeus.verifierEnFond(prefs, new Runnable() {
                @Override
                public void run() {
                    if (MajZeus.dispo(prefs) && !isFinishing()) {
                        View f = getCurrentFocus();
                        index = 1000;
                        remplir(f != null && f.getTag() != null ? f.getTag().toString() : null);
                    }
                }
            }, true);
        }
    }

    @Override
    protected void onSaveInstanceState(Bundle b) {
        super.onSaveInstanceState(b);
        View f = getCurrentFocus();
        if (f != null && f.getTag() != null) b.putString("focus", f.getTag().toString());
    }

    @Override
    protected void onResume() {
        super.onResume();
        if (profil != Theme.ECO) orbe.demarrer();
        if (dejaAffiche) {
            View f = getCurrentFocus();
            index = 1000;   // pas d'animation d'entree au rafraichissement
            remplir(f != null && f.getTag() != null ? f.getTag().toString() : null);
        }
        dejaAffiche = true;
    }

    @Override
    protected void onPause() {
        orbe.arreter();
        super.onPause();
    }

    @Override
    public void finish() {
        super.finish();
        overridePendingTransition(android.R.anim.fade_in, android.R.anim.fade_out);
    }

    // ------------------------------------------------------------ outils

    private int dp(float v) {
        return (int) TypedValue.applyDimension(TypedValue.COMPLEX_UNIT_DIP, v,
                getResources().getDisplayMetrics());
    }

    private TextView texte(String s, float sp, int couleur, boolean gras) {
        TextView t = new TextView(this);
        t.setText(s);
        t.setTextSize(TypedValue.COMPLEX_UNIT_SP, sp);
        t.setTextColor(couleur);
        t.setTypeface(Typeface.create("sans-serif", gras ? Typeface.BOLD : Typeface.NORMAL));
        return t;
    }

    private GradientDrawable halo(float cx, float cy, int couleur, float rayonDp) {
        GradientDrawable g = new GradientDrawable();
        g.setGradientType(GradientDrawable.RADIAL_GRADIENT);
        g.setColors(new int[]{couleur, 0x00000000});
        g.setGradientCenter(cx, cy);
        g.setGradientRadius(dp(rayonDp));
        return g;
    }

    // ------------------------------------------------------------ ecran

    private View construire() {
        LinearLayout racine = new LinearLayout(this);
        GradientDrawable base = new GradientDrawable();
        base.setColor(Theme.FOND);
        racine.setBackground(new LayerDrawable(new Drawable[]{
                base,
                halo(0.15f, 0.30f, Theme.alpha(acc, 0x40), 520),
                halo(0.95f, 1.0f, 0x1A0891B2, 420),
        }));

        // ---- Colonne de gauche : identite Zeus
        LinearLayout gauche = new LinearLayout(this);
        gauche.setOrientation(LinearLayout.VERTICAL);
        gauche.setGravity(Gravity.CENTER_HORIZONTAL);
        gauche.setPadding(dp(36), dp(48), dp(24), dp(32));
        GradientDrawable fondGauche = new GradientDrawable(GradientDrawable.Orientation.TOP_BOTTOM,
                new int[]{0x66140F24, 0x22140F24});
        gauche.setBackground(fondGauche);

        orbe = new OrbeView(this);
        orbe.setCouleurs(acc, accClair);
        orbe.setEclairs(profil != Theme.ECO);
        orbe.setImagesParSeconde(profil == Theme.COMPLET ? 30 : 20);
        gauche.addView(orbe, new LinearLayout.LayoutParams(dp(150), dp(150)));

        TextView titre = texte(nettoyage ? "Alléger" : parametres ? "Paramètres" : "Réglages Zeus",
                parametres ? 28 : 26, Color.WHITE, true);
        titre.setPadding(0, dp(12), 0, 0);
        gauche.addView(titre);
        TextView sous = texte("Zeus TV " + Theme.VERSION, 14, accClair, true);
        gauche.addView(sous);

        // Jauge de memoire
        gauche.addView(jaugeMemoire(), new LinearLayout.LayoutParams(dp(220), -2));

        View espace = new View(this);
        gauche.addView(espace, new LinearLayout.LayoutParams(1, 0, 1f));
        TextView credit = texte("Créé par " + Theme.AUTEUR, 12, Theme.TEXTE_DOUX, true);
        gauche.addView(credit);
        racine.addView(gauche, new LinearLayout.LayoutParams(dp(300), -1));

        // ---- Colonne de droite : la liste des reglages
        ScrollView defil = new ScrollView(this);
        defil.setVerticalScrollBarEnabled(false);
        defil.setClipChildren(false);
        liste = new LinearLayout(this);
        liste.setOrientation(LinearLayout.VERTICAL);
        liste.setPadding(dp(28), dp(36), dp(56), dp(40));
        liste.setClipChildren(false);
        liste.setClipToPadding(false);
        defil.addView(liste);
        racine.addView(defil, new LinearLayout.LayoutParams(0, -1, 1f));

        if (profil != Theme.ECO) {
            orbe.setAlpha(0f);
            orbe.setScaleX(0.7f);
            orbe.setScaleY(0.7f);
            orbe.animate().alpha(1f).scaleX(1f).scaleY(1f).setDuration(450)
                    .setInterpolator(new OvershootInterpolator(1.5f)).start();
        }
        return racine;
    }

    private View jaugeMemoire() {
        LinearLayout bloc = new LinearLayout(this);
        bloc.setOrientation(LinearLayout.VERTICAL);
        bloc.setPadding(0, dp(26), 0, 0);
        long total = 0, libre = 0;
        try {
            ActivityManager am = (ActivityManager) getSystemService(Context.ACTIVITY_SERVICE);
            ActivityManager.MemoryInfo mi = new ActivityManager.MemoryInfo();
            am.getMemoryInfo(mi);
            total = mi.totalMem / (1024 * 1024);
            libre = mi.availMem / (1024 * 1024);
        } catch (Exception ignore) {
        }
        long utilise = Math.max(0, total - libre);
        TextView t = texte("MÉMOIRE DE LA TÉLÉ", 10, Theme.TEXTE_DOUX, true);
        t.setLetterSpacing(0.18f);
        bloc.addView(t);

        FrameLayout barre = new FrameLayout(this);
        GradientDrawable fond = new GradientDrawable();
        fond.setCornerRadius(dp(4));
        fond.setColor(0x22FFFFFF);
        barre.setBackground(fond);
        LinearLayout.LayoutParams bp = new LinearLayout.LayoutParams(-1, dp(8));
        bp.setMargins(0, dp(8), 0, dp(6));
        bloc.addView(barre, bp);

        LinearLayout rempl = new LinearLayout(this);
        View plein = new View(this);
        GradientDrawable g = new GradientDrawable(GradientDrawable.Orientation.LEFT_RIGHT,
                new int[]{accFonce, acc});
        g.setCornerRadius(dp(4));
        plein.setBackground(g);
        float part = total > 0 ? utilise / (float) total : 0f;
        rempl.addView(plein, new LinearLayout.LayoutParams(0, -1, part));
        rempl.addView(new View(this), new LinearLayout.LayoutParams(0, -1, 1f - part));
        barre.addView(rempl, new FrameLayout.LayoutParams(-1, -1));
        if (profil != Theme.ECO) {
            plein.setPivotX(0);
            plein.setScaleX(0f);
            plein.animate().scaleX(1f).setStartDelay(250).setDuration(900)
                    .setInterpolator(new DecelerateInterpolator()).start();
        }

        bloc.addView(texte(String.format("%.1f Go utilises sur %.1f Go", utilise / 1024f, total / 1024f),
                12, Color.WHITE, false));
        return bloc;
    }

    private TextView section(String s) {
        TextView t = texte(s, 11, Theme.TEXTE_DOUX, true);
        t.setLetterSpacing(0.18f);
        t.setPadding(dp(8), dp(18), 0, dp(4));
        return t;
    }

    /** Une ligne de reglage : icone, titre, description, valeur. */
    private View ligne(String tag, int icone, String titre, String description, String valeur,
                       final Runnable action) {
        final TuileView t = new TuileView(this, acc, accClair, profil != Theme.ECO, dp(14), dp(2));
        t.setTag(tag);
        t.setFocusable(true);
        t.setClickable(true);
        final GradientDrawable fond = new GradientDrawable();
        fond.setCornerRadius(dp(14));
        fond.setColor(Theme.CARTE);
        fond.setStroke(dp(1), Theme.BORD);
        t.setBackground(fond);
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(-1, -2);
        lp.setMargins(0, dp(5), 0, dp(5));
        t.setLayoutParams(lp);

        LinearLayout h = new LinearLayout(this);
        h.setGravity(Gravity.CENTER_VERTICAL);
        h.setPadding(dp(16), dp(13), dp(18), dp(13));

        FrameLayout boite = new FrameLayout(this);
        GradientDrawable fi = new GradientDrawable();
        fi.setCornerRadius(dp(10));
        fi.setColor(Theme.alpha(acc, 0x33));
        boite.setBackground(fi);
        boite.setPadding(dp(9), dp(9), dp(9), dp(9));
        ImageView im = new ImageView(this);
        im.setImageResource(icone);
        boite.addView(im, new FrameLayout.LayoutParams(-1, -1));
        h.addView(boite, new LinearLayout.LayoutParams(dp(42), dp(42)));

        LinearLayout textes = new LinearLayout(this);
        textes.setOrientation(LinearLayout.VERTICAL);
        textes.setPadding(dp(16), 0, dp(12), 0);
        textes.addView(texte(titre, 16, Color.WHITE, true));
        if (description != null) textes.addView(texte(description, 12, Theme.TEXTE_DOUX, false));
        h.addView(textes, new LinearLayout.LayoutParams(0, -2, 1f));

        if (valeur != null) {
            TextView v = texte(valeur, 13, accClair, true);
            GradientDrawable pf = new GradientDrawable();
            pf.setCornerRadius(dp(20));
            pf.setColor(Theme.alpha(acc, 0x2A));
            pf.setStroke(dp(1), Theme.alpha(acc, 0x66));
            v.setBackground(pf);
            v.setPadding(dp(14), dp(6), dp(14), dp(6));
            h.addView(v);
        } else {
            h.addView(texte("\u203A", 26, Theme.TEXTE_DOUX, true));
        }
        t.addView(h, new FrameLayout.LayoutParams(-1, -2));

        t.setOnFocusChangeListener(new View.OnFocusChangeListener() {
            @Override
            public void onFocusChange(View v, boolean f) {
                v.animate().scaleX(f ? 1.025f : 1f).scaleY(f ? 1.025f : 1f)
                        .translationX(f ? dp(6) : 0)
                        .setDuration(profil == Theme.ECO ? 0 : 150)
                        .setInterpolator(new DecelerateInterpolator()).start();
                fond.setColor(f ? Theme.CARTE_FOCUS : Theme.CARTE);
                fond.setStroke(dp(1), f ? Color.TRANSPARENT : Theme.BORD);
            }
        });
        t.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                action.run();
            }
        });

        if (profil != Theme.ECO && index < 1000) {
            t.setAlpha(0f);
            t.setTranslationX(dp(30));
            t.animate().alpha(1f).translationX(0).setStartDelay(120 + index * 45L).setDuration(380)
                    .setInterpolator(new DecelerateInterpolator()).start();
        }
        index++;
        return t;
    }

    // ------------------------------------------------------------ contenu

    private void remplir(String focusTag) {
        liste.removeAllViews();
        if (index < 1000) index = 0;
        if (nettoyage) {
            remplirNettoyage(focusTag);
            return;
        }
        if (parametres) {
            remplirParametres(focusTag);
            return;
        }
        String prenom = prefs.getString("prenom", "");

        liste.addView(section("PREMIERS PAS"));
        final boolean homeOk = ZeusAccueilService.accueilParDefaut(this) || ZeusAccueilService.actif(this);
        liste.addView(ligne("home", R.drawable.ic_maison, "Zeus sur le bouton Home",
                homeOk ? "Le bouton Home de ta télécommande ouvre Zeus"
                        : "Pour que le bouton Home de la télécommande ouvre Zeus",
                homeOk ? "Activé \u2713" : "À activer", new Runnable() {
                    @Override
                    public void run() {
                        activerHome();
                    }
                }));
        liste.addView(ligne("nettoyage", R.drawable.ic_etincelle, "Alléger la télé",
                "Coupe les applis qui tournent pour rien et libère la mémoire", null, new Runnable() {
                    @Override
                    public void run() {
                        startActivity(new Intent(ReglagesActivity.this, ReglagesActivity.class)
                                .putExtra("mode", "nettoyage"));
                    }
                }));

        liste.addView(section("PERSONNALISATION"));
        liste.addView(ligne("prenom", R.drawable.ic_personne, "Ton prénom",
                "Pour un accueil à ton nom : \u00AB Bonsoir " + (prenom.isEmpty() ? "..." : prenom) + " \u00BB",
                prenom.isEmpty() ? "Ajouter" : prenom, new Runnable() {
                    @Override
                    public void run() {
                        demanderPrenom();
                    }
                }));
        liste.addView(ligne("theme", R.drawable.ic_palette, "Couleur du thème",
                "La couleur de la foudre, partout dans Zeus",
                Theme.NOMS[Theme.index(prefs)], new Runnable() {
                    @Override
                    public void run() {
                        prefs.edit().putInt("theme", (Theme.index(prefs) + 1) % Theme.NOMS.length).apply();
                        recreateAvecFocus("theme");
                    }
                }));
        liste.addView(ligne("anim", R.drawable.ic_etincelle, "Animations",
                "Auto : choisies selon la mémoire de ta télé (" + Theme.ramMo + " Mo)",
                Theme.libelleAnimations(prefs, profil), new Runnable() {
                    @Override
                    public void run() {
                        Theme.animationsSuivantes(prefs);
                        recreateAvecFocus("anim");
                    }
                }));

        liste.addView(section("ACCUEIL"));
        final boolean sources = prefs.getBoolean("sources", true);
        liste.addView(ligne("sources", R.drawable.ic_tv, "Rangée Télé & HDMI",
                "Accès direct à la TV et à tes prises HDMI",
                sources ? "Affichée" : "Masquée", new Runnable() {
                    @Override
                    public void run() {
                        prefs.edit().putBoolean("sources", !sources).apply();
                        remplir("sources");
                    }
                }));
        final Set<String> masquees = new HashSet<>(prefs.getStringSet("masquees", new HashSet<String>()));
        liste.addView(ligne("masquees", R.drawable.ic_oeil, "Applis masquées",
                masquees.isEmpty() ? "Appui long sur une appli de l'accueil > « Masquer »"
                        : "Choisis celles à faire réapparaître",
                String.valueOf(masquees.size()), new Runnable() {
                    @Override
                    public void run() {
                        reafficherApplis();
                    }
                }));
        liste.addView(ligne("favoris", R.drawable.ic_reset, "Favoris par défaut",
                "Remet Netflix, YouTube, Prime Video... en haut", null, new Runnable() {
                    @Override
                    public void run() {
                        prefs.edit().remove("favoris").apply();
                        ZeusDialogue.bulle(ReglagesActivity.this, "Favoris remis par défaut");
                    }
                }));
        liste.addView(ligne("accueil", R.drawable.ic_maison, "Revoir l'intro",
                "Rejoue l'éclair de démarrage de Zeus", null, new Runnable() {
                    @Override
                    public void run() {
                        prefs.edit().putBoolean("bienvenue_vue", false).apply();
                        Intent i = new Intent(ReglagesActivity.this, MainActivity.class);
                        i.addFlags(Intent.FLAG_ACTIVITY_CLEAR_TASK | Intent.FLAG_ACTIVITY_NEW_TASK);
                        startActivity(i);
                        finish();
                    }
                }));

        liste.addView(section("TÉLÉ"));
        liste.addView(ligne("android", R.drawable.ic_reglages, "Paramètres de la télé",
                "Réseau, image, son, comptes...", null, new Runnable() {
                    @Override
                    public void run() {
                        try {
                            startActivity(new Intent(Settings.ACTION_SETTINGS));
                        } catch (Exception ignore) {
                        }
                    }
                }));
        liste.addView(ligne("memoire", R.drawable.ic_puce, "Mémoire",
                Theme.ramMo + " Mo de RAM \u00B7 niveau d'animation : " + Theme.nomProfil(profil),
                null, new Runnable() {
                    @Override
                    public void run() {
                        ZeusDialogue.bulle(ReglagesActivity.this, "Zeus coupe ses animations et libère sa mémoire dès que tu ouvres une appli.");
                    }
                }));

        liste.addView(section("À PROPOS"));
        final boolean majDispo = MajZeus.dispo(prefs);
        liste.addView(ligne("maj", R.drawable.ic_reset, majDispo ? "Mettre à jour Zeus" : "Mises à jour",
                majDispo ? "La version " + prefs.getString("maj_version", "") + " est prête, par le Wi-Fi"
                        : "Zeus vérifie tout seul, toutes les heures",
                majDispo ? "\u26A1 Installer" : "Vérifier", new Runnable() {
                    @Override
                    public void run() {
                        if (MajZeus.dispo(prefs)) {
                            MajZeus.installer(ReglagesActivity.this, prefs);
                        } else {
                            ZeusDialogue.bulle(ReglagesActivity.this, "Recherche...");
                            MajZeus.verifierEnFond(prefs, new Runnable() {
                                @Override
                                public void run() {
                                    if (MajZeus.dispo(prefs)) {
                                        remplir("maj");
                                    } else {
                                        ZeusDialogue.bulle(ReglagesActivity.this, "Zeus est à jour \u2713 (version " + Theme.VERSION + ")");
                                    }
                                }
                            }, true);
                        }
                    }
                }));
        liste.addView(ligne("apropos", R.drawable.ic_info, "Zeus TV " + Theme.VERSION,
                "Accueil ultra léger \u00B7 0 pub \u00B7 créé par " + Theme.AUTEUR, null, new Runnable() {
                    @Override
                    public void run() {
                        ZeusDialogue.message(ReglagesActivity.this, "Zeus TV " + Theme.VERSION,
                                "L'écran d'accueil qui redonne vie aux télés Android.\n\n"
                                        + "\u2022 Aucune pub, aucune recommandation\n"
                                        + "\u2022 Rien ne tourne en arrière-plan\n"
                                        + "\u2022 Les animations s'adaptent à ta télé et s'arrêtent "
                                        + "dès que tu regardes autre chose\n\n"
                                        + "Créé par " + Theme.AUTEUR + ".", new String[]{"OK"}, null);
                    }
                }));

        View cible = focusTag != null ? liste.findViewWithTag(focusTag) : null;
        if (cible == null) cible = liste.findViewWithTag(homeOk ? "prenom" : "home");
        if (cible != null) cible.requestFocus();
    }

    private void recreateAvecFocus(String tag) {
        View v = liste.findViewWithTag(tag);
        if (v != null) v.requestFocus();
        recreate();
    }

    // ------------------------------------------------------------ boost (outils partages)

    /** Ferme les applis installees restees en fond. Renvoie les Mo gagnes. */
    static long liberer(Context c) {
        try {
            ActivityManager am = (ActivityManager) c.getSystemService(Context.ACTIVITY_SERVICE);
            ActivityManager.MemoryInfo avant = new ActivityManager.MemoryInfo();
            am.getMemoryInfo(avant);
            for (ApplicationInfo ai : c.getPackageManager().getInstalledApplications(0)) {
                if (ai.packageName.equals(c.getPackageName())) continue;
                if ((ai.flags & (ApplicationInfo.FLAG_SYSTEM | ApplicationInfo.FLAG_UPDATED_SYSTEM_APP)) != 0) continue;
                try {
                    am.killBackgroundProcesses(ai.packageName);
                } catch (Exception ignore) {
                }
            }
            ActivityManager.MemoryInfo apres = new ActivityManager.MemoryInfo();
            am.getMemoryInfo(apres);
            return Math.max(0, (apres.availMem - avant.availMem) / (1024 * 1024));
        } catch (Exception e) {
            return -1;
        }
    }

    private static final String[] ACCUEILS_ORIGINE = {
            "com.google.android.apps.tv.launcherx", "com.google.android.tvlauncher",
            "com.google.android.leanbacklauncher"};

    /** Nombre de services inutiles coupes sur la tele (par Zeus Boost ou a la main). */
    static int servicesCoupes(Context c) {
        int n = 0;
        PackageManager pm = c.getPackageManager();
        List<String> tous = new ArrayList<>();
        for (String[] a : INUTILES) tous.add(a[0]);
        tous.addAll(Arrays.asList(ACCUEILS_ORIGINE));
        for (String p : tous) {
            try {
                if (!pm.getApplicationInfo(p, 0).enabled) n++;
            } catch (Exception ignore) {
            }
        }
        return n;
    }

    static boolean veilleZeus(Context c) {
        try {
            String v = Settings.Secure.getString(c.getContentResolver(), "screensaver_components");
            return v != null && v.contains(c.getPackageName());
        } catch (Exception e) {
            return false;
        }
    }

    // ------------------------------------------------------------ applis masquees

    private void reafficherApplis() {
        final List<String> liste2 = new ArrayList<>(prefs.getStringSet("masquees", new HashSet<String>()));
        if (liste2.isEmpty()) {
            ZeusDialogue.bulle(this, "Aucune appli masquée");
            return;
        }
        Collections.sort(liste2);
        final String[] noms = new String[liste2.size()];
        final boolean[] coches = new boolean[liste2.size()];
        PackageManager pm = getPackageManager();
        for (int i = 0; i < liste2.size(); i++) {
            try {
                noms[i] = String.valueOf(pm.getApplicationLabel(pm.getApplicationInfo(liste2.get(i), 0)));
            } catch (Exception e) {
                noms[i] = liste2.get(i);
            }
        }
        ZeusDialogue.coches(this, "Faire réapparaître", noms, coches, new ZeusDialogue.Coches() {
            @Override
            public void valide(boolean[] c) {
                Set<String> reste = new HashSet<>();
                for (int i = 0; i < liste2.size(); i++) if (!c[i]) reste.add(liste2.get(i));
                prefs.edit().putStringSet("masquees", reste).apply();
                remplir("masquees");
            }
        });
    }

    // ------------------------------------------------------------ parametres Zeus

    /** Ouvre la premiere page de reglage qui existe sur cette tele. */
    static void ouvrirPremier(Activity a, String chemin, Intent... intents) {
        for (Intent i : intents) {
            if (i == null) continue;
            try {
                i.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
                a.startActivity(i);
                return;
            } catch (Exception ignore) {
            }
        }
        try {
            a.startActivity(new Intent(Settings.ACTION_SETTINGS).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK));
            if (chemin != null) Toast.makeText(a, "Va dans : " + chemin, Toast.LENGTH_LONG).show();
        } catch (Exception ignore) {
        }
    }

    static void ouvrirCompte(final Activity a) {
        ZeusDialogue.liste(a, "Compte Google", new String[]{
                "Se connecter / ajouter un compte Google",
                "Gérer mes comptes (déconnexion, synchro)"}, new ZeusDialogue.Choix() {
            @Override
            public void choisi(int index) {
                if (index == 0) {
                    ouvrirPremier(a, "Comptes et connexion > Ajouter un compte",
                            new Intent(Settings.ACTION_ADD_ACCOUNT)
                                    .putExtra(Settings.EXTRA_ACCOUNT_TYPES, new String[]{"com.google"}));
                } else {
                    ouvrirPremier(a, "Comptes et connexion",
                            new Intent().setClassName("com.android.tv.settings",
                                    "com.android.tv.settings.accounts.AccountsActivity"),
                            new Intent(Settings.ACTION_SYNC_SETTINGS));
                }
            }
        });
    }

    private Runnable vers(final String chemin, final Intent... intents) {
        return new Runnable() {
            @Override
            public void run() {
                ouvrirPremier(ReglagesActivity.this, chemin, intents);
            }
        };
    }

    private String reseau() {
        String type = "Non connecté";
        try {
            ConnectivityManager cm = (ConnectivityManager) getSystemService(Context.CONNECTIVITY_SERVICE);
            NetworkInfo ni = cm.getActiveNetworkInfo();
            if (ni != null && ni.isConnected()) {
                type = ni.getType() == ConnectivityManager.TYPE_ETHERNET ? "Câble" : "Wi-Fi";
            }
        } catch (Exception ignore) {
        }
        try {
            for (NetworkInterface ni : Collections.list(NetworkInterface.getNetworkInterfaces())) {
                if (!ni.isUp() || ni.isLoopback()) continue;
                for (InetAddress ad : Collections.list(ni.getInetAddresses())) {
                    if (ad instanceof Inet4Address && ad.isSiteLocalAddress()) {
                        return type + " \u00B7 " + ad.getHostAddress();
                    }
                }
            }
        } catch (Exception ignore) {
        }
        return type;
    }

    private String stockageLibre() {
        try {
            StatFs st = new StatFs(Environment.getDataDirectory().getPath());
            double libre = st.getAvailableBytes() / 1e9;
            double total = st.getTotalBytes() / 1e9;
            return String.format(Locale.FRANCE, "%.1f Go libres / %.0f", libre, total);
        } catch (Exception e) {
            return null;
        }
    }

    private void remplirParametres(String focusTag) {
        liste.addView(section("ZEUS BOOST"));
        final int coupes = servicesCoupes(this);
        liste.addView(ligne("boostetat", R.drawable.ic_eclair, coupes > 0 ? "Télé boostée par Zeus" : "Booster la télé",
                coupes > 0 ? coupes + " services inutiles coupés, mémoire mieux gérée"
                        : "Le vrai gain : un double-clic sur PC avec Zeus Boost",
                coupes > 0 ? "Actif \u2713" : "Comment ?", new Runnable() {
                    @Override
                    public void run() {
                        ZeusDialogue.message(ReglagesActivity.this, coupes > 0 ? "Télé boostée" : "Zeus Boost",
                                coupes > 0
                                        ? "Zeus Boost a allégé ta télé : accueil d'origine coupé, services inutiles "
                                        + "arrêtés, applis empêchées de tourner en fond, menus plus rapides.\n\n"
                                        + "Pour tout annuler : relance Zeus Boost sur PC et choisis 2."
                                        : "Zeus Boost va plus loin que l'appli (Android l'interdit aux applis) :\n\n"
                                        + "1. Ici : Options pour les développeurs > Débogage USB\n"
                                        + "2. Sur un PC Windows de la même box : télécharge ZEUS_BOOST.bat\n"
                                        + "   sur github.com/hackgaming82/zeus-tv\n"
                                        + "3. Double-clic dessus, puis choisis 1",
                                new String[]{"OK"}, null);
                    }
                }));
        liste.addView(ligne("boostnow", R.drawable.ic_puce, "Boost instantané",
                "Ferme les applis restées ouvertes en fond, tout de suite", null, new Runnable() {
                    @Override
                    public void run() {
                        long mo = liberer(ReglagesActivity.this);
                        ZeusDialogue.bulle(ReglagesActivity.this, mo > 20
                                ? "\u26A1 Boost : " + mo + " Mo libérés" : "\u26A1 Mémoire déjà au top");
                    }
                }));

        liste.addView(section("COMPTE ET RÉSEAU"));
        liste.addView(ligne("compte", R.drawable.ic_compte, "Compte Google",
                "Se connecter, changer de compte, gérer la synchronisation", null, new Runnable() {
                    @Override
                    public void run() {
                        ouvrirCompte(ReglagesActivity.this);
                    }
                }));
        liste.addView(ligne("wifi", R.drawable.ic_wifi, "Wi-Fi et réseau",
                "Choisir son Wi-Fi, mot de passe, câble Ethernet", reseau(),
                vers("Réseau et Internet", new Intent(Settings.ACTION_WIFI_SETTINGS),
                        new Intent(Settings.ACTION_WIRELESS_SETTINGS))));
        liste.addView(ligne("bluetooth", R.drawable.ic_bluetooth, "Bluetooth et télécommandes",
                "Associer une télécommande, une manette, un casque ou une barre de son", null,
                vers("Télécommandes et accessoires", new Intent(Settings.ACTION_BLUETOOTH_SETTINGS))));

        liste.addView(section("IMAGE ET SON"));
        liste.addView(ligne("image", R.drawable.ic_image, "Image",
                "Mode d'image, luminosité, couleurs, format de l'écran", null,
                vers("Affichage et son > Image", new Intent(Settings.ACTION_DISPLAY_SETTINGS))));
        liste.addView(ligne("son", R.drawable.ic_son, "Son",
                "Mode audio, sortie barre de son / HDMI ARC, volume", null,
                vers("Affichage et son > Son", new Intent(Settings.ACTION_SOUND_SETTINGS))));

        liste.addView(section("ALLUMAGE ET VEILLE"));
        liste.addView(ligne("demarrage", R.drawable.ic_alim, "Démarrage rapide",
                "La télé reste en veille légère et s'allume en 2 s au lieu de 30. "
                        + "Consomme un peu plus en veille.", null,
                vers("Système > Alimentation et énergie > Démarrage rapide (ou Mode veille)",
                        new Intent("android.settings.POWER_SETTINGS"),
                        new Intent("com.android.tv.settings.POWER_AND_ENERGY"))));
        final boolean veille = veilleZeus(this);
        liste.addView(ligne("veille", R.drawable.ic_lune, "Écran de veille Zeus",
                "L'orbe et l'heure en grand quand la télé ne fait rien", veille ? "Activé \u2713" : "Choisir",
                new Runnable() {
                    @Override
                    public void run() {
                        ZeusDialogue.message(ReglagesActivity.this, "Écran de veille Zeus",
                                "Dans la page qui s'ouvre, choisis « Zeus TV » comme écran de veille, "
                                        + "et règle au bout de combien de temps il s'affiche.\n\n"
                                        + "(Zeus Boost sur PC l'active directement.)",
                                new String[]{"Ouvrir", "Plus tard"}, new ZeusDialogue.Choix() {
                                    @Override
                                    public void choisi(int i) {
                                        if (i == 0) ouvrirPremier(ReglagesActivity.this,
                                                "Système > Écran de veille",
                                                new Intent(Settings.ACTION_DREAM_SETTINGS));
                                    }
                                });
                    }
                }));

        liste.addView(section("APPLIS ET STOCKAGE"));
        liste.addView(ligne("zeusalleger", R.drawable.ic_etincelle, "Alléger la télé",
                "Libérer la mémoire, couper les applis qui tournent pour rien", null, new Runnable() {
                    @Override
                    public void run() {
                        startActivity(new Intent(ReglagesActivity.this, ReglagesActivity.class)
                                .putExtra("mode", "nettoyage"));
                    }
                }));
        liste.addView(ligne("applis", R.drawable.ic_applis, "Applications",
                "Désinstaller, forcer l'arrêt, vider le cache, autorisations", null,
                vers("Applications", new Intent(Settings.ACTION_APPLICATION_SETTINGS))));
        liste.addView(ligne("stockage", R.drawable.ic_stockage, "Stockage",
                "Voir ce qui prend de la place, clé USB, disque externe", stockageLibre(),
                vers("Système > Stockage", new Intent(Settings.ACTION_INTERNAL_STORAGE_SETTINGS))));

        liste.addView(section("SYSTÈME"));
        liste.addView(ligne("date", R.drawable.ic_horloge, "Date et heure",
                "Fuseau horaire, format 24 h, mise à l'heure automatique",
                new SimpleDateFormat("HH:mm", Locale.FRANCE).format(new Date()),
                vers("Système > Date et heure", new Intent(Settings.ACTION_DATE_SETTINGS))));
        String langue = Locale.getDefault().getDisplayLanguage();
        liste.addView(ligne("langue", R.drawable.ic_langue, "Langue et clavier",
                "Langue de la télé, clavier à l'écran, dictée vocale",
                langue.isEmpty() ? null : langue.substring(0, 1).toUpperCase() + langue.substring(1),
                vers("Système > Langue", new Intent(Settings.ACTION_LOCALE_SETTINGS),
                        new Intent(Settings.ACTION_INPUT_METHOD_SETTINGS))));
        liste.addView(ligne("access", R.drawable.ic_accessibilite, "Accessibilité",
                "Sous-titres, texte agrandi, contraste, lecteur d'écran", null,
                vers("Système > Accessibilité", new Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS))));
        liste.addView(ligne("majsys", R.drawable.ic_maj_systeme, "Mise à jour de la télé",
                "Installer la dernière version du système du fabricant", null,
                vers("Système > À propos > Mise à jour du système",
                        new Intent("android.settings.SYSTEM_UPDATE_SETTINGS"),
                        new Intent(Settings.ACTION_DEVICE_INFO_SETTINGS))));
        liste.addView(ligne("dev", R.drawable.ic_code, "Options pour les développeurs",
                "Débogage USB (pour Zeus Boost), vitesse des animations", null,
                vers("Système > Options pour les développeurs",
                        new Intent(Settings.ACTION_APPLICATION_DEVELOPMENT_SETTINGS))));
        liste.addView(ligne("apropos2", R.drawable.ic_info, "À propos de la télé",
                "Modèle, version d'Android, réinitialisation",
                Build.MANUFACTURER.toUpperCase(Locale.FRANCE) + " \u00B7 Android " + Build.VERSION.RELEASE,
                vers("Système > À propos", new Intent(Settings.ACTION_DEVICE_INFO_SETTINGS))));
        liste.addView(ligne("tout", R.drawable.ic_tout, "Tous les paramètres de la télé",
                "Le menu complet du fabricant, pour tout le reste", null,
                vers(null, new Intent(Settings.ACTION_SETTINGS))));

        liste.addView(section("ZEUS"));
        liste.addView(ligne("zeus", R.drawable.ic_maison, "Réglages Zeus",
                "Prénom, couleur, animations, bouton Home, mises à jour", "Zeus " + Theme.VERSION,
                new Runnable() {
                    @Override
                    public void run() {
                        startActivity(new Intent(ReglagesActivity.this, ReglagesActivity.class));
                    }
                }));

        View cible = focusTag != null ? liste.findViewWithTag(focusTag) : null;
        if (cible == null) cible = liste.findViewWithTag("boostetat");
        if (cible != null) cible.requestFocus();
    }

    // ------------------------------------------------------------ bouton Home

    private void activerHome() {
        if (ZeusAccueilService.accueilParDefaut(this)) {
            ZeusDialogue.bulle(this, "Zeus est déjà ton écran d'accueil \u2713");
            return;
        }
        final boolean actif = ZeusAccueilService.actif(this);
        final boolean restreint = android.os.Build.VERSION.SDK_INT >= 33 && !actif;
        String[] boutons = restreint ? new String[]{"Ouvrir", "Plus tard", "« Paramètre restreint » ?"}
                : new String[]{"Ouvrir", "Plus tard"};
        ZeusDialogue.message(this, actif ? "Bouton Home : activé" : "Zeus sur le bouton Home",
                actif ? "C'est déjà en place. Pour le couper : dans la page qui s'ouvre, "
                        + "choisis « Zeus TV : bouton Home » puis désactive-le."
                        : "Une seule fois, et c'est fini :\n\n"
                        + "1. Dans la page qui s'ouvre, choisis « Zeus TV : bouton Home »\n"
                        + "2. Active-le, puis confirme avec OK\n"
                        + "3. Appuie sur Retour pour revenir ici\n\n"
                        + "Zeus regarde seulement quelle appli est à l'écran. Il ne lit rien et n'envoie rien.",
                boutons, new ZeusDialogue.Choix() {
                    @Override
                    public void choisi(int index) {
                        if (index == 0) {
                            ouvrirPremier(ReglagesActivity.this, "Préférences de l'appareil > Accessibilité",
                                    new Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS));
                        } else if (index == 2) {
                            ZeusDialogue.message(ReglagesActivity.this, "Débloquer le réglage",
                                    "Ta télé bloque ce réglage pour les applis installées par clé USB.\n\n"
                                            + "1. Dans la fiche qui s'ouvre, cherche « Autoriser les paramètres "
                                            + "restreints » (menu \u22EE ou tout en bas) et valide\n"
                                            + "2. Reviens ici et refais « Zeus sur le bouton Home »\n\n"
                                            + "Sinon : Zeus Boost sur PC l'active directement.",
                                    new String[]{"Ouvrir la fiche", "Fermer"}, new ZeusDialogue.Choix() {
                                        @Override
                                        public void choisi(int i2) {
                                            if (i2 == 0) ouvrirFiche(getPackageName());
                                        }
                                    });
                        }
                    }
                });
    }

    // ------------------------------------------------------------ alleger la tele

    private void remplirNettoyage(String focusTag) {
        liste.addView(section("MÉMOIRE"));
        liste.addView(ligne("liberer", R.drawable.ic_puce, "Libérer la mémoire maintenant",
                "Ferme les applis que tu as installées et qui restent ouvertes en fond", null, new Runnable() {
                    @Override
                    public void run() {
                        libererMemoire();
                    }
                }));

        PackageManager pm = getPackageManager();
        List<String[]> trouvees = new ArrayList<>();
        for (String[] a : INUTILES) {
            try {
                ApplicationInfo ai = pm.getApplicationInfo(a[0], 0);
                trouvees.add(new String[]{a[0], a[1], ai.enabled ? "1" : "0"});
            } catch (Exception ignore) {
                // pas installee sur cette tele
            }
        }
        int actives = 0;
        for (String[] a : trouvees) if (a[2].equals("1")) actives++;

        liste.addView(section("APPLIS QUI TOURNENT POUR RIEN"));
        if (trouvees.isEmpty()) {
            TextView t = texte("Rien à couper sur cette télé \uD83D\uDC4C", 15, Color.WHITE, true);
            t.setPadding(dp(8), dp(10), 0, 0);
            liste.addView(t);
        } else {
            TextView aide = texte(actives == 0
                            ? "Tout est déjà allégé \u2713"
                            : "Pour chacune : clique, puis « Désactiver » (ou « Forcer l'arrêt ») et Retour.",
                    13, Theme.TEXTE_DOUX, false);
            aide.setPadding(dp(8), 0, 0, dp(6));
            liste.addView(aide);
            for (final String[] a : trouvees) {
                boolean active = a[2].equals("1");
                liste.addView(ligne("pkg:" + a[0], active ? R.drawable.ic_puce : R.drawable.ic_etincelle,
                        a[1], active ? "Active : prend de la mémoire" : "Désactivée",
                        active ? "Couper" : "\u2713", new Runnable() {
                            @Override
                            public void run() {
                                ouvrirFiche(a[0]);
                            }
                        }));
            }
        }

        remplirFabricant();

        View cible = focusTag != null ? liste.findViewWithTag(focusTag) : null;
        if (cible == null) cible = liste.findViewWithTag("liberer");
        if (cible != null) cible.requestFocus();
    }

    // Jamais propose : ce qui fait marcher la tele (telecommande, chaines, HDMI, son, mises a jour...)
    private static final String[] PROTEGES = {
            "setting", "setup", "wizard", "provision", "oobe", "rcu", "bt", "bluetooth", "remote",
            "input", "tuner", "hdmi", "cec", "keyboard", "ime", "launcher", "update", "ota", "upgrade",
            "provider", "system", "framework", "service", "media", "audio", "sound", "picture", "display",
            "power", "network", "wifi", "gms", "gsf", "vending", "katniss", "webview", "packageinstaller",
            "permission", "storage", "documents", "factory", "mtk", "mediatek", "dtv", "atv", "livetv",
            "tvplayer", "tvcenter", "cast", "mediashell", "zeus", "play store", "youtube", "netflix"};
    // Noms typiques d'applis du fabricant qui ne servent a rien
    private static final String[] INUTILES_NOMS = {
            "channel", "user center", "user agreement", "agreement", "feedback", "tips", "demo",
            "shop", "game", "jeux", "weather", "météo", "appel vidéo", "video call", "messagerie",
            "copydata", "magic connect", "t-cast", "smart manual", "e-manual", "home", "picks", "select"};

    private void remplirFabricant() {
        PackageManager pm = getPackageManager();
        List<String[]> trouvees = new ArrayList<>();
        for (ApplicationInfo ai : pm.getInstalledApplications(0)) {
            if ((ai.flags & ApplicationInfo.FLAG_SYSTEM) == 0 || !ai.enabled) continue;
            if (ai.packageName.startsWith("com.google.")) continue;       // deja dans la liste du dessus
            boolean tele = pm.getLeanbackLaunchIntentForPackage(ai.packageName) != null;
            boolean lancable = tele || pm.getLaunchIntentForPackage(ai.packageName) != null;
            if (!lancable) continue;
            String nom = String.valueOf(pm.getApplicationLabel(ai));
            String test = (nom + " " + ai.packageName).toLowerCase(Locale.FRANCE);
            boolean protege = false;
            for (String m : PROTEGES) if (test.contains(m)) protege = true;
            if (protege) continue;
            boolean inutile = !tele;                                    // outil "telephone" du fabricant
            for (String m : INUTILES_NOMS) if (nom.toLowerCase(Locale.FRANCE).contains(m)) inutile = true;
            if (inutile) trouvees.add(new String[]{ai.packageName, nom});
        }
        if (trouvees.isEmpty()) return;
        liste.addView(section("APPLIS DU FABRICANT (" + Build.MANUFACTURER.toUpperCase(Locale.FRANCE) + ")"));
        TextView aide = texte("Coupe seulement celles dont tu ne te sers pas. Rien de vital n'est proposé ici.",
                13, Theme.TEXTE_DOUX, false);
        aide.setPadding(dp(8), 0, 0, dp(6));
        liste.addView(aide);
        for (final String[] a : trouvees) {
            liste.addView(ligne("pkg:" + a[0], R.drawable.ic_applis, a[1], "Active : prend de la place",
                    "Couper", new Runnable() {
                        @Override
                        public void run() {
                            ouvrirFiche(a[0]);
                        }
                    }));
        }
    }

    private void ouvrirFiche(String pkg) {
        try {
            startActivity(new Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS,
                    android.net.Uri.parse("package:" + pkg)));
        } catch (Exception e) {
            ZeusDialogue.bulle(this, "Impossible d'ouvrir la fiche de cette appli");
        }
    }

    private void libererMemoire() {
        long mo = liberer(this);
        if (mo < 0) ZeusDialogue.bulle(this, "Ta télé ne permet pas cette action");
        else ZeusDialogue.bulle(this, mo > 20 ? "\u26A1 " + mo + " Mo libérés" : "\u26A1 Mémoire déjà propre");
    }

    private void demanderPrenom() {
        ZeusDialogue.saisie(this, "Ton prénom", "Pour que Zeus te dise bonjour.",
                prefs.getString("prenom", ""), new ZeusDialogue.Saisie() {
                    @Override
                    public void valide(String texte) {
                        prefs.edit().putString("prenom", texte).apply();
                        remplir("prenom");
                    }
                }, null);
    }
}
