package com.zeus.launcher;

import android.app.Activity;
import android.app.Dialog;
import android.content.SharedPreferences;
import android.graphics.Color;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.util.TypedValue;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.view.animation.DecelerateInterpolator;
import android.view.animation.OvershootInterpolator;
import android.widget.FrameLayout;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;

/**
 * Fenetres Zeus (a la place des fenetres grises d'Android) :
 * messages, listes de choix, cases a cocher et saisie avec le clavier Zeus.
 */
final class ZeusDialogue {

    interface Choix {
        void choisi(int index);
    }

    interface Saisie {
        void valide(String texte);
    }

    interface Coches {
        void valide(boolean[] coches);
    }

    private final Activity a;
    private final int acc, accFonce, accClair;
    private final Dialog dialog;
    private final LinearLayout carte;

    private ZeusDialogue(Activity a, String titre, String message, int largeurDp) {
        this.a = a;
        SharedPreferences p = a.getSharedPreferences("zeus", Activity.MODE_PRIVATE);
        acc = Theme.accent(p);
        accFonce = Theme.fonce(p);
        accClair = Theme.clair(p);

        dialog = new Dialog(a, android.R.style.Theme_Translucent_NoTitleBar_Fullscreen);
        FrameLayout fond = new FrameLayout(a);
        fond.setBackgroundColor(0xD9050409);

        carte = new LinearLayout(a);
        carte.setOrientation(LinearLayout.VERTICAL);
        carte.setPadding(dp(32), dp(26), dp(32), dp(24));
        GradientDrawable g = new GradientDrawable(GradientDrawable.Orientation.TL_BR,
                new int[]{0xFF1E1830, 0xFF110F1A});
        g.setCornerRadius(dp(22));
        g.setStroke(dp(1), Theme.alpha(acc, 0x66));
        carte.setBackground(g);
        carte.setClipChildren(false);
        carte.setClipToPadding(false);
        carte.setElevation(dp(24));

        LinearLayout entete = new LinearLayout(a);
        entete.setGravity(Gravity.CENTER_VERTICAL);
        ImageView logo = new ImageView(a);
        logo.setImageResource(R.drawable.zeus_logo);
        entete.addView(logo, new LinearLayout.LayoutParams(dp(34), dp(34)));
        TextView t = texte(titre, 22, Color.WHITE, true);
        t.setPadding(dp(12), 0, 0, 0);
        entete.addView(t);
        carte.addView(entete);

        if (message != null) {
            TextView m = texte(message, 15, 0xFFB9B2CF, false);
            m.setPadding(0, dp(12), 0, 0);
            m.setLineSpacing(dp(3), 1f);
            carte.addView(m);
        }

        FrameLayout.LayoutParams lp = new FrameLayout.LayoutParams(dp(largeurDp), -2, Gravity.CENTER);
        fond.addView(carte, lp);
        dialog.setContentView(fond);

        carte.setAlpha(0f);
        carte.setScaleX(0.92f);
        carte.setScaleY(0.92f);
        carte.animate().alpha(1f).scaleX(1f).scaleY(1f).setDuration(260)
                .setInterpolator(new DecelerateInterpolator()).start();
    }

    // ------------------------------------------------------------ outils

    private int dp(float v) {
        return (int) TypedValue.applyDimension(TypedValue.COMPLEX_UNIT_DIP, v,
                a.getResources().getDisplayMetrics());
    }

    private TextView texte(String s, float sp, int couleur, boolean gras) {
        TextView t = new TextView(a);
        t.setText(s);
        t.setTextSize(TypedValue.COMPLEX_UNIT_SP, sp);
        t.setTextColor(couleur);
        t.setTypeface(Typeface.create("sans-serif", gras ? Typeface.BOLD : Typeface.NORMAL));
        return t;
    }

