// Daemon Samurai Launcher · Copyright © 2026 Bjørn (Santa Apps)
// SPDX-License-Identifier: GPL-3.0-only
package com.daemonsamurai.launcher;

import android.Manifest;
import android.app.AlertDialog;
import android.app.AppOpsManager;
import android.app.NotificationManager;
import android.app.role.RoleManager;
import android.content.ComponentName;
import android.content.Intent;
import android.content.pm.PackageManager;
import android.graphics.*;
import android.graphics.drawable.Drawable;
import android.net.Uri;
import android.provider.Settings;
import android.view.Gravity;
import android.view.View;
import android.widget.*;

/** Primo avvio (benvenuto, permessi, pronto) e pagina Permessi delle impostazioni. */
class Avvio {
    static final int POSIZIONE = 0, CALENDARIO = 1, NOTIFICHE = 2, USO = 3, MICROFONO = 4, SCHERMO = 5;
    static final String[] VOCI = {L.t("Posizione per il meteo"), L.t("Calendario per l'agenda"), L.t("Notifiche per musica e navigatore"),
            L.t("Uso delle app per ordinarle"), L.t("Microfono per le barre della musica"), L.t("Doppio tocco per spegnere lo schermo")};
    static final int RC_PERMESSO = 20, RC_HOME = 21;

    final Main m;
    final Impostazioni imp;
    int inAttesa = -1;   // permesso che si sta attivando in una pagina di Android

    Avvio(Main m, Impostazioni imp) { this.m = m; this.imp = imp; }

    void apri() { imp.mostra(this::benvenuto); }

    // ------------------------------------------------------------ stato e richiesta
    boolean ok(int k) {
        switch (k) {
            case POSIZIONE: return dato(Manifest.permission.ACCESS_COARSE_LOCATION);
            case CALENDARIO: return dato(Manifest.permission.READ_CALENDAR);
            case MICROFONO: return dato(Manifest.permission.RECORD_AUDIO);
            case SCHERMO: {
                String s = Settings.Secure.getString(m.getContentResolver(), Settings.Secure.ENABLED_ACCESSIBILITY_SERVICES);
                if (s != null) for (String q : s.split(":"))   // Android lo scrive sia per intero sia abbreviato
                    if (new ComponentName(m, Spegni.class).equals(ComponentName.unflattenFromString(q))) return true;
                return false;
            }
            case NOTIFICHE: return m.getSystemService(NotificationManager.class).isNotificationListenerAccessGranted(new ComponentName(m, Musica.class));
            default: return m.getSystemService(AppOpsManager.class).unsafeCheckOpNoThrow(AppOpsManager.OPSTR_GET_USAGE_STATS,
                    android.os.Process.myUid(), m.getPackageName()) == AppOpsManager.MODE_ALLOWED;
        }
    }

    boolean dato(String p) { return m.checkSelfPermission(p) == PackageManager.PERMISSION_GRANTED; }

