package com.zeus.launcher;

import android.animation.ValueAnimator;
import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Matrix;
import android.graphics.Paint;
import android.graphics.Rect;
import android.graphics.RectF;
import android.graphics.SweepGradient;
import android.view.animation.LinearInterpolator;
import android.widget.FrameLayout;

/**
 * Tuile avec un contour de lumiere qui tourne autour quand elle est selectionnee.
 * Seule la tuile selectionnee s'anime, et seulement quand l'accueil est a l'ecran.
 */
class TuileView extends FrameLayout {

    private final Paint bord = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final RectF cadre = new RectF();
    private final Matrix rotation = new Matrix();
    private final int accent;
    private final int clair;
    private final boolean animee;
    private final float rayon;
    private SweepGradient lumiere;
    private ValueAnimator anim;
    private float angle;

    TuileView(Context c, int accent, int clair, boolean animee, float rayonPx, float epaisseurPx) {
        super(c);
        this.accent = accent;
        this.clair = clair;
        this.animee = animee;
        this.rayon = rayonPx;
        setWillNotDraw(false);
        bord.setStyle(Paint.Style.STROKE);
        bord.setStrokeWidth(epaisseurPx);
    }

    @Override
    protected void onSizeChanged(int w, int h, int ow, int oh) {
        super.onSizeChanged(w, h, ow, oh);
        lumiere = new SweepGradient(w / 2f, h / 2f,
                new int[]{accent, Theme.CYAN, clair, 0xFFFFFFFF, accent}, null);
    }

    @Override
    protected void onFocusChanged(boolean focus, int direction, Rect precedent) {
        super.onFocusChanged(focus, direction, precedent);
        majAnimation();
        invalidate();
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
        if (animee && isFocused() && hasWindowFocus()) {
            if (anim == null) {
                anim = ValueAnimator.ofFloat(0f, 360f);
                anim.setDuration(2400);
                anim.setRepeatCount(ValueAnimator.INFINITE);
                anim.setInterpolator(new LinearInterpolator());
                anim.addUpdateListener(new ValueAnimator.AnimatorUpdateListener() {
                    @Override
                    public void onAnimationUpdate(ValueAnimator a) {
                        angle = (float) a.getAnimatedValue();
                        invalidate();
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
    }

    @Override
    protected void dispatchDraw(Canvas c) {
        super.dispatchDraw(c);
        if (!isFocused()) return;
        float m = bord.getStrokeWidth() / 2f;
        cadre.set(m, m, getWidth() - m, getHeight() - m);
        if (animee && lumiere != null) {
            rotation.setRotate(angle, getWidth() / 2f, getHeight() / 2f);
            lumiere.setLocalMatrix(rotation);
            bord.setShader(lumiere);
        } else {
            bord.setShader(null);
            bord.setColor(accent);
        }
        c.drawRoundRect(cadre, rayon, rayon, bord);
    }
}
