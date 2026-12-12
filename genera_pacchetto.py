#!/usr/bin/env python3
# Daemon Samurai Launcher · Copyright © 2026 Bjørn (Santa Apps)
# SPDX-License-Identifier: GPL-3.0-only
"""Pacchetto icone Android "Daemon Samurai" (stile A, come il PC).

Crea in ./build/pacchetto i sorgenti del pacchetto (manifest, appfilter, PNG);
poi compila.sh lo trasforma in APK.
Formato: standard ADW/Nova (appfilter.xml), letto da Nothing Launcher, Nova, Lawnchair...
"""
import os, re, shutil, subprocess, html
from mappa import MAPPA
from genera import corpo, DAEMON, DAEMON_AZ

QUI = os.path.dirname(os.path.abspath(__file__))
B = os.path.join(QUI, 'build', 'pacchetto')
PKG = 'com.daemonsamurai.icone'
LATO = 192  # px, xxxhdpi

# app per cui usare direttamente le icone Daemon-Icons del PC
DAEMON_APP = {
    'com.brave.browser': 'brave',
}


# simboli disegnati a mano (griglia 24x24): nero = traforato, bianco = disco
SIMBOLI_NOSTRI = {
    'rai': '<text x="12" y="16.6" text-anchor="middle" font-family="Chakra Petch" font-weight="700" font-size="13" letter-spacing="0" fill="#000">Rai</text>',
    'radio105': '<text x="12" y="16.6" text-anchor="middle" font-family="Chakra Petch" font-weight="700" font-size="13" letter-spacing="-0.5" fill="#000">105</text>',
    'io': '<text x="12" y="18.2" text-anchor="middle" font-family="Chakra Petch" font-weight="700" font-size="17" letter-spacing="0.5" fill="#000">IO</text>',
    'firetv': '<text x="12" y="11.4" text-anchor="middle" font-family="Chakra Petch" font-weight="700" font-size="8.6" letter-spacing="0" fill="#000">fire</text><text x="12" y="19.4" text-anchor="middle" font-family="Chakra Petch" font-weight="700" font-size="8.6" letter-spacing="0" fill="#000">tv</text>',
    'prime': '<text x="12" y="13" text-anchor="middle" font-family="Chakra Petch" font-weight="700" font-size="8.4" letter-spacing="0" fill="#000">prime</text><path fill="none" stroke="#000" stroke-width="1.6" stroke-linecap="round" d="M5.5 16.2q6.5 3.6 13 0"/><path fill="#000" d="M17.2 14.6l2.6.8-1.2 2.4z"/>',
    'duolingo': '<path fill="#000" d="M4 9.5 5.2 3.6 9 6.6Q12 5.6 15 6.6L18.8 3.6 20 9.5V15q0 6.4-8 7-8-.6-8-7z"/><circle cx="8.6" cy="11.4" r="3.1" fill="#fff"/><circle cx="15.4" cy="11.4" r="3.1" fill="#fff"/><circle cx="9.2" cy="11.8" r="1.4" fill="#000"/><circle cx="14.8" cy="11.8" r="1.4" fill="#000"/><path fill="#fff" d="M10.4 15h3.2L12 17.4z"/>',
    'vikings': '<path fill="#000" d="M4.6 16Q4.6 6.4 12 6.4T19.4 16z"/><rect x="3.4" y="15.2" width="17.2" height="3" rx="1.2" fill="#000"/><path fill="#000" d="M5.4 11.8Q1 10.4.8 2.4 3.2 7.6 7.2 8.6z"/><path fill="#000" d="M18.6 11.8Q23 10.4 23.2 2.4 20.8 7.6 16.8 8.6z"/><rect x="10.9" y="16.4" width="2.2" height="5.4" rx=".6" fill="#000"/><circle cx="12" cy="11.6" r="1.3" fill="#fff"/>',
    # N di Netflix piena (traforata nel disco), come le altre icone
    'netflix': '<path fill="#000" d="M5.6 2.6h4l4.8 11.6V2.6h4v18.8h-4L9.6 9.8v11.6h-4z"/>',
    'telegram': '<g transform="translate(-1 -1)"><path fill="#000" d="M21.2 3.6 2.9 10.7c-1.1.4-1 1.9.1 2.2l4.5 1.4 1.7 5.4c.3 1 1.5 1.2 2.2.5l2.5-2.4 4.5 3.3c.9.6 2.1.2 2.3-.9L23 5.2c.3-1.2-.8-2.1-1.8-1.6z"/>'
                '<path fill="none" stroke="#fff" stroke-width="1.5" stroke-linecap="round" stroke-linejoin="round" d="M7.6 14.2 18.6 7.2 10.6 15.4l-.5 3.6"/></g>',
}


