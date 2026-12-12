// Daemon Samurai Launcher · Copyright © 2026 Bjørn (Santa Apps)
// SPDX-License-Identifier: GPL-3.0-only
package com.daemonsamurai.launcher;

import android.Manifest;
import android.app.Activity;
import android.app.AlertDialog;
import android.app.PendingIntent;
import android.app.usage.UsageStats;
import android.app.usage.UsageStatsManager;
import android.content.*;
import android.content.pm.*;
import android.content.res.Resources;
import android.content.res.XmlResourceParser;
import android.database.Cursor;
import android.graphics.*;
import android.graphics.drawable.*;
import android.media.MediaMetadata;
import android.media.session.MediaController;
import android.media.session.MediaSessionManager;
import android.media.session.PlaybackState;
import android.net.Uri;
import android.os.*;
import android.provider.CalendarContract;
import android.provider.Settings;
import android.text.*;
import android.util.TypedValue;
import android.view.*;
import android.view.inputmethod.EditorInfo;
import android.view.inputmethod.InputMethodManager;
import android.widget.*;
import org.json.JSONArray;
import org.json.JSONObject;
import org.xmlpull.v1.XmlPullParser;

import java.io.*;
import java.net.HttpURLConnection;
import java.net.URL;
import java.text.SimpleDateFormat;
import java.util.*;

public class Main extends Activity {
    static int AZ = 0xFF5EF7FF, RO = 0xFFFF5149, GI = 0xFFF3E600;   // del tema scelto: vedi Colori
    static final int GRIGIO = 0xFF8A8F99, TESTO = 0xFFE8E8EC;
    static final String PACCHETTO_ICONE = "com.daemonsamurai.icone";
    final List<Scheda> schede = new ArrayList<>();   // pagine del pannello (personalizzabili); "" = acquario (riposo)
    static final String[] DOCK_BASE = {"@telefono", "@messaggi", "@browser", "@fotocamera", "@calendario", "@sveglie"};
    static final int DOCK_MAX = 6;
    String[] dockHome = {};   // dock proposto da assets/home.txt (vale solo per le app installate)
    static final Locale IT = L.luogo;

    Typeface fReg, fBold;
    float dp;
    SharedPreferences prefs;
    Handler h = new Handler(Looper.getMainLooper());

    TextView ora, data, meteoOra, meteoMinMax;
    ImageView meteoIcona;
    LinearLayout previsioni, agenda, schedeBar;
    TextView musTitolo, musArtista;
    ImageView musCopertina, musPlay;
    View musBarra, musBarraPiena;
    Stagno stagno;
    ScrollView agendaScorri;
    View velo;
    Visualizzatore visual;
    EditText cerca;
    HorizontalScrollView schedeScorri;
    View lente, chiudiCerca, blocMeteo, blocAgenda, blocMusica;
    FrameLayout radice;
    View colonna;   // tutta la home, dock compreso
    final Ritorno ritorno = new Ritorno(this);
    Griglia griglia;   // pagina corrente della home
    Pagine pagine;
    TextView meteoLuogo;
    ImageView samurai;
    Impostazioni impost;
    static final int RC_FOTO = 9;
    String fotoInAttesa;
    View barraModifica;
    final Map<String, View> fabbrica = new LinkedHashMap<>();   // blocchi nostri per id
    boolean cercando;
    LinearLayout dock;

    final List<App> app = new ArrayList<>();
    final Map<String, String> gruppoBase = new HashMap<>();
    final Map<String, Drawable> cacheIcone = new HashMap<>();
    final Set<String> loghiVeri = new HashSet<>();   // app con il logo vero nel pacchetto icone (assets/loghi_veri.txt)
    final Scheda nascoste = new Scheda("nascoste", L.t("nascoste"));   // app che non si vedono nel cassetto e nelle schede automatiche
    String schedaAttiva = "";   // id della scheda mostrata, "" = acquario

    MediaSessionManager msm;
    MediaController controller;

    static class App {
        String pkg, attivita, nome, originale;   // originale: il nome che le dà il suo autore
        ComponentName cn() { return new ComponentName(pkg, attivita); }
    }

    // ---------------------------------------------------------------- avvio
    @Override protected void onCreate(Bundle b) {
        super.onCreate(b);
        dp = getResources().getDisplayMetrics().density;
        slop = ViewConfiguration.get(this).getScaledTouchSlop();
        frequenzaMassima();
        prefs = getSharedPreferences("ds", MODE_PRIVATE);
        Colori.carica(prefs);
        fReg = Typeface.createFromAsset(getAssets(), "fonts/ChakraPetch-Regular.ttf");
        fBold = Typeface.createFromAsset(getAssets(), "fonts/ChakraPetch-SemiBold.ttf");
        Window w = getWindow();
        w.setDecorFitsSystemWindows(false);
        w.setStatusBarColor(Color.TRANSPARENT);
        w.setNavigationBarColor(Color.TRANSPARENT);
        w.setNavigationBarContrastEnforced(false);
        w.setStatusBarContrastEnforced(false);
        if (prefs.getBoolean("sfondo_tel", false)) {   // sfondo del telefono, un po' scurito
            w.setFormat(PixelFormat.TRANSLUCENT);
            w.addFlags(WindowManager.LayoutParams.FLAG_SHOW_WALLPAPER);
            w.setBackgroundDrawable(new ColorDrawable(0x59000000));
        } else w.setBackgroundDrawable(new ColorDrawable(Color.BLACK));
        caricaGruppi();
        caricaPacchettoIcone();
        boolean primo = !prefs.contains("schede");   // installazione nuova: si parte dalla guida
        if (primo) prefs.edit().putBoolean("pos_chiesta", true).apply();   // i permessi li chiede la guida
        caricaSchede();
        setContentView(costruisci());
        caricaApp();
        preparaWidget();
        caricaBlocchi();
        Musica.avvisa = this::aggiornaNavigazione;
        if (Colori.riapri) { Colori.riapri = false; impost.apriPrincipale(); impost.mostra(impost.colori::pagina); }
        else if (Backup.dopo) impost.backup.ripristinato();
        else if (primo) impost.avvio.apri();
        else if (daIcona(getIntent())) impost.apriPrincipale();
        IntentFilter f = new IntentFilter();
        f.addAction(Intent.ACTION_PACKAGE_ADDED); f.addAction(Intent.ACTION_PACKAGE_REMOVED); f.addAction(Intent.ACTION_PACKAGE_CHANGED);
        f.addDataScheme("package");
        registerReceiver(rApp, f);
        registerReceiver(rOra,
                new IntentFilter(Intent.ACTION_TIME_TICK));
    }

    final BroadcastReceiver rApp = new BroadcastReceiver() { public void onReceive(Context c, Intent i) { impost.icone.aperti.clear(); impost.icone.scegliAttivo(); caricaApp(); } };
    final BroadcastReceiver rOra = new BroadcastReceiver() { public void onReceive(Context c, Intent i) { aggiornaOra(); } };

    /** Cambiando colori la home si rifà: quella vecchia non deve restare in ascolto. */
    @Override protected void onDestroy() {
        super.onDestroy();
        try { unregisterReceiver(rApp); unregisterReceiver(rOra); } catch (Exception ignored) {}
        try { if (msm != null) msm.removeOnActiveSessionsChangedListener(cambio); } catch (Exception ignored) {}
        if (controller != null) controller.unregisterCallback(cb);
    }

    @Override protected void onResume() {
        super.onResume();
        aggiornaOra();
        aggiornaAgenda();
        aggiornaPosizione();
        aggiornaMeteo(false);
        collegaMusica();
        aggiornaUso();
        aggiornaNavigazione();
        chiudiSubito();
        impost.ripreso();
        ritorno.entra();
    }

    long ultimoHome;

    @Override protected void onNewIntent(Intent i) {
        super.onNewIntent(i);
        if (!daIcona(i)) {   // Home premuto due volte di fila, anche partendo da un'altra app
            long t = SystemClock.uptimeMillis();
            String fa = prefs.getString("doppio_tocco", "");
            if (!fa.isEmpty() && prefs.getBoolean("doppio_home", false) && t - ultimoHome < 700) { ultimoHome = 0; doppioTocco(fa); return; }
            ultimoHome = t;
        }
        // tasto Home premuto stando già sulla home: chiude il cassetto e torna all'acquario
        if (daIcona(i)) { chiudiRicerca(); chiudiCartella(); impost.apriPrincipale(); return; }
        if (impost.aperta()) { impost.chiudi(); return; }
        if (cartellaAperta()) { chiudiCartella(); return; }
        if (griglia.modifica) { mostraModifica(false); return; }
        chiudiRicerca();
        pagine.vai(0, true);
        vaiA("");
    }

    @Override public void onBackPressed() {
        if (impost.aperta()) impost.indietro();
        else if (cartellaAperta()) chiudiCartella();
        else if (griglia.modifica) mostraModifica(false);
        else if (cassettoAperto()) chiudiRicerca();
        else if (pagine.ora > 0) pagine.vai(0, true);
        else vaiA("");
    }

    /** Aperto dall'icona "Daemon" tra le app (activity-alias .Impostazioni). */
    static boolean daIcona(Intent i) {
        return i != null && i.getComponent() != null && i.getComponent().getClassName().endsWith(".Impostazioni");
    }

    void vaiA(String scheda) {
        if (schedaAttiva.equals(scheda)) return;
        int d = Integer.signum(ordine(scheda) - ordine(schedaAttiva));
        schedaAttiva = scheda;
        disegnaSchede();
        mostraGriglia(d);
        if (scheda.isEmpty()) schedeScorri.smoothScrollTo(0, 0); else centraScheda();
    }

    /** Ordine delle pagine: 0 = acquario, poi SOCIAL, MEDIA, BANCHE, MISTO. */
    int ordine(String id) { if (id.isEmpty()) return 0; for (int i = 0; i < schede.size(); i++) if (schede.get(i).id.equals(id)) return i + 1; return 0; }

    // ---------------------------------------------------------------- interfaccia
    int px(float v) { return Math.round(v * dp); }

    TextView testo(String s, float sp, int col, boolean bold) {
        TextView t = new TextView(this);
        t.setText(s); t.setTextSize(TypedValue.COMPLEX_UNIT_SP, sp); t.setTextColor(col);
        t.setTypeface(bold ? fBold : fReg); t.setIncludeFontPadding(false);
        return t;
    }

    LinearLayout.LayoutParams lp(int w, int hgt) { return new LinearLayout.LayoutParams(w, hgt); }

    View costruisci() {
        // radice: trascinare in su dal dock o dall'acquario tira su la tenda del cassetto
        radice = new FrameLayout(this) {
            float sx, sy; boolean candidato, tiro;
            @Override public boolean dispatchTouchEvent(MotionEvent e) {
                guardaDoppio(e);
                switch (e.getActionMasked()) {
                    case MotionEvent.ACTION_DOWN:
                        sx = e.getRawX(); sy = e.getRawY(); tiro = false;
                        candidato = !cassettoAperto() && puoTirare(e.getRawX(), e.getRawY());
                        break;
                    case MotionEvent.ACTION_MOVE:
                        if (tiro) { trascinaTenda(e); return true; }
                        if (candidato) {
                            float dy = e.getRawY() - sy, dx = e.getRawX() - sx;
                            if (dy < -slop && -dy > Math.abs(dx)) {
                                candidato = false; tiro = true;
                                annullaFigli(this, e);
                                prendiTenda(e, altezzaTenda());
                                return true;
                            } else if (dy > slop || (Math.abs(dx) > 2 * slop && Math.abs(dx) > -dy)) candidato = false;
                        }
                        break;
                    case MotionEvent.ACTION_UP: case MotionEvent.ACTION_CANCEL:
                        if (tiro) { trascinaTenda(e); lasciaTenda(); tiro = false; return true; }
                        break;
                }
                return super.dispatchTouchEvent(e);
            }
        };
        radice.setBackground(new Sfondo());
        LinearLayout col = new LinearLayout(this);
        colonna = col;
        col.setOrientation(LinearLayout.VERTICAL);
        radice.addView(col, new FrameLayout.LayoutParams(-1, -1));
        col.setOnApplyWindowInsetsListener((v, ins) -> {
            Insets s = ins.getInsets(WindowInsets.Type.systemBars());
            v.setPadding(px(14), s.top + px(2), px(14), s.bottom + px(4));
            return ins;
        });

        // --- intestazione: [ora + meteo] / data, 侍 a destra
        LinearLayout testa = new LinearLayout(this);
        testa.setGravity(Gravity.CENTER_VERTICAL);
        LinearLayout sx = new LinearLayout(this); sx.setOrientation(LinearLayout.VERTICAL);
        LinearLayout rigaOra = new LinearLayout(this);
        rigaOra.setGravity(Gravity.CENTER_VERTICAL);
        ora = testo("--:--", 58, AZ, true);
        ora.setShadowLayer(px(9), 0, 0, Colori.alfa(Main.AZ, 0xCC));
        ora.setLetterSpacing(0.02f);
        rigaOra.addView(ora);
        LinearLayout met = new LinearLayout(this); met.setOrientation(LinearLayout.VERTICAL);
        met.setPadding(px(12), px(4), 0, 0);
        LinearLayout r1 = new LinearLayout(this); r1.setGravity(Gravity.CENTER_VERTICAL);
        meteoIcona = new ImageView(this);
        meteoIcona.setColorFilter(AZ);
        r1.addView(meteoIcona, lp(px(26), px(26)));
        meteoOra = testo("—", 28, TESTO, true);
        meteoOra.setPadding(px(6), 0, 0, 0);
        r1.addView(meteoOra);
        met.addView(r1);
        TextView luogo = testo("", 10, AZ, false); luogo.setLetterSpacing(0.25f);
        meteoLuogo = luogo;
        LinearLayout.LayoutParams ll1 = lp(-2, -2); ll1.topMargin = px(3);
        met.addView(luogo, ll1);
        meteoMinMax = testo("", 9, GRIGIO, false);
        meteoMinMax.setSingleLine(); meteoMinMax.setEllipsize(TextUtils.TruncateAt.END);
        LinearLayout.LayoutParams ll2 = lp(-2, -2); ll2.topMargin = px(2);
        met.addView(meteoMinMax, ll2);
        met.setOnClickListener(v -> apriMeteo());
        blocMeteo = met;
        rigaOra.addView(met, new LinearLayout.LayoutParams(0, -2, 1));
        sx.addView(rigaOra);
        data = testo("", 14, RO, true);
        data.setLetterSpacing(0.35f);
        sx.addView(data);
        testa.addView(sx, new LinearLayout.LayoutParams(0, -2, 1));
        ImageView sam = new ImageView(this);
        samurai = sam;
        sam.setImageResource(R.drawable.samurai); sam.setColorFilter(RO);
        testa.addView(sam, lp(px(78), px(78)));
        ora.setOnTouchListener(new TendinaNotifiche());
        sam.setOnTouchListener(new TendinaNotifiche());
        FrameLayout vOra = new FrameLayout(this);
        vOra.addView(testa, new FrameLayout.LayoutParams(-1, -2));

        // --- linea gialla + azzurra
        LinearLayout linea = new LinearLayout(this);
        linea.setGravity(Gravity.CENTER_VERTICAL);
        View g = new View(this); g.setBackgroundColor(GI);
        View a = new View(this); a.setBackgroundColor(Colori.alfa(Main.AZ, 0x59));
        linea.addView(g, lp(px(56), px(2)));
        LinearLayout.LayoutParams la = new LinearLayout.LayoutParams(0, px(1), 1); la.leftMargin = px(4);
        linea.addView(a, la);
        vOra.addView(linea, new FrameLayout.LayoutParams(-1, px(2), Gravity.BOTTOM));   // linea sempre in fondo al blocco


        // --- navigazione, tasti rapidi, agenda: blocchi separati
        View vNaviga = costruisciNavigazione();
        LinearLayout pa = pannello("AGENDA");
        pa.setPadding(px(10), px(9), px(8), px(8));
        agenda = new LinearLayout(this); agenda.setOrientation(LinearLayout.VERTICAL);
        ScrollView sa = new ScrollView(this);
        agendaScorri = sa;
        sa.setVerticalScrollBarEnabled(false);
        sa.setOverScrollMode(View.OVER_SCROLL_NEVER);
        sa.setFadingEdgeLength(px(12)); sa.setVerticalFadingEdgeEnabled(true);
        sa.addView(agenda);
        pa.addView(sa, new LinearLayout.LayoutParams(-1, 0, 1));
        pa.setOnClickListener(v -> avvia(prefs.getString("agenda_app", "@calendario")));
        blocAgenda = pa;

        // --- musica
        FrameLayout pm = new FrameLayout(this);
        pm.setBackground(new Pannello(dp));
        pm.setPadding(px(2), px(2), px(2), px(2));
        visual = new Visualizzatore(this, dp);
        visual.setVisibility(prefs.getBoolean("mus_barre", true) ? View.VISIBLE : View.INVISIBLE);
        pm.addView(visual, new FrameLayout.LayoutParams(-1, -1));
        LinearLayout riga = new LinearLayout(this);
        riga.setPadding(px(12), px(8), px(10), px(8));
        riga.setGravity(Gravity.CENTER_VERTICAL);
        musCopertina = new ImageView(this);
        musCopertina.setScaleType(ImageView.ScaleType.CENTER_CROP);
        musCopertina.setBackgroundColor(0xFF120E1A);
        riga.addView(musCopertina, lp(px(46), px(46)));
        LinearLayout info = new LinearLayout(this); info.setOrientation(LinearLayout.VERTICAL);
        info.setPadding(px(10), 0, px(6), 0);
        musTitolo = testo("Spotify", 14, TESTO, true); musTitolo.setSingleLine(); musTitolo.setEllipsize(TextUtils.TruncateAt.END);
        musArtista = testo(L.t("Tocca per aprire"), 11, GRIGIO, false); musArtista.setSingleLine(); musArtista.setEllipsize(TextUtils.TruncateAt.END);
        info.addView(musTitolo); LinearLayout.LayoutParams lpm = lp(-1, -2); lpm.topMargin = px(3); info.addView(musArtista, lpm);
        FrameLayout barra = new FrameLayout(this);
        musBarra = new View(this); musBarra.setBackgroundColor(0xFF2E2A38);
        musBarraPiena = new View(this); musBarraPiena.setBackgroundColor(RO);
        barra.addView(musBarra, new FrameLayout.LayoutParams(-1, px(2)));
        barra.addView(musBarraPiena, new FrameLayout.LayoutParams(0, px(2)));
        LinearLayout.LayoutParams lb = lp(-1, px(2)); lb.topMargin = px(7); info.addView(barra, lb);
        riga.addView(info, new LinearLayout.LayoutParams(0, -2, 1));
        riga.addView(pulsante(R.drawable.ic_player_skip_back, v -> comando(0)));
        musPlay = pulsante(R.drawable.ic_player_play, v -> comando(1));
        riga.addView(musPlay);
        riga.addView(pulsante(R.drawable.ic_player_skip_forward, v -> comando(2)));
        pm.addView(riga, new FrameLayout.LayoutParams(-1, -2, Gravity.CENTER_VERTICAL));
        pm.setOnClickListener(v -> apriMusica());
        musCopertina.setOnClickListener(v -> apriMusica());
        info.setOnClickListener(v -> apriMusica());
        blocMusica = pm;

        // --- pannello acquario: lente, pagine SOCIAL/MEDIA/BANCHE/MISTO, tasto cassetto
        LinearLayout pg = pannello(null);
        LinearLayout testaG = new LinearLayout(this);
        testaG.setGravity(Gravity.CENTER_VERTICAL);
        ImageView il = new ImageView(this);
        il.setImageResource(R.drawable.ic_search); il.setColorFilter(RO);
        il.setPadding(px(2), px(2), px(8), px(2));
        il.setOnClickListener(v -> apriCassetto(true));
        lente = il;
        testaG.addView(il, lp(px(28), px(22)));
        schedeScorri = new HorizontalScrollView(this);
        schedeScorri.setHorizontalScrollBarEnabled(false);
        schedeBar = new LinearLayout(this);
        schedeScorri.addView(schedeBar);
        testaG.addView(schedeScorri, new LinearLayout.LayoutParams(0, -2, 1));
        ImageView tc = new ImageView(this);
        tc.setImageDrawable(new IconaGriglia(dp));
        tc.setPadding(px(6), px(3), px(2), px(3));
        tc.setOnClickListener(v -> apriCassetto(false));
        testaG.addView(tc, lp(px(30), px(24)));
        pg.addView(testaG);
        View sepG = new View(this); sepG.setBackgroundColor(Colori.alfa(Main.AZ, 0x30));
        LinearLayout.LayoutParams lsg = lp(-1, px(1)); lsg.topMargin = px(4);
        pg.addView(sepG, lsg);
        stagno = new Stagno(this, dp, fReg);
        stagno.asc = new Stagno.Ascoltatore() {
            public void apri(App a) { lancia(a); }
            public void menu(App a) { menuApp(stagno, a); }
            public void cambiaGruppo(int d) { spostaScheda(d); }
            public void apriCassetto() { if (!cassettoAperto()) Main.this.apriCassetto(false); }
            public Drawable icona(App a) { return Main.this.icona(a); }
            public void menuAcqua() { Main.this.menuAcqua(); }
        };
        pg.setPadding(px(10), px(8), px(10), px(2));
        pg.addView(stagno, new LinearLayout.LayoutParams(-1, 0, 1));
        disegnaSchede();

        // --- griglia dei blocchi (disposizione salvata, modificabile con pressione lunga)
        fabbrica.put("ora", vOra); fabbrica.put("naviga", vNaviga);
        fabbrica.put("agenda", pa); fabbrica.put("musica", pm); fabbrica.put("app", pg);
        col.setClipChildren(false); col.setClipToPadding(false);   // le pagine scorrono fino al bordo dello schermo
        pagine = new Pagine(this, dp, px(30));
        pagine.cambiata = () -> {
            griglia = pagine.pagina(pagine.ora);
            stagno.invalidate(); visual.invalidate();   // da nascosti si fermano: ripartono quando la loro pagina torna
        };
        ascGriglia = new Griglia.Ascoltatore() {
            public void oltre(View b, int verso) { Main.this.oltre(b, verso); }
            public boolean puoEntrare(View b, float x, float y) {
                if (cassettoAperto() || menuTasto) return false;
                return !(b == fabbrica.get("app") && (stagno.giu || stagno.lungo));   // lo stagno ha il suo menu
            }
            public void entrato() { mostraModifica(true); }
            public void togli(View b) { togliBlocco(b); }
            public void cambiato() { salvaBlocchi(); }
            public void unisci(View i, View sopra) { Main.this.unisci(i, sopra); }
            public void impostazioni(View b) { impost.apriBlocco(griglia.b(b).id); }
        };
        impostaTransizione();
        griglia = nuovaPagina();
        col.addView(pagine, new LinearLayout.LayoutParams(-1, 0, 1));
        col.addView(pagine.puntini, lp(-1, px(8)));

        // --- dock
        dock = new LinearLayout(this);
        dock.setGravity(Gravity.CENTER);
        LinearLayout.LayoutParams ld = lp(-1, px(62));
        FrameLayout piede = new FrameLayout(this);
        piede.addView(dock, new FrameLayout.LayoutParams(-1, -1));
        piede.addView(costruisciBarraModifica(), new FrameLayout.LayoutParams(-1, -1));
        col.addView(piede, ld);

        // --- cassetto app, sopra a tutto
        // velo nero tra home e cassetto: scurisce la home mentre la tenda sale (un colore solo, leggerissimo)
        velo = new View(this);
        velo.setBackgroundColor(Color.BLACK);
        velo.setAlpha(0f);
        velo.setVisibility(View.INVISIBLE);
        radice.addView(velo, new FrameLayout.LayoutParams(-1, -1));
        radice.addView(costruisciCassetto(), new FrameLayout.LayoutParams(-1, -1));
        // cartella aperta
        finestra = new FrameLayout(this);
        finestra.setBackgroundColor(0xB3000000);
        finestra.setVisibility(View.GONE);
        finestra.setOnClickListener(v -> chiudiCartella());
        radice.addView(finestra, new FrameLayout.LayoutParams(-1, -1));
        // impostazioni, sopra a tutto
        impost = new Impostazioni(this);
        radice.addView(impost.vista, new FrameLayout.LayoutParams(-1, -1));
        return radice;
    }

