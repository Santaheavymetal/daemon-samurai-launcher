// Daemon Samurai Launcher · Copyright © 2026 Bjørn (Santa Apps)
// SPDX-License-Identifier: GPL-3.0-only
package com.daemonsamurai.launcher;

import android.app.AlertDialog;
import android.content.Intent;
import android.content.res.ColorStateList;
import android.graphics.Insets;
import android.graphics.drawable.GradientDrawable;
import android.net.Uri;
import android.text.Editable;
import android.text.InputType;
import android.text.TextWatcher;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.view.WindowInsets;
import android.widget.*;

import java.util.ArrayDeque;
import java.util.function.Consumer;
import java.util.function.IntConsumer;
import java.util.function.Supplier;

/** Schermate di impostazione disegnate in stile Daemon, sopra la home (niente librerie, niente Activity in più). */
public class Impostazioni {
    final Main m;
    final FrameLayout vista;
    /** Pagine aperte: ognuna si ricostruisce da capo (così torna aggiornata dopo una modifica). */
    final ArrayDeque<Supplier<View>> pile = new ArrayDeque<>();
    int padTop, padBottom;

    final Avvio avvio;
    final Colori colori;
    final Backup backup;
    final Icone icone;

    Impostazioni(Main m) {
        this.m = m;
        avvio = new Avvio(m, this);
        colori = new Colori(m, this);
        backup = new Backup(m, this);
        icone = new Icone(m, this);
        vista = new FrameLayout(m);
        vista.setBackgroundColor(0xFF030406);
        vista.setClickable(true);
        vista.setVisibility(View.GONE);
        vista.setOnApplyWindowInsetsListener((v, ins) -> {
            Insets s = ins.getInsets(WindowInsets.Type.systemBars() | WindowInsets.Type.ime());
            padTop = s.top; padBottom = s.bottom;
            v.setPadding(0, s.top, 0, s.bottom);
            return ins;
        });
    }

    boolean aperta() { return !pile.isEmpty(); }

    void mostra(Supplier<View> pagina) {
        pile.push(pagina);
        disegna(true);
    }

    void disegna(boolean entra) {
        vista.removeAllViews();
        if (pile.isEmpty()) { vista.setVisibility(View.GONE); m.ritorno.entra(); return; }
        View v = pile.peek().get();
        vista.addView(v, new FrameLayout.LayoutParams(-1, -1));
        vista.setVisibility(View.VISIBLE);
        if (entra) {
            v.setAlpha(0f); v.setTranslationX(m.px(30));
            v.animate().alpha(1f).translationX(0).setDuration(160).start();
        }
    }

    /** Rifà la pagina in cima mantenendo lo scorrimento. */
    void ricarica() {
        int y = 0;
        if (vista.getChildCount() > 0 && vista.getChildAt(0) instanceof ScrollView) y = vista.getChildAt(0).getScrollY();
        disegna(false);
        final int fy = y;
        if (vista.getChildCount() > 0) vista.getChildAt(0).post(() -> vista.getChildAt(0).scrollTo(0, fy));
    }

    /** Tornati da Android (permessi, home predefinita): la pagina aperta mostra lo stato nuovo. */
    void ripreso() { if (aperta()) ricarica(); avvio.tornato(); }

    void indietro() {
        if (pile.isEmpty()) return;
        pile.pop();
        m.nascondiTastieraDi(vista);
        disegna(false);
    }

    void chiudi() { pile.clear(); m.nascondiTastieraDi(vista); disegna(false); }

    // ------------------------------------------------------------ pagine
    void apriPrincipale() { if (!aperta()) mostra(this::principale); }

    void apriScheda(Scheda sc) { mostra(() -> paginaScheda(sc)); }

    View principale() {
        LinearLayout c = pagina(null, L.t("IMPOSTAZIONI"), true);
        donazione(c);
        sezione(c, "HOME");
        riga(c, L.t("Modifica blocchi"), "›", null, () -> { chiudi(); m.mostraModifica(true); });
        riga(c, L.t("Transizioni"), "›", null, () -> mostra(this::paginaTransizioni));
        riga(c, L.t("Doppio tocco"), "›", null, () -> mostra(this::paginaDoppio));
        sezione(c, L.t("SCHEDE"));
        for (Scheda sc : m.schede) riga(c, "≡   " + sc.nome.toUpperCase(Main.IT), "›", null, () -> apriScheda(sc));
        TextView nuova = m.testo(L.t("+ Nuova scheda"), 16, Main.GI, true);
        nuova.setPadding(0, m.px(10), 0, m.px(10));
        nuova.setOnClickListener(v -> {
            Scheda n = Scheda.nuova(L.t("Nuova"));
            m.schede.add(n);
            m.schedeCambiate();
            apriScheda(n);
        });
        c.addView(nuova);
        sezione(c, "DOCK");
        riga(c, L.t("App nel dock"), "›", null, () -> mostra(this::paginaDock));
        sezione(c, L.t("ASPETTO"));
        riga(c, L.t("Colori"), "›", null, () -> mostra(colori::pagina));
        riga(c, L.t("Icone"), "›", null, () -> mostra(icone::pagina));
        sezione(c, L.t("ALTRO"));
        riga(c, L.t("Permessi"), "›", null, () -> mostra(avvio::paginaPermessi));
        riga(c, "Backup", "›", null, () -> mostra(backup::pagina));
        riga(c, L.t("Guida"), "›", null, avvio::apri);
        riga(c, L.t("Lingua"), L.t(L.NOMI[L.scelta(m)]) + "  ›", null, () -> mostra(this::paginaLingua));
        sezione(c, "INFO");
        String ver = "";
        try { ver = m.getPackageManager().getPackageInfo(m.getPackageName(), 0).versionName; } catch (Exception ignored) {}
        riga(c, "Daemon Samurai Launcher", ver, null, null);
        riga(c, L.t("Domande e idee"), "›", null, () -> {
            try { m.startActivity(new Intent(Intent.ACTION_VIEW, Uri.parse(L.PROGETTO + "/discussions"))); } catch (Exception ignored) {}
        });
        return (View) c.getParent();
    }

