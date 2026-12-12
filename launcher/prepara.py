#!/usr/bin/env python3
# Daemon Samurai Launcher · Copyright © 2026 Bjørn (Santa Apps)
# SPDX-License-Identifier: GPL-3.0-only
"""Prepara le risorse del launcher: PNG (侍, meteo, player), font, gruppi delle app."""
import os, re, shutil, subprocess, sys

QUI = os.path.dirname(os.path.abspath(__file__))
TEL = os.path.dirname(QUI)
sys.path.insert(0, TEL)
from genera import corpo  # noqa: E402

RES = os.path.join(QUI, 'res', 'drawable-nodpi')
AS = os.path.join(QUI, 'assets')
FONT = os.path.expanduser('~/.local/share/fonts/daemon-samurai')
RO = '#FF5149'


def png(svg, dest, w, h=None):
    subprocess.run(['rsvg-convert', '-w', str(w), '-h', str(h or w), '-o', dest, '/dev/stdin'],
                   input=svg.encode(), check=True)


def simbolo(nome, dest, piena=False):
    """Icona Tabler bianca (si colora poi dal codice)."""
    if piena and corpo(nome, 'filled'):
        g = f'<g fill="#fff">{corpo(nome, "filled")}</g>'
    else:
        g = (f'<g fill="none" stroke="#fff" stroke-width="1.8" stroke-linecap="round" '
             f'stroke-linejoin="round">{corpo(nome, "outline")}</g>')
    png(f'<svg xmlns="http://www.w3.org/2000/svg" width="24" height="24" viewBox="0 0 24 24">{g}</svg>',
        os.path.join(RES, dest + '.png'), 96)


# gruppi: sezione di mappa.py -> scheda del launcher
SEZIONI = {
    'sistema / Google / Nothing': 'UTILITÀ', 'messaggi / social': 'SOCIAL', 'incontri': 'SOCIAL',
    'musica / video': 'MEDIA', 'giochi': 'GIOCHI', 'sport': 'MEDIA', 'soldi / banche': 'BANCHE',
    'shopping': 'SHOPPING', 'spesa / cibo': 'SHOPPING', 'viaggi / trasporti': 'VIAGGI',
    'casa / dispositivi': 'CASA', 'lavoro / servizi': 'LAVORO', 'AI': 'LAVORO', 'scienza / natura': 'UTILITÀ',
}


def gruppi():
    """Categoria di ogni app, dalle sezioni di mappa.py e di personale/mappa.py (se c'è, vince)."""
    cat = {}
    pers = os.path.join(TEL, 'personale', 'mappa.py')
    for f in [os.path.join(TEL, 'mappa.py')] + ([pers] if os.path.exists(pers) else []):
        sez = None
        for l in open(f):
            if l.startswith('# app personali'):
                break
            m = re.match(r'\s*#\s*(.+?)\s*$', l)
            if m and m.group(1) in SEZIONI:
                sez = SEZIONI[m.group(1)]
                continue
            m = re.match(r"\s*'([^']+)':", l)
            if m and sez:
                cat[m.group(1)] = sez
    # app che stanno meglio in un'altra categoria di quella della loro sezione
    cat.update({'com.google.android.apps.docs': 'LAVORO', 'com.google.android.apps.docs.editors.docs': 'LAVORO',
                'com.google.android.apps.docs.editors.sheets': 'LAVORO', 'com.google.android.apps.docs.editors.slides': 'LAVORO',
                'com.google.android.gm': 'LAVORO', 'com.brave.browser': 'UTILITÀ', 'com.google.android.youtube': 'MEDIA',
                'com.google.android.apps.youtube.music': 'MEDIA', 'com.google.android.calendar': 'UTILITÀ',
                'com.google.android.apps.walletnfcrel': 'BANCHE', 'com.netflix.mediaclient': 'MEDIA'})
    if os.path.exists(pers):   # spostamenti personali: GRUPPI_EXTRA in personale/mappa.py
        g = {}
        exec(open(pers).read(), g)
        cat.update(g.get('GRUPPI_EXTRA', {}))
    open(os.path.join(AS, 'gruppi.txt'), 'w').write(''.join(f'{k}={v}\n' for k, v in cat.items()))
    return len(cat)


