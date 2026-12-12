// Daemon Samurai Launcher · Copyright © 2026 Bjørn (Santa Apps)
// SPDX-License-Identifier: GPL-3.0-only
package com.daemonsamurai.launcher;

import android.content.Context;
import android.graphics.*;
import android.os.Handler;
import android.os.Looper;
import android.view.*;

import java.util.*;

/**
 * Home a blocchi: griglia COLS × ROWS, ogni figlio occupa un rettangolo di celle (Blocco).
 * Pressione lunga su un blocco → modalità modifica: si trascinano i blocchi (gli altri si spostano
 * animati per fare posto), si ridimensionano dalla maniglia gialla, si tolgono con la ✕ rossa.
 */
public class Griglia extends ViewGroup {
    static final int COLS = 12, ROWS = 18;

    interface Ascoltatore {
        /** false se in quel punto la pressione lunga serve già a qualcos'altro (es. menu di un'app). */
        boolean puoEntrare(View blocco, float x, float y);
        void entrato();
        void togli(View blocco);
        void cambiato();
        void impostazioni(View blocco);
        /** Un'icona è stata lasciata sopra un'altra icona o una cartella. */
        void unisci(View icona, View sopra);
        /** Blocco tenuto fermo sul bordo: va nella pagina accanto (-1 a sinistra, 1 a destra). */
        void oltre(View blocco, int verso);
    }

    static class Blocco extends ViewGroup.LayoutParams {
        final String id; int c, r, w, h; int minW = 1, minH = 1;
        Blocco(String id, int c, int r, int w, int h) { super(-1, -1); this.id = id; this.c = c; this.r = r; this.w = w; this.h = h; }
        boolean tocca(int c2, int r2, int w2, int h2) { return c < c2 + w2 && c2 < c + w && r < r2 + h2 && r2 < r + h; }
    }

    final float dp;
    final int gap;
    Ascoltatore asc;
    boolean modifica;
    float cw, ch;

    final Paint pPunti = new Paint(Paint.ANTI_ALIAS_FLAG), pBordo = new Paint(Paint.ANTI_ALIAS_FLAG),
            pX = new Paint(Paint.ANTI_ALIAS_FLAG), pMan = new Paint(Paint.ANTI_ALIAS_FLAG), pMeta = new Paint(Paint.ANTI_ALIAS_FLAG);

    public Griglia(Context ctx, float dp) {
        super(ctx);
        this.dp = dp;
        gap = Math.round(8 * dp);
        setWillNotDraw(false);
        setClipChildren(false);
        pPunti.setColor(Colori.alfa(Main.AZ, 0x66));
        pBordo.setStyle(Paint.Style.STROKE); pBordo.setStrokeWidth(2 * dp); pBordo.setColor(Colori.alfa(Main.AZ, 0xCC));
        pBordo.setPathEffect(new DashPathEffect(new float[]{8 * dp, 5 * dp}, 0));
        pX.setStrokeWidth(2.4f * dp); pX.setStrokeCap(Paint.Cap.ROUND);
        pMan.setColor(Main.GI);
        pMeta.setColor(Colori.alfa(Main.GI, 0x26));
    }

    final Paint pUnione = new Paint(Paint.ANTI_ALIAS_FLAG);
    { pUnione.setColor(Colori.alfa(Main.GI, 0x80)); }
    View unione;   // icona o cartella sotto quella trascinata

    static boolean icona(Blocco p) { return p.id.startsWith("i:"); }

    /** Icona o cartella (nella posizione di prima del gesto) sotto il centro di quella trascinata. */
    int bordo;   // lato su cui è fermo il dito mentre trascina
    final Runnable oltre = this::passaOltre;

    void passaOltre() {
        View v = preso; int d = bordo;
        bordo = 0;
        if (v == null || d == 0 || asc == null) return;
        preso = null; unione = null;
        ripristina(foto);
        v.animate().cancel();
        v.setScaleX(1); v.setScaleY(1); v.setTranslationX(0); v.setTranslationY(0);
        requestLayout(); invalidate();
        performHapticFeedback(HapticFeedbackConstants.LONG_PRESS);
        asc.oltre(v, d);
    }

    void guardaBordo(float x) {
        int d = preso == null ? 0 : x < 14 * dp ? -1 : x > getWidth() - 14 * dp ? 1 : 0;
        if (d == bordo) return;
        bordo = d;
        h.removeCallbacks(oltre);
        if (d != 0) h.postDelayed(oltre, 550);
    }

