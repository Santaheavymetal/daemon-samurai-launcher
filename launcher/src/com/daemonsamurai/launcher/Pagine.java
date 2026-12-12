// Daemon Samurai Launcher · Copyright © 2026 Bjørn (Santa Apps)
// SPDX-License-Identifier: GPL-3.0-only
package com.daemonsamurai.launcher;

import android.animation.ValueAnimator;
import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.view.*;
import android.view.animation.DecelerateInterpolator;

/** Le pagine della home affiancate: ogni figlio è una Griglia. Si cambia scorrendo di lato fuori dall'acquario. */
public class Pagine extends ViewGroup {
    static final int MAX = 8;
    final float dp;
    final int stacco, slop;       // stacco: quanto basta perché le pagine vicine restino fuori dallo schermo
    int ora;
    Runnable cambiata = () -> {};
    final Puntini puntini;

    public Pagine(Context c, float dp, int stacco) {
        super(c);
        this.dp = dp; this.stacco = stacco;
        slop = ViewConfiguration.get(c).getScaledTouchSlop();
        puntini = new Puntini(c);
        setClipChildren(false);
    }

    Griglia pagina(int i) { return (Griglia) getChildAt(i); }
    int passo() { return getWidth() + stacco; }

    @Override protected void onMeasure(int ws, int hs) {
        int w = MeasureSpec.getSize(ws), h = MeasureSpec.getSize(hs);
        setMeasuredDimension(w, h);
        for (int i = 0; i < getChildCount(); i++)
            getChildAt(i).measure(MeasureSpec.makeMeasureSpec(w, MeasureSpec.EXACTLY), MeasureSpec.makeMeasureSpec(h, MeasureSpec.EXACTLY));
    }

    @Override protected void onLayout(boolean ch, int l, int t, int r, int b) {
        for (int i = 0; i < getChildCount(); i++) getChildAt(i).layout(i * passo(), 0, i * passo() + getWidth(), getHeight());
        if (anim == null && !tira) ferma();
    }

    /** A riposo è visibile solo la pagina corrente: le altre non disegnano e non consumano. */
    void ferma() {
        scorri(ora * passo());
        for (int i = 0; i < getChildCount(); i++) getChildAt(i).setVisibility(i == ora ? VISIBLE : INVISIBLE);
        puntini.invalidate();
    }

    // ------------------------------------------------------------ transizioni
    static final String[] TRANSIZIONI = {"scorri", "dissolvi", "profondo", "cubo", "interno", "ventaglio", "zoom", "capovolgi", "pila", "onda", "cascata", "verticale"};
    static final String[] TRANSIZIONI_NOMI = {L.t("Scorrimento"), L.t("Dissolvenza"), L.t("Profondità"), L.t("Cubo"), L.t("Cubo interno"), L.t("Ventaglio"), "Zoom", L.t("Capovolta"), L.t("Pila"), L.t("Onda"), L.t("Cascata"), L.t("Verticale")};
    static final int[] DURATE = {160, 240, 380};
    String transizione = "scorri";
    int durata = 240;

    void scorri(int x) {
        setScrollX(x);
        if (getWidth() == 0) return;
        for (int i = 0; i < getChildCount(); i++) {
            float d = (i * passo() - x) / (float) passo();   // 0 = al centro, -1 uscita a sinistra, 1 a destra
            trasforma(getChildAt(i), Math.max(-1, Math.min(1, d)));
        }
    }

