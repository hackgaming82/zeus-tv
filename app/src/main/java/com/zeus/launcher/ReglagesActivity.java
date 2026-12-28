package com.zeus.launcher;

import android.app.Activity;
import android.app.ActivityManager;
import android.app.AlertDialog;
import android.content.Context;
import android.content.Intent;
import android.content.SharedPreferences;
import android.content.BroadcastReceiver;
import android.content.IntentFilter;
import android.bluetooth.BluetoothAdapter;
import android.bluetooth.BluetoothClass;
import android.bluetooth.BluetoothDevice;
import android.bluetooth.BluetoothManager;
import android.media.AudioManager;
import android.net.wifi.ScanResult;
import android.net.wifi.WifiConfiguration;
import android.net.wifi.WifiManager;
import android.net.wifi.WifiNetworkSuggestion;
import android.view.KeyEvent;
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
import java.util.HashMap;
import java.util.HashSet;
import java.util.Map;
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
    private String mode = "";
    private final Map<String, TextView> valeurs = new HashMap<>();
    private final List<BluetoothDevice> trouves = new ArrayList<>();
    private BroadcastReceiver recepteurBt;
    private boolean recherche;
    private static final int DEMANDE = 42;
    private boolean dejaDemande;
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
        mode = getIntent().getStringExtra("mode") == null ? "" : getIntent().getStringExtra("mode");
        if (mode.equals("bluetooth")) ecouterBluetooth();
        setContentView(construire());
        remplir(etat != null ? etat.getString("focus") : getIntent().getStringExtra("focus"));
        // La recherche Wi-Fi seulement une fois l'ecran pret (sinon l'ecran se fermait tout de suite)
        if (mode.equals("wifi")) scanWifi();
        if (!nettoyage && !parametres && mode.isEmpty()) {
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

        TextView titre = texte(nettoyage ? "Alléger" : parametres ? "Paramètres" : mode.equals("wifi") ? "Wi-Fi"
                        : mode.equals("bluetooth") ? "Bluetooth" : mode.equals("autorisations") ? "Autorisations"
                        : mode.equals("applis") ? "Applications" : mode.equals("stockage") ? "Stockage"
                        : mode.equals("boost") ? "Booster ma télé" : mode.equals("son") ? "Son" : mode.equals("image") ? "Image"
                        : mode.equals("dateheure") ? "Date et heure" : mode.equals("langue") ? "Langue et clavier"
                        : mode.equals("apropos") ? "À propos"
                        : "Réglages Zeus",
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
        defil = new ScrollView(this);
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
        return ligneD(tag, getResources().getDrawable(icone, getTheme()), titre, description, valeur, action);
    }

    private View ligneD(String tag, Drawable icone, String titre, String description, String valeur,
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
        im.setImageDrawable(icone);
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
            valeurs.put(tag, v);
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
                if (action != null) action.run();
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
        if (mode.equals("wifi")) {
            try {
                remplirWifi(focusTag);
            } catch (Exception e) {
                ZeusDialogue.bulle(this, "Wi-Fi indisponible pour l'instant");
            }
            return;
        }
        if (mode.equals("bluetooth")) {
            try {
                remplirBluetooth(focusTag);
            } catch (Exception e) {
                ZeusDialogue.bulle(this, "Bluetooth indisponible pour l'instant");
            }
            return;
        }
        if (mode.equals("autorisations")) {
            remplirAutorisations(focusTag);
            return;
        }
        if (mode.equals("applis")) {
            remplirApplis(focusTag);
            return;
        }
        if (mode.equals("stockage")) {
            remplirStockage(focusTag);
            return;
        }
        try {
            if (mode.equals("boost")) { remplirBoost(focusTag); return; }
            if (mode.equals("son")) { remplirSon(focusTag); return; }
            if (mode.equals("image")) { remplirImage(focusTag); return; }
            if (mode.equals("dateheure")) { remplirDateHeure(focusTag); return; }
            if (mode.equals("langue")) { remplirLangue(focusTag); return; }
            if (mode.equals("apropos")) { remplirAPropos(focusTag); return; }
        } catch (Exception e) {
            ZeusDialogue.bulle(this, "Écran indisponible sur cette télé");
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
        final boolean volZeus = prefs.getBoolean("volume_zeus", true);
        liste.addView(ligne("volzeus", R.drawable.ic_son, "Volume Zeus",
                "Grande barre de son lisible de loin, un cran par appui sur la télécommande",
                volZeus ? "Activé" : "Désactivé", new Runnable() {
                    @Override
                    public void run() {
                        prefs.edit().putBoolean("volume_zeus", !volZeus).apply();
                        rafraichir("volzeus");
                    }
                }));
        liste.addView(lignePositionVolume());
        final boolean turbo = prefs.getBoolean("turbo", Theme.ramMo < 2600);
        liste.addView(ligne("turbo", R.drawable.ic_eclair, "Lancement turbo",
                "Avant d'ouvrir Netflix, YouTube... Zeus libère la mémoire pour qu'ils démarrent plus vite",
                turbo ? "Activé" : "Désactivé", new Runnable() {
                    @Override
                    public void run() {
                        prefs.edit().putBoolean("turbo", !turbo).apply();
                        rafraichir("turbo");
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
                        : BuildConfig.PLAY ? "Zeus se met à jour par le Play Store"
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
        return liberer(c, null);
    }

    static long liberer(Context c, String sauf) {
        try {
            ActivityManager am = (ActivityManager) c.getSystemService(Context.ACTIVITY_SERVICE);
            ActivityManager.MemoryInfo avant = new ActivityManager.MemoryInfo();
            am.getMemoryInfo(avant);
            for (ApplicationInfo ai : c.getPackageManager().getInstalledApplications(0)) {
                if (ai.packageName.equals(c.getPackageName()) || ai.packageName.equals(sauf)) continue;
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
                // Deux applis de parametres (Android + fabricant) : on prend celle d'Android, sans demander
                List<android.content.pm.ResolveInfo> res = a.getPackageManager().queryIntentActivities(i, 0);
                if (res.size() > 1 && i.getComponent() == null) {
                    choix:
                    for (String pk : new String[]{"com.android.tv.settings", "com.android.settings"}) {
                        for (android.content.pm.ResolveInfo r : res) {
                            if (pk.equals(r.activityInfo.packageName)) {
                                i.setPackage(pk);
                                break choix;
                            }
                        }
                    }
                }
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

    /** Adresse du compte Google de la tele (donnee par Zeus Boost, ou visible directement sur les vieilles teles). */
    static String compteGoogle(Context c) {
        String e = c.getSharedPreferences("zeus", Context.MODE_PRIVATE).getString("compte_email", "");
        if (e != null && !e.isEmpty()) return e;
        try {
            android.accounts.Account[] comptes = android.accounts.AccountManager.get(c).getAccountsByType("com.google");
            if (comptes.length > 0) return comptes[0].name;
        } catch (Exception ignore) {
        }
        return "";
    }

    static final int CODE_COMPTE = 42;

    /** Android montre la liste des comptes de la tele ; la personne choisit le sien, Zeus le retient. */
    static void choisirCompte(Activity a) {
        try {
            Intent i;
            if (Build.VERSION.SDK_INT >= 26) {
                i = android.accounts.AccountManager.newChooseAccountIntent(null, null,
                        new String[]{"com.google"}, null, null, null, null);
            } else {
                i = android.accounts.AccountManager.newChooseAccountIntent(null, null,
                        new String[]{"com.google"}, false, null, null, null, null);
            }
            a.startActivityForResult(i, CODE_COMPTE);
        } catch (Exception e) {
            ZeusDialogue.bulle(a, "Cette télé ne propose pas le choix du compte");
        }
    }

    static boolean resultatCompte(Context c, int code, int res, Intent data) {
        if (code != CODE_COMPTE) return false;
        String nom = data == null ? null : data.getStringExtra(android.accounts.AccountManager.KEY_ACCOUNT_NAME);
        if (res != Activity.RESULT_OK || nom == null || nom.isEmpty()) return false;
        c.getSharedPreferences("zeus", Context.MODE_PRIVATE).edit().putString("compte_email", nom).apply();
        return true;
    }

    /** Nom a afficher : le prenom donne a Zeus, sinon le debut de l'adresse. */
    static String nomCompte(Context c, String email) {
        String p = c.getSharedPreferences("zeus", Context.MODE_PRIVATE).getString("prenom", "");
        if (p != null && !p.trim().isEmpty()) return p.trim();
        String n = email.contains("@") ? email.substring(0, email.indexOf('@')) : email;
        n = n.replaceAll("[0-9._-]+$", "").replaceAll("[._-]+", " ").trim();
        if (n.isEmpty()) return email;
        return n.substring(0, 1).toUpperCase() + n.substring(1);
    }

    static void ouvrirCompte(final Activity a) {
        final String email = compteGoogle(a);
        if (!email.isEmpty()) {
            ZeusDialogue.compte(a, nomCompte(a, email), email,
                    new int[]{R.drawable.ic_compte, R.drawable.ic_magasin, R.drawable.ic_tout, R.drawable.ic_applis},
                    new String[]{"Gérer mon compte", "Play Store", "Ajouter un autre compte",
                            "Changer le compte affiché"},
                    new String[]{"Synchronisation, déconnexion", "Applis et mises à jour de ce compte",
                            "Pour un autre membre de la famille", "Si plusieurs comptes sont sur la télé"},
                    new ZeusDialogue.Choix() {
                        @Override
                        public void choisi(int index) {
                            if (index == 0) {
                                ouvrirPremier(a, "Comptes et connexion",
                                        new Intent().setClassName("com.android.tv.settings",
                                                "com.android.tv.settings.accounts.AccountsActivity"),
                                        new Intent(Settings.ACTION_SYNC_SETTINGS));
                            } else if (index == 1) {
                                ouvrirPlayStore(a);
                            } else if (index == 2) {
                                ouvrirPremier(a, "Comptes et connexion > Ajouter un compte",
                                        new Intent(Settings.ACTION_ADD_ACCOUNT)
                                                .putExtra(Settings.EXTRA_ACCOUNT_TYPES, new String[]{"com.google"}));
                            } else {
                                choisirCompte(a);
                            }
                        }
                    });
            return;
        }
        if (email.isEmpty()) {
            ZeusDialogue.liste(a, "Compte Google",
                    "Zeus ne voit pas encore ton compte. Choisis-le dans la liste d'Android, il s'en souviendra.",
                    new String[]{"Choisir mon compte Google", "Se connecter / ajouter un compte Google"},
                    new ZeusDialogue.Choix() {
                        @Override
                        public void choisi(int index) {
                            if (index == 0) choisirCompte(a);
                            else ouvrirPremier(a, "Comptes et connexion > Ajouter un compte",
                                    new Intent(Settings.ACTION_ADD_ACCOUNT)
                                            .putExtra(Settings.EXTRA_ACCOUNT_TYPES, new String[]{"com.google"}));
                        }
                    });
            return;
        }
        ZeusDialogue.liste(a, "Compte Google", email.isEmpty()
                ? "Compte pas encore détecté : relance Zeus Boost sur PC pour que Zeus le voie."
                : "Connecté : " + email, new String[]{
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
                        : "Le vrai gain : Zeus allège la télé lui-même, sans PC",
                coupes > 0 ? "Actif \u2713" : "Sans PC \u26A1", ouvrirMode("boost")));
        liste.addView(ligne("boostpc", R.drawable.ic_eclair, "Zeus Boost sur PC",
                "Pour les télés où le boost sans PC ne marche pas", null, new Runnable() {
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

        if (nbAutorisations() < TOTAL_AUTORISATIONS) {
            liste.addView(ligne("autorisationshaut", R.drawable.ic_info, "Autorisations de Zeus",
                    "Il en manque : Zeus ne peut pas encore tout régler", resumeAutorisations(),
                    ouvrirMode("autorisations")));
        }
        remplirRapides();

        liste.addView(section("COMPTE ET RÉSEAU"));
        String email = compteGoogle(this);
        liste.addView(ligne("compte", R.drawable.ic_compte, "Compte Google",
                email.isEmpty() ? "Se connecter, changer de compte, gérer la synchronisation" : email,
                email.isEmpty() ? null : "Connecté \u2713", new Runnable() {
                    @Override
                    public void run() {
                        ouvrirCompte(ReglagesActivity.this);
                    }
                }));
        liste.addView(ligne("wifi", R.drawable.ic_wifi, "Wi-Fi et réseau",
                "Choisir son Wi-Fi, mot de passe, câble Ethernet", reseau(),
                ouvrirMode("wifi")));
        liste.addView(ligne("bluetooth", R.drawable.ic_bluetooth, "Bluetooth et télécommandes",
                "Associer une télécommande, une manette, un casque ou une barre de son", null,
                ouvrirMode("bluetooth")));

        liste.addView(section("IMAGE ET SON"));
        liste.addView(ligne("image", R.drawable.ic_image, "Image",
                "Mode d'image, luminosité, couleurs, format de l'écran", null,
                ouvrirMode("image")));
        liste.addView(ligne("son", R.drawable.ic_son, "Son",
                "Volume, barre de volume Zeus, sons des menus, surround", null, ouvrirMode("son")));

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
                        if (droitProtege()) {
                            basculerVeille();
                            return;
                        }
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
                ouvrirMode("applis")));
        liste.addView(ligne("store", R.drawable.ic_magasin, "Installer des applis",
                "Le Play Store : Netflix, Disney+, jeux, musique...", null, new Runnable() {
                    @Override
                    public void run() {
                        ouvrirPlayStore(ReglagesActivity.this);
                    }
                }));
        liste.addView(ligne("stockage", R.drawable.ic_stockage, "Stockage",
                "Voir ce qui prend de la place, clé USB, disque externe", stockageLibre(),
                ouvrirMode("stockage")));

        liste.addView(section("SYSTÈME"));
        liste.addView(ligne("date", R.drawable.ic_horloge, "Date et heure",
                "Fuseau horaire, format 24 h, mise à l'heure automatique",
                new SimpleDateFormat("HH:mm", Locale.FRANCE).format(new Date()), ouvrirMode("dateheure")));
        String langue = Locale.getDefault().getDisplayLanguage();
        liste.addView(ligne("langue", R.drawable.ic_langue, "Langue et clavier",
                "Langue de la télé, clavier à l'écran, dictée vocale",
                langue.isEmpty() ? null : langue.substring(0, 1).toUpperCase() + langue.substring(1),
                ouvrirMode("langue")));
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
                ouvrirMode("apropos")));
        liste.addView(ligne("tout", R.drawable.ic_tout, "Menu complet d'Android",
                "Tout le reste, dans l'écran d'origine du fabricant", null,
                vers(null, new Intent(Settings.ACTION_SETTINGS))));

        liste.addView(section("ZEUS"));
        liste.addView(ligne("autorisations", R.drawable.ic_info, "Autorisations de Zeus",
                "Ce que Zeus a le droit de régler à ta place", resumeAutorisations(),
                ouvrirMode("autorisations")));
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

    // ================================================================ autorisations

    private boolean permis(String p) {
        return Build.VERSION.SDK_INT < 23 || checkSelfPermission(p) == PackageManager.PERMISSION_GRANTED;
    }

    private boolean droitProtege() {
        return permis("android.permission.WRITE_SECURE_SETTINGS");
    }

    private boolean droitSysteme() {
        return Build.VERSION.SDK_INT < 23 || Settings.System.canWrite(this);
    }

    private boolean droitWifi() {
        return permis(android.Manifest.permission.ACCESS_FINE_LOCATION);
    }

    private boolean droitBluetooth() {
        return Build.VERSION.SDK_INT < 31
                || (permis("android.permission.BLUETOOTH_SCAN") && permis("android.permission.BLUETOOTH_CONNECT"));
    }

    private void demander(String... perms) {
        if (Build.VERSION.SDK_INT >= 23) requestPermissions(perms, DEMANDE);
    }

    @Override
    public void onRequestPermissionsResult(int code, String[] perms, int[] res) {
        super.onRequestPermissionsResult(code, perms, res);
        boolean refuse = res.length == 0;
        for (int x : res) if (x != PackageManager.PERMISSION_GRANTED) refuse = true;
        if (refuse) {
            ZeusDialogue.message(this, "Autorisation pas accordée",
                    "Ta télé n'a pas affiché la demande, ou elle a été refusée.\n\n"
                            + "Le plus simple : Zeus Boost sur PC (choix 1) donne tout d'un coup.\n"
                            + "Sinon : dans la fiche de Zeus, va dans « Autorisations » et active-les.",
                    new String[]{"Ouvrir la fiche de Zeus", "Plus tard"}, new ZeusDialogue.Choix() {
                        @Override
                        public void choisi(int i) {
                            if (i == 0) ouvrirFiche(getPackageName());
                        }
                    });
        }
        if (mode.equals("wifi")) scanWifi();
        if (mode.equals("autorisations") && !refuse) toutAutoriser();
        View f = getCurrentFocus();
        index = 1000;
        remplir(f != null && f.getTag() != null ? f.getTag().toString() : null);
    }

    private Runnable ouvrirMode(final String m) {
        return new Runnable() {
            @Override
            public void run() {
                startActivity(new Intent(ReglagesActivity.this, ReglagesActivity.class).putExtra("mode", m));
            }
        };
    }

    private static final int TOTAL_AUTORISATIONS = 6;

    private boolean droitMaj() {
        return Build.VERSION.SDK_INT < 26 || getPackageManager().canRequestPackageInstalls();
    }

    private int nbAutorisations() {
        int ok = 0;
        boolean[] etats = {droitProtege(), droitSysteme(), droitWifi(), droitBluetooth(),
                ZeusAccueilService.actif(this) || ZeusAccueilService.accueilParDefaut(this), droitMaj()};
        for (boolean b : etats) if (b) ok++;
        return ok;
    }

    private String resumeAutorisations() {
        return nbAutorisations() + " / " + TOTAL_AUTORISATIONS;
    }

    /** Demande d'un coup tout ce qu'Android permet de demander, puis la suite au retour. */
    private void toutAutoriser() {
        List<String> manquent = new ArrayList<>();
        if (!droitWifi()) {
            manquent.add(android.Manifest.permission.ACCESS_FINE_LOCATION);
            manquent.add(android.Manifest.permission.ACCESS_COARSE_LOCATION);
        }
        if (!droitBluetooth()) {
            manquent.add("android.permission.BLUETOOTH_SCAN");
            manquent.add("android.permission.BLUETOOTH_CONNECT");
        }
        if (!manquent.isEmpty()) {
            demander(manquent.toArray(new String[0]));
            return;
        }
        if (!droitSysteme()) {
            ZeusDialogue.bulle(this, "Active « Zeus TV », puis reviens avec Retour");
            vers(null, new Intent(Settings.ACTION_MANAGE_WRITE_SETTINGS,
                    android.net.Uri.parse("package:" + getPackageName()))).run();
            return;
        }
        if (!droitMaj()) {
            ZeusDialogue.bulle(this, "Active « Zeus TV », puis reviens avec Retour");
            vers(null, new Intent(Settings.ACTION_MANAGE_UNKNOWN_APP_SOURCES,
                    android.net.Uri.parse("package:" + getPackageName()))).run();
            return;
        }
        if (!ZeusAccueilService.actif(this) && !ZeusAccueilService.accueilParDefaut(this)) {
            activerHome();
            return;
        }
        if (!droitProtege()) {
            ZeusDialogue.message(this, "Presque fini !",
                    "Il ne reste que les « Réglages protégés » : Android les réserve aux outils sur PC.\n"
                            + "Lance Zeus Boost (choix 1), il les accorde en une fois.", new String[]{"OK"}, null);
            return;
        }
        ZeusDialogue.bulle(this, "\u2713 Zeus a toutes ses autorisations");
    }

    /** Grande carte du haut de l'ecran Autorisations : jauge + bouton. */
    private View carteAutorisations() {
        int ok = nbAutorisations();
        LinearLayout c = new LinearLayout(this);
        c.setOrientation(LinearLayout.VERTICAL);
        c.setPadding(dp(22), dp(18), dp(22), dp(18));
        GradientDrawable g = new GradientDrawable(GradientDrawable.Orientation.TL_BR,
                new int[]{Theme.alpha(acc, 0x40), Theme.alpha(accFonce, 0x22)});
        g.setCornerRadius(dp(18));
        g.setStroke(dp(1), Theme.alpha(accClair, 0x55));
        c.setBackground(g);
        LinearLayout haut = new LinearLayout(this);
        haut.setGravity(Gravity.CENTER_VERTICAL);
        TextView chiffre = texte(ok + "/" + TOTAL_AUTORISATIONS, 36, Color.WHITE, true);
        haut.addView(chiffre);
        TextView lib = texte(ok == TOTAL_AUTORISATIONS ? "Zeus a toutes ses autorisations \u2713"
                : "autorisations accordées\nZeus peut faire plus si tu lui en donnes",
                14, accClair, true);
        lib.setPadding(dp(16), 0, 0, 0);
        haut.addView(lib, new LinearLayout.LayoutParams(0, -2, 1f));
        c.addView(haut);
        FrameLayout barre = new FrameLayout(this);
        GradientDrawable fb = new GradientDrawable();
        fb.setCornerRadius(dp(5));
        fb.setColor(0x26FFFFFF);
        barre.setBackground(fb);
        LinearLayout rempl = new LinearLayout(this);
        View plein = new View(this);
        GradientDrawable gp = new GradientDrawable(GradientDrawable.Orientation.LEFT_RIGHT,
                new int[]{Theme.CYAN, acc});
        gp.setCornerRadius(dp(5));
        plein.setBackground(gp);
        rempl.addView(plein, new LinearLayout.LayoutParams(0, -1, ok));
        rempl.addView(new View(this), new LinearLayout.LayoutParams(0, -1, TOTAL_AUTORISATIONS - ok));
        barre.addView(rempl, new FrameLayout.LayoutParams(-1, -1));
        LinearLayout.LayoutParams lb = new LinearLayout.LayoutParams(-1, dp(10));
        lb.setMargins(0, dp(12), 0, 0);
        c.addView(barre, lb);
        LinearLayout.LayoutParams lc = new LinearLayout.LayoutParams(-1, -2);
        lc.setMargins(0, dp(6), 0, dp(4));
        c.setLayoutParams(lc);
        return c;
    }

    private void besoinDroit(String quoi) {
        ZeusDialogue.message(this, "Autorisation nécessaire",
                "Pour régler " + quoi + " depuis Zeus, il faut lui donner l'autorisation.",
                new String[]{"Voir les autorisations", "Plus tard"}, new ZeusDialogue.Choix() {
                    @Override
                    public void choisi(int i) {
                        if (i == 0) ouvrirMode("autorisations").run();
                    }
                });
    }

    private void remplirAutorisations(String focusTag) {
        liste.addView(carteAutorisations());
        if (nbAutorisations() < TOTAL_AUTORISATIONS) {
            liste.addView(ligne("tout", R.drawable.ic_eclair, "Tout autoriser",
                    "Zeus demande tout, une chose après l'autre", "\u26A1 Go", new Runnable() {
                        @Override
                        public void run() {
                            toutAutoriser();
                        }
                    }));
        }
        TextView aide = texte("Le plus rapide : Zeus Boost sur PC donne tout d'un coup, sans aucune fenêtre.",
                13, Theme.TEXTE_DOUX, false);
        aide.setPadding(dp(8), dp(6), 0, dp(2));
        liste.addView(aide);
        liste.addView(section("DÉTAIL"));
        final boolean p1 = droitProtege();
        liste.addView(ligne("a1", R.drawable.ic_code, "Réglages protégés",
                "Animations, veille, sous-titres, heure, bouton Home direct",
                p1 ? "Accordé \u2713" : "Zeus Boost", new Runnable() {
                    @Override
                    public void run() {
                        ZeusDialogue.message(ReglagesActivity.this, "Réglages protégés",
                                p1 ? "C'est accordé : Zeus peut régler ces options directement."
                                        : "Android réserve ce droit aux outils sur PC : lance Zeus Boost "
                                        + "(github.com/hackgaming82/zeus-tv) et choisis 1. Il l'accorde en une fois.",
                                new String[]{"OK"}, null);
                    }
                }));
        liste.addView(ligne("a2", R.drawable.ic_reglages, "Réglages du système",
                "Taille du texte, délai de l'écran de veille",
                droitSysteme() ? "Accordé \u2713" : "Autoriser",
                vers("Applications > Accès spéciaux > Modifier les paramètres système",
                        new Intent(Settings.ACTION_MANAGE_WRITE_SETTINGS, android.net.Uri.parse("package:" + getPackageName())))));
        liste.addView(ligne("a3", R.drawable.ic_wifi, "Réseaux Wi-Fi",
                "Android l'appelle « localisation » : c'est pour voir les Wi-Fi autour",
                droitWifi() ? "Accordé \u2713" : "Autoriser", new Runnable() {
                    @Override
                    public void run() {
                        if (!droitWifi()) demander(android.Manifest.permission.ACCESS_FINE_LOCATION,
                                android.Manifest.permission.ACCESS_COARSE_LOCATION);
                    }
                }));
        liste.addView(ligne("a4", R.drawable.ic_bluetooth, "Appareils Bluetooth",
                "Casques, manettes, barres de son",
                droitBluetooth() ? "Accordé \u2713" : "Autoriser", new Runnable() {
                    @Override
                    public void run() {
                        if (!droitBluetooth()) demander("android.permission.BLUETOOTH_SCAN",
                                "android.permission.BLUETOOTH_CONNECT");
                    }
                }));
        final boolean home = ZeusAccueilService.actif(this) || ZeusAccueilService.accueilParDefaut(this);
        liste.addView(ligne("a5", R.drawable.ic_maison, "Bouton Home",
                "Le bouton Home de la télécommande ouvre Zeus",
                home ? "Accordé \u2713" : "Activer", new Runnable() {
                    @Override
                    public void run() {
                        activerHome();
                    }
                }));
        boolean maj = Build.VERSION.SDK_INT < 26 || getPackageManager().canRequestPackageInstalls();
        liste.addView(ligne("a6", R.drawable.ic_maj_systeme, "Mises à jour de Zeus",
                "Installer les nouvelles versions par le Wi-Fi",
                maj ? "Accordé \u2713" : "Autoriser",
                vers("Applications > Accès spéciaux > Installer des applis inconnues",
                        new Intent(Settings.ACTION_MANAGE_UNKNOWN_APP_SOURCES,
                                android.net.Uri.parse("package:" + getPackageName())))));
        View cible = focusTag != null ? liste.findViewWithTag(focusTag) : null;
        if (cible == null) cible = liste.findViewWithTag(nbAutorisations() < TOTAL_AUTORISATIONS ? "tout" : "a1");
        if (cible != null) cible.requestFocus();
    }

    // ================================================================ applications Zeus

    static void ouvrirPlayStore(Activity a) {
        PackageManager pm = a.getPackageManager();
        Intent i = pm.getLeanbackLaunchIntentForPackage("com.android.vending");
        if (i == null) i = pm.getLaunchIntentForPackage("com.android.vending");
        if (i == null) {
            ZeusDialogue.bulle(a, "Le Play Store n'est pas sur cette télé");
            return;
        }
        a.startActivity(i.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK));
    }

    /** Recherche vocale Google (le bouton micro de la telecommande, en un clic). */
    static void rechercheGoogle(Activity a) {
        ouvrirPremier(a, null,
                new Intent(Intent.ACTION_ASSIST),
                new Intent("android.search.action.GLOBAL_SEARCH"),
                new Intent("android.speech.action.WEB_SEARCH"));
    }

    private void remplirApplis(String focusTag) {
        final PackageManager pm = getPackageManager();
        List<ApplicationInfo> toutes = new ArrayList<>();
        for (ApplicationInfo ai : pm.getInstalledApplications(0)) {
            if (ai.packageName.equals(getPackageName())) continue;
            boolean lancable = pm.getLeanbackLaunchIntentForPackage(ai.packageName) != null
                    || pm.getLaunchIntentForPackage(ai.packageName) != null;
            if (lancable) toutes.add(ai);
        }
        final java.text.Collator tri = java.text.Collator.getInstance(Locale.FRANCE);
        Collections.sort(toutes, new java.util.Comparator<ApplicationInfo>() {
            @Override
            public int compare(ApplicationInfo x, ApplicationInfo y) {
                return tri.compare(String.valueOf(pm.getApplicationLabel(x)), String.valueOf(pm.getApplicationLabel(y)));
            }
        });
        liste.addView(ligne("store", R.drawable.ic_magasin, "Installer des applis",
                "Ouvrir le Play Store", null, new Runnable() {
                    @Override
                    public void run() {
                        ouvrirPlayStore(ReglagesActivity.this);
                    }
                }));
        liste.addView(section("MES APPLIS (" + toutes.size() + ")"));
        for (final ApplicationInfo ai : toutes) {
            final String nom = String.valueOf(pm.getApplicationLabel(ai));
            final boolean systeme = (ai.flags & ApplicationInfo.FLAG_SYSTEM) != 0
                    && (ai.flags & ApplicationInfo.FLAG_UPDATED_SYSTEM_APP) == 0;
            Drawable icone;
            try {
                icone = pm.getApplicationIcon(ai);
            } catch (Exception e) {
                icone = getResources().getDrawable(R.drawable.ic_applis, getTheme());
            }
            liste.addView(ligneD("app:" + ai.packageName, icone, nom,
                    systeme ? "Appli de la télé" : "Installée par toi", null, new Runnable() {
                        @Override
                        public void run() {
                            final List<String> choix = new ArrayList<>();
                            choix.add("Ouvrir");
                            choix.add("Arrêter (libère la mémoire)");
                            choix.add(systeme ? "Désactiver" : "Désinstaller");
                            choix.add("Plus d'options (Android)");
                            ZeusDialogue.liste(ReglagesActivity.this, nom, choix.toArray(new String[0]),
                                    new ZeusDialogue.Choix() {
                                        @Override
                                        public void choisi(int i) {
                                            String c = choix.get(i);
                                            if (c.equals("Ouvrir")) {
                                                Intent l = pm.getLeanbackLaunchIntentForPackage(ai.packageName);
                                                if (l == null) l = pm.getLaunchIntentForPackage(ai.packageName);
                                                if (l != null) startActivity(l.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK));
                                            } else if (c.startsWith("Arrêter")) {
                                                try {
                                                    ((ActivityManager) getSystemService(Context.ACTIVITY_SERVICE))
                                                            .killBackgroundProcesses(ai.packageName);
                                                } catch (Exception ignore) {
                                                }
                                                ZeusDialogue.bulle(ReglagesActivity.this, "\u2713 " + nom + " arrêtée");
                                            } else if (c.equals("Désinstaller")) {
                                                try {
                                                    startActivity(new Intent(Intent.ACTION_DELETE,
                                                            android.net.Uri.parse("package:" + ai.packageName)));
                                                } catch (Exception e) {
                                                    ouvrirFiche(ai.packageName);
                                                }
                                            } else {
                                                ouvrirFiche(ai.packageName);
                                            }
                                        }
                                    });
                        }
                    }));
        }
        View cible = focusTag != null ? liste.findViewWithTag(focusTag) : null;
        if (cible == null) cible = liste.findViewWithTag("store");
        if (cible != null) cible.requestFocus();
    }

    // ================================================================ stockage Zeus

    private static String go(long octets) {
        return String.format(Locale.FRANCE, octets >= 1e9 ? "%.1f Go" : "%.0f Mo",
                octets >= 1e9 ? octets / 1e9 : octets / 1e6);
    }

    private boolean droitTailles() {
        try {
            android.app.AppOpsManager ao = (android.app.AppOpsManager) getSystemService(Context.APP_OPS_SERVICE);
            return ao.checkOpNoThrow(android.app.AppOpsManager.OPSTR_GET_USAGE_STATS,
                    android.os.Process.myUid(), getPackageName()) == android.app.AppOpsManager.MODE_ALLOWED;
        } catch (Exception e) {
            return false;
        }
    }

    private View jaugeStockage(String titre, long total, long libre) {
        LinearLayout c = new LinearLayout(this);
        c.setOrientation(LinearLayout.VERTICAL);
        c.setPadding(dp(22), dp(16), dp(22), dp(18));
        GradientDrawable g = new GradientDrawable(GradientDrawable.Orientation.TL_BR,
                new int[]{Theme.alpha(acc, 0x40), Theme.alpha(accFonce, 0x22)});
        g.setCornerRadius(dp(18));
        g.setStroke(dp(1), Theme.alpha(accClair, 0x55));
        c.setBackground(g);
        LinearLayout haut = new LinearLayout(this);
        haut.setGravity(Gravity.BOTTOM);
        haut.addView(texte(go(libre), 32, Color.WHITE, true));
        TextView t = texte("  libres sur " + go(total) + "  \u00B7  " + titre, 14, accClair, true);
        t.setPadding(0, 0, 0, dp(5));
        haut.addView(t);
        c.addView(haut);
        FrameLayout barre = new FrameLayout(this);
        GradientDrawable fb = new GradientDrawable();
        fb.setCornerRadius(dp(5));
        fb.setColor(0x26FFFFFF);
        barre.setBackground(fb);
        LinearLayout rempl = new LinearLayout(this);
        View plein = new View(this);
        float part = total > 0 ? (total - libre) / (float) total : 0f;
        GradientDrawable gp = new GradientDrawable(GradientDrawable.Orientation.LEFT_RIGHT,
                new int[]{part > 0.85f ? 0xFFF43F5E : Theme.CYAN, part > 0.85f ? 0xFFBE123C : acc});
        gp.setCornerRadius(dp(5));
        plein.setBackground(gp);
        rempl.addView(plein, new LinearLayout.LayoutParams(0, -1, part));
        rempl.addView(new View(this), new LinearLayout.LayoutParams(0, -1, 1f - part));
        barre.addView(rempl, new FrameLayout.LayoutParams(-1, -1));
        LinearLayout.LayoutParams lb = new LinearLayout.LayoutParams(-1, dp(10));
        lb.setMargins(0, dp(10), 0, 0);
        c.addView(barre, lb);
        if (part > 0.85f) {
            TextView a = texte("Presque plein : c'est souvent ce qui ralentit le plus la télé.", 13, 0xFFFDA4AF, true);
            a.setPadding(0, dp(8), 0, 0);
            c.addView(a);
        }
        LinearLayout.LayoutParams lc = new LinearLayout.LayoutParams(-1, -2);
        lc.setMargins(0, dp(6), 0, dp(6));
        c.setLayoutParams(lc);
        return c;
    }

    private void remplirStockage(String focusTag) {
        try {
            StatFs st = new StatFs(Environment.getDataDirectory().getPath());
            liste.addView(jaugeStockage("mémoire de la télé", st.getTotalBytes(), st.getAvailableBytes()));
        } catch (Exception ignore) {
        }
        // Cles USB / disques
        if (Build.VERSION.SDK_INT >= 24) {
            try {
                android.os.storage.StorageManager sm =
                        (android.os.storage.StorageManager) getSystemService(Context.STORAGE_SERVICE);
                for (android.os.storage.StorageVolume v : sm.getStorageVolumes()) {
                    if (!v.isRemovable() || Build.VERSION.SDK_INT < 30 || v.getDirectory() == null) continue;
                    StatFs su = new StatFs(v.getDirectory().getPath());
                    liste.addView(jaugeStockage(v.getDescription(this), su.getTotalBytes(), su.getAvailableBytes()));
                }
            } catch (Exception ignore) {
            }
        }

        liste.addView(section("CE QUI PREND DE LA PLACE"));
        final PackageManager pm = getPackageManager();
        if (Build.VERSION.SDK_INT >= 26 && droitTailles()) {
            List<Object[]> tailles = new ArrayList<>();
            try {
                android.app.usage.StorageStatsManager ssm =
                        (android.app.usage.StorageStatsManager) getSystemService(Context.STORAGE_STATS_SERVICE);
                for (ApplicationInfo ai : pm.getInstalledApplications(0)) {
                    boolean lancable = pm.getLeanbackLaunchIntentForPackage(ai.packageName) != null
                            || pm.getLaunchIntentForPackage(ai.packageName) != null;
                    if (!lancable) continue;
                    try {
                        android.app.usage.StorageStats ss = ssm.queryStatsForPackage(
                                android.os.storage.StorageManager.UUID_DEFAULT, ai.packageName,
                                android.os.Process.myUserHandle());
                        tailles.add(new Object[]{ai, ss.getAppBytes() + ss.getDataBytes(), ss.getCacheBytes()});
                    } catch (Exception ignore) {
                    }
                }
            } catch (Exception ignore) {
            }
            Collections.sort(tailles, new java.util.Comparator<Object[]>() {
                @Override
                public int compare(Object[] x, Object[] y) {
                    return Long.compare((Long) y[1], (Long) x[1]);
                }
            });
            int n = 0;
            for (Object[] t : tailles) {
                if (++n > 15) break;
                final ApplicationInfo ai = (ApplicationInfo) t[0];
                Drawable icone;
                try {
                    icone = pm.getApplicationIcon(ai);
                } catch (Exception e) {
                    icone = getResources().getDrawable(R.drawable.ic_applis, getTheme());
                }
                long cache = (Long) t[2];
                liste.addView(ligneD("taille:" + ai.packageName, icone, String.valueOf(pm.getApplicationLabel(ai)),
                        cache > 50e6 ? "dont " + go(cache) + " de cache" : "Appli + données",
                        go((Long) t[1]), new Runnable() {
                            @Override
                            public void run() {
                                ouvrirFiche(ai.packageName);
                            }
                        }));
            }
        } else {
            liste.addView(ligne("permtailles", R.drawable.ic_stockage, "Voir la taille de chaque appli",
                    "Android demande l'accès aux « statistiques d'utilisation » (ou Zeus Boost le donne)",
                    "Autoriser", vers("Applications > Accès spéciaux > Accès aux données d'utilisation",
                            new Intent(Settings.ACTION_USAGE_ACCESS_SETTINGS))));
        }
        liste.addView(section("OUTILS"));
        liste.addView(ligne("applisst", R.drawable.ic_applis, "Désinstaller des applis",
                "Toutes tes applis, avec Ouvrir / Arrêter / Désinstaller", null, ouvrirMode("applis")));
        liste.addView(ligne("stockandroid", R.drawable.ic_tout, "Stockage (écran d'Android)",
                "Formater une clé USB, détails", null,
                vers("Préférences de l'appareil > Stockage", new Intent(Settings.ACTION_INTERNAL_STORAGE_SETTINGS))));
        View cible = focusTag != null ? liste.findViewWithTag(focusTag) : null;
        if (cible == null && liste.getChildCount() > 0) cible = liste.findViewWithTag("applisst");
        if (cible != null) cible.requestFocus();
    }

    // ================================================================ ecrans Zeus : son, image, date, langue, a propos

    private Runnable bascule(final String tag, final String quoi, final boolean protege, final Runnable action) {
        return new Runnable() {
            @Override
            public void run() {
                if (protege ? !droitProtege() : !droitSysteme()) {
                    besoinDroit(quoi);
                    return;
                }
                try {
                    action.run();
                } catch (Exception e) {
                    ZeusDialogue.bulle(ReglagesActivity.this, "La télé a refusé ce réglage");
                }
                rafraichir(tag);
            }
        };
    }

    /** Page precise des reglages du fabricant (ex : l'ecran Image de TCL), trouvee par mots-cles. */
    private Intent pageFabricant(String... mots) {
        String[] paquets = {"com.tcl.settings", "com.tcl.dashboard", "com.android.tv.settings"};
        for (String paquet : paquets) {
            try {
                android.content.pm.PackageInfo pi = getPackageManager().getPackageInfo(paquet,
                        PackageManager.GET_ACTIVITIES);
                if (pi.activities == null) continue;
                for (String mot : mots) {
                    for (android.content.pm.ActivityInfo ai : pi.activities) {
                        if (!ai.exported || !ai.enabled) continue;
                        String nom = ai.name.toLowerCase(Locale.ROOT);
                        if (nom.contains(mot)) return new Intent().setClassName(paquet, ai.name);
                    }
                }
            } catch (Exception ignore) {
            }
        }
        return null;
    }

    private Intent[] avecFabricant(Intent page, Intent... suite) {
        List<Intent> l = new ArrayList<>();
        if (page != null) l.add(page);
        l.addAll(java.util.Arrays.asList(suite));
        return l.toArray(new Intent[0]);
    }

    private void focusSur(String focusTag, String defaut) {
        View cible = focusTag != null ? liste.findViewWithTag(focusTag) : null;
        if (cible == null) cible = liste.findViewWithTag(defaut);
        if (cible != null) cible.requestFocus();
    }

    private View lignePositionVolume() {
        final String[] codes = {"barre", "vertical", "gauche"};
        final String[] noms = {"En bas", "À droite", "À gauche"};
        String st = prefs.getString("volume_style", "barre");
        int i = 0;
        for (int k = 0; k < codes.length; k++) if (codes[k].equals(st)) i = k;
        final int actuel = i;
        return ligne("volstyle", R.drawable.ic_son, "Position de la barre de volume",
                "En bas, à droite ou à gauche de l'écran", noms[actuel], new Runnable() {
                    @Override
                    public void run() {
                        prefs.edit().putString("volume_style", codes[(actuel + 1) % codes.length]).apply();
                        rafraichir("volstyle");
                    }
                });
    }

    private void remplirSon(String focusTag) {
        final android.content.ContentResolver cr = getContentResolver();
        final AudioManager am = (AudioManager) getSystemService(Context.AUDIO_SERVICE);
        liste.addView(section("VOLUME"));
        View vol = ligne("volume", R.drawable.ic_son, "Volume",
                "\u25C0 \u25B6 pour régler, OK pour couper le son", barreVolume(am), new Runnable() {
                    @Override
                    public void run() {
                        if (Build.VERSION.SDK_INT >= 23) {
                            am.adjustStreamVolume(AudioManager.STREAM_MUSIC, AudioManager.ADJUST_TOGGLE_MUTE, 0);
                        }
                        TextView t = valeurs.get("volume");
                        if (t != null) t.setText(barreVolume(am));
                    }
                });
        vol.setOnKeyListener(new View.OnKeyListener() {
            @Override
            public boolean onKey(View v, int code, KeyEvent e) {
                if (code != KeyEvent.KEYCODE_DPAD_LEFT && code != KeyEvent.KEYCODE_DPAD_RIGHT) return false;
                if (e.getAction() == KeyEvent.ACTION_DOWN) {
                    am.adjustStreamVolume(AudioManager.STREAM_MUSIC,
                            code == KeyEvent.KEYCODE_DPAD_RIGHT ? AudioManager.ADJUST_RAISE : AudioManager.ADJUST_LOWER, 0);
                    TextView t = valeurs.get("volume");
                    if (t != null) t.setText(barreVolume(am));
                }
                return true;
            }
        });
        liste.addView(vol);
        final boolean volZeus = prefs.getBoolean("volume_zeus", true);
        liste.addView(ligne("volzeus", R.drawable.ic_eclair, "Barre de volume Zeus",
                "Grande barre lisible de loin, un cran par appui", volZeus ? "Activée" : "Désactivée",
                new Runnable() {
                    @Override
                    public void run() {
                        prefs.edit().putBoolean("volume_zeus", !volZeus).apply();
                        rafraichir("volzeus");
                    }
                }));
        liste.addView(lignePositionVolume());

        liste.addView(section("SON"));
        final boolean bips = Settings.System.getInt(cr, Settings.System.SOUND_EFFECTS_ENABLED, 1) == 1;
        liste.addView(ligne("bips", R.drawable.ic_son, "Sons des menus", "Petit bip quand tu te déplaces dans les menus",
                bips ? "Activés" : "Coupés", bascule("bips", "les sons des menus", false, new Runnable() {
                    @Override
                    public void run() {
                        Settings.System.putInt(cr, Settings.System.SOUND_EFFECTS_ENABLED, bips ? 0 : 1);
                    }
                })));
        final int surround = Settings.Global.getInt(cr, "encoded_surround_output", 0);
        final String[] nomsSurround = {"Automatique", "Jamais", "Toujours"};
        liste.addView(ligne("surround", R.drawable.ic_son, "Son surround (Dolby, DTS)",
                "Automatique = la télé choisit selon la barre de son / l'ampli",
                nomsSurround[Math.max(0, Math.min(2, surround))],
                bascule("surround", "le son surround", true, new Runnable() {
                    @Override
                    public void run() {
                        Settings.Global.putInt(cr, "encoded_surround_output", (Math.min(2, surround) + 1) % 3);
                    }
                })));
        final boolean nfx = Settings.Global.getInt(cr, "nrdp_external_surround_sound_enabled", 0) == 1;
        liste.addView(ligne("nfxsurround", R.drawable.ic_son, "Son surround Netflix",
                "Netflix envoie le son 5.1 à la barre de son / l'ampli", nfx ? "Activé" : "Désactivé",
                bascule("nfxsurround", "le son surround Netflix", true, new Runnable() {
                    @Override
                    public void run() {
                        Settings.Global.putInt(cr, "nrdp_external_surround_sound_enabled", nfx ? 0 : 1);
                    }
                })));
        final boolean cec = Settings.Global.getInt(cr, "hdmi_control_enabled", 0) == 1;
        liste.addView(ligne("cec", R.drawable.ic_hdmi, "HDMI-CEC",
                "La télécommande pilote la box, la barre de son, la console (allumage ensemble)",
                cec ? "Activé" : "Désactivé", bascule("cec", "le HDMI-CEC", true, new Runnable() {
                    @Override
                    public void run() {
                        Settings.Global.putInt(cr, "hdmi_control_enabled", cec ? 0 : 1);
                    }
                })));
        liste.addView(section("AVANCÉ"));
        liste.addView(ligne("sonandroid", R.drawable.ic_tout, "Mode audio, égaliseur, Dolby",
                "Directement la page Son de " + Build.MANUFACTURER, null,
                vers("Son", avecFabricant(pageFabricant("sound", "audio"),
                        new Intent(Settings.ACTION_SOUND_SETTINGS),
                        new Intent().setClassName("com.android.tv.settings",
                                "com.android.tv.settings.device.sound.SoundActivity"),
                        new Intent(Settings.ACTION_SETTINGS)))));
        focusSur(focusTag, "volume");
    }

    private void remplirImage(String focusTag) {
        final android.content.ContentResolver cr = getContentResolver();
        liste.addView(section("ÉCRAN"));
        android.util.DisplayMetrics dm = new android.util.DisplayMetrics();
        getWindowManager().getDefaultDisplay().getRealMetrics(dm);
        int h = Math.min(dm.widthPixels, dm.heightPixels);
        String def = h >= 2160 ? "4K Ultra HD" : h >= 1080 ? "Full HD 1080p" : h >= 720 ? "HD 720p" : h + "p";
        float hz = getWindowManager().getDefaultDisplay().getRefreshRate();
        String ecran = dm.widthPixels + " \u00D7 " + dm.heightPixels;
        if (Build.VERSION.SDK_INT >= 23) {
            try {
                android.view.Display.Mode md = getWindowManager().getDefaultDisplay().getMode();
                ecran = md.getPhysicalWidth() + " \u00D7 " + md.getPhysicalHeight();
                int hp = Math.min(md.getPhysicalWidth(), md.getPhysicalHeight());
                def = hp >= 2160 ? "4K Ultra HD" : hp >= 1080 ? "Full HD 1080p" : hp >= 720 ? "HD 720p" : hp + "p";
            } catch (Exception ignore) {
            }
        }
        liste.addView(ligne("resolution", R.drawable.ic_image, "Écran",
                ecran + " \u00B7 " + Math.round(hz) + " Hz \u00B7 c'est la définition réelle de la dalle", def,
                new Runnable() {
                    @Override
                    public void run() {
                        ZeusDialogue.message(ReglagesActivity.this, "Définition de l'écran",
                                "C'est la dalle de la télé elle-même : on ne peut pas la changer, ni avec Zeus, ni "
                                        + "dans les réglages. Les petites télés de 32 pouces sont souvent en HD 720p. "
                                        + "Netflix, YouTube et Prime envoient déjà la meilleure image possible pour cet écran.",
                                new String[]{"Compris"}, null);
                    }
                }));
        String hdr = "Non";
        if (Build.VERSION.SDK_INT >= 24) {
            try {
                android.view.Display.HdrCapabilities hc = getWindowManager().getDefaultDisplay().getHdrCapabilities();
                if (hc != null && hc.getSupportedHdrTypes().length > 0) hdr = "Oui";
            } catch (Exception ignore) {
            }
        }
        liste.addView(ligne("hdr", R.drawable.ic_image, "HDR", "Images plus lumineuses sur Netflix, Prime, YouTube",
                hdr, null));
        float fs = Settings.System.getFloat(cr, Settings.System.FONT_SCALE, 1f);
        int it = 0;
        for (int i = 0; i < TEXTES.length; i++) if (Math.abs(TEXTES[i] - fs) < Math.abs(TEXTES[it] - fs)) it = i;
        final int texteActuel = it;
        liste.addView(ligne("texte", R.drawable.ic_langue, "Taille du texte", "Le texte de toute la télé",
                NOMS_TEXTES[texteActuel], bascule("texte", "la taille du texte", false, new Runnable() {
                    @Override
                    public void run() {
                        Settings.System.putFloat(cr, Settings.System.FONT_SCALE,
                                TEXTES[(texteActuel + 1) % TEXTES.length]);
                    }
                })));
        final int lum = Settings.System.getInt(cr, Settings.System.SCREEN_BRIGHTNESS, 128);
        View vl = ligne("luminosite", R.drawable.ic_image, "Luminosité",
                "\u25C0 \u25B6 pour régler (rétroéclairage de l'écran)", Math.round(lum * 100f / 255) + " %", null);
        vl.setOnKeyListener(new View.OnKeyListener() {
            @Override
            public boolean onKey(View v, int code, KeyEvent e) {
                if (code != KeyEvent.KEYCODE_DPAD_LEFT && code != KeyEvent.KEYCODE_DPAD_RIGHT) return false;
                if (e.getAction() != KeyEvent.ACTION_DOWN) return true;
                if (!droitSysteme()) {
                    besoinDroit("la luminosité");
                    return true;
                }
                try {
                    int l = Settings.System.getInt(cr, Settings.System.SCREEN_BRIGHTNESS, 128);
                    l = Math.max(5, Math.min(255, l + (code == KeyEvent.KEYCODE_DPAD_RIGHT ? 13 : -13)));
                    Settings.System.putInt(cr, Settings.System.SCREEN_BRIGHTNESS_MODE, 0);
                    Settings.System.putInt(cr, Settings.System.SCREEN_BRIGHTNESS, l);
                    TextView t = valeurs.get("luminosite");
                    if (t != null) t.setText(Math.round(l * 100f / 255) + " %");
                } catch (Exception ignore) {
                }
                return true;
            }
        });
        liste.addView(vl);
        liste.addView(section("RÉGLAGES DE L'ÉCRAN " + Build.MANUFACTURER.toUpperCase(Locale.FRANCE)));
        liste.addView(ligne("imageandroid", R.drawable.ic_tout, "Mode d'image, couleurs, contraste",
                "Directement la page Image de " + Build.MANUFACTURER, null,
                vers("Image", avecFabricant(pageFabricant("picture", "image", "display"),
                        new Intent(Settings.ACTION_DISPLAY_SETTINGS), new Intent(Settings.ACTION_SETTINGS)))));
        focusSur(focusTag, "texte");
    }

    private void remplirDateHeure(String focusTag) {
        final android.content.ContentResolver cr = getContentResolver();
        liste.addView(section("MAINTENANT"));
        liste.addView(ligne("maintenant", R.drawable.ic_horloge,
                new SimpleDateFormat("EEEE d MMMM yyyy", Locale.FRANCE).format(new Date()),
                java.util.TimeZone.getDefault().getDisplayName(Locale.FRANCE),
                new SimpleDateFormat("HH:mm", Locale.FRANCE).format(new Date()), null));
        liste.addView(section("RÉGLAGES"));
        final boolean auto = Settings.Global.getInt(cr, Settings.Global.AUTO_TIME, 1) == 1;
        liste.addView(ligne("autoheure", R.drawable.ic_horloge, "Heure automatique", "Mise à l'heure par internet",
                auto ? "Activée" : "Désactivée", bascule("autoheure", "l'heure automatique", true, new Runnable() {
                    @Override
                    public void run() {
                        Settings.Global.putInt(cr, Settings.Global.AUTO_TIME, auto ? 0 : 1);
                    }
                })));
        final boolean autoZone = Settings.Global.getInt(cr, Settings.Global.AUTO_TIME_ZONE, 1) == 1;
        liste.addView(ligne("autozone", R.drawable.ic_horloge, "Fuseau horaire automatique",
                "Heure d'été / d'hiver toute seule", autoZone ? "Activé" : "Désactivé",
                bascule("autozone", "le fuseau automatique", true, new Runnable() {
                    @Override
                    public void run() {
                        Settings.Global.putInt(cr, Settings.Global.AUTO_TIME_ZONE, autoZone ? 0 : 1);
                    }
                })));
        final boolean h24 = android.text.format.DateFormat.is24HourFormat(this);
        liste.addView(ligne("format", R.drawable.ic_horloge, "Format de l'heure", "21:30 ou 9:30 PM",
                h24 ? "24 h" : "12 h", bascule("format", "le format de l'heure", false, new Runnable() {
                    @Override
                    public void run() {
                        Settings.System.putString(cr, Settings.System.TIME_12_24, h24 ? "12" : "24");
                    }
                })));
        liste.addView(section("AVANCÉ"));
        liste.addView(ligne("fuseau", R.drawable.ic_tout, "Fuseau horaire à la main",
                "Inutile si « Fuseau automatique » est activé \u00B7 écran d'Android (Zeus n'a pas le droit)", null,
                vers("Système > Date et heure", new Intent(Settings.ACTION_DATE_SETTINGS))));
        focusSur(focusTag, "autoheure");
    }

    private static final String[][] LANGUES = {{"fr", "FR", "Français"}, {"en", "US", "English"},
            {"es", "ES", "Español"}, {"de", "DE", "Deutsch"}, {"it", "IT", "Italiano"}, {"pt", "PT", "Português"},
            {"nl", "NL", "Nederlands"}, {"ar", "", "العربية"}, {"tr", "TR", "Türkçe"}, {"pl", "PL", "Polski"}};

    /** Change la langue de toute la tele (autorisation donnee par Zeus Boost). */
    private boolean changerLangue(Locale l) {
        try {
            Class<?> lp = Class.forName("com.android.internal.app.LocalePicker");
            if (Build.VERSION.SDK_INT >= 24) {
                lp.getMethod("updateLocales", android.os.LocaleList.class).invoke(null, new android.os.LocaleList(l));
            } else {
                lp.getMethod("updateLocale", Locale.class).invoke(null, l);
            }
            return true;
        } catch (Throwable t) {
            return false;
        }
    }

    private void remplirLangue(String focusTag) {
        final android.content.ContentResolver cr = getContentResolver();
        liste.addView(section("LANGUE"));
        String langue = Locale.getDefault().getDisplayLanguage(Locale.getDefault());
        liste.addView(ligne("langueactuelle", R.drawable.ic_langue, "Langue de la télé",
                "Menus, applis et sous-titres par défaut",
                langue.isEmpty() ? null : langue.substring(0, 1).toUpperCase() + langue.substring(1), new Runnable() {
                    @Override
                    public void run() {
                        String[] noms = new String[LANGUES.length];
                        for (int i = 0; i < LANGUES.length; i++) noms[i] = LANGUES[i][2];
                        ZeusDialogue.liste(ReglagesActivity.this, "Langue de la télé", noms, new ZeusDialogue.Choix() {
                            @Override
                            public void choisi(int i) {
                                Locale l = new Locale(LANGUES[i][0], LANGUES[i][1]);
                                if (!changerLangue(l)) {
                                    ZeusDialogue.message(ReglagesActivity.this, "Langue",
                                            "La télé n'a pas laissé Zeus changer la langue. Relance Zeus Boost (choix 1) "
                                                    + "pour lui donner ce droit, ou passe par l'écran d'Android.",
                                            new String[]{"Écran d'Android", "Fermer"}, new ZeusDialogue.Choix() {
                                                @Override
                                                public void choisi(int b) {
                                                    if (b == 0) ouvrirPremier(ReglagesActivity.this, "Système > Langue",
                                                            new Intent(Settings.ACTION_LOCALE_SETTINGS));
                                                }
                                            });
                                }
                            }
                        });
                    }
                }));

        liste.addView(section("CLAVIER"));
        final android.view.inputmethod.InputMethodManager imm =
                (android.view.inputmethod.InputMethodManager) getSystemService(Context.INPUT_METHOD_SERVICE);
        final List<android.view.inputmethod.InputMethodInfo> claviers = new ArrayList<>();
        try {
            claviers.addAll(imm.getInputMethodList());
        } catch (Exception ignore) {
        }
        final String actuel = Settings.Secure.getString(cr, Settings.Secure.DEFAULT_INPUT_METHOD);
        String nomActuel = null;
        for (android.view.inputmethod.InputMethodInfo i : claviers) {
            if (i.getId().equals(actuel)) nomActuel = String.valueOf(i.loadLabel(getPackageManager()));
        }
        liste.addView(ligne("clavier", R.drawable.ic_langue, "Clavier à l'écran",
                "Celui qui s'ouvre quand tu tapes du texte", nomActuel, new Runnable() {
                    @Override
                    public void run() {
                        if (claviers.isEmpty()) return;
                        final String[] noms = new String[claviers.size()];
                        for (int i = 0; i < noms.length; i++) {
                            noms[i] = String.valueOf(claviers.get(i).loadLabel(getPackageManager()))
                                    + (claviers.get(i).getId().equals(actuel) ? "  \u2713" : "");
                        }
                        ZeusDialogue.liste(ReglagesActivity.this, "Clavier à l'écran", noms, new ZeusDialogue.Choix() {
                            @Override
                            public void choisi(int i) {
                                if (!droitProtege()) {
                                    besoinDroit("le clavier");
                                    return;
                                }
                                try {
                                    String id = claviers.get(i).getId();
                                    String actives = Settings.Secure.getString(cr, Settings.Secure.ENABLED_INPUT_METHODS);
                                    if (actives == null) actives = "";
                                    if (!(":" + actives + ":").contains(":" + id + ":")) {
                                        Settings.Secure.putString(cr, Settings.Secure.ENABLED_INPUT_METHODS,
                                                actives.isEmpty() ? id : actives + ":" + id);
                                    }
                                    Settings.Secure.putString(cr, Settings.Secure.DEFAULT_INPUT_METHOD, id);
                                    ZeusDialogue.bulle(ReglagesActivity.this, "\u2713 Clavier changé");
                                } catch (Exception e) {
                                    ZeusDialogue.bulle(ReglagesActivity.this, "La télé a refusé ce clavier");
                                }
                                rafraichir("clavier");
                            }
                        });
                    }
                }));
        liste.addView(section("AVANCÉ"));
        liste.addView(ligne("langueandroid", R.drawable.ic_tout, "Dictée vocale, autres langues",
                "Écran d'Android", null, vers("Système > Langue", new Intent(Settings.ACTION_LOCALE_SETTINGS),
                        new Intent(Settings.ACTION_INPUT_METHOD_SETTINGS))));
        focusSur(focusTag, "langueactuelle");
    }

    private void remplirAPropos(String focusTag) {
        final android.content.ContentResolver cr = getContentResolver();
        liste.addView(section("CETTE TÉLÉ"));
        final String nomTele = Settings.Global.getString(cr, "device_name");
        liste.addView(ligne("nomtele", R.drawable.ic_tv, "Nom de la télé",
                "Celui que voient ton téléphone et Chromecast", nomTele == null ? Build.MODEL : nomTele, new Runnable() {
                    @Override
                    public void run() {
                        if (!droitProtege()) {
                            besoinDroit("le nom de la télé");
                            return;
                        }
                        ZeusDialogue.saisie(ReglagesActivity.this, "Nom de la télé", null,
                                nomTele == null ? Build.MODEL : nomTele, new ZeusDialogue.Saisie() {
                                    @Override
                                    public void valide(String t) {
                                        if (t == null || t.trim().isEmpty()) return;
                                        try {
                                            Settings.Global.putString(cr, "device_name", t.trim());
                                            Settings.Secure.putString(cr, "bluetooth_name", t.trim());
                                        } catch (Exception ignore) {
                                        }
                                        rafraichir("nomtele");
                                    }
                                }, null);
                    }
                }));
        liste.addView(ligne("modele", R.drawable.ic_tv, "Modèle", Build.MANUFACTURER + " " + Build.MODEL,
                Build.MANUFACTURER.toUpperCase(Locale.FRANCE), null));
        String patch = Build.VERSION.SDK_INT >= 23 ? Build.VERSION.SECURITY_PATCH : "";
        liste.addView(ligne("android", R.drawable.ic_maj_systeme, "Android " + Build.VERSION.RELEASE,
                patch.isEmpty() ? "Système de la télé" : "Correctif de sécurité du " + patch,
                "API " + Build.VERSION.SDK_INT, null));
        liste.addView(ligne("memoire", R.drawable.ic_eclair, "Mémoire vive",
                Theme.ramMo < 1200 ? "Petite mémoire : Zeus est en mode léger pour elle" : "Zeus utilise toutes les animations",
                String.format(Locale.FRANCE, "%.1f Go", Theme.ramMo / 1024f), null));
        liste.addView(ligne("stock", R.drawable.ic_stockage, "Stockage libre", "Voir ce qui prend de la place",
                stockageLibre(), ouvrirMode("stockage")));
        liste.addView(ligne("reseau", R.drawable.ic_wifi, "Réseau", "Connexion actuelle et adresse", reseau(),
                ouvrirMode("wifi")));
        liste.addView(ligne("zeusv", R.drawable.ic_eclair, "Zeus TV", "par " + Theme.AUTEUR, Theme.VERSION, null));
        liste.addView(section("SYSTÈME"));
        liste.addView(ligne("majsys2", R.drawable.ic_maj_systeme, "Mise à jour de la télé",
                "Dernière version du système du fabricant", null,
                vers("Système > À propos > Mise à jour du système", new Intent("android.settings.SYSTEM_UPDATE_SETTINGS"),
                        new Intent(Settings.ACTION_DEVICE_INFO_SETTINGS))));
        liste.addView(ligne("reset", R.drawable.ic_tout, "Réinitialiser la télé",
                "Tout effacer et revenir comme en sortie d'usine (écran d'Android)", null,
                vers("Système > À propos > Réinitialiser", new Intent(Settings.ACTION_DEVICE_INFO_SETTINGS))));
        focusSur(focusTag, "nomtele");
    }

    // ================================================================ Boost integre (sans PC)

    static final String PAGE_ZEUS = "hackgaming82.github.io/zeus-tv";

    private View carteInfo(String titre, String texte, int bord) {
        LinearLayout c = new LinearLayout(this);
        c.setOrientation(LinearLayout.VERTICAL);
        c.setPadding(dp(22), dp(16), dp(22), dp(18));
        GradientDrawable g = new GradientDrawable(GradientDrawable.Orientation.TL_BR,
                new int[]{Theme.alpha(bord, 0x30), 0x10FFFFFF});
        g.setCornerRadius(dp(18));
        g.setStroke(dp(1), Theme.alpha(bord, 0x88));
        c.setBackground(g);
        if (titre != null) {
            TextView t = texte(titre, 17, Color.WHITE, true);
            t.setPadding(0, 0, 0, dp(6));
            c.addView(t);
        }
        TextView corps = texte(texte, 14, 0xFFD8D2EC, false);
        corps.setLineSpacing(dp(3), 1f);
        c.addView(corps);
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(-1, -2);
        lp.setMargins(0, dp(6), 0, dp(6));
        c.setLayoutParams(lp);
        return c;
    }

    private boolean modeDev() {
        return Settings.Global.getInt(getContentResolver(), Settings.Global.DEVELOPMENT_SETTINGS_ENABLED, 0) == 1;
    }

    private boolean debogage() {
        return Settings.Global.getInt(getContentResolver(), Settings.Global.ADB_ENABLED, 0) == 1;
    }

    private LinearLayout journalBoost;
    private ScrollView defil;

    private void remplirBoost(String focusTag) {
        final boolean fait = prefs.getBoolean("boost_fait", false) || servicesCoupes(this) > 0;
        liste.addView(carteInfo(fait ? "\u26A1 Ta télé est boostée" : "\u26A1 Booster ma télé, sans PC",
                "Zeus fait lui-même ce que fait Zeus Boost sur PC : il coupe l'accueil d'origine et les services "
                        + "inutiles, empêche les applis de tourner en fond, accélère les menus et donne à Zeus "
                        + "ses autorisations. Il passe par le « débogage », un outil officiel d'Android prévu "
                        + "pour ça. Rien n'est supprimé : tout s'annule depuis cet écran.", acc));

        liste.addView(section("AVANT DE COMMENCER"));
        liste.addView(carteInfo("À lire, c'est important",
                "\u2022 Zeus ne « roote » pas ta télé et ne modifie pas son système : il change des réglages et "
                        + "met en pause des applis, comme tu pourrais le faire à la main.\n"
                        + "\u2022 Tout est réversible avec « Annuler le boost » ci-dessous.\n"
                        + "\u2022 Avant de désinstaller Zeus, annule le boost : sinon la télé n'a plus d'accueil.\n"
                        + "\u2022 Garantie : activer le mode développeur est une fonction normale d'Android et la "
                        + "garantie légale reste due par le vendeur. Mais un fabricant peut refuser une prise en "
                        + "charge s'il estime que le souci vient des modifications. Avant un SAV, annule le boost.\n"
                        + "\u2022 Zeus est gratuit et fourni tel quel, sans garantie : tu l'utilises sous ta "
                        + "responsabilité.\n"
                        + "\u2022 Guide complet : " + PAGE_ZEUS, 0xFFF59E0B));
        final boolean accepte = prefs.getBoolean("boost_accepte", false);
        liste.addView(ligne("accepte", R.drawable.ic_ok, "J'ai lu et j'accepte",
                "Obligatoire pour lancer le boost", accepte ? "Oui \u2713" : "Non", new Runnable() {
                    @Override
                    public void run() {
                        prefs.edit().putBoolean("boost_accepte", !accepte).apply();
                        rafraichir("accepte");
                    }
                }));

        liste.addView(section("ÉTAPES"));
        final boolean dev = modeDev();
        liste.addView(ligne("etape1", R.drawable.ic_code, "1. Activer le mode développeur",
                "Dans « À propos », clique 7 fois sur « Build » (ou « Version du système »)",
                dev ? "Fait \u2713" : "À faire", new Runnable() {
                    @Override
                    public void run() {
                        ZeusDialogue.message(ReglagesActivity.this, "Mode développeur",
                                "La télé va ouvrir « À propos ». Descends jusqu'à « Build » (parfois « Version du "
                                        + "système d'exploitation Android TV ») et clique dessus 7 fois de suite avec OK.\n\n"
                                        + "Un message « Vous êtes développeur » apparaît. Reviens ensuite ici avec Retour.",
                                new String[]{"Ouvrir À propos", "Annuler"}, new ZeusDialogue.Choix() {
                                    @Override
                                    public void choisi(int i) {
                                        if (i == 0) ouvrirPremier(ReglagesActivity.this, "Système > À propos > Build",
                                                new Intent(Settings.ACTION_DEVICE_INFO_SETTINGS));
                                    }
                                });
                    }
                }));
        final boolean deb = debogage();
        liste.addView(ligne("etape2", R.drawable.ic_code, "2. Activer le débogage",
                "Options pour les développeurs > « Débogage USB » (et « Débogage réseau » si tu le vois)",
                deb ? "Activé \u2713" : "À faire", new Runnable() {
                    @Override
                    public void run() {
                        ZeusDialogue.message(ReglagesActivity.this, "Débogage",
                                "Dans « Options pour les développeurs », active « Débogage USB ». S'il y a aussi "
                                        + "« Débogage réseau » ou « ADB par le réseau », active-le aussi.\n\n"
                                        + "Pas de câble à brancher : Zeus s'en sert depuis la télé elle-même. "
                                        + "À la fin, Zeus te proposera de le couper.",
                                new String[]{"Ouvrir les options", "Annuler"}, new ZeusDialogue.Choix() {
                                    @Override
                                    public void choisi(int i) {
                                        if (i == 0) ouvrirPremier(ReglagesActivity.this,
                                                "Système > Options pour les développeurs",
                                                new Intent(Settings.ACTION_APPLICATION_DEVELOPMENT_SETTINGS));
                                    }
                                });
                    }
                }));
        liste.addView(ligne("etape3", R.drawable.ic_eclair, "3. Booster ma télé",
                "La télé demande une fois « Autoriser le débogage ? » : coche « Toujours » puis OK",
                fait ? "Relancer" : "Go \u26A1", new Runnable() {
                    @Override
                    public void run() {
                        lancerBoost(false);
                    }
                }));

        liste.addView(section("ANNULER"));
        liste.addView(ligne("annulerboost", R.drawable.ic_retour, "Annuler le boost",
                "Tout remettre comme avant (accueil, services, animations, écran de veille)", null,
                new Runnable() {
                    @Override
                    public void run() {
                        ZeusDialogue.message(ReglagesActivity.this, "Annuler le boost",
                                "Zeus va tout remettre comme avant. Il faut que le débogage soit activé (étape 2).",
                                new String[]{"Tout annuler", "Retour"}, new ZeusDialogue.Choix() {
                                    @Override
                                    public void choisi(int i) {
                                        if (i == 0) lancerBoost(true);
                                    }
                                });
                    }
                }));
        liste.addView(ligne("desinstzeus", R.drawable.ic_poubelle, "Désinstaller Zeus proprement",
                "Annule d'abord le boost, puis désinstalle Zeus", null, new Runnable() {
                    @Override
                    public void run() {
                        ZeusDialogue.message(ReglagesActivity.this, "Désinstaller Zeus",
                                "Si ta télé a été boostée, fais d'abord « Annuler le boost » : sinon elle n'aura plus "
                                        + "d'accueil après la désinstallation.\n\nC'est fait ?",
                                new String[]{"Désinstaller Zeus", "Retour"}, new ZeusDialogue.Choix() {
                                    @Override
                                    public void choisi(int i) {
                                        if (i != 0) return;
                                        try {
                                            startActivity(new Intent(Intent.ACTION_DELETE,
                                                    android.net.Uri.parse("package:" + getPackageName())));
                                        } catch (Exception ignore) {
                                        }
                                    }
                                });
                    }
                }));
        liste.addView(section("TÉLÉ OÙ ÇA NE MARCHE PAS"));
        liste.addView(carteInfo(null, "Certaines télés n'ouvrent le débogage qu'avec un câble ou un code "
                + "d'appairage (« débogage sans fil »). Dans ce cas, utilise Zeus Boost sur un PC Windows : "
                + PAGE_ZEUS, accClair));
        focusSur(focusTag, dev ? (deb ? "etape3" : "etape2") : (accepte ? "etape1" : "accepte"));
    }

    private void ligneJournal(final String texte, final boolean ok) {
        runOnUiThread(new Runnable() {
            @Override
            public void run() {
                if (journalBoost == null) return;
                TextView t = texte((ok ? "\u2713  " : "\u26A0  ") + texte, 14, ok ? 0xFF86EFAC : 0xFFFCD34D, true);
                t.setPadding(0, dp(3), 0, dp(3));
                journalBoost.addView(t);
                if (defil != null) defil.post(new Runnable() {
                    @Override
                    public void run() {
                        defil.fullScroll(View.FOCUS_DOWN);
                    }
                });
            }
        });
    }

    private boolean boostEnCours;

    private void lancerBoost(final boolean annuler) {
        if (boostEnCours) return;
        if (!annuler && !prefs.getBoolean("boost_accepte", false)) {
            ZeusDialogue.bulle(this, "Lis l'avertissement et choisis « J'ai lu et j'accepte »");
            View v = liste.findViewWithTag("accepte");
            if (v != null) v.requestFocus();
            return;
        }
        if (!debogage()) {
            ZeusDialogue.message(this, "Débogage pas encore activé",
                    "Fais d'abord les étapes 1 et 2 : mode développeur, puis débogage.", new String[]{"OK"}, null);
            return;
        }
        boostEnCours = true;
        journalBoost = new LinearLayout(this);
        journalBoost.setOrientation(LinearLayout.VERTICAL);
        journalBoost.setPadding(dp(22), dp(14), dp(22), dp(16));
        GradientDrawable g = new GradientDrawable();
        g.setCornerRadius(dp(16));
        g.setColor(0xFF0E0B16);
        g.setStroke(dp(1), Theme.alpha(acc, 0x88));
        journalBoost.setBackground(g);
        TextView titre = texte(annuler ? "Retour à l'état d'origine" : "Boost en cours \u26A1", 16, Color.WHITE, true);
        titre.setPadding(0, 0, 0, dp(8));
        journalBoost.addView(titre);
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(-1, -2);
        lp.setMargins(0, dp(10), 0, dp(10));
        liste.addView(journalBoost, lp);
        ligneJournal("Connexion au débogage de la télé...", true);
        ZeusDialogue.bulle(this, "Si la télé demande « Autoriser le débogage ? » : coche « Toujours », puis OK");

        new Thread(new Runnable() {
            @Override
            public void run() {
                AdbZeus adb = null;
                String erreur = null;
                boolean rien = false;
                try {
                    adb = AdbZeus.connecter(getApplicationContext(), "127.0.0.1", 5555, 90000);
                    ligneJournal("Connecté \u2713", true);
                    BoostZeus b = new BoostZeus(getApplicationContext(), adb, new BoostZeus.Suivi() {
                        @Override
                        public void etape(String texte, boolean ok) {
                            ligneJournal(texte, ok);
                        }
                    });
                    if (annuler) rien = !b.annuler();
                    else b.booster();
                    final AdbZeus garde = adb;
                    adb = null;
                    final boolean aucun = rien;
                    runOnUiThread(new Runnable() {
                        @Override
                        public void run() {
                            boostEnCours = false;
                            finBoost(garde, annuler, aucun);
                        }
                    });
                    return;
                } catch (java.net.ConnectException e) {
                    erreur = "Le débogage réseau ne répond pas. Vérifie l'étape 2 (« Débogage USB » et, s'il existe, "
                            + "« Débogage réseau »). Sur certaines télés, il ne s'ouvre qu'avec un PC : utilise alors "
                            + "Zeus Boost sur PC.";
                } catch (AdbZeus.Refus e) {
                    String m = e.getMessage();
                    erreur = "tls".equals(m)
                            ? "Cette télé utilise le « débogage sans fil » avec code d'appairage, que Zeus ne sait pas "
                            + "encore faire. Utilise Zeus Boost sur PC."
                            : "La télé n'a pas donné l'autorisation. Relance et choisis OK dans la fenêtre "
                            + "« Autoriser le débogage ? » (coche « Toujours »).";
                } catch (Exception e) {
                    erreur = "La connexion au débogage a échoué (" + e.getClass().getSimpleName()
                            + "). Réessaie, ou utilise Zeus Boost sur PC.";
                } finally {
                    if (adb != null) adb.close();
                }
                final String msg = erreur;
                runOnUiThread(new Runnable() {
                    @Override
                    public void run() {
                        boostEnCours = false;
                        ligneJournal("Arrêté", false);
                        ZeusDialogue.message(ReglagesActivity.this, "Boost impossible", msg, new String[]{"OK"}, null);
                    }
                });
            }
        }).start();
    }

    private void finBoost(final AdbZeus adb, boolean annuler, boolean aucun) {
        String titre = annuler ? (aucun ? "Rien à annuler" : "Tout est revenu comme avant") : "Boost terminé \u26A1";
        String texte = annuler
                ? (aucun ? "Zeus n'a trouvé aucun boost fait depuis la télé. (Si tu as boosté avec un PC, "
                + "annule avec Zeus Boost sur PC, choix 2.)" : "La télé a retrouvé ses réglages d'origine.")
                : "Ta télé est allégée. Pour la sécurité, coupe maintenant le débogage : personne d'autre ne "
                + "pourra s'en servir. Redémarre ensuite la télé (débranche-la 10 secondes) pour profiter de tout.";
        ZeusDialogue.message(this, titre, texte + "\n\nCouper le débogage maintenant ?",
                new String[]{"Couper le débogage (recommandé)", "Le laisser"}, new ZeusDialogue.Choix() {
                    @Override
                    public void choisi(final int i) {
                        new Thread(new Runnable() {
                            @Override
                            public void run() {
                                if (i == 0) new BoostZeus(getApplicationContext(), adb, null).couperDebogage();
                                adb.close();
                                runOnUiThread(new Runnable() {
                                    @Override
                                    public void run() {
                                        rafraichir("etape3");
                                    }
                                });
                            }
                        }).start();
                    }
                });
    }

    // ================================================================ reglages rapides

    private static final int[] DELAIS_VEILLE = {300000, 600000, 900000, 1800000};
    private static final String[] NOMS_VEILLE = {"5 min", "10 min", "15 min", "30 min"};
    private static final int[] DELAIS_ARRET = {-1, 3600000, 7200000, 14400000};
    private static final String[] NOMS_ARRET = {"Jamais", "1 h", "2 h", "4 h"};
    private static final float[] TEXTES = {0.85f, 1f, 1.15f, 1.3f};
    private static final String[] NOMS_TEXTES = {"Petit", "Normal", "Grand", "Très grand"};

    private String barreVolume(AudioManager am) {
        int v = am.getStreamVolume(AudioManager.STREAM_MUSIC);
        int m = Math.max(1, am.getStreamMaxVolume(AudioManager.STREAM_MUSIC));
        boolean muet = Build.VERSION.SDK_INT >= 23 && am.isStreamMute(AudioManager.STREAM_MUSIC);
        if (muet) return "\uD83D\uDD07 Coupé";
        int pleins = Math.round(8f * v / m);
        StringBuilder b = new StringBuilder();
        for (int i = 0; i < 8; i++) b.append(i < pleins ? '\u25AE' : '\u25AF');
        return b + "  " + (m >= 50 ? String.valueOf(v) : (100 * v / m) + " %");
    }

    private int indexProche(int[] t, int v) {
        int best = 0;
        for (int i = 0; i < t.length; i++) if (Math.abs((long) t[i] - v) < Math.abs((long) t[best] - v)) best = i;
        return best;
    }

    private void remplirRapides() {
        liste.addView(section("RÉGLAGES RAPIDES"));
        final AudioManager am = (AudioManager) getSystemService(Context.AUDIO_SERVICE);
        View vol = ligne("volume", R.drawable.ic_son, "Volume",
                "\u25C0 \u25B6 pour régler, OK pour couper le son", barreVolume(am), new Runnable() {
                    @Override
                    public void run() {
                        if (Build.VERSION.SDK_INT >= 23) {
                            am.adjustStreamVolume(AudioManager.STREAM_MUSIC, AudioManager.ADJUST_TOGGLE_MUTE, 0);
                        }
                        TextView t = valeurs.get("volume");
                        if (t != null) t.setText(barreVolume(am));
                    }
                });
        vol.setOnKeyListener(new View.OnKeyListener() {
            @Override
            public boolean onKey(View v, int code, KeyEvent e) {
                if (code != KeyEvent.KEYCODE_DPAD_LEFT && code != KeyEvent.KEYCODE_DPAD_RIGHT) return false;
                if (e.getAction() == KeyEvent.ACTION_DOWN) {
                    am.adjustStreamVolume(AudioManager.STREAM_MUSIC,
                            code == KeyEvent.KEYCODE_DPAD_RIGHT ? AudioManager.ADJUST_RAISE : AudioManager.ADJUST_LOWER,
                            AudioManager.FLAG_PLAY_SOUND);
                    TextView t = valeurs.get("volume");
                    if (t != null) t.setText(barreVolume(am));
                }
                return true;
            }
        });
        liste.addView(vol);

        final android.content.ContentResolver cr = getContentResolver();
        // Sous-titres
        final boolean st = Settings.Secure.getInt(cr, "accessibility_captioning_enabled", 0) == 1;
        liste.addView(ligne("soustitres", R.drawable.ic_accessibilite, "Sous-titres",
                "Afficher les sous-titres quand l'appli en propose", st ? "Activés" : "Désactivés", new Runnable() {
                    @Override
                    public void run() {
                        if (!droitProtege()) { besoinDroit("les sous-titres"); return; }
                        Settings.Secure.putInt(cr, "accessibility_captioning_enabled", st ? 0 : 1);
                        rafraichir("soustitres");
                    }
                }));
        // Taille du texte
        float fs = Settings.System.getFloat(cr, Settings.System.FONT_SCALE, 1f);
        int it = 0;
        for (int i = 0; i < TEXTES.length; i++) if (Math.abs(TEXTES[i] - fs) < Math.abs(TEXTES[it] - fs)) it = i;
        final int texteActuel = it;
        liste.addView(ligne("texte", R.drawable.ic_langue, "Taille du texte",
                "Le texte de toute la télé (menus, applis)", NOMS_TEXTES[texteActuel], new Runnable() {
                    @Override
                    public void run() {
                        if (!droitSysteme()) { besoinDroit("la taille du texte"); return; }
                        Settings.System.putFloat(cr, Settings.System.FONT_SCALE,
                                TEXTES[(texteActuel + 1) % TEXTES.length]);
                        rafraichir("texte");
                    }
                }));
        // Animations de la tele
        float an = Settings.Global.getFloat(cr, Settings.Global.ANIMATOR_DURATION_SCALE, 1f);
        final int ia = an == 0f ? 2 : an < 0.75f ? 0 : 1;
        final String[] nomsAnim = {"Rapides", "Normales", "Aucune"};
        final float[] valAnim = {0.5f, 1f, 0f};
        liste.addView(ligne("anims", R.drawable.ic_etincelle, "Animations de la télé",
                "Vitesse des menus d'Android (pas celles de Zeus)", nomsAnim[ia], new Runnable() {
                    @Override
                    public void run() {
                        if (!droitProtege()) { besoinDroit("les animations"); return; }
                        float v = valAnim[(ia + 1) % 3];
                        Settings.Global.putFloat(cr, Settings.Global.WINDOW_ANIMATION_SCALE, v);
                        Settings.Global.putFloat(cr, Settings.Global.TRANSITION_ANIMATION_SCALE, v);
                        Settings.Global.putFloat(cr, Settings.Global.ANIMATOR_DURATION_SCALE, v);
                        rafraichir("anims");
                    }
                }));
        // Delai ecran de veille
        final int iv = indexProche(DELAIS_VEILLE, Settings.System.getInt(cr, Settings.System.SCREEN_OFF_TIMEOUT, 600000));
        liste.addView(ligne("delaiveille", R.drawable.ic_lune, "Écran de veille après",
                "Temps sans rien faire avant l'écran de veille", NOMS_VEILLE[iv], new Runnable() {
                    @Override
                    public void run() {
                        if (!droitSysteme()) { besoinDroit("le délai de veille"); return; }
                        Settings.System.putInt(cr, Settings.System.SCREEN_OFF_TIMEOUT,
                                DELAIS_VEILLE[(iv + 1) % DELAIS_VEILLE.length]);
                        rafraichir("delaiveille");
                    }
                }));
        // Mise en veille de la tele
        final int ix = indexProche(DELAIS_ARRET, Settings.Secure.getInt(cr, "sleep_timeout", -1));
        liste.addView(ligne("arret", R.drawable.ic_alim, "Mise en veille de la télé",
                "Éteindre tout seul si personne ne touche à la télécommande", NOMS_ARRET[ix], new Runnable() {
                    @Override
                    public void run() {
                        if (!droitProtege()) { besoinDroit("la mise en veille"); return; }
                        Settings.Secure.putInt(cr, "sleep_timeout", DELAIS_ARRET[(ix + 1) % DELAIS_ARRET.length]);
                        rafraichir("arret");
                    }
                }));
        // Heure automatique
        final boolean auto = Settings.Global.getInt(cr, Settings.Global.AUTO_TIME, 1) == 1;
        liste.addView(ligne("heure", R.drawable.ic_horloge, "Heure automatique",
                "Mettre la télé à l'heure par internet", auto ? "Activée" : "Désactivée", new Runnable() {
                    @Override
                    public void run() {
                        if (!droitProtege()) { besoinDroit("l'heure automatique"); return; }
                        Settings.Global.putInt(cr, Settings.Global.AUTO_TIME, auto ? 0 : 1);
                        rafraichir("heure");
                    }
                }));
    }

    private void rafraichir(String tag) {
        index = 1000;
        remplir(tag);
    }

    /** Ecran de veille Zeus on/off (direct si Zeus a les reglages proteges). */
    private void basculerVeille() {
        android.content.ContentResolver cr = getContentResolver();
        try {
            if (veilleZeus(this)) {
                Settings.Secure.putInt(cr, "screensaver_enabled", 0);
                Settings.Secure.putString(cr, "screensaver_components", "");
                ZeusDialogue.bulle(this, "Écran de veille Zeus désactivé");
            } else {
                Settings.Secure.putString(cr, "screensaver_components",
                        getPackageName() + "/" + ZeusVeille.class.getName());
                Settings.Secure.putInt(cr, "screensaver_enabled", 1);
                ZeusDialogue.bulle(this, "\u2713 Écran de veille Zeus activé");
            }
        } catch (Exception e) {
            ZeusDialogue.bulle(this, "Ta télé refuse ce réglage");
        }
        rafraichir("veille");
    }

    // ================================================================ Wi-Fi Zeus

    private WifiManager wifi() {
        return (WifiManager) getApplicationContext().getSystemService(Context.WIFI_SERVICE);
    }

    @SuppressWarnings("deprecation")
    private void scanWifi() {
        try {
            if (droitWifi()) wifi().startScan();
        } catch (Exception ignore) {
        }
        liste.postDelayed(new Runnable() {
            @Override
            public void run() {
                if (!isFinishing() && mode.equals("wifi")) {
                    View f = getCurrentFocus();
                    index = 1000;
                    remplir(f != null && f.getTag() != null ? f.getTag().toString() : null);
                }
            }
        }, 3500);
    }

    @SuppressWarnings("deprecation")
    private void remplirWifi(String focusTag) {
        if (!droitWifi()) {
            if (!dejaDemande) {
                dejaDemande = true;
                demander(android.Manifest.permission.ACCESS_FINE_LOCATION,
                        android.Manifest.permission.ACCESS_COARSE_LOCATION);
            }
            liste.addView(section("WI-FI"));
            liste.addView(ligne("permwifi", R.drawable.ic_wifi, "Autoriser Zeus à voir les Wi-Fi",
                    "Android appelle ça « localisation » : Zeus ne s'en sert que pour lister les réseaux",
                    "Autoriser", new Runnable() {
                        @Override
                        public void run() {
                            demander(android.Manifest.permission.ACCESS_FINE_LOCATION,
                                    android.Manifest.permission.ACCESS_COARSE_LOCATION);
                        }
                    }));
            liste.findViewWithTag("permwifi").requestFocus();
            return;
        }
        WifiManager wm = wifi();
        if (!wm.isWifiEnabled()) {
            liste.addView(section("WI-FI"));
            liste.addView(ligne("wifioff", R.drawable.ic_wifi, "Le Wi-Fi est coupé", "Allume-le dans Android",
                    "Ouvrir", vers("Réseau et Internet", new Intent(Settings.ACTION_WIFI_SETTINGS))));
            liste.findViewWithTag("wifioff").requestFocus();
            return;
        }
        String actuel = "";
        try {
            actuel = wm.getConnectionInfo().getSSID().replace("\"", "");
            if (actuel.contains("unknown ssid")) actuel = "";
        } catch (Exception ignore) {
        }
        liste.addView(section("CONNECTÉ"));
        liste.addView(ligne("wifiactuel", R.drawable.ic_wifi, actuel.isEmpty() ? "Pas de Wi-Fi" : actuel,
                reseau(), actuel.isEmpty() ? null : "\u2713", new Runnable() {
                    @Override
                    public void run() {
                        ZeusDialogue.bulle(ReglagesActivity.this, "Connecté \u00B7 " + reseau());
                    }
                }));

        Map<String, ScanResult> meilleurs = new HashMap<>();
        try {
            for (ScanResult r : wm.getScanResults()) {
                if (r.SSID == null || r.SSID.isEmpty()) continue;
                ScanResult d = meilleurs.get(r.SSID);
                if (d == null || r.level > d.level) meilleurs.put(r.SSID, r);
            }
        } catch (Exception ignore) {
        }
        List<ScanResult> res = new ArrayList<>(meilleurs.values());
        Collections.sort(res, new java.util.Comparator<ScanResult>() {
            @Override
            public int compare(ScanResult x, ScanResult y) {
                return y.level - x.level;
            }
        });
        liste.addView(section("RÉSEAUX AUTOUR (" + res.size() + ")"));
        int n = 0;
        for (final ScanResult r : res) {
            if (++n > 20) break;
            if (r.SSID.equals(actuel)) continue;
            final boolean protege = r.capabilities != null
                    && (r.capabilities.contains("WPA") || r.capabilities.contains("SAE") || r.capabilities.contains("WEP"));
            final boolean wpa3 = r.capabilities != null && r.capabilities.contains("SAE") && !r.capabilities.contains("PSK");
            int niveau = WifiManager.calculateSignalLevel(r.level, 4);
            String signal = niveau >= 3 ? "Excellent" : niveau == 2 ? "Bon" : niveau == 1 ? "Moyen" : "Faible";
            liste.addView(ligne("ssid:" + r.SSID, R.drawable.ic_wifi, r.SSID,
                    "Signal " + signal + (protege ? " \u00B7 \uD83D\uDD12 protégé" : " \u00B7 ouvert"),
                    "Se connecter", new Runnable() {
                        @Override
                        public void run() {
                            if (!protege) {
                                connecterWifi(r.SSID, null, false);
                                return;
                            }
                            if (Build.VERSION.SDK_INT >= 29 && MajZeus.moduleWifi(ReglagesActivity.this)
                                    && reseauxModule().contains(r.SSID)) {
                                reconnecterConnu(r.SSID, wpa3);
                                return;
                            }
                            ZeusDialogue.motDePasse(ReglagesActivity.this, "Wi-Fi « " + r.SSID + " »",
                                    new ZeusDialogue.Saisie() {
                                        @Override
                                        public void valide(String mdp) {
                                            connecterWifi(r.SSID, mdp, wpa3);
                                        }
                                    });
                        }
                    }));
        }
        liste.addView(section("OUTILS"));
        liste.addView(ligne("wifiscan", R.drawable.ic_reset, "Actualiser", "Chercher à nouveau les réseaux", null,
                new Runnable() {
                    @Override
                    public void run() {
                        ZeusDialogue.bulle(ReglagesActivity.this, "Recherche des réseaux...");
                        scanWifi();
                    }
                }));
        if (!BuildConfig.PLAY && Build.VERSION.SDK_INT >= 29 && !MajZeus.moduleWifi(this)) {
            liste.addView(ligne("modulewifi", R.drawable.ic_eclair, "Se connecter sans écran gris",
                    "Installe le module Wi-Fi Zeus (une seule fois, quelques Ko)", "Installer",
                    new Runnable() {
                        @Override
                        public void run() {
                            MajZeus.installerModuleWifi(ReglagesActivity.this);
                        }
                    }));
        }
        liste.addView(ligne("wifiandroid", R.drawable.ic_tout, "Réglages Wi-Fi avancés",
                "Oublier un réseau, IP fixe, proxy (écran d'Android)", null,
                vers("Réseau et Internet", new Intent(Settings.ACTION_WIFI_SETTINGS))));
        View cible = focusTag != null ? liste.findViewWithTag(focusTag) : null;
        if (cible == null) cible = liste.findViewWithTag("wifiactuel");
        if (cible != null) cible.requestFocus();
    }

    private String ssidVoulu;

    @SuppressWarnings("deprecation")
    private String ssidConnecte() {
        try {
            return wifi().getConnectionInfo().getSSID().replace("\"", "");
        } catch (Exception e) {
            return "";
        }
    }

    /** Android a enregistre le reseau mais reste parfois sur l'ancien : on propose de basculer. */
    private void verifierBascule(final String ssid) {
        liste.postDelayed(new Runnable() {
            @Override
            public void run() {
                if (isFinishing() || ssid == null) return;
                if (ssid.equals(ssidConnecte())) {
                    ZeusDialogue.bulle(ReglagesActivity.this, "\u2713 Connecté à « " + ssid + " »");
                    rafraichir("wifiactuel");
                    return;
                }
                ZeusDialogue.liste(ReglagesActivity.this, "Wi-Fi",
                        "« " + ssid + " » est enregistré, mais la télé reste sur l'ancien réseau ou n'arrive pas à s'y "
                                + "connecter. Android ne laisse pas une appli forcer le changement : dans sa liste, "
                                + "choisis « " + ssid + " » (plus besoin du mot de passe). Si ça échoue encore, "
                                + "le réseau est trop récent pour la télé (WPA3, Wi-Fi 6 GHz).",
                        new String[]{"Ouvrir la liste Wi-Fi d'Android", "Rester comme ça"},
                        new ZeusDialogue.Choix() {
                            @Override
                            public void choisi(int index) {
                                if (index == 0) ouvrirPremier(ReglagesActivity.this, "Réseau et Internet",
                                        new Intent(Settings.ACTION_WIFI_SETTINGS));
                                else rafraichir("wifiactuel");
                            }
                        });
            }
        }, 8000);
    }

    private String mdpVoulu;
    private boolean wpa3Voulu;
    private boolean connuVoulu;

    /** Reseaux deja enregistres par le module Wi-Fi Zeus (mot de passe garde par Android). */
    private Set<String> reseauxModule() {
        return new HashSet<>(prefs.getStringSet("wifi_module", new HashSet<String>()));
    }

    private void reconnecterConnu(String ssid, boolean wpa3) {
        ssidVoulu = ssid;
        mdpVoulu = null;
        wpa3Voulu = wpa3;
        connuVoulu = true;
        try {
            startActivityForResult(new Intent("com.zeus.wifi.CONNECTER").setPackage(MajZeus.MODULE_WIFI)
                    .putExtra("ssid", ssid).putExtra("connu", true), 8);
        } catch (Exception e) {
            demanderMdp(ssid, wpa3);
        }
    }

    private void demanderMdp(final String ssid, final boolean wpa3) {
        ZeusDialogue.motDePasse(this, "Wi-Fi « " + ssid + " »", new ZeusDialogue.Saisie() {
            @Override
            public void valide(String mdp) {
                connecterWifi(ssid, mdp, wpa3);
            }
        });
    }

    private void connecterWifi(String ssid, String mdp, boolean wpa3) {
        // Module Wi-Fi Zeus present : connexion directe, sans la fenetre grise d'Android
        if (Build.VERSION.SDK_INT >= 29 && MajZeus.moduleWifi(this)) {
            ssidVoulu = ssid;
            mdpVoulu = mdp;
            wpa3Voulu = wpa3;
            connuVoulu = false;
            try {
                Intent i = new Intent("com.zeus.wifi.CONNECTER").setPackage(MajZeus.MODULE_WIFI)
                        .putExtra("ssid", ssid).putExtra("mdp", mdp).putExtra("wpa3", wpa3);
                startActivityForResult(i, 8);
                return;
            } catch (Exception ignore) {
            }
        }
        connecterWifiSysteme(ssid, mdp, wpa3);
    }

    @SuppressWarnings("deprecation")
    private void connecterWifiSysteme(String ssid, String mdp, boolean wpa3) {
        try {
            if (Build.VERSION.SDK_INT >= 29) {
                WifiNetworkSuggestion.Builder b = new WifiNetworkSuggestion.Builder().setSsid(ssid);
                if (mdp != null) {
                    if (wpa3) b.setWpa3Passphrase(mdp);
                    else b.setWpa2Passphrase(mdp);
                }
                ArrayList<WifiNetworkSuggestion> l = new ArrayList<>();
                l.add(b.build());
                if (Build.VERSION.SDK_INT >= 30) {
                    // Enregistre le reseau comme si tu l'avais ajoute toi-meme (Android confirme une fois)
                    try {
                        ssidVoulu = ssid;
                        Intent i = new Intent(Settings.ACTION_WIFI_ADD_NETWORKS);
                        i.putParcelableArrayListExtra(Settings.EXTRA_WIFI_NETWORK_LIST, l);
                        startActivityForResult(i, 7);
                        return;
                    } catch (Exception ignore) {
                    }
                }
                WifiManager wm = wifi();
                wm.removeNetworkSuggestions(l);
                int r = wm.addNetworkSuggestions(l);
                ZeusDialogue.bulle(this, r == WifiManager.STATUS_NETWORK_SUGGESTIONS_SUCCESS
                        ? "\u2713 « " + ssid + " » ajouté : la télé va s'y connecter"
                        : "La télé a refusé ce réseau");
            } else {
                WifiManager wm = wifi();
                WifiConfiguration c = new WifiConfiguration();
                c.SSID = "\"" + ssid + "\"";
                if (mdp == null) c.allowedKeyManagement.set(WifiConfiguration.KeyMgmt.NONE);
                else c.preSharedKey = "\"" + mdp + "\"";
                int id = wm.addNetwork(c);
                wm.disconnect();
                wm.enableNetwork(id, true);
                wm.reconnect();
                ZeusDialogue.bulle(this, "\u2713 Connexion à « " + ssid + " »...");
            }
        } catch (Exception e) {
            ZeusDialogue.bulle(this, "Connexion impossible : vérifie le mot de passe");
        }
        liste.postDelayed(new Runnable() {
            @Override
            public void run() {
                if (!isFinishing()) rafraichir("wifiactuel");
            }
        }, 6000);
    }

    @Override
    protected void onActivityResult(int code, int res, Intent data) {
        super.onActivityResult(code, res, data);
        if (resultatCompte(this, code, res, data)) {
            recreate();
            return;
        }
        if (code == 8) {
            String raison = data == null ? null : data.getStringExtra("raison");
            if (res == RESULT_OK) {
                Set<String> s = reseauxModule();
                s.add(ssidVoulu);
                prefs.edit().putStringSet("wifi_module", s).apply();
                ZeusDialogue.bulle(this, "\u26A1 Connexion à « " + ssidVoulu + " »...");
                verifierBascule(ssidVoulu);
            } else if ("inconnu".equals(raison) || connuVoulu) {
                Set<String> s = reseauxModule();
                s.remove(ssidVoulu);
                prefs.edit().putStringSet("wifi_module", s).apply();
                demanderMdp(ssidVoulu, wpa3Voulu);
            } else if ("android".equals(raison)) {
                // Reseau enregistre avant Zeus par les reglages d'Android : Android interdit d'y toucher
                ZeusDialogue.liste(this, "Wi-Fi « " + ssidVoulu + " »",
                        "Ce réseau a été enregistré par Android avant Zeus, et Android interdit à Zeus de le modifier. "
                                + "Oublie-le une seule fois dans la liste d'Android, puis reviens ici : Zeus "
                                + "le gardera en mémoire et tu n'auras plus jamais l'écran gris ni le mot de passe.",
                        new String[]{"Ouvrir la liste d'Android pour l'oublier", "Me connecter quand même (écran gris)"},
                        new ZeusDialogue.Choix() {
                            @Override
                            public void choisi(int index) {
                                if (index == 0) ouvrirPremier(ReglagesActivity.this,
                                        "Réseau et Internet > " + ssidVoulu + " > Oublier",
                                        new Intent(Settings.ACTION_WIFI_SETTINGS));
                                else connecterWifiSysteme(ssidVoulu, mdpVoulu, wpa3Voulu);
                            }
                        });
            } else {
                connecterWifiSysteme(ssidVoulu, mdpVoulu, wpa3Voulu);
            }
            return;
        }
        if (code == 7) {
            if (res == RESULT_OK) {
                ZeusDialogue.bulle(this, "\u2713 Réseau enregistré : connexion...");
                verifierBascule(ssidVoulu);
            } else {
                ZeusDialogue.bulle(this, "Réseau non ajouté");
            }
        }
    }

    // ================================================================ Bluetooth Zeus

    private BluetoothAdapter adaptateur() {
        try {
            BluetoothManager bm = (BluetoothManager) getSystemService(Context.BLUETOOTH_SERVICE);
            return bm == null ? null : bm.getAdapter();
        } catch (Exception e) {
            return null;
        }
    }

    private void ecouterBluetooth() {
        recepteurBt = new BroadcastReceiver() {
            @Override
            public void onReceive(Context c, Intent i) {
                try {
                    String act = i.getAction();
                    if (BluetoothDevice.ACTION_FOUND.equals(act)) {
                        BluetoothDevice d = i.getParcelableExtra(BluetoothDevice.EXTRA_DEVICE);
                        if (d == null) return;
                        for (BluetoothDevice x : trouves) if (x.getAddress().equals(d.getAddress())) return;
                        if (d.getName() == null) return;
                        trouves.add(d);
                    } else if (BluetoothAdapter.ACTION_DISCOVERY_FINISHED.equals(act)) {
                        recherche = false;
                    } else if (BluetoothDevice.ACTION_BOND_STATE_CHANGED.equals(act)) {
                        int etat = i.getIntExtra(BluetoothDevice.EXTRA_BOND_STATE, -1);
                        if (etat == BluetoothDevice.BOND_BONDED) {
                            ZeusDialogue.bulle(ReglagesActivity.this, "\u2713 Appareil associé");
                        }
                    }
                    View f = getCurrentFocus();
                    index = 1000;
                    remplir(f != null && f.getTag() != null ? f.getTag().toString() : null);
                } catch (Exception ignore) {
                }
            }
        };
        IntentFilter f = new IntentFilter();
        f.addAction(BluetoothDevice.ACTION_FOUND);
        f.addAction(BluetoothAdapter.ACTION_DISCOVERY_FINISHED);
        f.addAction(BluetoothDevice.ACTION_BOND_STATE_CHANGED);
        registerReceiver(recepteurBt, f);
    }

    @Override
    protected void onDestroy() {
        if (recepteurBt != null) {
            try {
                unregisterReceiver(recepteurBt);
            } catch (Exception ignore) {
            }
            try {
                BluetoothAdapter a = adaptateur();
                if (a != null && droitBluetooth()) a.cancelDiscovery();
            } catch (Exception ignore) {
            }
        }
        super.onDestroy();
    }

    private String typeAppareil(BluetoothDevice d) {
        try {
            BluetoothClass c = d.getBluetoothClass();
            if (c == null) return "Appareil";
            switch (c.getMajorDeviceClass()) {
                case BluetoothClass.Device.Major.AUDIO_VIDEO:
                    return "Son (casque, enceinte, barre de son)";
                case BluetoothClass.Device.Major.PERIPHERAL:
                    return "Manette, clavier ou télécommande";
                case BluetoothClass.Device.Major.PHONE:
                    return "Téléphone";
                default:
                    return "Appareil";
            }
        } catch (Exception e) {
            return "Appareil";
        }
    }

    private void remplirBluetooth(String focusTag) {
        final BluetoothAdapter ad = adaptateur();
        if (ad == null) {
            liste.addView(section("BLUETOOTH"));
            TextView t = texte("Cette télé n'a pas de Bluetooth.", 15, Color.WHITE, true);
            t.setPadding(dp(8), dp(8), 0, 0);
            liste.addView(t);
            return;
        }
        if (!droitBluetooth()) {
            if (!dejaDemande) {
                dejaDemande = true;
                demander("android.permission.BLUETOOTH_SCAN", "android.permission.BLUETOOTH_CONNECT");
            }
            liste.addView(section("BLUETOOTH"));
            liste.addView(ligne("permbt", R.drawable.ic_bluetooth, "Autoriser Zeus à voir les appareils",
                    "Pour associer casques, manettes et barres de son", "Autoriser", new Runnable() {
                        @Override
                        public void run() {
                            demander("android.permission.BLUETOOTH_SCAN", "android.permission.BLUETOOTH_CONNECT");
                        }
                    }));
            liste.findViewWithTag("permbt").requestFocus();
            return;
        }
        try {
            if (!ad.isEnabled()) {
                liste.addView(section("BLUETOOTH"));
                liste.addView(ligne("btoff", R.drawable.ic_bluetooth, "Le Bluetooth est coupé", "Android va demander de l'allumer",
                        "Allumer", new Runnable() {
                            @Override
                            public void run() {
                                try {
                                    startActivity(new Intent(BluetoothAdapter.ACTION_REQUEST_ENABLE));
                                } catch (Exception ignore) {
                                }
                            }
                        }));
                liste.findViewWithTag("btoff").requestFocus();
                return;
            }
            liste.addView(section("MES APPAREILS"));
            for (final BluetoothDevice d : ad.getBondedDevices()) {
                String nom = d.getName() == null ? d.getAddress() : d.getName();
                liste.addView(ligne("bt:" + d.getAddress(), R.drawable.ic_bluetooth, nom, typeAppareil(d),
                        "Associé \u2713", new Runnable() {
                            @Override
                            public void run() {
                                ZeusDialogue.bulle(ReglagesActivity.this, "Pour l'oublier : Réglages Bluetooth avancés");
                            }
                        }));
            }
            liste.addView(section(recherche ? "À PROXIMITÉ (recherche...)" : "À PROXIMITÉ"));
            liste.addView(ligne("btscan", R.drawable.ic_reset, recherche ? "Recherche en cours..." : "Rechercher des appareils",
                    "Mets ton casque ou ta manette en mode association", null, new Runnable() {
                        @Override
                        public void run() {
                            try {
                                trouves.clear();
                                if (ad.isDiscovering()) ad.cancelDiscovery();
                                recherche = ad.startDiscovery();
                                ZeusDialogue.bulle(ReglagesActivity.this, recherche
                                        ? "Recherche des appareils (12 s)..." : "Recherche impossible");
                                rafraichir("btscan");
                            } catch (Exception e) {
                                ZeusDialogue.bulle(ReglagesActivity.this, "Recherche impossible");
                            }
                        }
                    }));
            for (final BluetoothDevice d : new ArrayList<>(trouves)) {
                if (d.getBondState() == BluetoothDevice.BOND_BONDED) continue;
                liste.addView(ligne("bt:" + d.getAddress(), R.drawable.ic_bluetooth, d.getName(), typeAppareil(d),
                        d.getBondState() == BluetoothDevice.BOND_BONDING ? "Association..." : "Associer",
                        new Runnable() {
                            @Override
                            public void run() {
                                try {
                                    ad.cancelDiscovery();
                                    d.createBond();
                                    ZeusDialogue.bulle(ReglagesActivity.this, "Association avec " + d.getName() + "...");
                                } catch (Exception e) {
                                    ZeusDialogue.bulle(ReglagesActivity.this, "Association impossible");
                                }
                            }
                        }));
            }
        } catch (SecurityException e) {
            ZeusDialogue.bulle(this, "Autorisation Bluetooth manquante");
        }
        liste.addView(section("OUTILS"));
        liste.addView(ligne("btandroid", R.drawable.ic_tout, "Réglages Bluetooth avancés",
                "Oublier un appareil, télécommande (écran d'Android)", null,
                vers("Télécommandes et accessoires", new Intent(Settings.ACTION_BLUETOOTH_SETTINGS))));
        View cible = focusTag != null ? liste.findViewWithTag(focusTag) : null;
        if (cible == null) cible = liste.findViewWithTag("btscan");
        if (cible != null) cible.requestFocus();
    }

    // ------------------------------------------------------------ bouton Home

    private void activerHome() {
        if (!ZeusAccueilService.actif(this) && droitProtege()) {
            try {
                android.content.ContentResolver cr = getContentResolver();
                String comp = getPackageName() + "/" + ZeusAccueilService.class.getName();
                String act = Settings.Secure.getString(cr, Settings.Secure.ENABLED_ACCESSIBILITY_SERVICES);
                String nouv = (act == null || act.isEmpty() || act.equals("null")) ? comp : act + ":" + comp;
                Settings.Secure.putString(cr, Settings.Secure.ENABLED_ACCESSIBILITY_SERVICES, nouv);
                Settings.Secure.putInt(cr, Settings.Secure.ACCESSIBILITY_ENABLED, 1);
                ZeusDialogue.bulle(this, "\u2713 Bouton Home : Zeus activé");
                rafraichir("home");
                return;
            } catch (Exception ignore) {
            }
        }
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
                        + "Pourquoi l'accessibilité ? Zeus s'en sert seulement pour deux choses : savoir quand "
                        + "l'accueil d'origine s'ouvre (pour afficher Zeus à la place) et les touches de volume "
                        + "(pour sa barre de volume). Il ne lit pas le contenu de l'écran, n'utilise aucune autre "
                        + "touche et n'envoie rien sur internet.",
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
