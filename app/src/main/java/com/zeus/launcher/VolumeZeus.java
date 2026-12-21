package com.zeus.launcher;

import android.content.Context;
import android.content.SharedPreferences;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.LinearGradient;
import android.graphics.Paint;
import android.graphics.PixelFormat;
import android.graphics.RectF;
import android.graphics.Shader;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.media.AudioDeviceInfo;
import android.media.AudioManager;
import android.os.Build;
import android.os.Handler;
import android.os.Looper;
import android.util.TypedValue;
import android.view.Gravity;
import android.view.KeyEvent;
import android.view.View;
import android.view.WindowManager;
import android.widget.FrameLayout;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.TextView;

/**
 * Volume Zeus : remplace la petite barre du systeme par une grande barre lisible de loin.
 * Chaque appui sur la telecommande = exactement un cran (plus de "rien, puis d'un coup tres fort").
 * Affiche par le service d'accessibilite de Zeus (pas besoin d'autorisation en plus).
 */
final class VolumeZeus {

    private final Context c;
    private final AudioManager am;
    private final WindowManager wm;
    private final Handler ui = new Handler(Looper.getMainLooper());
    private View vue;
    private Jauge jauge;
    private TextView chiffre;
    private ImageView icone;
    private GradientDrawable fondRond;
    private int acc, fonce;
    private float decalage, decalageY;
    private final Runnable cacher = new Runnable() {
        @Override
        public void run() {
            if (vue != null) {
                final View v = vue;
                v.animate().alpha(0f).translationX(decalage).translationY(decalageY)
                        .setDuration(260).withEndAction(new Runnable() {
                    @Override
                    public void run() {
                        try {
                            wm.removeView(v);
                        } catch (Exception ignore) {
                        }
                    }
                }).start();
                vue = null;
            }
        }
    };

    VolumeZeus(Context c) {
        this.c = c;
        am = (AudioManager) c.getSystemService(Context.AUDIO_SERVICE);
        wm = (WindowManager) c.getSystemService(Context.WINDOW_SERVICE);
    }

    static boolean actif(SharedPreferences p) {
        return Build.VERSION.SDK_INT >= 23 && p.getBoolean("volume_zeus", true);
    }

    /** Barre de son externe (HDMI ARC) : c'est elle qui gere le volume, on ne touche a rien. */
    private boolean barreDeSon() {
        try {
            for (AudioDeviceInfo d : am.getDevices(AudioManager.GET_DEVICES_OUTPUTS)) {
                int t = d.getType();
                if (t == AudioDeviceInfo.TYPE_HDMI_ARC || t == 29 /* HDMI eARC */) return true;
            }
        } catch (Exception ignore) {
        }
        return false;
    }

    /** @return true si Zeus a gere la touche (le systeme ne la voit pas). */
    boolean touche(KeyEvent e) {
        int k = e.getKeyCode();
        if (k != KeyEvent.KEYCODE_VOLUME_UP && k != KeyEvent.KEYCODE_VOLUME_DOWN && k != KeyEvent.KEYCODE_VOLUME_MUTE) {
            return false;
        }
        if (barreDeSon()) return false;
        if (e.getAction() == KeyEvent.ACTION_DOWN) {
            if (k == KeyEvent.KEYCODE_VOLUME_MUTE && e.getRepeatCount() > 0) return true;
            final int sens = k == KeyEvent.KEYCODE_VOLUME_UP ? AudioManager.ADJUST_RAISE
                    : k == KeyEvent.KEYCODE_VOLUME_DOWN ? AudioManager.ADJUST_LOWER
                    : AudioManager.ADJUST_TOGGLE_MUTE;
            final int avant = am.getStreamVolume(AudioManager.STREAM_MUSIC);
            final boolean muetAvant = am.isStreamMute(AudioManager.STREAM_MUSIC);
            // Certaines teles (TCL...) changent deja le volume elles-memes avant Zeus :
            // on regarde d'abord, et on ne rajoute un cran que si rien n'a bouge (sinon ca saute 2 crans).
            ui.postDelayed(new Runnable() {
                @Override
                public void run() {
                    try {
                        boolean bouge = am.getStreamVolume(AudioManager.STREAM_MUSIC) != avant
                                || am.isStreamMute(AudioManager.STREAM_MUSIC) != muetAvant;
                        if (!bouge) am.adjustStreamVolume(AudioManager.STREAM_MUSIC, sens, 0);
                    } catch (Exception ignore) {
                    }
                    montrer();
                }
            }, 60);
        }
        return true;
    }