    /** Riquadro in cima alle Impostazioni, mai un avviso a comparsa. */
    void donazione(LinearLayout c) {
        LinearLayout q = m.pannello(L.t("SOSTIENI IL PROGETTO"));
        TextView t = m.testo(L.t("Se ti piace il mio launcher, considera una donazione!"), 17, Main.TESTO, false);
        t.setPadding(0, m.px(8), 0, m.px(14));
        q.addView(t);
        avvio.bottone(q, L.t("DONA SU KO-FI"), () -> {
            try { m.startActivity(new Intent(Intent.ACTION_VIEW, Uri.parse(L.DONAZIONI))); } catch (Exception ignored) {}
        });
        LinearLayout.LayoutParams l = new LinearLayout.LayoutParams(-1, -2); l.topMargin = m.px(24);
        c.addView(q, l);
    }

    View paginaLingua() {
        LinearLayout c = pagina(null, L.t("LINGUA"), false);
        for (int i = 0; i < L.CODICI.length; i++) {
            String k = L.CODICI[i];
            riga(c, L.t(L.NOMI[i]), i == L.scelta(m) ? "✓" : "", null, () -> {
                m.prefs.edit().putString("lingua", k).commit();
                L.riparti(m);
            });
        }
        return (View) c.getParent();
    }

    View paginaTransizioni() {
        LinearLayout c = pagina("HOME", L.t("TRANSIZIONI"), false);
        sezione(c, L.t("VELOCITÀ"));
        chips(c, new String[]{L.t("Veloce"), L.t("Normale"), L.t("Lenta")}, m.prefs.getInt("trans_vel", 1), i -> {
            m.prefs.edit().putInt("trans_vel", i).apply();
            m.impostaTransizione(); ricarica();
        });
        sezione(c, L.t("TORNANDO ALLA HOME"));
        anteprime(c, Ritorno.TIPI, Ritorno.NOMI, m.ritorno.tipo(), true, k -> {
            m.prefs.edit().putString("ritorno", k).apply();
            m.ritorno.fuori = true;   // chiudendo le impostazioni si vede subito
            ricarica();
        });
        sezione(c, L.t("FRA LE PAGINE"));
        anteprime(c, Pagine.TRANSIZIONI, Pagine.TRANSIZIONI_NOMI, m.pagine.transizione, false, k -> {
            m.prefs.edit().putString("transizione", k).apply();
            m.impostaTransizione(); ricarica();
        });
        return (View) c.getParent();
    }

    void anteprime(LinearLayout c, String[] tipi, String[] nomi, String scelto, boolean ritorno, Consumer<String> cb) {
        int larg = (m.getResources().getDisplayMetrics().widthPixels - m.px(64)) / 3;
        Flusso f = new Flusso(m, m.px(12));
        for (int i = 0; i < tipi.length; i++) {
            final String k = tipi[i];
            boolean on = k.equals(scelto);
            LinearLayout v = new LinearLayout(m);
            v.setOrientation(LinearLayout.VERTICAL);
            v.addView(new Anteprima(m, m.dp, m.pagine, k, ritorno, on), new LinearLayout.LayoutParams(larg, Math.round(larg * 1.9f)));
            TextView n = m.testo(nomi[i], 13, on ? Main.GI : Main.TESTO, on);
            n.setGravity(Gravity.CENTER); n.setPadding(0, m.px(6), 0, m.px(4)); n.setSingleLine();
            v.addView(n, new LinearLayout.LayoutParams(larg, -2));
            v.setOnClickListener(x -> cb.accept(k));
            f.addView(v);
        }
        c.addView(f);
    }

    View paginaDoppio() {
        LinearLayout c = pagina("HOME", L.t("DOPPIO TOCCO"), false);
        String fa = m.prefs.getString("doppio_tocco", "");
        boolean app = !fa.isEmpty() && !fa.equals("spegni");
        String[] nomi = {L.t("Niente"), L.t("Spegni lo schermo"), app ? L.t("Apri ") + m.nomeDi(fa) : L.t("Apri un'app…")};
        int sel = fa.isEmpty() ? 0 : app ? 2 : 1;
        for (int i = 0; i < 3; i++) {
            final int k = i;
            LinearLayout.LayoutParams l = new LinearLayout.LayoutParams(-1, -2); l.topMargin = m.px(10);
            c.addView(avvio.riquadro(nomi[i], i == sel ? "✓" : "", Main.AZ, () -> {
                if (k == 2) { mostra(() -> paginaUnaApp(L.t("DOPPIO TOCCO"), true, x -> m.prefs.edit().putString("doppio_tocco", x).apply())); return; }
                m.prefs.edit().putString("doppio_tocco", k == 1 ? "spegni" : "").apply();
                ricarica();
                if (k == 1 && !avvio.ok(Avvio.SCHERMO)) avvio.chiedi(Avvio.SCHERMO);
            }), l);
        }
        if (!fa.isEmpty()) {
            sezione(c, L.t("DOVE"));
            interruttore(c, L.t("Anche sull'acquario"), m.prefs.getBoolean("doppio_acqua", true), v -> m.prefs.edit().putBoolean("doppio_acqua", v).apply());
            interruttore(c, L.t("Anche sul tasto Home"), m.prefs.getBoolean("doppio_home", false), v -> m.prefs.edit().putBoolean("doppio_home", v).apply());
        }
        if (android.os.Build.VERSION.SDK_INT >= 33 && avvio.ok(Avvio.SCHERMO)) {
            sezione(c, L.t("TENDINA"));
            riga(c, L.t("Aggiungi il pulsante Spegni schermo"), "›", null, () -> m.getSystemService(android.app.StatusBarManager.class).requestAddTileService(
                    new android.content.ComponentName(m, Tessera.class), m.getString(R.string.tessera_nome),
                    android.graphics.drawable.Icon.createWithResource(m, R.drawable.ic_moon), m.getMainExecutor(), x -> {}));
        }
        return (View) c.getParent();
    }

    View paginaDock() {
        LinearLayout c = pagina("HOME", "DOCK", false);
        sezione(c, L.t("QUANTE APP"));
        chips(c, new String[]{" 3 ", " 4 ", " 5 ", " 6 "}, m.nDock() - 3,
                i -> { m.prefs.edit().putInt("dock_n", i + 3).apply(); m.disegnaDock(); ricarica(); });
        sezione(c, "APP");
        for (int k = 0; k < m.nDock(); k++) {
            final int pos = k;
            riga(c, L.t("Posto ") + (k + 1), m.nomeDi(m.vocDock(k)) + "  ›", null, () -> m.scegliDock(pos));
        }
        TextView rip = m.testo(L.t("Ripristina il dock"), 16, Main.RO, true);
        rip.setPadding(0, m.px(14), 0, m.px(10));
        rip.setOnClickListener(v -> new AlertDialog.Builder(m, android.R.style.Theme_DeviceDefault_Dialog_Alert)
                .setMessage(L.t("Rimetto le app di partenza nel dock?"))
                .setPositiveButton(L.t("Ripristina"), (d, w) -> {
                    android.content.SharedPreferences.Editor e = m.prefs.edit().remove("dock_n");
                    for (int k = 0; k < Main.DOCK_MAX; k++) e.remove("dock_" + k);
                    e.apply(); m.disegnaDock(); ricarica();
                }).setNegativeButton(L.t("Annulla"), null).show());
        c.addView(rip);
        return (View) c.getParent();
    }

