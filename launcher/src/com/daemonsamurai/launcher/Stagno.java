// Daemon Samurai Launcher · Copyright © 2026 Bjørn (Santa Apps)
// SPDX-License-Identifier: GPL-3.0-only
package com.daemonsamurai.launcher;

import android.content.Context;
import android.graphics.*;
import android.graphics.drawable.Drawable;
import android.text.TextPaint;
import android.text.TextUtils;
import android.view.MotionEvent;
import android.view.View;
import android.view.ViewConfiguration;
import android.widget.OverScroller;

import java.util.*;

/**
 * Stagno con le koi: le app galleggiano come ninfee sull'acqua nera,
 * le koi nuotano sotto. Tocco sull'acqua = cibo, scorrimento laterale = cambia gruppo,
 * scorrimento verticale = altre app del gruppo.
 */
public class Stagno extends View {
    interface Ascoltatore {
        void apri(Main.App a);
        void menu(Main.App a);
        void cambiaGruppo(int direzione);
        void apriCassetto();
        Drawable icona(Main.App a);
        void menuAcqua();
    }

    final float dp;
    Ascoltatore asc;
    List<Main.App> app = new ArrayList<>();
    final TextPaint testo = new TextPaint(Paint.ANTI_ALIAS_FLAG);
    final Paint p = new Paint(Paint.ANTI_ALIAS_FLAG);
    final Random rnd = new Random();
    final OverScroller scroller;
    final int slop;

    float scrollY, maxScroll, scrollInizio;
    float scivola;            // spostamento orizzontale durante il cambio gruppo
    float t;                  // tempo in secondi
    long ultimo;
    final List<Koi> koi = new ArrayList<>();
    final List<float[]> onde = new ArrayList<>();  // x, y, età
    final float[][] plancton = new float[28][3];
    float ciboX = -1, ciboY, ciboVita;
    boolean soloKoi;
    Acquario acq;

    // tocco
    float x0, y0, xu, yu; boolean trascina, orizz; long t0; Main.App premuta; boolean lungo;
    final Runnable pressioneLunga = () -> { if (premuta != null && !trascina) { lungo = true; asc.menu(premuta); } };
    final Runnable pressioneAcqua = () -> { if (premuta == null && !trascina) { lungo = true; performHapticFeedback(android.view.HapticFeedbackConstants.LONG_PRESS); asc.menuAcqua(); } };
    boolean giu;               // dito appoggiato sullo stagno (la griglia dei blocchi non deve rubare la pressione lunga)
    Scheda scheda;             // scheda mostrata (null = acquario a riposo)
    Bitmap foto;               // sfondo "foto" della scheda, già ridotto

    public Stagno(Context c, float dp, Typeface f) {
        super(c);
        this.dp = dp;
        testo.setTypeface(f); testo.setTextSize(9.5f * c.getResources().getDisplayMetrics().scaledDensity);
        testo.setColor(0xFFE8E8EC); testo.setTextAlign(Paint.Align.CENTER);
        scroller = new OverScroller(c);
        slop = ViewConfiguration.get(c).getScaledTouchSlop();
        for (int i = 0; i < 3; i++) koi.add(new Koi(i));
        acq = new Acquario(dp);
        for (float[] q : plancton) { q[0] = rnd.nextFloat(); q[1] = rnd.nextFloat(); q[2] = rnd.nextFloat(); }
    }

    void imposta(List<Main.App> l, int entrata) {
        app = l;
        scrollY = 0;
        scivola = entrata * getWidth();
        invalidate();
    }

    // ------------------------------------------------------------ disposizione
    int colonne() { return scheda == null ? 5 : scheda.colonne; }
    float lato() { return (scheda == null ? 42 : scheda.latoIcona()) * dp; }
    boolean nomi() { return scheda == null || scheda.nomi; }
    float cella() { return getWidth() / (float) colonne(); }
    float altezzaRiga() { return lato() + (nomi() ? 22 : 12) * dp; }

    RectF rettangolo(int i) {
        float c = cella(), r = altezzaRiga(), ic = lato();
        int col = i % colonne(), riga = i / colonne();
        float cx = col * c + c / 2 + scivola;
        float bob = (float) Math.sin(t * 1.3 + i * 0.9) * 1.6f * dp;
        float top = riga * r + 6 * dp - scrollY + bob;
        return new RectF(cx - ic / 2, top, cx + ic / 2, top + ic);
    }