    private int dp(float v) {
        return (int) TypedValue.applyDimension(TypedValue.COMPLEX_UNIT_DIP, v, c.getResources().getDisplayMetrics());
    }

    private void montrer() {
        SharedPreferences p = c.getSharedPreferences("zeus", Context.MODE_PRIVATE);
        String style = p.getString("volume_style", "barre");
        boolean vertical = !"barre".equals(style);
        int max = Math.max(1, am.getStreamMaxVolume(AudioManager.STREAM_MUSIC));
        int v = am.getStreamVolume(AudioManager.STREAM_MUSIC);
        boolean muet = am.isStreamMute(AudioManager.STREAM_MUSIC) || v == 0;
        if (vue == null) construire(p, vertical, "gauche".equals(style));
        jauge.aller(muet ? 0f : v / (float) max);
        // Meme chiffre que la tele : l'echelle de la tele si elle va jusqu'a 100, sinon en pourcentage
        chiffre.setText(muet ? "Muet" : String.valueOf(max >= 50 ? v : Math.round(v * 100f / max)));
        chiffre.setTextSize(TypedValue.COMPLEX_UNIT_SP, muet ? 22 : 36);
        icone.setImageResource(muet ? R.drawable.ic_son_muet : R.drawable.ic_son);
        fondRond.setColors(muet ? new int[]{0xFFF43F5E, 0xFF9F1239} : new int[]{acc, fonce});
        chiffre.animate().cancel();
        chiffre.setScaleX(1.12f);
        chiffre.setScaleY(1.12f);
        chiffre.animate().scaleX(1f).scaleY(1f).setDuration(180).start();
        ui.removeCallbacks(cacher);
        ui.postDelayed(cacher, 2600);
    }

