// Daemon Samurai Launcher · Copyright © 2026 Bjørn (Santa Apps)
// SPDX-License-Identifier: GPL-3.0-only
package com.daemonsamurai.launcher;

import android.app.AlertDialog;
import android.appwidget.AppWidgetProviderInfo;
import android.content.ComponentName;
import android.content.Intent;
import android.content.SharedPreferences;
import android.net.Uri;
import android.view.View;
import android.widget.LinearLayout;
import android.widget.Toast;

import org.json.JSONArray;
import org.json.JSONObject;

import java.io.*;
import java.nio.charset.StandardCharsets;
import java.text.SimpleDateFormat;
import java.util.*;

/** Salva e ripristina home, schede, cartelle, colori e impostazioni in un file JSON scelto dall'utente. */
class Backup {
    static final int RC_SALVA = 30, RC_APRI = 31, MAX = 4 << 20;
    static final String FIRMA = "daemon-samurai-launcher";
    /** Solo queste chiavi entrano ed escono, ognuna col suo tipo: restano fuori posizione, meteo scaricato e permessi. */
    static final String TESTI = "blocchi|schede|nascoste|transizione|ritorno|doppio_tocco|icone_pacchetto|icona_.+|nome_.+|agenda_app|meteo_app|mus_app|meteo_luogo|nav_[12]|dock_\\d|g_.+|ic_(?!nome_).+|cart_.+|asp_[cf]_.+",
            INTERI = "blocchi_col|dock_n|trans_vel|agenda_giorni|col_(principale|accento|evidenza)",
            SINO = "ic_nome_.+|doppio_(acqua|home)|meteo_pos|mus_barre|ora_(12h|samurai|meteo)|sfondo_tel", DECIMALI = "meteo_lat|meteo_lon";

    static boolean dopo;   // appena ripristinato: alla ricreazione si controllano i permessi

    final Main m;
    final Impostazioni imp;

    Backup(Main m, Impostazioni imp) { this.m = m; this.imp = imp; }

    View pagina() {
        LinearLayout c = imp.pagina(null, "BACKUP", false);
        voce(c, L.t("Salva un backup"), this::salva);
        voce(c, L.t("Ripristina un backup"), this::scegli);
        if (precedente().exists()) voce(c, L.t("Annulla l'ultimo ripristino"), () -> {
            try (InputStream in = new FileInputStream(precedente())) { applica(leggi(in), false); }
            catch (Exception e) { avviso(L.t("Non riesco a tornare indietro")); }
        });
        return (View) c.getParent();
    }

    void voce(LinearLayout c, String s, Runnable r) {
        LinearLayout.LayoutParams l = new LinearLayout.LayoutParams(-1, -2); l.topMargin = m.px(10);
        c.addView(imp.avvio.riquadro(s, "›", Main.GI, r), l);
    }

    File precedente() { return new File(m.getFilesDir(), "prima-del-ripristino.json"); }

    void avviso(String s) { Toast.makeText(m, s, Toast.LENGTH_LONG).show(); }

    // ------------------------------------------------------------ scelta del file
    void salva() {
        String nome = "daemon-samurai-" + new SimpleDateFormat("yyyy-MM-dd", Locale.ROOT).format(new Date()) + ".json";
        avvia(new Intent(Intent.ACTION_CREATE_DOCUMENT).addCategory(Intent.CATEGORY_OPENABLE).setType("application/json").putExtra(Intent.EXTRA_TITLE, nome), RC_SALVA);
    }

    void scegli() { avvia(new Intent(Intent.ACTION_OPEN_DOCUMENT).addCategory(Intent.CATEGORY_OPENABLE).setType("*/*"), RC_APRI); }

    void avvia(Intent i, int rc) {
        try { m.startActivityForResult(i, rc); } catch (Exception e) { avviso(L.t("Manca un'app per scegliere i file")); }
    }

    void scelto(int rc, Uri u) {
        if (rc == RC_SALVA) {
            try (OutputStream o = m.getContentResolver().openOutputStream(u, "wt")) {
                o.write(esporta().toString(1).getBytes(StandardCharsets.UTF_8));
                avviso(L.t("Backup salvato"));
            } catch (Exception e) { avviso(L.t("Backup non riuscito")); }
            return;
        }
        final JSONObject j;
        try (InputStream in = m.getContentResolver().openInputStream(u)) { j = leggi(in); }
        catch (Exception e) { avviso(L.t("Questo file non è un backup di Daemon Samurai")); return; }
        new AlertDialog.Builder(m, android.R.style.Theme_DeviceDefault_Dialog_Alert)
                .setTitle(L.t("Ripristinare il backup?"))
                .setMessage(L.t("Sostituisce la home e le impostazioni di adesso."))
                .setPositiveButton(L.t("Ripristina"), (d, w) -> applica(j, true))
                .setNegativeButton(L.t("Annulla"), null).show();
    }