    View paginaScheda(Scheda sc) {
        boolean cart = sc.id.startsWith("f:");
        LinearLayout c = pagina(cart ? L.t("CARTELLA") : L.t("SCHEDA"), sc.nome.toUpperCase(Main.IT), false);
        Runnable fatto = () -> { m.schedeCambiate(); ricarica(); };

        sezione(c, L.t("NOME"));
        EditText nome = new EditText(m);
        nome.setText(sc.nome); nome.setTextColor(Main.TESTO); nome.setTypeface(m.fBold); nome.setTextSize(18);
        nome.setSingleLine(); nome.setInputType(InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_FLAG_CAP_CHARACTERS);
        nome.setBackground(new Main.Pannello(m.dp)); nome.setPadding(m.px(16), m.px(12), m.px(16), m.px(12));
        nome.addTextChangedListener(new TextWatcher() {
            public void beforeTextChanged(CharSequence s, int a, int b, int c2) {}
            public void onTextChanged(CharSequence s, int a, int b, int c2) {}
            public void afterTextChanged(Editable e) {
                String t = e.toString().trim();
                if (!t.isEmpty()) { sc.nome = t; m.salvaSchede(); m.disegnaSchede(); if (cart) m.rifaiBlocco(sc.id); }
            }
        });
        c.addView(nome, new LinearLayout.LayoutParams(-1, -2));

        if (!cart) {
        sezione(c, L.t("SFONDO"));
        chips(c, Scheda.SFONDI_NOMI, Scheda.indice(Scheda.SFONDI, sc.sfondo), i -> {
            if (Scheda.SFONDI[i].equals("foto")) { m.scegliFoto(sc); return; }
            sc.sfondo = Scheda.SFONDI[i]; fatto.run();
        });
        if (sc.sfondo.equals("colore")) {
            int[] colori = {0xFF0A1A2A, 0xFF1A0A2A, 0xFF2A0A12, 0xFF0A2A1A, 0xFF2A220A, 0xFF101014, 0xFF06363C, 0xFF3C0636};
            String[] vuoti = new String[colori.length];
            for (int i = 0; i < vuoti.length; i++) vuoti[i] = "     ";
            int sel = -1;
            for (int i = 0; i < colori.length; i++) if (colori[i] == sc.colore) sel = i;
            Flusso f = chips(c, vuoti, sel, i -> { sc.colore = colori[i]; fatto.run(); });
            for (int i = 0; i < f.getChildCount(); i++) ((GradientDrawable) f.getChildAt(i).getBackground()).setColor(colori[i]);
        }
        if (sc.sfondo.equals("foto")) riga(c, L.t("Cambia foto"), "›", null, () -> m.scegliFoto(sc));
        }

        sezione(c, L.t("CONTENUTO"));
        chips(c, Scheda.CONTENUTI_NOMI, Scheda.indice(Scheda.CONTENUTI, sc.contenuto), i -> { sc.contenuto = Scheda.CONTENUTI[i]; fatto.run(); });
        if (sc.contenuto.equals("mano"))
            riga(c, cart ? L.t("App della cartella") : L.t("App della scheda"), L.app(sc.app.size()) + "  ›", null, () -> mostra(() -> paginaAppScheda(sc)));
        else if (sc.contenuto.equals("categoria"))
            chips(c, L.t(Main.CATEGORIE), Scheda.indice(Main.CATEGORIE, sc.categoria), i -> { sc.categoria = Main.CATEGORIE[i]; fatto.run(); });

        sezione(c, L.t("ORDINE"));
        chips(c, Scheda.ORDINI_NOMI, Scheda.indice(Scheda.ORDINI, sc.ordine), i -> { sc.ordine = Scheda.ORDINI[i]; fatto.run(); });

        sezione(c, L.t("DISPOSIZIONE"));
        etichetta(c, L.t("Colonne"));
        chips(c, new String[]{" 3 ", " 4 ", " 5 ", " 6 "}, sc.colonne - 3, i -> { sc.colonne = i + 3; fatto.run(); });
        etichetta(c, L.t("Grandezza icone"));
        chips(c, new String[]{L.t("Piccole"), L.t("Medie"), L.t("Grandi")}, Scheda.indice(Scheda.ICONE, sc.icone), i -> { sc.icone = Scheda.ICONE[i]; fatto.run(); });
        interruttore(c, L.t("Nomi sotto le icone"), sc.nomi, v -> { sc.nomi = v; m.schedeCambiate(); });

        if (cart) {
            sezione(c, L.t("RIQUADRO"));
            riga(c, L.t("Cornice e fondo"), "›", null, () -> mostra(() -> paginaBlocco(sc.id)));
            return (View) c.getParent();
        }
        sezione(c, L.t("POSIZIONE"));
        chips(c, new String[]{L.t("◀  Sposta a sinistra"), L.t("Sposta a destra  ▶")}, -1, i -> {
            int j = m.schede.indexOf(sc) + (i == 0 ? -1 : 1);
            if (j < 0 || j >= m.schede.size()) return;
            m.schede.remove(sc); m.schede.add(j, sc); fatto.run();
        });
        TextView elimina = m.testo(L.t("ELIMINA SCHEDA"), 14, Main.RO, true);
        elimina.setGravity(Gravity.CENTER); elimina.setLetterSpacing(0.2f);
        elimina.setBackground(new Main.Pannello(m.dp)); elimina.setPadding(0, m.px(14), 0, m.px(14));
        elimina.setOnClickListener(v -> new AlertDialog.Builder(m, android.R.style.Theme_DeviceDefault_Dialog_Alert)
                .setTitle(L.t("Eliminare la scheda ") + sc.nome.toUpperCase(Main.IT) + "?")
                .setMessage(L.t("Le app restano installate: sparisce solo la scheda."))
                .setPositiveButton(L.t("Elimina"), (d, w) -> { m.schede.remove(sc); m.schedeCambiate(); indietro(); })
                .setNegativeButton(L.t("Annulla"), null).show());
        LinearLayout.LayoutParams le = new LinearLayout.LayoutParams(-1, -2); le.topMargin = m.px(18);
        c.addView(elimina, le);
        return (View) c.getParent();
    }