    private void construire(SharedPreferences p, boolean vertical, boolean gauche) {
        acc = Theme.accent(p);
        fonce = Theme.fonce(p);
        int clair = Theme.clair(p);

        // Carte : bordure en degrade (violet -> cyan) autour d'un fond tres sombre
        LinearLayout carte = new LinearLayout(c);
        carte.setOrientation(vertical ? LinearLayout.VERTICAL : LinearLayout.HORIZONTAL);
        carte.setGravity(Gravity.CENTER);
        carte.setPadding(dp(22), dp(20), dp(24), dp(20));
        GradientDrawable bord = new GradientDrawable(vertical ? GradientDrawable.Orientation.TOP_BOTTOM
                : GradientDrawable.Orientation.LEFT_RIGHT, new int[]{Theme.CYAN, acc, clair});
        bord.setCornerRadius(dp(28));
        GradientDrawable dedans = new GradientDrawable(GradientDrawable.Orientation.TL_BR,
                new int[]{0xFF1E1734, 0xFF0A0812});
        dedans.setCornerRadius(dp(26));
        android.graphics.drawable.LayerDrawable fond = new android.graphics.drawable.LayerDrawable(
                new android.graphics.drawable.Drawable[]{bord, dedans});
        fond.setLayerInset(1, dp(2), dp(2), dp(2), dp(2));
        carte.setBackground(fond);
        carte.setElevation(dp(20));

        // Rond de l'icone
        icone = new ImageView(c);
        icone.setImageResource(R.drawable.ic_son);
        FrameLayout rond = new FrameLayout(c);
        fondRond = new GradientDrawable(GradientDrawable.Orientation.TL_BR, new int[]{acc, fonce});
        fondRond.setShape(GradientDrawable.OVAL);
        fondRond.setStroke(dp(2), 0x40FFFFFF);
        rond.setBackground(fondRond);
        rond.setElevation(dp(8));
        rond.setPadding(dp(12), dp(12), dp(12), dp(12));
        rond.addView(icone, new FrameLayout.LayoutParams(-1, -1));

        jauge = new Jauge(c, vertical, Theme.CYAN, acc, clair);

        TextView etiquette = new TextView(c);
        etiquette.setText("\u26A1 VOLUME");
        etiquette.setTextColor(clair);
        etiquette.setTextSize(TypedValue.COMPLEX_UNIT_SP, 11);
        etiquette.setLetterSpacing(0.22f);
        etiquette.setTypeface(Typeface.create("sans-serif", Typeface.BOLD));
        etiquette.setGravity(Gravity.CENTER);

        chiffre = new TextView(c);
        chiffre.setTextColor(Color.WHITE);
        chiffre.setTextSize(TypedValue.COMPLEX_UNIT_SP, 36);
        chiffre.setTypeface(Typeface.create("sans-serif-black", Typeface.BOLD));
        chiffre.setGravity(Gravity.CENTER);
        chiffre.setShadowLayer(dp(10), 0, 0, Theme.alpha(acc, 0xDD));

        if (vertical) {
            carte.addView(etiquette, new LinearLayout.LayoutParams(-2, -2));
            carte.addView(chiffre, new LinearLayout.LayoutParams(dp(96), -2));
            LinearLayout.LayoutParams lj = new LinearLayout.LayoutParams(dp(44), dp(280));
            lj.setMargins(0, dp(8), 0, dp(12));
            carte.addView(jauge, lj);
            carte.addView(rond, new LinearLayout.LayoutParams(dp(56), dp(56)));
        } else {
            carte.addView(rond, new LinearLayout.LayoutParams(dp(56), dp(56)));
            LinearLayout.LayoutParams lj = new LinearLayout.LayoutParams(dp(460), dp(44));
            lj.setMargins(dp(16), 0, dp(14), 0);
            carte.addView(jauge, lj);
            LinearLayout bloc = new LinearLayout(c);
            bloc.setOrientation(LinearLayout.VERTICAL);
            bloc.setGravity(Gravity.CENTER);
            bloc.addView(etiquette);
            bloc.addView(chiffre);
            carte.addView(bloc, new LinearLayout.LayoutParams(dp(100), -2));
        }

        WindowManager.LayoutParams lp = new WindowManager.LayoutParams(
                WindowManager.LayoutParams.WRAP_CONTENT, WindowManager.LayoutParams.WRAP_CONTENT,
                WindowManager.LayoutParams.TYPE_ACCESSIBILITY_OVERLAY,
                WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE | WindowManager.LayoutParams.FLAG_NOT_TOUCHABLE
                        | WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN,
                PixelFormat.TRANSLUCENT);
        decalage = 0;
        decalageY = 0;
        if (vertical) {
            lp.gravity = (gauche ? Gravity.START : Gravity.END) | Gravity.CENTER_VERTICAL;
            lp.x = dp(40);
            decalage = gauche ? -dp(60) : dp(60);
        } else {
            lp.gravity = Gravity.BOTTOM | Gravity.CENTER_HORIZONTAL;
            lp.y = dp(60);
            decalageY = dp(50);
        }
        vue = carte;
        // Arrivee : glisse depuis le bord avec un petit rebond
        carte.setAlpha(0f);
        carte.setTranslationX(decalage);
        carte.setTranslationY(decalageY);
        try {
            wm.addView(carte, lp);
            carte.animate().alpha(1f).translationX(0).translationY(0).setDuration(260)
                    .setInterpolator(new android.view.animation.OvershootInterpolator(1.4f)).start();
        } catch (Exception e) {
            vue = null;
        }
    }

