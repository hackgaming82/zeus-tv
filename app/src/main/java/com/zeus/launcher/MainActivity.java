package com.zeus.launcher;

import android.animation.Animator;
import android.animation.ObjectAnimator;
import android.animation.ValueAnimator;
import android.app.Activity;
import android.app.AlertDialog;
import android.content.BroadcastReceiver;
import android.content.ComponentCallbacks2;
import android.content.ComponentName;
import android.content.Context;
import android.content.Intent;
import android.content.IntentFilter;
import android.content.SharedPreferences;
import android.content.pm.ApplicationInfo;
import android.content.pm.PackageManager;
import android.content.pm.ResolveInfo;
import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.Typeface;
import android.graphics.drawable.BitmapDrawable;
import android.graphics.drawable.Drawable;
import android.graphics.drawable.GradientDrawable;
import android.graphics.drawable.LayerDrawable;
import android.media.tv.TvContract;
import android.media.tv.TvInputInfo;
import android.media.tv.TvInputManager;
import android.net.Uri;
import android.os.Build;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.provider.Settings;
import android.text.TextUtils;
import android.util.TypedValue;
import android.view.Gravity;
import android.view.KeyEvent;
import android.view.View;
import android.view.ViewGroup;
import android.view.animation.AccelerateDecelerateInterpolator;
import android.view.animation.DecelerateInterpolator;
import android.view.animation.OvershootInterpolator;
import android.widget.FrameLayout;
import android.widget.HorizontalScrollView;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextClock;
import android.widget.TextView;
import android.widget.Toast;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.Calendar;
import java.util.Collections;
import java.util.Comparator;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;

/**
 * ZEUS TV - ecran d'accueil ultra leger, style Zeus IA.
 * Aucune pub, aucune recommandation, aucun service en arriere-plan,
 * aucune connexion internet, aucune bibliotheque externe.
 * Les animations s'adaptent a la RAM de la tele et s'arretent des qu'on quitte l'accueil.
 */
public class MainActivity extends Activity {

    private static final String[] FAVORIS_DEFAUT = {
            "com.netflix.ninja",
            "com.google.android.youtube.tv",
            "com.amazon.amazonvideo.livingroom",
            "com.disney.disneyplus",
            "com.canal.android.canal",
            "com.google.android.youtube.tvmusic",
            "com.spotify.tv.android",
            "com.plexapp.android",
    };
    private static final String PKG_REGLAGES = "zeus.reglages";
    private static final String PKG_ZEUS = "zeus.zeus";
    private static final String PKG_PLUS = "zeus.plus";
    // Deja dans les Parametres Zeus : inutile sur l'accueil
    private static final String[] CACHEES_DEFAUT = {"com.android.tv.settings", "com.android.settings"};
    private final List<App> autres = new ArrayList<>();
    private static final int COLONNES = 5;

    private SharedPreferences prefs;
    private int profil = Theme.COMPLET;
    private int theme;
    private int acc, accFonce, accClair;

    private FrameLayout racine;
    private OrbeView orbe;
    private TextView salutation;
    private TextView sousTitre;
    private BoutonZeus boutonReprendre;
    private BoutonZeus boutonTele;
    private LinearLayout rangeeFavoris;
    private LinearLayout rangeeSources;
    private TextView titreSources;
    private View defilSources;
    private LinearLayout grille;
    private TextView aideFavoris;
    private TextView pastilleMaj;
    private final List<Animator> animFond = new ArrayList<>();

    private final List<App> applis = new ArrayList<>();
    private final Map<String, App> parPkg = new HashMap<>();
    private final List<App> sources = new ArrayList<>();
    private final Handler ui = new Handler(Looper.getMainLooper());
    private BroadcastReceiver recepteur;
    private TvInputManager tvm;
    private TvInputManager.TvInputCallback rappelTv;
    private boolean premierAffichage = true;
    private boolean aRecharger = false;
    private boolean introEnCours = false;
    private boolean visible = false;
    private boolean rejouerIntro = false;
    private BroadcastReceiver reveil;

    @Override
    public void onWindowFocusChanged(boolean focus) {
        super.onWindowFocusChanged(focus);
        if (focus && rejouerIntro) lancerIntroDemarrage();
    }

    /** Animation Zeus quand la tele s'allume (demarrage ou sortie de veille). */
    private View cache;

    private void couvrir() {
        if (cache != null || racine == null) return;
        cache = new View(this);
        cache.setBackgroundColor(Theme.FOND);
        racine.addView(cache, new FrameLayout.LayoutParams(-1, -1));
    }

    private void decouvrir() {
        if (cache != null && racine != null) racine.removeView(cache);
        cache = null;
    }

    private void lancerIntroDemarrage() {
        rejouerIntro = false;
        if (introEnCours || racine == null) {
            decouvrir();
            return;
        }
        introEnCours = true;
        introDemarrage();
        decouvrir();
    }