    // ------------------------------------------------------------ disegno
    @Override protected void onDraw(Canvas c) {
        long ora = System.nanoTime();
        float dt = ultimo == 0 ? 0.016f : Math.min(0.05f, (ora - ultimo) / 1e9f);
        ultimo = ora; t += dt;
        if (scroller.computeScrollOffset()) scrollY = scroller.getCurrY();
        scivola *= (float) Math.pow(0.0008, dt);           // rientro morbido dopo il cambio gruppo
        if (Math.abs(scivola) < 0.5f) scivola = 0;
        int righe = (app.size() + colonne() - 1) / colonne();
        maxScroll = Math.max(0, righe * altezzaRiga() + 4 * dp - getHeight());
        float w = getWidth(), h = getHeight();

        c.save();
        c.clipRect(0, 0, w, h);
        if (soloKoi) {
            acq.prepara(w, h);
            acq.disegna(c, dt, t);
        } else {
            switch (scheda == null ? "tenue" : scheda.sfondo) {
                case "acquario": acq.prepara(w, h); acq.disegna(c, dt, t); break;
                case "nero": break;
                case "griglia": griglia(c, w, h); break;
                case "colore": c.drawColor(scheda.colore); break;
                case "foto":
                    if (foto != null) {
                        float sc = Math.max(w / foto.getWidth(), h / foto.getHeight());
                        float fw = foto.getWidth() * sc, fh = foto.getHeight() * sc;
                        c.drawBitmap(foto, null, new RectF((w - fw) / 2, (h - fh) / 2, (w + fw) / 2, (h + fh) / 2), null);
                        c.drawColor(0x66000000);   // velo scuro: le icone restano leggibili
                    }
                    break;
                default: {   // "tenue": acquario attenuato dietro alle icone
                    int liv = c.saveLayerAlpha(0, 0, w, h, 70);
                    acq.prepara(w, h);
                    acq.disegna(c, dt, t);
                    c.restoreToCount(liv);
                }
            }
        }
        // onde
        p.setStyle(Paint.Style.STROKE);
        for (Iterator<float[]> it = onde.iterator(); it.hasNext(); ) {
            float[] o = it.next();
            o[2] += dt;
            if (o[2] > 1.4f) { it.remove(); continue; }
            for (int j = 0; j < 2; j++) {
                float e = o[2] - j * 0.25f;
                if (e <= 0) continue;
                p.setStrokeWidth(1.2f * dp); p.setColor(Main.AZ); p.setAlpha((int) (150 * (1 - e / 1.4f)));
                c.drawCircle(o[0], o[1], e * 46 * dp, p);
            }
        }
        // app come ninfee
        p.setStyle(Paint.Style.FILL);
        for (int i = 0; i < app.size(); i++) {
            RectF r = rettangolo(i);
            if (r.bottom < -20 * dp || r.top > h + 10 * dp) continue;
            p.setColor(0xFF000000); p.setAlpha(200);
            c.drawCircle(r.centerX(), r.centerY(), r.width() * 0.52f, p);
            Drawable d = asc.icona(app.get(i));
            d.setBounds((int) r.left, (int) r.top, (int) r.right, (int) r.bottom);
            d.draw(c);
            if (nomi()) {
                String n = TextUtils.ellipsize(app.get(i).nome, testo, cella() - 6 * dp, TextUtils.TruncateAt.END).toString();
                c.drawText(n, r.centerX(), r.bottom + 12 * dp, testo);
            }
        }
        // sfumature ai bordi
        p.setShader(new LinearGradient(0, 0, 0, 14 * dp, 0xFF000000, 0x00000000, Shader.TileMode.CLAMP));
        c.drawRect(0, 0, w, 14 * dp, p);
        p.setShader(new LinearGradient(0, h - 14 * dp, 0, h, 0x00000000, 0xFF000000, Shader.TileMode.CLAMP));
        c.drawRect(0, h - 14 * dp, w, h, p);
        p.setShader(null);
        if (app.isEmpty() && !soloKoi) {
            testo.setAlpha(140);
            c.drawText(L.t("— nessuna app —"), w / 2, h / 2, testo);
            testo.setAlpha(255);
        }
        c.restore();
        if (isShown() && hasWindowFocus() && !fermo) postInvalidateOnAnimation();
    }

