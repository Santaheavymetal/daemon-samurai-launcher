// Daemon Samurai Launcher · Copyright © 2026 Bjørn (Santa Apps)
// SPDX-License-Identifier: GPL-3.0-only
package com.daemonsamurai.launcher;

import android.content.Context;
import android.graphics.*;
import android.os.SystemClock;
import android.view.View;
import android.view.animation.DecelerateInterpolator;
import android.view.animation.Interpolator;
import android.view.animation.OvershootInterpolator;

/** Miniatura animata di una transizione: home finta disegnata con gli stessi calcoli di Pagine e Ritorno. */
class Anteprima extends View {
    // x, y, larghezza, altezza in celle (12 × 18); 1 = riquadro, 0 = icona
    static final int[][] UNA = {{0, 0, 7, 2, 1}, {0, 3, 6, 3, 1}, {6, 3, 6, 5, 1}, {0, 6, 2, 2, 0}, {2, 6, 2, 2, 0}, {4, 6, 2, 2, 0},
            {0, 8, 12, 2, 1}, {0, 10, 12, 6, 1}, {0, 16, 3, 2, 0}, {3, 16, 3, 2, 0}, {6, 16, 3, 2, 0}, {9, 16, 3, 2, 0}};
    static final int[][] DUE = {{0, 0, 12, 5, 1}, {0, 5, 3, 2, 0}, {3, 5, 3, 2, 0}, {6, 5, 3, 2, 0}, {0, 8, 6, 4, 1}, {6, 8, 6, 4, 1}, {0, 13, 12, 4, 1}};
    static final Interpolator FRENA = new DecelerateInterpolator(1.8f), MOLLA = new OvershootInterpolator(1.6f);

    final float dp;
    final String tipo;
    final boolean ritorno, scelta;
    final Pagine pagine;
    final long via = SystemClock.uptimeMillis();
    final Paint p = new Paint(Paint.ANTI_ALIAS_FLAG);
    final Camera cam = new Camera();
    final Matrix mat = new Matrix();
    final Rect vista = new Rect();

    Anteprima(Context c, float dp, Pagine pagine, String tipo, boolean ritorno, boolean scelta) {
        super(c);
        this.dp = dp; this.pagine = pagine; this.tipo = tipo; this.ritorno = ritorno; this.scelta = scelta;
        cam.setLocation(0, 0, -20);
    }

    @Override protected void onDraw(Canvas c) {
        float w = getWidth(), h = getHeight(), m = 7 * dp;
        c.save();
        Path bordo = new Path();
        bordo.addRoundRect(dp, dp, w - dp, h - dp, 11 * dp, 11 * dp, Path.Direction.CW);
        c.clipPath(bordo);
        c.drawColor(Color.BLACK);
        c.translate(m, m);
        long t = SystemClock.uptimeMillis() - via;
        if (ritorno) ritorno(c, t, w - 2 * m, h - 2 * m); else pagine(c, t, w - 2 * m, h - 2 * m);
        c.restore();
        p.setStyle(Paint.Style.STROKE); p.setStrokeWidth((scelta ? 2.2f : 1) * dp); p.setColor(scelta ? Main.GI : Colori.alfa(Main.AZ, 0x55));
        c.drawPath(bordo, p);
        // fuori dalla parte visibile della pagina si controlla solo ogni tanto
        if (getGlobalVisibleRect(vista) && hasWindowFocus()) postInvalidateOnAnimation(); else if (isAttachedToWindow()) postInvalidateDelayed(300);
    }

    // ------------------------------------------------------------ fra le pagine
    void pagine(Canvas c, long t, float w, float h) {
        long d = pagine.durata, giro = 1100 + d, n = t / giro;
        float k = FRENA.getInterpolation(Math.max(0, Math.min(1, (t % giro - 1100) / (float) d))), x = n % 2 == 0 ? k : 1 - k;
        float stacco = 2 * 7 * dp;
        // prima quella sotto, poi quella che ha la precedenza
        boolean unaSopra = Pagine.calcola(tipo, 0 - x, w, h, stacco)[7] > 0;
        if (unaSopra) { pagina(c, DUE, 1 - x, w, h, stacco); pagina(c, UNA, 0 - x, w, h, stacco); }
        else { pagina(c, UNA, 0 - x, w, h, stacco); pagina(c, DUE, 1 - x, w, h, stacco); }
    }