# home predefinita (repo pubblico): app diffuse, niente posizione fissa (il meteo usa quella del telefono)
HOME_PREDEFINITA = """dock=com.google.android.dialer,com.android.chrome,com.whatsapp,org.telegram.messenger,com.google.android.apps.messaging
SOCIAL=com.instagram.android,com.whatsapp,org.telegram.messenger,com.facebook.katana,com.zhiliaoapp.musically,com.reddit.frontpage,com.discord,com.twitter.android,com.instagram.barcelona,com.linkedin.android
MEDIA=com.spotify.music,com.google.android.youtube,com.netflix.mediaclient,com.amazon.avod.thirdpartyclient,com.google.android.apps.youtube.music,tv.twitch.android.app,com.shazam.android,com.soundcloud.android
BANCHE=com.paypal.android.p2pmobile,com.google.android.apps.walletnfcrel,com.revolut.revolut,de.number26.android
MISTO=com.google.android.apps.maps,com.google.android.gm,com.google.android.calendar,com.google.android.keep,com.android.vending,com.anthropic.claude,com.openai.chatgpt,com.duolingo
"""


def home():
    """assets/home.txt: da personale/home.txt se c'è, altrimenti la home predefinita."""
    pers = os.path.join(TEL, 'personale', 'home.txt')
    testo = open(pers).read() if os.path.exists(pers) else HOME_PREDEFINITA
    open(os.path.join(AS, 'home.txt'), 'w').write(testo)
    return 'personale' if os.path.exists(pers) else 'predefinita'


def loghi_veri():
    """App con il logo vero nel pacchetto icone (brand Tabler, disegni nostri, Daemon-Icons):
    solo queste usano l'icona Daemon, le altre mostrano il loro logo originale."""
    from mappa import MAPPA
    from genera_pacchetto import SIMBOLI_NOSTRI, DAEMON_APP
    # in più: app del dock e dei tasti rapidi, dove il simbolo Daemon va bene anche senza logo vero
    anche = {'com.truecaller', 'com.nothing.camera', 'com.google.android.calculator', 'com.google.android.deskclock'}
    pk = sorted(set(k for k, v in MAPPA.items() if v.startswith('brand-') or v in SIMBOLI_NOSTRI) | set(DAEMON_APP) | anche)
    open(os.path.join(AS, 'loghi_veri.txt'), 'w').write('\n'.join(pk) + '\n')
    return len(pk)


def main():
    for d in (RES, os.path.join(AS, 'fonts')):
        os.makedirs(d, exist_ok=True)
    # glifo 侍 rosso con alone
    png(f'''<svg xmlns="http://www.w3.org/2000/svg" width="240" height="240" viewBox="0 0 240 240">
<defs><filter id="g" x="-30%" y="-30%" width="160%" height="160%"><feGaussianBlur stdDeviation="7" result="b"/>
<feMerge><feMergeNode in="b"/><feMergeNode in="SourceGraphic"/></feMerge></filter></defs>
<text x="120" y="190" text-anchor="middle" font-family="Yuji Boku" font-size="190" fill="{RO}" filter="url(#g)">侍</text></svg>''',
        os.path.join(RES, 'samurai.png'), 240)
    for n in ('sun', 'moon', 'cloud', 'cloud-rain', 'cloud-snow', 'cloud-fog', 'cloud-storm', 'search', 'music'):
        simbolo(n, 'ic_' + n.replace('-', '_'))
    for n in ('player-play', 'player-pause', 'player-skip-back', 'player-skip-forward'):
        simbolo(n, 'ic_' + n.replace('-', '_'), piena=True)
    for f in ('ChakraPetch-Regular.ttf', 'ChakraPetch-SemiBold.ttf'):
        if os.path.exists(os.path.join(FONT, f)):   # altrimenti resta quello del repo
            shutil.copy(os.path.join(FONT, f), os.path.join(AS, 'fonts', f))
    print('gruppi:', gruppi())
    print('loghi veri:', loghi_veri())
    print('home:', home())


if __name__ == '__main__':
    main()