    /** Sfondo "griglia neon": reticolo azzurro con orizzonte magenta in basso. */
    void griglia(Canvas c, float w, float h) {
        p.setStyle(Paint.Style.STROKE); p.setStrokeWidth(dp);
        p.setColor(Main.AZ); p.setAlpha(34);
        float passo = 26 * dp;
        for (float x = (w % passo) / 2; x < w; x += passo) c.drawLine(x, 0, x, h, p);
        for (float y = passo / 2; y < h; y += passo) c.drawLine(0, y, w, y, p);
        p.setColor(Acquario.MAG); p.setAlpha(90); p.setStrokeWidth(1.5f * dp);
        c.drawLine(0, h - 10 * dp, w, h - 10 * dp, p);
        p.setStyle(Paint.Style.FILL);
    }

    /** Fermo: coperto dal cassetto, non serve ridisegnarlo. */
    boolean fermo;
    void fermo(boolean f) { if (fermo == f) return; fermo = f; ultimo = 0; if (!f) invalidate(); }

    @Override public void onWindowFocusChanged(boolean f) { super.onWindowFocusChanged(f); ultimo = 0; if (f) invalidate(); }

    // ------------------------------------------------------------ tocco
    @Override public boolean onTouchEvent(MotionEvent e) {
        switch (e.getActionMasked()) {
            case MotionEvent.ACTION_DOWN:
                getParent().requestDisallowInterceptTouchEvent(true);
                scroller.forceFinished(true);
                x0 = xu = e.getX(); y0 = yu = e.getY(); t0 = e.getEventTime();
                scrollInizio = scrollY;
                trascina = false; lungo = false;
                premuta = appSotto(x0, y0);
                giu = true;
                if (premuta != null) postDelayed(pressioneLunga, ViewConfiguration.getLongPressTimeout());
                else postDelayed(pressioneAcqua, ViewConfiguration.getLongPressTimeout() + 100);
                return true;
            case MotionEvent.ACTION_MOVE: {
                float dx = e.getX() - x0, dy = e.getY() - y0;
                if (!trascina && Math.hypot(dx, dy) > slop) {
                    trascina = true; orizz = Math.abs(dx) > Math.abs(dy);
                    removeCallbacks(pressioneLunga); removeCallbacks(pressioneAcqua);
                }
                if (trascina && !orizz) {
                    scrollY = Math.max(0, Math.min(maxScroll, scrollY - (e.getY() - yu)));
                    for (Koi k : koi) k.y += (e.getY() - yu) * 0.15f;   // la corrente sposta i pesci
                }
                if (trascina && orizz) scivola = dx * 0.5f;
                xu = e.getX(); yu = e.getY();
                return true;
            }
            case MotionEvent.ACTION_UP: {
                removeCallbacks(pressioneLunga); removeCallbacks(pressioneAcqua); giu = false;
                float dx = e.getX() - x0;
                if (lungo) return true;
                if (trascina && orizz) {
                    if (Math.abs(dx) > 60 * dp) asc.cambiaGruppo(dx < 0 ? 1 : -1);
                } else if (trascina) {
                    // inerzia verticale
                    float v = (e.getY() - yu) / Math.max(1, e.getEventTime() - t0) * 1000f;
                    scroller.fling(0, (int) scrollY, 0, (int) -v * 2, 0, 0, 0, (int) maxScroll);
                } else if (premuta != null) {
                    onde.add(new float[]{x0, y0, 0});
                    asc.apri(premuta);
                } else {
                    // cibo per le koi
                    if (soloKoi) { acq.tocco(x0, y0); invalidate(); return true; }
                    onde.add(new float[]{x0, y0, 0});
                    ciboX = x0; ciboY = y0; ciboVita = 4f;
                    for (Koi k : koi) k.fame = 4f;
                }
                invalidate();
                return true;
            }
            case MotionEvent.ACTION_CANCEL:
                removeCallbacks(pressioneLunga); removeCallbacks(pressioneAcqua); giu = false;
                return true;
        }
        return super.onTouchEvent(e);
    }

    Main.App appSotto(float x, float y) {
        for (int i = 0; i < app.size(); i++) {
            RectF r = rettangolo(i);
            r.inset(-8 * dp, -6 * dp); r.bottom += 12 * dp;
            if (r.contains(x, y)) return app.get(i);
        }
        return null;
    }