def svg_icona(simbolo=None, daemon=None, lettera=None):
    if simbolo in SIMBOLI_NOSTRI:
        return svg_con_simbolo(SIMBOLI_NOSTRI[simbolo])
    if daemon:
        # disco pieno come le altre icone (alcune Daemon-Icons lo hanno al 75%)
        t = re.sub(r'opacity:0\.\d+;?', '', open(os.path.join(DAEMON, daemon + '.svg')).read())
        return con_fondo_nero(t)
    if lettera:
        sim = (f'<text x="12" y="17.6" text-anchor="middle" font-family="Chakra Petch" '
               f'font-weight="700" font-size="16" fill="#000">{html.escape(lettera)}</text>')
    else:
        piena = corpo(simbolo, 'filled')
        if piena:
            sim = f'<g fill="#000">{piena}</g>'
        else:
            sim = (f'<g fill="none" stroke="#000" stroke-width="2.2" stroke-linecap="round" '
                   f'stroke-linejoin="round">{corpo(simbolo, "outline")}</g>')
    return svg_con_simbolo(sim)


def con_fondo_nero(t):
    """Quadrato nero pieno sotto l'icona: senza trasparenze il sistema (tendina notifiche) allarga
    l'icona a tutto il cerchio invece di rimpicciolirla su un disco bianco."""
    vb = re.search(r'viewBox="([\d.\s-]+)"', t)
    x, y, w, h = (float(v) for v in vb.group(1).split()) if vb else (0, 0, 48, 48)
    cerchio = f'<rect x="{x}" y="{y}" width="{w}" height="{h}" fill="#000"/>'
    fine = re.search(r'<svg\b[^>]*>', t).end()
    return t[:fine] + cerchio + t[fine:]


def svg_con_simbolo(sim):
    return f'''<svg xmlns="http://www.w3.org/2000/svg" width="48" height="48" viewBox="0 0 48 48">
<defs><mask id="m"><rect width="48" height="48" fill="#fff"/>
<g transform="translate(13.2 13.2) scale(0.9)">{sim}</g></mask></defs>
<rect width="48" height="48" fill="#000"/>
<path fill="{DAEMON_AZ}" fill-rule="evenodd" d="M24 0.2a23.8 23.8 0 1 0 0 47.6a23.8 23.8 0 1 0 0-47.6zM24 3.56a20.44 20.44 0 1 1 0 40.88a20.44 20.44 0 1 1 0-40.88z"/>
<circle cx="24" cy="24" r="17.32" fill="{DAEMON_AZ}" mask="url(#m)"/>
</svg>'''


def png(svg, dest):
    subprocess.run(['rsvg-convert', '-w', str(LATO), '-h', str(LATO), '-o', dest, '/dev/stdin'],
                   input=svg.encode(), check=True)


def nome_drawable(pkg):
    return 'ds_' + re.sub(r'[^a-z0-9]', '_', pkg.lower())