    /** Jauge : rail graduee, remplissage en degrade avec halo, pastille lumineuse au bout, mouvement fluide. */
    static final class Jauge extends View {
        private float part, affiche;
        private final boolean vertical;
        private final int cyan, acc, clair;
        private final Paint rail = new Paint(Paint.ANTI_ALIAS_FLAG);
        private final Paint graduation = new Paint(Paint.ANTI_ALIAS_FLAG);
        private final Paint plein = new Paint(Paint.ANTI_ALIAS_FLAG);
        private final Paint halo = new Paint(Paint.ANTI_ALIAS_FLAG);
        private final Paint bout = new Paint(Paint.ANTI_ALIAS_FLAG);
        private final RectF r = new RectF();
        private android.animation.ValueAnimator anim;

        Jauge(Context c, boolean vertical, int cyan, int acc, int clair) {
            super(c);
            this.vertical = vertical;
            this.cyan = cyan;
            this.acc = acc;
            this.clair = clair;
            setLayerType(LAYER_TYPE_SOFTWARE, null);   // pour le halo (petite vue : ne coute rien)
            rail.setColor(0x1FFFFFFF);
            graduation.setColor(0x33FFFFFF);
            bout.setColor(Color.WHITE);
        }

        void aller(float cible) {
            part = cible;
            if (anim != null) anim.cancel();
            anim = android.animation.ValueAnimator.ofFloat(affiche, cible);
            anim.setDuration(160);
            anim.addUpdateListener(new android.animation.ValueAnimator.AnimatorUpdateListener() {
                @Override
                public void onAnimationUpdate(android.animation.ValueAnimator a) {
                    affiche = (float) a.getAnimatedValue();
                    invalidate();
                }
            });
            anim.start();
        }

        @Override
        protected void onDraw(Canvas cv) {
            float w = getWidth(), h = getHeight();
            float e = vertical ? w * 0.36f : h * 0.36f;            // epaisseur du rail
            float m = (vertical ? w : h) / 2f;                      // milieu
            float marge = vertical ? w / 2f : h / 2f;               // place pour le halo
            float rayon = e / 2f;
            if (vertical) r.set(m - e / 2, marge, m + e / 2, h - marge);
            else r.set(marge, m - e / 2, w - marge, m + e / 2);
            cv.drawRoundRect(r, rayon, rayon, rail);

            // Graduations tous les 10 %
            for (int i = 1; i < 10; i++) {
                float t = i / 10f;
                if (vertical) {
                    float y = r.bottom - r.height() * t;
                    cv.drawCircle(m + e, y, e * 0.12f, graduation);
                } else {
                    float x = r.left + r.width() * t;
                    cv.drawCircle(x, m + e, e * 0.12f, graduation);
                }
            }
            if (affiche <= 0.005f) return;

            RectF f = new RectF(r);
            float bx, by;
            if (vertical) {
                f.top = r.bottom - Math.max(e, r.height() * affiche);
                plein.setShader(new LinearGradient(0, r.bottom, 0, r.top, acc, cyan, Shader.TileMode.CLAMP));
                bx = m;
                by = f.top + rayon;
            } else {
                f.right = r.left + Math.max(e, r.width() * affiche);
                plein.setShader(new LinearGradient(r.left, 0, r.right, 0, acc, cyan, Shader.TileMode.CLAMP));
                bx = f.right - rayon;
                by = m;
            }
            halo.setShader(plein.getShader());
            halo.setAlpha(150);
            halo.setShadowLayer(e * 0.9f, 0, 0, Theme.alpha(clair, 0xCC));
            cv.drawRoundRect(f, rayon, rayon, halo);
            cv.drawRoundRect(f, rayon, rayon, plein);
            // Pastille lumineuse au bout
            bout.setShadowLayer(e * 0.8f, 0, 0, cyan);
            cv.drawCircle(bx, by, e * 0.42f, bout);
        }
    }
}