    // ------------------------------------------------------------ le koi
    class Koi {
        float x, y, ang, vel, fase, tx, ty, lung, fame;
        final float[] macchie;        // posizioni lungo il corpo (0..1) delle macchie rosse
        final float[] raggi;
        final Path corpo = new Path();
        final Paint pc = new Paint(Paint.ANTI_ALIAS_FLAG), pr = new Paint(Paint.ANTI_ALIAS_FLAG),
                pa = new Paint(Paint.ANTI_ALIAS_FLAG), pf = new Paint(Paint.ANTI_ALIAS_FLAG);
        static final int N = 12;
        static final float[] PROF = {0.62f, 0.86f, 0.98f, 1f, 0.97f, 0.9f, 0.78f, 0.62f, 0.46f, 0.32f, 0.2f, 0.12f};
        final float[] sx = new float[N], sy = new float[N], sa = new float[N];

        Koi(int i) {
            lung = (40 + rnd.nextInt(16)) * dp;
            x = rnd.nextFloat() * 300 * dp; y = rnd.nextFloat() * 120 * dp;
            ang = rnd.nextFloat() * 6.28f; vel = 18 * dp; fase = rnd.nextFloat() * 6;
            int m = 2 + rnd.nextInt(2);
            macchie = new float[m]; raggi = new float[m];
            for (int j = 0; j < m; j++) { macchie[j] = 0.1f + rnd.nextFloat() * 0.55f; raggi[j] = 0.09f + rnd.nextFloat() * 0.07f; }
            pc.setColor(0xF2F1F1F4);
            pr.setColor(i == 1 ? Acquario.ARANCIO : Main.RO);       // una koi più arancio
            pa.setColor(Colori.alfa(Main.AZ, 0x30)); pa.setStyle(Paint.Style.STROKE); pa.setStrokeWidth(5 * dp);
            pf.setColor(0x99F1F1F4);
            nuovaMeta(300 * dp, 150 * dp);
        }

        void nuovaMeta(float w, float h) {
            tx = -30 * dp + rnd.nextFloat() * (w + 60 * dp);
            ty = 10 * dp + rnd.nextFloat() * Math.max(10, h - 20 * dp);
        }

        void muovi(float dt, float w, float h) {
            if (w <= 0) return;
            boolean affamata = fame > 0 && ciboVita > 0;
            if (fame > 0) fame -= dt;
            float gx = affamata ? ciboX : tx, gy = affamata ? ciboY : ty;
            float d = (float) Math.hypot(gx - x, gy - y);
            if (!affamata && d < 20 * dp) nuovaMeta(w, h);
            if (affamata && d < 10 * dp) { ciboVita = Math.min(ciboVita, 0.6f); fame = 0; onde.add(new float[]{x, y, 0.5f}); nuovaMeta(w, h); }
            float voluto = (float) Math.atan2(gy - y, gx - x);
            float diff = (float) Math.atan2(Math.sin(voluto - ang), Math.cos(voluto - ang));
            float girata = (affamata ? 2.4f : 0.9f) * dt;
            ang += Math.max(-girata, Math.min(girata, diff));
            float vv = (affamata ? 70 : 20) * dp;
            vel += (vv - vel) * Math.min(1, dt * 1.5f);
            x += Math.cos(ang) * vel * dt; y += Math.sin(ang) * vel * dt;
            fase += dt * (2.2f + vel / (12 * dp));
            // ai bordi: rientra
            if (x < -lung * 1.5f || x > w + lung * 1.5f || y < -lung || y > h + lung) nuovaMeta(w, h);
        }

        // --- stile ologramma
        float glitch, prossimoGlitch = 2 + rnd.nextFloat() * 4, sfarfallio = 1;
        final float[][] scia = new float[18][4];   // x, y, vita, dimensione
        int sciaI;
        final Path pinne = new Path(), coda = new Path();
        final Paint ph = new Paint(Paint.ANTI_ALIAS_FLAG);
        final int colA = Main.AZ, colB = Acquario.MAG;   // azzurro + magenta olografico