    LinearLayout.LayoutParams margine(LinearLayout.LayoutParams l) { l.bottomMargin = px(8); return l; }

    LinearLayout pannello(String titolo) {
        LinearLayout p = new LinearLayout(this);
        p.setOrientation(LinearLayout.VERTICAL);
        p.setBackground(new Pannello(dp));
        p.setPadding(px(14), px(10), px(12), px(10));
        if (titolo != null) {
            TextView t = testo(titolo, 11, AZ, true);
            t.setLetterSpacing(0.3f);
            p.addView(t);
            View sep = new View(this); sep.setBackgroundColor(Colori.alfa(Main.AZ, 0x40));
            LinearLayout.LayoutParams l = lp(-1, px(1)); l.topMargin = px(5); l.bottomMargin = px(6);
            p.addView(sep, l);
        }
        return p;
    }

    ImageView pulsante(int res, View.OnClickListener cl) {
        ImageView i = new ImageView(this);
        i.setImageResource(res);
        i.setColorFilter(AZ);
        i.setPadding(px(7), px(7), px(7), px(7));
        i.setLayoutParams(lp(px(36), px(36)));
        i.setOnClickListener(cl);
        return i;
    }

    void disegnaSchede() {
        schedeBar.removeAllViews();
        for (Scheda sc : schede) {
            String s = sc.id;
            boolean att = s.equals(schedaAttiva);
            TextView t = testo(sc.nome.toUpperCase(IT), 12, att ? AZ : GRIGIO, att);
            t.setLetterSpacing(0.18f);
            t.setPadding(px(4), px(2), px(4), px(6));
            if (att) {
                GradientDrawable sotto = new GradientDrawable();
                sotto.setColor(AZ);
                LayerDrawable ld = new LayerDrawable(new Drawable[]{sotto});
                ld.setLayerInset(0, px(4), px(22), px(4), 0);
                t.setBackground(ld);
            }
            t.setOnClickListener(v -> vaiA(s.equals(schedaAttiva) ? "" : s));   // toccare la pagina attiva torna all'acquario
            t.setOnLongClickListener(v -> { impost.apriScheda(sc); return true; });
            LinearLayout.LayoutParams l = lp(-2, -2); l.rightMargin = px(12);
            schedeBar.addView(t, l);
        }
    }

    // ---------------------------------------------------------------- app e icone
    void caricaGruppi() {
        try (BufferedReader r = new BufferedReader(new InputStreamReader(getAssets().open("gruppi.txt"), "UTF-8"))) {
            String l;
            while ((l = r.readLine()) != null) {
                int i = l.indexOf('=');
                if (i > 0) gruppoBase.put(l.substring(0, i), l.substring(i + 1));
            }
        } catch (IOException ignored) {}
    }

    String gruppo(String pkg) {
        String g = prefs.getString("g_" + pkg, null);
        if (g == null) g = gruppoBase.get(pkg);
        if (g == null) gruppoBase.put(pkg, g = gruppoDichiarato(pkg));
        return g;
    }

    /** App che non conosciamo: vale la categoria che dichiara lei stessa ad Android. */
    String gruppoDichiarato(String pkg) {
        try {
            switch (getPackageManager().getApplicationInfo(pkg, 0).category) {
                case ApplicationInfo.CATEGORY_GAME: return "GIOCHI";
                case ApplicationInfo.CATEGORY_AUDIO: case ApplicationInfo.CATEGORY_VIDEO:
                case ApplicationInfo.CATEGORY_IMAGE: case ApplicationInfo.CATEGORY_NEWS: return "MEDIA";
                case ApplicationInfo.CATEGORY_SOCIAL: return "SOCIAL";
                case ApplicationInfo.CATEGORY_MAPS: return "VIAGGI";
                case ApplicationInfo.CATEGORY_PRODUCTIVITY: return "LAVORO";
            }
        } catch (Exception ignored) {}
        return "UTILITÀ";
    }

    void caricaPacchettoIcone() {
        try (BufferedReader r = new BufferedReader(new InputStreamReader(getAssets().open("loghi_veri.txt"), "UTF-8"))) {
            String l;
            while ((l = r.readLine()) != null) if (!l.trim().isEmpty()) loghiVeri.add(l.trim());
        } catch (IOException ignored) {}
    }

    /** Home (pagine, dock, tasti rapidi): sempre icona a tema Daemon se il pacchetto ce l'ha. */
    Drawable icona(App a) { return icona(a, true); }

    /** tema=false (cassetto): icona Daemon solo per le app col logo vero, le altre col loro logo. */
    Drawable icona(App a, boolean tema) {
        String k = a.pkg + "/" + a.attivita + (tema ? "#tema" : "");
        Drawable d = cacheIcone.get(k);
        if (d == null) cacheIcone.put(k, d = impost.icone.di(a, tema));
        return d;
    }

    /** Le icone del pacchetto sono quadrate col fondo nero (serve alla tendina notifiche):
     *  nel launcher si ritagliano a cerchio. */
    Drawable tondo(Drawable d) {
        int n = 192;
        Bitmap b = Bitmap.createBitmap(n, n, Bitmap.Config.ARGB_8888);
        Canvas c = new Canvas(b);
        Path cerchio = new Path();
        cerchio.addCircle(n / 2f, n / 2f, n / 2f, Path.Direction.CW);
        c.clipPath(cerchio);
        d.setBounds(0, 0, n, n);
        ColorFilter cf = Colori.filtroIcone();
        if (cf != null) { d = d.mutate(); d.setColorFilter(cf); }
        d.draw(c);
        return new BitmapDrawable(getResources(), b);
    }