    /** Ogni effetto parte da zero: a riposo (d = 0) la pagina è sempre intera e al suo posto.
     *  Torna {x, y, scala, alfa, rotazione Y, perno x, perno y, z, rotazione}. */
    static float[] calcola(String tipo, float d, float w, float h, float stacco) {
        float k = Math.abs(d), tx = 0, ty = 0, tz = 0, scala = 1, alfa = 1, ry = 0, rz = 0, px = w / 2, py = h / 2;
        switch (tipo) {
            case "dissolvi": tx = -d * (w + stacco); alfa = Math.max(0, 1 - 2 * k); break;
            case "profondo": if (d > 0) { tx = -d * (w + stacco); scala = 1 - 0.22f * k; alfa = 1 - k; } break;
            case "cubo": px = d < 0 ? w : 0; ry = 90 * d; tx = -d * stacco; break;
            case "interno": px = d < 0 ? w : 0; ry = -70 * d; tx = -d * stacco; alfa = 1 - 0.5f * k; break;
            case "capovolgi": tx = -d * (w + stacco); ry = 180 * d; alfa = k < 0.5f ? 1 : 0; break;   // davanti e dietro dello stesso foglio
            case "pila": if (d > 0) { tx = -d * (w + stacco); scala = 1 - 0.1f * k; alfa = 1 - 0.85f * k; } else { rz = 5 * d; tz = 1; } break;
            case "verticale": tx = -d * (w + stacco); ty = d * h; alfa = 1 - 0.4f * k; break;
            case "ventaglio": py = h * 1.3f; rz = 24 * d; tx = -d * w * 0.35f; alfa = 1 - 0.6f * k; break;
            case "zoom": scala = 1 - 0.28f * Math.min(1, 2 * Math.min(k, 1 - k) + k * 0.4f); alfa = 1 - 0.5f * k; break;
        }
        return new float[]{tx, ty, scala, alfa, ry, px, py, tz, rz};
    }

    /** Onda e Cascata muovono anche i singoli riquadri, secondo la riga (0 in alto, 1 in basso): {x, y, alfa}. */
    static float[] sfalsamento(String tipo, float d, float riga, float w, float h) {
        float k = Math.abs(d);
        if (tipo.equals("onda")) return new float[]{d * w * 0.9f * (float) Math.sin(Math.PI * riga), 0, 1};
        if (tipo.equals("cascata")) return new float[]{0, k * (0.15f + riga) * h * 0.5f, Math.max(0, 1 - k * (1 + riga))};
        return new float[]{0, 0, 1};
    }

    void trasforma(View v, float d) {
        float[] q = calcola(transizione, d, getWidth(), getHeight(), stacco);
        sfalsa((Griglia) v, d);
        v.setPivotX(q[5]); v.setPivotY(q[6]);
        v.setCameraDistance(getWidth() * 9);
        v.setTranslationX(q[0]); v.setTranslationY(q[1]); v.setTranslationZ(q[7]);
        v.setScaleX(q[2]); v.setScaleY(q[2]); v.setAlpha(q[3]); v.setRotationY(q[4]); v.setRotation(q[8]);
    }

    boolean sfalsati;

    void sfalsa(Griglia g, float d) {
        boolean singoli = transizione.equals("onda") || transizione.equals("cascata");
        if (g.modifica || (!sfalsati && !singoli)) return;
        for (int i = 0; i < g.getChildCount(); i++) {
            View v = g.getChildAt(i);
            float[] q = sfalsamento(transizione, d, g.b(v).r / (float) Griglia.ROWS, getWidth(), getHeight());
            v.setTranslationX(q[0]); v.setTranslationY(q[1]); v.setAlpha(q[2]);
        }
        sfalsati = singoli || d != 0;
    }

    void scopri() { for (int i = 0; i < getChildCount(); i++) getChildAt(i).setVisibility(VISIBLE); }

    // ------------------------------------------------------------ cambio pagina
    ValueAnimator anim;

    void vai(int i, boolean morbido) {
        i = Math.max(0, Math.min(getChildCount() - 1, i));
        boolean altra = i != ora;
        ora = i;
        if (anim != null) { anim.removeAllListeners(); anim.cancel(); anim = null; }
        if (altra) cambiata.run();
        if (!morbido || getWidth() == 0 || getScrollX() == i * passo()) { ferma(); return; }
        scopri();
        anim = ValueAnimator.ofInt(getScrollX(), i * passo());
        anim.setDuration(durata);
        anim.setInterpolator(new DecelerateInterpolator(1.8f));
        anim.addUpdateListener(a -> { scorri((int) a.getAnimatedValue()); puntini.invalidate(); });
        anim.addListener(new android.animation.AnimatorListenerAdapter() {
            @Override public void onAnimationEnd(android.animation.Animator a) { anim = null; ferma(); }
        });
        anim.start();
    }