    void chiedi(int k) {
        if (ok(k) && k != SCHERMO) { infoApp(); return; }   // già attivo: da lì si può togliere
        if (k == NOTIFICHE) {
            inAttesa = k;
            vai(new Intent(Settings.ACTION_NOTIFICATION_LISTENER_DETAIL_SETTINGS)
                    .putExtra(Settings.EXTRA_NOTIFICATION_LISTENER_COMPONENT_NAME, new ComponentName(m, Musica.class).flattenToString()),
                    new Intent(Settings.ACTION_NOTIFICATION_LISTENER_SETTINGS));
        } else if (k == SCHERMO) {
            inAttesa = k;
            vai(new Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS), new Intent(Settings.ACTION_SETTINGS));
        } else if (k == USO) {
            inAttesa = k;
            vai(new Intent(Settings.ACTION_USAGE_ACCESS_SETTINGS, Uri.parse("package:" + m.getPackageName())),
                    new Intent(Settings.ACTION_USAGE_ACCESS_SETTINGS));
        } else {
            String[] p = k == POSIZIONE ? new String[]{Manifest.permission.ACCESS_FINE_LOCATION, Manifest.permission.ACCESS_COARSE_LOCATION}
                    : new String[]{k == CALENDARIO ? Manifest.permission.READ_CALENDAR : Manifest.permission.RECORD_AUDIO};
            // rifiutato in modo definitivo: Android non mostra più la domanda, resta solo la pagina dell'app
            boolean chiesto = m.prefs.getBoolean("chiesto_" + k, false);
            if (chiesto && !m.shouldShowRequestPermissionRationale(p[p.length - 1])) { infoApp(); return; }
            m.prefs.edit().putBoolean("chiesto_" + k, true).apply();
            m.requestPermissions(p, RC_PERMESSO);
        }
    }

    void vai(Intent i, Intent riserva) {
        try { m.startActivity(i); }
        catch (Exception e) { try { m.startActivity(riserva); } catch (Exception ignored) { inAttesa = -1; } }
    }

    void infoApp() {
        vai(new Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS, Uri.parse("package:" + m.getPackageName())), new Intent(Settings.ACTION_SETTINGS));
    }

    /** Tornati da una pagina di Android: se il permesso manca ancora, forse Android l'ha bloccato (app fuori dal Play Store). */
    void tornato() {
        int k = inAttesa;
        inAttesa = -1;
        if (k == SCHERMO && ok(k) && m.prefs.getString("doppio_tocco", "").isEmpty()) {
            m.prefs.edit().putString("doppio_tocco", "spegni").apply();   // attivato dai permessi: il gesto parte subito
            if (imp.aperta()) imp.ricarica();
        }
        if (k < 0 || ok(k) || android.os.Build.VERSION.SDK_INT < 33) return;
        new AlertDialog.Builder(m, android.R.style.Theme_DeviceDefault_Dialog_Alert)
                .setTitle(L.t("Android l'ha bloccato?"))
                .setMessage(L.t("Apri le info dell'app, tocca ⋮ in alto e scegli «Consenti impostazioni con limitazioni». Poi riprova."))
                .setPositiveButton(L.t("Info app"), (d, w) -> infoApp())
                .setNegativeButton(L.t("Chiudi"), null).show();
    }

    void righePermessi(LinearLayout c) {
        for (int k = 0; k < VOCI.length; k++) {
            final int q = k;
            boolean si = ok(k);
            LinearLayout r = riquadro(VOCI[k], si ? "✓" : L.t("ATTIVA"), si ? Main.AZ : Main.GI, () -> chiedi(q));
            LinearLayout.LayoutParams l = new LinearLayout.LayoutParams(-1, -2); l.topMargin = m.px(10);
            c.addView(r, l);
        }
    }

    LinearLayout riquadro(String s, String destra, int colore, Runnable click) {
        LinearLayout r = new LinearLayout(m);
        r.setGravity(Gravity.CENTER_VERTICAL);
        r.setBackground(new Main.Pannello(m.dp));
        r.setPadding(m.px(16), m.px(18), m.px(16), m.px(18));
        r.addView(m.testo(s, 16, Main.TESTO, true), new LinearLayout.LayoutParams(0, -2, 1));
        TextView d = m.testo(destra, 13, colore, true);
        d.setPadding(m.px(12), 0, 0, 0);
        r.addView(d);
        r.setOnClickListener(v -> click.run());
        return r;
    }

    void privacy() {
        new AlertDialog.Builder(m, android.R.style.Theme_DeviceDefault_Dialog_Alert)
                .setTitle(L.t("Privacy"))
                .setMessage(L.t("Calendario, notifiche e uso delle app restano sul telefono. L'audio non viene registrato.\n\n")
                        + L.t("Per il meteo, le coordinate vanno a Open-Meteo e OpenStreetMap. Con una città scelta a mano la posizione non serve."))
                .setPositiveButton("Ok", null).show();
    }

    // ------------------------------------------------------------ pagine
    View benvenuto() {
        LinearLayout c = foglio();
        c.setGravity(Gravity.CENTER_HORIZONTAL);
        c.addView(new View(m), new LinearLayout.LayoutParams(-1, 0, 1));
        ImageView s = new ImageView(m);
        s.setImageResource(R.drawable.samurai); s.setColorFilter(Main.RO);
        c.addView(s, new LinearLayout.LayoutParams(m.px(190), m.px(190)));
        TextView t = m.testo("DAEMON SAMURAI", 27, Main.AZ, true);
        t.setLetterSpacing(0.1f); t.setGravity(Gravity.CENTER);
        LinearLayout.LayoutParams lt = new LinearLayout.LayoutParams(-1, -2); lt.topMargin = m.px(24);
        c.addView(t, lt);
        c.addView(new View(m), new LinearLayout.LayoutParams(-1, 0, 1.3f));
        bottone(c, L.t("INIZIA"), () -> imp.mostra(this::permessi));
        TextView r = voce(L.t("Ripristina un backup"), imp.backup::scegli);
        r.setGravity(Gravity.CENTER); r.setPadding(m.px(10), m.px(16), m.px(10), m.px(4));
        c.addView(r, new LinearLayout.LayoutParams(-1, -2));
        return c;
    }

    View permessi() {
        LinearLayout c = foglio();
        titolo(c, L.t("PERMESSI"));
        ScrollView sv = new ScrollView(m);
        LinearLayout l = new LinearLayout(m); l.setOrientation(LinearLayout.VERTICAL);
        righePermessi(l);
        l.addView(voce(L.t("Privacy"), this::privacy));
        sv.addView(l);
        c.addView(sv, new LinearLayout.LayoutParams(-1, 0, 1));
        bottone(c, L.t("AVANTI"), () -> imp.mostra(this::pronto));
        return c;
    }

    View pronto() {
        LinearLayout c = foglio();
        titolo(c, L.t("COME SI USA"));
        ScrollView sv = new ScrollView(m);
        LinearLayout l = new LinearLayout(m); l.setOrientation(LinearLayout.VERTICAL);
        for (String s : new String[]{L.t("Tieni premuto per spostare"), L.t("Icona su icona fa una cartella"), L.t("Scorri in su per tutte le app"), L.t("Tieni premuto l'acquario per le impostazioni")}) {
            LinearLayout r = new LinearLayout(m); r.setGravity(Gravity.CENTER_VERTICAL);
            r.setPadding(0, m.px(14), 0, m.px(14));
            TextView f = m.testo("›", 24, Main.GI, true); f.setPadding(0, 0, m.px(14), m.px(3));
            r.addView(f);
            r.addView(m.testo(s, 17, Main.TESTO, false), new LinearLayout.LayoutParams(0, -2, 1));
            l.addView(r);
        }
        sv.addView(l);
        c.addView(sv, new LinearLayout.LayoutParams(-1, 0, 1));
        RoleManager rm = m.getSystemService(RoleManager.class);
        if (rm.isRoleAvailable(RoleManager.ROLE_HOME) && !rm.isRoleHeld(RoleManager.ROLE_HOME)) {
            LinearLayout.LayoutParams lr = new LinearLayout.LayoutParams(-1, -2); lr.bottomMargin = m.px(14);
            c.addView(riquadro(L.t("Usala come home"), L.t("IMPOSTA"), Main.GI, () -> {
                try { m.startActivityForResult(rm.createRequestRoleIntent(RoleManager.ROLE_HOME), RC_HOME); }
                catch (Exception e) { vai(new Intent(Settings.ACTION_HOME_SETTINGS), new Intent(Settings.ACTION_SETTINGS)); }
            }), lr);
        }
        bottone(c, L.t("ENTRA"), imp::chiudi);
        return c;
    }

    /** Dalle impostazioni: gli stessi permessi, senza il resto della guida. */
    View paginaPermessi() {
        LinearLayout c = imp.pagina(null, L.t("PERMESSI"), false);
        righePermessi(c);
        c.addView(voce(L.t("Privacy"), this::privacy));
        return (View) c.getParent();
    }

    // ------------------------------------------------------------ pezzi
    LinearLayout foglio() {
        LinearLayout c = new LinearLayout(m);
        c.setOrientation(LinearLayout.VERTICAL);
        c.setPadding(m.px(22), m.px(24), m.px(22), m.px(22));
        return c;
    }

    void titolo(LinearLayout c, String s) {
        TextView t = m.testo(s, 24, Main.AZ, true);
        t.setLetterSpacing(0.12f); t.setPadding(0, m.px(10), 0, m.px(12));
        c.addView(t);
    }

    TextView voce(String s, Runnable click) {
        TextView t = m.testo(s, 14, Main.GRIGIO, false);
        t.setPadding(0, m.px(18), m.px(20), m.px(14));
        t.setOnClickListener(v -> click.run());
        return t;
    }

    void bottone(LinearLayout c, String s, Runnable click) {
        TextView b = m.testo(s, 16, Colori.sopra(Main.AZ), true);
        b.setGravity(Gravity.CENTER); b.setLetterSpacing(0.2f);
        b.setBackground(new Pieno(m.dp));
        b.setOnClickListener(v -> click.run());
        c.addView(b, new LinearLayout.LayoutParams(-1, m.px(54)));
    }

    /** Fondo azzurro pieno con gli angoli tagliati. */
    static class Pieno extends Drawable {
        final Paint p = new Paint(Paint.ANTI_ALIAS_FLAG); final float t;
        Pieno(float dp) { t = 12 * dp; p.setColor(Main.AZ); }
        @Override public void draw(Canvas c) {
            Rect r = getBounds(); Path q = new Path();
            q.moveTo(r.left + t, r.top); q.lineTo(r.right, r.top); q.lineTo(r.right, r.bottom - t);
            q.lineTo(r.right - t, r.bottom); q.lineTo(r.left, r.bottom); q.lineTo(r.left, r.top + t); q.close();
            c.drawPath(q, p);
        }
        @Override public void setAlpha(int a) {}
        @Override public void setColorFilter(ColorFilter f) {}
        @Override public int getOpacity() { return PixelFormat.TRANSLUCENT; }
    }
}