    // ------------------------------------------------------------ impostazioni di un blocco (⚙ in modifica)
    void apriBlocco(String id) {
        Scheda cart = id.startsWith("f:") ? m.cartella(id) : null;
        mostra(() -> cart != null ? paginaScheda(cart) : paginaBlocco(id));
    }

    static String nomeBlocco(String id) {
        for (String[] n : Main.NOMI_BLOCCHI) if (n[0].equals(id)) return n[1];
        return id.startsWith("i:") ? L.t("Icona") : id.startsWith("f:") ? L.t("Cartella") : "Widget";
    }

    View paginaBlocco(String id) {
        LinearLayout c = pagina(L.t("BLOCCO"), nomeBlocco(id).toUpperCase(Main.IT), false);
        android.content.SharedPreferences pr = m.prefs;
        Runnable rifai = () -> { m.rifaiBlocco(id); ricarica(); };
        switch (id) {
            case "ora": {
                sezione(c, L.t("OROLOGIO"));
                chips(c, new String[]{L.t("24 ore"), L.t("12 ore")}, pr.getBoolean("ora_12h", false) ? 1 : 0,
                        i -> { pr.edit().putBoolean("ora_12h", i == 1).apply(); m.aggiornaOra(); ricarica(); });
                interruttore(c, L.t("Mostra il 侍"), pr.getBoolean("ora_samurai", true), v -> { pr.edit().putBoolean("ora_samurai", v).apply(); m.aggiornaOra(); });
                interruttore(c, L.t("Mostra il meteo"), pr.getBoolean("ora_meteo", true), v -> { pr.edit().putBoolean("ora_meteo", v).apply(); m.aggiornaOra(); });
                sezione(c, L.t("METEO"));
                boolean pos = pr.getBoolean("meteo_pos", true);
                chips(c, new String[]{L.t("Posizione del telefono"), L.t("Città scelta")}, pos ? 0 : 1, i -> {
                    pr.edit().putBoolean("meteo_pos", i == 0).apply();
                    if (i == 0) { pr.edit().remove("pos_chiesta").apply(); m.aggiornaPosizione(); }
                    m.aggiornaMeteo(true); ricarica();
                    if (i == 1 && !pr.contains("meteo_lat")) mostra(this::paginaCitta);
                });
                if (pos) {
                    if (avvio.ok(Avvio.POSIZIONE)) riga(c, L.t("Luogo"), m.nomeLuogo().isEmpty() ? L.t("in arrivo…") : m.nomeLuogo(), null, null);
                    else riga(c, L.t("Permesso di posizione"), L.t("ATTIVA"), null, () -> avvio.chiedi(Avvio.POSIZIONE));
                }
                else riga(c, L.t("Città"), pr.getString("meteo_luogo", L.t("scegli")) + "  ›", null, () -> mostra(this::paginaCitta));
                riga(c, L.t("Toccando il meteo si apre"), (m.meteoApp().isEmpty() ? L.t("scegli") : m.nomeDi(m.meteoApp())) + "  ›", null,
                        () -> mostra(() -> paginaUnaApp(L.t("METEO APRE"), false, k -> pr.edit().putString("meteo_app", k).apply())));
                break;
            }
            case "naviga":
                sezione(c, L.t("TASTI QUANDO NON NAVIGHI"));
                for (int k = 1; k <= 2; k++) {
                    final String chiave = "nav_" + k;
                    riga(c, L.t("Tasto ") + k, m.nomeDi(m.navigaApp(k)) + "  ›", null,
                            () -> mostra(() -> paginaUnaApp(L.t("TASTO NAVIGA"), true, x -> { pr.edit().putString(chiave, x).apply(); m.rifaiBlocco(id); })));
                }
                break;
            case "agenda": {
                sezione(c, L.t("EVENTI"));
                int[] giorni = {3, 7, 14, 30};
                int g = pr.getInt("agenda_giorni", 14), sel = 2;
                for (int i = 0; i < giorni.length; i++) if (giorni[i] == g) sel = i;
                etichetta(c, L.t("Quanti giorni mostrare"));
                chips(c, new String[]{L.t("3 giorni"), L.t("1 settimana"), L.t("2 settimane"), L.t("1 mese")}, sel,
                        i -> { pr.edit().putInt("agenda_giorni", giorni[i]).apply(); m.aggiornaAgenda(); ricarica(); });
                riga(c, L.t("Toccando l'agenda si apre"), m.nomeDi(pr.getString("agenda_app", "@calendario")) + "  ›", null,
                        () -> mostra(() -> paginaUnaApp(L.t("AGENDA APRE"), true, x -> pr.edit().putString("agenda_app", x).apply())));
                break;
            }
            case "musica":
                sezione(c, L.t("MUSICA"));
                interruttore(c, L.t("Barre animate al ritmo"), pr.getBoolean("mus_barre", true), v -> {
                    pr.edit().putBoolean("mus_barre", v).apply();
                    m.visual.setVisibility(v ? View.VISIBLE : View.INVISIBLE);
                });
                riga(c, L.t("App quando non suona niente"), m.nomeDi(m.musicaApp()) + "  ›", null,
                        () -> mostra(() -> paginaUnaApp(L.t("MUSICA APRE"), true, x -> pr.edit().putString("mus_app", x).apply())));
                break;
            case "app":
                sezione(c, L.t("SCHEDE"));
                for (Scheda sc : m.schede) riga(c, sc.nome.toUpperCase(Main.IT), "›", null, () -> apriScheda(sc));
                break;
            default:
                if (id.startsWith("i:")) {
                    String n = id.substring(2);
                    sezione(c, L.t("ICONA"));
                    riga(c, "App", m.nomeDi(pr.getString("ic_" + n, "")) + "  ›", null,
                            () -> mostra(() -> paginaUnaApp(L.t("ICONA NELLA HOME"), true, x -> { pr.edit().putString("ic_" + n, x).apply(); m.rifaiBlocco(id); })));
                    interruttore(c, L.t("Nome sotto l'icona"), pr.getBoolean("ic_nome_" + n, true), v -> { pr.edit().putBoolean("ic_nome_" + n, v).apply(); m.rifaiBlocco(id); });
                }
                if (id.startsWith("w:")) {
                    sezione(c, "WIDGET");
                    int wid = Integer.parseInt(id.substring(2));
                    android.appwidget.AppWidgetProviderInfo info = m.awm.getAppWidgetInfo(wid);
                    nota(c, info == null ? L.t("Widget non più disponibile.") : info.loadLabel(m.getPackageManager()) + " · " + m.nomeDi(info.provider.getPackageName()));
                    if (info != null && info.configure != null)
                        riga(c, L.t("Riconfigura il widget"), "›", null, () -> {
                            try { m.host.startAppWidgetConfigureActivityForResult(m, wid, 0, 11, null); } catch (Exception ignored) {}
                        });
                }
        }
        // aspetto comune a tutti i blocchi
        sezione(c, L.t("ASPETTO"));
        boolean nudo = Main.nudo(id);
        String[] cor = {"daemon", "sottile", "nessuna"}, fon = {"nero", "vetro", "trasparente"};
        etichetta(c, L.t("Cornice"));
        chips(c, new String[]{"Daemon", L.t("Sottile"), L.t("Nessuna")}, Scheda.indice(cor, pr.getString("asp_c_" + id, nudo ? "nessuna" : "daemon")),
                i -> { pr.edit().putString("asp_c_" + id, cor[i]).apply(); m.rifaiBlocco(id); ricarica(); });
        etichetta(c, L.t("Fondo"));
        chips(c, new String[]{L.t("Nero"), L.t("Vetro scuro"), L.t("Trasparente")}, Scheda.indice(fon, pr.getString("asp_f_" + id, nudo ? "trasparente" : "nero")),
                i -> { pr.edit().putString("asp_f_" + id, fon[i]).apply(); m.rifaiBlocco(id); ricarica(); });
        return (View) c.getParent();
    }

