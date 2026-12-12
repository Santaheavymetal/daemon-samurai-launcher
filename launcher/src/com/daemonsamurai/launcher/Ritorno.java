// Daemon Samurai Launcher · Copyright © 2026 Bjørn (Santa Apps)
// SPDX-License-Identifier: GPL-3.0-only
package com.daemonsamurai.launcher;

import android.view.View;
import android.view.ViewGroup;
import android.view.ViewPropertyAnimator;
import android.view.animation.DecelerateInterpolator;
import android.view.animation.OvershootInterpolator;

/** Come ricompare la home tornando da un'app o sbloccando il telefono. */
class Ritorno {
    static final String[] TIPI = {"niente", "dissolvi", "zoom", "lontano", "salita", "cascata", "molla", "accendi"};
    static final String[] NOMI = {L.t("Nessuna"), L.t("Dissolvenza"), L.t("Zoom avanti"), L.t("Zoom indietro"), L.t("Salita"), L.t("Cascata"), L.t("Molla"), L.t("Accensione")};

    final Main m;
    boolean fuori;   // la home è stata coperta: al rientro si anima

    Ritorno(Main m) { this.m = m; }

    String tipo() { return m.prefs.getString("ritorno", "cascata"); }

    void entra() {
        if (!fuori) return;
        fuori = false;
        ferma();
        if (m.griglia.modifica || m.impost.aperta()) return;
        long t = Math.round(m.pagine.durata * 1.3);
        View c = m.colonna;
        c.setPivotX(c.getWidth() / 2f); c.setPivotY(c.getHeight() / 2f);
        switch (tipo()) {
            case "niente": return;
            case "dissolvi": c.setAlpha(0); break;
            case "zoom": c.setAlpha(0); scala(c, 0.86f); break;
            case "lontano": c.setAlpha(0); scala(c, 1.16f); break;
            case "salita": c.setAlpha(0); c.setTranslationY(m.px(70)); break;
            case "accendi": c.setAlpha(0.3f); c.setScaleY(0.01f); break;   // come un vecchio schermo
            case "cascata": case "molla": blocchi(tipo().equals("molla"), t); return;
        }
        c.animate().alpha(1).scaleX(1).scaleY(1).translationY(0).setStartDelay(0).setDuration(t).setInterpolator(new DecelerateInterpolator(1.7f)).start();
    }

    static long ritardo(int riga, int colonna, long t) { return Math.round((riga * 14 + colonna * 5 / 3.0) * t / 310); }

    static void scala(View v, float s) { v.setScaleX(s); v.setScaleY(s); }

    /** Un riquadro dopo l'altro, dall'alto in basso. */
    void blocchi(boolean molla, long t) {
        Griglia g = m.griglia;
        for (int i = 0; i < g.getChildCount(); i++) {
            View v = g.getChildAt(i);
            Griglia.Blocco b = g.b(v);
            v.setPivotX(v.getWidth() / 2f); v.setPivotY(v.getHeight() / 2f);
            v.setAlpha(0);
            if (molla) scala(v, 0.6f); else v.setTranslationY(m.px(36));
            ViewPropertyAnimator a = v.animate().alpha(1).scaleX(1).scaleY(1).translationY(0).setStartDelay(ritardo(b.r, b.c, t)).setDuration(t);
            a.setInterpolator(molla ? new OvershootInterpolator(1.6f) : new DecelerateInterpolator(1.7f)).start();
        }
    }

    /** Tutto intero e al suo posto, anche se l'animazione è stata interrotta a metà. */
    void ferma() {
        intero(m.colonna);
        if (!m.griglia.modifica) for (int q = 0; q < m.pagine.getChildCount(); q++) {
            ViewGroup g = m.pagine.pagina(q);
            for (int i = 0; i < g.getChildCount(); i++) intero(g.getChildAt(i));
        }
    }

    static void intero(View v) {
        v.animate().cancel();
        v.animate().setStartDelay(0).setInterpolator(null);
        v.setAlpha(1); scala(v, 1); v.setTranslationX(0); v.setTranslationY(0);
    }
}