    /**
     * Animation d'allumage (plus longue que l'intro normale) : le logo arrive, un anneau se remplit
     * "Demarrage booste par Zeus", l'eclair frappe, puis Zeus dit bonjour. Une touche la passe.
     */
    private void introDemarrage() {
        final FrameLayout voile = new FrameLayout(this);
        voile.setBackgroundColor(Theme.FOND);
        voile.setClickable(true);
        voile.setFocusable(true);
        voile.setFocusableInTouchMode(true);
        racine.addView(voile, new FrameLayout.LayoutParams(-1, -1));

        final View lueur = new View(this);
        lueur.setBackground(halo(0.5f, 0.45f, Theme.alpha(acc, 0x88), 300));
        voile.addView(lueur, new FrameLayout.LayoutParams(-1, -1));
        lueur.setAlpha(0f);

        FrameLayout centre = new FrameLayout(this);
        FrameLayout.LayoutParams cp = new FrameLayout.LayoutParams(dp(250), dp(250), Gravity.CENTER);
        cp.bottomMargin = dp(70);
        voile.addView(centre, cp);

        final float[] avance = {0f};
        final View anneau = new View(this) {
            final android.graphics.Paint fond = new android.graphics.Paint(android.graphics.Paint.ANTI_ALIAS_FLAG);
            final android.graphics.Paint trait = new android.graphics.Paint(android.graphics.Paint.ANTI_ALIAS_FLAG);
            final android.graphics.RectF r = new android.graphics.RectF();

            @Override
            protected void onDraw(Canvas c) {
                float e = dp(5);
                r.set(e, e, getWidth() - e, getHeight() - e);
                fond.setStyle(android.graphics.Paint.Style.STROKE);
                fond.setStrokeWidth(e);
                fond.setColor(0x1FFFFFFF);
                c.drawOval(r, fond);
                trait.setStyle(android.graphics.Paint.Style.STROKE);
                trait.setStrokeWidth(e);
                trait.setStrokeCap(android.graphics.Paint.Cap.ROUND);
                trait.setShader(new android.graphics.SweepGradient(getWidth() / 2f, getHeight() / 2f,
                        new int[]{Theme.CYAN, acc, accClair, Theme.CYAN}, null));
                c.drawArc(r, -90, 360 * avance[0], false, trait);
            }
        };
        centre.addView(anneau, new FrameLayout.LayoutParams(-1, -1));
        anneau.setAlpha(0f);

        final View onde = new View(this);
        GradientDrawable cercle = new GradientDrawable();
        cercle.setShape(GradientDrawable.OVAL);
        cercle.setStroke(dp(3), accClair);
        onde.setBackground(cercle);
        centre.addView(onde, new FrameLayout.LayoutParams(dp(170), dp(170), Gravity.CENTER));
        onde.setAlpha(0f);

        final ImageView logo = new ImageView(this);
        logo.setImageResource(R.drawable.zeus_logo);
        centre.addView(logo, new FrameLayout.LayoutParams(dp(160), dp(160), Gravity.CENTER));
        logo.setAlpha(0f);
        logo.setScaleX(0.2f);
        logo.setScaleY(0.2f);
        logo.setRotation(-200f);

        // Trois petites etincelles qui tournent autour du logo
        final FrameLayout orbite = new FrameLayout(this);
        centre.addView(orbite, new FrameLayout.LayoutParams(-1, -1));
        int[] couleurs = {Theme.CYAN, accClair, Color.WHITE};
        for (int k = 0; k < 3; k++) {
            View point = new View(this);
            GradientDrawable gp = new GradientDrawable();
            gp.setShape(GradientDrawable.OVAL);
            gp.setColor(couleurs[k]);
            point.setBackground(gp);
            FrameLayout.LayoutParams pp = new FrameLayout.LayoutParams(dp(10 - k * 2), dp(10 - k * 2), Gravity.CENTER);
            double ang = Math.toRadians(k * 120);
            point.setTranslationX((float) (Math.cos(ang) * dp(118)));
            point.setTranslationY((float) (Math.sin(ang) * dp(118)));
            orbite.addView(point, pp);
        }
        orbite.setAlpha(0f);
        final ObjectAnimator tour = ObjectAnimator.ofFloat(orbite, "rotation", 0f, 360f);
        tour.setDuration(2600);
        tour.setRepeatCount(ValueAnimator.INFINITE);
        tour.setInterpolator(new android.view.animation.LinearInterpolator());
        final ObjectAnimator pulsX = ObjectAnimator.ofFloat(logo, "scaleX", 1f, 1.07f);
        final ObjectAnimator pulsY = ObjectAnimator.ofFloat(logo, "scaleY", 1f, 1.07f);
        for (ObjectAnimator o : new ObjectAnimator[]{pulsX, pulsY}) {
            o.setDuration(650);
            o.setRepeatCount(ValueAnimator.INFINITE);
            o.setRepeatMode(ValueAnimator.REVERSE);
        }

        final TextView ligne1 = texte("Démarrage boosté par Zeus", 18, Theme.TEXTE_DOUX, true);
        ligne1.setLetterSpacing(0.08f);
        ligne1.setGravity(Gravity.CENTER);
        FrameLayout.LayoutParams l1 = new FrameLayout.LayoutParams(-1, -2, Gravity.CENTER);
        l1.topMargin = dp(120);
        voile.addView(ligne1, l1);
        ligne1.setAlpha(0f);

        int hh = Calendar.getInstance().get(Calendar.HOUR_OF_DAY);
        String prenom = prefs.getString("prenom", "");
        String bonjour = (hh >= 6 && hh < 18 ? "Bonjour" : "Bonsoir") + (prenom.isEmpty() ? "" : " " + prenom) + " \uD83D\uDC4B";
        final TextView ligne2 = texte(bonjour, 38, Color.WHITE, true);
        ligne2.setGravity(Gravity.CENTER);
        FrameLayout.LayoutParams l2 = new FrameLayout.LayoutParams(-1, -2, Gravity.CENTER);
        l2.topMargin = dp(110);
        voile.addView(ligne2, l2);
        ligne2.setAlpha(0f);
        final TextView ligne3 = texte("Bienvenue sur ta télé \u26A1", 18, accClair, true);
        ligne3.setGravity(Gravity.CENTER);
        FrameLayout.LayoutParams l3 = new FrameLayout.LayoutParams(-1, -2, Gravity.CENTER);
        l3.topMargin = dp(168);
        voile.addView(ligne3, l3);
        ligne3.setAlpha(0f);

        final View flash = new View(this);
        flash.setBackgroundColor(0xFFFFFFFF);
        flash.setAlpha(0f);
        voile.addView(flash, new FrameLayout.LayoutParams(-1, -1));

        final boolean[] fini = {false};
        final Runnable fermer = new Runnable() {
            @Override
            public void run() {
                if (fini[0]) return;
                fini[0] = true;
                tour.cancel();
                pulsX.cancel();
                pulsY.cancel();
                voile.animate().alpha(0f).setDuration(600).withEndAction(new Runnable() {
                    @Override
                    public void run() {
                        racine.removeView(voile);
                        introEnCours = false;
                    }
                }).start();
            }
        };
        voile.setOnKeyListener(new View.OnKeyListener() {
            @Override
            public boolean onKey(View v, int code, KeyEvent e) {
                if (e.getAction() == KeyEvent.ACTION_DOWN) fermer.run();
                return true;
            }
        });
        voile.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                fermer.run();
            }
        });
        voile.requestFocus();

        // 1. le logo et l'anneau arrivent
        lueur.animate().alpha(1f).setDuration(900).start();
        logo.animate().alpha(1f).scaleX(1f).scaleY(1f).rotation(0f).setDuration(1100)
                .setInterpolator(new OvershootInterpolator(1.2f)).withEndAction(new Runnable() {
                    @Override
                    public void run() {
                        if (fini[0]) return;
                        pulsX.start();
                        pulsY.start();
                    }
                }).start();
        anneau.animate().alpha(1f).setStartDelay(700).setDuration(500).start();
        orbite.animate().alpha(1f).setStartDelay(700).setDuration(600).start();
        tour.start();
        ligne1.animate().alpha(1f).setStartDelay(900).setDuration(500).start();

        // 2. l'anneau se remplit
        final ValueAnimator charge = ValueAnimator.ofFloat(0f, 1f);
        charge.setStartDelay(1100);
        charge.setDuration(2800);
        charge.setInterpolator(new android.view.animation.AccelerateDecelerateInterpolator());
        charge.addUpdateListener(new ValueAnimator.AnimatorUpdateListener() {
            @Override
            public void onAnimationUpdate(ValueAnimator a) {
                avance[0] = (float) a.getAnimatedValue();
                anneau.invalidate();
            }
        });
        charge.addListener(new android.animation.AnimatorListenerAdapter() {
            @Override
            public void onAnimationEnd(Animator a) {
                if (fini[0]) return;
                pulsX.cancel();
                pulsY.cancel();
                orbite.animate().alpha(0f).scaleX(2f).scaleY(2f).setDuration(500).start();
                // 3. l'eclair frappe
                flash.animate().alpha(0.55f).setDuration(70).withEndAction(new Runnable() {
                    @Override
                    public void run() {
                        flash.animate().alpha(0f).setDuration(320).start();
                    }
                }).start();
                onde.setAlpha(1f);
                onde.animate().scaleX(5f).scaleY(5f).alpha(0f).setDuration(800)
                        .setInterpolator(new DecelerateInterpolator()).start();
                anneau.animate().alpha(0f).scaleX(1.3f).scaleY(1.3f).setDuration(400).start();
                logo.setScaleX(1.25f);
                logo.setScaleY(1.25f);
                logo.animate().scaleX(1f).scaleY(1f).setDuration(380)
                        .setInterpolator(new OvershootInterpolator(3f)).start();
                ligne1.animate().alpha(0f).setDuration(200).start();
                // 4. Zeus dit bonjour
                ligne2.setTranslationY(dp(16));
                ligne2.animate().alpha(1f).translationY(0).setStartDelay(250).setDuration(450)
                        .setInterpolator(new DecelerateInterpolator()).start();
                ligne3.setTranslationY(dp(12));
                ligne3.animate().alpha(1f).translationY(0).setStartDelay(500).setDuration(450).start();
                ui.postDelayed(fermer, 2800);
            }
        });
        charge.start();
    }

    @Override
    protected void onActivityResult(int code, int res, Intent data) {
        super.onActivityResult(code, res, data);
        if (ReglagesActivity.resultatCompte(this, code, res, data)) recreate();
    }

    static class App {
        String pkg;
        String nom;
        Drawable image;
        Bitmap rendu;      // banniere ou icone deja a la bonne taille
        boolean banniere;
        Intent lancement;
        List<Intent> secours = new ArrayList<>();
        int etat;          // 0 = inconnu, 1 = branche, 2 = debranche
        boolean tuner;
        boolean tele;      // appli faite pour la tele (banniere / leanback)
        boolean systeme;   // appli du fabricant
    }

    // ================================================================ cycle de vie

    @Override
    protected void onCreate(Bundle etat) {
        super.onCreate(etat);
        prefs = getSharedPreferences("zeus", MODE_PRIVATE);
        lireTheme();
        // Juste apres l'allumage, l'ecran n'est pas encore visible : l'intro attend d'etre a l'ecran
        boolean demarrage = android.os.SystemClock.elapsedRealtime() < 180000;
        introEnCours = etat == null && profil != Theme.ECO && !demarrage;
        rejouerIntro = demarrage && profil != Theme.ECO;
        reveil = new BroadcastReceiver() {
            @Override
            public void onReceive(Context c, Intent i) {
                if (profil == Theme.ECO) return;
                rejouerIntro = true;
                if (Intent.ACTION_SCREEN_OFF.equals(i.getAction())) {
                    // On cache l'accueil des l'extinction : au rallumage, on ne le voit pas avant l'animation
                    couvrir();
                    return;
                }
                if (visible && hasWindowFocus()) lancerIntroDemarrage();
            }
        };
        IntentFilter fe = new IntentFilter(Intent.ACTION_SCREEN_ON);
        fe.addAction(Intent.ACTION_SCREEN_OFF);
        registerReceiver(reveil, fe);
        setContentView(construireEcran());
        if (rejouerIntro) couvrir();
        if (introEnCours) intro();

        recepteur = new BroadcastReceiver() {
            @Override
            public void onReceive(Context c, Intent i) {
                charger(null);
            }
        };
        IntentFilter f = new IntentFilter();
        f.addAction(Intent.ACTION_PACKAGE_ADDED);
        f.addAction(Intent.ACTION_PACKAGE_REMOVED);
        f.addAction(Intent.ACTION_PACKAGE_CHANGED);
        f.addDataScheme("package");
        if (Build.VERSION.SDK_INT >= 33) {
            registerReceiver(recepteur, f, Context.RECEIVER_EXPORTED);
        } else {
            registerReceiver(recepteur, f);
        }

        try {
            tvm = (TvInputManager) getSystemService(Context.TV_INPUT_SERVICE);
        } catch (Exception e) {
            tvm = null;
        }
        if (tvm != null) {
            rappelTv = new TvInputManager.TvInputCallback() {
                @Override
                public void onInputStateChanged(String id, int st) {
                    afficherSources();
                }

                @Override
                public void onInputAdded(String id) {
                    afficherSources();
                }

                @Override
                public void onInputRemoved(String id) {
                    afficherSources();
                }
            };
            try {
                tvm.registerCallback(rappelTv, ui);
            } catch (Exception ignore) {
            }
        }
        charger(null);
    }

    private void lireTheme() {
        profil = Theme.profil(this, prefs);
        theme = Theme.index(prefs);
        acc = Theme.accent(prefs);
        accFonce = Theme.fonce(prefs);
        accClair = Theme.clair(prefs);
    }

    @Override
    protected void onStart() {
        super.onStart();
        if (aRecharger) {
            aRecharger = false;
            premierAffichage = true;
            charger(null);
        }
    }

    @Override
    protected void onResume() {
        super.onResume();
        // Theme ou niveau d'animation change dans les reglages : on reconstruit.
        if (Theme.index(prefs) != theme || Theme.profil(this, prefs) != profil) {
            recreate();
            return;
        }
        visible = true;
        animer(true);
        majSalutation();
        majBoutons();
        afficherSources();
        premierLancement();
        majPastille();
        MajZeus.verifierEnFond(prefs, new Runnable() {
            @Override
            public void run() {
                majPastille();
            }
        }, false);
    }

    private void majPastille() {
        if (pastilleMaj != null) pastilleMaj.setVisibility(MajZeus.dispo(prefs) ? View.VISIBLE : View.GONE);
    }

    /**
     * Premier lancement : bienvenue + prenom, puis guide du bouton Home si besoin.
     * (Montre aussi une fois aux personnes qui avaient une ancienne version.)
     */
    private void premierLancement() {
        if (prefs.getBoolean("bienvenue_faite", false)) return;
        prefs.edit().putBoolean("bienvenue_faite", true).apply();
        ui.postDelayed(new Runnable() {
            @Override
            public void run() {
                if (isFinishing() || !visible) {
                    prefs.edit().putBoolean("bienvenue_faite", false).apply();
                    return;
                }
                demanderPrenomBienvenue();
            }
        }, introEnCours ? 2600 : 500);
    }

    private void demanderPrenomBienvenue() {
        ZeusDialogue.saisie(this, "Bienvenue sur Zeus TV",
                "Zeus remplace l'accueil de ta télé : plus léger, sans pub.\nComment tu t'appelles ?",
                prefs.getString("prenom", ""), new ZeusDialogue.Saisie() {
                    @Override
                    public void valide(String texte) {
                        prefs.edit().putString("prenom", texte).apply();
                        majSalutation();
                        if (profil != Theme.ECO) {
                            salutation.setScaleX(0.8f);
                            salutation.setScaleY(0.8f);
                            salutation.animate().scaleX(1f).scaleY(1f).setDuration(450)
                                    .setInterpolator(new OvershootInterpolator(2.5f)).start();
                        }
                        guideBoutonHome();
                    }
                }, new Runnable() {
                    @Override
                    public void run() {
                        guideBoutonHome();
                    }
                });
    }

    private void guideBoutonHome() {
        if (ZeusAccueilService.accueilParDefaut(this) || ZeusAccueilService.actif(this)) return;
        startActivity(new Intent(MainActivity.this, ReglagesActivity.class).putExtra("focus", "home"));
        overridePendingTransition(android.R.anim.fade_in, android.R.anim.fade_out);
    }

    @Override
    protected void onPause() {
        visible = false;
        animer(false);
        super.onPause();
    }

    @Override
    protected void onDestroy() {
        try {
            unregisterReceiver(recepteur);
            if (reveil != null) unregisterReceiver(reveil);
        } catch (Exception ignore) {
        }
        try {
            if (tvm != null && rappelTv != null) tvm.unregisterCallback(rappelTv);
        } catch (Exception ignore) {
        }
        for (Animator a : animFond) a.cancel();
        super.onDestroy();
    }

    @Override
    public void onBackPressed() {
        // On est l'accueil : le bouton retour ne fait rien.
    }

    /** Demarre / arrete toutes les animations de l'accueil. */
    private void animer(boolean oui) {
        if (oui && profil != Theme.ECO) {
            orbe.setImagesParSeconde(profil == Theme.COMPLET ? 30 : Theme.ramMo < 1200 ? 15 : 20);
            orbe.demarrer();
            for (Animator a : animFond) {
                if (a.isPaused()) a.resume();
                else if (!a.isStarted()) a.start();
            }
        } else {
            orbe.arreter();
            orbe.invalidate();
            for (Animator a : animFond) if (a.isStarted()) a.pause();
        }
    }

    @Override
    public void onTrimMemory(int niveau) {
        super.onTrimMemory(niveau);
        if (niveau >= ComponentCallbacks2.TRIM_MEMORY_UI_HIDDEN) animer(false);
        boolean petiteTele = profil == Theme.ECO && niveau >= ComponentCallbacks2.TRIM_MEMORY_UI_HIDDEN;
        if (petiteTele || niveau >= ComponentCallbacks2.TRIM_MEMORY_BACKGROUND) {
            // La tele a besoin de memoire (Netflix, HDMI...) : on rend tout.
            rangeeFavoris.removeAllViews();
            grille.removeAllViews();
            rangeeSources.removeAllViews();
            applis.clear();
            parPkg.clear();
            sources.clear();
            aRecharger = true;
        }
    }

    // ================================================================ outils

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

    private TextView etiquette(String s) {
        TextView t = texte(s, 11, Theme.TEXTE_DOUX, true);
        t.setLetterSpacing(0.18f);
        GradientDrawable trait = new GradientDrawable(GradientDrawable.Orientation.TOP_BOTTOM,
                new int[]{accClair, acc});
        trait.setCornerRadius(dp(2));
        trait.setBounds(0, 0, dp(4), dp(14));
        t.setCompoundDrawables(trait, null, null, null);
        t.setCompoundDrawablePadding(dp(9));
        t.setGravity(Gravity.CENTER_VERTICAL);
        t.setPadding(dp(10), dp(18), 0, dp(2));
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

    private HorizontalScrollView rangee(LinearLayout contenu) {
        HorizontalScrollView h = new HorizontalScrollView(this);
        h.setHorizontalScrollBarEnabled(false);
        h.setClipChildren(false);
        h.setClipToPadding(false);
        contenu.setClipChildren(false);
        contenu.setClipToPadding(false);
        contenu.setPadding(0, dp(4), dp(24), dp(4));
        h.addView(contenu);
        return h;
    }

    /** Redessine une image a la taille exacte de la tuile (4x moins de RAM qu'une banniere brute). */
    /** Banniere de l'appli dans sa meilleure definition (evite le flou sur les tuiles). */
    private Drawable banniereHD(PackageManager pm, android.content.pm.ActivityInfo ai) {
        try {
            int res = ai.banner != 0 ? ai.banner : ai.applicationInfo.banner;
            if (res == 0) return null;
            android.content.res.Resources r = pm.getResourcesForApplication(ai.applicationInfo);
            return r.getDrawableForDensity(res, android.util.DisplayMetrics.DENSITY_XXXHIGH, null);
        } catch (Throwable t) {
            return null;
        }
    }

    private Bitmap rendre(Drawable d, int largeurDp, int hauteurDp) {
        if (d == null) return null;
        try {
            int w = dp(largeurDp), h = dp(hauteurDp);
            Bitmap b = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888);
            b.setDensity(Bitmap.DENSITY_NONE);
            Canvas c = new Canvas(b);
            c.setDensity(Bitmap.DENSITY_NONE);
            if (d instanceof android.graphics.drawable.BitmapDrawable
                    && ((android.graphics.drawable.BitmapDrawable) d).getBitmap() != null) {
                Bitmap src = ((android.graphics.drawable.BitmapDrawable) d).getBitmap();
                if (src.getWidth() > w * 2) {
                    // Gros ecart de taille : on reduit en deux fois pour eviter le crenelage
                    src = Bitmap.createScaledBitmap(src, w * 2, Math.max(1, h * 2), true);
                }
                android.graphics.Paint p = new android.graphics.Paint(
                        android.graphics.Paint.FILTER_BITMAP_FLAG | android.graphics.Paint.ANTI_ALIAS_FLAG
                                | android.graphics.Paint.DITHER_FLAG);
                c.drawBitmap(src, null, new android.graphics.Rect(0, 0, w, h), p);
            } else {
                d.setBounds(0, 0, w, h);
                d.draw(c);
            }
            return b;
        } catch (Throwable t) {
            return null;
        }
    }

    // ================================================================ ecran

    private View construireEcran() {
        racine = new FrameLayout(this);
        GradientDrawable base = new GradientDrawable();
        base.setColor(Theme.FOND);
        racine.setBackground(new LayerDrawable(new Drawable[]{
                base,
                halo(0.85f, 0.05f, Theme.alpha(accFonce, 0x4D), 620),
                halo(0.50f, 0.22f, Theme.alpha(acc, 0x22), 420),
                halo(0.02f, 1.0f, 0x1F0891B2, 420),
        }));

        // Lumieres qui derivent lentement dans le fond (texture GPU : quasi gratuit)
        if (profil != Theme.ECO) {
            ajouterLumiere(0.70f, -0.10f, Theme.alpha(acc, 0x30), 560, 19000, 120, 70);
            ajouterLumiere(-0.15f, 0.55f, 0x220891B2, 520, 23000, -90, 110);
            ajouterLumiere(0.30f, 0.80f, Theme.alpha(accFonce, 0x26), 480, 27000, 140, -80);
        }

        ScrollView defil = new ScrollView(this);
        defil.setFillViewport(true);
        defil.setVerticalScrollBarEnabled(false);
        defil.setClipChildren(false);
        racine.addView(defil, new FrameLayout.LayoutParams(-1, -1));

        LinearLayout col = new LinearLayout(this);
        col.setOrientation(LinearLayout.VERTICAL);
        col.setPadding(dp(44), dp(18), dp(44), dp(48));
        col.setClipChildren(false);
        col.setClipToPadding(false);
        defil.addView(col);

        col.addView(barreDuHaut());
        col.addView(heros());

        col.addView(etiquette("FAVORIS"));
        aideFavoris = texte("Appui long sur OK sur une appli pour l'épingler ici.", 14, Theme.TEXTE_DOUX, false);
        aideFavoris.setPadding(dp(10), dp(6), 0, dp(6));
        col.addView(aideFavoris);
        rangeeFavoris = new LinearLayout(this);
        col.addView(rangee(rangeeFavoris));

        titreSources = etiquette("TÉLÉ & HDMI");
        col.addView(titreSources);
        rangeeSources = new LinearLayout(this);
        defilSources = rangee(rangeeSources);
        col.addView(defilSources);

        col.addView(etiquette("TOUTES LES APPLIS"));
        grille = new LinearLayout(this);
        grille.setOrientation(LinearLayout.VERTICAL);
        grille.setClipChildren(false);
        grille.setClipToPadding(false);
        col.addView(grille);

        TextView sig = texte("Zeus TV " + Theme.VERSION + "  \u00B7  par " + Theme.AUTEUR,
                11, 0x668E86A8, false);
        sig.setPadding(dp(10), dp(24), 0, 0);
        col.addView(sig);
        return racine;
    }

    private void ajouterLumiere(float x, float y, int couleur, int tailleDp, long duree,
                                int dxDp, int dyDp) {
        View v = new View(this);
        GradientDrawable g = new GradientDrawable();
        g.setGradientType(GradientDrawable.RADIAL_GRADIENT);
        g.setColors(new int[]{couleur, 0x00000000});
        g.setGradientRadius(dp(tailleDp) / 2f);
        v.setBackground(g);
        v.setLayerType(View.LAYER_TYPE_HARDWARE, null);
        FrameLayout.LayoutParams lp = new FrameLayout.LayoutParams(dp(tailleDp), dp(tailleDp));
        racine.addView(v, lp);
        int largeur = getResources().getDisplayMetrics().widthPixels;
        int hauteur = getResources().getDisplayMetrics().heightPixels;
        v.setX(largeur * x);
        v.setY(hauteur * y);
        if (profil == Theme.COMPLET) {
            ObjectAnimator ax = ObjectAnimator.ofFloat(v, "translationX", v.getX(), v.getX() + dp(dxDp));
            ObjectAnimator ay = ObjectAnimator.ofFloat(v, "translationY", v.getY(), v.getY() + dp(dyDp));
            for (ObjectAnimator a : new ObjectAnimator[]{ax, ay}) {
                a.setDuration(duree);
                a.setRepeatCount(ValueAnimator.INFINITE);
                a.setRepeatMode(ValueAnimator.REVERSE);
                a.setInterpolator(new AccelerateDecelerateInterpolator());
                animFond.add(a);
            }
            ay.setDuration(duree * 13 / 10);
        }
    }

    /** Intro : le logo arrive, un eclair frappe, une onde de choc, puis l'accueil apparait. */
    private void intro() {
        final FrameLayout voile = new FrameLayout(this);
        voile.setBackgroundColor(Theme.FOND);
        voile.setClickable(true);
        racine.addView(voile, new FrameLayout.LayoutParams(-1, -1));

        final View lueur = new View(this);
        lueur.setBackground(halo(0.5f, 0.5f, Theme.alpha(acc, 0x88), 260));
        voile.addView(lueur, new FrameLayout.LayoutParams(-1, -1));
        lueur.setAlpha(0f);

        final View onde = new View(this);
        GradientDrawable anneau = new GradientDrawable();
        anneau.setShape(GradientDrawable.OVAL);
        anneau.setStroke(dp(3), accClair);
        onde.setBackground(anneau);
        voile.addView(onde, new FrameLayout.LayoutParams(dp(170), dp(170), Gravity.CENTER));
        onde.setAlpha(0f);

        final ImageView logo = new ImageView(this);
        logo.setImageResource(R.drawable.zeus_logo);
        voile.addView(logo, new FrameLayout.LayoutParams(dp(190), dp(190), Gravity.CENTER));

        final TextView nom = texte("Z E U S", 26, Color.WHITE, true);
        nom.setLetterSpacing(0.4f);
        FrameLayout.LayoutParams np = new FrameLayout.LayoutParams(-2, -2, Gravity.CENTER);
        np.topMargin = dp(150);
        voile.addView(nom, np);
        nom.setAlpha(0f);

        final View flash = new View(this);
        flash.setBackgroundColor(0xFFFFFFFF);
        flash.setAlpha(0f);
        voile.addView(flash, new FrameLayout.LayoutParams(-1, -1));

        logo.setAlpha(0f);
        logo.setScaleX(0.35f);
        logo.setScaleY(0.35f);
        logo.setRotation(-12f);
        lueur.animate().alpha(1f).setDuration(500).start();
        logo.animate().alpha(1f).scaleX(1.15f).scaleY(1.15f).rotation(0f).setDuration(480)
                .setInterpolator(new DecelerateInterpolator()).withEndAction(new Runnable() {
                    @Override
                    public void run() {
                        flash.animate().alpha(0.6f).setDuration(60).withEndAction(new Runnable() {
                            @Override
                            public void run() {
                                flash.animate().alpha(0f).setDuration(280).start();
                            }
                        }).start();
                        onde.setAlpha(1f);
                        onde.animate().scaleX(5f).scaleY(5f).alpha(0f).setDuration(700)
                                .setInterpolator(new DecelerateInterpolator()).start();
                        logo.animate().scaleX(1f).scaleY(1f).setDuration(300)
                                .setInterpolator(new OvershootInterpolator(3f)).start();
                        nom.setTranslationY(dp(10));
                        nom.animate().alpha(1f).translationY(0).setDuration(320).start();
                        voile.animate().alpha(0f).setStartDelay(750).setDuration(420)
                                .withEndAction(new Runnable() {
                                    @Override
                                    public void run() {
                                        racine.removeView(voile);
                                        introEnCours = false;
                                    }
                                }).start();
                    }
                }).start();
    }

    private View barreDuHaut() {
        LinearLayout barre = new LinearLayout(this);
        barre.setClipChildren(false);
        barre.setClipToPadding(false);
        barre.setGravity(Gravity.CENTER_VERTICAL);

        ImageView mini = new ImageView(this);
        mini.setImageResource(R.drawable.zeus_logo);
        barre.addView(mini, new LinearLayout.LayoutParams(dp(30), dp(30)));

        TextView nom = texte("ZEUS", 18, Color.WHITE, true);
        nom.setLetterSpacing(0.32f);
        nom.setPadding(dp(10), 0, dp(8), 0);
        barre.addView(nom);

        TextView tv = texte("TV", 10, Color.WHITE, true);
        GradientDrawable pastille = new GradientDrawable();
        pastille.setCornerRadius(dp(5));
        pastille.setColor(accFonce);
        tv.setBackground(pastille);
        tv.setPadding(dp(6), dp(2), dp(6), dp(2));
        barre.addView(tv);

        View pastilleVerte = new View(this);
        GradientDrawable vert = new GradientDrawable();
        vert.setShape(GradientDrawable.OVAL);
        vert.setColor(Theme.VERT);
        pastilleVerte.setBackground(vert);
        LinearLayout.LayoutParams pv = new LinearLayout.LayoutParams(dp(7), dp(7));
        pv.setMargins(dp(22), 0, dp(7), 0);
        barre.addView(pastilleVerte, pv);
        String etatBoost = ReglagesActivity.servicesCoupes(this) > 0 ? "boostée par Zeus" : "mode léger";
        barre.addView(texte(Build.MANUFACTURER.toUpperCase() + " " + etatBoost + "  \u00B7  0 pub",
                12, Theme.TEXTE_DOUX, true));
        if (profil == Theme.COMPLET) {
            ObjectAnimator pouls = ObjectAnimator.ofFloat(pastilleVerte, "alpha", 1f, 0.35f);
            pouls.setDuration(1400);
            pouls.setRepeatCount(ValueAnimator.INFINITE);
            pouls.setRepeatMode(ValueAnimator.REVERSE);
            animFond.add(pouls);
        }

        barre.addView(new View(this), new LinearLayout.LayoutParams(0, 1, 1f));

        // Pastille "Mise a jour" (visible seulement quand une nouvelle version existe)
        pastilleMaj = texte("\u26A1 Mise à jour", 12, Color.WHITE, true);
        final GradientDrawable fondMaj = new GradientDrawable(GradientDrawable.Orientation.LEFT_RIGHT,
                new int[]{acc, accFonce});
        fondMaj.setCornerRadius(dp(14));
        fondMaj.setStroke(dp(2), Color.TRANSPARENT);
        pastilleMaj.setBackground(fondMaj);
        pastilleMaj.setPadding(dp(12), dp(5), dp(12), dp(5));
        pastilleMaj.setFocusable(true);
        pastilleMaj.setClickable(true);
        pastilleMaj.setVisibility(View.GONE);
        pastilleMaj.setOnFocusChangeListener(new View.OnFocusChangeListener() {
            @Override
            public void onFocusChange(View v, boolean f) {
                fondMaj.setStroke(dp(2), f ? Color.WHITE : Color.TRANSPARENT);
                v.animate().scaleX(f ? 1.08f : 1f).scaleY(f ? 1.08f : 1f).setDuration(120).start();
            }
        });
        pastilleMaj.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                startActivity(new Intent(MainActivity.this, ReglagesActivity.class).putExtra("focus", "maj"));
            }
        });
        LinearLayout.LayoutParams pm = new LinearLayout.LayoutParams(-2, -2);
        pm.setMargins(0, 0, dp(14), 0);
        barre.addView(pastilleMaj, pm);

        LinearLayout capsule = new LinearLayout(this);
        capsule.setGravity(Gravity.CENTER_VERTICAL);
        capsule.setClipChildren(false);
        capsule.setClipToPadding(false);
        capsule.setPadding(dp(4), dp(3), dp(4), dp(3));
        GradientDrawable fondCapsule = new GradientDrawable();
        fondCapsule.setCornerRadius(dp(30));
        fondCapsule.setColor(0x1AFFFFFF);
        fondCapsule.setStroke(dp(1), 0x22FFFFFF);
        capsule.setBackground(fondCapsule);
        LinearLayout.LayoutParams lcap = new LinearLayout.LayoutParams(-2, -2);
        lcap.setMargins(0, 0, dp(14), 0);
        barre.addView(capsule, lcap);
        capsule.addView(boutonRond(R.drawable.ic_micro, new Runnable() {
            @Override
            public void run() {
                // Commande vocale Zeus : a venir. Pour l'instant le bouton ne lance rien.
                ZeusDialogue.bulle(MainActivity.this, "\uD83C\uDF99 Commande vocale Zeus : bientôt disponible \u26A1");
            }
        }));
        capsule.addView(boutonRond(R.drawable.ic_eclair, new Runnable() {
            @Override
            public void run() {
                boostInstantane();
            }
        }));
        View rondCompte = boutonRond(R.drawable.ic_compte, new Runnable() {
            @Override
            public void run() {
                ReglagesActivity.ouvrirCompte(MainActivity.this);
            }
        });
        String email = ReglagesActivity.compteGoogle(this);
        if (!email.isEmpty()) {
            // Initiale du compte Google, comme sur l'accueil Google TV
            FrameLayout f = (FrameLayout) rondCompte;
            f.removeAllViews();
            TextView ini = texte(email.substring(0, 1).toUpperCase(), 16, Color.WHITE, true);
            ini.setGravity(Gravity.CENTER);
            f.addView(ini, new FrameLayout.LayoutParams(-1, -1));
            f.setPadding(0, 0, 0, 0);
        }
        capsule.addView(rondCompte);
        capsule.addView(boutonRond(R.drawable.ic_reglages, new Runnable() {
            @Override
            public void run() {
                ouvrirParametres();
            }
        }));

        LinearLayout horloge = new LinearLayout(this);
        horloge.setOrientation(LinearLayout.VERTICAL);
        horloge.setGravity(Gravity.END);
        TextClock heure = new TextClock(this);
        heure.setFormat24Hour("HH:mm");
        heure.setFormat12Hour("HH:mm");
        heure.setTextSize(TypedValue.COMPLEX_UNIT_SP, 26);
        heure.setTextColor(Color.WHITE);
        heure.setTypeface(Typeface.create("sans-serif", Typeface.BOLD));
        heure.setGravity(Gravity.END);
        TextClock date = new TextClock(this);
        date.setFormat24Hour("EEEE d MMMM");
        date.setFormat12Hour("EEEE d MMMM");
        date.setTextSize(TypedValue.COMPLEX_UNIT_SP, 12);
        date.setTextColor(Theme.TEXTE_DOUX);
        date.setGravity(Gravity.END);
        horloge.addView(heure);
        horloge.addView(date);
        barre.addView(horloge);
        return barre;
    }

    /** Petit bouton rond de la barre du haut (compte, parametres). */
    private View boutonRond(int icone, final Runnable action) {
        final FrameLayout f = new FrameLayout(this);
        final GradientDrawable fond = new GradientDrawable();
        fond.setShape(GradientDrawable.OVAL);
        fond.setColor(Theme.CARTE);
        fond.setStroke(dp(1), Theme.BORD);
        f.setBackground(fond);
        f.setPadding(dp(8), dp(8), dp(8), dp(8));
        ImageView iv = new ImageView(this);
        iv.setImageResource(icone);
        f.addView(iv, new FrameLayout.LayoutParams(-1, -1));
        f.setFocusable(true);
        f.setClickable(true);
        f.setOnFocusChangeListener(new View.OnFocusChangeListener() {
            @Override
            public void onFocusChange(View v, boolean focus) {
                fond.setColor(focus ? acc : Theme.CARTE);
                fond.setStroke(dp(focus ? 2 : 1), focus ? Color.WHITE : Theme.BORD);
                v.animate().scaleX(focus ? 1.15f : 1f).scaleY(focus ? 1.15f : 1f)
                        .setDuration(profil == Theme.ECO ? 0 : 140).start();
            }
        });
        f.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                action.run();
            }
        });
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(dp(36), dp(36));
        lp.setMargins(0, 0, dp(12), 0);
        f.setLayoutParams(lp);
        return f;
    }

    /** Bouton Boost : l'eclair frappe l'orbe et Zeus libere la memoire. */
    private void boostInstantane() {
        orbe.foudre();
        if (profil != Theme.ECO) {
            orbe.animate().scaleX(1.18f).scaleY(1.18f).setDuration(140).withEndAction(new Runnable() {
                @Override
                public void run() {
                    orbe.animate().scaleX(1f).scaleY(1f).setDuration(380)
                            .setInterpolator(new OvershootInterpolator(2.5f)).start();
                }
            }).start();
        }
        new Thread(new Runnable() {
            @Override
            public void run() {
                final long mo = ReglagesActivity.liberer(getApplicationContext());
                ui.post(new Runnable() {
                    @Override
                    public void run() {
                        int coupes = ReglagesActivity.servicesCoupes(MainActivity.this);
                        String fin = coupes > 0 ? "  \u00B7  télé boostée \u2713" : "";
                        ZeusDialogue.bulle(MainActivity.this, mo > 20
                                ? "\u26A1 Boost : " + mo + " Mo libérés" + fin
                                : "\u26A1 Mémoire déjà au top" + fin);
                    }
                });
            }
        }).start();
    }

    private void ouvrirParametres() {
        startActivity(new Intent(this, ReglagesActivity.class).putExtra("mode", "parametres"));
        overridePendingTransition(android.R.anim.fade_in, android.R.anim.fade_out);
    }

    private BoutonZeus bouton(final boolean principal) {
        final BoutonZeus b = new BoutonZeus(this);
        b.setPadding(dp(26), 0, dp(28), 0);
        b.setMinimumWidth(dp(150));
        b.setFocusable(true);
        b.setClickable(true);
        b.setRayon(dp(24));
        final GradientDrawable fond = principal
                ? new GradientDrawable(GradientDrawable.Orientation.LEFT_RIGHT, new int[]{acc, accFonce})
                : new GradientDrawable(GradientDrawable.Orientation.TOP_BOTTOM,
                new int[]{Theme.alpha(acc, 0x33), Theme.alpha(accFonce, 0x22)});
        fond.setCornerRadius(dp(24));
        final int bordRepos = principal ? Color.TRANSPARENT : Theme.alpha(accClair, 0x55);
        fond.setStroke(dp(principal ? 2 : 1), bordRepos);
        b.setBackground(fond);
        if (principal && profil == Theme.COMPLET) b.setBrillance(true);
        b.setOnFocusChangeListener(new View.OnFocusChangeListener() {
            @Override
            public void onFocusChange(View v, boolean f) {
                v.animate().scaleX(f ? 1.08f : 1f).scaleY(f ? 1.08f : 1f)
                        .setDuration(profil == Theme.ECO ? 0 : 140)
                        .setInterpolator(new OvershootInterpolator(2f)).start();
                fond.setStroke(dp(2), f ? 0xFFFFFFFF : bordRepos);
                if (!principal) fond.setColors(f ? new int[]{acc, accFonce}
                        : new int[]{Theme.alpha(acc, 0x33), Theme.alpha(accFonce, 0x22)});
                if (profil == Theme.COMPLET) {
                    v.setElevation(f ? dp(16) : 0);
                    if (Build.VERSION.SDK_INT >= 28) v.setOutlineSpotShadowColor(acc);
                }
            }
        });
        return b;
    }

    private View heros() {
        LinearLayout h = new LinearLayout(this);
        h.setOrientation(LinearLayout.VERTICAL);
        h.setGravity(Gravity.CENTER_HORIZONTAL);
        h.setClipChildren(false);

        orbe = new OrbeView(this);
        orbe.setCouleurs(acc, accClair);
        orbe.setEclairs(profil != Theme.ECO);
        h.addView(orbe, new LinearLayout.LayoutParams(dp(112), dp(112)));

        salutation = texte("", 26, Color.WHITE, true);
        salutation.setGravity(Gravity.CENTER);
        h.addView(salutation);

        sousTitre = texte("", 14, accClair, false);
        sousTitre.setGravity(Gravity.CENTER);
        sousTitre.setPadding(0, dp(2), 0, dp(10));
        h.addView(sousTitre);

        LinearLayout boutons = new LinearLayout(this);
        boutons.setGravity(Gravity.CENTER);
        boutons.setClipChildren(false);
        boutons.setClipToPadding(false);
        boutons.setPadding(dp(20), dp(6), dp(20), dp(6));

        boutonReprendre = bouton(true);
        boutonReprendre.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                App a = parPkg.get(pkgReprendre());
                if (a != null) lancer(a);
            }
        });
        boutons.addView(boutonReprendre, new LinearLayout.LayoutParams(-2, dp(48)));

        boutonTele = bouton(false);
        boutonTele.setText("Télé");
        boutonTele.setIcone(R.drawable.ic_tv);
        boutonTele.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                for (App s : sources) {
                    if (s.tuner) {
                        lancer(s);
                        return;
                    }
                }
            }
        });
        LinearLayout.LayoutParams lpTele = new LinearLayout.LayoutParams(-2, dp(48));
        lpTele.setMargins(dp(14), 0, 0, 0);
        boutons.addView(boutonTele, lpTele);
        h.addView(boutons);

        if (profil == Theme.ECO) return h;
        // Apparition apres l'intro
        long delai = introEnCours ? 1250 : 100;
        orbe.setAlpha(0f);
        orbe.setScaleX(0.6f);
        orbe.setScaleY(0.6f);
        orbe.animate().alpha(1f).scaleX(1f).scaleY(1f).setStartDelay(delai).setDuration(500)
                .setInterpolator(new OvershootInterpolator(1.6f)).start();
        View[] suite = {salutation, sousTitre, boutons};
        for (int i = 0; i < suite.length; i++) {
            suite[i].setAlpha(0f);
            suite[i].setTranslationY(dp(16));
            suite[i].animate().alpha(1f).translationY(0).setStartDelay(delai + 120 + i * 90L)
                    .setDuration(420).setInterpolator(new DecelerateInterpolator()).start();
        }
        return h;
    }

    private void majSalutation() {
        Calendar cal = Calendar.getInstance();
        int hh = cal.get(Calendar.HOUR_OF_DAY);
        int jour = cal.get(Calendar.DAY_OF_WEEK);
        int mois = cal.get(Calendar.MONTH) + 1;
        int date = cal.get(Calendar.DAY_OF_MONTH);
        boolean weekend = jour == Calendar.SATURDAY || jour == Calendar.SUNDAY;
        String s = hh < 6 ? "Bonsoir" : hh < 12 ? "Bonjour" : hh < 18 ? "Bon après-midi" : "Bonsoir";

        // Petit repertoire de phrases : on garde toutes celles qui collent au moment, puis on en tire une
        List<String> p = new ArrayList<>();
        if (hh < 6) {
            p.add("Encore un épisode, ou au lit ?");
            p.add("Les meilleures séries se regardent tard \uD83C\uDF19");
            p.add("Promis, c'est le dernier épisode ?");
        } else if (hh < 9) {
            p.add("Un café et c'est parti \u2615");
            p.add("Debout de bonne heure, respect.");
            p.add("Les infos ou un dessin animé ?");
        } else if (hh < 12) {
            p.add("Un café et une série ?");
            p.add("Belle matinée pour se poser.");
        } else if (hh < 14) {
            p.add("Bon appétit ! On lance quoi pendant le repas ?");
            p.add("Pause déj', pause série.");
        } else if (hh < 18) {
            p.add("Qu'est-ce qu'on lance ?");
            p.add("Un film pour l'après-midi ?");
        } else if (hh < 21) {
            p.add("Qu'est-ce qu'on regarde ce soir ?");
            p.add("Installe-toi, Zeus s'occupe du reste.");
            p.add("Soirée film, soirée série ?");
        } else {
            p.add("Qu'est-ce qu'on regarde ce soir ?");
            p.add("Un dernier film avant de dormir ?");
            p.add("Plaid, canapé, télé \uD83D\uDECB\uFE0F");
        }
        if (hh >= 6) {
            if (jour == Calendar.MONDAY) p.add("Courage pour la semaine \uD83D\uDCAA");
            if (jour == Calendar.FRIDAY && hh >= 17) p.add("C'est vendredi soir, tu l'as mérité \uD83C\uDF89");
            if (jour == Calendar.SATURDAY) p.add("Samedi : zéro réveil, que des épisodes.");
            if (jour == Calendar.SUNDAY) p.add(hh < 12 ? "Dimanche matin, grasse mat' et télé." : "Dimanche tranquille, on se fait un film ?");
            if (weekend && hh >= 12 && hh < 18) p.add("Le week-end, c'est fait pour ça.");
        }
        // Fetes et saisons
        if (mois == 12 && date >= 18 && date <= 23) p.add("Bientôt Noël \uD83C\uDF84 Un film de Noël ?");
        if (mois == 12 && (date == 24 || date == 25)) { s = "Joyeux Noël"; p.clear(); p.add("Bonnes fêtes \uD83C\uDF84 Profite bien !"); }
        if (mois == 12 && date == 31) p.add("Dernier soir de l'année \uD83E\uDD42");
        if (mois == 1 && date == 1) { s = "Bonne année"; p.clear(); p.add("Zeus te souhaite une super année \u26A1"); }
        if (mois == 10 && date == 31) p.add("Soirée Halloween : on se fait peur ? \uD83C\uDF83");
        if (mois == 7 || mois == 8) p.add("C'est l'été \u2600\uFE0F Un film au frais ?");

        // Ce que la personne regardait
        String der = prefs.getString("derniere", null);
        App a = der != null ? parPkg.get(der) : null;
        if (a != null) {
            String n = a.nom.toLowerCase(Locale.ROOT);
            if (n.contains("netflix") || n.contains("prime") || n.contains("disney") || n.contains("canal")
                    || n.contains("max") || n.contains("paramount")) {
                p.add("On reprend ta série sur " + a.nom + " ?");
                p.add("La suite t'attend sur " + a.nom + ".");
            } else if (n.contains("youtube")) {
                p.add("Encore quelques vidéos sur YouTube ?");
            } else if (n.contains("spotify") || n.contains("deezer") || n.contains("music")) {
                p.add("Un peu de musique ? " + a.nom + " est prêt.");
            } else {
                p.add("On retourne sur " + a.nom + " ?");
            }
        }
        String phrase = p.get(new java.util.Random(cal.get(Calendar.DAY_OF_YEAR) * 24L + hh).nextInt(p.size()));
        if (!prefs.getBoolean("bienvenue_vue", false)) {
            phrase = "Bienvenue sur Zeus TV \u26A1  Ta télé respire enfin.";
            prefs.edit().putBoolean("bienvenue_vue", true).apply();
        }
        String prenom = prefs.getString("prenom", "");
        salutation.setText(s + (prenom.isEmpty() ? "" : " " + prenom) + " \uD83D\uDC4B");
        sousTitre.setText(phrase);
    }

    private String pkgReprendre() {
        String der = prefs.getString("derniere", null);
        if (der != null && parPkg.containsKey(der)) return der;
        if (parPkg.containsKey("com.netflix.ninja")) return "com.netflix.ninja";
        if (parPkg.containsKey("com.google.android.youtube.tv")) return "com.google.android.youtube.tv";
        return null;
    }

    private void majBoutons() {
        String p = pkgReprendre();
        if (p == null) {
            boutonReprendre.setVisibility(View.GONE);
        } else {
            boolean der = p.equals(prefs.getString("derniere", null));
            boutonReprendre.setIcone(der ? R.drawable.ic_play : R.drawable.ic_eclair);
            boutonReprendre.setText((der ? "Reprendre " : "Ouvrir ") + parPkg.get(p).nom);
            boutonReprendre.setVisibility(View.VISIBLE);
        }
        boolean tuner = false;
        for (App s : sources) if (s.tuner) tuner = true;
        boutonTele.setVisibility(tuner ? View.VISIBLE : View.GONE);
    }

    // ================================================================ tuiles

    private View tuile(final App a, int largeurDp, int hauteurDp, boolean favori) {
        final TuileView f = new TuileView(this, acc, accClair, profil != Theme.ECO, dp(12), dp(2.5f));
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(dp(largeurDp), dp(hauteurDp));
        lp.setMargins(dp(7), dp(7), dp(7), dp(7));
        f.setLayoutParams(lp);
        f.setFocusable(true);
        f.setClickable(true);
        f.setTag((favori ? "f:" : "g:") + a.pkg);

        final GradientDrawable fond = new GradientDrawable();
        fond.setCornerRadius(dp(12));
        fond.setColor(Theme.CARTE);
        fond.setStroke(dp(1), Theme.BORD);
        f.setBackground(fond);
        f.setClipToOutline(true);

        if (a.banniere) {
            View image;
            if (a.rendu != null) {
                image = new ImageRemplie(this, a.rendu);
            } else {
                ImageView iv = new ImageView(this);
                iv.setImageDrawable(a.image);
                iv.setScaleType(ImageView.ScaleType.FIT_XY);
                image = iv;
            }
            FrameLayout.LayoutParams ip = new FrameLayout.LayoutParams(-1, -1);
            ip.setMargins(dp(2), dp(2), dp(2), dp(2));
            f.addView(image, ip);
            final TextView legende = texte(a.nom, 12, Color.WHITE, true);
            legende.setSingleLine(true);
            legende.setEllipsize(TextUtils.TruncateAt.END);
            legende.setPadding(dp(10), dp(14), dp(10), dp(5));
            legende.setBackground(new GradientDrawable(GradientDrawable.Orientation.BOTTOM_TOP,
                    new int[]{0xE6000000, 0x00000000}));
            legende.setAlpha(0f);
            f.addView(legende, new FrameLayout.LayoutParams(-1, -2, Gravity.BOTTOM));
            f.setTag(R.id.legende, legende);
        } else {
            LinearLayout contenu = new LinearLayout(this);
            contenu.setOrientation(LinearLayout.VERTICAL);
            contenu.setGravity(Gravity.CENTER);
            FrameLayout boite = new FrameLayout(this);
            GradientDrawable fondIcone = new GradientDrawable();
            fondIcone.setCornerRadius(dp(9));
            fondIcone.setColor(Theme.alpha(acc, 0x26));
            boite.setBackground(fondIcone);
            int taille = Math.min(hauteurDp - 40, 46);
            View image;
            if (a.rendu != null) {
                image = new ImageRemplie(this, a.rendu);
            } else {
                ImageView iv = new ImageView(this);
                iv.setImageDrawable(a.image);
                iv.setScaleType(ImageView.ScaleType.FIT_CENTER);
                image = iv;
            }
            boite.setPadding(dp(7), dp(7), dp(7), dp(7));
            boite.addView(image, new FrameLayout.LayoutParams(-1, -1));
            contenu.addView(boite, new LinearLayout.LayoutParams(dp(taille), dp(taille)));
            TextView nom = texte(a.nom, 12, Color.WHITE, true);
            nom.setSingleLine(true);
            nom.setEllipsize(TextUtils.TruncateAt.END);
            nom.setGravity(Gravity.CENTER);
            nom.setPadding(dp(6), dp(6), dp(6), 0);
            contenu.addView(nom, new LinearLayout.LayoutParams(-1, -2));
            f.addView(contenu, new FrameLayout.LayoutParams(-1, -1));
        }

        if (a.etat != 0) {
            View p = new View(this);
            GradientDrawable rond = new GradientDrawable();
            rond.setShape(GradientDrawable.OVAL);
            rond.setColor(a.etat == 1 ? Theme.VERT : Theme.GRIS);
            p.setBackground(rond);
            FrameLayout.LayoutParams pp = new FrameLayout.LayoutParams(dp(8), dp(8), Gravity.TOP | Gravity.END);
            pp.setMargins(0, dp(9), dp(9), 0);
            f.addView(p, pp);
            if (a.etat == 2) f.setAlpha(0.55f);
        }

        final float alphaRepos = f.getAlpha();
        f.setOnFocusChangeListener(new View.OnFocusChangeListener() {
            @Override
            public void onFocusChange(View v, boolean focus) {
                v.animate().scaleX(focus ? 1.1f : 1f).scaleY(focus ? 1.1f : 1f)
                        .alpha(focus ? 1f : alphaRepos)
                        .setDuration(profil == Theme.ECO ? 0 : 160)
                        .setInterpolator(focus ? new OvershootInterpolator(1.8f) : new DecelerateInterpolator())
                        .start();
                Object lg = v.getTag(R.id.legende);
                if (lg instanceof View) {
                    ((View) lg).animate().alpha(focus ? 1f : 0f)
                            .setDuration(profil == Theme.ECO ? 0 : 200).start();
                }
                fond.setColor(focus ? Theme.CARTE_FOCUS : Theme.CARTE);
                fond.setStroke(dp(1), focus ? Color.TRANSPARENT : Theme.BORD);
                if (profil == Theme.COMPLET) {
                    v.setElevation(focus ? dp(16) : 0);
                    if (Build.VERSION.SDK_INT >= 28) {
                        v.setOutlineSpotShadowColor(acc);
                        v.setOutlineAmbientShadowColor(acc);
                    }
                }
            }
        });
        f.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(final View v) {
                if (PKG_ZEUS.equals(a.pkg)) {
                    startActivity(new Intent(MainActivity.this, ReglagesActivity.class));
                    overridePendingTransition(android.R.anim.fade_in, android.R.anim.fade_out);
                } else if (PKG_REGLAGES.equals(a.pkg)) {
                    ouvrirParametres();
                } else if (PKG_PLUS.equals(a.pkg)) {
                    plusDApplis();
                } else {
                    lancer(a);
                }
            }
        });
        if (!a.pkg.startsWith("source:")) {
            f.setOnLongClickListener(new View.OnLongClickListener() {
                @Override
                public boolean onLongClick(View v) {
                    menu(a);
                    return true;
                }
            });
        }
        return f;
    }

    /** Tuile Tele / HDMI : grande icone, nom de l'appareil, etat du branchement. */
    private View tuileSource(final App a) {
        final TuileView f = new TuileView(this, acc, accClair, profil != Theme.ECO, dp(14), dp(2.5f));
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(dp(170), dp(96));
        lp.setMargins(dp(7), dp(7), dp(7), dp(7));
        f.setLayoutParams(lp);
        f.setFocusable(true);
        f.setClickable(true);
        f.setTag("s:" + a.pkg);
        final boolean inconnu = !a.tuner && a.etat == 0;
        boolean branche = a.tuner || a.etat == 1 || inconnu;
        final GradientDrawable fond = new GradientDrawable(GradientDrawable.Orientation.TL_BR,
                new int[]{branche ? Theme.alpha(accFonce, 0x66) : 0xFF1A1824, Theme.CARTE});
        fond.setCornerRadius(dp(14));
        fond.setStroke(dp(1), Theme.BORD);
        f.setBackground(fond);
        f.setClipToOutline(true);

        LinearLayout h = new LinearLayout(this);
        h.setGravity(Gravity.CENTER_VERTICAL);
        h.setPadding(dp(14), 0, dp(12), 0);
        FrameLayout boite = new FrameLayout(this);
        GradientDrawable fi = new GradientDrawable(GradientDrawable.Orientation.TL_BR,
                new int[]{branche ? acc : 0xFF3F3A52, branche ? accFonce : 0xFF2A2638});
        fi.setCornerRadius(dp(12));
        boite.setBackground(fi);
        boite.setPadding(dp(10), dp(10), dp(10), dp(10));
        ImageView iv = new ImageView(this);
        iv.setImageDrawable(a.image);
        boite.addView(iv, new FrameLayout.LayoutParams(-1, -1));
        h.addView(boite, new LinearLayout.LayoutParams(dp(48), dp(48)));

        LinearLayout textes = new LinearLayout(this);
        textes.setOrientation(LinearLayout.VERTICAL);
        textes.setPadding(dp(12), 0, 0, 0);
        TextView nom = texte(a.nom, 15, Color.WHITE, true);
        nom.setSingleLine(true);
        nom.setEllipsize(TextUtils.TruncateAt.END);
        textes.addView(nom);
        LinearLayout etat = new LinearLayout(this);
        etat.setGravity(Gravity.CENTER_VERTICAL);
        View point = new View(this);
        GradientDrawable rond = new GradientDrawable();
        rond.setShape(GradientDrawable.OVAL);
        rond.setColor(branche ? Theme.VERT : Theme.GRIS);
        point.setBackground(rond);
        LinearLayout.LayoutParams pp = new LinearLayout.LayoutParams(dp(7), dp(7));
        pp.setMargins(0, dp(1), dp(6), 0);
        if (!inconnu) etat.addView(point, pp);
        etat.addView(texte(a.tuner ? "Chaînes TV" : inconnu ? "Entrée vidéo"
                        : a.etat == 1 ? "Branché" : "Rien de branché",
                12, branche ? accClair : Theme.TEXTE_DOUX, false));
        textes.addView(etat);
        h.addView(textes, new LinearLayout.LayoutParams(0, -2, 1f));
        f.addView(h, new FrameLayout.LayoutParams(-1, -1));
        if (!branche) f.setAlpha(0.7f);

        final float alphaRepos = f.getAlpha();
        f.setOnFocusChangeListener(new View.OnFocusChangeListener() {
            @Override
            public void onFocusChange(View v, boolean focus) {
                v.animate().scaleX(focus ? 1.08f : 1f).scaleY(focus ? 1.08f : 1f).alpha(focus ? 1f : alphaRepos)
                        .setDuration(profil == Theme.ECO ? 0 : 160)
                        .setInterpolator(focus ? new OvershootInterpolator(1.8f) : new DecelerateInterpolator())
                        .start();
                fond.setStroke(dp(1), focus ? Color.TRANSPARENT : Theme.BORD);
                if (profil == Theme.COMPLET) v.setElevation(focus ? dp(14) : 0);
            }
        });
        f.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                lancer(a);
            }
        });
        return f;
    }

    private void plusDApplis() {
        final List<App> liste = new ArrayList<>(autres);
        String[] noms = new String[liste.size()];
        for (int i = 0; i < liste.size(); i++) noms[i] = liste.get(i).nom;
        ZeusDialogue.liste(this, "Plus d'applis", noms, new ZeusDialogue.Choix() {
            @Override
            public void choisi(int index) {
                lancer(liste.get(index));
            }
        });
    }

    private void apparition(View v, int index) {
        if (!premierAffichage || profil == Theme.ECO) return;
        final float alphaFinal = v.getAlpha();
        v.setAlpha(0f);
        v.setTranslationY(dp(22));
        v.setScaleX(0.94f);
        v.setScaleY(0.94f);
        long debut = introEnCours ? 1350 : 60;
        v.animate().alpha(alphaFinal).translationY(0).scaleX(1f).scaleY(1f)
                .setStartDelay(debut + Math.min(index, 18) * 35L)
                .setDuration(380).setInterpolator(new DecelerateInterpolator()).start();
    }

    // ================================================================ TV & HDMI

    private void afficherSources() {
        sources.clear();
        if (tvm != null && prefs.getBoolean("sources", true)) {
            List<TvInputInfo> liste;
            try {
                liste = tvm.getTvInputList();
            } catch (Exception e) {
                liste = new ArrayList<>();
            }
            for (TvInputInfo info : liste) {
                App s = source(info);
                if (s != null) sources.add(s);
            }
        }
        int entrees = 0, branchees = 0;
        for (App src : sources) {
            if (src.tuner) continue;
            entrees++;
            if (src.etat == 1) branchees++;
        }
        if (entrees >= 2 && branchees == entrees) {
            // La tele repond "branche" pour toutes ses prises : elle ne sait pas, on n'affiche rien de faux.
            for (App src : sources) if (!src.tuner) src.etat = 0;
        }
        Collections.sort(sources, new Comparator<App>() {
            @Override
            public int compare(App x, App y) {
                if (x.tuner != y.tuner) return x.tuner ? -1 : 1;
                return x.nom.compareToIgnoreCase(y.nom);
            }
        });

        rangeeSources.removeAllViews();
        for (App s : sources) rangeeSources.addView(tuileSource(s));
        int vis = sources.isEmpty() ? View.GONE : View.VISIBLE;
        titreSources.setVisibility(vis);
        defilSources.setVisibility(vis);
        majBoutons();
    }

    // Applis "TV en direct" des fabricants (les noms inconnus sont simplement ignores)
    private static final String[] APPLIS_TELE = {
            "com.mediatek.wwtv.tvcenter",      // TCL, Thomson, Philips, Sharp... (puce MediaTek)
            "com.tcl.tvweishi", "com.tcl.tv", "com.tcl.livetv",
            "com.sony.dtv.tvx",                // Sony
            "org.droidtv.playtv",              // Philips
            "com.xiaomi.mitv.tvplayer",        // Xiaomi
            "com.hisense.tv", "com.jamdeo.tv.livetv",
            "com.google.android.tv",           // Chaines en direct (Google)
    };

    private List<Intent> intentsTele() {
        List<Intent> liste = new ArrayList<>();
        PackageManager pm = getPackageManager();
        for (String p : APPLIS_TELE) {
            Intent i = pm.getLeanbackLaunchIntentForPackage(p);
            if (i == null) i = pm.getLaunchIntentForPackage(p);
            if (i != null) liste.add(i.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK));
        }
        // Sinon : une appli dont le nom ressemble a la TV en direct
        try {
            for (ResolveInfo ri : pm.queryIntentActivities(
                    new Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_LEANBACK_LAUNCHER), 0)) {
                String nom = String.valueOf(ri.loadLabel(pm)).toLowerCase();
                if (nom.matches(".*(live ?tv|tv en direct|t\u00e9l\u00e9|tele|cha\u00eenes|chaines|channels|tv center|watch tv).*")
                        || nom.equals("tv")) {
                    liste.add(new Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_LEANBACK_LAUNCHER)
                            .setComponent(new ComponentName(ri.activityInfo.packageName, ri.activityInfo.name))
                            .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK));
                }
            }
        } catch (Exception ignore) {
        }
        return liste;
    }

    private App source(TvInputInfo info) {
        try {
            if (info.getParentId() != null) return null;
            if (info.isHidden(this)) return null;
            int type = info.getType();
            boolean tuner = type == TvInputInfo.TYPE_TUNER;
            if (tuner) {
                int flags = info.getServiceInfo().applicationInfo.flags;
                if ((flags & ApplicationInfo.FLAG_SYSTEM) == 0) return null;
            } else if (!info.isPassthroughInput()) {
                return null;
            }

            App a = new App();
            a.pkg = "source:" + info.getId();
            a.tuner = tuner;
            CharSequence nom = null;
            if (Build.VERSION.SDK_INT >= 24) nom = info.loadCustomLabel(this);
            if (TextUtils.isEmpty(nom)) nom = info.loadLabel(this);
            a.nom = tuner ? "Télé" : (TextUtils.isEmpty(nom) ? "HDMI" : nom.toString());
            a.image = getResources().getDrawable(tuner ? R.drawable.ic_tv : R.drawable.ic_hdmi, getTheme());

            if (tuner) {
                List<Intent> tele = intentsTele();
                a.lancement = tele.isEmpty()
                        ? new Intent(Intent.ACTION_VIEW, TvContract.buildChannelsUriForInput(info.getId()))
                        : tele.remove(0);
                a.secours.addAll(tele);
                a.secours.add(new Intent(Intent.ACTION_VIEW, TvContract.buildChannelsUriForInput(info.getId()))
                        .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK));
            } else {
                int st = TvInputManager.INPUT_STATE_CONNECTED;
                try {
                    st = tvm.getInputState(info.getId());
                } catch (Exception ignore) {
                }
                a.etat = st == TvInputManager.INPUT_STATE_DISCONNECTED ? 2 : 1;
                a.lancement = new Intent(Intent.ACTION_VIEW,
                        TvContract.buildChannelUriForPassthroughInput(info.getId()));
            }
            a.lancement.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
            a.secours.add(new Intent(Intent.ACTION_VIEW, TvContract.Channels.CONTENT_URI)
                    .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK));
            Intent appFab = getPackageManager().getLeanbackLaunchIntentForPackage(
                    info.getServiceInfo().packageName);
            if (appFab != null) a.secours.add(appFab.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK));
            return a;
        } catch (Exception e) {
            return null;
        }
    }

    // ================================================================ applis

    private void charger(final String focusTag) {
        new Thread(new Runnable() {
            @Override
            public void run() {
                PackageManager pm = getPackageManager();
                Map<String, App> map = new LinkedHashMap<>();
                Set<String> favs = new HashSet<>(Arrays.asList(FAVORIS_DEFAUT));
                String fs = prefs.getString("favoris", null);
                if (fs != null) {
                    favs.clear();
                    favs.addAll(Arrays.asList(fs.split(",")));
                }
                ajouter(pm, map, Intent.CATEGORY_LEANBACK_LAUNCHER, true, favs);
                ajouter(pm, map, Intent.CATEGORY_LAUNCHER, false, favs);
                map.remove(getPackageName());
                final List<App> liste = new ArrayList<>(map.values());
                Collections.sort(liste, new Comparator<App>() {
                    @Override
                    public int compare(App x, App y) {
                        return x.nom.compareToIgnoreCase(y.nom);
                    }
                });
                ui.post(new Runnable() {
                    @Override
                    public void run() {
                        applis.clear();
                        applis.addAll(liste);
                        afficher(focusTag);
                    }
                });
            }
        }).start();
    }

    private void ajouter(PackageManager pm, Map<String, App> map, String categorie, boolean tv,
                         Set<String> favs) {
        List<ResolveInfo> res;
        try {
            res = pm.queryIntentActivities(new Intent(Intent.ACTION_MAIN).addCategory(categorie), 0);
        } catch (Exception e) {
            return;
        }
        for (ResolveInfo ri : res) {
            String pkg = ri.activityInfo.packageName;
            if (map.containsKey(pkg)) continue;
            App a = new App();
            a.pkg = pkg;
            a.nom = String.valueOf(ri.loadLabel(pm));
            a.tele = tv;
            a.systeme = (ri.activityInfo.applicationInfo.flags & ApplicationInfo.FLAG_SYSTEM) != 0;
            ComponentName cn = new ComponentName(pkg, ri.activityInfo.name);
            a.lancement = new Intent(Intent.ACTION_MAIN)
                    .addCategory(categorie)
                    .setComponent(cn)
                    .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK
                            | Intent.FLAG_ACTIVITY_RESET_TASK_IF_NEEDED);
            Drawable banniere = null;
            if (tv) {
                banniere = banniereHD(pm, ri.activityInfo);
                if (banniere == null) try {
                    banniere = pm.getActivityBanner(cn);
                } catch (Exception ignore) {
                }
                if (banniere == null) {
                    try {
                        banniere = ri.activityInfo.applicationInfo.loadBanner(pm);
                    } catch (Exception ignore) {
                    }
                }
            }
            if (banniere != null) {
                a.rendu = favs.contains(pkg) ? rendre(banniere, 184, 104) : rendre(banniere, 156, 88);
                if (a.rendu == null) a.image = banniere;
                a.banniere = true;
            } else {
                Drawable icone = ri.loadIcon(pm);
                a.rendu = rendre(icone, 40, 40);
                if (a.rendu == null) a.image = icone;
            }
            map.put(pkg, a);
        }
    }

    private App appSpeciale(String pkg, String nom, Drawable image, Intent intent) {
        App a = new App();
        a.pkg = pkg;
        a.nom = nom;
        a.image = image;
        a.lancement = intent;
        return a;
    }

    private void afficher(String focusTag) {
        parPkg.clear();
        for (App a : applis) parPkg.put(a.pkg, a);
        App reglages = appSpeciale(PKG_REGLAGES, "Paramètres",
                getResources().getDrawable(R.drawable.ic_reglages, getTheme()),
                new Intent(Settings.ACTION_SETTINGS).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK));
        App zeus = appSpeciale(PKG_ZEUS, "Réglages Zeus",
                getResources().getDrawable(R.drawable.zeus_logo, getTheme()), null);
        parPkg.put(reglages.pkg, reglages);
        majBoutons();

        rangeeFavoris.removeAllViews();
        int i = 0;
        for (String pkg : favoris()) {
            App a = parPkg.get(pkg);
            if (a == null) continue;
            View t = tuile(a, 184, 104, true);
            rangeeFavoris.addView(t);
            apparition(t, i++);
        }
        aideFavoris.setVisibility(rangeeFavoris.getChildCount() == 0 ? View.VISIBLE : View.GONE);

        grille.removeAllViews();
        Set<String> masquees = prefs.getStringSet("masquees", new HashSet<String>());
        List<App> tout = new ArrayList<>();
        autres.clear();
        for (App ap : applis) {
            if (masquees.contains(ap.pkg) || Arrays.asList(CACHEES_DEFAUT).contains(ap.pkg)) continue;
            if (ap.systeme && !ap.tele) autres.add(ap);     // outils du fabricant (pas faits pour la tele)
            else tout.add(ap);
        }
        tout.add(reglages);
        tout.add(zeus);
        if (!autres.isEmpty()) {
            tout.add(appSpeciale(PKG_PLUS, "Plus d'applis (" + autres.size() + ")",
                    getResources().getDrawable(R.drawable.ic_applis, getTheme()), null));
        }
        LinearLayout ligne = null;
        for (int j = 0; j < tout.size(); j++) {
            if (j % COLONNES == 0) {
                ligne = new LinearLayout(this);
                ligne.setClipChildren(false);
                ligne.setClipToPadding(false);
                grille.addView(ligne);
            }
            View t = tuile(tout.get(j), 156, 88, false);
            ligne.addView(t);
            apparition(t, i++);
        }

        View cible = null;
        if (focusTag != null) cible = grille.getRootView().findViewWithTag(focusTag);
        if (cible == null && premierAffichage) {
            if (rangeeFavoris.getChildCount() > 0) cible = rangeeFavoris.getChildAt(0);
            else if (boutonReprendre.getVisibility() == View.VISIBLE) cible = boutonReprendre;
            else if (grille.getChildCount() > 0) cible = ((ViewGroup) grille.getChildAt(0)).getChildAt(0);
        }
        if (cible != null) cible.requestFocus();
        premierAffichage = false;
    }

    private void lancer(final App a) {
        boolean appli = !a.pkg.startsWith("zeus.") && !a.pkg.startsWith("source:");
        if (appli && prefs.getBoolean("turbo", Theme.ramMo < 2600)) {
            // Lancement turbo : on rend la memoire des applis restees en fond, puis on ouvre
            new Thread(new Runnable() {
                @Override
                public void run() {
                    ReglagesActivity.liberer(getApplicationContext(), a.pkg);
                    ui.post(new Runnable() {
                        @Override
                        public void run() {
                            ouvrir(a);
                        }
                    });
                }
            }).start();
            return;
        }
        ouvrir(a);
    }

    private void ouvrir(App a) {
        List<Intent> essais = new ArrayList<>();
        if (a.lancement != null) essais.add(a.lancement);
        essais.addAll(a.secours);
        for (Intent i : essais) {
            try {
                startActivity(i);
                if (!a.pkg.startsWith("zeus.") && !a.pkg.startsWith("source:")) {
                    prefs.edit().putString("derniere", a.pkg).apply();
                }
                return;
            } catch (Exception ignore) {
            }
        }
        ZeusDialogue.bulle(this, "Impossible d'ouvrir " + a.nom);
    }

    // ================================================================ favoris

    private List<String> favoris() {
        String s = prefs.getString("favoris", null);
        if (s == null) {
            List<String> defaut = new ArrayList<>();
            for (String p : FAVORIS_DEFAUT) if (parPkg.containsKey(p)) defaut.add(p);
            if (!applis.isEmpty()) enregistrer(defaut);
            return defaut;
        }
        if (s.isEmpty()) return new ArrayList<>();
        return new ArrayList<>(Arrays.asList(s.split(",")));
    }

    private void enregistrer(List<String> liste) {
        prefs.edit().putString("favoris", TextUtils.join(",", liste)).apply();
    }

    private void menu(final App a) {
        final List<String> favs = favoris();
        final boolean estFavori = favs.contains(a.pkg);
        final List<String> choix = new ArrayList<>();
        if (estFavori) {
            choix.add("Retirer des favoris");
            choix.add("Déplacer vers la gauche");
            choix.add("Déplacer vers la droite");
        } else {
            choix.add("Épingler en favori");
        }
        if (!a.pkg.startsWith("zeus.")) {
            choix.add("Masquer de l'accueil");
            choix.add("Infos de l'appli");
        }

        ZeusDialogue.liste(this, a.nom, choix.toArray(new String[0]), i -> {
                    String c = choix.get(i);
                    int pos = favs.indexOf(a.pkg);
                    String focus = "f:" + a.pkg;
                    switch (c) {
                        case "Épingler en favori":
                            favs.add(a.pkg);
                            enregistrer(favs);
                            charger("f:" + a.pkg);
                            return;
                        case "Retirer des favoris":
                            favs.remove(a.pkg);
                            focus = "g:" + a.pkg;
                            break;
                        case "Déplacer vers la gauche":
                            if (pos > 0) Collections.swap(favs, pos, pos - 1);
                            break;
                        case "Déplacer vers la droite":
                            if (pos >= 0 && pos < favs.size() - 1) Collections.swap(favs, pos, pos + 1);
                            break;
                        case "Masquer de l'accueil":
                            Set<String> m = new HashSet<>(prefs.getStringSet("masquees", new HashSet<String>()));
                            m.add(a.pkg);
                            prefs.edit().putStringSet("masquees", m).apply();
                            favs.remove(a.pkg);
                            enregistrer(favs);
                            afficher(null);
                            ZeusDialogue.bulle(this, a.nom + " masquée (Réglages Zeus pour la retrouver)");
                            return;
                        default:
                            try {
                                startActivity(new Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS,
                                        Uri.parse("package:" + a.pkg))
                                        .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK));
                            } catch (Exception ignore) {
                            }
                            return;
                    }
                    enregistrer(favs);
                    afficher(focus);
                });
    }
}