    /** Scelta di una sola app (con le voci speciali che vanno bene su ogni telefono). */
    View paginaUnaApp(String titolo, boolean speciali, Consumer<String> scelto) {
        LinearLayout c = pagina(L.t("SCEGLI"), titolo, false);
        Flusso gr = new Flusso(m, 0);
        int lato = (m.getResources().getDisplayMetrics().widthPixels - m.px(40)) / 4;
        String[] filtro = {""};
        Runnable[] riempi = new Runnable[1];
        riempi[0] = () -> {
            gr.removeAllViews();
            java.util.List<String> voci = new java.util.ArrayList<>();
            if (speciali) for (String[] sp : Main.SPECIALI) voci.add(sp[0]);
            for (Main.App a : m.app) if (!a.pkg.equals(m.getPackageName())) voci.add(a.pkg);
            String f = filtro[0].toLowerCase(Main.IT);
            for (String k : voci) {
                if (!f.isEmpty() && !m.nomeDi(k).toLowerCase(Main.IT).contains(f)) continue;
                LinearLayout v = new LinearLayout(m);
                v.setOrientation(LinearLayout.VERTICAL); v.setGravity(Gravity.CENTER_HORIZONTAL);
                v.setPadding(0, m.px(8), 0, m.px(8));
                ImageView ic = new ImageView(m); ic.setImageDrawable(m.iconaDi(k));
                v.addView(ic, new LinearLayout.LayoutParams(m.px(50), m.px(50)));
                TextView n = m.testo(m.nomeDi(k), 11, k.startsWith("@") ? Main.GI : Main.TESTO, k.startsWith("@"));
                n.setSingleLine(); n.setEllipsize(android.text.TextUtils.TruncateAt.END); n.setGravity(Gravity.CENTER);
                v.addView(n, new LinearLayout.LayoutParams(lato - m.px(6), -2));
                v.setOnClickListener(x -> { scelto.accept(k); indietro(); });
                v.setLayoutParams(new ViewGroup.LayoutParams(lato, -2));
                gr.addView(v);
            }
        };
        c.addView(campoCerca(L.t("Cerca un'app"), "", t -> { filtro[0] = t; riempi[0].run(); }));
        c.addView(gr);
        riempi[0].run();
        return (View) c.getParent();
    }

    /** Ricerca della città per il meteo (Open-Meteo, senza chiave). */
    View paginaCitta() {
        LinearLayout c = pagina(L.t("METEO"), L.t("CITTÀ"), false);
        LinearLayout ris = new LinearLayout(m); ris.setOrientation(LinearLayout.VERTICAL);
        int[] giro = {0};
        c.addView(campoCerca(L.t("Scrivi una città"), "", t -> {
            int mio = ++giro[0];
            if (t.length() < 2) { ris.removeAllViews(); return; }
            new Thread(() -> {
                try {
                    java.net.URL u = new java.net.URL("https://geocoding-api.open-meteo.com/v1/search?count=8&language=" + L.codice + "&format=json&name="
                            + java.net.URLEncoder.encode(t, "UTF-8"));
                    StringBuilder sb = new StringBuilder();
                    try (java.io.BufferedReader r = new java.io.BufferedReader(new java.io.InputStreamReader(u.openStream()))) {
                        String l; while ((l = r.readLine()) != null) sb.append(l);
                    }
                    org.json.JSONArray a = new org.json.JSONObject(sb.toString()).optJSONArray("results");
                    m.h.post(() -> {
                        if (mio != giro[0]) return;
                        ris.removeAllViews();
                        if (a == null) { nota(ris, L.t("Nessun risultato.")); return; }
                        for (int i = 0; i < a.length(); i++) {
                            org.json.JSONObject o = a.optJSONObject(i);
                            String nome = o.optString("name"), dove = o.optString("admin1") + ", " + o.optString("country");
                            riga(ris, nome, "›", dove, () -> {
                                m.prefs.edit().putString("meteo_luogo", nome).putFloat("meteo_lat", (float) o.optDouble("latitude"))
                                        .putFloat("meteo_lon", (float) o.optDouble("longitude")).putBoolean("meteo_pos", false).apply();
                                m.aggiornaMeteo(true);
                                indietro();
                            });
                        }
                    });
                } catch (Exception e) { m.h.post(() -> { if (mio == giro[0]) { ris.removeAllViews(); nota(ris, L.t("Niente connessione: riprova.")); } }); }
            }).start();
        }));
        c.addView(ris);
        return (View) c.getParent();
    }

    // ------------------------------------------------------------ scegliere i widget (come un launcher normale)
    String filtroWidget = "";
    final java.util.Set<String> widgetAperti = new java.util.HashSet<>();