    View cercaUnione() {
        if (!icona(b(preso))) return null;
        float x = prendiX + preso.getWidth() / 2f, y = prendiY + preso.getHeight() / 2f;
        for (Map.Entry<View, int[]> en : foto.entrySet()) {
            View v = en.getKey();
            if (v == preso || !(icona(b(v)) || b(v).id.startsWith("f:"))) continue;
            int[] a = en.getValue();
            float L = a[0] * cw, T = a[1] * ch, w = a[2] * cw, hh = a[3] * ch;
            if (x > L + w * 0.18f && x < L + w * 0.82f && y > T + hh * 0.18f && y < T + hh * 0.82f) return v;
        }
        return null;
    }

    /** Comandi di modifica più piccoli sui blocchi piccoli (icone, cartelle). */
    float scala(View v) { return v.getWidth() < 90 * dp ? 0.75f : 1f; }

    Runnable comando;   // ✕ o ⚙ sotto il dito: parte solo alzandolo senza averlo mosso
    float cx0, cy0;

    Blocco b(View v) { return (Blocco) v.getLayoutParams(); }

    View trova(String id) {
        for (int i = 0; i < getChildCount(); i++) if (b(getChildAt(i)).id.equals(id)) return getChildAt(i);
        return null;
    }

    // ------------------------------------------------------------ misura e posizione
    @Override protected void onMeasure(int ws, int hs) {
        int w = MeasureSpec.getSize(ws), h = MeasureSpec.getSize(hs);
        setMeasuredDimension(w, h);
        cw = w / (float) COLS; ch = h / (float) ROWS;
        for (int i = 0; i < getChildCount(); i++) {
            View v = getChildAt(i);
            Rect r = rett(b(v));
            v.measure(MeasureSpec.makeMeasureSpec(r.width(), MeasureSpec.EXACTLY), MeasureSpec.makeMeasureSpec(r.height(), MeasureSpec.EXACTLY));
        }
    }

    Rect rett(Blocco p) {
        int l = Math.round(p.c * cw + (p.c > 0 ? gap / 2f : 0));
        int r = Math.round((p.c + p.w) * cw - (p.c + p.w < COLS ? gap / 2f : 0));
        int t = Math.round(p.r * ch);
        int bt = Math.round((p.r + p.h) * ch - gap);
        return new Rect(l, t, r, Math.max(t + 1, bt));
    }

    boolean anima;   // al prossimo layout i blocchi spostati scivolano dalla vecchia posizione

    @Override protected void onLayout(boolean changed, int l, int t, int r, int bo) {
        for (int i = 0; i < getChildCount(); i++) {
            View v = getChildAt(i);
            Rect q = rett(b(v));
            int ox = v.getLeft(), oy = v.getTop();
            boolean cera = v.getWidth() > 0;
            v.layout(q.left, q.top, q.right, q.bottom);
            if (v == preso) {
                v.setTranslationX(prendiX - q.left); v.setTranslationY(prendiY - q.top);
            } else if (anima && cera && (ox != q.left || oy != q.top)) {
                v.animate().cancel();
                v.setTranslationX(v.getTranslationX() + ox - q.left);
                v.setTranslationY(v.getTranslationY() + oy - q.top);
                v.animate().translationX(0).translationY(0).setDuration(200).setUpdateListener(an -> invalidate()).start();
            }
        }
        anima = false;
    }

