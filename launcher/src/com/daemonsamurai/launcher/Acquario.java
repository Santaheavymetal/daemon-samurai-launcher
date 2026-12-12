// Daemon Samurai Launcher · Copyright © 2026 Bjørn (Santa Apps)
// SPDX-License-Identifier: GPL-3.0-only
package com.daemonsamurai.launcher;

import android.graphics.*;

import java.util.*;

/**
 * Pagina KOI: acquario olografico visto di fronte.
 * Koi di profilo (si girano quando cambiano direzione), alghe, erba, sassi,
 * lanterna di pietra, bolle, raggi di luce, fondale a griglia neon. Tocco = mangime che affonda.
 */
class Acquario {
    static int MAG = 0xFFFF4FA3, VERDE = 0xFF4DFFC3, VERDE2 = 0xFF2FD6A0, ARANCIO = 0xFFFF8A3A;   // del tema scelto: vedi Colori
    final float dp;
    final Random rnd = new Random();
    final Paint p = new Paint(Paint.ANTI_ALIAS_FLAG);
    final List<Pesce> pesci = new ArrayList<>();
    final List<float[]> bolle = new ArrayList<>();      // x, y, r, vel
    final List<float[]> mangime = new ArrayList<>();    // x, y, vita
    final List<Alga> alghe = new ArrayList<>();
    final List<float[]> erba = new ArrayList<>();       // x, altezza, fase, colore
    float w, h, t;
    boolean pronto;

    Acquario(float dp) {
        this.dp = dp;
        for (int i = 0; i < 4; i++) pesci.add(new Pesce(i));
        Collections.sort(pesci, (a, b) -> Float.compare(a.prof, b.prof));
    }

    void prepara(float W, float H) {
        if (pronto && W == w && H == h) return;
        w = W; h = H; pronto = true;
        alghe.clear(); erba.clear();
        float[] xs = {0.06f, 0.13f, 0.84f, 0.93f, 0.55f};
        for (int i = 0; i < xs.length; i++) alghe.add(new Alga(xs[i] * w, (0.45f + rnd.nextFloat() * 0.35f) * h, i));
        for (int i = 0; i < 26; i++) erba.add(new float[]{rnd.nextFloat() * w, (6 + rnd.nextFloat() * 12) * dp, rnd.nextFloat() * 6, rnd.nextInt(3)});
        for (Pesce f : pesci) { f.x = rnd.nextFloat() * w; f.y = (0.15f + rnd.nextFloat() * 0.55f) * h; f.meta(); }
    }

    float fondo() { return h - 16 * dp; }

    void tocco(float x, float y) {
        for (int i = 0; i < 5; i++) mangime.add(new float[]{x + (rnd.nextFloat() - 0.5f) * 14 * dp, y + (rnd.nextFloat() - 0.5f) * 8 * dp, 1});
        for (Pesce f : pesci) f.fame = 5;
    }