    void apriWidget() { filtroWidget = ""; widgetAperti.clear(); mostra(this::paginaWidget); }

    View paginaWidget() {
        LinearLayout c = pagina(L.t("AGGIUNGI"), "WIDGET", false);
        LinearLayout lista = new LinearLayout(m);
        lista.setOrientation(LinearLayout.VERTICAL);
        android.content.pm.PackageManager pm = m.getPackageManager();
        // widget raggruppati per app, app in ordine alfabetico
        java.util.Map<String, java.util.List<android.appwidget.AppWidgetProviderInfo>> perApp = new java.util.TreeMap<>(String.CASE_INSENSITIVE_ORDER);
        java.util.Map<String, String> pkgDi = new java.util.HashMap<>();
        for (android.appwidget.AppWidgetProviderInfo i : m.awm.getInstalledProviders()) {
            String pkg = i.provider.getPackageName(), nome;
            try { nome = pm.getApplicationLabel(pm.getApplicationInfo(pkg, 0)).toString(); } catch (Exception e) { nome = pkg; }
            perApp.computeIfAbsent(nome, k -> new java.util.ArrayList<>()).add(i);
            pkgDi.put(nome, pkg);
        }
        Runnable[] riempi = new Runnable[1];
        riempi[0] = () -> {
            lista.removeAllViews();
            String f = filtroWidget.toLowerCase(Main.IT);
            for (java.util.Map.Entry<String, java.util.List<android.appwidget.AppWidgetProviderInfo>> e : perApp.entrySet()) {
                String app = e.getKey();
                java.util.List<android.appwidget.AppWidgetProviderInfo> w = new java.util.ArrayList<>();
                for (android.appwidget.AppWidgetProviderInfo i : e.getValue())
                    if (f.isEmpty() || app.toLowerCase(Main.IT).contains(f) || i.loadLabel(pm).toLowerCase(Main.IT).contains(f)) w.add(i);
                if (w.isEmpty()) continue;
                boolean aperto = !f.isEmpty() || widgetAperti.contains(app);
                // intestazione dell'app: icona, nome, quanti widget
                LinearLayout testa = new LinearLayout(m);
                testa.setGravity(Gravity.CENTER_VERTICAL);
                testa.setPadding(0, m.px(10), 0, m.px(10));
                ImageView ic = new ImageView(m);
                Main.App a = m.trova(pkgDi.get(app));
                try { ic.setImageDrawable(a != null ? m.icona(a) : pm.getApplicationIcon(pkgDi.get(app))); } catch (Exception ignored) {}
                testa.addView(ic, new LinearLayout.LayoutParams(m.px(40), m.px(40)));
                LinearLayout tt = new LinearLayout(m); tt.setOrientation(LinearLayout.VERTICAL);
                tt.setPadding(m.px(14), 0, 0, 0);
                tt.addView(m.testo(app, 16, Main.TESTO, true));
                tt.addView(m.testo(w.size() == 1 ? "1 widget" : w.size() + (L.codice.equals("it") ? " widget" : " widgets"), 12, Main.GRIGIO, false));
                testa.addView(tt, new LinearLayout.LayoutParams(0, -2, 1));
                testa.addView(m.testo(aperto ? "▾" : "▸", 20, Main.AZ, true));
                testa.setOnClickListener(v -> { if (!widgetAperti.remove(app)) widgetAperti.add(app); riempi[0].run(); });
                lista.addView(testa);
                if (aperto) {
                    // anteprime in fila, da scorrere di lato
                    HorizontalScrollView hs = new HorizontalScrollView(m);
                    hs.setHorizontalScrollBarEnabled(false);
                    LinearLayout fila = new LinearLayout(m);
                    for (android.appwidget.AppWidgetProviderInfo i : w) fila.addView(schedaWidget(i, pm));
                    hs.addView(fila);
                    LinearLayout.LayoutParams lh = new LinearLayout.LayoutParams(-1, -2); lh.bottomMargin = m.px(8);
                    lista.addView(hs, lh);
                }
                View sep = new View(m); sep.setBackgroundColor(Colori.alfa(Main.AZ, 0x1F));
                lista.addView(sep, new LinearLayout.LayoutParams(-1, m.px(1)));
            }
            if (lista.getChildCount() == 0) nota(lista, L.t("Nessun widget trovato."));
        };
        c.addView(campoCerca(L.t("Cerca un widget o un'app"), filtroWidget, t -> { filtroWidget = t; riempi[0].run(); }));
        c.addView(lista);
        riempi[0].run();
        return (View) c.getParent();
    }

    View schedaWidget(android.appwidget.AppWidgetProviderInfo i, android.content.pm.PackageManager pm) {
        LinearLayout v = new LinearLayout(m);
        v.setOrientation(LinearLayout.VERTICAL);
        v.setGravity(Gravity.CENTER_HORIZONTAL);
        v.setBackground(new Main.Pannello(m.dp));
        v.setPadding(m.px(10), m.px(10), m.px(10), m.px(10));
        ImageView im = new ImageView(m);
        im.setScaleType(ImageView.ScaleType.FIT_CENTER);
        android.graphics.drawable.Drawable d = null;
        try { d = i.loadPreviewImage(m, 0); } catch (Exception ignored) {}
        if (d == null) try { d = i.loadIcon(m, 0); } catch (Exception ignored) {}
        im.setImageDrawable(d);
        v.addView(im, new LinearLayout.LayoutParams(m.px(150), m.px(110)));
        TextView n = m.testo(i.loadLabel(pm), 12, Main.TESTO, true);
        n.setGravity(Gravity.CENTER); n.setMaxLines(2);
        LinearLayout.LayoutParams ln = new LinearLayout.LayoutParams(m.px(150), -2); ln.topMargin = m.px(6);
        v.addView(n, ln);
        int cw = Math.max(1, Math.min(Griglia.COLS, (int) Math.ceil(i.minWidth / Math.max(1f, m.griglia.cw))));
        int ch = Math.max(1, Math.min(Griglia.ROWS, (int) Math.ceil(i.minHeight / Math.max(1f, m.griglia.ch))));
        TextView mis = m.testo(cw + " × " + ch, 11, Main.GI, false);
        mis.setGravity(Gravity.CENTER);
        v.addView(mis, new LinearLayout.LayoutParams(m.px(150), -2));
        v.setOnClickListener(x -> { chiudi(); m.aggiungiWidget(i); });
        LinearLayout.LayoutParams l = new LinearLayout.LayoutParams(-2, -2); l.rightMargin = m.px(10);
        v.setLayoutParams(l);
        return v;
    }