    // ------------------------------------------------------------ contenuto
    JSONObject esporta() throws Exception {
        JSONObject dati = new JSONObject(), widget = new JSONObject();
        for (Map.Entry<String, ?> e : m.prefs.getAll().entrySet())
            if (nostra(e.getKey())) dati.put(e.getKey(), e.getValue() instanceof Float ? ((Float) e.getValue()).doubleValue() : e.getValue());
        // i numeri dei widget valgono solo su questa installazione: si salva anche di chi sono
        JSONArray b = new JSONArray(m.prefs.getString("blocchi", "[]"));
        for (int i = 0; i < b.length(); i++) {
            String id = b.getJSONObject(i).optString("id");
            AppWidgetProviderInfo info = id.startsWith("w:") ? m.awm.getAppWidgetInfo(Integer.parseInt(id.substring(2))) : null;
            if (info != null) widget.put(id, info.provider.flattenToString());
        }
        return new JSONObject().put("app", FIRMA).put("formato", 1).put("dati", dati).put("widget", widget);
    }

    static boolean nostra(String k) { return k.matches(TESTI) || k.matches(INTERI) || k.matches(SINO) || k.matches(DECIMALI); }

    /** Legge e controlla tutto prima di toccare qualcosa; eccezione se il file non va bene. */
    static JSONObject leggi(InputStream in) throws Exception {
        ByteArrayOutputStream o = new ByteArrayOutputStream();
        byte[] buf = new byte[16384];
        for (int n; (n = in.read(buf)) > 0; ) { o.write(buf, 0, n); if (o.size() > MAX) throw new IOException("troppo grande"); }
        JSONObject j = new JSONObject(o.toString("UTF-8"));
        if (!FIRMA.equals(j.optString("app")) || j.getInt("formato") != 1) throw new IOException("non è un backup");
        JSONObject d = j.getJSONObject("dati");
        new JSONArray(d.getString("blocchi"));
        new JSONArray(d.getString("schede"));
        return j;
    }

    void applica(JSONObject j, boolean conCopia) {
        try {
            JSONObject d = j.getJSONObject("dati"), w = j.optJSONObject("widget");
            Map<String, String> nuovi = new HashMap<>();   // vecchio id di un widget → id su questo telefono
            Set<String> mancano = new LinkedHashSet<>();
            JSONArray b = new JSONArray(d.getString("blocchi")), buoni = new JSONArray();
            int col = d.optInt("blocchi_col", 4);
            for (int i = 0; i < b.length(); i++) {
                JSONObject o = b.optJSONObject(i);
                if (o == null) continue;
                int c = o.optInt("c", -1), r = o.optInt("r", -1), l = o.optInt("w"), a = o.optInt("h");
                if (c < 0 || r < 0 || l < 1 || a < 1 || c + l > col || r + a > Griglia.ROWS) continue;
                String id = o.optString("id");
                if (id.startsWith("w:")) {
                    String n = widget(id, w == null ? null : ComponentName.unflattenFromString(w.optString(id)), mancano);
                    if (n == null) continue;
                    nuovi.put(id, n);
                    o.put("id", n);
                }
                buoni.put(o);
            }
            if (conCopia) try (OutputStream o = new FileOutputStream(precedente())) { o.write(esporta().toString().getBytes(StandardCharsets.UTF_8)); }
            SharedPreferences.Editor e = m.prefs.edit();
            for (String k : m.prefs.getAll().keySet()) if (nostra(k)) e.remove(k);
            for (Iterator<String> it = d.keys(); it.hasNext(); ) {
                String k = it.next(), q = k;
                if (k.startsWith("asp_")) { String v = nuovi.get(k.substring(6)); if (v != null) q = k.substring(0, 6) + v; }
                if (k.matches(SINO)) e.putBoolean(k, d.getBoolean(k));
                else if (k.matches(INTERI)) e.putInt(k, d.getInt(k));
                else if (k.matches(DECIMALI)) e.putFloat(k, (float) d.getDouble(k));
                else if (k.matches(TESTI)) e.putString(q, d.getString(k));
            }
            e.putString("blocchi", buoni.toString()).putInt("blocchi_col", col).remove("meteo16").remove("meteo_t");
            if (!e.commit()) throw new IOException("scrittura");
            if (!conCopia) precedente().delete();
            if (!mancano.isEmpty()) avviso(L.t("Widget da rimettere: ") + String.join(", ", mancano));
            dopo = true;
            m.recreate();
        } catch (Exception ex) { avviso(L.t("Ripristino non riuscito: non ho cambiato niente")); }
    }

    /** Widget del backup su questo telefono: lo stesso se c'è ancora, altrimenti uno nuovo; null se non si può. */
    String widget(String id, ComponentName di, Set<String> mancano) {
        if (di == null) return null;
        try {
            AppWidgetProviderInfo info = m.awm.getAppWidgetInfo(Integer.parseInt(id.substring(2)));
            if (info != null && info.provider.equals(di)) return id;
        } catch (NumberFormatException e) { return null; }
        int n = m.host.allocateAppWidgetId();
        try { if (m.awm.bindAppWidgetIdIfAllowed(n, di)) return "w:" + n; } catch (Exception ignored) {}
        m.host.deleteAppWidgetId(n);
        mancano.add(m.trova(di.getPackageName()) != null ? m.nomeDi(di.getPackageName()) : di.getPackageName());
        return null;
    }

    /** Home rifatta dopo un ripristino: se manca qualche permesso si va a quella pagina. */
    void ripristinato() {
        dopo = false;
        for (int k = 0; k < Avvio.VOCI.length; k++) if (!imp.avvio.ok(k) && (k != Avvio.SCHERMO || m.prefs.getString("doppio_tocco", "").equals("spegni"))) { imp.mostra(imp.avvio::permessi); return; }
    }
}