    /** Element focusable au style Zeus (bouton, ligne, touche). */
    private TextView element(String s, boolean principal, float sp) {
        final TextView b = texte(s, sp, Color.WHITE, true);
        b.setGravity(Gravity.CENTER);
        b.setFocusable(true);
        b.setClickable(true);
        final int[] repos = principal ? new int[]{accFonce, 0xFF2A1B5E} : new int[]{0xFF1B1728, 0xFF16131F};
        final int[] focus = new int[]{Theme.alpha(acc, 0xCC), accFonce};
        final GradientDrawable fond = new GradientDrawable(GradientDrawable.Orientation.LEFT_RIGHT, repos);
        fond.setCornerRadius(dp(12));
        fond.setStroke(dp(1), principal ? Theme.alpha(accClair, 0x66) : 0x1FFFFFFF);
        b.setBackground(fond);
        b.setOnFocusChangeListener(new View.OnFocusChangeListener() {
            @Override
            public void onFocusChange(View v, boolean f) {
                fond.setColors(f ? focus : repos);
                fond.setStroke(dp(f ? 2 : 1), f ? accClair : (principal ? Theme.alpha(accClair, 0x66) : 0x1FFFFFFF));
                v.animate().scaleX(f ? 1.04f : 1f).scaleY(f ? 1.04f : 1f).setDuration(110)
                        .setInterpolator(new OvershootInterpolator(2f)).start();
                v.setElevation(f ? dp(10) : 0);
            }
        });
        return b;
    }

    private LinearLayout rangeeBoutons(String[] boutons, final Choix choix) {
        LinearLayout r = new LinearLayout(a);
        r.setGravity(Gravity.END);
        r.setPadding(0, dp(22), 0, 0);
        r.setClipChildren(false);
        for (int i = boutons.length - 1; i >= 0; i--) {
            final int index = i;
            TextView b = element(boutons[i], i == 0, 15);
            b.setPadding(dp(22), dp(11), dp(22), dp(11));
            b.setOnClickListener(new View.OnClickListener() {
                @Override
                public void onClick(View v) {
                    dialog.dismiss();
                    if (choix != null) choix.choisi(index);
                }
            });
            LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(-2, -2);
            lp.setMargins(dp(12), 0, 0, 0);
            r.addView(b, lp);
        }
        return r;
    }

    // ------------------------------------------------------------ fenetres

    /** Message avec boutons ; le premier bouton est le bouton principal (a droite). */
    static void message(Activity a, String titre, String message, String[] boutons, Choix choix) {
        ZeusDialogue z = new ZeusDialogue(a, titre, message, 600);
        LinearLayout r = z.rangeeBoutons(boutons, choix);
        z.carte.addView(r);
        z.dialog.show();
        r.getChildAt(r.getChildCount() - 1).requestFocus();
    }

    /** Liste de choix (menu). */
    static void liste(Activity a, String titre, String[] elements, final Choix choix) {
        liste(a, titre, null, elements, choix);
    }

    static void liste(Activity a, String titre, String message, String[] elements, final Choix choix) {
        final ZeusDialogue z = new ZeusDialogue(a, titre, message, 560);
        LinearLayout l = new LinearLayout(a);
        l.setOrientation(LinearLayout.VERTICAL);
        l.setPadding(z.dp(14), z.dp(14), z.dp(14), z.dp(4));
        l.setClipChildren(false);
        for (int i = 0; i < elements.length; i++) {
            final int index = i;
            TextView e = z.element(elements[i], false, 16);
            e.setGravity(Gravity.CENTER_VERTICAL);
            e.setPadding(z.dp(20), z.dp(14), z.dp(20), z.dp(14));
            e.setOnClickListener(new View.OnClickListener() {
                @Override
                public void onClick(View v) {
                    z.dialog.dismiss();
                    choix.choisi(index);
                }
            });
            LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(-1, -2);
            lp.setMargins(0, z.dp(5), 0, z.dp(5));
            l.addView(e, lp);
        }
        ScrollView s = new ScrollView(a);
        s.setClipChildren(false);
        s.addView(l);
        z.carte.addView(s, new LinearLayout.LayoutParams(-1, -2));
        z.dialog.show();
        if (l.getChildCount() > 0) l.getChildAt(0).requestFocus();
    }