    // ------------------------------------------------------------ scegliere le app di una scheda (griglia con spunte)
    String filtroApp = "";

    View paginaAppScheda(Scheda sc) {
        LinearLayout c = pagina(sc == m.nascoste ? "APP" : L.t("APP DI"), sc.nome.toUpperCase(Main.IT), false);
        TextView conta = m.testo("", 13, Main.GI, true);
        Flusso griglia = new Flusso(m, 0);
        int lato = (m.getResources().getDisplayMetrics().widthPixels - m.px(40)) / 4;
        Runnable[] riempi = new Runnable[1];
        riempi[0] = () -> {
            griglia.removeAllViews();
            conta.setText(L.app(sc.app.size()));
            java.util.List<Main.App> el = new java.util.ArrayList<>(m.app);
            el.removeIf(a -> a.pkg.equals(m.getPackageName()));
            String f = filtroApp.toLowerCase(Main.IT);
            if (!f.isEmpty()) el.removeIf(a -> !a.nome.toLowerCase(Main.IT).contains(f));
            el.sort((a, b) -> {   // prima quelle già nella scheda
                boolean x = sc.app.contains(a.pkg), y = sc.app.contains(b.pkg);
                return x != y ? (x ? -1 : 1) : a.nome.compareToIgnoreCase(b.nome);
            });
            for (Main.App a : el) griglia.addView(cellaApp(a, sc, lato, conta));
        };
        c.addView(campoCerca(L.t("Cerca un'app"), filtroApp, t -> { filtroApp = t; riempi[0].run(); }));
        c.addView(conta);
        LinearLayout.LayoutParams lg = new LinearLayout.LayoutParams(-1, -2); lg.topMargin = m.px(10);
        c.addView(griglia, lg);
        riempi[0].run();
        return (View) c.getParent();
    }

    View cellaApp(Main.App a, Scheda sc, int lato, TextView conta) {
        LinearLayout v = new LinearLayout(m);
        v.setOrientation(LinearLayout.VERTICAL);
        v.setGravity(Gravity.CENTER_HORIZONTAL);
        v.setPadding(0, m.px(8), 0, m.px(8));
        FrameLayout fr = new FrameLayout(m);
        ImageView ic = new ImageView(m);
        ic.setImageDrawable(m.icona(a));
        fr.addView(ic, new FrameLayout.LayoutParams(m.px(50), m.px(50), Gravity.CENTER));
        TextView spunta = m.testo("✓", 13, Colori.sopra(Main.GI), true);
        spunta.setGravity(Gravity.CENTER);
        GradientDrawable g = new GradientDrawable(); g.setShape(GradientDrawable.OVAL); g.setColor(Main.GI);
        spunta.setBackground(g);
        fr.addView(spunta, new FrameLayout.LayoutParams(m.px(20), m.px(20), Gravity.TOP | Gravity.END));
        v.addView(fr, new LinearLayout.LayoutParams(m.px(58), m.px(58)));
        TextView n = m.testo(a.nome, 11, Main.TESTO, false);
        n.setSingleLine(); n.setEllipsize(android.text.TextUtils.TruncateAt.END); n.setGravity(Gravity.CENTER);
        v.addView(n, new LinearLayout.LayoutParams(lato - m.px(6), -2));
        Runnable stato = () -> {
            boolean on = sc.app.contains(a.pkg);
            spunta.setVisibility(on ? View.VISIBLE : View.GONE);
            ic.setAlpha(on ? 1f : 0.45f);
            n.setTextColor(on ? Main.AZ : Main.GRIGIO);
        };
        stato.run();
        v.setOnClickListener(x -> {
            if (!sc.app.remove(a.pkg)) sc.app.add(a.pkg);
            m.schedeCambiate();
            stato.run();
            conta.setText(L.app(sc.app.size()));
        });
        v.setLayoutParams(new ViewGroup.LayoutParams(lato, -2));
        return v;
    }

    /** Campo di ricerca in stile Daemon: lente rossa + testo. */
    View campoCerca(String suggerimento, String valore, Consumer<String> cb) {
        LinearLayout r = new LinearLayout(m);
        r.setGravity(Gravity.CENTER_VERTICAL);
        r.setBackground(new Main.Pannello(m.dp));
        r.setPadding(m.px(14), m.px(4), m.px(14), m.px(4));
        ImageView lente = new ImageView(m);
        lente.setImageResource(R.drawable.ic_search); lente.setColorFilter(Main.RO);
        r.addView(lente, new LinearLayout.LayoutParams(m.px(22), m.px(22)));
        EditText e = new EditText(m);
        e.setHint(suggerimento); e.setHintTextColor(Main.GRIGIO); e.setTextColor(Main.TESTO);
        e.setTypeface(m.fReg); e.setTextSize(15); e.setSingleLine(); e.setBackground(null);
        e.setText(valore);
        e.addTextChangedListener(new TextWatcher() {
            public void beforeTextChanged(CharSequence s, int a, int b, int c2) {}
            public void onTextChanged(CharSequence s, int a, int b, int c2) {}
            public void afterTextChanged(Editable x) { cb.accept(x.toString().trim()); }
        });
        r.addView(e, new LinearLayout.LayoutParams(0, -2, 1));
        LinearLayout.LayoutParams l = new LinearLayout.LayoutParams(-1, -2); l.topMargin = m.px(16); l.bottomMargin = m.px(6);
        r.setLayoutParams(l);
        return r;
    }