    // ------------------------------------------------------------ disegno della modalità modifica
    @Override protected void dispatchDraw(Canvas c) {
        if (modifica) {
            float r = 1.6f * dp;
            for (int i = 0; i <= COLS; i += 1) for (int j = 0; j <= ROWS; j++) c.drawCircle(Math.min(i * cw, getWidth() - r), j * ch, r, pPunti);
            if (preso != null || allarga != null) c.drawRect(rett(b(preso != null ? preso : allarga)), pMeta);
        }
        super.dispatchDraw(c);
        if (!modifica) return;
        if (unione != null) {   // qui si forma (o si riempie) una cartella
            Rect u = rett(b(unione));
            c.drawRoundRect(u.left, u.top, u.right, u.bottom, 10 * dp, 10 * dp, pUnione);
        }
        for (int i = 0; i < getChildCount(); i++) {
            View v = getChildAt(i);
            float L = v.getLeft() + v.getTranslationX(), T = v.getTop() + v.getTranslationY();
            float R = L + v.getWidth(), B = T + v.getHeight();
            c.drawRect(L + dp, T + dp, R - dp, B - dp, pBordo);
            float u = dp * scala(v), m = 9 * u;   // m = distanza del centro dall'angolo
            // ✕ rossa in alto a destra
            float xc = R - m, yc = T + m, k = 3.2f * u;
            pX.setStyle(Paint.Style.FILL); pX.setColor(Main.RO); c.drawCircle(xc, yc, 8 * u, pX);
            pX.setStyle(Paint.Style.STROKE); pX.setStrokeWidth(1.8f * u); pX.setColor(Color.BLACK);
            c.drawLine(xc - k, yc - k, xc + k, yc + k, pX); c.drawLine(xc - k, yc + k, xc + k, yc - k, pX);
            // ⚙ azzurra in alto a sinistra: impostazioni del blocco
            float gx2 = L + m, gy2 = T + m;
            pX.setStyle(Paint.Style.FILL); pX.setColor(Main.AZ); c.drawCircle(gx2, gy2, 8 * u, pX);
            pX.setColor(Color.BLACK); c.drawCircle(gx2, gy2, 3 * u, pX);
            pX.setStyle(Paint.Style.STROKE); pX.setStrokeWidth(1.5f * u);
            for (int a = 0; a < 8; a++) {
                double an = a * Math.PI / 4;
                c.drawLine(gx2 + (float) Math.cos(an) * 4 * u, gy2 + (float) Math.sin(an) * 4 * u,
                        gx2 + (float) Math.cos(an) * 6.3f * u, gy2 + (float) Math.sin(an) * 6.3f * u, pX);
            }
            // maniglia gialla in basso a destra
            Path p = new Path();
            p.moveTo(R - 2 * dp, B - 16 * u); p.lineTo(R - 2 * dp, B - 2 * dp); p.lineTo(R - 16 * u, B - 2 * dp); p.close();
            c.drawPath(p, pMan);
        }
    }

    // ------------------------------------------------------------ pressione lunga per entrare
    final Handler h = new Handler(Looper.getMainLooper());
    float gx, gy; View sotto;
    final Runnable lunga = () -> {
        if (modifica || sotto == null || asc == null || !asc.puoEntrare(sotto, gx, gy)) return;
        performHapticFeedback(HapticFeedbackConstants.LONG_PRESS);
        entra();
        // il dito è ancora giù: il blocco si può già trascinare
        foto = fotografa();
        preso = sotto; sotto.bringToFront();
        dx0 = gx - sotto.getLeft(); dy0 = gy - sotto.getTop();
        prendiX = sotto.getLeft(); prendiY = sotto.getTop();
        sotto.animate().scaleX(1.03f).scaleY(1.03f).setDuration(120).start();
        getParent().requestDisallowInterceptTouchEvent(true);
    };

    void entra() {
        if (modifica) return;
        modifica = true;
        long now = android.os.SystemClock.uptimeMillis();
        MotionEvent cancel = MotionEvent.obtain(now, now, MotionEvent.ACTION_CANCEL, 0, 0, 0);
        for (int i = 0; i < getChildCount(); i++) getChildAt(i).dispatchTouchEvent(cancel);
        cancel.recycle();
        if (asc != null) asc.entrato();
        invalidate();
    }

    void esci() {
        if (!modifica) return;
        modifica = false; preso = null; allarga = null; unione = null;
        invalidate();
    }

    @Override public boolean dispatchTouchEvent(MotionEvent e) {
        if (!modifica) {
            switch (e.getActionMasked()) {
                case MotionEvent.ACTION_DOWN:
                    gx = e.getX(); gy = e.getY(); sotto = figlio(gx, gy);
                    h.removeCallbacks(lunga);
                    if (sotto != null) h.postDelayed(lunga, 550);
                    break;
                case MotionEvent.ACTION_MOVE:
                    if (Math.hypot(e.getX() - gx, e.getY() - gy) > 10 * dp) h.removeCallbacks(lunga);
                    break;
                case MotionEvent.ACTION_UP: case MotionEvent.ACTION_CANCEL:
                    h.removeCallbacks(lunga);
                    break;
            }
        }
        return super.dispatchTouchEvent(e);
    }

    View figlio(float x, float y) {
        for (int i = getChildCount() - 1; i >= 0; i--) {
            View v = getChildAt(i);
            if (x >= v.getLeft() && x < v.getRight() && y >= v.getTop() && y < v.getBottom()) return v;
        }
        return null;
    }

