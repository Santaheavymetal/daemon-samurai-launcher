#!/usr/bin/env python3
# Daemon Samurai Launcher · Copyright © 2026 Bjørn (Santa Apps)
# SPDX-License-Identifier: GPL-3.0-only
"""Icone telefono Daemon Samurai: due stili a confronto.

Stile A "pc"   : come Daemon-Icons (anello + disco azzurro, simbolo traforato).
                 Se esiste l'icona Daemon-Icons dell'app la usa (GPL3, Simply Circles).
Stile B "cyber": tessera con angoli tagliati stile menu Cyberpunk 2077,
                 bordo rosso, simbolo azzurro con alone, tacca gialla.
Simboli: Tabler Icons (MIT) in ./tabler.

Uso: genera.py [cartella_uscita]
"""
import os, re, sys

QUI = os.path.dirname(os.path.abspath(__file__))
TAB = os.path.join(QUI, 'tabler')
DAEMON = os.path.expanduser('~/.local/share/icons/Daemon-Icons/scalable/apps')
OUT = sys.argv[1] if len(sys.argv) > 1 else os.path.join(QUI, 'anteprima')

AZ = '#5EF7FF'      # azzurro
RO = '#FF5149'      # rosso
GI = '#F3E600'      # giallo
DAEMON_AZ = '#5DF4FE'

# nome visibile, simbolo tabler, icona Daemon-Icons (o None)
APP = [
    ('Telefono',     'phone',           None),
    ('Messaggi',     'message-circle',  None),
    ('Fotocamera',   'camera',          None),
    ('Galleria',     'photo',           None),
    ('WhatsApp',     'brand-whatsapp',  None),
    ('Instagram',    'brand-instagram', None),
    ('YouTube',      'brand-youtube',   None),
    ('Spotify',      'brand-spotify',   None),
    ('Netflix',      'brand-netflix',   'netflix'),
    ('Telegram',     'brand-telegram',  'telegram'),
    ('Chrome',       'brand-chrome',    None),
    ('Impostazioni', 'settings',        None),
]


def corpo(nome, tipo):
    """Elementi interni di un'icona Tabler (senza il tag <svg>)."""
    p = os.path.join(TAB, tipo, nome + '.svg')
    if not os.path.exists(p):
        return None
    s = open(p).read()
    s = re.sub(r'<!--.*?-->', '', s, flags=re.S)
    s = re.sub(r'^.*?<svg[^>]*>', '', s, flags=re.S)
    s = s.replace('</svg>', '')
    # il primo path "M0 0h24v24H0z" è il riquadro vuoto di Tabler
    s = re.sub(r'<path[^>]*d="M0 0h24v24H0z"[^>]*/>', '', s)
    return s.strip()


def stile_pc(simbolo, daemon):
    if daemon and os.path.exists(os.path.join(DAEMON, daemon + '.svg')):
        return open(os.path.join(DAEMON, daemon + '.svg')).read()
    piena = corpo(simbolo, 'filled')
    if piena:
        sim = f'<g fill="#000">{piena}</g>'
    else:
        sim = (f'<g fill="none" stroke="#000" stroke-width="2.2" stroke-linecap="round" '
               f'stroke-linejoin="round">{corpo(simbolo, "outline")}</g>')
    return f'''<svg xmlns="http://www.w3.org/2000/svg" width="48" height="48" viewBox="0 0 48 48">
<defs><mask id="m"><rect width="48" height="48" fill="#fff"/>
<g transform="translate(13.2 13.2) scale(0.9)">{sim}</g></mask></defs>
<path fill="{DAEMON_AZ}" fill-rule="evenodd" d="M24 0.2a23.8 23.8 0 1 0 0 47.6a23.8 23.8 0 1 0 0-47.6zM24 3.56a20.44 20.44 0 1 1 0 40.88a20.44 20.44 0 1 1 0-40.88z"/>
<circle cx="24" cy="24" r="17.32" fill="{DAEMON_AZ}" mask="url(#m)"/>
</svg>'''


