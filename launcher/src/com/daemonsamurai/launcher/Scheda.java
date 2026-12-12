// Daemon Samurai Launcher · Copyright © 2026 Bjørn (Santa Apps)
// SPDX-License-Identifier: GPL-3.0-only
package com.daemonsamurai.launcher;

import org.json.JSONArray;
import org.json.JSONObject;

import java.util.ArrayList;
import java.util.List;

/** Una scheda del pannello app: nome, sfondo, quali app contiene e come le dispone. */
public class Scheda {
    static final String[] SFONDI = {"acquario", "tenue", "nero", "griglia", "colore", "foto"};
    static final String[] SFONDI_NOMI = {L.t("Acquario"), L.t("Acquario tenue"), L.t("Nero"), L.t("Griglia neon"), L.t("Colore"), L.t("Foto…")};
    static final String[] CONTENUTI = {"mano", "categoria", "usate"};
    static final String[] CONTENUTI_NOMI = {L.t("Scelte a mano"), L.t("Categoria"), L.t("Più usate")};
    static final String[] ORDINI = {"uso", "az", "mano"};
    static final String[] ORDINI_NOMI = {L.t("Più usate prima"), "A → Z", L.t("A mano")};
    static final String[] ICONE = {"S", "M", "L"};

    String id, nome;
    String sfondo = "tenue";
    int colore = 0xFF0A1A2A;
    String foto = "";               // content:// scelto dall'utente (permesso persistente)
    String contenuto = "mano";
    String categoria = "SOCIAL";
    List<String> app = new ArrayList<>();
    String ordine = "uso";
    int colonne = 5;
    String icone = "M";
    boolean nomi = true;

    Scheda(String id, String nome) { this.id = id; this.nome = nome; }

    static Scheda nuova(String nome) { return new Scheda("s" + Long.toString(System.nanoTime(), 36), nome); }

    float latoIcona() { return icone.equals("S") ? 34 : icone.equals("L") ? 52 : 42; }

    JSONObject json() {
        JSONObject o = new JSONObject();
        try {
            o.put("id", id).put("nome", nome).put("sfondo", sfondo).put("colore", colore).put("foto", foto)
                    .put("contenuto", contenuto).put("categoria", categoria).put("app", new JSONArray(app))
                    .put("ordine", ordine).put("colonne", colonne).put("icone", icone).put("nomi", nomi);
        } catch (Exception ignored) {}
        return o;
    }

    static Scheda da(JSONObject o) {
        Scheda s = new Scheda(o.optString("id", "s" + Long.toString(System.nanoTime(), 36)), o.optString("nome", L.t("SCHEDA")));
        s.sfondo = o.optString("sfondo", s.sfondo);
        s.colore = o.optInt("colore", s.colore);
        s.foto = o.optString("foto", "");
        s.contenuto = o.optString("contenuto", s.contenuto);
        s.categoria = o.optString("categoria", s.categoria);
        JSONArray a = o.optJSONArray("app");
        if (a != null) for (int i = 0; i < a.length(); i++) s.app.add(a.optString(i));
        s.ordine = o.optString("ordine", s.ordine);
        s.colonne = Math.max(3, Math.min(6, o.optInt("colonne", 5)));
        s.icone = o.optString("icone", "M");
        s.nomi = o.optBoolean("nomi", true);
        return s;
    }

    static int indice(String[] l, String v) { for (int i = 0; i < l.length; i++) if (l[i].equals(v)) return i; return 0; }
}