    void disegna(Canvas c, float dt, float t) {
        this.t = t;
        // raggi di luce dall'alto
        for (int i = 0; i < 4; i++) {
            float x = w * (0.15f + i * 0.24f) + (float) Math.sin(t * 0.3 + i) * 12 * dp;
            float a = 0.5f + 0.5f * (float) Math.sin(t * 0.5 + i * 1.7);
            p.setShader(new LinearGradient(0, 0, 0, h * 0.8f, Color.argb((int) (22 * a), 94, 247, 255), 0, Shader.TileMode.CLAMP));
            Path r = new Path();
            r.moveTo(x - 6 * dp, 0); r.lineTo(x + 10 * dp, 0); r.lineTo(x + 40 * dp, h * 0.8f); r.lineTo(x - 2 * dp, h * 0.8f); r.close();
            c.drawPath(r, p);
        }
        p.setShader(null);
        // superficie dell'acqua
        p.setStyle(Paint.Style.STROKE); p.setStrokeWidth(1 * dp); p.setColor(Main.AZ); p.setAlpha(70);
        Path sup = new Path();
        for (float x = 0; x <= w; x += 6 * dp) {
            float y = 4 * dp + (float) Math.sin(x / (22 * dp) + t * 1.4) * 1.5f * dp;
            if (x == 0) sup.moveTo(x, y); else sup.lineTo(x, y);
        }
        c.drawPath(sup, p);
        // fondale a griglia in prospettiva
        float fy = fondo();
        p.setStrokeWidth(0.8f * dp);
        for (int i = 0; i <= 4; i++) {
            float yy = fy + i * i * 1.2f * dp;
            if (yy > h) break;
            p.setColor(MAG); p.setAlpha(110 - i * 20);
            c.drawLine(0, yy, w, yy, p);
        }
        for (int i = -10; i <= 10; i++) {
            float x0 = w / 2 + i * 18 * dp, x1 = w / 2 + i * 34 * dp;
            p.setColor(MAG); p.setAlpha(55);
            c.drawLine(x0, fy, x1, h, p);
        }
        // sassi e lanterna (dietro)
        sasso(c, w * 0.70f, fy + 2 * dp, 26 * dp, 12 * dp);
        sasso(c, w * 0.25f, fy + 3 * dp, 18 * dp, 9 * dp);
        lanterna(c, w * 0.36f, fy + 1 * dp);
        // alghe lontane
        for (int i = 0; i < alghe.size(); i++) if (i % 2 == 1) alghe.get(i).disegna(c);
        // pesci (dal più lontano)
        for (Pesce f : pesci) { f.muovi(dt); f.disegna(c); }
        // alghe vicine
        for (int i = 0; i < alghe.size(); i++) if (i % 2 == 0) alghe.get(i).disegna(c);
        // erba sul fondo
        p.setStyle(Paint.Style.STROKE); p.setStrokeCap(Paint.Cap.ROUND); p.setStrokeWidth(1.3f * dp);
        for (float[] e : erba) {
            int col = e[3] == 0 ? VERDE : e[3] == 1 ? Main.AZ : VERDE2;
            p.setColor(col); p.setAlpha(150);
            for (int k = -1; k <= 1; k++) {
                float sw = (float) Math.sin(t * 1.2 + e[2] + k) * 3 * dp;
                Path b = new Path();
                b.moveTo(e[0] + k * 2 * dp, fy + 4 * dp);
                b.quadTo(e[0] + k * 3 * dp, fy - e[1] * 0.5f, e[0] + k * 4 * dp + sw, fy - e[1] * (k == 0 ? 1 : 0.75f));
                c.drawPath(b, p);
            }
        }
        p.setStrokeCap(Paint.Cap.BUTT);
        // mangime che affonda
        p.setStyle(Paint.Style.FILL);
        for (Iterator<float[]> it = mangime.iterator(); it.hasNext(); ) {
            float[] m = it.next();
            m[1] = Math.min(fy, m[1] + 14 * dp * dt);
            m[0] += (float) Math.sin(t * 2 + m[1]) * 3 * dp * dt;
            if (m[1] >= fy) m[2] -= dt * 0.2f;
            if (m[2] <= 0) { it.remove(); continue; }
            p.setColor(Main.GI); p.setAlpha((int) (220 * Math.min(1, m[2])));
            c.drawCircle(m[0], m[1], 1.5f * dp, p);
        }
        // bolle
        if (rnd.nextFloat() < dt * 2.2f) {
            Alga a = alghe.isEmpty() ? null : alghe.get(rnd.nextInt(alghe.size()));
            float bx = a != null && rnd.nextBoolean() ? a.x : rnd.nextFloat() * w;
            bolle.add(new float[]{bx, fy, (1 + rnd.nextFloat() * 2.2f) * dp, (18 + rnd.nextFloat() * 22) * dp});
        }
        p.setStyle(Paint.Style.STROKE); p.setStrokeWidth(0.9f * dp);
        for (Iterator<float[]> it = bolle.iterator(); it.hasNext(); ) {
            float[] b = it.next();
            b[1] -= b[3] * dt;
            b[0] += (float) Math.sin(t * 3 + b[3]) * 6 * dp * dt;
            if (b[1] < 6 * dp) { it.remove(); continue; }
            p.setColor(Main.AZ); p.setAlpha(140);
            c.drawCircle(b[0], b[1], b[2], p);
            p.setAlpha(200);
            c.drawPoint(b[0] - b[2] * 0.35f, b[1] - b[2] * 0.35f, p);
        }
    }

