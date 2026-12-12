// Daemon Samurai Launcher · Copyright © 2026 Bjørn (Santa Apps)
// SPDX-License-Identifier: GPL-3.0-only
package com.daemonsamurai.launcher;

import android.content.Intent;
import android.content.pm.PackageManager;
import android.content.pm.ResolveInfo;
import android.content.res.Resources;
import android.graphics.*;
import android.graphics.drawable.BitmapDrawable;
import android.graphics.drawable.Drawable;
import android.net.Uri;
import android.text.Editable;
import android.text.TextWatcher;
import android.util.Base64;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.widget.*;

import org.xmlpull.v1.XmlPullParser;
import org.xmlpull.v1.XmlPullParserFactory;

import java.io.ByteArrayOutputStream;
import java.io.InputStream;
import java.util.*;

/** Pacchetti di icone installati, nome e icona scelti per ogni app, app nascoste. */
class Icone {
    static final int RC_FOTO = 32;
    static final String ORIGINALI = "-";
    static final String[] AZIONI = {"com.novalauncher.THEME", "org.adw.launcher.THEMES"};

    static class Pacchetto {
        String pkg; Resources res;
        final Map<String, String> filtro = new HashMap<>();   // componente o pacchetto → nome del disegno
        final Set<String> disegni = new LinkedHashSet<>();

        Drawable disegno(String n) {
            if (n == null) return null;
            try {
                int id = res.getIdentifier(n, "drawable", pkg);
                if (id == 0) id = res.getIdentifier(n, "mipmap", pkg);
                return id == 0 ? null : res.getDrawable(id, null);
            } catch (Throwable e) { return null; }
        }

        String per(Main.App a) { String n = filtro.get(a.pkg + "/" + a.attivita); return n != null ? n : filtro.get(a.pkg); }
    }

    final Main m;
    final Impostazioni imp;
    final Map<String, Pacchetto> aperti = new HashMap<>();
    Pacchetto attivo;   // null = icone originali

    Icone(Main m, Impostazioni imp) { this.m = m; this.imp = imp; scegliAttivo(); }

    void scegliAttivo() {
        String p = m.prefs.getString("icone_pacchetto", Main.PACCHETTO_ICONE);
        attivo = p.equals(ORIGINALI) ? null : apri(p);
        if (attivo == null && !p.equals(ORIGINALI)) attivo = apri(Main.PACCHETTO_ICONE);   // pacchetto disinstallato
    }

    Pacchetto apri(String pkg) {
        Pacchetto q = aperti.get(pkg);
        if (q != null) return q;
        q = new Pacchetto();
        q.pkg = pkg;
        try {
            q.res = m.getPackageManager().getResourcesForApplication(pkg);
            int id = q.res.getIdentifier("appfilter", "xml", pkg);
            if (id != 0) leggi(q.res.getXml(id), q);
            else try (InputStream in = q.res.getAssets().open("appfilter.xml")) {
                XmlPullParser x = XmlPullParserFactory.newInstance().newPullParser();
                x.setInput(in, "UTF-8");
                leggi(x, q);
            }
        } catch (Exception e) { if (q.filtro.isEmpty()) return null; }
        aperti.put(pkg, q);
        return q;
    }

    static void leggi(XmlPullParser x, Pacchetto q) throws Exception {
        for (int e = x.getEventType(); e != XmlPullParser.END_DOCUMENT; e = x.next()) {
            if (e != XmlPullParser.START_TAG || !"item".equals(x.getName())) continue;
            String c = x.getAttributeValue(null, "component"), d = x.getAttributeValue(null, "drawable");
            if (c == null || d == null) continue;
            q.disegni.add(d);
            if (!c.startsWith("ComponentInfo{") || !c.endsWith("}")) continue;
            String comp = c.substring(14, c.length() - 1);
            q.filtro.putIfAbsent(comp, d);
            q.filtro.putIfAbsent(comp.split("/")[0], d);
        }
    }

    /** Pacchetti installati, il nostro per primo. */
    List<String> installati() {
        Set<String> s = new LinkedHashSet<>();
        PackageManager pm = m.getPackageManager();
        try { pm.getPackageInfo(Main.PACCHETTO_ICONE, 0); s.add(Main.PACCHETTO_ICONE); } catch (Exception ignored) {}
        for (String a : AZIONI) for (ResolveInfo r : pm.queryIntentActivities(new Intent(a), 0)) s.add(r.activityInfo.packageName);
        return new ArrayList<>(s);
    }

    String nome(String pkg) {
        if (pkg.equals(Main.PACCHETTO_ICONE)) return "Daemon Samurai";
        try { PackageManager pm = m.getPackageManager(); return pm.getApplicationInfo(pkg, 0).loadLabel(pm).toString(); } catch (Exception e) { return pkg; }
    }

