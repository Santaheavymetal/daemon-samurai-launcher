// Daemon Samurai Launcher · Copyright © 2026 Bjørn (Santa Apps)
// SPDX-License-Identifier: GPL-3.0-only
package com.daemonsamurai.launcher;

import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;
import android.content.IntentFilter;
import android.graphics.*;
import android.media.audiofx.Visualizer;
import android.view.View;

public class Visualizzatore extends View {
    static final int BARRE = 28;
    final float[] livello = new float[BARRE], obiettivo = new float[BARRE];
    final Paint p = new Paint(Paint.ANTI_ALIAS_FLAG);
    final float dp;
    static final String LIVELLI = "com.daemonsamurai.launcher.LIVELLI";
    Visualizer vis;
    boolean suona, vero, ricevitore;
    long ultimo, datoEsterno;
    float t;
    final float[] esterno = new float[BARRE];

    final BroadcastReceiver ricevi = new BroadcastReceiver() {
        @Override public void onReceive(Context c, Intent i) {
            float[] bande = i.getFloatArrayExtra("bande");
            if (bande == null || bande.length < 2) return;
            for (int b = 0; b < BARRE; b++) {
                float x = b * (bande.length - 1) / (float) (BARRE - 1);
                int a = (int) x, z = Math.min(bande.length - 1, a + 1);
                float v = bande[a] + (bande[z] - bande[a]) * (x - a);
                esterno[b] = Math.max(0, Math.min(1, v));
            }
            datoEsterno = System.nanoTime();
            postInvalidateOnAnimation();
        }
    };

    @Override protected void onAttachedToWindow() {
        super.onAttachedToWindow();
        if (!ricevitore) {
            getContext().registerReceiver(ricevi, new IntentFilter(LIVELLI), Context.RECEIVER_EXPORTED);
            ricevitore = true;
        }
    }

    public Visualizzatore(Context c, float dp) { super(c); this.dp = dp; }

    /** Non chiede altezza: prende quella del riquadro (il FrameLayout la ripassa in un secondo giro). */
    @Override protected void onMeasure(int wm, int hm) {
        int hh = MeasureSpec.getMode(hm) == MeasureSpec.EXACTLY ? MeasureSpec.getSize(hm) : 0;
        setMeasuredDimension(MeasureSpec.getSize(wm), hh);
    }

    void suona(boolean s) {
        suona = s;
        if (s && vis == null) avvia();
        if (!s) ferma();
        invalidate();
    }

    void avvia() {
        try {
            vis = new Visualizer(0);
            vis.setEnabled(false);
            vis.setCaptureSize(Visualizer.getCaptureSizeRange()[0] * 2);
            vis.setDataCaptureListener(new Visualizer.OnDataCaptureListener() {
                public void onWaveFormDataCapture(Visualizer v, byte[] w, int r) {}
                public void onFftDataCapture(Visualizer v, byte[] f, int r) {
                    int n = f.length / 2;
                    boolean silenzio = true;
                    for (int b = 0; b < BARRE; b++) {
                        // bande logaritmiche: più dettaglio sui bassi
                        int i0 = (int) Math.max(1, Math.pow(n, b / (float) BARRE)), i1 = (int) Math.max(i0 + 1, Math.pow(n, (b + 1) / (float) BARRE));
                        float m = 0;
                        for (int i = i0; i < i1 && i < n; i++) {
                            float re = f[2 * i], im = f[2 * i + 1];
                            m = Math.max(m, (float) Math.hypot(re, im));
                        }
                        float val = (float) Math.min(1, Math.log10(1 + m) / 2.1);
                        obiettivo[b] = val;
                        if (val > 0.05f) silenzio = false;
                    }
                    vero = !silenzio;
                }
            }, Visualizer.getMaxCaptureRate(), false, true);
            vis.setEnabled(true);
        } catch (Throwable e) { vis = null; }
    }

    void ferma() {
        if (vis != null) { try { vis.setEnabled(false); vis.release(); } catch (Throwable ignored) {} vis = null; }
        vero = false;
    }

    @Override protected void onDetachedFromWindow() {
        super.onDetachedFromWindow();
        ferma();
        if (ricevitore) { try { getContext().unregisterReceiver(ricevi); } catch (Exception ignored) {} ricevitore = false; }
    }

    @Override protected void onDraw(Canvas c) {
        long ora = System.nanoTime();
        float dt = ultimo == 0 ? 0.016f : Math.min(0.05f, (ora - ultimo) / 1e9f);
        ultimo = ora; t += dt;
        float w = getWidth(), h = getHeight();
        float bw = w / BARRE;
        boolean attivo = false, daFuori = ora - datoEsterno < 400_000_000L;
        for (int b = 0; b < BARRE; b++) {
            float ob;
            if (daFuori) ob = esterno[b];
            else if (suona && vero) ob = obiettivo[b];
            else ob = 0;
            livello[b] += (ob - livello[b]) * Math.min(1, dt * (ob > livello[b] ? 18 : 6));
            if (livello[b] > 0.01f) attivo = true;
            float bh = livello[b] * h;
            p.setShader(new LinearGradient(0, h - bh, 0, h, Colori.alfa(Main.AZ, 0x10), Colori.alfa(Main.AZ, 0x55), Shader.TileMode.CLAMP));
            c.drawRect(b * bw + bw * 0.2f, h - bh, (b + 1) * bw - bw * 0.2f, h, p);
            p.setShader(null);
            p.setColor(Colori.alfa(Main.AZ, 0xAA));
            if (bh > 2 * dp) c.drawRect(b * bw + bw * 0.2f, h - bh, (b + 1) * bw - bw * 0.2f, h - bh + 1.5f * dp, p);
        }
        if ((suona || attivo || daFuori) && isShown() && hasWindowFocus()) postInvalidateOnAnimation();
        else ultimo = 0;
    }

    @Override public void onWindowFocusChanged(boolean f) { super.onWindowFocusChanged(f); if (f) invalidate(); }
}