    void sasso(Canvas c, float cx, float base, float rw, float rh) {
        Path s = new Path();
        s.moveTo(cx - rw, base);
        s.quadTo(cx - rw * 0.9f, base - rh * 1.1f, cx - rw * 0.2f, base - rh);
        s.quadTo(cx + rw * 0.5f, base - rh * 1.25f, cx + rw, base);
        s.close();
        p.setStyle(Paint.Style.FILL); p.setColor(0xFF0B0B12); c.drawPath(s, p);
        p.setStyle(Paint.Style.STROKE); p.setStrokeWidth(1 * dp); p.setColor(Main.AZ); p.setAlpha(120); c.drawPath(s, p);
        // muschio
        p.setColor(VERDE); p.setAlpha(110); p.setStrokeWidth(1.6f * dp);
        c.drawLine(cx - rw * 0.5f, base - rh * 0.95f, cx + rw * 0.1f, base - rh * 1.05f, p);
    }

    /** Lanterna di pietra giapponese (tōrō), in contorno neon. */
    void lanterna(Canvas c, float cx, float base) {
        float u = 4.2f * dp;
        p.setStyle(Paint.Style.STROKE); p.setStrokeWidth(1.1f * dp); p.setColor(Main.AZ); p.setAlpha(150);
        c.drawRect(cx - 3 * u, base - 1 * u, cx + 3 * u, base, p);                 // base
        c.drawRect(cx - 0.8f * u, base - 5 * u, cx + 0.8f * u, base - 1 * u, p);    // colonna
        c.drawRect(cx - 2.6f * u, base - 6 * u, cx + 2.6f * u, base - 5 * u, p);    // piatto
        c.drawRect(cx - 1.8f * u, base - 9 * u, cx + 1.8f * u, base - 6 * u, p);    // camera della luce
        Path tetto = new Path();
        tetto.moveTo(cx - 3.6f * u, base - 9 * u); tetto.quadTo(cx, base - 11.5f * u, cx + 3.6f * u, base - 9 * u); tetto.close();
        c.drawPath(tetto, p);
        c.drawCircle(cx, base - 11.6f * u, 0.6f * u, p);
        // luce interna che pulsa
        float a = 0.6f + 0.4f * (float) Math.sin(t * 1.5);
        p.setStyle(Paint.Style.FILL); p.setColor(Main.GI); p.setAlpha((int) (140 * a));
        c.drawRect(cx - 1.1f * u, base - 8.4f * u, cx + 1.1f * u, base - 6.6f * u, p);
        p.setColor(Main.GI); p.setAlpha((int) (35 * a));
        c.drawCircle(cx, base - 7.5f * u, 5 * u, p);
    }

    // ------------------------------------------------------------------ alghe
    class Alga {
        final float x, alt, fase; final int col;
        Alga(float x, float alt, int i) { this.x = x; this.alt = alt; fase = i * 1.3f; col = i % 3 == 2 ? MAG : i % 2 == 0 ? VERDE : Main.AZ; }
        void disegna(Canvas c) {
            float fy = fondo() + 3 * dp;
            for (int s = 0; s < 3; s++) {
                float ox = (s - 1) * 5 * dp, a = alt * (s == 1 ? 1 : 0.7f);
                Path pa = new Path(); pa.moveTo(x + ox, fy);
                int n = 8;
                for (int i = 1; i <= n; i++) {
                    float k = i / (float) n;
                    float yy = fy - a * k;
                    float sw = (float) Math.sin(t * 0.9 + fase + s + k * 3) * 9 * dp * k;
                    pa.lineTo(x + ox + sw, yy);
                }
                p.setStyle(Paint.Style.STROKE); p.setStrokeCap(Paint.Cap.ROUND);
                p.setStrokeWidth(5 * dp); p.setColor(col); p.setAlpha(28); c.drawPath(pa, p);
                p.setStrokeWidth(1.6f * dp); p.setAlpha(170); c.drawPath(pa, p);
                // foglioline
                p.setStrokeWidth(1.1f * dp); p.setAlpha(120);
                for (int i = 2; i < n; i += 2) {
                    float k = i / (float) n, yy = fy - a * k;
                    float sw = (float) Math.sin(t * 0.9 + fase + s + k * 3) * 9 * dp * k;
                    float dir = (i / 2) % 2 == 0 ? 1 : -1;
                    c.drawLine(x + ox + sw, yy, x + ox + sw + dir * 6 * dp, yy - 5 * dp, p);
                }
            }
            p.setStrokeCap(Paint.Cap.BUTT);
        }
    }

    // ------------------------------------------------------------------ koi di profilo
    class Pesce {
        float x, y, tx, ty, vel, fase, prof, lung, fame, girata = 1, verso = 1;
        final float[] macchie = new float[3], my = new float[3], mr = new float[3];
        final int colMacchie;
        final Path corpo = new Path(), pinne = new Path(), coda = new Path();