        void costruisci() {
            float a = ang + (float) Math.PI, px = x, py = y, seg = lung / (N - 1);
            for (int i = 0; i < N; i++) {
                float k = i / (float) (N - 1);
                float ond = (float) Math.sin(fase - i * 0.55f) * 0.28f * k * k;
                float ai = a + ond;
                if (i > 0) { px += Math.cos(ai) * seg; py += Math.sin(ai) * seg; }
                sx[i] = px; sy[i] = py; sa[i] = ai;
            }
            corpo.reset();
            for (int i = 0; i < N; i++) {
                float nx = (float) -Math.sin(sa[i]), ny = (float) Math.cos(sa[i]);
                float lx = sx[i] + nx * PROF[i] * larg(), ly = sy[i] + ny * PROF[i] * larg();
                if (i == 0) corpo.moveTo(lx, ly); else corpo.lineTo(lx, ly);
            }
            for (int i = N - 1; i >= 0; i--) {
                float nx = (float) -Math.sin(sa[i]), ny = (float) Math.cos(sa[i]);
                corpo.lineTo(sx[i] - nx * PROF[i] * larg(), sy[i] - ny * PROF[i] * larg());
            }
            float hx = (float) Math.cos(ang) * larg(), hy = (float) Math.sin(ang) * larg();
            corpo.quadTo(sx[0] + hx * 1.1f, sy[0] + hy * 1.1f, sx[0] + (float) -Math.sin(sa[0]) * PROF[0] * larg(), sy[0] + (float) Math.cos(sa[0]) * PROF[0] * larg());
            corpo.close();
            pinne.reset();
            for (int s = -1; s <= 1; s += 2) {
                float nx = (float) -Math.sin(sa[2]) * s, ny = (float) Math.cos(sa[2]) * s, L = larg();
                float fl = (float) Math.sin(fase * 0.8f) * 0.25f;
                pinne.moveTo(sx[2] + nx * L * 0.8f, sy[2] + ny * L * 0.8f);
                pinne.quadTo(sx[2] + nx * L * 2.3f, sy[2] + ny * L * 2.3f, sx[4] + nx * L * (2.0f + fl), sy[4] + ny * L * (2.0f + fl));
                pinne.lineTo(sx[3] + nx * L * 0.7f, sy[3] + ny * L * 0.7f);
                pinne.close();
            }
            int u = N - 1;
            float ca = sa[u], cl = lung * 0.34f, sp = 0.55f + (float) Math.sin(fase) * 0.12f;
            coda.reset();
            coda.moveTo(sx[u - 1], sy[u - 1]);
            coda.quadTo(sx[u] + (float) Math.cos(ca + sp) * cl * 0.6f, sy[u] + (float) Math.sin(ca + sp) * cl * 0.6f,
                    sx[u] + (float) Math.cos(ca + sp) * cl, sy[u] + (float) Math.sin(ca + sp) * cl);
            coda.lineTo(sx[u] + (float) Math.cos(ca) * cl * 0.5f, sy[u] + (float) Math.sin(ca) * cl * 0.5f);
            coda.lineTo(sx[u] + (float) Math.cos(ca - sp) * cl, sy[u] + (float) Math.sin(ca - sp) * cl);
            coda.quadTo(sx[u] + (float) Math.cos(ca - sp) * cl * 0.6f, sy[u] + (float) Math.sin(ca - sp) * cl * 0.6f, sx[u - 1], sy[u - 1]);
            coda.close();
        }

        float larg() { return lung * 0.135f; }

        void disegna(Canvas c) {
            costruisci();
            float dt = 0.016f;
            // glitch casuali
            prossimoGlitch -= dt;
            glitch = 0;
            if (glitch > 0) glitch -= dt;
            sfarfallio = 0.92f + 0.08f * (float) Math.sin(t * 2 + lung);
            // scia di pixel dietro la coda
            int u = N - 1;
            if (rnd.nextFloat() < 0.5f) {
                float[] q = scia[sciaI++ % scia.length];
                q[0] = sx[u] + (rnd.nextFloat() - 0.5f) * 6 * dp; q[1] = sy[u] + (rnd.nextFloat() - 0.5f) * 6 * dp;
                q[2] = 1; q[3] = (1 + rnd.nextInt(2)) * 1.4f * dp;
            }
            ph.setStyle(Paint.Style.FILL);
            for (float[] q : scia) {
                if (q[2] <= 0) continue;
                q[2] -= dt * 1.4f;
                ph.setColor(rnd.nextFloat() < 0.7f ? colA : colB);
                ph.setAlpha((int) (160 * Math.max(0, q[2]) * sfarfallio));
                c.drawRect(q[0], q[1], q[0] + q[3], q[1] + q[3], ph);
            }

            int fette = glitch > 0 ? 4 : 1;
            RectF lim = new RectF(); corpo.computeBounds(lim, true);
            lim.inset(-lung * 0.6f, -lung * 0.6f);
            float alto = lim.height() / fette;
            for (int f = 0; f < fette; f++) {
                c.save();
                if (fette > 1) {
                    c.clipRect(lim.left - 20 * dp, lim.top + f * alto, lim.right + 20 * dp, lim.top + (f + 1) * alto);
                    c.translate((rnd.nextFloat() - 0.5f) * 10 * dp, 0);
                }
                disegnaOlo(c);
                c.restore();
            }
        }