    /** Carte "Compte Google" : avatar, nom, adresse, etat, puis les actions avec icones. */
    static void compte(Activity a, String nom, String email, int[] icones, String[] titres, String[] sous,
                       final Choix choix) {
        final ZeusDialogue z = new ZeusDialogue(a, "Compte Google", null, 620);

        LinearLayout profil = new LinearLayout(a);
        profil.setGravity(Gravity.CENTER_VERTICAL);
        profil.setPadding(z.dp(18), z.dp(16), z.dp(18), z.dp(16));
        GradientDrawable fp = new GradientDrawable(GradientDrawable.Orientation.TL_BR,
                new int[]{Theme.alpha(z.acc, 0x3A), Theme.alpha(z.accFonce, 0x1A)});
        fp.setCornerRadius(z.dp(18));
        fp.setStroke(z.dp(1), Theme.alpha(z.accClair, 0x40));
        profil.setBackground(fp);

        // Avatar : couleur propre a chaque adresse, comme les initiales Google
        int[][] teintes = {{0xFF4F46E5, 0xFF7C3AED}, {0xFF0891B2, 0xFF2563EB}, {0xFFDB2777, 0xFF9333EA},
                {0xFF059669, 0xFF0891B2}, {0xFFEA580C, 0xFFDB2777}, {0xFF7C3AED, 0xFFC026D3}};
        int[] t = teintes[Math.abs(email.hashCode()) % teintes.length];
        FrameLayout avatar = new FrameLayout(a);
        GradientDrawable rond = new GradientDrawable(GradientDrawable.Orientation.TL_BR, t);
        rond.setShape(GradientDrawable.OVAL);
        rond.setStroke(z.dp(3), 0x33FFFFFF);
        avatar.setBackground(rond);
        avatar.setElevation(z.dp(8));
        TextView ini = z.texte(nom.isEmpty() ? "?" : nom.substring(0, 1).toUpperCase(), 32, Color.WHITE, true);
        ini.setGravity(Gravity.CENTER);
        avatar.addView(ini, new FrameLayout.LayoutParams(-1, -1));
        profil.addView(avatar, new LinearLayout.LayoutParams(z.dp(76), z.dp(76)));

        LinearLayout infos = new LinearLayout(a);
        infos.setOrientation(LinearLayout.VERTICAL);
        infos.setPadding(z.dp(18), 0, 0, 0);
        infos.addView(z.texte(nom, 22, Color.WHITE, true));
        TextView mail = z.texte(email, 14, 0xFFB9B2CF, false);
        mail.setPadding(0, z.dp(2), 0, z.dp(8));
        infos.addView(mail);
        TextView etat = z.texte("\u25CF  Connecté \u00B7 Play Store, YouTube, Assistant", 12, 0xFF6EE7B7, true);
        GradientDrawable fe = new GradientDrawable();
        fe.setCornerRadius(z.dp(12));
        fe.setColor(0x2210B981);
        fe.setStroke(z.dp(1), 0x4410B981);
        etat.setBackground(fe);
        etat.setPadding(z.dp(10), z.dp(4), z.dp(10), z.dp(4));
        infos.addView(etat, new LinearLayout.LayoutParams(-2, -2));
        profil.addView(infos, new LinearLayout.LayoutParams(0, -2, 1f));
        LinearLayout.LayoutParams lpp = new LinearLayout.LayoutParams(-1, -2);
        lpp.setMargins(0, z.dp(16), 0, z.dp(6));
        z.carte.addView(profil, lpp);

        LinearLayout l = new LinearLayout(a);
        l.setOrientation(LinearLayout.VERTICAL);
        l.setPadding(z.dp(14), z.dp(6), z.dp(14), z.dp(4));
        l.setClipChildren(false);
        l.setClipToPadding(false);
        for (int i = 0; i < titres.length; i++) {
            final int index = i;
            View e = z.ligneIcone(icones[i], titres[i], sous[i]);
            e.setOnClickListener(new View.OnClickListener() {
                @Override
                public void onClick(View v) {
                    z.dialog.dismiss();
                    choix.choisi(index);
                }
            });
            LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(-1, -2);
            lp.setMargins(0, z.dp(5), 0, z.dp(5));
            l.addView(e, lp);
        }
        z.carte.addView(l, new LinearLayout.LayoutParams(-1, -2));
        z.dialog.show();
        if (l.getChildCount() > 0) l.getChildAt(0).requestFocus();
    }