    void pagina(Canvas c, int[][] l, float d, float w, float h, float stacco) {
        float[] v = Pagine.calcola(tipo, d, w, h, stacco);
        if (v[3] <= 0.01f) return;
        c.save();
        c.translate(d * (w + stacco) + v[0], v[1]);
        cam.save(); cam.rotateY(v[4]); cam.getMatrix(mat); cam.restore();
        mat.preRotate(v[8]); mat.preScale(v[2], v[2]);
        mat.preTranslate(-v[5], -v[6]); mat.postTranslate(v[5], v[6]);
        c.concat(mat);
        for (int[] b : l) {
            float[] s = Pagine.sfalsamento(tipo, d, b[1] / (float) Griglia.ROWS, w, h);
            blocco(c, b, w, h, s[0], s[1], 1, v[3] * s[2]);
        }
        c.restore();
    }

    // ------------------------------------------------------------ tornando alla home
    void ritorno(Canvas c, long t, float w, float h) {
        long d = Math.round(pagine.durata * 1.3), giro = 2000 + 2 * d, q = t % giro;
        float app = q < 700 ? 1 : 1 - Math.min(1, (q - 700) / (float) pagine.durata);
        long e = q - 700;
        if (e >= 0) {
            boolean singoli = tipo.equals("cascata") || tipo.equals("molla");
            float k = FRENA.getInterpolation(Math.min(1, e / (float) d)), r = 1 - k;
            c.save();
            float alfa = 1;
            switch (tipo) {
                case "dissolvi": alfa = k; break;
                case "zoom": alfa = k; c.scale(1 - 0.14f * r, 1 - 0.14f * r, w / 2, h / 2); break;
                case "lontano": alfa = k; c.scale(1 + 0.16f * r, 1 + 0.16f * r, w / 2, h / 2); break;
                case "salita": alfa = k; c.translate(0, r * h * 0.09f); break;
                case "accendi": alfa = 0.3f + 0.7f * k; c.scale(1, Math.max(0.01f, k), w / 2, h / 2); break;
            }
            for (int[] b : UNA) {
                if (!singoli) { blocco(c, b, w, h, 0, 0, 1, alfa); continue; }
                float z = Math.max(0, Math.min(1, (e - Ritorno.ritardo(b[1], b[0], d)) / (float) d)), g = FRENA.getInterpolation(z);
                if (tipo.equals("molla")) blocco(c, b, w, h, 0, 0, 0.6f + 0.4f * MOLLA.getInterpolation(z), z);
                else blocco(c, b, w, h, 0, (1 - g) * h * 0.05f, 1, g);
            }
            c.restore();
        }
        if (app > 0) {   // l'app che si chiude
            c.save();
            c.scale(0.3f + 0.7f * app, 0.3f + 0.7f * app, w / 2, h / 2);
            p.setStyle(Paint.Style.FILL); p.setColor(0xFF232C42); p.setAlpha(Math.round(255 * app));
            c.drawRect(-8 * dp, -8 * dp, w + 8 * dp, h + 8 * dp, p);
            c.restore();
        }
    }

    void blocco(Canvas c, int[] b, float w, float h, float dx, float dy, float scala, float alfa) {
        if (alfa <= 0.01f) return;
        float g = 1.5f * dp, l = b[0] * w / 12 + g + dx, t = b[1] * h / 18 + g + dy, r = l + b[2] * w / 12 - 2 * g, f = t + b[3] * h / 18 - 2 * g;
        c.save();
        c.scale(scala, scala, (l + r) / 2, (t + f) / 2);
        int a = Math.round(255 * Math.min(1, alfa));
        if (b[4] == 0) {
            p.setStyle(Paint.Style.FILL); p.setColor(Main.AZ); p.setAlpha(a);
            c.drawCircle((l + r) / 2, (t + f) / 2, Math.min(r - l, f - t) / 2, p);
        } else {
            p.setStyle(Paint.Style.FILL); p.setColor(0xFF0A1218); p.setAlpha(a); c.drawRect(l, t, r, f, p);
            p.setStyle(Paint.Style.STROKE); p.setStrokeWidth(dp); p.setColor(Main.AZ); p.setAlpha(a * 6 / 10); c.drawRect(l, t, r, f, p);
            p.setStyle(Paint.Style.FILL); p.setColor(Main.RO); p.setAlpha(a); c.drawRect(l + 3 * dp, t + 3 * dp, l + 11 * dp, t + 4.5f * dp, p);
        }
        c.restore();
    }
}
