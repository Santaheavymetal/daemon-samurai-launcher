// Daemon Samurai Launcher · Copyright © 2026 Bjørn (Santa Apps)
// SPDX-License-Identifier: GPL-3.0-only
package com.daemonsamurai.launcher;

import android.app.Application;
import android.content.Context;
import android.content.Intent;
import android.content.res.Resources;

import java.io.BufferedReader;
import java.io.InputStreamReader;
import java.util.HashMap;
import java.util.Locale;
import java.util.Map;

/** Lingua: i testi nel codice sono in italiano, le altre lingue stanno in assets/lingue/&lt;codice&gt;.txt. */
public class L extends Application {
    static final String[] CODICI = {"", "it", "en"};
    static final String[] NOMI = {"Automatica", "Italiano", "English"};
    static final String PROGETTO = "https://github.com/Santaheavymetal/daemon-samurai-launcher";
    static final String DONAZIONI = "https://ko-fi.com/santaheavymetal";
    private static final Map<String, String> TESTI = new HashMap<>();
    static String codice = "it";
    static Locale luogo = Locale.ITALY;

    /** Prima di ogni altra classe, così anche gli elenchi fissi nascono già tradotti. */
    @Override protected void attachBaseContext(Context c) {
        super.attachBaseContext(c);
        codice = voluta(c);
        Locale tel = Resources.getSystem().getConfiguration().getLocales().get(0);
        luogo = tel.getLanguage().equals(codice) ? tel : codice.equals("it") ? Locale.ITALY : new Locale(codice);
        if (codice.equals("it")) return;
        try (BufferedReader r = new BufferedReader(new InputStreamReader(c.getAssets().open("lingue/" + codice + ".txt"), "UTF-8"))) {
            for (String l; (l = r.readLine()) != null; ) {
                int i = l.indexOf(" = ");
                if (l.startsWith("#") || i < 0) continue;
                TESTI.put(l.substring(0, i).replace("\\n", "\n"), l.substring(i + 3).replace("\\n", "\n"));
            }
        } catch (Exception ignored) {}
    }

    /** Quella scelta nelle Impostazioni, altrimenti quella del telefono: italiano o inglese. */
    static String voluta(Context c) {
        String s = c.getSharedPreferences("ds", MODE_PRIVATE).getString("lingua", "");
        if (!s.isEmpty()) return s;
        return Resources.getSystem().getConfiguration().getLocales().get(0).getLanguage().equals("it") ? "it" : "en";
    }

    static String t(String s) { String v = TESTI.get(s); return v == null ? s : v; }

    static String[] t(String[] v) { String[] r = v.clone(); for (int i = 0; i < r.length; i++) r[i] = t(r[i]); return r; }

    static String app(int n) { return n + (codice.equals("it") || n == 1 ? " app" : " apps"); }

    static int scelta(Context c) {
        String s = c.getSharedPreferences("ds", MODE_PRIVATE).getString("lingua", "");
        for (int i = 1; i < CODICI.length; i++) if (CODICI[i].equals(s)) return i;
        return 0;
    }

    /** I testi si leggono una volta sola: per cambiare lingua il launcher si richiude e si riapre. */
    static void riparti(Context c) {
        c.startActivity(new Intent(c, Main.class).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_CLEAR_TASK));
        Runtime.getRuntime().exit(0);
    }
}