    /** Ligne focusable : icone dans une pastille + titre + sous-titre. */
    private View ligneIcone(int icone, String titre, String sous) {
        final LinearLayout r = new LinearLayout(a);
        r.setGravity(Gravity.CENTER_VERTICAL);
        r.setPadding(dp(14), dp(11), dp(18), dp(11));
        r.setFocusable(true);
        r.setClickable(true);
        final int[] repos = {0xFF1B1728, 0xFF16131F};
        final int[] focus = {Theme.alpha(acc, 0xCC), accFonce};
        final GradientDrawable fond = new GradientDrawable(GradientDrawable.Orientation.LEFT_RIGHT, repos);
        fond.setCornerRadius(dp(14));
        fond.setStroke(dp(1), 0x1FFFFFFF);
        r.setBackground(fond);
        FrameLayout pastille = new FrameLayout(a);
        GradientDrawable fp = new GradientDrawable();
        fp.setShape(GradientDrawable.OVAL);
        fp.setColor(Theme.alpha(acc, 0x33));
        pastille.setBackground(fp);
        pastille.setPadding(dp(9), dp(9), dp(9), dp(9));
        ImageView iv = new ImageView(a);
        iv.setImageResource(icone);
        pastille.addView(iv, new FrameLayout.LayoutParams(-1, -1));
        r.addView(pastille, new LinearLayout.LayoutParams(dp(40), dp(40)));
        LinearLayout tx = new LinearLayout(a);
        tx.setOrientation(LinearLayout.VERTICAL);
        tx.setPadding(dp(14), 0, 0, 0);
        tx.addView(texte(titre, 16, Color.WHITE, true));
        final TextView st = texte(sous, 12, 0xFF9C95B5, false);
        tx.addView(st);
        r.addView(tx, new LinearLayout.LayoutParams(0, -2, 1f));
        final TextView fleche = texte("\u203A", 22, 0x66FFFFFF, true);
        r.addView(fleche);
        r.setOnFocusChangeListener(new View.OnFocusChangeListener() {
            @Override
            public void onFocusChange(View v, boolean f) {
                fond.setColors(f ? focus : repos);
                fond.setStroke(dp(f ? 2 : 1), f ? accClair : 0x1FFFFFFF);
                st.setTextColor(f ? 0xFFEDE9FE : 0xFF9C95B5);
                fleche.setTextColor(f ? Color.WHITE : 0x66FFFFFF);
                v.animate().scaleX(f ? 1.03f : 1f).scaleY(f ? 1.03f : 1f).setDuration(110)
                        .setInterpolator(new OvershootInterpolator(2f)).start();
                v.setElevation(f ? dp(10) : 0);
            }
        });
        return r;
    }

    /** Liste a cocher. */
    static void coches(Activity a, String titre, String[] elements, final boolean[] etat, final Coches retour) {
        final ZeusDialogue z = new ZeusDialogue(a, titre, null, 560);
        LinearLayout l = new LinearLayout(a);
        l.setOrientation(LinearLayout.VERTICAL);
        l.setPadding(0, z.dp(14), 0, 0);
        l.setClipChildren(false);
        for (int i = 0; i < elements.length; i++) {
            final int index = i;
            final String nom = elements[i];
            final TextView e = z.element((etat[i] ? "\u2611  " : "\u2610  ") + nom, false, 16);
            e.setGravity(Gravity.CENTER_VERTICAL);
            e.setPadding(z.dp(20), z.dp(13), z.dp(20), z.dp(13));
            e.setOnClickListener(new View.OnClickListener() {
                @Override
                public void onClick(View v) {
                    etat[index] = !etat[index];
                    e.setText((etat[index] ? "\u2611  " : "\u2610  ") + nom);
                }
            });
            LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(-1, -2);
            lp.setMargins(0, z.dp(4), 0, z.dp(4));
            l.addView(e, lp);
        }
        ScrollView s = new ScrollView(a);
        s.addView(l);
        z.carte.addView(s, new LinearLayout.LayoutParams(-1, z.dp(Math.min(320, 62 * elements.length))));
        z.carte.addView(z.rangeeBoutons(new String[]{"Valider", "Annuler"}, new Choix() {
            @Override
            public void choisi(int index) {
                if (index == 0) retour.valide(etat);
            }
        }));
        z.dialog.show();
        if (l.getChildCount() > 0) l.getChildAt(0).requestFocus();
    }