    void caricaApp() {
        PackageManager pm = getPackageManager();
        Intent i = new Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_LAUNCHER);
        List<ResolveInfo> lista = pm.queryIntentActivities(i, 0);
        app.clear();
        for (ResolveInfo r : lista) {
            String p = r.activityInfo.packageName;
            if (p.equals(PACCHETTO_ICONE)) continue;   // la nostra voce "Daemon" resta: apre le impostazioni
            App a = new App();
            a.pkg = p; a.attivita = r.activityInfo.name; a.originale = r.loadLabel(pm).toString();
            a.nome = prefs.getString("nome_" + p, a.originale);
            app.add(a);
        }
        Collections.sort(app, (x, y) -> x.nome.compareToIgnoreCase(y.nome));
        cacheIcone.clear();
        mostraGriglia();
        disegnaDock();
        // tasti rapidi e navigazione: icone a tema e nomi veri solo ora che l'elenco app c'è
        if (griglia != null) { rifaiBlocco("naviga"); rifaiIcone(); }
        cassettoSporco = true;
        // preparato subito (anche a cassetto chiuso), così aprirlo è solo animazione
        if (cassettoLista != null) cassettoLista.post(() -> { if (cassettoSporco) riempiCassetto(); });
    }

    /** Tempo d'uso negli ultimi 30 giorni per pacchetto: serve a mettere in cima le app più usate. */
    final Map<String, Long> uso = new HashMap<>();

    void aggiornaUso() {
        try {
            UsageStatsManager usm = getSystemService(UsageStatsManager.class);
            long ora = System.currentTimeMillis();
            Map<String, UsageStats> m = usm.queryAndAggregateUsageStats(ora - 30L * 24 * 3600 * 1000, ora);
            uso.clear();
            for (Map.Entry<String, UsageStats> e : m.entrySet()) uso.put(e.getKey(), e.getValue().getTotalTimeInForeground());
        } catch (Exception ignored) {}
        if (!app.isEmpty() && !cercando) mostraGriglia();
    }

    long uso(App a) { Long v = uso.get(a.pkg); return v == null ? 0 : v; }

    void mostraGriglia() { mostraGriglia(0); }

    void mostraGriglia(int entrata) {
        Scheda sc = scheda(schedaAttiva);
        if (sc == null) schedaAttiva = "";
        List<App> vis = sc == null ? new ArrayList<>() : contenuto(sc);
        stagno.soloKoi = sc == null;
        stagno.scheda = sc;
        stagno.foto = sc != null && sc.sfondo.equals("foto") ? fotoScheda(sc) : null;
        stagno.imposta(vis, entrata);
    }

    void spostaScheda(int d) {
        int n = schede.size() + 1;
        int i = (ordine(schedaAttiva) + d + n) % n;
        vaiA(i == 0 ? "" : schede.get(i - 1).id);
    }

    void centraScheda() {
        int i = ordine(schedaAttiva) - 1;
        schedeScorri.post(() -> {
            View t = schedeBar.getChildAt(i);
            if (t != null) schedeScorri.smoothScrollTo(Math.max(0, t.getLeft() + t.getWidth() / 2 - schedeScorri.getWidth() / 2), 0);
        });
    }

    void avviaRicerca() { apriCassetto(true); }

    /** Tornando da un'app: cassetto via e home a posto, senza animazione. */
    void chiudiSubito() {
        if (cassetto == null) return;
        if (cartellaAperta()) chiudiCartella();
        nascondiTastiera();
        mollaAttiva = false;
        Choreographer.getInstance().removeFrameCallback(passoMolla);
        mettiTenda(altezzaTenda());
    }

    void chiudiRicerca() {
        if (!cassettoAperto()) return;
        nascondiTastiera();
        cassettoCerca.clearFocus();
        molla(altezzaTenda(), 0);
    }

    int nDock() { return Math.max(3, Math.min(DOCK_MAX, prefs.getInt("dock_n", 5))); }

    /** Voce del dock: quella scelta, altrimenti l'app di home.txt se c'è, altrimenti una che ogni telefono ha. */
    String vocDock(int k) {
        String p = prefs.getString("dock_" + k, null);
        if (p != null) return p;
        if (k < dockHome.length && trova(dockHome[k]) != null) return dockHome[k];
        return DOCK_BASE[k];
    }

    void disegnaDock() {
        dock.removeAllViews();
        for (int k = 0; k < nDock(); k++) {
            final int pos = k;
            final String voce = vocDock(k);
            final App t = trova(pacchetto(voce)), f = t;
            ImageView iv = new ImageView(this);
            if (t != null) {
                // copia propria: la stessa icona disegnata anche nello stagno cambierebbe posizione al dock
                Drawable d = icona(t);
                Drawable.ConstantState cs = d.getConstantState();
                iv.setImageDrawable(cs != null ? cs.newDrawable(getResources()).mutate() : d);
                iv.setOnClickListener(v -> avvia(voce));
            } else iv.setOnClickListener(v -> scegliDock(pos));
            iv.setOnLongClickListener(v -> {
                PopupMenu m = new PopupMenu(this, v);
                m.getMenu().add(0, 10, 0, L.t("Cambia app nel dock…"));
                if (f != null) { m.getMenu().add(0, 11, 0, L.t("Info app")); }
                m.setOnMenuItemClickListener(it -> {
                    if (it.getItemId() == 10) scegliDock(pos);
                    else startActivity(new Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS, Uri.parse("package:" + f.pkg)));
                    return true;
                });
                m.show();
                return true;
            });
            LinearLayout.LayoutParams l = new LinearLayout.LayoutParams(0, px(54), 1);
            iv.setLayoutParams(l);
            dock.addView(iv);
        }
    }

    void scegliDock(int pos) {
        impost.mostra(() -> impost.paginaUnaApp(L.t("DOCK · POSTO ") + (pos + 1), true,
                k -> { prefs.edit().putString("dock_" + pos, k).apply(); disegnaDock(); }));
    }

    void lancia(App a) {
        if (a.pkg.equals(getPackageName())) { chiudiRicerca(); impost.apriPrincipale(); return; }
        try {
            Intent i = new Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_LAUNCHER)
                    .setComponent(a.cn()).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_RESET_TASK_IF_NEEDED);
            startActivity(i);
            h.postDelayed(this::chiudiRicerca, 400);
        } catch (Exception e) { Toast.makeText(this, L.t("Impossibile aprire ") + a.nome, Toast.LENGTH_SHORT).show(); }
    }

    void apri(String pkg) {
        for (App a : app) if (a.pkg.equals(pkg)) { lancia(a); return; }
        Intent i = getPackageManager().getLaunchIntentForPackage(pkg);
        if (i != null) startActivity(i.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK));
    }

    void menuApp(View v, App a) { menuApp(v, a, null); }

    /** Menu di un'app; da = cartella in cui la si sta guardando (o null). */
    void menuApp(View v, App a, Scheda da) {
        PopupMenu m = new PopupMenu(this, v);
        m.getMenu().add(0, 3, 0, L.t("Metti nella home"));
        if (da != null && da.contenuto.equals("mano")) m.getMenu().add(0, 4, 0, L.t("Togli dalla cartella"));
        Menu pag = m.getMenu().addSubMenu(L.t("Schede della home…"));
        for (int k = 0; k < schede.size(); k++) {
            Scheda sc = schede.get(k);
            if (!sc.contenuto.equals("mano")) continue;   // le schede automatiche si riempiono da sole
            MenuItem it = pag.add(2, 200 + k, k, sc.nome.toUpperCase(IT));
            it.setCheckable(true).setChecked(sc.app.contains(a.pkg));
        }
        Menu sposta = m.getMenu().addSubMenu(L.t("Categoria nel cassetto…"));
        for (int k = 0; k < CATEGORIE.length; k++) sposta.add(3, 300 + k, k, L.t(CATEGORIE[k]));
        Menu nelDock = m.getMenu().addSubMenu(L.t("Metti nel dock…"));
        for (int k = 0; k < nDock(); k++) nelDock.add(1, 100 + k, k, L.t("Posizione ") + (k + 1));
        m.getMenu().add(0, 5, 0, L.t("Nome e icona…"));
        m.getMenu().add(0, 6, 0, nascoste.app.contains(a.pkg) ? L.t("Non nascondere più") : L.t("Nascondi"));
        m.getMenu().add(0, 1, 0, L.t("Info app"));
        m.getMenu().add(0, 2, 0, L.t("Disinstalla"));
        m.setOnMenuItemClickListener(it -> {
            int id = it.getItemId();
            if (id == 1) {
                startActivity(new Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS, Uri.parse("package:" + a.pkg)));
            } else if (id == 3) {
                if (aggiungiIcona(a.pkg)) Toast.makeText(this, a.nome + L.t(" è nella home"), Toast.LENGTH_SHORT).show();
            } else if (id == 5) {
                if (cartellaAperta()) chiudiCartella();
                impost.icone.apriApp(a.pkg);
            } else if (id == 6) {
                if (!nascoste.app.remove(a.pkg)) {
                    nascoste.app.add(a.pkg);
                    Toast.makeText(this, L.t("La ritrovi in Impostazioni, Icone"), Toast.LENGTH_SHORT).show();
                }
                schedeCambiate();
                if (cassettoAperto()) riempiCassetto();
            } else if (id == 4) {
                da.app.remove(a.pkg);
                salvaSchede(); rifaiBlocco(da.id); apriCartella(da);
            } else if (id == 2) {
                startActivity(new Intent(Intent.ACTION_DELETE, Uri.parse("package:" + a.pkg)));
            } else if (id >= 100 && id < 100 + DOCK_MAX) {
                prefs.edit().putString("dock_" + (id - 100), a.pkg).apply();
                disegnaDock();
            } else if (id >= 200 && id < 200 + schede.size()) {
                Scheda sc = schede.get(id - 200);
                if (sc.app.contains(a.pkg)) sc.app.remove(a.pkg); else sc.app.add(a.pkg);
                salvaSchede();
                mostraGriglia();
            } else if (id >= 300 && id < 300 + CATEGORIE.length) {
                prefs.edit().putString("g_" + a.pkg, CATEGORIE[id - 300]).apply();
                cassettoSporco = true;
                if (cassettoAperto()) riempiCassetto();
            }
            return true;
        });
        m.show();
    }

    void nascondiTastieraDi(View v) {
        ((InputMethodManager) getSystemService(INPUT_METHOD_SERVICE)).hideSoftInputFromWindow(v.getWindowToken(), 0);
    }

    /** Pressione lunga sull'acqua dello stagno. */
    void menuAcqua() {
        PopupMenu pm = new PopupMenu(this, stagno, Gravity.CENTER);
        Scheda sc = scheda(schedaAttiva);
        if (sc != null) pm.getMenu().add(0, 1, 0, L.t("✎  Personalizza scheda ") + sc.nome.toUpperCase(IT));
        pm.getMenu().add(0, 2, 1, L.t("▦  Modifica home (blocchi)"));
        pm.getMenu().add(0, 3, 2, L.t("⚙  Impostazioni"));
        pm.setOnMenuItemClickListener(it -> {
            if (it.getItemId() == 1 && sc != null) impost.apriScheda(sc);
            else if (it.getItemId() == 2) mostraModifica(true);
            else impost.apriPrincipale();
            return true;
        });
        pm.show();
    }

    void scegliFoto(Scheda sc) {
        fotoInAttesa = sc.id;
        startActivityForResult(new Intent(Intent.ACTION_OPEN_DOCUMENT).addCategory(Intent.CATEGORY_OPENABLE).setType("image/*"), RC_FOTO);
    }

    void scegliAppScheda(Scheda sc, Runnable dopo) {
        List<App> el = new ArrayList<>(app);
        el.removeIf(a -> a.pkg.equals(getPackageName()));
        el.sort((a, b) -> {   // prima quelle già nella scheda, poi le altre in ordine alfabetico
            boolean x = sc.app.contains(a.pkg), y = sc.app.contains(b.pkg);
            return x != y ? (x ? -1 : 1) : a.nome.compareToIgnoreCase(b.nome);
        });
        String[] nomi = new String[el.size()];
        boolean[] sel = new boolean[el.size()];
        for (int i = 0; i < nomi.length; i++) { nomi[i] = el.get(i).nome; sel[i] = sc.app.contains(el.get(i).pkg); }
        new android.app.AlertDialog.Builder(this, android.R.style.Theme_DeviceDefault_Dialog_Alert)
                .setTitle(L.t("App di ") + sc.nome.toUpperCase(IT))
                .setMultiChoiceItems(nomi, sel, (d, i, v) -> sel[i] = v)
                .setPositiveButton("OK", (d, w) -> {
                    List<String> nuovo = new ArrayList<>();
                    for (String p : sc.app) for (int i = 0; i < el.size(); i++) if (el.get(i).pkg.equals(p) && sel[i]) nuovo.add(p);
                    for (int i = 0; i < el.size(); i++) if (sel[i] && !nuovo.contains(el.get(i).pkg)) nuovo.add(el.get(i).pkg);
                    sc.app.clear(); sc.app.addAll(nuovo);
                    dopo.run();
                })
                .setNegativeButton(L.t("Annulla"), null)
                .show();
    }

    void nascondiTastiera() {
        ((InputMethodManager) getSystemService(INPUT_METHOD_SERVICE)).hideSoftInputFromWindow(cassettoCerca.getWindowToken(), 0);
    }

    // ---------------------------------------------------------------- ora e data
    void aggiornaOra() {
        Date d = new Date();
        ora.setText(new SimpleDateFormat(prefs.getBoolean("ora_12h", false) ? "h:mm" : "HH:mm", IT).format(d));
        samurai.setVisibility(prefs.getBoolean("ora_samurai", true) ? View.VISIBLE : View.GONE);
        blocMeteo.setVisibility(prefs.getBoolean("ora_meteo", true) ? View.VISIBLE : View.INVISIBLE);
        data.setText(new SimpleDateFormat("EEEE · d MMM", IT).format(d).toUpperCase(IT).replace(".", ""));
    }

    // ---------------------------------------------------------------- agenda
    void aggiornaAgenda() {
        agenda.removeAllViews();
        if (checkSelfPermission(Manifest.permission.READ_CALENDAR) != PackageManager.PERMISSION_GRANTED) {
            TextView t = testo(L.t("Tocca qui per mostrare il calendario"), 13, GRIGIO, false);
            t.setOnClickListener(v -> requestPermissions(new String[]{Manifest.permission.READ_CALENDAR}, 1));
            agenda.addView(t);
            return;
        }
        long ora = System.currentTimeMillis();
        Uri.Builder u = CalendarContract.Instances.CONTENT_URI.buildUpon();
        ContentUris.appendId(u, ora - 86400000L);
        ContentUris.appendId(u, ora + prefs.getInt("agenda_giorni", 14) * 86400000L);
        String[] proj = {CalendarContract.Instances.TITLE, CalendarContract.Instances.BEGIN, CalendarContract.Instances.END,
                CalendarContract.Instances.EVENT_LOCATION, CalendarContract.Instances.ALL_DAY, CalendarContract.Instances.EVENT_ID};
        int n = 0;
        try (Cursor c = getContentResolver().query(u.build(), proj, CalendarContract.Instances.VISIBLE + "=1", null,
                CalendarContract.Instances.BEGIN + " ASC")) {
            while (c != null && c.moveToNext() && n < 20) {
                long fine = c.getLong(2);
                if (fine < ora) continue;
                aggiungiEvento(c.getString(0), c.getLong(1), c.getString(3), c.getInt(4) == 1, n == 0, c.getLong(5), c.getLong(2));
                n++;
            }
        } catch (Exception ignored) {}
        if (n == 0) agenda.addView(testo(L.t("Nessun impegno nei prossimi giorni"), 13, GRIGIO, false));
    }

    void aggiungiEvento(String titolo, long inizio, String luogo, boolean tuttoIlGiorno, boolean primo, long idEvento, long fine) {
        Calendar ev = Calendar.getInstance(); ev.setTimeInMillis(inizio);
        SimpleDateFormat fg = new SimpleDateFormat("EEE", IT), fn = new SimpleDateFormat("d", IT), fh = new SimpleDateFormat("HH:mm", IT);
        if (tuttoIlGiorno) { TimeZone u = TimeZone.getTimeZone("UTC"); ev.setTimeZone(u); fg.setTimeZone(u); fn.setTimeZone(u); }
        String orario = tuttoIlGiorno ? L.t("tutto il giorno") : fh.format(new Date(inizio)) + " – " + fh.format(new Date(fine));
        int colore = primo ? RO : AZ;

        LinearLayout r = new LinearLayout(this);
        r.setGravity(Gravity.CENTER_VERTICAL);
        // riquadro giorno: GIO / 10
        LinearLayout gg = new LinearLayout(this); gg.setOrientation(LinearLayout.VERTICAL); gg.setGravity(Gravity.CENTER);
        GradientDrawable b = new GradientDrawable();
        b.setColor((colore & 0x00FFFFFF) | 0x1F000000); b.setStroke(px(1), (colore & 0x00FFFFFF) | 0xB3000000); b.setCornerRadius(px(2));
        gg.setBackground(b);
        TextView gs = testo(fg.format(ev.getTime()).toUpperCase(IT).replace(".", ""), 8, colore, true); gs.setLetterSpacing(0.1f);
        TextView gn = testo(fn.format(ev.getTime()), 16, TESTO, true);
        gs.setGravity(Gravity.CENTER); gn.setGravity(Gravity.CENTER);
        gg.addView(gs, lp(-1, -2)); LinearLayout.LayoutParams lgn = lp(-1, -2); lgn.topMargin = px(1); gg.addView(gn, lgn);
        r.addView(gg, lp(px(36), px(40)));
        LinearLayout t = new LinearLayout(this); t.setOrientation(LinearLayout.VERTICAL);
        t.setPadding(px(8), 0, 0, 0);
        TextView q = testo(orario, 10, colore, false);
        TextView ti = testo(titolo == null ? L.t("(senza titolo)") : titolo, 13, TESTO, true);
        ti.setSingleLine(); ti.setEllipsize(TextUtils.TruncateAt.END);
        t.addView(q);
        LinearLayout.LayoutParams l2 = lp(-1, -2); l2.topMargin = px(3);
        t.addView(ti, l2);
        r.addView(t, new LinearLayout.LayoutParams(0, -2, 1));
        LinearLayout.LayoutParams lr = lp(-1, -2); lr.bottomMargin = px(9);
        r.setOnClickListener(v -> {
            try {
                startActivity(new Intent(Intent.ACTION_VIEW, ContentUris.withAppendedId(CalendarContract.Events.CONTENT_URI, idEvento))
                        .putExtra(CalendarContract.EXTRA_EVENT_BEGIN_TIME, inizio).putExtra(CalendarContract.EXTRA_EVENT_END_TIME, fine)
                        .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK));
            } catch (Exception e) { avvia("@calendario"); }
        });
        agenda.addView(r, lr);
    }

    static boolean stessoGiorno(Calendar a, Calendar b) {
        return a.get(Calendar.YEAR) == b.get(Calendar.YEAR) && a.get(Calendar.DAY_OF_YEAR) == b.get(Calendar.DAY_OF_YEAR);
    }

    @Override public void onRequestPermissionsResult(int rc, String[] p, int[] r) { aggiornaAgenda(); aggiornaPosizione(); impost.ripreso(); }

    // ---------------------------------------------------------------- meteo (Open-Meteo, senza chiave)
    void aggiornaMeteo(boolean forza) {
        final double[] q = coordinate();
        if (q == null) {
            meteoIcona.setImageResource(R.drawable.ic_cloud);
            meteoOra.setText("—"); meteoMinMax.setText("");
            meteoLuogo.setText(L.t("SCEGLI LA CITTÀ"));
            return;
        }
        String js = prefs.getString("meteo16", null);
        if (js != null) mostraMeteo(js);
        long eta = System.currentTimeMillis() - prefs.getLong("meteo_t", 0);
        if (!forza && js != null && eta < 30 * 60000L) return;
        new Thread(() -> {
            try {
                URL u = new URL("https://api.open-meteo.com/v1/forecast?latitude=" + q[0] + "&longitude=" + q[1]
                        + "&current=temperature_2m,weather_code,is_day&daily=weather_code,temperature_2m_max,temperature_2m_min"
                        + "&timezone=auto&forecast_days=16");
                HttpURLConnection c = (HttpURLConnection) u.openConnection();
                c.setConnectTimeout(8000); c.setReadTimeout(8000);
                StringBuilder sb = new StringBuilder();
                try (BufferedReader r = new BufferedReader(new InputStreamReader(c.getInputStream()))) {
                    String l; while ((l = r.readLine()) != null) sb.append(l);
                }
                String s = sb.toString();
                new JSONObject(s); // valido?
                prefs.edit().putString("meteo16", s).putLong("meteo_t", System.currentTimeMillis()).apply();
                h.post(() -> mostraMeteo(s));
            } catch (Exception ignored) {}
        }).start();
    }

    static String descrizione(int c) {
        if (c == 0) return L.t("SERENO");
        if (c <= 2) return L.t("POCO NUVOLOSO");
        if (c == 3) return L.t("NUVOLOSO");
        if (c == 45 || c == 48) return L.t("NEBBIA");
        if (c >= 51 && c <= 57) return L.t("PIOVIGGINE");
        if ((c >= 61 && c <= 67) || (c >= 80 && c <= 82)) return L.t("PIOGGIA");
        if ((c >= 71 && c <= 77) || c == 85 || c == 86) return L.t("NEVE");
        if (c >= 95) return L.t("TEMPORALE");
        return "";
    }

    static int iconaMeteo(int c, boolean giorno) {
        if (c <= 1) return giorno ? R.drawable.ic_sun : R.drawable.ic_moon;
        if (c <= 3) return R.drawable.ic_cloud;
        if (c == 45 || c == 48) return R.drawable.ic_cloud_fog;
        if ((c >= 71 && c <= 77) || c == 85 || c == 86) return R.drawable.ic_cloud_snow;
        if (c >= 95) return R.drawable.ic_cloud_storm;
        return R.drawable.ic_cloud_rain;
    }

    void mostraMeteo(String s) {
        meteoLuogo.setText(nomeLuogo().toUpperCase(IT));
        try {
            JSONObject j = new JSONObject(s);
            JSONObject cur = j.getJSONObject("current");
            JSONObject d = j.getJSONObject("daily");
            int code = cur.getInt("weather_code");
            meteoIcona.setImageResource(iconaMeteo(code, cur.optInt("is_day", 1) == 1));
            meteoOra.setText(Math.round(cur.getDouble("temperature_2m")) + "°");
            JSONArray mx = d.getJSONArray("temperature_2m_max"), mn = d.getJSONArray("temperature_2m_min");
            meteoMinMax.setText("▲" + Math.round(mx.getDouble(0)) + "° ▼" + Math.round(mn.getDouble(0)) + "° · " + descrizione(code));
        } catch (Exception ignored) {}
    }

    static CharSequence colorato(String s, int col) {
        SpannableString sp = new SpannableString(s);
        sp.setSpan(new android.text.style.ForegroundColorSpan(col), 0, s.length(), 0);
        return sp;
    }

    // ---------------------------------------------------------------- musica (sessioni multimediali)
    final MediaController.Callback cb = new MediaController.Callback() {
        @Override public void onMetadataChanged(MediaMetadata m) { mostraMusica(); }
        @Override public void onPlaybackStateChanged(PlaybackState s) { mostraMusica(); }
        @Override public void onSessionDestroyed() { collegaMusica(); }
    };

    final MediaSessionManager.OnActiveSessionsChangedListener cambio = l -> collegaMusica();
    boolean ascoltoSessioni = false;

    void collegaMusica() {
        ComponentName cn = new ComponentName(this, Musica.class);
        msm = (MediaSessionManager) getSystemService(MEDIA_SESSION_SERVICE);
        List<MediaController> l;
        try {
            l = msm.getActiveSessions(cn);
            if (!ascoltoSessioni) { msm.addOnActiveSessionsChangedListener(cambio, cn); ascoltoSessioni = true; }
        } catch (SecurityException e) {
            musTitolo.setText(L.t("Collega la musica"));
            musArtista.setText(L.t("Tocca per dare il permesso (accesso notifiche)"));
            musTitolo.setOnClickListener(v -> startActivity(new Intent(Settings.ACTION_NOTIFICATION_LISTENER_SETTINGS)));
            return;
        }
        MediaController scelto = null;
        String preferita = pacchetto(musicaApp());
        for (MediaController m : l) {
            boolean vera = m.getMetadata() != null && m.getMetadata().getString(MediaMetadata.METADATA_KEY_TITLE) != null;
            boolean installata = false;
            for (App a : app) if (a.pkg.equals(m.getPackageName())) { installata = true; break; }
            if (!vera || !installata) continue;
            if (m.getPackageName().equals(preferita)) { scelto = m; break; }
            if (scelto == null) scelto = m;
        }
        if (controller != null) controller.unregisterCallback(cb);
        controller = scelto;
        if (controller != null) controller.registerCallback(cb, h);
        mostraMusica();
    }

    void mostraMusica() {
        if (controller == null || controller.getMetadata() == null) {
            musTitolo.setText("Spotify");
            musArtista.setText(L.t("Niente in riproduzione · tocca per aprire"));
            musCopertina.setImageResource(R.drawable.ic_music);
            musCopertina.setColorFilter(Colori.alfa(Main.AZ, 0x80));
            musCopertina.setScaleType(ImageView.ScaleType.CENTER_INSIDE);
            musPlay.setImageResource(R.drawable.ic_player_play);
            musBarraPiena.getLayoutParams().width = 0; musBarraPiena.requestLayout();
            visual.suona(false);
            return;
        }
        MediaMetadata m = controller.getMetadata();
        musTitolo.setText(m.getString(MediaMetadata.METADATA_KEY_TITLE));
        String ar = m.getString(MediaMetadata.METADATA_KEY_ARTIST), al = m.getString(MediaMetadata.METADATA_KEY_ALBUM);
        musArtista.setText((ar == null ? "" : ar) + (al == null || al.isEmpty() ? "" : " · " + al));
        Bitmap b = m.getBitmap(MediaMetadata.METADATA_KEY_ALBUM_ART);
        if (b == null) b = m.getBitmap(MediaMetadata.METADATA_KEY_ART);
        if (b != null) {
            musCopertina.clearColorFilter();
            musCopertina.setScaleType(ImageView.ScaleType.CENTER_CROP);
            musCopertina.setImageBitmap(b);
        }
        PlaybackState s = controller.getPlaybackState();
        boolean suona = s != null && s.getState() == PlaybackState.STATE_PLAYING;
        musPlay.setImageResource(suona ? R.drawable.ic_player_pause : R.drawable.ic_player_play);
        visual.suona(suona && hasWindowFocus());
        h.removeCallbacks(avanzamento);
        avanzamento.run();
    }

    final Runnable avanzamento = new Runnable() {
        public void run() {
            if (controller == null) return;
            PlaybackState s = controller.getPlaybackState();
            MediaMetadata m = controller.getMetadata();
            if (s == null || m == null) return;
            long dur = m.getLong(MediaMetadata.METADATA_KEY_DURATION);
            long pos = s.getPosition();
            if (s.getState() == PlaybackState.STATE_PLAYING)
                pos += (long) ((SystemClock.elapsedRealtime() - s.getLastPositionUpdateTime()) * s.getPlaybackSpeed());
            int w = musBarra.getWidth();
            musBarraPiena.getLayoutParams().width = dur > 0 ? (int) Math.min(w, w * pos / dur) : 0;
            musBarraPiena.requestLayout();
            if (s.getState() == PlaybackState.STATE_PLAYING) h.postDelayed(this, 1000);
        }
    };

    void comando(int c) {
        if (controller == null) { apriMusica(); return; }
        MediaController.TransportControls t = controller.getTransportControls();
        PlaybackState s = controller.getPlaybackState();
        if (c == 0) t.skipToPrevious();
        else if (c == 2) t.skipToNext();
        else if (s != null && s.getState() == PlaybackState.STATE_PLAYING) t.pause();
        else t.play();
    }

    void apriMusica() {
        avvia(controller != null && controller.getMetadata() != null ? controller.getPackageName() : musicaApp());
    }

    /** App di musica preferita: quella scelta, altrimenti Spotify se c'è, altrimenti quella del telefono. */
    String musicaApp() { return sceltaO("mus_app", "com.spotify.music", "@musica"); }

    /** Tasti del riquadro navigazione (1 o 2). */
    String navigaApp(int k) { return k == 1 ? sceltaO("nav_1", "com.waze", "@mappe") : prefs.getString("nav_2", "@mappe"); }

    /** App aperta toccando il meteo; "" = nessuna. */
    String meteoApp() { return sceltaO("meteo_app", "com.nothing.weather", ""); }

    String sceltaO(String chiave, String proposta, String riserva) {
        String k = prefs.getString(chiave, "");
        if (!k.isEmpty()) return k;
        return trova(proposta) != null ? proposta : riserva;
    }

    @Override public void onWindowFocusChanged(boolean f) {
        super.onWindowFocusChanged(f);
        PlaybackState s = controller == null ? null : controller.getPlaybackState();
        visual.suona(f && s != null && s.getState() == PlaybackState.STATE_PLAYING);
    }

    // ---------------------------------------------------------------- tendina notifiche (scorri giù sull'ora)
    class TendinaNotifiche implements View.OnTouchListener {
        float y0;
        public boolean onTouch(View v, MotionEvent e) {
            if (e.getAction() == MotionEvent.ACTION_DOWN) { y0 = e.getRawY(); return true; }
            if (e.getAction() == MotionEvent.ACTION_UP && e.getRawY() - y0 > px(40)) {
                try {
                    Object sb = getSystemService("statusbar");
                    sb.getClass().getMethod("expandNotificationsPanel").invoke(sb);
                } catch (Exception ignored) {}
            }
            return true;
        }
    }

    /** Categorie del cassetto, in quest'ordine. */
    static final String[] CATEGORIE = {"MEDIA", "SOCIAL", "BANCHE", "LAVORO", "GIOCHI", "SHOPPING", "VIAGGI", "CASA", "UTILITÀ"};

    // ---------------------------------------------------------------- schede del pannello (personalizzabili)
    /** assets/home.txt: dock, schede predefinite (NOME=pkg,pkg…), luogo, lat, lon. */
    Map<String, String> leggiHome() {
        Map<String, String> m = new LinkedHashMap<>();
        try (BufferedReader r = new BufferedReader(new InputStreamReader(getAssets().open("home.txt"), "UTF-8"))) {
            String l;
            while ((l = r.readLine()) != null) {
                l = l.trim();
                int i = l.indexOf('=');
                if (l.startsWith("#") || i <= 0) continue;
                m.put(l.substring(0, i).trim(), l.substring(i + 1).trim());
            }
        } catch (IOException ignored) {}
        return m;
    }

    boolean installata(String pkg) { return getPackageManager().getLaunchIntentForPackage(pkg) != null; }

    void caricaSchede() {
        nascoste.app.clear();
        for (String p : prefs.getString("nascoste", "").split(",")) if (!p.isEmpty()) nascoste.app.add(p);
        String dk = leggiHome().get("dock");
        if (dk != null) dockHome = dk.split("\\s*,\\s*");
        schede.clear();
        try {
            JSONArray a = new JSONArray(prefs.getString("schede", ""));
            for (int i = 0; i < a.length(); i++) schede.add(Scheda.da(a.getJSONObject(i)));
            return;
        } catch (Exception ignored) {}
        // prima volta: schede di home.txt (contenuto già scelto a mano sul telefono, se c'era: prefs pag_<NOME>)
        for (Map.Entry<String, String> e : leggiHome().entrySet()) {
            String k = e.getKey();
            if (k.equals("dock") || k.equals("luogo") || k.equals("lat") || k.equals("lon")) continue;
            Scheda sc = new Scheda("s" + schede.size(), L.t(k));
            String v = prefs.getString("pag_" + k, e.getValue());
            for (String p : v.split(",")) if (!p.trim().isEmpty() && installata(p.trim())) sc.app.add(p.trim());
            if (!sc.app.isEmpty()) schede.add(sc);   // niente schede vuote su un telefono senza quelle app
        }
        salvaSchede();
    }

    void salvaSchede() {
        JSONArray a = new JSONArray();
        for (Scheda sc : schede) a.put(sc.json());
        SharedPreferences.Editor e = prefs.edit().putString("schede", a.toString()).putString("nascoste", String.join(",", nascoste.app));
        for (Scheda sc : cartelle.values()) e.putString("cart_" + sc.id.substring(2), sc.json().toString());
        e.apply();
    }

    Scheda scheda(String id) { for (Scheda sc : schede) if (sc.id.equals(id)) return sc; return null; }

    /** App della scheda secondo contenuto e ordine scelti. */
    List<App> contenuto(Scheda sc) {
        List<App> l = new ArrayList<>();
        switch (sc.contenuto) {
            case "categoria": for (App a : app) if (gruppo(a.pkg).equals(sc.categoria) && !nascoste.app.contains(a.pkg)) l.add(a); break;
            case "usate": {
                List<App> t = new ArrayList<>(app);
                t.sort((x, y) -> Long.compare(uso(y), uso(x)));
                for (App a : t) { if (l.size() >= 20 || uso(a) == 0) break; if (!nascoste.app.contains(a.pkg)) l.add(a); }
                break;
            }
            default: for (String p : sc.app) { App a = trova(p); if (a != null) l.add(a); }
        }
        if (sc.ordine.equals("uso")) l.sort((x, y) -> Long.compare(uso(y), uso(x)));
        else if (sc.ordine.equals("az") || !sc.contenuto.equals("mano")) l.sort((x, y) -> x.nome.compareToIgnoreCase(y.nome));
        return l;
    }

    /** Aggiorna barra delle schede e stagno dopo una modifica. */
    void schedeCambiate() {
        salvaSchede();
        if (scheda(schedaAttiva) == null) schedaAttiva = "";
        disegnaSchede();
        mostraGriglia();
        for (String id : new ArrayList<>(cartelle.keySet())) rifaiBlocco(id);
        cassettoSporco = true;
    }

    final Map<String, Bitmap> fotoCache = new HashMap<>();

    Bitmap fotoScheda(Scheda sc) {
        if (sc.foto.isEmpty()) return null;
        Bitmap b = fotoCache.get(sc.foto);
        if (b != null) return b;
        try {
            Uri u = Uri.parse(sc.foto);
            BitmapFactory.Options o = new BitmapFactory.Options(); o.inJustDecodeBounds = true;
            try (InputStream in = getContentResolver().openInputStream(u)) { BitmapFactory.decodeStream(in, null, o); }
            int lato = Math.max(o.outWidth, o.outHeight), s2 = 1;
            while (lato / (s2 * 2) >= 1200) s2 *= 2;
            BitmapFactory.Options o2 = new BitmapFactory.Options(); o2.inSampleSize = s2;
            try (InputStream in = getContentResolver().openInputStream(u)) { b = BitmapFactory.decodeStream(in, null, o2); }
            if (b != null) fotoCache.put(sc.foto, b);
        } catch (Exception ignored) {}
        return b;
    }

    App trova(String pkg) { for (App a : app) if (a.pkg.equals(pkg)) return a; return null; }

    // ---------------------------------------------------------------- app "speciali" (funzionano su qualsiasi telefono)
    static final String[][] SPECIALI = {{"@fotocamera", L.t("Fotocamera")}, {"@calcolatrice", L.t("Calcolatrice")}, {"@sveglie", L.t("Sveglie")},
            {"@calendario", L.t("Calendario")}, {"@mappe", L.t("Mappe")}, {"@musica", L.t("Musica")},
            {"@telefono", L.t("Telefono")}, {"@messaggi", L.t("Messaggi")}, {"@browser", "Browser"}};

    Intent intentoSpeciale(String k) {
        switch (k) {
            case "@fotocamera": return new Intent(android.provider.MediaStore.INTENT_ACTION_STILL_IMAGE_CAMERA);
            case "@sveglie": return new Intent(android.provider.AlarmClock.ACTION_SHOW_ALARMS);
            case "@calcolatrice": return new Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_APP_CALCULATOR);
            case "@calendario": return new Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_APP_CALENDAR);
            case "@mappe": return new Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_APP_MAPS);
            case "@musica": return new Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_APP_MUSIC);
            case "@telefono": return new Intent(Intent.ACTION_DIAL);
            case "@messaggi": return new Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_APP_MESSAGING);
            case "@browser": return new Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_APP_BROWSER);
        }
        return null;
    }

    /** Pacchetto che risponde a una voce speciale (per l'icona), o la voce stessa se è un'app. */
    String pacchetto(String k) {
        if (!k.startsWith("@")) return k;
        Intent i = intentoSpeciale(k);
        if (i == null) return "";
        ResolveInfo pre = getPackageManager().resolveActivity(i, 0);   // l'app predefinita, se ce n'è una
        if (pre != null && pre.activityInfo != null && trova(pre.activityInfo.packageName) != null) return pre.activityInfo.packageName;
        List<ResolveInfo> l = getPackageManager().queryIntentActivities(i, 0);
        for (ResolveInfo r : l) if (r.activityInfo != null && !r.activityInfo.packageName.equals("android")) return r.activityInfo.packageName;
        return "";
    }

    String nomeDi(String k) {
        for (String[] s : SPECIALI) if (s[0].equals(k)) return s[1];
        App a = trova(k);
        return a == null ? k : a.nome;
    }

    Drawable iconaDi(String k) {
        App a = trova(pacchetto(k));
        if (a != null) return icona(a);
        try { return getPackageManager().getApplicationIcon(pacchetto(k)); } catch (Exception e) { return getDrawable(R.drawable.ic_search); }
    }

    void avvia(String k) {
        if (k.startsWith("@")) {
            try { startActivity(intentoSpeciale(k).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)); return; } catch (Exception ignored) {}
            String p = pacchetto(k);
            if (!p.isEmpty()) apri(p);
        } else apri(k);
    }

    boolean menuTasto;   // menu di un tasto aperto: la pressione lunga non deve anche far partire la modifica dei blocchi

    /** Tasto rotondo con icona e nome (tasti rapidi, navigazione); chiave = preferenza che dice quale app apre. */
    View tasto(String k, String chiave, String blocco) {
        LinearLayout v = new LinearLayout(this);
        v.setOrientation(LinearLayout.VERTICAL);
        v.setGravity(Gravity.CENTER_HORIZONTAL);
        ImageView iv = new ImageView(this);
        iv.setImageDrawable(iconaDi(k));
        v.addView(iv, lp(px(44), px(44)));
        TextView t = testo(nomeDi(k), 10, TESTO, false);
        t.setSingleLine(); t.setEllipsize(TextUtils.TruncateAt.END);
        LinearLayout.LayoutParams l = lp(-2, -2); l.topMargin = px(3);
        v.addView(t, l);
        v.setOnClickListener(x -> avvia(k));
        v.setOnLongClickListener(x -> {
            menuTasto = true;
            PopupMenu m = new PopupMenu(this, v);
            m.getMenu().add(0, 1, 0, L.t("Cambia app…"));
            m.getMenu().add(0, 2, 1, L.t("Impostazioni dei tasti…"));
            m.getMenu().add(0, 3, 2, L.t("Sposta i blocchi"));
            m.setOnMenuItemClickListener(it -> {
                if (it.getItemId() == 1) impost.mostra(() -> impost.paginaUnaApp(L.t("CAMBIA TASTO"), true,
                        n -> { prefs.edit().putString(chiave, n).apply(); rifaiBlocco(blocco); }));
                else if (it.getItemId() == 2) impost.apriBlocco(blocco);
                else mostraModifica(true);
                return true;
            });
            m.setOnDismissListener(d -> menuTasto = false);
            m.show();
            return true;
        });
        return v;
    }

    static final String[] RAPIDI_BASE = {"@fotocamera", "@calcolatrice", "@sveglie", "@calendario"};

    // ---------------------------------------------------------------- icone libere e cartelle nella home
    /** Icona libera "i:<n>": prefs ic_<n> = app o voce speciale. */
    View vistaIcona(String id) {
        String n = id.substring(2), k = prefs.getString("ic_" + n, "");
        if (k.isEmpty()) return null;
        VistaIcona v = new VistaIcona(this, dp, fReg, false, prefs.getBoolean("ic_nome_" + n, true) ? nomeDi(k) : "", Arrays.asList(iconaDi(k)));
        v.setContentDescription(nomeDi(k));
        v.setOnClickListener(x -> { if (k.startsWith("@") || trova(k) != null) avvia(k); else impost.apriBlocco(id); });
        return v;
    }

    /** Cartelle della home, "f:<n>": stesse opzioni di una scheda, salvate in prefs cart_<n>. */
    final Map<String, Scheda> cartelle = new HashMap<>();

    Scheda cartella(String id) {
        Scheda sc = cartelle.get(id);
        if (sc == null) {
            try { sc = Scheda.da(new JSONObject(prefs.getString("cart_" + id.substring(2), ""))); } catch (Exception e) { return null; }
            sc.id = id;
            cartelle.put(id, sc);
        }
        return sc;
    }

    View vistaCartella(String id) {
        Scheda sc = cartella(id);
        if (sc == null) return null;
        List<Drawable> l = new ArrayList<>();
        for (App a : contenuto(sc)) { if (l.size() == 9) break; l.add(icona(a)); }
        VistaIcona v = new VistaIcona(this, dp, fReg, true, sc.nome, l);
        v.setContentDescription(L.t("Cartella ") + sc.nome);
        v.setOnClickListener(x -> apriCartella(sc));
        return v;
    }

    static String nuovoNumero() { return Long.toString(System.nanoTime(), 36); }

    boolean aggiungiIcona(String k) {
        String n = nuovoNumero();
        prefs.edit().putString("ic_" + n, k).apply();
        if (aggiungiBlocco("i:" + n, 2, 2, 2, 2)) return true;
        prefs.edit().remove("ic_" + n).apply();
        return false;
    }

    Scheda nuovaCartella(String nome) {
        Scheda sc = new Scheda("f:" + nuovoNumero(), nome);
        sc.ordine = "mano"; sc.colonne = 4; sc.icone = "L";
        cartelle.put(sc.id, sc);
        return sc;
    }

    void aggiungiCartella() {
        Scheda sc = nuovaCartella(L.t("Cartella"));
        salvaSchede();
        if (aggiungiBlocco(sc.id, 2, 2, 2, 2)) impost.apriBlocco(sc.id); else dimentica(sc.id);
    }

    /** Icona lasciata su un'altra icona → cartella nuova; su una cartella → ci entra. */
    void unisci(View icona, View sopra) {
        Griglia.Blocco da = griglia.b(icona), a = griglia.b(sopra);
        String p = pacchetto(prefs.getString("ic_" + da.id.substring(2), ""));
        if (trova(p) == null) return;
        if (a.id.startsWith("f:")) {
            Scheda sc = cartella(a.id);
            if (sc == null) return;
            if (!sc.contenuto.equals("mano")) {
                Toast.makeText(this, L.t("Questa cartella si riempie da sola: non ci si possono aggiungere app"), Toast.LENGTH_LONG).show();
                return;
            }
            if (!sc.app.contains(p)) sc.app.add(p);
            griglia.removeView(icona); dimentica(da.id);
            salvaSchede(); rifaiBlocco(sc.id);
        } else {
            String q = pacchetto(prefs.getString("ic_" + a.id.substring(2), ""));
            if (trova(q) == null || q.equals(p)) return;
            Scheda sc = nuovaCartella(L.t("Cartella"));
            sc.app.add(q); sc.app.add(p);
            salvaSchede();
            griglia.removeView(icona); griglia.removeView(sopra);
            dimentica(da.id); dimentica(a.id);
            Griglia.Blocco b = new Griglia.Blocco(sc.id, a.c, a.r, a.w, a.h);
            int[] m = misure(sc.id); b.minW = m[2]; b.minH = m[3];
            View v = vistaCartella(sc.id);
            griglia.addView(v, b);
            applicaAspetto(sc.id, v);
        }
        salvaBlocchi();
    }

    /** Cancella le preferenze di un'icona o cartella tolta. */
    void dimentica(String id) {
        String n = id.substring(2);
        SharedPreferences.Editor e = prefs.edit().remove("asp_c_" + id).remove("asp_f_" + id);
        if (id.startsWith("i:")) e.remove("ic_" + n).remove("ic_nome_" + n);
        else { cartelle.remove(id); e.remove("cart_" + n); }
        e.apply();
    }

    void rifaiIcone() {
        List<String> ids = new ArrayList<>();
        for (int q = 0; q < pagine.getChildCount(); q++) {
            Griglia g = pagine.pagina(q);
            for (int i = 0; i < g.getChildCount(); i++) ids.add(g.b(g.getChildAt(i)).id);
        }
        for (String id : ids) if (id.startsWith("i:") || id.startsWith("f:")) rifaiBlocco(id);
    }

    FrameLayout finestra;   // cartella aperta, sopra la home
    Scheda aperta;

    boolean cartellaAperta() { return aperta != null; }

    void chiudiCartella() { aperta = null; finestra.removeAllViews(); finestra.setVisibility(View.GONE); }

    void apriCartella(Scheda sc) {
        aperta = sc;
        finestra.removeAllViews();
        LinearLayout p = pannello(null);
        p.setClickable(true);
        LinearLayout testa = new LinearLayout(this); testa.setGravity(Gravity.CENTER_VERTICAL);
        TextView t = testo(sc.nome.toUpperCase(IT), 15, AZ, true); t.setLetterSpacing(0.2f);
        t.setSingleLine(); t.setEllipsize(TextUtils.TruncateAt.END);
        testa.addView(t, new LinearLayout.LayoutParams(0, -2, 1));
        TextView mod = testo(L.t("MODIFICA"), 11, GI, true); mod.setPadding(px(10), px(8), px(4), px(8));
        mod.setOnClickListener(v -> { chiudiCartella(); impost.apriBlocco(sc.id); });
        testa.addView(mod);
        p.addView(testa);
        int larg = getResources().getDisplayMetrics().widthPixels - px(48), cella = (larg - px(26)) / sc.colonne;
        int lato = Math.min(px(Math.round(sc.latoIcona())), cella - px(8));
        Impostazioni.Flusso gr = new Impostazioni.Flusso(this, 0);
        List<App> l = contenuto(sc);
        for (App a : l) {
            LinearLayout v = new LinearLayout(this);
            v.setOrientation(LinearLayout.VERTICAL); v.setGravity(Gravity.CENTER_HORIZONTAL);
            v.setPadding(0, px(8), 0, px(8));
            v.addView(new VistaIcona(this, dp, fReg, false, "", Arrays.asList(icona(a))), lp(lato, lato));
            if (sc.nomi) {
                TextView n = testo(a.nome, 11, TESTO, false);
                n.setSingleLine(); n.setEllipsize(TextUtils.TruncateAt.END); n.setGravity(Gravity.CENTER);
                LinearLayout.LayoutParams ln = lp(cella - px(6), -2); ln.topMargin = px(4);
                v.addView(n, ln);
            }
            v.setLayoutParams(new ViewGroup.LayoutParams(cella, -2));
            v.setContentDescription(a.nome);
            v.setOnClickListener(x -> lancia(a));
            v.setOnLongClickListener(x -> { menuApp(x, a, sc); return true; });
            gr.addView(v);
        }
        if (l.isEmpty()) p.addView(testo(L.t("Cartella vuota: tocca MODIFICA per scegliere le app"), 13, GRIGIO, false));
        ScrollView sv = new ScrollView(this);
        sv.setVerticalScrollBarEnabled(false);
        sv.addView(gr);
        p.addView(sv, new LinearLayout.LayoutParams(-1, -2, 1));
        FrameLayout.LayoutParams lf = new FrameLayout.LayoutParams(larg, -2, Gravity.CENTER);
        lf.topMargin = px(70); lf.bottomMargin = px(70);
        finestra.addView(p, lf);
        finestra.setVisibility(View.VISIBLE);
        p.setAlpha(0f); p.setScaleX(0.92f); p.setScaleY(0.92f);
        p.animate().alpha(1f).scaleX(1f).scaleY(1f).setDuration(140).start();
    }

    /** Rifà un blocco nostro (dopo un cambio di impostazioni) lasciandolo dov'è nella griglia. */
    void rifaiBlocco(String id) {
        View vecchio = fabbrica.get(id), nuovo;
        if (id.startsWith("i:") || id.startsWith("f:")) {
            nuovo = vistaBlocco(id);
            if (nuovo == null) return;
        } else if (id.equals("naviga")) { nuovo = costruisciNavigazione(); aggiornaNavigazione(); }
        else { applicaAspetto(id, vecchio != null ? vecchio : inPagina(id)); return; }
        if (id.equals("naviga")) fabbrica.put(id, nuovo);
        View inGriglia = inPagina(id);
        if (inGriglia != null) {
            ViewGroup.LayoutParams lp = inGriglia.getLayoutParams();
            Griglia g = (Griglia) inGriglia.getParent();
            int i = g.indexOfChild(inGriglia);
            g.removeView(inGriglia);
            g.addView(nuovo, i, lp);
        }
        applicaAspetto(id, nuovo);
    }

    /** Blocchi che di base non hanno né cornice né fondo. */
    static boolean nudo(String id) { return id.equals("ora") || id.startsWith("w:") || id.startsWith("i:") || id.startsWith("f:"); }

    /** Cornice e fondo scelti per il blocco. */
    void applicaAspetto(String id, View v) {
        if (v == null) return;
        boolean nudo = nudo(id);
        String c = prefs.getString("asp_c_" + id, nudo ? "nessuna" : "daemon");
        String f = prefs.getString("asp_f_" + id, nudo ? "trasparente" : "nero");
        Pannello p = v.getBackground() instanceof Pannello ? (Pannello) v.getBackground() : new Pannello(dp);
        p.cornice = c; p.fondoTipo = f;
        v.setBackground(p);
        p.invalidateSelf();
    }

    void apriMeteo() {
        if (coordinate() == null) { impost.mostra(impost::paginaCitta); return; }
        String k = meteoApp();
        if (k.isEmpty()) impost.apriBlocco("ora"); else avvia(k);
    }

    // ---------------------------------------------------------------- posizione per il meteo
    double[] coordinate() {
        if (prefs.getBoolean("meteo_pos", true) && prefs.contains("pos_lat"))
            return new double[]{prefs.getFloat("pos_lat", 0), prefs.getFloat("pos_lon", 0)};
        if (prefs.contains("meteo_lat")) return new double[]{prefs.getFloat("meteo_lat", 0), prefs.getFloat("meteo_lon", 0)};
        Map<String, String> hm = leggiHome();
        try { return new double[]{Double.parseDouble(hm.get("lat")), Double.parseDouble(hm.get("lon"))}; }
        catch (Exception e) { return null; }   // luogo sconosciuto: si invita a scegliere la città
    }

    String nomeLuogo() {
        if (prefs.getBoolean("meteo_pos", true) && prefs.contains("pos_lat")) return prefs.getString("pos_nome", "");
        if (prefs.contains("meteo_lat")) return prefs.getString("meteo_luogo", "");
        String l = leggiHome().get("luogo");
        return l == null ? "" : l;
    }

    void aggiornaPosizione() {
        if (!prefs.getBoolean("meteo_pos", true)) return;
        if (checkSelfPermission(Manifest.permission.ACCESS_COARSE_LOCATION) != PackageManager.PERMISSION_GRANTED) {
            if (!prefs.getBoolean("pos_chiesta", false)) {
                prefs.edit().putBoolean("pos_chiesta", true).apply();
                requestPermissions(new String[]{Manifest.permission.ACCESS_FINE_LOCATION, Manifest.permission.ACCESS_COARSE_LOCATION}, 2);
            }
            return;
        }
        android.location.LocationManager lm = getSystemService(android.location.LocationManager.class);
        android.location.Location migliore = null;
        for (String pr : lm.getProviders(true)) {
            try {
                android.location.Location l = lm.getLastKnownLocation(pr);
                if (l != null && (migliore == null || l.getTime() > migliore.getTime())) migliore = l;
            } catch (SecurityException ignored) {}
        }
        if (migliore != null) usaPosizione(migliore);
        else try {
            lm.getCurrentLocation(android.location.LocationManager.NETWORK_PROVIDER, null, getMainExecutor(), l -> { if (l != null) usaPosizione(l); });
        } catch (Exception ignored) {}
    }

    /** Nome del quartiere da OpenStreetMap (Nominatim, senza chiave); "" se non risponde. */
    static String quartiere(double lat, double lon) {
        try {
            URL u = new URL("https://nominatim.openstreetmap.org/reverse?format=json&zoom=16&accept-language=" + L.codice + "&lat=" + lat + "&lon=" + lon);
            HttpURLConnection c = (HttpURLConnection) u.openConnection();
            c.setRequestProperty("User-Agent", "DaemonSamuraiLauncher/0.8 (+https://github.com/Santaheavymetal/daemon-samurai-launcher)");   // richiesto da Nominatim
            c.setConnectTimeout(8000); c.setReadTimeout(8000);
            StringBuilder sb = new StringBuilder();
            try (BufferedReader r = new BufferedReader(new InputStreamReader(c.getInputStream()))) {
                String x; while ((x = r.readLine()) != null) sb.append(x);
            }
            JSONObject a = new JSONObject(sb.toString()).optJSONObject("address");
            if (a == null) return "";
            for (String k : new String[]{"quarter", "neighbourhood", "suburb", "city_district", "village", "town", "city"}) {   // dal più preciso
                String v = a.optString(k, "");
                if (!v.isEmpty()) return v;
            }
        } catch (Exception ignored) {}
        return "";
    }

    void usaPosizione(android.location.Location l) {
        boolean precisa = checkSelfPermission(Manifest.permission.ACCESS_FINE_LOCATION) == PackageManager.PERMISSION_GRANTED;
        float[] d = new float[1];
        if (prefs.contains("pos_lat")) {
            android.location.Location.distanceBetween(prefs.getFloat("pos_lat", 0), prefs.getFloat("pos_lon", 0), l.getLatitude(), l.getLongitude(), d);
            if (d[0] < 1500 && !prefs.getString("pos_nome", "").isEmpty() && prefs.getBoolean("pos_osm", false) && prefs.getBoolean("pos_fine", false) == precisa) return;   // stesso posto: niente da fare
        }
        prefs.edit().putFloat("pos_lat", (float) l.getLatitude()).putFloat("pos_lon", (float) l.getLongitude()).apply();
        new Thread(() -> {
            String nome = quartiere(l.getLatitude(), l.getLongitude());
            if (nome.isEmpty()) try {
                List<android.location.Address> a = new android.location.Geocoder(this, IT).getFromLocation(l.getLatitude(), l.getLongitude(), 1);
                if (a != null && !a.isEmpty()) {
                    android.location.Address x = a.get(0);
                    nome = x.getSubLocality() != null ? x.getSubLocality() : x.getLocality() != null ? x.getLocality() : "";
                }
            } catch (Exception ignored) {}
            prefs.edit().putString("pos_nome", nome).putBoolean("pos_osm", true).putBoolean("pos_fine", precisa).apply();
            h.post(() -> aggiornaMeteo(true));
        }).start();
    }

    // ---------------------------------------------------------------- navigazione (Waze / Maps dalla notifica)
    View navVuoto, navAttivo;
    ImageView navLogo, navFreccia;
    TextView navApp, navArrivo, navDist, navVia, navManca;
    View navFondo;
    BarraViaggio navBarra;
    PendingIntent navApri;
    String navPkg;

    View costruisciNavigazione() {
        FrameLayout p = new FrameLayout(this);
        p.setBackground(new Pannello(dp));
        p.setPadding(px(10), px(8), px(10), px(8));
        // in navigazione
        LinearLayout att = new LinearLayout(this); att.setOrientation(LinearLayout.VERTICAL);
        LinearLayout top = new LinearLayout(this); top.setGravity(Gravity.CENTER_VERTICAL);
        navLogo = new ImageView(this);
        top.addView(navLogo, lp(px(20), px(20)));
        navApp = testo("", 10, AZ, true); navApp.setLetterSpacing(0.2f); navApp.setPadding(px(6), 0, 0, 0);
        top.addView(navApp, new LinearLayout.LayoutParams(0, -2, 1));
        navArrivo = testo("", 10, GRIGIO, false); navArrivo.setSingleLine();
        top.addView(navArrivo);
        att.addView(top);
        LinearLayout corpo = new LinearLayout(this); corpo.setGravity(Gravity.CENTER_VERTICAL);
        navFreccia = new ImageView(this);
        navFreccia.setScaleType(ImageView.ScaleType.FIT_CENTER);
        corpo.addView(navFreccia, lp(px(46), px(46)));
        LinearLayout tx = new LinearLayout(this); tx.setOrientation(LinearLayout.VERTICAL);
        tx.setPadding(px(8), 0, 0, 0);
        navDist = testo("", 20, TESTO, true); navDist.setSingleLine(); navDist.setEllipsize(TextUtils.TruncateAt.END);
        navVia = testo("", 11, TESTO, false); navVia.setMaxLines(2); navVia.setEllipsize(TextUtils.TruncateAt.END);
        tx.addView(navDist);
        LinearLayout.LayoutParams lv = lp(-1, -2); lv.topMargin = px(2);
        tx.addView(navVia, lv);
        corpo.addView(tx, new LinearLayout.LayoutParams(0, -2, 1));
        LinearLayout.LayoutParams lc = lp(-1, -2); lc.topMargin = px(6);
        att.addView(corpo, lc);
        p.addView(att, new FrameLayout.LayoutParams(-1, -1));
        // in basso: tempo che manca + barra del viaggio (solo Maps, che manda arrivo e avanzamento)
        LinearLayout fondo = new LinearLayout(this); fondo.setGravity(Gravity.CENTER_VERTICAL);
        navManca = testo("", 12, AZ, true); navManca.setSingleLine();
        fondo.addView(navManca, lp(-2, -2));
        navBarra = new BarraViaggio(this, dp);
        LinearLayout.LayoutParams lb = new LinearLayout.LayoutParams(0, px(16), 1); lb.leftMargin = px(10);
        fondo.addView(navBarra, lb);
        LinearLayout.LayoutParams lf = lp(-1, -2); lf.topMargin = px(4);
        att.addView(fondo, lf);
        navFondo = fondo;
        navAttivo = att;
        // a riposo: due tasti per partire
        LinearLayout vuo = new LinearLayout(this); vuo.setOrientation(LinearLayout.VERTICAL);
        TextView tit = testo(L.t("NAVIGA"), 10, AZ, true); tit.setLetterSpacing(0.3f);
        vuo.addView(tit);
        LinearLayout due = new LinearLayout(this); due.setGravity(Gravity.CENTER);
        for (int k = 1; k <= 2; k++) if (k == 1 || !navigaApp(2).equals(navigaApp(1)))
            due.addView(tasto(navigaApp(k), "nav_" + k, "naviga"), new LinearLayout.LayoutParams(0, -2, 1));
        LinearLayout.LayoutParams ld = lp(-1, -2); ld.topMargin = px(6);
        vuo.addView(due, ld);
        p.addView(vuo, new FrameLayout.LayoutParams(-1, -1));
        navVuoto = vuo;
        att.setVisibility(View.GONE);
        p.setOnClickListener(v -> {
            // Android 14+: chi invia il PendingIntent deve permettere esplicitamente l'avvio dell'attività,
            // altrimenti send() "riesce" ma l'app non si apre
            if (navApri != null) {
                try {
                    android.app.ActivityOptions o = android.app.ActivityOptions.makeBasic();
                    if (Build.VERSION.SDK_INT >= 34) o.setPendingIntentBackgroundActivityStartMode(
                            android.app.ActivityOptions.MODE_BACKGROUND_ACTIVITY_START_ALLOWED);
                    navApri.send(this, 0, null, null, null, null, o.toBundle());
                    return;
                } catch (Exception ignored) {}
            }
            if (navPkg != null) apri(navPkg);
        });
        return p;
    }

    void aggiornaNavigazione() {
        if (navAttivo == null) return;
        android.service.notification.StatusBarNotification s = Musica.navigazione();
        if (s == null) {
            navAttivo.setVisibility(View.GONE); navVuoto.setVisibility(View.VISIBLE);
            navApri = null; navPkg = null;
            return;
        }
        android.app.Notification n = s.getNotification();
        Bundle x = n.extras;
        CharSequence tit = x.getCharSequence(android.app.Notification.EXTRA_TITLE);
        CharSequence txt = x.getCharSequence(android.app.Notification.EXTRA_TEXT);
        CharSequence sub = x.getCharSequence(android.app.Notification.EXTRA_SUB_TEXT);
        navPkg = s.getPackageName();
        navApri = n.contentIntent;
        App a = trova(navPkg);
        String nomeNav = a == null ? L.t("Navigatore") : a.nome;
        navApp.setText(nomeNav.toUpperCase(IT));
        if (a != null) navLogo.setImageDrawable(icona(a));
        // Waze aperto ma senza indicazioni nella notifica ("Waze — In funzione. Clicca per aprire."):
        // niente finte direzioni, solo lo stato e il tocco per tornarci
        boolean soloAperto = n.getLargeIcon() == null && (tit == null || tit.toString().equalsIgnoreCase(nomeNav)
                || (txt != null && txt.toString().toLowerCase(IT).contains("in funzione") || txt != null && txt.toString().toLowerCase(IT).contains("running")));
        if (soloAperto) {
            navDist.setTextSize(20); navDist.setSingleLine(true); navVia.setVisibility(View.VISIBLE);
            navDist.setText(nomeNav + L.t(" attivo"));
            navVia.setText(L.t("Tocca per tornare alla mappa"));
            navArrivo.setText("");
            navFondo.setVisibility(View.GONE);
            navFreccia.setVisibility(View.GONE);
            navVuoto.setVisibility(View.GONE); navAttivo.setVisibility(View.VISIBLE);
            return;
        }
        // Maps manda o "200 m" + "Svolta a destra in Via X", oppure solo una frase ("Procedi verso Via X"):
        // nel secondo caso la frase va su più righe invece di essere tagliata
        boolean soloFrase = (txt == null || txt.length() == 0) && tit != null && tit.length() > 10;
        if (soloFrase) {
            navDist.setTextSize(13); navDist.setSingleLine(false); navDist.setMaxLines(3);
            navDist.setText(tit);
            navVia.setText(""); navVia.setVisibility(View.GONE);
        } else {
            navDist.setTextSize(20); navDist.setSingleLine(true);
            navDist.setText(tit == null ? "" : tit);
            navVia.setText(txt == null ? "" : txt); navVia.setVisibility(View.VISIBLE);
        }
        // "Arrivo: 09:11" → "arrivo 09:11" + minuti che mancano; avanzamento da progress/progressMax
        String arr = sub == null ? "" : sub.toString();
        java.util.regex.Matcher m = java.util.regex.Pattern.compile("(\\d{1,2})[:.](\\d{2})").matcher(arr);
        String manca = "";
        if (m.find()) {
            SpannableString ss = new SpannableString(L.t("arrivo ") + m.group(1) + ":" + m.group(2));
            ss.setSpan(new android.text.style.ForegroundColorSpan(TESTO), 7, ss.length(), 0);
            ss.setSpan(new android.text.style.StyleSpan(Typeface.BOLD), 7, ss.length(), 0);
            navArrivo.setText(ss);
            java.util.Calendar c = java.util.Calendar.getInstance();
            int ora = c.get(java.util.Calendar.HOUR_OF_DAY) * 60 + c.get(java.util.Calendar.MINUTE);
            int min = (Integer.parseInt(m.group(1)) * 60 + Integer.parseInt(m.group(2)) - ora + 1440) % 1440;
            manca = min >= 60 ? (min / 60) + " h " + (min % 60) + " min" : min + " min";
        } else navArrivo.setText(arr);
        int pMax = x.getInt(android.app.Notification.EXTRA_PROGRESS_MAX, 0);
        int pVal = x.getInt(android.app.Notification.EXTRA_PROGRESS, 0);
        navManca.setText(manca);
        navBarra.fatto = pMax > 0 ? Math.max(0f, Math.min(1f, pVal / (float) pMax)) : -1f;
        navBarra.setVisibility(pMax > 0 ? View.VISIBLE : View.INVISIBLE);
        navBarra.invalidate();
        navFondo.setVisibility(manca.isEmpty() && pMax <= 0 ? View.GONE : View.VISIBLE);
        Drawable fr = null;
        try { if (n.getLargeIcon() != null) fr = n.getLargeIcon().loadDrawable(this); } catch (Exception ignored) {}
        if (fr == null) { fr = getDrawable(R.drawable.ic_search); navFreccia.setVisibility(View.GONE); }
        else navFreccia.setVisibility(View.VISIBLE);
        navFreccia.setImageDrawable(fr);
        navFreccia.setColorFilter(GI, PorterDuff.Mode.SRC_IN);
        navVuoto.setVisibility(View.GONE); navAttivo.setVisibility(View.VISIBLE);
    }

    // ---------------------------------------------------------------- blocchi della home (griglia modificabile)
    static final int HOST_ID = 4242, RC_BIND = 7, RC_CONFIG = 8;
    android.appwidget.AppWidgetHost host;
    android.appwidget.AppWidgetManager awm;
    int widgetInAttesa = -1;

    static final String[][] NOMI_BLOCCHI = {
            {"ora", L.t("Ora, data e meteo")}, {"naviga", L.t("Navigazione")},
            {"agenda", L.t("Agenda")}, {"musica", L.t("Musica")}, {"app", L.t("App (acquario e schede)")}};

    /** Dimensione di partenza e minima in celle: {w, h, minW, minH}. */
    static int[] misure(String id) {
        switch (id) {
            case "ora": return new int[]{12, 3, 6, 2};
            case "naviga": return new int[]{6, 3, 5, 2};
            case "agenda": return new int[]{6, 5, 5, 3};
            case "musica": return new int[]{12, 2, 6, 2};
            case "app": return new int[]{12, 6, 6, 3};
        }
        if (id.startsWith("i:") || id.startsWith("f:")) return new int[]{2, 2, 2, 2};
        return new int[]{6, 2, 2, 1};
    }

    void preparaWidget() {
        awm = android.appwidget.AppWidgetManager.getInstance(this);
        host = new android.appwidget.AppWidgetHost(getApplicationContext(), HOST_ID);
    }

    static void metti(JSONArray a, String id, int c, int r, int w, int hh) {
        try { a.put(new JSONObject().put("id", id).put("c", c).put("r", r).put("w", w).put("h", hh)); } catch (Exception ignored) {}
    }

    /** Disposizione di partenza: quella di sempre (con il widget Duolingo se era già montato). */
    JSONArray disposizioneBase() {
        JSONArray a = new JSONArray();
        int duo = prefs.getInt("duo_id", -1);
        boolean conDuo = duo != -1 && awm.getAppWidgetInfo(duo) != null;
        int s = conDuo ? 2 : 0;
        metti(a, "ora", 0, 0, 12, 3);
        if (conDuo) metti(a, "w:" + duo, 0, 3, 12, 2);
        metti(a, "naviga", 0, 3 + s, 6, 3);
        for (int k = 0; k < 3; k++) metti(a, iconaRapida(k), k * 2, 6 + s, 2, 2);
        metti(a, "agenda", 6, 3 + s, 6, 5);
        metti(a, "musica", 0, 8 + s, 12, 2);
        metti(a, "app", 0, 10 + s, 12, 8 - s);
        return a;
    }

    /** Icona libera al posto di un vecchio tasto rapido (rapido_<k>). */
    String iconaRapida(int k) {
        String n = nuovoNumero() + k;
        prefs.edit().putString("ic_" + n, prefs.getString("rapido_" + k, RAPIDI_BASE[Math.min(k, 3)])).apply();
        return "i:" + n;
    }

    /** Disposizioni salvate con la griglia a 4 colonne: misure × 3, e il gruppo "tasti rapidi" diventa icone libere. */
    JSONArray converti(JSONArray v) {
        JSONArray a = new JSONArray();
        for (int i = 0; i < v.length(); i++) {
            JSONObject o = v.optJSONObject(i);
            if (o == null) continue;
            int c = o.optInt("c") * 3, r = o.optInt("r"), w = o.optInt("w", 2) * 3, hh = o.optInt("h", 2);
            if (!o.optString("id").equals("rapidi")) { metti(a, o.optString("id"), c, r, w, hh); continue; }
            int n = Math.min(prefs.getInt("rapidi_n", 3), w / 2);
            for (int k = 0; k < n; k++) metti(a, iconaRapida(k), c + k * (w / n), r, w / n, hh);
        }
        return a;
    }

    void caricaBlocchi() {
        pagine.vai(0, false);
        for (int q = 0; q < pagine.getChildCount(); q++) pagine.pagina(q).removeAllViews();
        while (pagine.getChildCount() > 1) pagine.removeViewAt(pagine.getChildCount() - 1);
        JSONArray a;
        boolean rimetti = false, vecchia = prefs.getInt("blocchi_col", 4) != Griglia.COLS;
        try {
            a = new JSONArray(prefs.getString("blocchi", ""));
            if (vecchia) {
                prefs.edit().putString("blocchi_4col", a.toString()).apply();   // copia della disposizione di prima
                a = converti(a);
                rimetti = !a.toString().contains("\"i:");
            }
        } catch (Exception e) { a = disposizioneBase(); vecchia = true; }
        for (int i = 0; i < a.length(); i++) {
            JSONObject o = a.optJSONObject(i);
            if (o == null) continue;
            String id = o.optString("id");
            View v = vistaBlocco(id);
            if (v == null) continue;
            Griglia.Blocco b = new Griglia.Blocco(id, o.optInt("c"), o.optInt("r"), o.optInt("w", 2), o.optInt("h", 2));
            int[] m = misure(id); b.minW = m[2]; b.minH = m[3];
            stacca(v);
            int q = Math.max(0, Math.min(Pagine.MAX - 1, o.optInt("p")));
            while (pagine.getChildCount() <= q) nuovaPagina();
            pagine.pagina(q).addView(v, b);
            applicaAspetto(id, v);
        }
        togliVuote();
        if (!vecchia) return;
        // gruppo "tasti rapidi" tolto in passato: se c'è posto tornano come icone separate
        if (rimetti && griglia.postoLibero(6, 2) != null)
            for (int k = 0; k < 3; k++) aggiungiIcona(prefs.getString("rapido_" + k, RAPIDI_BASE[k]));
        salvaBlocchi();
    }

    void salvaBlocchi() {
        JSONArray a = new JSONArray();
        int p = 0;
        for (int q = 0; q < pagine.getChildCount(); q++) {
            Griglia g = pagine.pagina(q);
            if (q > 0 && g.getChildCount() == 0) continue;   // le pagine vuote non contano
            for (int i = 0; i < g.getChildCount(); i++) {
                Griglia.Blocco b = g.b(g.getChildAt(i));
                metti(a, b.id, b.c, b.r, b.w, b.h);
                if (p > 0) try { a.getJSONObject(a.length() - 1).put("p", p); } catch (Exception ignored) {}
            }
            p++;
        }
        prefs.edit().putString("blocchi", a.toString()).putInt("blocchi_col", Griglia.COLS).apply();
    }

    static void stacca(View v) { if (v.getParent() instanceof ViewGroup) ((ViewGroup) v.getParent()).removeView(v); }

    View vistaBlocco(String id) {
        if (id.startsWith("w:")) {
            try { return vistaWidget(Integer.parseInt(id.substring(2))); } catch (NumberFormatException e) { return null; }
        }
        if (id.startsWith("i:")) return vistaIcona(id);
        if (id.startsWith("f:")) return vistaCartella(id);
        return fabbrica.get(id);
    }

    View vistaWidget(int wid) {
        android.appwidget.AppWidgetProviderInfo info = awm.getAppWidgetInfo(wid);
        if (info == null) return null;
        android.appwidget.AppWidgetHostView hv = host.createView(getApplicationContext(), wid, info);
        hv.setPadding(0, 0, 0, 0);
        hv.addOnLayoutChangeListener((v, l, t, r, bo, ol, ot, or, ob) -> {
            if (r - l == or - ol && bo - t == ob - ot) return;
            ArrayList<android.util.SizeF> m = new ArrayList<>();
            m.add(new android.util.SizeF((r - l) / dp, (bo - t) / dp));
            hv.updateAppWidgetSize(new Bundle(), m);
        });
        return hv;
    }

    void togliBlocco(View v) {
        Griglia.Blocco b = griglia.b(v);
        Scheda sc = b.id.startsWith("f:") ? cartella(b.id) : null;
        if (sc != null && !sc.app.isEmpty()) {
            new android.app.AlertDialog.Builder(this, android.R.style.Theme_DeviceDefault_Dialog_Alert)
                    .setTitle(L.t("Togliere la cartella ") + sc.nome + "?")
                    .setMessage(L.t("Le app restano installate: sparisce solo la cartella."))
                    .setPositiveButton(L.t("Togli"), (d, w) -> togliDavvero(v)).setNegativeButton(L.t("Annulla"), null).show();
        } else togliDavvero(v);
    }

    void togliDavvero(View v) {
        Griglia.Blocco b = griglia.b(v);
        if (v.getParent() != null) ((ViewGroup) v.getParent()).removeView(v);
        if (b.id.startsWith("i:") || b.id.startsWith("f:")) dimentica(b.id);
        if (b.id.startsWith("w:")) {
            try {
                int wid = Integer.parseInt(b.id.substring(2));
                host.deleteAppWidgetId(wid);
                if (prefs.getInt("duo_id", -1) == wid) prefs.edit().remove("duo_id").apply();
            } catch (Exception ignored) {}
        }
        salvaBlocchi();
        griglia.invalidate();
    }

    boolean presente(String id) { return inPagina(id) != null; }

    // ---------------------------------------------------------------- doppio tocco
    long tocco1; float toccoX, toccoY; boolean toccoBuono;

    /** Due tocchi veloci nello stesso punto libero (niente icone o tasti sotto il dito). */
    void guardaDoppio(MotionEvent e) {
        String fa = prefs.getString("doppio_tocco", "");
        if (fa.isEmpty()) return;
        float x = e.getRawX(), y = e.getRawY();
        switch (e.getActionMasked()) {
            case MotionEvent.ACTION_DOWN:
                boolean libero = !impost.aperta() && !cartellaAperta() && !cassettoAperto() && !griglia.modifica && !toccabile(radice, x, y)
                        && (!dentro(stagno, x, y) || (stagno.soloKoi && prefs.getBoolean("doppio_acqua", true)));   // sulle icone delle schede mai
                boolean vicino = Math.hypot(x - toccoX, y - toccoY) < px(64);
                toccoBuono = libero;
                if (libero && vicino && e.getEventTime() - tocco1 < 420) {
                    tocco1 = 0; toccoBuono = false;
                    h.post(() -> doppioTocco(fa));
                    return;
                }
                toccoX = x; toccoY = y; tocco1 = 0;
                break;
            case MotionEvent.ACTION_MOVE:
                if (Math.hypot(x - toccoX, y - toccoY) > 2 * slop) toccoBuono = false;
                break;
            case MotionEvent.ACTION_UP:
                if (toccoBuono && e.getEventTime() - e.getDownTime() < 250) tocco1 = e.getEventTime();
                break;
        }
    }

    void doppioTocco(String fa) {
        if (!fa.equals("spegni")) avvia(fa);
        else if (!Spegni.schermo()) impost.avvio.chiedi(Avvio.SCHERMO);
    }

    /** C'è qualcosa che risponde al tocco in quel punto? */
    boolean toccabile(View v, float x, float y) {
        if (!dentro(v, x, y)) return false;
        if (v != radice && v.hasOnClickListeners()) return true;
        if (v instanceof android.appwidget.AppWidgetHostView) return true;
        if (v instanceof ViewGroup) for (int i = 0; i < ((ViewGroup) v).getChildCount(); i++) if (toccabile(((ViewGroup) v).getChildAt(i), x, y)) return true;
        return false;
    }

    void impostaTransizione() {
        pagine.transizione = prefs.getString("transizione", "scorri");
        pagine.durata = Pagine.DURATE[Math.max(0, Math.min(2, prefs.getInt("trans_vel", 1)))];
    }

    // ---------------------------------------------------------------- pagine della home
    Griglia.Ascoltatore ascGriglia;

    Griglia nuovaPagina() {
        Griglia g = new Griglia(this, dp);
        g.asc = ascGriglia;
        pagine.addView(g);
        pagine.puntini.invalidate();
        return g;
    }

    /** Il blocco con questo id, in qualsiasi pagina. */
    View inPagina(String id) {
        for (int q = 0; q < pagine.getChildCount(); q++) { View v = pagine.pagina(q).trova(id); if (v != null) return v; }
        return null;
    }

    /** In modifica c'è sempre una pagina vuota in fondo, pronta da riempire. */
    void paginaDiScorta() {
        int n = pagine.getChildCount();
        if (n < Pagine.MAX && pagine.pagina(n - 1).getChildCount() > 0) nuovaPagina().entra();
    }

    void togliVuote() {
        Griglia ora = pagine.pagina(pagine.ora);
        for (int q = pagine.getChildCount() - 1; q > 0; q--) if (pagine.pagina(q).getChildCount() == 0) pagine.removeViewAt(q);
        int i = pagine.indexOfChild(ora);
        if (i >= 0) pagine.ora = i;
        else { pagine.ora = Math.min(pagine.ora, pagine.getChildCount() - 1); }
        pagine.cambiata.run();
        pagine.ferma();
    }

    /** Porta un blocco nella pagina accanto, nel posto libero più vicino. */
    void oltre(View v, int verso) {
        int a = pagine.ora + verso;
        if (a < 0) return;
        if (a >= pagine.getChildCount()) { Toast.makeText(this, L.t("Le pagine sono al massimo"), Toast.LENGTH_SHORT).show(); return; }
        Griglia da = griglia, g = pagine.pagina(a);
        Griglia.Blocco b = da.b(v);
        int[] pos = g.postoVicino(b.c, b.r, b.w, b.h);
        if (pos == null) { Toast.makeText(this, L.t("Non c'è spazio in quella pagina"), Toast.LENGTH_SHORT).show(); return; }
        da.removeView(v);
        b.c = pos[0]; b.r = pos[1];
        g.addView(v, b);
        paginaDiScorta();
        pagine.vai(a, true);
        salvaBlocchi();
    }

    /** Mette un blocco nel primo spazio libero (prova anche la misura minima). */
    boolean aggiungiBlocco(String id, int w, int hh, int minW, int minH) {
        View v = vistaBlocco(id);
        if (v == null) return false;
        Griglia g = griglia;
        int[] pos = g.postoLibero(w, hh);
        if (pos == null) { pos = g.postoLibero(minW, minH); if (pos != null) { w = minW; hh = minH; } }
        // pagina piena: la prossima con spazio, o una nuova
        for (int q = pagine.ora + 1; pos == null && q < Pagine.MAX; q++) {
            g = q < pagine.getChildCount() ? pagine.pagina(q) : nuovaPagina();
            pos = g.postoLibero(w, hh);
        }
        if (pos == null) {
            Toast.makeText(this, L.t("Non c'è più spazio"), Toast.LENGTH_LONG).show();
            return false;
        }
        Griglia.Blocco b = new Griglia.Blocco(id, pos[0], pos[1], w, hh);
        int[] m = misure(id); b.minW = Math.min(m[2], w); b.minH = Math.min(m[3], hh);
        stacca(v);
        g.addView(v, b);
        applicaAspetto(id, v);
        if (griglia.modifica) { g.entra(); paginaDiScorta(); }
        if (g != griglia) pagine.vai(pagine.indexOfChild(g), true);
        salvaBlocchi();
        return true;
    }

    // --- barra al posto del dock durante la modifica
    View costruisciBarraModifica() {
        LinearLayout bar = new LinearLayout(this);
        bar.setGravity(Gravity.CENTER_VERTICAL);
        TextView piu = testo(L.t("+ AGGIUNGI"), 13, GI, true);
        TextView fatto = testo(L.t("FATTO"), 13, AZ, true);
        for (TextView t : new TextView[]{piu, fatto}) {
            t.setGravity(Gravity.CENTER); t.setLetterSpacing(0.2f);
            t.setBackground(new Pannello(dp));
        }
        piu.setOnClickListener(this::menuAggiungi);
        fatto.setOnClickListener(v -> mostraModifica(false));
        LinearLayout.LayoutParams l1 = new LinearLayout.LayoutParams(0, -1, 1); l1.rightMargin = px(4);
        LinearLayout.LayoutParams l2 = new LinearLayout.LayoutParams(0, -1, 1); l2.leftMargin = px(4);
        bar.addView(piu, l1); bar.addView(fatto, l2);
        bar.setVisibility(View.GONE);
        barraModifica = bar;
        return bar;
    }

    void mostraModifica(boolean on) {
        if (on) paginaDiScorta();
        for (int q = 0; q < pagine.getChildCount(); q++) if (on) pagine.pagina(q).entra(); else pagine.pagina(q).esci();
        if (!on) { togliVuote(); salvaBlocchi(); }
        dock.setVisibility(on ? View.INVISIBLE : View.VISIBLE);
        barraModifica.setVisibility(on ? View.VISIBLE : View.GONE);
    }

    void menuAggiungi(View anchor) {
        PopupMenu m = new PopupMenu(this, anchor);
        int k = 0;
        for (String[] n : NOMI_BLOCCHI) if (!presente(n[0])) { m.getMenu().add(0, k, k, n[1]).setIntent(new Intent().putExtra("id", n[0])); k++; }
        m.getMenu().add(1, 997, 997, L.t("Icona di un'app…"));
        m.getMenu().add(1, 998, 998, L.t("Cartella…"));
        m.getMenu().add(1, 999, 999, L.t("Widget di un'app…"));
        m.setOnMenuItemClickListener(it -> {
            if (it.getItemId() == 997) { impost.mostra(() -> impost.paginaUnaApp(L.t("ICONA NELLA HOME"), true, this::aggiungiIcona)); return true; }
            if (it.getItemId() == 998) { aggiungiCartella(); return true; }
            if (it.getItemId() == 999) { impost.apriWidget(); return true; }
            String id = it.getIntent().getStringExtra("id");
            int[] s = misure(id);
            aggiungiBlocco(id, s[0], s[1], s[2], s[3]);
            return true;
        });
        m.show();
    }

    // --- widget di qualsiasi app (scelta nella pagina "come un launcher normale" di Impostazioni)
    void aggiungiWidget(android.appwidget.AppWidgetProviderInfo info) {
        int id = host.allocateAppWidgetId();
        if (awm.bindAppWidgetIdIfAllowed(id, info.provider)) configuraWidget(id);
        else {
            widgetInAttesa = id;
            startActivityForResult(new Intent(android.appwidget.AppWidgetManager.ACTION_APPWIDGET_BIND)
                    .putExtra(android.appwidget.AppWidgetManager.EXTRA_APPWIDGET_ID, id)
                    .putExtra(android.appwidget.AppWidgetManager.EXTRA_APPWIDGET_PROVIDER, info.provider), RC_BIND);
        }
    }

    void configuraWidget(int id) {
        android.appwidget.AppWidgetProviderInfo info = awm.getAppWidgetInfo(id);
        if (info == null) { host.deleteAppWidgetId(id); return; }
        boolean facoltativa = (info.widgetFeatures & android.appwidget.AppWidgetProviderInfo.WIDGET_FEATURE_CONFIGURATION_OPTIONAL) != 0;
        if (info.configure != null && !facoltativa) {
            widgetInAttesa = id;
            try { host.startAppWidgetConfigureActivityForResult(this, id, 0, RC_CONFIG, null); return; }
            catch (Exception e) { widgetInAttesa = -1; }
        }
        posaWidget(id);
    }

    void posaWidget(int id) {
        android.appwidget.AppWidgetProviderInfo info = awm.getAppWidgetInfo(id);
        if (info == null) { host.deleteAppWidgetId(id); return; }
        int w = Math.max(1, Math.min(Griglia.COLS, (int) Math.ceil(info.minWidth / Math.max(1f, griglia.cw))));
        int hh = Math.max(1, Math.min(Griglia.ROWS, (int) Math.ceil(info.minHeight / Math.max(1f, griglia.ch))));
        if (!aggiungiBlocco("w:" + id, w, hh, 1, 1)) host.deleteAppWidgetId(id);
    }

    @Override protected void onActivityResult(int rc, int res, Intent d) {
        super.onActivityResult(rc, res, d);
        if (rc == Backup.RC_SALVA || rc == Backup.RC_APRI) {
            if (res == RESULT_OK && d != null && d.getData() != null) impost.backup.scelto(rc, d.getData());
            return;
        }
        if (rc == Icone.RC_FOTO) {
            if (res == RESULT_OK && d != null && d.getData() != null) impost.icone.foto(d.getData());
            return;
        }
        if (rc == RC_FOTO) {
            Scheda sc = scheda(fotoInAttesa == null ? "" : fotoInAttesa);
            fotoInAttesa = null;
            if (res == RESULT_OK && d != null && d.getData() != null && sc != null) {
                try { getContentResolver().takePersistableUriPermission(d.getData(), Intent.FLAG_GRANT_READ_URI_PERMISSION); } catch (Exception ignored) {}
                sc.foto = d.getData().toString(); sc.sfondo = "foto";
                fotoCache.clear();
                schedeCambiate();
                impost.ricarica();
            }
            return;
        }
        int id = widgetInAttesa;
        widgetInAttesa = -1;
        if (id == -1) return;
        if (res != RESULT_OK) { host.deleteAppWidgetId(id); return; }
        if (rc == RC_BIND) configuraWidget(id);
        else if (rc == RC_CONFIG) posaWidget(id);
    }

    @Override protected void onStart() { super.onStart(); try { if (host != null) host.startListening(); } catch (Exception ignored) {} }
    @Override protected void onStop() { super.onStop(); ritorno.ferma(); ritorno.fuori = true; try { if (host != null) host.stopListening(); } catch (Exception ignored) {} }

    // ---------------------------------------------------------------- cassetto app
    FrameLayout cassetto;
    boolean cassettoSporco = true, zitto;   // sporco: la lista va rifatta; zitto: il campo lo svuotiamo noi
    LinearLayout cassettoLista, cassettoChip;
    ScrollView cassettoScorri;
    EditText cassettoCerca;
    final Map<String, View> cassettoSezioni = new HashMap<>();

    View costruisciCassetto() {
        // cassetto: con la lista in cima, trascinare in giù tira giù la tenda; toccarlo mentre si muove lo riprende
        cassetto = new FrameLayout(this) {
            float sx, sy; boolean candidato, tiro;
            @Override public boolean dispatchTouchEvent(MotionEvent e) {
                switch (e.getActionMasked()) {
                    case MotionEvent.ACTION_DOWN:
                        sx = e.getRawX(); sy = e.getRawY(); tiro = false;
                        if (mollaAttiva) { tiro = true; prendiTenda(e, tendaY); return true; }
                        candidato = cassettoScorri.getScrollY() == 0;
                        break;
                    case MotionEvent.ACTION_MOVE:
                        if (tiro) { trascinaTenda(e); return true; }
                        if (candidato) {
                            float dy = e.getRawY() - sy, dx = e.getRawX() - sx;
                            if (cassettoScorri.getScrollY() > 0) candidato = false;
                            else if (dy > slop && dy > 1.5f * Math.abs(dx)) {
                                candidato = false; tiro = true;
                                annullaFigli(this, e);
                                nascondiTastiera();
                                prendiTenda(e, 0);
                                return true;
                            } else if (Math.abs(dx) > slop || dy < -slop) candidato = false;
                        }
                        break;
                    case MotionEvent.ACTION_UP: case MotionEvent.ACTION_CANCEL:
                        if (tiro) { trascinaTenda(e); lasciaTenda(); tiro = false; return true; }
                        break;
                }
                return super.dispatchTouchEvent(e);
            }
        };
        cassetto.setBackgroundColor(Color.BLACK);
        cassetto.setClickable(true);
        // sempre visibile ma fuori schermo: preparato una volta, aprirlo è solo spostarlo
        cassetto.setTranslationY(getResources().getDisplayMetrics().heightPixels * 2f);
        LinearLayout c = new LinearLayout(this); c.setOrientation(LinearLayout.VERTICAL);
        cassetto.addView(c, new FrameLayout.LayoutParams(-1, -1));
        c.setOnApplyWindowInsetsListener((v, ins) -> {
            Insets s = ins.getInsets(WindowInsets.Type.systemBars());
            Insets k = ins.getInsets(WindowInsets.Type.ime());
            v.setPadding(px(16), s.top + px(10), px(16), Math.max(s.bottom, k.bottom) + px(4));
            return ins;
        });
        LinearLayout testa = new LinearLayout(this); testa.setGravity(Gravity.CENTER_VERTICAL);
        TextView t = testo(L.t("TUTTE LE APP"), 16, AZ, true); t.setLetterSpacing(0.3f);
        testa.addView(t, new LinearLayout.LayoutParams(0, -2, 1));
        TextView x = testo("✕", 18, GRIGIO, false);
        x.setPadding(px(12), px(4), px(4), px(4));
        x.setOnClickListener(v -> chiudiRicerca());
        testa.addView(x);
        c.addView(testa);
        LinearLayout linea = new LinearLayout(this); linea.setGravity(Gravity.CENTER_VERTICAL);
        View g = new View(this); g.setBackgroundColor(GI);
        View a = new View(this); a.setBackgroundColor(Colori.alfa(Main.AZ, 0x59));
        linea.addView(g, lp(px(50), px(2)));
        LinearLayout.LayoutParams la = new LinearLayout.LayoutParams(0, px(1), 1); la.leftMargin = px(4);
        linea.addView(a, la);
        LinearLayout.LayoutParams ll = lp(-1, px(2)); ll.topMargin = px(6); ll.bottomMargin = px(10);
        c.addView(linea, ll);
        // ricerca
        LinearLayout rc = new LinearLayout(this); rc.setGravity(Gravity.CENTER_VERTICAL);
        GradientDrawable bordo = new GradientDrawable();
        bordo.setColor(0xFF0D0B14); bordo.setStroke(px(1), Colori.alfa(Main.RO, 0x99));
        rc.setBackground(bordo);
        rc.setPadding(px(10), px(6), px(10), px(6));
        ImageView lenteC = new ImageView(this); lenteC.setImageResource(R.drawable.ic_search); lenteC.setColorFilter(RO);
        rc.addView(lenteC, lp(px(20), px(20)));
        cassettoCerca = new EditText(this);
        cassettoCerca.setHint(L.t("CERCA APP…"));
        cassettoCerca.setHintTextColor(0xFF6A707A);
        cassettoCerca.setTextColor(TESTO);
        cassettoCerca.setTypeface(fReg);
        cassettoCerca.setTextSize(TypedValue.COMPLEX_UNIT_SP, 14);
        cassettoCerca.setLetterSpacing(0.1f);
        cassettoCerca.setSingleLine();
        cassettoCerca.setImeOptions(EditorInfo.IME_ACTION_GO);
        cassettoCerca.setBackground(null);
        cassettoCerca.setPadding(px(10), 0, 0, 0);
        cassettoCerca.addTextChangedListener(new TextWatcher() {
            public void beforeTextChanged(CharSequence s, int a1, int b, int c1) {}
            public void onTextChanged(CharSequence s, int a1, int b, int c1) {}
            public void afterTextChanged(Editable e) { if (!zitto) { cassettoSporco = true; riempiCassetto(); } }
        });
        cassettoCerca.setOnEditorActionListener((v, act, ev) -> {
            List<App> r = risultati();
            if (!r.isEmpty()) lancia(r.get(0));
            return true;
        });
        rc.addView(cassettoCerca, new LinearLayout.LayoutParams(0, -2, 1));
        c.addView(rc);
        // salti rapidi alle categorie
        HorizontalScrollView hs = new HorizontalScrollView(this);
        hs.setHorizontalScrollBarEnabled(false);
        cassettoChip = new LinearLayout(this);
        hs.addView(cassettoChip);
        LinearLayout.LayoutParams lh = lp(-1, -2); lh.topMargin = px(10); lh.bottomMargin = px(6);
        c.addView(hs, lh);
        cassettoScorri = new ScrollView(this);
        cassettoScorri.setVerticalScrollBarEnabled(false);
        cassettoLista = new LinearLayout(this); cassettoLista.setOrientation(LinearLayout.VERTICAL);
        cassettoScorri.addView(cassettoLista);
        c.addView(cassettoScorri, new LinearLayout.LayoutParams(-1, 0, 1));
        return cassetto;
    }

    boolean aperto;
    boolean cassettoAperto() { return aperto; }

    // ------------------------------------------------ tenda del cassetto (come il launcher di Android)
    // tendaY: 0 = aperto, altezza = chiuso. Segue il dito; al rilascio una molla
    // (rigidità 600, smorzamento 0.9, i valori di Launcher3) la porta su o giù partendo dalla velocità del dito.
    float tendaY = Float.MAX_VALUE, tendaPresa, vMolla, bersaglio;
    boolean mollaAttiva;
    long tPrima;
    VelocityTracker vt;
    int slop;
    final Choreographer.FrameCallback passoMolla = new Choreographer.FrameCallback() {
        @Override public void doFrame(long ns) {
            if (!mollaAttiva) return;
            float dt = tPrima == 0 ? 1 / 60f : Math.min(0.034f, (ns - tPrima) / 1e9f);
            tPrima = ns;
            float k = 600f, c = 2 * 0.9f * (float) Math.sqrt(k), x = tendaY, h = dt / 4;
            for (int i = 0; i < 4; i++) { float a = -k * (x - bersaglio) - c * vMolla; vMolla += a * h; x += vMolla * h; }
            if (Math.abs(x - bersaglio) < 0.6f * dp && Math.abs(vMolla) < 30 * dp) { x = bersaglio; mollaAttiva = false; }
            mettiTenda(x);
            if (mollaAttiva) Choreographer.getInstance().postFrameCallback(this);
        }
    };

    /** Chiede allo schermo la frequenza più alta che ha (120 Hz, 144 Hz…) alla risoluzione attuale. */
    void frequenzaMassima() {
        Display d = getDisplay();
        if (d == null) return;
        Display.Mode ora = d.getMode(), meglio = ora;
        for (Display.Mode m : d.getSupportedModes())
            if (m.getPhysicalWidth() == ora.getPhysicalWidth() && m.getPhysicalHeight() == ora.getPhysicalHeight()
                    && m.getRefreshRate() > meglio.getRefreshRate()) meglio = m;
        WindowManager.LayoutParams w = getWindow().getAttributes();
        w.preferredDisplayModeId = meglio.getModeId();
        w.preferredRefreshRate = meglio.getRefreshRate();
        getWindow().setAttributes(w);
    }

    float altezzaTenda() {
        float h = cassetto.getHeight();
        return h > 0 ? h : getResources().getDisplayMetrics().heightPixels;
    }

    void mettiTenda(float y) {
        float H = altezzaTenda();
        tendaY = Math.max(0, Math.min(H, y));
        if (tendaY >= H - 0.5f) {
            cassetto.setTranslationY(H + 2);   // appena sotto lo schermo: non si disegna
            if (aperto) {
                aperto = false;
                velo.setVisibility(View.INVISIBLE); velo.setAlpha(0f);
                svuotaCerca(); cassettoCerca.clearFocus();
                cassettoScorri.scrollTo(0, 0);
            }
            stagno.fermo(false);
            return;
        }
        if (!aperto) {
            aperto = true;
            if (cassettoSporco) riempiCassetto();
            velo.setVisibility(View.VISIBLE);
        }
        cassetto.setTranslationY(tendaY);
        velo.setAlpha(0.75f * (1 - tendaY / H));
        stagno.fermo(tendaY < 1);   // tutto aperto: l'acquario sotto è coperto
    }

    /** Prende la tenda col dito: da qui in poi segue il movimento, partendo dalla posizione da. */
    void prendiTenda(MotionEvent e, float da) {
        mollaAttiva = false;
        Choreographer.getInstance().removeFrameCallback(passoMolla);
        tendaY = Math.min(da, altezzaTenda());
        tendaPresa = tendaY - e.getRawY();
        if (vt != null) vt.recycle();
        vt = VelocityTracker.obtain();
        trascinaTenda(e);
    }

    void trascinaTenda(MotionEvent e) {
        if (vt != null) {
            MotionEvent c = MotionEvent.obtain(e);
            c.setLocation(e.getRawX(), e.getRawY());   // coordinate dello schermo: la tenda si muove sotto il dito
            vt.addMovement(c); c.recycle();
        }
        mettiTenda(tendaPresa + e.getRawY());
    }

    /** Dito alzato: un lancio decide la direzione, altrimenti conta se è oltre metà. */
    void lasciaTenda() {
        float v = 0;
        if (vt != null) { vt.computeCurrentVelocity(1000); v = vt.getYVelocity(); vt.recycle(); vt = null; }
        float H = altezzaTenda();
        boolean apri = Math.abs(v) > 600 * dp ? v < 0 : tendaY < H / 2;
        molla(apri ? 0 : H, v);
    }

    void molla(float verso, float v) {
        bersaglio = verso; vMolla = v; tPrima = 0; mollaAttiva = true;
        Choreographer.getInstance().removeFrameCallback(passoMolla);
        Choreographer.getInstance().postFrameCallback(passoMolla);
    }

    /** I figli (lista, acquario) ricevono un "annulla": il gesto da qui è della tenda. */
    void annullaFigli(ViewGroup g, MotionEvent e) {
        MotionEvent c = MotionEvent.obtain(e); c.setAction(MotionEvent.ACTION_CANCEL);
        for (int i = 0; i < g.getChildCount(); i++) {
            View f = g.getChildAt(i);
            MotionEvent d = MotionEvent.obtain(c);
            d.offsetLocation(-f.getLeft() + g.getScrollX(), -f.getTop() + g.getScrollY());
            f.dispatchTouchEvent(d); d.recycle();
        }
        c.recycle();
    }

    /** La tenda si tira su da tutta la home, tranne dove c'è ancora da scorrere in giù
     *  (agenda con altri eventi, pagina di app non in fondo). */
    boolean puoTirare(float rx, float ry) {
        if (griglia.modifica || impost.aperta() || cartellaAperta()) return false;   // quel che sta sopra scorre per conto suo
        if (dentro(agendaScorri, rx, ry) && agendaScorri.canScrollVertically(1)) return false;
        if (dentro(stagno, rx, ry)) return stagno.soloKoi || stagno.scrollY >= stagno.maxScroll - 2 * dp;
        return true;
    }

    boolean dentro(View v, float rx, float ry) {
        if (v == null || !v.isShown()) return false;
        int[] o = new int[2]; v.getLocationOnScreen(o);
        return rx >= o[0] && rx < o[0] + v.getWidth() && ry >= o[1] && ry < o[1] + v.getHeight();
    }

    void svuotaCerca() {
        if (cassettoCerca.length() == 0) return;
        zitto = true; cassettoCerca.setText(""); zitto = false;
        cassettoSporco = true;
    }

    void apriCassetto(boolean cerca) {
        svuotaCerca();
        if (cassettoSporco) riempiCassetto();
        if (!cassettoAperto()) { cassettoScorri.scrollTo(0, 0); tendaY = altezzaTenda(); }
        mettiTenda(Math.min(tendaY, altezzaTenda() - 1));
        molla(0, 0);
        if (cerca) {
            cassettoCerca.requestFocus();
            cassettoCerca.post(() -> ((InputMethodManager) getSystemService(INPUT_METHOD_SERVICE)).showSoftInput(cassettoCerca, 0));
        }
    }

    List<App> risultati() {
        String q = cassettoCerca.getText().toString().trim().toLowerCase(IT);
        List<App> r = new ArrayList<>();
        for (App a : app) if (!nascoste.app.contains(a.pkg) && (q.isEmpty() || a.nome.toLowerCase(IT).contains(q))) r.add(a);
        if (!q.isEmpty()) Collections.sort(r, (x, y) -> Boolean.compare(!x.nome.toLowerCase(IT).startsWith(q), !y.nome.toLowerCase(IT).startsWith(q)));
        return r;
    }

    void riempiCassetto() {
        if (cassettoLista == null) return;
        cassettoLista.removeAllViews(); cassettoChip.removeAllViews(); cassettoSezioni.clear();
        List<App> tutte = risultati();
        boolean cerca = !cassettoCerca.getText().toString().trim().isEmpty();
        int larg = getResources().getDisplayMetrics().widthPixels - px(32);
        cassettoSporco = cerca;   // dopo una ricerca la lista completa va rifatta
        if (cerca) {
            aggiungiSezione(L.t("RISULTATI"), tutte, larg);
            return;
        }
        for (String cat : CATEGORIE) {
            List<App> l = new ArrayList<>();
            for (App a : tutte) if (gruppo(a.pkg).equals(cat)) l.add(a);
            if (l.isEmpty()) continue;
            Collections.sort(l, (x, y) -> x.nome.compareToIgnoreCase(y.nome));
            aggiungiSezione(L.t(cat), l, larg);
            TextView ch = testo(L.t(cat), 11, GRIGIO, false);
            ch.setLetterSpacing(0.15f);
            GradientDrawable b = new GradientDrawable(); b.setStroke(px(1), Colori.alfa(Main.AZ, 0x66)); b.setCornerRadius(px(2));
            ch.setBackground(b);
            ch.setPadding(px(10), px(6), px(10), px(6));
            ch.setOnClickListener(v -> { View s = cassettoSezioni.get(cat); if (s != null) cassettoScorri.smoothScrollTo(0, s.getTop()); });
            LinearLayout.LayoutParams l2 = lp(-2, -2); l2.rightMargin = px(8);
            cassettoChip.addView(ch, l2);
        }
    }

    void aggiungiSezione(String titolo, List<App> l, int larg) {
        LinearLayout sez = new LinearLayout(this); sez.setOrientation(LinearLayout.VERTICAL);
        LinearLayout tt = new LinearLayout(this); tt.setGravity(Gravity.CENTER_VERTICAL);
        TextView t = testo(titolo, 12, RO, true); t.setLetterSpacing(0.3f);
        tt.addView(t);
        View lin = new View(this); lin.setBackgroundColor(Colori.alfa(Main.RO, 0x4D));
        LinearLayout.LayoutParams lli = new LinearLayout.LayoutParams(0, px(1), 1); lli.leftMargin = px(10);
        tt.addView(lin, lli);
        LinearLayout.LayoutParams ltt = lp(-1, -2); ltt.topMargin = px(14); ltt.bottomMargin = px(10);
        sez.addView(tt, ltt);
        GridLayout gr = new GridLayout(this);
        gr.setColumnCount(4);
        int cella = larg / 4;
        for (App a : l) {
            LinearLayout v = new LinearLayout(this);
            v.setOrientation(LinearLayout.VERTICAL);
            v.setGravity(Gravity.CENTER_HORIZONTAL);
            v.setPadding(0, px(4), 0, px(10));
            ImageView iv = new ImageView(this);
            iv.setImageDrawable(icona(a, false));
            v.addView(iv, lp(px(56), px(56)));
            TextView n = testo(a.nome, 11, TESTO, false);
            n.setSingleLine(); n.setEllipsize(TextUtils.TruncateAt.END); n.setGravity(Gravity.CENTER);
            LinearLayout.LayoutParams ln = lp(cella - px(6), -2); ln.topMargin = px(5);
            v.addView(n, ln);
            v.setOnClickListener(x -> lancia(a));
            v.setOnLongClickListener(x -> { menuApp(x, a); return true; });
            GridLayout.LayoutParams gp = new GridLayout.LayoutParams();
            gp.width = cella;
            gr.addView(v, gp);
        }
        sez.addView(gr);
        cassettoSezioni.put(titolo, sez);
        cassettoLista.addView(sez);
    }

    /** Tasto del cassetto: griglia 2x2 azzurra. */
    static class IconaGriglia extends Drawable {
        final Paint p = new Paint(Paint.ANTI_ALIAS_FLAG);
        IconaGriglia(float dp) { p.setStyle(Paint.Style.STROKE); p.setStrokeWidth(1.6f * dp); p.setColor(AZ); }
        @Override public void draw(Canvas c) {
            Rect r = getBounds();
            float s = Math.min(r.width(), r.height()), l = s * 0.42f, gap = s * 0.16f;
            float x0 = r.centerX() - s / 2, y0 = r.centerY() - s / 2;
            for (int i = 0; i < 2; i++) for (int j = 0; j < 2; j++) {
                float x = x0 + i * (l + gap), y = y0 + j * (l + gap);
                c.drawRoundRect(x, y, x + l, y + l, s * 0.08f, s * 0.08f, p);
            }
        }
        @Override public int getIntrinsicWidth() { return 48; }
        @Override public int getIntrinsicHeight() { return 48; }
        @Override public void setAlpha(int a) {}
        @Override public void setColorFilter(ColorFilter f) {}
        @Override public int getOpacity() { return PixelFormat.TRANSLUCENT; }
    }

    // ---------------------------------------------------------------- disegni
    /** Sfondo nero puro (AMOLED) con un alone bordeaux in alto. */
    static class Sfondo extends Drawable {
        final Paint p = new Paint();
        @Override public void draw(Canvas c) {
            Rect r = getBounds();
            c.drawColor(Color.BLACK);
            p.setShader(new RadialGradient(r.width() * 0.75f, 0, r.width() * 0.9f, 0x5530131A, 0x0030131A, Shader.TileMode.CLAMP));
            c.drawRect(0, 0, r.width(), r.width() * 0.9f, p);
        }
        @Override public void setAlpha(int a) {}
        @Override public void setColorFilter(ColorFilter f) {}
        @Override public int getOpacity() { return PixelFormat.OPAQUE; }
    }

    /** Pannello con angoli tagliati stile menu Cyberpunk: fondo nero, bordo azzurro, tacca gialla. */
    /** Barra del viaggio: traccia azzurra fino a dove sei (pallino giallo), bandierina rossa all'arrivo. */
    static class BarraViaggio extends View {
        final float dp; float fatto = 0;
        final Paint p = new Paint(Paint.ANTI_ALIAS_FLAG);
        BarraViaggio(Context ctx, float dp) { super(ctx); this.dp = dp; }
        @Override protected void onDraw(Canvas c) {
            float h = getHeight(), cy = h / 2, r = 4 * dp, band = 10 * dp;
            float x0 = r + 2 * dp, x1 = getWidth() - band - 2 * dp;
            float fx = x0 + (x1 - x0) * Math.max(0, fatto);
            p.setStyle(Paint.Style.FILL);
            p.setColor(0xFF123238); c.drawRoundRect(x0, cy - 2 * dp, x1, cy + 2 * dp, 2 * dp, 2 * dp, p);
            p.setColor(AZ); c.drawRoundRect(x0, cy - 2 * dp, Math.max(x0 + 1, fx), cy + 2 * dp, 2 * dp, 2 * dp, p);
            p.setColor(0xFF000000); c.drawCircle(fx, cy, r, p);
            p.setStyle(Paint.Style.STROKE); p.setStrokeWidth(2 * dp); p.setColor(GI); c.drawCircle(fx, cy, r, p);
            // bandierina
            float bx = getWidth() - band + 2 * dp;
            p.setColor(RO); p.setStrokeWidth(1.5f * dp);
            c.drawLine(bx, cy - 6 * dp, bx, cy + 6 * dp, p);
            Path f = new Path(); f.moveTo(bx, cy - 6 * dp); f.lineTo(bx + 6 * dp, cy - 3.5f * dp); f.lineTo(bx, cy - 1 * dp);
            c.drawPath(f, p);
        }
    }

    static class Pannello extends Drawable {
        final Paint fondo = new Paint(Paint.ANTI_ALIAS_FLAG), bordo = new Paint(Paint.ANTI_ALIAS_FLAG), tacca = new Paint(Paint.ANTI_ALIAS_FLAG);
        final float t, s;
        int colore = AZ, evidenza = GI, forza = 0x88;
        String cornice = "daemon", fondoTipo = "nero";   // cornice: daemon|sottile|nessuna · fondo: nero|trasparente|vetro
        Pannello(float dp) {
            t = 10 * dp; s = dp;
            fondo.setColor(Color.BLACK);
            bordo.setStyle(Paint.Style.STROKE); bordo.setStrokeWidth(1 * dp); bordo.setColor(Colori.alfa(Main.AZ, 0x88));
            tacca.setStyle(Paint.Style.STROKE); tacca.setStrokeWidth(2.5f * dp); tacca.setColor(GI);
        }
        @Override public void draw(Canvas c) {
            Rect r = getBounds();
            float o = s / 2, x0 = r.left + o, y0 = r.top + o, x1 = r.right - o, y1 = r.bottom - o;
            Path p = new Path();
            if (cornice.equals("daemon")) {
                p.moveTo(x0 + t, y0); p.lineTo(x1, y0); p.lineTo(x1, y1 - t); p.lineTo(x1 - t, y1); p.lineTo(x0, y1); p.lineTo(x0, y0 + t); p.close();
            } else p.addRoundRect(x0, y0, x1, y1, t * 0.9f, t * 0.9f, Path.Direction.CW);
            if (!fondoTipo.equals("trasparente")) {
                fondo.setColor(fondoTipo.equals("vetro") ? 0xA60A1218 : Color.BLACK);
                c.drawPath(p, fondo);
            }
            if (cornice.equals("nessuna")) return;
            bordo.setColor(Colori.alfa(colore, cornice.equals("sottile") ? 0x4D : forza));
            tacca.setColor(evidenza);
            c.drawPath(p, bordo);
            if (cornice.equals("daemon")) c.drawLine(x0, y0 + t, x0 + t, y0, tacca);
        }
        @Override public void setAlpha(int a) {}
        @Override public void setColorFilter(ColorFilter f) {}
        @Override public int getOpacity() { return PixelFormat.TRANSLUCENT; }
    }
}
