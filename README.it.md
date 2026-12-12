<div align="center">

# 侍 Daemon Samurai Launcher

**Una home cyberpunk per Android, con un acquario di koi vivo.**

[English](README.md) · [Scarica](../../releases/latest) · [Domande](../../discussions) · [Segnala un problema](../../issues/new/choose)

![Android 12+](https://img.shields.io/badge/Android-12%2B-5EF7FF?style=flat-square&labelColor=000000)
![Licenza GPL-3.0](https://img.shields.io/badge/licenza-GPL--3.0-FF5149?style=flat-square&labelColor=000000)
![Senza pubblicità](https://img.shields.io/badge/pubblicit%C3%A0-zero-F3E600?style=flat-square&labelColor=000000)

<img src="docs/img/aquarium.gif" width="560" alt="Koi al neon che nuotano nell'acquario">

</div>

Nero puro, contorni al neon e koi che nuotano dove tocchi. Gratis, codice aperto, senza pubblicità e senza tracciamento. Tutta l'app pesa circa mezzo megabyte.

## Anteprima

<div align="center">
<img src="docs/img/home-it.png" width="30%" alt="Home">
<img src="docs/img/drawer-it.png" width="30%" alt="Cassetto delle app">
<img src="docs/img/settings-it.png" width="30%" alt="Impostazioni">
</div>

## Cosa fa

- **Acquario.** Le koi nuotano nella home e vengono a mangiare dove tocchi. Scorri di lato per aprire le schede delle app.
- **Blocchi.** Orologio, meteo, agenda, musica, navigazione, icone, cartelle e widget di qualsiasi app. Si spostano e ridimensionano liberamente, fino a 8 pagine.
- **Cassetto delle app.** Scorri in su per tutte le app, divise per categoria, con la ricerca.
- **Sei temi**, oppure tre colori scelti da te.
- **Transizioni.** 12 effetti fra le pagine e 8 tornando alla home.
- **Icone.** Funziona con quasi tutti i pacchetti di icone. Ogni app si può rinominare o nascondere.
- **Doppio tocco** per spegnere lo schermo o aprire un'app.
- **Backup e ripristino** su un file che resta a te.
- **Italiano e inglese.**

<div align="center">
<img src="docs/img/themes.png" width="90%" alt="I sei temi">
</div>

## Installazione

Serve Android 12 o successivo.

1. Scarica `daemon-samurai-launcher.apk` dall'[ultima versione](../../releases/latest). `daemon-samurai-icons.apk` è il pacchetto di icone abbinato, facoltativo.
2. Apri il file e consenti l'installazione quando Android lo chiede.
3. Apri **Daemon** e segui la guida.

### Se Android blocca un permesso

Per le app installate fuori dal Play Store, Android può bloccare l'accesso a notifiche, uso delle app e accessibilità. Per consentirlo:

1. Apri le **Info app** del launcher.
2. Tocca **⋮** in alto e scegli **Consenti impostazioni con limitazioni**.
3. Torna indietro e attiva il permesso.

## Permessi

Sono tutti facoltativi.

| Permesso | A cosa serve |
|---|---|
| Posizione | Meteo del posto in cui sei. In alternativa scegli una città |
| Calendario | Agenda |
| Accesso alle notifiche | Comandi della musica e indicazioni di Google Maps |
| Uso delle app | Ordinare le app dalla più usata |
| Microfono | Barre della musica. Android lo chiede per leggere il livello del suono; non viene registrato nulla |
| Accessibilità | Spegnere lo schermo col doppio tocco. Non può leggere lo schermo |

Calendario, notifiche e uso delle app non escono mai dal telefono. Il launcher va in rete solo per il meteo ([Open-Meteo](https://open-meteo.com)) e i nomi dei luoghi ([OpenStreetMap](https://www.openstreetmap.org/copyright)), che ricevono le coordinate o la città che scrivi.

## Buono a sapersi

- Waze non condivide le indicazioni, quindi il blocco navigazione mostra solo che è attivo. Con Google Maps funziona tutto.
- È nato su un Nothing Phone (3a). Se sul tuo telefono qualcosa si vede male, [segnalalo](../../issues/new/choose).

## Domande e idee

- Ti serve aiuto o vuoi mostrare la tua home? Usa le [Discussions](../../discussions).
- Hai trovato un problema o hai un'idea? [Apri una segnalazione](../../issues/new/choose), in italiano o in inglese.

## Sostieni il progetto

Il launcher è e resta gratis. Se ti piace, puoi offrirmi un caffè su [Ko-fi](https://ko-fi.com/santaheavymetal).

## Traduzioni

Copia [`launcher/assets/lingue/en.txt`](launcher/assets/lingue/en.txt), dagli come nome il codice della tua lingua, traduci la parte destra di ogni riga e apri una pull request.

## Compilare

Java puro, senza librerie e senza Gradle. Servono Android SDK (build-tools e piattaforma 35 o successiva), JDK 17, Python 3 e `rsvg-convert`.

```bash
export DAEMON_KS_PASS=scegli-una-password
python3 genera_pacchetto.py && ./compila.sh   # pacchetto icone; crea anche la tua chiave di firma
launcher/compila.sh                           # launcher
launcher/compila.sh installa                  # compila e installa con adb
```

Conserva bene `chiave-firma.jks` e non pubblicarla mai.

## Crediti e licenza

Copyright © 2026 Bjørn · Santa Apps. Codice: [GPL-3.0](LICENSE).

- Puoi usare il launcher liberamente, senza citarmi.
- Se ne distribuisci copie o versioni modificate, mantieni il copyright, indica le modifiche e pubblica il codice con la stessa licenza.
- Per una versione modificata usa per favore un altro nome e un'altra icona, così non si confonde con questa.

Lavori di altri inclusi nel progetto:

- Simboli: [Tabler Icons](https://tabler.io/icons), MIT.
- Stile ad anello e icona di Brave: Daemon-Icons, basate su Simply Circles di [Jorge Cabrera (ju1464)](https://github.com/ju1464) e [Brokoli-mate](https://github.com/brokoli-mate), GPL-3.0.
- Font: [Chakra Petch](https://github.com/m4rc1e/Chakra-Petch), SIL Open Font License. Il kanji 侍 è disegnato con Yuji Boku, SIL Open Font License.

Nomi e loghi delle app appartengono ai rispettivi proprietari. Questo progetto non è affiliato con loro.
