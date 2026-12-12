// Daemon Samurai Launcher · Copyright © 2026 Bjørn (Santa Apps)
// SPDX-License-Identifier: GPL-3.0-only
package com.daemonsamurai.launcher;

import android.content.Context;
import android.content.SharedPreferences;
import android.graphics.*;
import android.text.Editable;
import android.text.InputType;
import android.text.TextWatcher;
import android.view.Gravity;
import android.view.MotionEvent;
import android.view.View;
import android.view.ViewGroup;
import android.widget.EditText;
import android.widget.LinearLayout;
import android.widget.TextView;

import java.util.function.IntConsumer;

/** Colori del launcher: temi pronti, tre colori liberi (principale, accento, evidenza) e sfondo. */
class Colori {
    static final String[] TEMI = {"Samurai", "Oni", "Sakura", "Bamboo", "Shogun", "Ghost"};
    static final int[][] COLORI = {{0xFF5EF7FF, 0xFFFF5149, 0xFFF3E600}, {0xFFFF5A3C, 0xFFFFB02E, 0xFFFFE9C9}, {0xFFFF8AD0, 0xFFB58CFF, 0xFFFFE3F3},
            {0xFF4DFFA0, 0xFFC6FF3D, 0xFFF3E600}, {0xFFFFC94A, 0xFFFF5149, 0xFFFFF3CF}, {0xFFE8ECF2, 0xFF8FA3B8, 0xFFFFFFFF}};
    static final String[] NOMI = {L.t("Principale"), L.t("Accento"), L.t("Evidenza")};
    static final String[] CHIAVI = {"col_principale", "col_accento", "col_evidenza"};
    static final int[] PRONTI = {0xFF5EF7FF, 0xFF4DFFA0, 0xFFF3E600, 0xFFFFB02E, 0xFFFF5149, 0xFFFF8AD0, 0xFFB58CFF, 0xFFE8ECF2};
    static boolean riapri;   // dopo il cambio la home si rifà: si torna su questa pagina

    final Main m;
    final Impostazioni imp;

    Colori(Main m, Impostazioni imp) { this.m = m; this.imp = imp; }

    /** Da chiamare prima di costruire qualsiasi vista. */
    static void carica(SharedPreferences p) {
        Main.AZ = p.getInt(CHIAVI[0], COLORI[0][0]);
        Main.RO = p.getInt(CHIAVI[1], COLORI[0][1]);
        Main.GI = p.getInt(CHIAVI[2], COLORI[0][2]);
        // acquario: il Samurai tiene magenta e verde di sempre, gli altri usano i colori del tema
        boolean base = uguale(COLORI[0]);
        Acquario.MAG = base ? 0xFFFF4FA3 : Main.RO;
        Acquario.VERDE = base ? 0xFF4DFFC3 : mischia(Main.AZ, Main.GI, 0.35f);
        Acquario.VERDE2 = base ? 0xFF2FD6A0 : mischia(Main.AZ, 0xFF000000, 0.25f);
        Acquario.ARANCIO = base ? 0xFFFF8A3A : Main.GI;
    }

    static boolean uguale(int[] t) { return Main.AZ == t[0] && Main.RO == t[1] && Main.GI == t[2]; }

    static int alfa(int colore, int a) { return (colore & 0xFFFFFF) | a << 24; }

    static int mischia(int a, int b, float k) {
        return Color.rgb(Math.round(Color.red(a) * (1 - k) + Color.red(b) * k), Math.round(Color.green(a) * (1 - k) + Color.green(b) * k),
                Math.round(Color.blue(a) * (1 - k) + Color.blue(b) * k));
    }

    /** Testo leggibile sopra un colore pieno. */
    static int sopra(int c) { return Color.luminance(c) > 0.18f ? 0xFF000000 : 0xFFFFFFFF; }

    /** Le icone del pacchetto sono azzurro #5DF4FE su nero: il verde (0xF4) dice quanto colore c'è, lo si rifà nel tema. */
    static ColorFilter filtroIcone() {
        if (Main.AZ == COLORI[0][0]) return null;
        float k = 1f / 0xF4;
        return new ColorMatrixColorFilter(new float[]{0, Color.red(Main.AZ) * k, 0, 0, 0, 0, Color.green(Main.AZ) * k, 0, 0, 0,
                0, Color.blue(Main.AZ) * k, 0, 0, 0, 0, 0, 0, 1, 0});
    }

    static String hex(int c) { return String.format("#%06X", c & 0xFFFFFF); }

    void applica(int[] t) {
        SharedPreferences.Editor e = m.prefs.edit();
        for (int i = 0; i < 3; i++) e.putInt(CHIAVI[i], t[i]);
        e.apply();
        rifai();
    }