    /** Saisie d'un texte avec le clavier Zeus (pas le clavier gris de la tele). */
    static void saisie(Activity a, String titre, String message, String valeur, final Saisie retour,
                       final Runnable annuler) {
        final ZeusDialogue z = new ZeusDialogue(a, titre, message, 760);
        final StringBuilder texte = new StringBuilder(valeur == null ? "" : valeur);

        final TextView champ = z.texte("", 28, Color.WHITE, true);
        champ.setGravity(Gravity.CENTER_VERTICAL);
        champ.setPadding(z.dp(20), z.dp(12), z.dp(20), z.dp(12));
        GradientDrawable fc = new GradientDrawable();
        fc.setCornerRadius(z.dp(14));
        fc.setColor(0xFF0D0B14);
        fc.setStroke(z.dp(2), z.acc);
        champ.setBackground(fc);
        LinearLayout.LayoutParams lc = new LinearLayout.LayoutParams(-1, -2);
        lc.setMargins(0, z.dp(16), 0, z.dp(14));
        z.carte.addView(champ, lc);
        final Runnable maj = new Runnable() {
            @Override
            public void run() {
                champ.setText(texte.length() == 0 ? "" : texte.toString());
                champ.append("\u258F");
            }
        };
        maj.run();

        String[][] touches = {
                {"A", "Z", "E", "R", "T", "Y", "U", "I", "O", "P"},
                {"Q", "S", "D", "F", "G", "H", "J", "K", "L", "M"},
                {"W", "X", "C", "V", "B", "N", "É", "È", "Ç", "-"},
        };
        LinearLayout clavier = new LinearLayout(a);
        clavier.setOrientation(LinearLayout.VERTICAL);
        clavier.setGravity(Gravity.CENTER_HORIZONTAL);
        clavier.setClipChildren(false);
        View premiere = null;
        for (String[] ligne : touches) {
            LinearLayout r = new LinearLayout(a);
            r.setGravity(Gravity.CENTER);
            r.setClipChildren(false);
            for (final String lettre : ligne) {
                TextView k = z.element(lettre, false, 20);
                k.setOnClickListener(new View.OnClickListener() {
                    @Override
                    public void onClick(View v) {
                        if (texte.length() >= 24) return;
                        boolean debutMot = texte.length() == 0
                                || texte.charAt(texte.length() - 1) == ' '
                                || texte.charAt(texte.length() - 1) == '-';
                        texte.append(debutMot ? lettre : lettre.toLowerCase());
                        maj.run();
                    }
                });
                LinearLayout.LayoutParams lk = new LinearLayout.LayoutParams(z.dp(56), z.dp(50));
                lk.setMargins(z.dp(4), z.dp(4), z.dp(4), z.dp(4));
                r.addView(k, lk);
                if (premiere == null) premiere = k;
            }
            clavier.addView(r);
        }

        LinearLayout bas = new LinearLayout(a);
        bas.setGravity(Gravity.CENTER);
        bas.setClipChildren(false);
        TextView espace = z.element("Espace", false, 16);
        espace.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                if (texte.length() > 0 && texte.charAt(texte.length() - 1) != ' ') {
                    texte.append(' ');
                    maj.run();
                }
            }
        });
        TextView effacer = z.element("\u232B  Effacer", false, 16);
        effacer.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                if (texte.length() > 0) {
                    texte.setLength(texte.length() - 1);
                    maj.run();
                }
            }
        });
        TextView ok = z.element("C'est bon  \u2713", true, 16);
        ok.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                z.dialog.dismiss();
                retour.valide(texte.toString().trim());
            }
        });
        LinearLayout.LayoutParams le = new LinearLayout.LayoutParams(z.dp(250), z.dp(50));
        le.setMargins(z.dp(4), z.dp(8), z.dp(4), z.dp(4));
        bas.addView(espace, le);
        LinearLayout.LayoutParams lf = new LinearLayout.LayoutParams(z.dp(150), z.dp(50));
        lf.setMargins(z.dp(4), z.dp(8), z.dp(4), z.dp(4));
        bas.addView(effacer, lf);
        LinearLayout.LayoutParams lo = new LinearLayout.LayoutParams(z.dp(170), z.dp(50));
        lo.setMargins(z.dp(4), z.dp(8), z.dp(4), z.dp(4));
        bas.addView(ok, lo);
        clavier.addView(bas);
        z.carte.addView(clavier, new LinearLayout.LayoutParams(-1, -2));

        TextView aide = z.texte("Retour = plus tard", 12, Theme.TEXTE_DOUX, false);
        aide.setGravity(Gravity.END);
        aide.setPadding(0, z.dp(10), z.dp(6), 0);
        z.carte.addView(aide, new LinearLayout.LayoutParams(-1, -2));

        z.dialog.setOnCancelListener(new android.content.DialogInterface.OnCancelListener() {
            @Override
            public void onCancel(android.content.DialogInterface d) {
                if (annuler != null) annuler.run();
            }
        });
        z.dialog.show();
        if (premiere != null) premiere.requestFocus();
    }

    /** Saisie d'un mot de passe (Wi-Fi) : minuscules, majuscules, chiffres et symboles. */
    static void motDePasse(Activity a, String titre, final Saisie retour) {
        final ZeusDialogue z = new ZeusDialogue(a, titre, null, 800);
        final StringBuilder texte = new StringBuilder();
        final boolean[] maj = {false};
        final boolean[] visible = {false};

        final TextView champ = z.texte("", 24, Color.WHITE, true);
        champ.setGravity(Gravity.CENTER_VERTICAL);
        champ.setPadding(z.dp(18), z.dp(9), z.dp(18), z.dp(9));
        GradientDrawable fc = new GradientDrawable();
        fc.setCornerRadius(z.dp(12));
        fc.setColor(0xFF0D0B14);
        fc.setStroke(z.dp(2), z.acc);
        champ.setBackground(fc);
        LinearLayout.LayoutParams lc = new LinearLayout.LayoutParams(-1, -2);
        lc.setMargins(0, z.dp(12), 0, z.dp(10));
        z.carte.addView(champ, lc);
        final Runnable majChamp = new Runnable() {
            @Override
            public void run() {
                StringBuilder vu = new StringBuilder();
                for (int i = 0; i < texte.length(); i++) vu.append(visible[0] ? texte.charAt(i) : '\u2022');
                champ.setText(texte.length() == 0 ? "Mot de passe\u258F" : vu + "\u258F");
                champ.setTextColor(texte.length() == 0 ? 0xFF6B6480 : Color.WHITE);
            }
        };
        majChamp.run();

        String[][] touches = {
                {"1", "2", "3", "4", "5", "6", "7", "8", "9", "0"},
                {"a", "z", "e", "r", "t", "y", "u", "i", "o", "p"},
                {"q", "s", "d", "f", "g", "h", "j", "k", "l", "m"},
                {"w", "x", "c", "v", "b", "n", "@", ".", "_", "-"},
                {"!", "?", "#", "*", "&", "$", "%", "+", "/", "="},
        };
        final java.util.List<TextView> lettres = new java.util.ArrayList<>();
        LinearLayout clavier = new LinearLayout(a);
        clavier.setOrientation(LinearLayout.VERTICAL);
        clavier.setGravity(Gravity.CENTER_HORIZONTAL);
        clavier.setClipChildren(false);
        View premiere = null;
        for (String[] ligne : touches) {
            LinearLayout r = new LinearLayout(a);
            r.setGravity(Gravity.CENTER);
            r.setClipChildren(false);
            for (final String c : ligne) {
                final TextView k = z.element(c, false, 18);
                if (Character.isLetter(c.charAt(0))) lettres.add(k);
                k.setOnClickListener(new View.OnClickListener() {
                    @Override
                    public void onClick(View v) {
                        if (texte.length() >= 63) return;
                        texte.append(k.getText());
                        majChamp.run();
                    }
                });
                LinearLayout.LayoutParams lk = new LinearLayout.LayoutParams(z.dp(58), z.dp(42));
                lk.setMargins(z.dp(4), z.dp(3), z.dp(4), z.dp(3));
                r.addView(k, lk);
                if (premiere == null) premiere = k;
            }
            clavier.addView(r);
        }

        LinearLayout bas = new LinearLayout(a);
        bas.setGravity(Gravity.CENTER);
        bas.setClipChildren(false);
        final TextView bMaj = z.element("\u21E7 Maj", false, 15);
        bMaj.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                maj[0] = !maj[0];
                for (TextView l : lettres) {
                    String t = l.getText().toString();
                    l.setText(maj[0] ? t.toUpperCase() : t.toLowerCase());
                }
                bMaj.setText(maj[0] ? "\u21E7 MAJ" : "\u21E7 Maj");
            }
        });
        TextView bEsp = z.element("Espace", false, 15);
        bEsp.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                texte.append(' ');
                majChamp.run();
            }
        });
        TextView bEff = z.element("\u232B", false, 18);
        bEff.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                if (texte.length() > 0) texte.setLength(texte.length() - 1);
                majChamp.run();
            }
        });
        final TextView bVoir = z.element("Afficher", false, 15);
        bVoir.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                visible[0] = !visible[0];
                bVoir.setText(visible[0] ? "Masquer" : "Afficher");
                majChamp.run();
            }
        });
        TextView bOk = z.element("Connecter \u2713", true, 15);
        bOk.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                z.dialog.dismiss();
                retour.valide(texte.toString());
            }
        });
        int[] largeurs = {110, 170, 90, 120, 170};
        TextView[] bs = {bMaj, bEsp, bEff, bVoir, bOk};
        for (int i = 0; i < bs.length; i++) {
            LinearLayout.LayoutParams lb = new LinearLayout.LayoutParams(z.dp(largeurs[i]), z.dp(44));
            lb.setMargins(z.dp(4), z.dp(8), z.dp(4), 0);
            bas.addView(bs[i], lb);
        }
        clavier.addView(bas);
        z.carte.addView(clavier, new LinearLayout.LayoutParams(-1, -2));
        z.dialog.show();
        if (premiere != null) premiere.requestFocus();
    }

    /** Petite bulle Zeus en bas de l'ecran (a la place des messages gris d'Android). */
    static void bulle(final Activity a, String message) {
        try {
            final ViewGroup racine = (ViewGroup) a.findViewById(android.R.id.content);
            if (racine == null) return;
            SharedPreferences p = a.getSharedPreferences("zeus", Activity.MODE_PRIVATE);
            float d = a.getResources().getDisplayMetrics().density;
            final TextView t = new TextView(a);
            t.setText(message);
            t.setTextSize(TypedValue.COMPLEX_UNIT_SP, 16);
            t.setTextColor(Color.WHITE);
            t.setTypeface(Typeface.create("sans-serif", Typeface.BOLD));
            t.setPadding((int) (24 * d), (int) (13 * d), (int) (24 * d), (int) (13 * d));
            GradientDrawable g = new GradientDrawable(GradientDrawable.Orientation.LEFT_RIGHT,
                    new int[]{Theme.accent(p), Theme.fonce(p)});
            g.setCornerRadius(28 * d);
            g.setStroke((int) (1.5f * d), 0x66FFFFFF);
            t.setBackground(g);
            t.setElevation(20 * d);
            FrameLayout.LayoutParams lp = new FrameLayout.LayoutParams(-2, -2,
                    Gravity.BOTTOM | Gravity.CENTER_HORIZONTAL);
            lp.bottomMargin = (int) (44 * d);
            racine.addView(t, lp);
            t.setAlpha(0f);
            t.setTranslationY(30 * d);
            t.animate().alpha(1f).translationY(0).setDuration(280)
                    .setInterpolator(new OvershootInterpolator(1.5f)).start();
            t.postDelayed(new Runnable() {
                @Override
                public void run() {
                    t.animate().alpha(0f).translationY(20 * a.getResources().getDisplayMetrics().density)
                            .setDuration(260).withEndAction(new Runnable() {
                                @Override
                                public void run() {
                                    racine.removeView(t);
                                }
                            }).start();
                }
            }, message.length() > 60 ? 4200 : 2600);
        } catch (Exception ignore) {
        }
    }

    /** Pour placer des vues sur toute la largeur dans une carte (non utilise a l'exterieur). */
    @SuppressWarnings("unused")
    private static ViewGroup.LayoutParams plein() {
        return new ViewGroup.LayoutParams(-1, -2);
    }
}
