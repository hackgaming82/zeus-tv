package com.zeus.launcher;

import android.animation.ValueAnimator;
import android.content.Context;
import android.graphics.Canvas;
import android.graphics.LinearGradient;
import android.graphics.Matrix;
import android.graphics.Paint;
import android.graphics.Shader;
import android.view.animation.LinearInterpolator;
import android.widget.TextView;

/** Bouton sur lequel un reflet de lumiere passe toutes les quelques secondes. */
class BoutonZeus extends TextView {

    private final Paint reflet = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Matrix deplacement = new Matrix();
    private LinearGradient degrade;
    private ValueAnimator anim;
    private boolean brillance;
    private float position = -1f;
    private float rayon;

    BoutonZeus(Context c) {
        super(c);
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
                // Cycle de 4,5 s : le reflet passe pendant les 20 premiers %.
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
    protected void onDraw(Canvas c) {
        super.onDraw(c);
        if (position < 0 || degrade == null) return;
        float w = getWidth();
        deplacement.setTranslate(position * w * 1.35f - w * 0.35f, 0);
        degrade.setLocalMatrix(deplacement);
        c.drawRoundRect(0, 0, w, getHeight(), rayon, rayon, reflet);
    }
}