    void rifai() { riapri = true; m.recreate(); }

    View pagina() {
        LinearLayout c = imp.pagina(null, L.t("COLORI"), false);
        imp.sezione(c, L.t("TEMI"));
        int larg = (m.getResources().getDisplayMetrics().widthPixels - m.px(54)) / 2;
        Impostazioni.Flusso f = new Impostazioni.Flusso(m, m.px(8));
        for (int i = 0; i < TEMI.length; i++) {
            int[] t = COLORI[i];
            boolean on = uguale(t);
            LinearLayout v = new LinearLayout(m);
            v.setOrientation(LinearLayout.VERTICAL);
            Main.Pannello p = new Main.Pannello(m.dp);
            p.colore = t[0]; p.evidenza = t[2]; p.cornice = "daemon"; p.forza = on ? 0xFF : 0x66;
            v.setBackground(p);
            v.setPadding(m.px(14), m.px(12), m.px(14), m.px(14));
            LinearLayout r = new LinearLayout(m);
            r.addView(m.testo(TEMI[i], 16, Main.TESTO, true), new LinearLayout.LayoutParams(0, -2, 1));
            if (on) r.addView(m.testo("✓", 16, t[0], true));
            v.addView(r);
            LinearLayout pal = new LinearLayout(m);
            pal.setPadding(0, m.px(10), 0, 0);
            for (int col : t) { View q = pallino(col); LinearLayout.LayoutParams l = new LinearLayout.LayoutParams(m.px(28), m.px(28)); l.rightMargin = m.px(9); pal.addView(q, l); }
            v.addView(pal);
            v.setLayoutParams(new ViewGroup.LayoutParams(larg, -2));
            v.setMinimumWidth(larg);
            v.setOnClickListener(x -> { if (!on) applica(t); });
            f.addView(v);
        }
        c.addView(f);
        imp.sezione(c, L.t("I TUOI COLORI"));
        int[] ora = {Main.AZ, Main.RO, Main.GI};
        for (int i = 0; i < 3; i++) {
            final int k = i;
            LinearLayout r = new LinearLayout(m);
            r.setGravity(Gravity.CENTER_VERTICAL);
            r.setPadding(0, m.px(9), 0, m.px(9));
            r.addView(pallino(ora[i]), new LinearLayout.LayoutParams(m.px(28), m.px(28)));
            TextView n = m.testo(NOMI[i], 16, Main.TESTO, false); n.setPadding(m.px(14), 0, 0, 0);
            r.addView(n, new LinearLayout.LayoutParams(0, -2, 1));
            r.addView(m.testo(hex(ora[i]), 14, Main.GRIGIO, false));
            r.setOnClickListener(v -> imp.mostra(() -> scelta(k)));
            c.addView(r);
        }
        imp.sezione(c, L.t("SFONDO"));
        imp.chips(c, new String[]{L.t("Nero"), L.t("Sfondo del telefono")}, m.prefs.getBoolean("sfondo_tel", false) ? 1 : 0,
                i -> { m.prefs.edit().putBoolean("sfondo_tel", i == 1).apply(); rifai(); });
        return (View) c.getParent();
    }

    View pallino(int col) {
        View v = new View(m);
        android.graphics.drawable.GradientDrawable g = new android.graphics.drawable.GradientDrawable();
        g.setShape(android.graphics.drawable.GradientDrawable.OVAL); g.setColor(col);
        v.setBackground(g);
        return v;
    }

