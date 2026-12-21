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
    private final Runnable cacher = new Runnable() {
        @Override
        public void run() {
            if (vue != null) {
                final View v = vue;
                v.animate().alpha(0f).setDuration(250).withEndAction(new Runnable() {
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
        jauge.part = muet ? 0f : v / (float) max;
        jauge.invalidate();
        // Meme chiffre que la tele : l'echelle de la tele si elle va jusqu'a 100, sinon en pourcentage
        chiffre.setText(muet ? "Muet" : String.valueOf(max >= 50 ? v : Math.round(v * 100f / max)));
        icone.setAlpha(muet ? 0.4f : 1f);
        ui.removeCallbacks(cacher);
        ui.postDelayed(cacher, 2600);
    }

    private void construire(SharedPreferences p, boolean vertical, boolean gauche) {
        int acc = Theme.accent(p), clair = Theme.clair(p), fonce = Theme.fonce(p);
        LinearLayout carte = new LinearLayout(c);
        carte.setOrientation(vertical ? LinearLayout.VERTICAL : LinearLayout.HORIZONTAL);
        carte.setGravity(Gravity.CENTER);
        carte.setPadding(dp(22), dp(18), dp(26), dp(18));
        GradientDrawable g = new GradientDrawable(GradientDrawable.Orientation.TL_BR,
                new int[]{0xFF1C1631, 0xFF0B0912});
        g.setCornerRadius(dp(26));
        g.setStroke(dp(2), Theme.alpha(acc, 0xAA));
        carte.setBackground(g);
        carte.setElevation(dp(18));

        icone = new ImageView(c);
        icone.setImageResource(R.drawable.ic_son);
        FrameLayout rond = new FrameLayout(c);
        GradientDrawable fr = new GradientDrawable(GradientDrawable.Orientation.TL_BR, new int[]{acc, fonce});
        fr.setShape(GradientDrawable.OVAL);
        rond.setBackground(fr);
        rond.setPadding(dp(11), dp(11), dp(11), dp(11));
        rond.addView(icone, new FrameLayout.LayoutParams(-1, -1));

        jauge = new Jauge(c, vertical, Theme.CYAN, acc, dp(11));
        chiffre = new TextView(c);
        chiffre.setTextColor(Color.WHITE);
        chiffre.setTextSize(TypedValue.COMPLEX_UNIT_SP, 34);
        chiffre.setTypeface(Typeface.create("sans-serif", Typeface.BOLD));
        chiffre.setGravity(Gravity.CENTER);

        TextView etiquette = new TextView(c);
        etiquette.setText("VOLUME");
        etiquette.setTextColor(clair);
        etiquette.setTextSize(TypedValue.COMPLEX_UNIT_SP, 11);
        etiquette.setLetterSpacing(0.25f);
        etiquette.setTypeface(Typeface.create("sans-serif", Typeface.BOLD));
        etiquette.setGravity(Gravity.CENTER);
        if (vertical) {
            carte.addView(etiquette, new LinearLayout.LayoutParams(-2, -2));
            carte.addView(chiffre, new LinearLayout.LayoutParams(dp(90), -2));
            LinearLayout.LayoutParams lj = new LinearLayout.LayoutParams(dp(22), dp(280));
            lj.setMargins(0, dp(12), 0, dp(14));
            carte.addView(jauge, lj);
            carte.addView(rond, new LinearLayout.LayoutParams(dp(54), dp(54)));
        } else {
            carte.addView(rond, new LinearLayout.LayoutParams(dp(54), dp(54)));
            LinearLayout.LayoutParams lj = new LinearLayout.LayoutParams(dp(460), dp(22));
            lj.setMargins(dp(20), 0, dp(18), 0);
            carte.addView(jauge, lj);
            LinearLayout bloc = new LinearLayout(c);
            bloc.setOrientation(LinearLayout.VERTICAL);
            bloc.setGravity(Gravity.CENTER);
            bloc.addView(etiquette);
            bloc.addView(chiffre);
            carte.addView(bloc, new LinearLayout.LayoutParams(dp(96), -2));
        }

        WindowManager.LayoutParams lp = new WindowManager.LayoutParams(
                WindowManager.LayoutParams.WRAP_CONTENT, WindowManager.LayoutParams.WRAP_CONTENT,
                WindowManager.LayoutParams.TYPE_ACCESSIBILITY_OVERLAY,
                WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE | WindowManager.LayoutParams.FLAG_NOT_TOUCHABLE
                        | WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN,
                PixelFormat.TRANSLUCENT);
        if (vertical) {
            lp.gravity = (gauche ? Gravity.START : Gravity.END) | Gravity.CENTER_VERTICAL;
            lp.x = dp(40);
        } else {
            lp.gravity = Gravity.BOTTOM | Gravity.CENTER_HORIZONTAL;
            lp.y = dp(60);
        }
        vue = carte;
        carte.setAlpha(0f);
        try {
            wm.addView(carte, lp);
            carte.animate().alpha(1f).setDuration(150).start();
        } catch (Exception e) {
            vue = null;
        }
    }

    /** Jauge arrondie avec degrade et lueur. */
    static final class Jauge extends View {
        float part;
        private final boolean vertical;
        private final int clair, acc;
        private final float rayon;
        private final Paint fond = new Paint(Paint.ANTI_ALIAS_FLAG);
        private final Paint plein = new Paint(Paint.ANTI_ALIAS_FLAG);
        private final RectF r = new RectF();

        Jauge(Context c, boolean vertical, int clair, int acc, float rayon) {
            super(c);
            this.vertical = vertical;
            this.clair = clair;
            this.acc = acc;
            this.rayon = rayon;
            fond.setColor(0x1AFFFFFF);
        }

        @Override
        protected void onDraw(Canvas cv) {
            float w = getWidth(), h = getHeight();
            r.set(0, 0, w, h);
            cv.drawRoundRect(r, rayon, rayon, fond);
            if (part <= 0f) return;
            if (vertical) {
                r.set(0, h - h * part, w, h);
                plein.setShader(new LinearGradient(0, h, 0, 0, acc, clair, Shader.TileMode.CLAMP));
            } else {
                r.set(0, 0, Math.max(h, w * part), h);
                plein.setShader(new LinearGradient(0, 0, w, 0, acc, clair, Shader.TileMode.CLAMP));
            }
            cv.drawRoundRect(r, rayon, rayon, plein);
        }
    }
}