    // ------------------------------------------------------------ icona di un'app
    /** pieno=false (cassetto): del pacchetto Daemon si usano solo le icone col logo vero. */
    Drawable di(Main.App a, boolean pieno) {
        Drawable d = scelta(m.prefs.getString("icona_" + a.pkg, ""));
        if (d != null) return d;
        if (!m.prefs.getString("icona_" + a.pkg, "").equals("orig") && attivo != null
                && (pieno || !attivo.pkg.equals(Main.PACCHETTO_ICONE) || m.loghiVeri.contains(a.pkg))) d = rifinisci(attivo, attivo.disegno(attivo.per(a)));
        return d != null ? d : originale(a);
    }

    Drawable originale(Main.App a) {
        try { return m.getPackageManager().getActivityIcon(a.cn()); } catch (Exception e) { return m.getPackageManager().getDefaultActivityIcon(); }
    }

    /** Le nostre si ritagliano a cerchio nel colore del tema; quelle degli altri restano come le ha fatte l'autore. */
    Drawable rifinisci(Pacchetto q, Drawable d) { return d != null && q.pkg.equals(Main.PACCHETTO_ICONE) ? m.tondo(d) : d; }

    /** "p:<pacchetto>/<disegno>" o "b:<immagine>"; null se non c'è o non si apre più. */
    Drawable scelta(String s) {
        try {
            if (s.startsWith("p:")) {
                int i = s.indexOf('/');
                Pacchetto q = apri(s.substring(2, i));
                return q == null ? null : rifinisci(q, q.disegno(s.substring(i + 1)));
            }
            if (s.startsWith("b:")) {
                byte[] b = Base64.decode(s.substring(2), Base64.NO_WRAP);
                Bitmap f = BitmapFactory.decodeByteArray(b, 0, b.length);
                return f == null ? null : new BitmapDrawable(m.getResources(), f);
            }
        } catch (Exception ignored) {}
        return null;
    }

    // ------------------------------------------------------------ pagine
    View pagina() {
        LinearLayout c = imp.pagina(null, L.t("ICONE"), false);
        imp.sezione(c, L.t("PACCHETTO"));
        List<String> l = installati();
        l.add(ORIGINALI);
        String ora = attivo == null ? ORIGINALI : attivo.pkg;
        for (String p : l) voce(c, p.equals(ORIGINALI) ? L.t("Originali") : nome(p), p.equals(ora) ? "✓" : "", () -> {
            m.prefs.edit().putString("icone_pacchetto", p).apply();
            scegliAttivo(); m.caricaApp(); imp.ricarica();
        });
        imp.sezione(c, "APP");
        imp.riga(c, L.t("Nome e icona"), "›", null, () -> imp.mostra(() -> imp.paginaUnaApp(L.t("NOME E ICONA"), false, k -> m.h.post(() -> apriApp(k)))));
        imp.riga(c, L.t("App nascoste"), m.nascoste.app.size() + "  ›", null, () -> imp.mostra(() -> imp.paginaAppScheda(m.nascoste)));
        return (View) c.getParent();
    }

    void voce(LinearLayout c, String s, String destra, Runnable r) {
        LinearLayout.LayoutParams l = new LinearLayout.LayoutParams(-1, -2); l.topMargin = m.px(10);
        c.addView(imp.avvio.riquadro(s, destra, destra.equals("✓") ? Main.AZ : Main.GI, r), l);
    }

    void apriApp(String pkg) { imp.mostra(() -> paginaApp(pkg)); }

    String inAttesa;   // app per cui si sta scegliendo una foto

    View paginaApp(String pkg) {
        Main.App a = m.trova(pkg);
        LinearLayout c = imp.pagina("APP", a == null ? "" : a.originale.toUpperCase(Main.IT), false);
        if (a == null) return (View) c.getParent();
        ImageView iv = new ImageView(m);
        iv.setImageDrawable(copia(m.icona(a)));
        LinearLayout.LayoutParams li = new LinearLayout.LayoutParams(m.px(84), m.px(84)); li.gravity = Gravity.CENTER_HORIZONTAL; li.topMargin = m.px(16);
        c.addView(iv, li);
        imp.sezione(c, L.t("NOME"));
        EditText n = new EditText(m);
        n.setText(a.nome); n.setTextColor(Main.TESTO); n.setTypeface(m.fBold); n.setTextSize(18); n.setSingleLine();
        n.setBackground(new Main.Pannello(m.dp)); n.setPadding(m.px(16), m.px(12), m.px(16), m.px(12));
        Runnable rifai = m::caricaApp;
        n.addTextChangedListener(new TextWatcher() {
            public void beforeTextChanged(CharSequence s, int x, int y, int z) {}
            public void onTextChanged(CharSequence s, int x, int y, int z) {}
            public void afterTextChanged(Editable e) {
                String t = e.toString().trim();
                if (t.isEmpty() || t.equals(a.originale)) m.prefs.edit().remove("nome_" + pkg).apply();
                else m.prefs.edit().putString("nome_" + pkg, t).apply();
                m.h.removeCallbacks(rifai); m.h.postDelayed(rifai, 500);   // non a ogni lettera
            }
        });
        c.addView(n, new LinearLayout.LayoutParams(-1, -2));
        imp.sezione(c, L.t("ICONA"));
        voce(c, L.t("Quella del pacchetto"), m.prefs.contains("icona_" + pkg) ? "" : "✓", () -> metti(pkg, null));
        voce(c, L.t("Originale"), m.prefs.getString("icona_" + pkg, "").equals("orig") ? "✓" : "", () -> metti(pkg, "orig"));
        for (String p : installati()) voce(c, L.t("Scegli da ") + nome(p), "›", () -> imp.mostra(() -> paginaDisegni(p, a)));
        voce(c, L.t("Una foto"), "›", () -> {
            inAttesa = pkg;
            try { m.startActivityForResult(new Intent(Intent.ACTION_OPEN_DOCUMENT).addCategory(Intent.CATEGORY_OPENABLE).setType("image/*"), RC_FOTO); } catch (Exception ignored) {}
        });
        return (View) c.getParent();
    }