    // ------------------------------------------------------------ trascinare / ridimensionare / togliere
    @Override public boolean onInterceptTouchEvent(MotionEvent e) { return modifica; }

    View preso, allarga;
    float prendiX, prendiY, dx0, dy0, sx, sy;
    int ow, oh;
    Map<View, int[]> foto;   // posizioni prima del gesto: si ripartono da lì a ogni passo

    Map<View, int[]> fotografa() {
        Map<View, int[]> m = new LinkedHashMap<>();
        for (int i = 0; i < getChildCount(); i++) { Blocco p = b(getChildAt(i)); m.put(getChildAt(i), new int[]{p.c, p.r, p.w, p.h}); }
        return m;
    }

    void ripristina(Map<View, int[]> m) {
        for (Map.Entry<View, int[]> en : m.entrySet()) { Blocco p = b(en.getKey()); int[] a = en.getValue(); p.c = a[0]; p.r = a[1]; p.w = a[2]; p.h = a[3]; }
    }

    /** Mette 'mosso' in (c,r,w,h); chi ci finisce sotto va nel posto libero più vicino (di solito si scambiano). */
    boolean sistema(View mosso, int c, int r, int w, int hh) {
        ripristina(foto);
        Blocco m = b(mosso);
        m.c = c; m.r = r; m.w = w; m.h = hh;
        List<Blocco> fermi = new ArrayList<>();
        fermi.add(m);
        List<View> daSpostare = new ArrayList<>();
        for (View v : foto.keySet()) {
            if (v == mosso) continue;
            Blocco p = b(v);
            if (m.tocca(p.c, p.r, p.w, p.h)) daSpostare.add(v); else fermi.add(p);
        }
        for (View v : daSpostare) {
            Blocco p = b(v);
            int bc = -1, br = -1; float bd = Float.MAX_VALUE;
            for (int rr = 0; rr + p.h <= ROWS; rr++) for (int cc = 0; cc + p.w <= COLS; cc++) {
                if (urta(cc, rr, p.w, p.h, fermi)) continue;
                float d = Math.abs(cc - p.c) * 2f + Math.abs(rr - p.r);
                if (d < bd) { bd = d; bc = cc; br = rr; }
            }
            if (bc < 0) return false;
            p.c = bc; p.r = br;
            fermi.add(p);
        }
        return true;
    }

    static boolean urta(int c, int r, int w, int h, List<Blocco> l) {
        for (Blocco q : l) if (q.tocca(c, r, w, h)) return true;
        return false;
    }

    static boolean buco(Blocco p, List<Blocco> l) {
        for (int r = 0; r + p.h <= ROWS; r++) for (int c = 0; c + p.w <= COLS; c++)
            if (!urta(c, r, p.w, p.h, l)) { p.c = c; p.r = r; return true; }
        return false;
    }

    /** Posto libero più vicino a (c, r), o null. */
    int[] postoVicino(int c, int r, int w, int hh) {
        List<Blocco> l = new ArrayList<>();
        for (int i = 0; i < getChildCount(); i++) l.add(b(getChildAt(i)));
        int[] m = null; float md = Float.MAX_VALUE;
        for (int rr = 0; rr + hh <= ROWS; rr++) for (int cc = 0; cc + w <= COLS; cc++) {
            float d = Math.abs(cc - c) + Math.abs(rr - r);
            if (d < md && !urta(cc, rr, w, hh, l)) { md = d; m = new int[]{cc, rr}; }
        }
        return m;
    }

    /** Spazio libero per un blocco nuovo w×h (null se non c'è). */
    int[] postoLibero(int w, int hh) {
        List<Blocco> l = new ArrayList<>();
        for (int i = 0; i < getChildCount(); i++) l.add(b(getChildAt(i)));
        for (int r = 0; r + hh <= ROWS; r++) for (int c = 0; c + w <= COLS; c++) if (!urta(c, r, w, hh, l)) return new int[]{c, r};
        return null;
    }

