package com.zeus.launcher;

import android.content.SharedPreferences;
import android.graphics.Color;
import android.graphics.Typeface;
import android.graphics.drawable.Drawable;
import android.graphics.drawable.GradientDrawable;
import android.graphics.drawable.LayerDrawable;
import android.os.Handler;
import android.os.Looper;
import android.service.dreams.DreamService;
import android.util.TypedValue;
import android.view.Gravity;
import android.view.View;
import android.widget.FrameLayout;
import android.widget.LinearLayout;
import android.widget.TextClock;
import android.widget.TextView;

import java.util.Calendar;
import java.util.Random;

/**
 * Ecran de veille Zeus : orbe animee, heure en grand, date et prenom.
 * Le bloc se deplace doucement chaque minute pour ne jamais marquer l'ecran.
 */
public class ZeusVeille extends DreamService {

    private final Handler ui = new Handler(Looper.getMainLooper());
    private final Random alea = new Random();
    private OrbeView orbe;
    private LinearLayout bloc;
    private FrameLayout racine;
    private int profil;

    private final Runnable deplacer = new Runnable() {
        @Override
        public void run() {
            if (bloc != null && racine != null && racine.getWidth() > 0) {
                float maxX = Math.max(0, (racine.getWidth() - bloc.getWidth()) / 2f - dp(40));
                float maxY = Math.max(0, (racine.getHeight() - bloc.getHeight()) / 2f - dp(30));
                bloc.animate().translationX((alea.nextFloat() * 2 - 1) * maxX)
                        .translationY((alea.nextFloat() * 2 - 1) * maxY)
                        .setDuration(profil == Theme.ECO ? 0 : 2500).start();
            }
            ui.postDelayed(this, 60_000);
        }
    };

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
        t.setGravity(Gravity.CENTER);
        return t;
    }

    @Override
    public void onAttachedToWindow() {
        super.onAttachedToWindow();
        setInteractive(false);
        setFullscreen(true);

        SharedPreferences prefs = getSharedPreferences("zeus", MODE_PRIVATE);
        profil = Theme.profil(this, prefs);
        int acc = Theme.accent(prefs);
        int accClair = Theme.clair(prefs);

        racine = new FrameLayout(this);
        GradientDrawable base = new GradientDrawable();
        base.setColor(0xFF05040A);
        GradientDrawable halo = new GradientDrawable();
        halo.setGradientType(GradientDrawable.RADIAL_GRADIENT);
        halo.setColors(new int[]{Theme.alpha(acc, 0x22), 0x00000000});
        halo.setGradientRadius(dp(520));
        racine.setBackground(new LayerDrawable(new Drawable[]{base, halo}));

        bloc = new LinearLayout(this);
        bloc.setOrientation(LinearLayout.VERTICAL);
        bloc.setGravity(Gravity.CENTER_HORIZONTAL);

        orbe = new OrbeView(this);
        orbe.setCouleurs(acc, accClair);
        orbe.setEclairs(profil != Theme.ECO);
        orbe.setImagesParSeconde(20);
        bloc.addView(orbe, new LinearLayout.LayoutParams(dp(170), dp(170)));

        TextClock heure = new TextClock(this);
        heure.setFormat24Hour("HH:mm");
        heure.setFormat12Hour("HH:mm");
        heure.setTextSize(TypedValue.COMPLEX_UNIT_SP, 84);
        heure.setTextColor(Color.WHITE);
        heure.setTypeface(Typeface.create("sans-serif", Typeface.BOLD));
        heure.setGravity(Gravity.CENTER);
        heure.setLetterSpacing(0.04f);
        bloc.addView(heure);

        TextClock date = new TextClock(this);
        date.setFormat24Hour("EEEE d MMMM");
        date.setFormat12Hour("EEEE d MMMM");
        date.setTextSize(TypedValue.COMPLEX_UNIT_SP, 20);
        date.setTextColor(accClair);
        date.setGravity(Gravity.CENTER);
        bloc.addView(date);

        String prenom = prefs.getString("prenom", "");
        int hh = Calendar.getInstance().get(Calendar.HOUR_OF_DAY);
        String mot = hh < 6 || hh >= 22 ? "Bonne nuit" : hh < 12 ? "Bonjour" : hh < 18 ? "Bon après-midi" : "Bonsoir";
        TextView salut = texte(mot + (prenom.isEmpty() ? "" : " " + prenom), 16, Theme.TEXTE_DOUX, false);
        salut.setPadding(0, dp(18), 0, 0);
        bloc.addView(salut);

        TextView marque = texte("Z E U S   T V", 12, 0x668E86A8, true);
        marque.setPadding(0, dp(6), 0, 0);
        bloc.addView(marque);

        racine.addView(bloc, new FrameLayout.LayoutParams(-2, -2, Gravity.CENTER));
        setContentView(racine);
        // Image legerement assombrie : moins d'usure de l'ecran
        racine.setAlpha(0.92f);
    }

    @Override
    public void onDreamingStarted() {
        super.onDreamingStarted();
        if (profil != Theme.ECO) orbe.demarrer();
        bloc.setAlpha(0f);
        bloc.animate().alpha(1f).setDuration(1200).start();
        ui.postDelayed(deplacer, 60_000);
    }

    @Override
    public void onDreamingStopped() {
        ui.removeCallbacks(deplacer);
        if (orbe != null) orbe.arreter();
        super.onDreamingStopped();
    }

    @Override
    public void onDetachedFromWindow() {
        ui.removeCallbacks(deplacer);
        if (orbe != null) orbe.arreter();
        super.onDetachedFromWindow();
    }

    @SuppressWarnings("unused")
    private void inutilise(View v) {
    }
}
