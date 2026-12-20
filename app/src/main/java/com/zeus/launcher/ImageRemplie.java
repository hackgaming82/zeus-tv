package com.zeus.launcher;

import android.content.Context;
import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.RectF;
import android.view.View;

/**
 * Dessine une image en remplissant exactement toute la vue, quelle que soit
 * la densite d'ecran de la tele (certaines teles TCL faussaient la taille).
 */
class ImageRemplie extends View {

    private final Bitmap image;
    private final Paint pinceau = new Paint(Paint.FILTER_BITMAP_FLAG | Paint.ANTI_ALIAS_FLAG);
    private final RectF cadre = new RectF();

    ImageRemplie(Context c, Bitmap image) {
        super(c);
        this.image = image;
    }

    @Override
    protected void onDraw(Canvas c) {
        if (image == null || image.isRecycled()) return;
        cadre.set(0, 0, getWidth(), getHeight());
        c.drawBitmap(image, null, cadre, pinceau);
    }
}
