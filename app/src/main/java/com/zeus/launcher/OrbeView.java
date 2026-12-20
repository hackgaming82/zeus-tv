package com.zeus.launcher;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.DashPathEffect;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.RadialGradient;
import android.graphics.RectF;
import android.graphics.Shader;
import android.graphics.drawable.Drawable;
import android.os.SystemClock;
import android.util.TypedValue;
import android.view.View;

import java.util.Random;

/**
 * Logo Zeus anime : halo qui respire, anneaux qui tournent, points en orbite,
 * logo qui flotte, et un eclair qui frappe le logo toutes les 7 secondes.
 * 30 images/s (20 sur les teles a 2 Go), arrete des que l'accueil n'est plus visible.
 */
public class OrbeView extends View {

    private static final int LAVANDE = 0xFFC4B5FD;

    private final Paint halo = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint anneauPointille = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint anneau = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint arcCyan = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint arcClair = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint point = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint eclairHalo = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint eclairCoeur = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Path eclair = new Path();
    private final RectF ovale = new RectF();
    private final Drawable logo;
    private int accent = 0xFF8B5CF6;
    private int clair = LAVANDE;
    private boolean enMarche;
    private boolean eclairs = true;
    private long delai = 33;
    private long debut = SystemClock.uptimeMillis();
    private int dernierEclair = -1;
    private long foudreJusqua = 0;
    private int graineFoudre = 1000;

    public OrbeView(Context c) {
        super(c);
        logo = c.getResources().getDrawable(R.drawable.zeus_logo, c.getTheme());

        anneauPointille.setStyle(Paint.Style.STROKE);
        anneauPointille.setStrokeWidth(dp(1));
        anneauPointille.setPathEffect(new DashPathEffect(new float[]{dp(2), dp(4)}, 0));

        anneau.setStyle(Paint.Style.STROKE);
        anneau.setStrokeWidth(dp(1.5f));

        arcCyan.setStyle(Paint.Style.STROKE);
        arcCyan.setStrokeWidth(dp(2.5f));
        arcCyan.setStrokeCap(Paint.Cap.ROUND);
        arcCyan.setColor(Theme.CYAN);

        arcClair.setStyle(Paint.Style.STROKE);
        arcClair.setStrokeWidth(dp(2));
        arcClair.setStrokeCap(Paint.Cap.ROUND);

        eclairHalo.setStyle(Paint.Style.STROKE);
        eclairHalo.setStrokeWidth(dp(5));
        eclairHalo.setStrokeCap(Paint.Cap.ROUND);
        eclairHalo.setStrokeJoin(Paint.Join.ROUND);
        eclairHalo.setColor(Theme.CYAN);

        eclairCoeur.setStyle(Paint.Style.STROKE);
        eclairCoeur.setStrokeWidth(dp(1.6f));
        eclairCoeur.setStrokeCap(Paint.Cap.ROUND);
        eclairCoeur.setStrokeJoin(Paint.Join.ROUND);
        eclairCoeur.setColor(0xFFFFFFFF);

        setCouleurs(accent, clair);
    }

    private float dp(float v) {
        return TypedValue.applyDimension(TypedValue.COMPLEX_UNIT_DIP, v,
                getResources().getDisplayMetrics());
    }

    public void setCouleurs(int accent, int clair) {
        this.accent = accent;
        this.clair = clair;
        anneauPointille.setColor(Theme.alpha(accent, 0x55));
        anneau.setColor(Theme.alpha(accent, 0x77));
        arcClair.setColor(clair);
        if (getWidth() > 0) onSizeChanged(getWidth(), getHeight(), 0, 0);
        invalidate();
    }

    public void setImagesParSeconde(int ips) {
        delai = 1000L / Math.max(1, ips);
    }

    public void setEclairs(boolean actif) {
        eclairs = actif;
    }

    public void demarrer() {
        if (!enMarche) {
            enMarche = true;
            invalidate();
        }
    }

    /** Fait frapper un eclair tout de suite (bouton Boost). */
    public void foudre() {
        graineFoudre++;
        dernierEclair = -1;
        foudreJusqua = SystemClock.uptimeMillis() + 450;
        invalidate();
    }

    public void arreter() {
        enMarche = false;
    }

    @Override
    protected void onSizeChanged(int w, int h, int ow, int oh) {
        float r = Math.min(w, h) / 2f;
        if (r <= 0) return;
        halo.setShader(new RadialGradient(w / 2f, h / 2f, r,
                new int[]{Theme.alpha(accent, 0x99), Theme.alpha(accent, 0x40), 0x00000000},
                new float[]{0f, 0.55f, 1f}, Shader.TileMode.CLAMP));
    }