def stile_cyber(simbolo):
    sim = corpo(simbolo, 'outline')
    forma = 'M11 2.5H45.5V37L37 45.5H2.5V11Z'
    return f'''<svg xmlns="http://www.w3.org/2000/svg" width="48" height="48" viewBox="0 0 48 48">
<defs>
<linearGradient id="f" x1="0" y1="0" x2="0" y2="1"><stop offset="0" stop-color="#30131A"/><stop offset="1" stop-color="#0A0C14"/></linearGradient>
<filter id="g" x="-30%" y="-30%" width="160%" height="160%"><feGaussianBlur stdDeviation="1.1" result="b"/><feMerge><feMergeNode in="b"/><feMergeNode in="SourceGraphic"/></feMerge></filter>
</defs>
<path d="{forma}" fill="url(#f)" stroke="{RO}" stroke-width="1.6" stroke-linejoin="miter"/>
<path d="M2.5 11L11 2.5" stroke="{GI}" stroke-width="2.4"/>
<path d="M6 41.5H16" stroke="{RO}" stroke-width="1.2" opacity=".7"/>
<path d="M40 6.5H42" stroke="{AZ}" stroke-width="1.2" opacity=".8"/>
<g filter="url(#g)" transform="translate(10.4 10.4) scale(1.133)" fill="none" stroke="{AZ}" stroke-width="1.7" stroke-linecap="round" stroke-linejoin="round">{sim}</g>
</svg>'''


def main():
    for d in ('pc', 'cyber'):
        os.makedirs(os.path.join(OUT, d), exist_ok=True)
    for nome, sim, dae in APP:
        f = nome.lower() + '.svg'
        open(os.path.join(OUT, 'pc', f), 'w').write(stile_pc(sim, dae))
        open(os.path.join(OUT, 'cyber', f), 'w').write(stile_cyber(sim))
    celle = lambda d: '\n'.join(
        f'<div class="app"><img src="{d}/{n.lower()}.svg"><span>{n}</span></div>' for n, _, _ in APP)
    html = f'''<!DOCTYPE html><html lang="it"><head><meta charset="utf-8">
<title>Daemon Samurai — icone telefono</title>
<style>
body{{margin:0;background:#07080c;color:#ddd;font-family:"Chakra Petch",sans-serif;display:flex;flex-direction:column;align-items:center;padding:24px}}
h1{{color:{RO};letter-spacing:.15em;font-weight:600;margin:0 0 6px}}
p{{color:#8a8f99;margin:0 0 24px}}
.fila{{display:flex;gap:48px;flex-wrap:wrap;justify-content:center}}
.tel{{width:340px;height:700px;border-radius:38px;border:3px solid #222;padding:70px 18px 0;box-sizing:border-box;
 background:linear-gradient(#30131A,#050A10);position:relative}}
.tel h2{{position:absolute;top:-44px;left:0;right:0;text-align:center;color:{AZ};font-weight:500;letter-spacing:.1em;margin:0}}
.ora{{position:absolute;top:22px;left:28px;color:#eee;font-size:14px}}
.griglia{{display:grid;grid-template-columns:repeat(4,1fr);row-gap:26px}}
.app{{display:flex;flex-direction:column;align-items:center;gap:6px}}
.app img{{width:58px;height:58px}}
.app span{{font-size:11px;color:#e6e6e6}}
.tel.l{{background:linear-gradient(#cfd3da,#9aa0aa)}}
.tel.l .app span,.tel.l .ora{{color:#111}}
</style></head><body>
<h1>侍 DAEMON SAMURAI — TELEFONO</h1>
<p>Anteprima su sfondo scuro (sopra) e chiaro (sotto). Scegli lo stile, poi faccio tutte le icone.</p>
<div class="fila">
<div class="tel"><h2>A · COME IL PC</h2><div class="ora">12:34</div><div class="griglia">{celle('pc')}</div></div>
<div class="tel"><h2>B · CYBERPUNK</h2><div class="ora">12:34</div><div class="griglia">{celle('cyber')}</div></div>
</div><br><br><br>
<div class="fila">
<div class="tel l"><div class="ora">12:34</div><div class="griglia">{celle('pc')}</div></div>
<div class="tel l"><div class="ora">12:34</div><div class="griglia">{celle('cyber')}</div></div>
</div></body></html>'''
    open(os.path.join(OUT, 'index.html'), 'w').write(html)
    print('ok', OUT)


if __name__ == '__main__':
    main()