        Pesce(int i) {
            prof = 0.55f + rnd.nextFloat() * 0.45f;     // 1 = vicino
            lung = (46 + rnd.nextInt(18)) * dp * prof;
            vel = 16 * dp; fase = rnd.nextFloat() * 6;
            for (int j = 0; j < 3; j++) { macchie[j] = -0.3f + rnd.nextFloat() * 0.65f; my[j] = (rnd.nextFloat() - 0.5f) * 0.12f; mr[j] = 0.09f + rnd.nextFloat() * 0.07f; }
            colMacchie = i == 2 ? ARANCIO : Main.RO;
            verso = rnd.nextBoolean() ? 1 : -1; girata = verso;
        }

        void meta() {
            tx = rnd.nextFloat() * w;
            ty = (0.12f + rnd.nextFloat() * 0.62f) * h;
        }

        void muovi(float dt) {
            float gx = tx, gy = ty;
            boolean caccia = false;
            if (fame > 0 && !mangime.isEmpty()) {
                fame -= dt;
                float best = Float.MAX_VALUE;
                for (float[] m : mangime) {
                    float d = (float) Math.hypot(m[0] - x, m[1] - y);
                    if (d < best) { best = d; gx = m[0]; gy = m[1]; }
                }
                caccia = true;
                if (best < lung * 0.35f) {
                    for (Iterator<float[]> it = mangime.iterator(); it.hasNext(); ) {
                        float[] m = it.next();
                        if (Math.hypot(m[0] - x - verso * lung * 0.45f, m[1] - y) < lung * 0.45f) { it.remove(); break; }
                    }
                }
            }
            if (!caccia && Math.hypot(gx - x, gy - y) < 14 * dp) meta();
            float dx = gx - x;
            if (Math.abs(dx) > 4 * dp) verso = Math.signum(dx);
            girata += (verso - girata) * Math.min(1, dt * 2.5f);   // si gira con calma
            float vv = (caccia ? 48 : 16) * dp * prof;
            vel += (vv - vel) * Math.min(1, dt);
            x += girata * vel * dt;
            y += Math.max(-1, Math.min(1, (gy - y) / (40 * dp))) * vel * 0.45f * dt;
            fase += dt * (3 + vel / (8 * dp));
        }

        void forma() {
            float L = lung, H = L * 0.27f, b = (float) Math.sin(fase * 0.5f) * 0.03f * L;
            corpo.reset();
            corpo.moveTo(0.5f * L, 0.02f * L);
            corpo.cubicTo(0.48f * L, -0.3f * H, 0.3f * L, -0.52f * H, 0.08f * L, -0.52f * H);
            corpo.cubicTo(-0.12f * L, -0.5f * H, -0.28f * L, -0.25f * H + b, -0.38f * L, -0.1f * L * 0.7f + b);
            corpo.lineTo(-0.38f * L, 0.08f * L * 0.7f + b);
            corpo.cubicTo(-0.25f * L, 0.3f * H + b, -0.05f * L, 0.5f * H, 0.12f * L, 0.48f * H);
            corpo.cubicTo(0.32f * L, 0.45f * H, 0.47f * L, 0.3f * H, 0.5f * L, 0.02f * L);
            corpo.close();
            float bt = (float) Math.sin(fase) * 0.09f * L;
            coda.reset();
            coda.moveTo(-0.36f * L, -0.05f * L + b);
            coda.cubicTo(-0.48f * L, -0.12f * L + b, -0.58f * L, -0.24f * L + bt, -0.66f * L, -0.25f * L + bt);
            coda.quadTo(-0.56f * L, 0.0f + bt * 0.5f + b, -0.66f * L, 0.24f * L + bt);
            coda.cubicTo(-0.58f * L, 0.23f * L + bt, -0.48f * L, 0.12f * L + b, -0.36f * L, 0.05f * L + b);
            coda.close();
            float pf = (float) Math.sin(fase * 0.7f) * 0.05f * L;
            pinne.reset();
            pinne.moveTo(0.14f * L, -0.5f * H);                        // dorsale
            pinne.cubicTo(0.06f * L, -0.95f * H, -0.12f * L, -0.9f * H, -0.24f * L, -0.42f * H + b);
            pinne.close();
            pinne.moveTo(0.26f * L, 0.36f * H);                        // pettorale
            pinne.quadTo(0.2f * L, 0.9f * H + pf, 0.06f * L, 0.85f * H + pf);
            pinne.quadTo(0.14f * L, 0.55f * H, 0.2f * L, 0.42f * H);
            pinne.close();
            pinne.moveTo(-0.06f * L, 0.47f * H);                       // ventrale
            pinne.quadTo(-0.12f * L, 0.85f * H - pf, -0.2f * L, 0.75f * H - pf);
            pinne.quadTo(-0.16f * L, 0.5f * H, -0.12f * L, 0.42f * H);
            pinne.close();
        }

