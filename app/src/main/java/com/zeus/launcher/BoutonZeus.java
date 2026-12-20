package com.zeus.launcher;

import android.animation.ValueAnimator;
import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.LinearGradient;
import android.graphics.Matrix;
import android.graphics.Paint;
import android.graphics.Shader;
import android.graphics.Typeface;
import android.util.TypedValue;
import android.view.Gravity;
import android.view.animation.LinearInterpolator;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.TextView;

/**
 * Bouton "pilule" Zeus : icone + texte centres ensemble, et un reflet de lumiere
 * qui passe toutes les quelques secondes (sur les teles qui ont assez de memoire).
 */
class BoutonZeus extends LinearLayout {

    private final ImageView icone;
    private final TextView texte;
    private final Paint reflet = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Matrix deplacement = new Matrix();
    private LinearGradient degrade;
    private ValueAnimator anim;
    private boolean brillance;
    private float position = -1f;
    private float rayon;

    BoutonZeus(Context c) {
        super(c);
        setOrientation(HORIZONTAL);
        setGravity(Gravity.CENTER);
        setWillNotDraw(false);
        icone = new ImageView(c);
        int ic = dp(20);
        LayoutParams li = new LayoutParams(ic, ic);
        li.setMargins(0, 0, dp(10), 0);
        addView(icone, li);
        icone.setVisibility(GONE);
        texte = new TextView(c);
        texte.setTextSize(TypedValue.COMPLEX_UNIT_SP, 16);
        texte.setTextColor(Color.WHITE);
        texte.setTypeface(Typeface.create("sans-serif", Typeface.BOLD));
        texte.setSingleLine(true);
        addView(texte);
    }

    private int dp(float v) {
        return (int) TypedValue.applyDimension(TypedValue.COMPLEX_UNIT_DIP, v,
                getResources().getDisplayMetrics());
    }

    void setText(CharSequence s) {
        texte.setText(s);
    }

    void setIcone(int res) {
        icone.setImageResource(res);
        icone.setVisibility(VISIBLE);
    }

    void setRayon(float r) {
        rayon = r;
    }

    void setBrillance(boolean actif) {
        brillance = actif;
        majAnimation();
    }

    @Override
    protected void onSizeChanged(int w, int h, int ow, int oh) {
        super.onSizeChanged(w, h, ow, oh);
        degrade = new LinearGradient(0, 0, w * 0.35f, 0,
                new int[]{0x00FFFFFF, 0x66FFFFFF, 0x00FFFFFF}, null, Shader.TileMode.CLAMP);
        reflet.setShader(degrade);
    }

    @Override
    public void onWindowFocusChanged(boolean fenetre) {
        super.onWindowFocusChanged(fenetre);
        majAnimation();
    }

    @Override
    protected void onDetachedFromWindow() {
        arreter();
        super.onDetachedFromWindow();
    }

    private void majAnimation() {
        if (brillance && hasWindowFocus() && isAttachedToWindow()) {
            if (anim == null) {
                anim = ValueAnimator.ofFloat(0f, 1f);
                anim.setDuration(4500);
                anim.setRepeatCount(ValueAnimator.INFINITE);
                anim.setInterpolator(new LinearInterpolator());
                anim.addUpdateListener(new ValueAnimator.AnimatorUpdateListener() {
                    @Override
                    public void onAnimationUpdate(ValueAnimator a) {
                        float f = a.getAnimatedFraction();
                        float nouvelle = f < 0.2f ? f / 0.2f : -1f;
                        if (nouvelle != position) {
                            position = nouvelle;
                            invalidate();
                        }
                    }
                });
                anim.start();
            }
        } else {
            arreter();
        }
    }

    private void arreter() {
        if (anim != null) {
            anim.cancel();
            anim = null;
        }
        position = -1f;
    }

    @Override
    protected void dispatchDraw(Canvas c) {
        super.dispatchDraw(c);
        if (position < 0 || degrade == null) return;
        float w = getWidth();
        deplacement.setTranslate(position * w * 1.35f - w * 0.35f, 0);
        degrade.setLocalMatrix(deplacement);
        c.drawRoundRect(0, 0, w, getHeight(), rayon, rayon, reflet);
    }
}