def main():
    if os.path.exists(B):
        shutil.rmtree(B)
    dr = os.path.join(B, 'res', 'drawable-nodpi')
    os.makedirs(dr)
    os.makedirs(os.path.join(B, 'res', 'xml'))
    os.makedirs(os.path.join(B, 'res', 'values'))
    os.makedirs(os.path.join(B, 'assets'))

    # le proprie app (personale/, escluso da git) se ci sono, altrimenti l'elenco pubblico
    elenco = os.path.join(QUI, 'personale', 'launchable.txt')
    if not os.path.exists(elenco):
        elenco = os.path.join(QUI, 'componenti.txt')
    componenti = [l.strip() for l in open(elenco) if '/' in l and not l.startswith('#')]
    filtri, fatti = [], set()
    for c in componenti:
        pkg, act = c.split('/', 1)
        if act.startswith('.'):
            act = pkg + act
        nd = nome_drawable(pkg)
        if pkg not in fatti:
            if pkg in DAEMON_APP:
                svg = svg_icona(daemon=DAEMON_APP[pkg])
            elif pkg in MAPPA:
                svg = svg_icona(simbolo=MAPPA[pkg])
            else:
                svg = svg_icona(lettera=pkg.split('.')[-1][:1].upper())
            png(svg, os.path.join(dr, nd + '.png'))
            fatti.add(pkg)
        filtri.append(f'  <item component="ComponentInfo{{{pkg}/{act}}}" drawable="{nd}" />')

    # app non previste: anello Daemon dietro l'icona originale rimpicciolita
    anello = (f'<svg xmlns="http://www.w3.org/2000/svg" width="48" height="48" viewBox="0 0 48 48">'
              f'<circle cx="24" cy="24" r="23.8" fill="#0A0C14"/>'
              f'<path fill="{DAEMON_AZ}" fill-rule="evenodd" d="M24 0.2a23.8 23.8 0 1 0 0 47.6a23.8 23.8 0 1 0 0-47.6zM24 3.56a20.44 20.44 0 1 1 0 40.88a20.44 20.44 0 1 1 0-40.88z"/></svg>')
    png(anello, os.path.join(dr, 'ds_iconback.png'))
    png(svg_icona(simbolo='flame'), os.path.join(dr, 'ds_logo.png'))

    appfilter = ('<?xml version="1.0" encoding="utf-8"?>\n<resources>\n'
                 '  <iconback img1="ds_iconback" />\n  <scale factor="0.62" />\n'
                 + '\n'.join(filtri) + '\n</resources>\n')
    open(os.path.join(B, 'res', 'xml', 'appfilter.xml'), 'w').write(appfilter)
    open(os.path.join(B, 'assets', 'appfilter.xml'), 'w').write(appfilter)

    nomi = sorted(nome_drawable(p) for p in fatti)
    drawable = ('<?xml version="1.0" encoding="utf-8"?>\n<resources>\n  <version>1</version>\n'
                '  <category title="Tutte" />\n'
                + '\n'.join(f'  <item drawable="{n}" />' for n in nomi) + '\n</resources>\n')
    open(os.path.join(B, 'res', 'xml', 'drawable.xml'), 'w').write(drawable)
    open(os.path.join(B, 'assets', 'drawable.xml'), 'w').write(drawable)

    open(os.path.join(B, 'res', 'values', 'colori.xml'), 'w').write(
        '<?xml version="1.0" encoding="utf-8"?>\n<resources><color name="ds_nero">#FF000000</color></resources>\n')
    open(os.path.join(B, 'res', 'values', 'strings.xml'), 'w').write(
        '<?xml version="1.0" encoding="utf-8"?>\n<resources>\n'
        '  <string name="app_name">Daemon Samurai Icone</string>\n</resources>\n')

    azioni = ['org.adw.launcher.THEMES', 'com.gau.go.launcherex.theme', 'com.novalauncher.THEME',
              'com.teslacoilsw.launcher.THEME', 'com.anddoes.launcher.THEME', 'com.dlto.atom.launcher.THEME',
              'com.fede.launcher.THEME_ICONPACK', 'com.lge.launcher2.THEME', 'net.oneplus.launcher.icons.ACTION_PICK_ICON',
              'ginlemon.smartlauncher.THEMES', 'com.lawnchair.icons.THEMED_ICON', 'app.lawnchair.icons.THEMED_ICON',
              'com.android.launcher3.action.ICON_PACK']
    filtri_xml = '      <intent-filter><action android:name="android.intent.action.MAIN" /><category android:name="android.intent.category.LAUNCHER" /></intent-filter>\n' + '\n'.join(
        f'      <intent-filter><action android:name="{a}" /><category android:name="android.intent.category.DEFAULT" /></intent-filter>'
        for a in azioni)
    manifest = f'''<?xml version="1.0" encoding="utf-8"?>
<manifest xmlns:android="http://schemas.android.com/apk/res/android" package="{PKG}"
    android:versionCode="8" android:versionName="1.7">
  <uses-sdk android:minSdkVersion="26" android:targetSdkVersion="35" />
  <application android:label="@string/app_name" android:icon="@drawable/ds_logo" android:hasCode="false">
    <activity android:name="android.app.Activity" android:exported="true" android:label="@string/app_name">
{filtri_xml}
    </activity>
  </application>
</manifest>
'''
    open(os.path.join(B, 'AndroidManifest.xml'), 'w').write(manifest)
    print(f'ok: {len(fatti)} icone, {len(filtri)} componenti -> {B}')


if __name__ == '__main__':
    main()