    // ------------------------------------------------------------ dito
    float x0, y0; int s0;
    boolean puo, tira;
    VelocityTracker vel;

    boolean puoPartire(float x, float y) {
        if (getChildCount() < 2) return false;
        Griglia g = pagina(ora);
        View v = g.figlio(x, y);
        // in modifica si scorre solo dal vuoto; sull'acquario lo scorrimento cambia scheda
        return v == null || (!g.modifica && !g.b(v).id.equals("app"));
    }

    boolean segui(MotionEvent e) {
        switch (e.getActionMasked()) {
            case MotionEvent.ACTION_DOWN:
                x0 = e.getX(); y0 = e.getY(); tira = false;
                if (vel != null) vel.recycle();
                vel = VelocityTracker.obtain(); vel.addMovement(e);
                if (anim != null) {   // toccata mentre scorre: la si riprende
                    anim.removeAllListeners(); anim.cancel(); anim = null;
                    s0 = getScrollX(); puo = tira = true;
                } else puo = puoPartire(x0, y0);
                break;
            case MotionEvent.ACTION_MOVE: {
                if (!puo) return false;
                vel.addMovement(e);
                float dx = e.getX() - x0, dy = e.getY() - y0;
                if (!tira) {
                    if (Math.abs(dy) > slop && Math.abs(dy) > Math.abs(dx)) { puo = false; return false; }
                    if (Math.abs(dx) <= slop || Math.abs(dx) < 1.5f * Math.abs(dy)) return false;
                    tira = true; x0 = e.getX(); dx = 0; s0 = getScrollX();
                    scopri();
                }
                int fine = (getChildCount() - 1) * passo();
                float s = s0 - dx;
                if (s < 0) s /= 3; else if (s > fine) s = fine + (s - fine) / 3;   // ai bordi fa resistenza
                scorri(Math.round(s));
                puntini.invalidate();
                break;
            }
            case MotionEvent.ACTION_UP: case MotionEvent.ACTION_CANCEL:
                if (tira) {
                    tira = false;
                    vel.addMovement(e); vel.computeCurrentVelocity(1000);
                    float v = e.getActionMasked() == MotionEvent.ACTION_UP ? vel.getXVelocity() : 0;
                    int i = Math.round(getScrollX() / (float) passo());
                    if (Math.abs(v) > 450 * dp) i = v < 0 ? (int) Math.ceil(getScrollX() / (double) passo()) : (int) Math.floor(getScrollX() / (double) passo());
                    vai(Math.max(ora - 1, Math.min(ora + 1, i)), true);
                }
                puo = false;
                break;
        }
        return tira;
    }

    @Override public boolean onInterceptTouchEvent(MotionEvent e) { return segui(e); }
    @Override public boolean onTouchEvent(MotionEvent e) {
        if (e.getActionMasked() != MotionEvent.ACTION_DOWN) segui(e);   // il DOWN è già passato da onIntercept
        return puo || tira;
    }

    /** Puntini sopra il dock; niente se la pagina è una sola. */
    class Puntini extends View {
        final Paint p = new Paint(Paint.ANTI_ALIAS_FLAG);
        Puntini(Context c) { super(c); }
        @Override protected void onDraw(Canvas c) {
            int n = Pagine.this.getChildCount();
            if (n < 2) return;
            float d = 13 * dp, x = getWidth() / 2f - (n - 1) * d / 2, pos = Pagine.this.getWidth() == 0 ? ora : Pagine.this.getScrollX() / (float) passo();
            for (int i = 0; i < n; i++) {
                float k = Math.max(0, 1 - Math.abs(pos - i));
                p.setColor(Colori.alfa(Main.AZ, Math.round(80 + 175 * k)));
                c.drawCircle(x + i * d, getHeight() / 2f, (1.8f + 1.1f * k) * dp, p);
            }
        }
    }
}