    Drawable copia(Drawable d) { Drawable.ConstantState s = d.getConstantState(); return s == null ? d : s.newDrawable(m.getResources()).mutate(); }

    void metti(String pkg, String v) {
        if (v == null) m.prefs.edit().remove("icona_" + pkg).apply(); else m.prefs.edit().putString("icona_" + pkg, v).apply();
        m.caricaApp();
        imp.ricarica();
    }

    /** Foto scelta: ritagliata quadrata e salvata piccola, così entra anche nel backup. */
    void foto(Uri u) {
        String pkg = inAttesa;
        inAttesa = null;
        if (pkg == null) return;
        try {
            Bitmap f = ImageDecoder.decodeBitmap(ImageDecoder.createSource(m.getContentResolver(), u), (d, i, s) -> {
                d.setAllocator(ImageDecoder.ALLOCATOR_SOFTWARE);
                int l = Math.min(i.getSize().getWidth(), i.getSize().getHeight());
                d.setTargetSampleSize(Math.max(1, l / 384));
            });
            int l = Math.min(f.getWidth(), f.getHeight()), n = 192, x = (f.getWidth() - l) / 2, y = (f.getHeight() - l) / 2;
            Bitmap b = Bitmap.createBitmap(n, n, Bitmap.Config.ARGB_8888);
            Canvas c = new Canvas(b);
            Path p = new Path(); p.addCircle(n / 2f, n / 2f, n / 2f, Path.Direction.CW); c.clipPath(p);
            c.drawBitmap(f, new Rect(x, y, x + l, y + l), new Rect(0, 0, n, n), new Paint(Paint.FILTER_BITMAP_FLAG));
            ByteArrayOutputStream o = new ByteArrayOutputStream();
            b.compress(Bitmap.CompressFormat.PNG, 100, o);
            metti(pkg, "b:" + Base64.encodeToString(o.toByteArray(), Base64.NO_WRAP));
        } catch (Exception e) { Toast.makeText(m, L.t("Non riesco ad aprire questa immagine"), Toast.LENGTH_LONG).show(); }
    }

    static final int QUANTI = 160;

    View paginaDisegni(String p, Main.App a) {
        LinearLayout c = imp.pagina(L.t("ICONE"), nome(p).toUpperCase(Main.IT), false);
        Pacchetto q = apri(p);
        if (q == null) { imp.nota(c, L.t("Nessuna icona trovata.")); return (View) c.getParent(); }
        Impostazioni.Flusso gr = new Impostazioni.Flusso(m, 0);
        int lato = (m.getResources().getDisplayMetrics().widthPixels - m.px(40)) / 5;
        int[] giro = {0};
        java.util.function.Consumer<String> riempi = t -> {
            int mio = ++giro[0];
            gr.removeAllViews();
            String f = t.trim().toLowerCase(Locale.ROOT).replace(' ', '_');
            List<String> l = new ArrayList<>();
            String sua = q.per(a);
            if (f.isEmpty() && sua != null) l.add(sua);   // prima quella pensata per quest'app
            for (String d : q.disegni) { if (l.size() >= QUANTI) break; if (!d.equals(sua) && d.toLowerCase(Locale.ROOT).contains(f)) l.add(d); }
            new Thread(() -> {   // i disegni si aprono uno alla volta senza bloccare la pagina
                for (String d : l) {
                    if (mio != giro[0]) return;
                    Drawable g = rifinisci(q, q.disegno(d));
                    if (g == null) continue;
                    m.h.post(() -> {
                        if (mio != giro[0]) return;
                        FrameLayout v = new FrameLayout(m);
                        ImageView iv = new ImageView(m); iv.setImageDrawable(g);
                        v.addView(iv, new FrameLayout.LayoutParams(m.px(48), m.px(48), Gravity.CENTER));
                        v.setLayoutParams(new ViewGroup.LayoutParams(lato, lato));
                        v.setContentDescription(d);
                        v.setOnClickListener(x -> { m.prefs.edit().putString("icona_" + a.pkg, "p:" + p + "/" + d).apply(); m.caricaApp(); imp.indietro(); });
                        gr.addView(v, new ViewGroup.LayoutParams(lato, lato));
                    });
                }
            }).start();
        };
        c.addView(imp.campoCerca(L.t("Cerca un'icona"), "", riempi::accept));
        c.addView(gr);
        riempi.accept("");
        return (View) c.getParent();
    }
}