        void disegnaOlo(Canvas c) {
            int al = (int) (255 * sfarfallio);
            // aberrazione cromatica: contorni sdoppiati
            ph.setStyle(Paint.Style.STROKE); ph.setStrokeWidth(1f * dp);
            c.save(); c.translate(-1.6f * dp, 0); ph.setColor(colB); ph.setAlpha(al / 3); c.drawPath(corpo, ph); c.restore();
            c.save(); c.translate(1.6f * dp, 0); ph.setColor(colA); ph.setAlpha(al / 3); c.drawPath(corpo, ph); c.restore();
            // alone
            ph.setStrokeWidth(6 * dp); ph.setColor(colA); ph.setAlpha(al / 9); c.drawPath(corpo, ph);
            // corpo traslucido con sfumatura
            ph.setStyle(Paint.Style.FILL);
            ph.setShader(new LinearGradient(sx[0], sy[0], sx[N - 1], sy[N - 1], Colori.alfa(Main.AZ, 0x70), Colori.alfa(Acquario.MAG, 0x40), Shader.TileMode.CLAMP));
            ph.setAlpha(al); c.drawPath(corpo, ph);
            ph.setShader(null);
            ph.setColor(colA); ph.setAlpha(al / 4);
            c.drawPath(pinne, ph); c.drawPath(coda, ph);
            ph.setStyle(Paint.Style.STROKE); ph.setStrokeWidth(0.8f * dp); ph.setAlpha((int) (al * 0.8f));
            c.drawPath(pinne, ph); c.drawPath(coda, ph);
            // macchie "kohaku" digitali + rete + linee di scansione, dentro il corpo
            c.save();
            c.clipPath(corpo);
            ph.setStyle(Paint.Style.FILL);
            for (int j = 0; j < macchie.length; j++) {
                int i = Math.min(N - 1, Math.round(macchie[j] * (N - 1)));
                float off = (float) Math.sin(j * 2.3f) * larg() * 0.5f;
                ph.setColor(Main.RO); ph.setAlpha((int) (al * 0.55f));
                c.drawCircle(sx[i] + (float) -Math.sin(sa[i]) * off, sy[i] + (float) Math.cos(sa[i]) * off, raggi[j] * lung, ph);
            }
            ph.setStyle(Paint.Style.STROKE); ph.setStrokeWidth(0.7f * dp); ph.setColor(colA); ph.setAlpha(al / 3);
            for (int i = 1; i < N - 1; i++) {            // costole della rete
                float nx = (float) -Math.sin(sa[i]), ny = (float) Math.cos(sa[i]), L = larg() * 1.2f;
                c.drawLine(sx[i] + nx * L, sy[i] + ny * L, sx[i] - nx * L, sy[i] - ny * L, ph);
            }
            Path sp = new Path(); sp.moveTo(sx[0], sy[0]);
            for (int i = 1; i < N; i++) sp.lineTo(sx[i], sy[i]);
            c.drawPath(sp, ph);                            // spina
            RectF b = new RectF(); corpo.computeBounds(b, true);
            ph.setStrokeWidth(0.6f * dp); ph.setAlpha(al / 4);
            float off = (t * 14 * dp) % (3 * dp);
            for (float yy = b.top + off; yy < b.bottom; yy += 3 * dp) c.drawLine(b.left, yy, b.right, yy, ph);
            c.restore();
            // contorno al neon
            ph.setStyle(Paint.Style.STROKE); ph.setStrokeWidth(1.3f * dp); ph.setColor(colA); ph.setAlpha(al);
            c.drawPath(corpo, ph);
            // occhi luminosi
            ph.setStyle(Paint.Style.FILL); ph.setColor(0xFFFFFFFF); ph.setAlpha(al);
            float hx = (float) Math.cos(ang) * larg() * 0.35f, hy = (float) Math.sin(ang) * larg() * 0.35f;
            for (int s = -1; s <= 1; s += 2) {
                float nx = (float) -Math.sin(sa[0]) * s, ny = (float) Math.cos(sa[0]) * s;
                c.drawCircle(sx[0] + nx * larg() * 0.45f + hx, sy[0] + ny * larg() * 0.45f + hy, 1.1f * dp, ph);
            }
        }
    }
}