    @Override
    protected void onDraw(Canvas c) {
        float t = enMarche ? (SystemClock.uptimeMillis() - debut) / 1000f : 0.8f;
        float cx = getWidth() / 2f, cy = getHeight() / 2f;
        float r = Math.min(getWidth(), getHeight()) / 2f;

        // Eclair : toutes les 7 s, pendant 0,25 s
        float phaseEclair = t % 7f;
        long maintenant = SystemClock.uptimeMillis();
        boolean forcee = maintenant < foudreJusqua;
        boolean frappe = (enMarche && eclairs && phaseEclair > 6.75f) || forcee;
        if (forcee) phaseEclair = 6.75f + 0.25f * (1f - (foudreJusqua - maintenant) / 450f);

        float respire = 0.75f + 0.25f * (float) Math.sin(t * 2 * Math.PI / 3f);
        if (frappe) respire = 1.25f;
        halo.setAlpha((int) Math.min(255, 255 * respire));
        c.drawCircle(cx, cy, r, halo);

        c.drawCircle(cx, cy, r * 0.92f, anneauPointille);
        c.drawCircle(cx, cy, r * 0.78f, anneau);

        float a1 = (t * 40f) % 360f;
        float a2 = (-t * 28f) % 360f;
        float rc = r * 0.85f;
        ovale.set(cx - rc, cy - rc, cx + rc, cy + rc);
        c.drawArc(ovale, a1, 75f, false, arcCyan);
        float rl = r * 0.70f;
        ovale.set(cx - rl, cy - rl, cx + rl, cy + rl);
        c.drawArc(ovale, a2, 110f, false, arcClair);

        dessinerPoint(c, cx, cy, r * 0.92f, t * 55f, dp(3), Theme.CYAN);
        dessinerPoint(c, cx, cy, r * 0.99f, -t * 35f + 140f, dp(4), clair);
        dessinerPoint(c, cx, cy, r * 0.78f, t * 25f + 250f, dp(2), 0xFFFFFFFF);

        if (frappe) {
            int numero = forcee ? graineFoudre : (int) (t / 7f);
            if (numero != dernierEclair) {
                dernierEclair = numero;
                construireEclair(numero, cx, cy, r);
            }
            float vie = (phaseEclair - 6.75f) / 0.25f;     // 0 -> 1
            int a = (int) (255 * (1f - vie));
            eclairHalo.setAlpha((int) (a * 0.85f));
            eclairCoeur.setAlpha(a);
            c.drawPath(eclair, eclairHalo);
            c.drawPath(eclair, eclairCoeur);
        }

        float flotte = dp(3) * (float) Math.sin(t * 2 * Math.PI / 4f);
        float sursaut = frappe ? dp(1.5f) : 0f;
        int taille = (int) (r * 1.25f + sursaut * 2);
        int x = (int) (cx - taille / 2f);
        int y = (int) (cy - taille / 2f + flotte);
        logo.setBounds(x, y, x + taille, y + taille);
        logo.draw(c);

        if (enMarche || forcee) postInvalidateDelayed(delai);
    }

    /** Eclair en zigzag, de l'anneau exterieur vers le logo. */
    private void construireEclair(int graine, float cx, float cy, float r) {
        Random alea = new Random(graine * 7919L);
        double angle = alea.nextDouble() * Math.PI * 2;
        float x0 = cx + (float) (r * 0.98f * Math.cos(angle));
        float y0 = cy + (float) (r * 0.98f * Math.sin(angle));
        float x1 = cx + (float) (r * 0.35f * Math.cos(angle));
        float y1 = cy + (float) (r * 0.35f * Math.sin(angle));
        eclair.reset();
        eclair.moveTo(x0, y0);
        int segments = 6;
        for (int i = 1; i < segments; i++) {
            float f = i / (float) segments;
            float bx = x0 + (x1 - x0) * f;
            float by = y0 + (y1 - y0) * f;
            float decalage = (alea.nextFloat() - 0.5f) * r * 0.22f;
            eclair.lineTo(bx + (float) (-Math.sin(angle) * decalage),
                    by + (float) (Math.cos(angle) * decalage));
        }
        eclair.lineTo(x1, y1);
    }

    private void dessinerPoint(Canvas c, float cx, float cy, float rayon, float angleDeg,
                               float taille, int couleur) {
        double a = Math.toRadians(angleDeg);
        point.setColor(couleur);
        point.setAlpha(230);
        c.drawCircle(cx + (float) (rayon * Math.cos(a)), cy + (float) (rayon * Math.sin(a)),
                taille, point);
    }
}
