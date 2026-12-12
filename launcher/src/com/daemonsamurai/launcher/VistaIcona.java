// Daemon Samurai Launcher · Copyright © 2026 Bjørn (Santa Apps)
// SPDX-License-Identifier: GPL-3.0-only
package com.daemonsamurai.launcher;

import android.content.Context;
import android.graphics.*;
import android.graphics.drawable.Drawable;
import android.text.TextPaint;
import android.text.TextUtils;
import android.view.View;

import java.util.ArrayList;
import java.util.List;

/** Icona libera della home (una app) o cartella (anteprima delle prime app): si adatta alla misura del blocco. */
public class VistaIcona extends View {
    final float dp;
    final boolean cartella;
    final String nome;          // "" = senza nome
    final List<Drawable> icone = new ArrayList<>();
    final Paint bordo = new Paint(Paint.ANTI_ALIAS_FLAG), fondo = new Paint(Paint.ANTI_ALIAS_FLAG);
    final TextPaint testo = new TextPaint(Paint.ANTI_ALIAS_FLAG);

    VistaIcona(Context c, float dp, Typeface f, boolean cartella, String nome, List<Drawable> da) {
        super(c);
        this.dp = dp; this.cartella = cartella; this.nome = nome;
        // copie proprie: la stessa icona è disegnata anche nel dock e nelle schede, con altre misure
        for (Drawable d : da) {
            Drawable.ConstantState cs = d.getConstantState();
            icone.add(cs != null ? cs.newDrawable(getResources()).mutate() : d);
        }
        testo.setTypeface(f); testo.setColor(Main.TESTO); testo.setTextAlign(Paint.Align.CENTER); testo.setTextSize(11 * dp);
        fondo.setColor(0xA60A1218);
        bordo.setStyle(Paint.Style.STROKE); bordo.setStrokeWidth(dp); bordo.setColor(Colori.alfa(Main.AZ, 0x88));
    }

    @Override protected void onDraw(Canvas c) {
        float w = getWidth(), h = getHeight();
        boolean conNome = !nome.isEmpty() && h >= 46 * dp;
        float sotto = conNome ? 17 * dp : 0;
        float lato = Math.max(1, Math.min(Math.min(w, h - sotto) - 4 * dp, 96 * dp));
        float x = (w - lato) / 2, y = (h - sotto - lato) / 2;
        if (!cartella) {
            if (!icone.isEmpty()) disegna(c, icone.get(0), x, y, lato);
        } else {
            float t = lato * 0.18f;
            Path p = new Path();   // stesso taglio d'angolo dei riquadri Daemon
            p.moveTo(x + t, y); p.lineTo(x + lato, y); p.lineTo(x + lato, y + lato - t);
            p.lineTo(x + lato - t, y + lato); p.lineTo(x, y + lato); p.lineTo(x, y + t); p.close();
            c.drawPath(p, fondo); c.drawPath(p, bordo);
            int n = lato > 70 * dp ? 3 : 2;
            float m = lato * 0.13f, g = lato * 0.06f, q = (lato - 2 * m - (n - 1) * g) / n;
            for (int i = 0; i < Math.min(icone.size(), n * n); i++)
                disegna(c, icone.get(i), x + m + (i % n) * (q + g), y + m + (i / n) * (q + g), q);
        }
        if (conNome) c.drawText(TextUtils.ellipsize(nome, testo, w, TextUtils.TruncateAt.END).toString(), w / 2, y + lato + 13 * dp, testo);
    }

    static void disegna(Canvas c, Drawable d, float x, float y, float lato) {
        d.setBounds(Math.round(x), Math.round(y), Math.round(x + lato), Math.round(y + lato));
        d.draw(c);
    }
}