    @Override public boolean onTouchEvent(MotionEvent e) {
        if (!modifica) return super.onTouchEvent(e) || sotto != null;   // serve anche l'UP, per fermare la pressione lunga
        float x = e.getX(), y = e.getY();
        switch (e.getActionMasked()) {
            case MotionEvent.ACTION_DOWN: {
                View v = figlio(x, y);
                if (v == null) return true;
                foto = fotografa();
                boolean piccolo = scala(v) < 1;
                float zona = piccolo ? 16 * dp : 26 * dp, man = piccolo ? 18 * dp : 32 * dp;
                cx0 = x; cy0 = y; comando = null;
                if (asc != null && y < v.getTop() + zona) {
                    if (x > v.getRight() - zona) comando = () -> asc.togli(v);
                    else if (x < v.getLeft() + zona) comando = () -> asc.impostazioni(v);
                }
                if (x > v.getRight() - man && y > v.getBottom() - man) {
                    allarga = v; sx = x; sy = y;
                    ow = v.getWidth(); oh = v.getHeight();
                } else {
                    preso = v; v.bringToFront();
                    dx0 = x - v.getLeft(); dy0 = y - v.getTop();
                    prendiX = v.getLeft(); prendiY = v.getTop();
                    v.animate().scaleX(1.03f).scaleY(1.03f).setDuration(120).start();
                }
                getParent().requestDisallowInterceptTouchEvent(true);
                invalidate();
                return true;
            }
            case MotionEvent.ACTION_MOVE: {
                if (comando != null) {
                    if (Math.hypot(x - cx0, y - cy0) < 8 * dp) return true;
                    comando = null;   // si è mosso: voleva trascinare
                }
                guardaBordo(x);
                if (preso != null) {
                    Blocco p = b(preso);
                    prendiX = x - dx0; prendiY = y - dy0;
                    View u = cercaUnione();
                    if (u != null) {
                        if (unione == null) performHapticFeedback(HapticFeedbackConstants.CLOCK_TICK);
                        if (unione != u) { ripristina(foto); anima = true; requestLayout(); }
                        unione = u;
                        preso.setTranslationX(prendiX - preso.getLeft()); preso.setTranslationY(prendiY - preso.getTop());
                        invalidate();
                        return true;
                    }
                    unione = null;
                    int c = Math.max(0, Math.min(COLS - p.w, Math.round(prendiX / cw)));
                    int r = Math.max(0, Math.min(ROWS - p.h, Math.round(prendiY / ch)));
                    if (c != p.c || r != p.r) {
                        int[] prima = {p.c, p.r};
                        if (!sistema(preso, c, r, p.w, p.h)) sistema(preso, prima[0], prima[1], p.w, p.h);
                        anima = true; requestLayout();
                    }
                    preso.setTranslationX(prendiX - preso.getLeft()); preso.setTranslationY(prendiY - preso.getTop());
                    invalidate();
                } else if (allarga != null) {
                    Blocco p = b(allarga);
                    int w = Math.max(p.minW, Math.min(COLS - p.c, Math.round((ow + gap + x - sx) / cw)));
                    int hh = Math.max(p.minH, Math.min(ROWS - p.r, Math.round((oh + gap + y - sy) / ch)));
                    if (w != p.w || hh != p.h) {
                        int[] prima = {p.w, p.h};
                        if (!sistema(allarga, p.c, p.r, w, hh)) sistema(allarga, p.c, p.r, prima[0], prima[1]);
                        anima = true; requestLayout();
                    }
                    invalidate();
                }
                return true;
            }
            case MotionEvent.ACTION_UP: case MotionEvent.ACTION_CANCEL: {
                h.removeCallbacks(oltre); bordo = 0;
                Runnable fai = e.getActionMasked() == MotionEvent.ACTION_UP ? comando : null;
                comando = null;
                if (fai != null) {
                    if (preso != null) { preso.animate().cancel(); preso.setScaleX(1); preso.setScaleY(1); preso = null; }
                    allarga = null; unione = null;
                    invalidate();
                    fai.run();
                    return true;
                }
                if (preso != null && unione != null) {
                    View v = preso, u = unione;
                    preso = null; unione = null;
                    v.setScaleX(1); v.setScaleY(1); v.setTranslationX(0); v.setTranslationY(0);
                    requestLayout(); invalidate();
                    if (e.getActionMasked() == MotionEvent.ACTION_UP && asc != null) asc.unisci(v, u);
                    return true;
                }
                if (preso != null) {
                    View v = preso; preso = null;
                    Rect q = rett(b(v));
                    v.setTranslationX(prendiX - q.left); v.setTranslationY(prendiY - q.top);
                    v.animate().translationX(0).translationY(0).scaleX(1).scaleY(1).setDuration(180).setUpdateListener(an -> invalidate()).start();
                    if (asc != null) asc.cambiato();
                }
                if (allarga != null) { allarga = null; if (asc != null) asc.cambiato(); }
                invalidate();
                return true;
            }
        }
        return true;
    }
}