    // ------------------------------------------------------------ mattoncini
    /** Pagina con titolo: restituisce il contenitore (dentro uno ScrollView). */
    LinearLayout pagina(String piccolo, String titolo, boolean samurai) {
        ScrollView sv = new ScrollView(m);
        sv.setFillViewport(true);
        sv.setVerticalScrollBarEnabled(false);
        LinearLayout c = new LinearLayout(m);
        c.setOrientation(LinearLayout.VERTICAL);
        c.setPadding(m.px(20), m.px(10), m.px(20), m.px(40));
        sv.addView(c);
        LinearLayout testa = new LinearLayout(m);
        testa.setGravity(Gravity.CENTER_VERTICAL);
        TextView su = m.testo("‹", 34, Main.AZ, true);
        su.setPadding(0, 0, m.px(14), m.px(4));
        su.setOnClickListener(v -> indietro());
        testa.addView(su);
        LinearLayout tt = new LinearLayout(m); tt.setOrientation(LinearLayout.VERTICAL);
        if (piccolo != null) { TextView p = m.testo(piccolo, 11, Main.GRIGIO, false); p.setLetterSpacing(0.3f); tt.addView(p); }
        TextView t = m.testo(titolo, 24, Main.AZ, true); t.setLetterSpacing(0.15f); t.setSingleLine();
        tt.addView(t);
        testa.addView(tt, new LinearLayout.LayoutParams(0, -2, 1));
        if (samurai) {
            ImageView s = new ImageView(m); s.setImageResource(R.drawable.samurai); s.setColorFilter(Main.RO);
            testa.addView(s, new LinearLayout.LayoutParams(m.px(52), m.px(52)));
        } else {
            TextView f = m.testo(L.t("FATTO"), 13, Main.AZ, true); f.setLetterSpacing(0.2f);
            f.setOnClickListener(v -> indietro());
            testa.addView(f);
        }
        c.addView(testa);
        return c;
    }

    void sezione(LinearLayout c, String s) {
        TextView t = m.testo(s, 11, Main.AZ, true); t.setLetterSpacing(0.3f);
        LinearLayout.LayoutParams l = new LinearLayout.LayoutParams(-1, -2); l.topMargin = m.px(24);
        c.addView(t, l);
        View linea = new View(m); linea.setBackgroundColor(Colori.alfa(Main.AZ, 0x4D));
        LinearLayout.LayoutParams ll = new LinearLayout.LayoutParams(-1, m.px(1)); ll.topMargin = m.px(6); ll.bottomMargin = m.px(8);
        c.addView(linea, ll);
    }

    void riga(LinearLayout c, String testo, String destra, String sotto, Runnable click) {
        LinearLayout r = new LinearLayout(m);
        r.setGravity(Gravity.CENTER_VERTICAL);
        r.setPadding(0, m.px(9), 0, m.px(9));
        LinearLayout col = new LinearLayout(m); col.setOrientation(LinearLayout.VERTICAL);
        col.addView(m.testo(testo, 16, Main.TESTO, false));
        if (sotto != null) { TextView s = m.testo(sotto, 12, Main.GRIGIO, false); s.setPadding(0, m.px(2), 0, 0); col.addView(s); }
        r.addView(col, new LinearLayout.LayoutParams(0, -2, 1));
        if (destra != null) { TextView d = m.testo(destra, 14, Main.GI, false); d.setPadding(m.px(10), 0, 0, 0); r.addView(d); }
        if (click != null) r.setOnClickListener(v -> click.run());
        c.addView(r);
    }

    void etichetta(LinearLayout c, String s) {
        TextView t = m.testo(s, 14, Main.TESTO, false);
        t.setPadding(0, m.px(8), 0, m.px(2));
        c.addView(t);
    }

    void nota(LinearLayout c, String s) {
        TextView t = m.testo(s, 12, Main.GRIGIO, false);
        t.setPadding(0, m.px(4), 0, m.px(4));
        c.addView(t);
    }

    Flusso chips(LinearLayout c, String[] voci, int sel, IntConsumer cb) {
        Flusso f = new Flusso(m, m.px(8));
        for (int i = 0; i < voci.length; i++) {
            final int k = i;
            boolean on = i == sel;
            TextView t = m.testo(voci[i], 13, on ? Main.AZ : Main.GRIGIO, on);
            t.setPadding(m.px(14), m.px(8), m.px(14), m.px(8));
            GradientDrawable g = new GradientDrawable();
            g.setCornerRadius(m.px(18));
            g.setColor(on ? Colori.alfa(Main.AZ, 0x2E) : 0xFF000000);
            g.setStroke(m.px(on ? 2 : 1), on ? Main.AZ : 0xFF2B4B50);
            t.setBackground(g);
            t.setOnClickListener(v -> cb.accept(k));
            f.addView(t);
        }
        LinearLayout.LayoutParams l = new LinearLayout.LayoutParams(-1, -2); l.topMargin = m.px(4); l.bottomMargin = m.px(4);
        c.addView(f, l);
        return f;
    }

    void interruttore(LinearLayout c, String testo, boolean val, Consumer<Boolean> cb) {
        Switch s = new Switch(m);
        s.setText(testo); s.setTextColor(Main.TESTO); s.setTypeface(m.fReg); s.setTextSize(14);
        s.setChecked(val);
        s.setThumbTintList(new ColorStateList(new int[][]{{android.R.attr.state_checked}, {}}, new int[]{Main.AZ, Main.GRIGIO}));
        s.setTrackTintList(new ColorStateList(new int[][]{{android.R.attr.state_checked}, {}}, new int[]{Colori.alfa(Main.AZ, 0x66), 0x33FFFFFF}));
        s.setPadding(0, m.px(8), 0, m.px(8));
        s.setOnCheckedChangeListener((b, v) -> cb.accept(v));
        c.addView(s, new LinearLayout.LayoutParams(-1, -2));
    }

    /** Disposizione "a capo" per i chip. */
    static class Flusso extends ViewGroup {
        final int gap;
        Flusso(android.content.Context c, int gap) { super(c); this.gap = gap; }

        @Override protected void onMeasure(int ws, int hs) {
            int w = MeasureSpec.getSize(ws), x = 0, y = 0, rh = 0;
            for (int i = 0; i < getChildCount(); i++) {
                View v = getChildAt(i);
                v.measure(MeasureSpec.makeMeasureSpec(w, MeasureSpec.AT_MOST), MeasureSpec.UNSPECIFIED);
                if (x > 0 && x + v.getMeasuredWidth() > w) { x = 0; y += rh + gap; rh = 0; }
                x += v.getMeasuredWidth() + gap;
                rh = Math.max(rh, v.getMeasuredHeight());
            }
            setMeasuredDimension(w, y + rh);
        }

        @Override protected void onLayout(boolean ch, int l, int t, int r, int b) {
            int w = r - l, x = 0, y = 0, rh = 0;
            for (int i = 0; i < getChildCount(); i++) {
                View v = getChildAt(i);
                if (x > 0 && x + v.getMeasuredWidth() > w) { x = 0; y += rh + gap; rh = 0; }
                v.layout(x, y, x + v.getMeasuredWidth(), y + v.getMeasuredHeight());
                x += v.getMeasuredWidth() + gap;
                rh = Math.max(rh, v.getMeasuredHeight());
            }
        }
    }
}