        void disegna(Canvas c) {
            forma();
            int al = (int) (255 * (0.45f + 0.55f * prof));
            c.save();
            c.translate(x, y);
            c.scale(girata, 1);     // quando si gira si "schiaccia" e si ribalta
            float L = lung;
            // alone
            p.setStyle(Paint.Style.STROKE); p.setStrokeWidth(6 * dp * prof); p.setColor(Main.AZ); p.setAlpha(al / 10);
            c.drawPath(corpo, p);
            // pinne e coda traslucide
            p.setStyle(Paint.Style.FILL); p.setColor(Main.AZ); p.setAlpha(al / 5);
            c.drawPath(coda, p); c.drawPath(pinne, p);
            p.setStyle(Paint.Style.STROKE); p.setStrokeWidth(0.8f * dp); p.setAlpha((int) (al * 0.75f));
            c.drawPath(coda, p); c.drawPath(pinne, p);
            // raggi della coda
            p.setAlpha(al / 3);
            for (int i = -2; i <= 2; i++) c.drawLine(-0.38f * L, 0, -0.62f * L, i * 0.1f * L + (float) Math.sin(fase) * 0.09f * L, p);
            // corpo
            p.setStyle(Paint.Style.FILL);
            p.setShader(new LinearGradient(0.5f * L, 0, -0.4f * L, 0, Colori.alfa(Main.AZ, 0x80), Colori.alfa(Acquario.MAG, 0x50), Shader.TileMode.CLAMP));
            p.setAlpha(al); c.drawPath(corpo, p); p.setShader(null);
            c.save(); c.clipPath(corpo);
            for (int j = 0; j < 3; j++) { p.setColor(colMacchie); p.setAlpha((int) (al * 0.6f)); c.drawCircle(macchie[j] * L, my[j] * L - 0.06f * L, mr[j] * L, p); }
            // scaglie (rete) e linee di scansione
            p.setStyle(Paint.Style.STROKE); p.setStrokeWidth(0.6f * dp); p.setColor(Main.AZ); p.setAlpha(al / 4);
            for (float xx = -0.35f * L; xx < 0.45f * L; xx += 0.07f * L) c.drawArc(xx - 0.05f * L, -0.2f * L, xx + 0.05f * L, 0.2f * L, -60, 120, false, p);
            float off = (t * 12 * dp) % (3 * dp);
            for (float yy = -0.2f * L + off; yy < 0.2f * L; yy += 3 * dp) c.drawLine(-0.4f * L, yy, 0.52f * L, yy, p);
            c.restore();
            // contorno neon
            p.setStyle(Paint.Style.STROKE); p.setStrokeWidth(1.3f * dp); p.setColor(Main.AZ); p.setAlpha(al);
            c.drawPath(corpo, p);
            // linea laterale
            p.setStrokeWidth(0.7f * dp); p.setAlpha(al / 2);
            c.drawLine(0.38f * L, -0.01f * L, -0.34f * L, 0.0f, p);
            // occhio, opercolo e baffi
            p.setStyle(Paint.Style.FILL); p.setColor(0xFFFFFFFF); p.setAlpha(al);
            c.drawCircle(0.39f * L, -0.035f * L, 1.4f * dp * Math.max(0.8f, prof), p);
            p.setStyle(Paint.Style.STROKE); p.setColor(Main.AZ); p.setAlpha(al / 2); p.setStrokeWidth(0.8f * dp);
            c.drawArc(0.2f * L, -0.1f * L, 0.34f * L, 0.1f * L, -70, 140, false, p);
            p.setAlpha((int) (al * 0.8f));
            float bb = (float) Math.sin(fase * 0.6f) * 0.02f * L;
            c.drawLine(0.49f * L, 0.05f * L, 0.56f * L, 0.1f * L + bb, p);
            c.drawLine(0.47f * L, 0.07f * L, 0.52f * L, 0.13f * L - bb, p);
            c.restore();
        }
    }
}