    View scelta(int k) {
        LinearLayout c = imp.pagina(null, NOMI[k].toUpperCase(Main.IT), false);
        int[] ora = {Main.AZ, Main.RO, Main.GI};
        EditText codice = new EditText(m);
        boolean[] zitto = {false};
        Tavolozza t = new Tavolozza(m, m.dp, ora[k]);
        LinearLayout.LayoutParams lt = new LinearLayout.LayoutParams(-1, m.px(310)); lt.topMargin = m.px(14);
        c.addView(t, lt);
        codice.setText(hex(ora[k])); codice.setTextColor(Main.TESTO); codice.setTypeface(m.fBold); codice.setTextSize(18); codice.setSingleLine();
        codice.setInputType(InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_FLAG_NO_SUGGESTIONS);
        codice.setBackground(new Main.Pannello(m.dp)); codice.setPadding(m.px(16), m.px(12), m.px(16), m.px(12));
        LinearLayout.LayoutParams lc = new LinearLayout.LayoutParams(-1, -2); lc.topMargin = m.px(16);
        c.addView(codice, lc);
        t.cambiato = col -> { zitto[0] = true; codice.setText(hex(col)); zitto[0] = false; };
        codice.addTextChangedListener(new TextWatcher() {
            public void beforeTextChanged(CharSequence s, int a, int b, int d) {}
            public void onTextChanged(CharSequence s, int a, int b, int d) {}
            public void afterTextChanged(Editable e) {
                String s = e.toString().trim().replace("#", "");
                if (!zitto[0] && s.matches("[0-9A-Fa-f]{6}")) t.metti(0xFF000000 | Integer.parseInt(s, 16));
            }
        });
        LinearLayout pr = new LinearLayout(m);
        for (int col : PRONTI) {
            View q = pallino(col);
            q.setOnClickListener(v -> { t.metti(col); t.cambiato.accept(t.colore()); });
            LinearLayout.LayoutParams l = new LinearLayout.LayoutParams(m.px(32), m.px(32));
            LinearLayout g = new LinearLayout(m); g.setGravity(Gravity.CENTER); g.addView(q, l);
            pr.addView(g, new LinearLayout.LayoutParams(0, m.px(44), 1));
        }
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(-1, -2); lp.topMargin = m.px(14); lp.bottomMargin = m.px(20);
        c.addView(pr, lp);
        imp.avvio.bottone(c, L.t("USA"), () -> {
            m.nascondiTastieraDi(codice);
            ora[k] = t.colore();
            applica(ora);
        });
        return (View) c.getParent();
    }

    /** Riquadro saturazione/luminosità + barra delle tinte. Luminosità mai sotto 0.4: i testi restano visibili sul nero. */
    static class Tavolozza extends View {
        static final float MIN = 0.4f;
        final float dp;
        final float[] hsv = new float[3];
        final Paint p = new Paint(Paint.ANTI_ALIAS_FLAG);
        IntConsumer cambiato = c -> {};
        boolean suBarra;

        Tavolozza(Context c, float dp, int col) { super(c); this.dp = dp; metti(col); }

        void metti(int col) { Color.colorToHSV(col, hsv); hsv[2] = Math.max(MIN, hsv[2]); invalidate(); }
        int colore() { return Color.HSVToColor(hsv); }
        float alto() { return getHeight() - 58 * dp; }

        @Override protected void onDraw(Canvas c) {
            float w = getWidth(), h = alto(), y = getHeight() - 34 * dp;
            p.setStyle(Paint.Style.FILL); p.setColor(Color.BLACK);
            p.setShader(new LinearGradient(0, 0, w, 0, Color.WHITE, Color.HSVToColor(new float[]{hsv[0], 1, 1}), Shader.TileMode.CLAMP));
            c.drawRect(0, 0, w, h, p);
            p.setShader(new LinearGradient(0, 0, 0, h, 0x00000000, Math.round(255 * (1 - MIN)) << 24, Shader.TileMode.CLAMP));
            c.drawRect(0, 0, w, h, p);
            int[] t = new int[7];
            for (int i = 0; i < 7; i++) t[i] = Color.HSVToColor(new float[]{i * 60 % 360, 1, 1});
            p.setShader(new LinearGradient(0, 0, w, 0, t, null, Shader.TileMode.CLAMP));
            c.drawRoundRect(0, y, w, y + 22 * dp, 11 * dp, 11 * dp, p);
            p.setShader(null);
            cerchio(c, hsv[1] * w, (1 - hsv[2]) / (1 - MIN) * h, colore());
            cerchio(c, hsv[0] / 360 * w, y + 11 * dp, Color.HSVToColor(new float[]{hsv[0], 1, 1}));
        }

        void cerchio(Canvas c, float x, float y, int col) {
            float r = 13 * dp;
            x = Math.max(r, Math.min(getWidth() - r, x)); y = Math.max(r, y);
            p.setStyle(Paint.Style.FILL); p.setColor(col); c.drawCircle(x, y, r, p);
            p.setStyle(Paint.Style.STROKE); p.setStrokeWidth(3 * dp); p.setColor(Color.WHITE); c.drawCircle(x, y, r, p);
        }

        @Override public boolean onTouchEvent(MotionEvent e) {
            float x = Math.max(0, Math.min(1, e.getX() / getWidth()));
            if (e.getActionMasked() == MotionEvent.ACTION_DOWN) {
                suBarra = e.getY() > alto() + 10 * dp;
                getParent().requestDisallowInterceptTouchEvent(true);   // la pagina non deve scorrere mentre si sceglie
            }
            if (e.getActionMasked() == MotionEvent.ACTION_CANCEL) return true;
            if (suBarra) hsv[0] = Math.min(359.9f, x * 360);
            else { hsv[1] = x; hsv[2] = 1 - Math.max(0, Math.min(1, e.getY() / alto())) * (1 - MIN); }
            invalidate();
            cambiato.accept(colore());
            return true;
        }
    }
}
