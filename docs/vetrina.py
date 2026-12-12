#!/usr/bin/env python3
# Daemon Samurai Launcher · Copyright © 2026 Bjørn (Santa Apps)
# SPDX-License-Identifier: GPL-3.0-only
"""Disegna le immagini dei README (docs/img) con le misure e i colori del launcher.
App, agenda e meteo sono inventati. Serve build/pacchetto (genera_pacchetto.py), rsvg-convert e ffmpeg.
Uso: vetrina.py [schermate] [temi] [acquario] [social]"""
import base64, math, os, random, shutil, subprocess, sys, tempfile

QUI = os.path.dirname(os.path.abspath(__file__))
TEL = os.path.dirname(QUI)
sys.path.insert(0, TEL)
from genera import corpo  # noqa: E402
IC = os.path.join(TEL, 'build', 'pacchetto', 'res', 'drawable-nodpi')
OUT = os.path.join(QUI, 'img')
TEMI = {'Samurai': ('#5EF7FF', '#FF5149', '#F3E600'), 'Oni': ('#FF5A3C', '#FFB02E', '#FFE9C9'),
        'Sakura': ('#FF8AD0', '#B58CFF', '#FFE3F3'), 'Bamboo': ('#4DFFA0', '#C6FF3D', '#F3E600'),
        'Shogun': ('#FFC94A', '#FF5149', '#FFF3CF'), 'Ghost': ('#E8ECF2', '#8FA3B8', '#FFFFFF')}
W, H = 1080, 2392


def rgb(c): return [int(c[i:i + 2], 16) for i in (1, 3, 5)]


def mischia(a, b, k): return '#%02X%02X%02X' % tuple(round(x * (1 - k) + y * k) for x, y in zip(rgb(a), rgb(b)))


class Colori:
    def __init__(s, tema):
        s.az, s.ro, s.gi = TEMI[tema]
        base = tema == 'Samurai'
        s.mag = '#FF4FA3' if base else s.ro
        s.verde = '#4DFFC3' if base else mischia(s.az, s.gi, .35)
        s.verde2 = '#2FD6A0' if base else mischia(s.az, '#000000', .25)
        s.arancio = '#FF8A3A' if base else s.gi


# ---------------------------------------------------------------- acquario (come Acquario.java)
class Acquario:
    def __init__(s, w, h, dp, col, seme, quanti=4, alghe=(.06, .13, .84, .93, .55), ciuffi=26):
        s.w, s.h, s.dp, s.c, s.t, s.r = w, h, dp, col, 0, random.Random(seme)
        r = s.r.random
        s.alghe = [(x * w, (.45 + r() * .35) * h, i) for i, x in enumerate(alghe)]
        s.erba = [(r() * w, (6 + r() * 12) * dp, r() * 6, s.r.randrange(3)) for _ in range(ciuffi)]
        s.bolle, s.cibo, s.pesci = [], [], []
        for i in range(quanti):
            prof = .55 + (i + r()) / quanti * .45
            v = s.r.choice((-1, 1))
            s.pesci.append(dict(x=(i * .618 % 1 * .8 + .1) * w, y=(.15 + r() * .5) * h, prof=prof, L=(46 + s.r.randrange(18)) * dp * prof,
                                vel=16 * dp, fase=r() * 6, fame=0, gir=v, verso=v, col=col.arancio if i == 2 else col.ro,
                                m=[(-.3 + r() * .65, (r() - .5) * .12, .09 + r() * .07) for _ in range(3)], meta=None))
        for f in s.pesci: s.meta(f)

    def meta(s, f): f['meta'] = (s.r.random() * s.w, (.12 + s.r.random() * .62) * s.h)

    def tocco(s, x, y):
        s.cibo += [[x + (s.r.random() - .5) * 14 * s.dp, y + (s.r.random() - .5) * 8 * s.dp, 1] for _ in range(5)]
        for f in s.pesci: f['fame'] = 5

    def avanza(s, dt):
        dp, fy = s.dp, s.h - 16 * s.dp
        s.t += dt
        for f in s.pesci:
            gx, gy = f['meta']; caccia = False
            if f['fame'] > 0 and s.cibo:
                f['fame'] -= dt; caccia = True
                m = min(s.cibo, key=lambda m: math.hypot(m[0] - f['x'], m[1] - f['y'])); gx, gy = m[:2]
                if math.hypot(m[0] - f['x'], m[1] - f['y']) < f['L'] * .5: s.cibo.remove(m)
            if not caccia and math.hypot(gx - f['x'], gy - f['y']) < 14 * dp: s.meta(f)
            if abs(gx - f['x']) > 4 * dp: f['verso'] = math.copysign(1, gx - f['x'])
            f['gir'] += (f['verso'] - f['gir']) * min(1, dt * 2.5)
            f['vel'] += ((48 if caccia else 16) * dp * f['prof'] - f['vel']) * min(1, dt)
            f['x'] += f['gir'] * f['vel'] * dt
            f['y'] += max(-1, min(1, (gy - f['y']) / (40 * dp))) * f['vel'] * .45 * dt
            f['fase'] += dt * (3 + f['vel'] / (8 * dp))
        for m in s.cibo:
            m[1] = min(fy, m[1] + 14 * dp * dt)
            if m[1] >= fy: m[2] -= dt * .2
        s.cibo = [m for m in s.cibo if m[2] > 0]
        if s.r.random() < dt * 2.2:
            s.bolle.append([s.r.choice(s.alghe)[0] if s.r.random() < .5 else s.r.random() * s.w, fy, (1 + s.r.random() * 2.2) * dp, (18 + s.r.random() * 22) * dp])
        for b in s.bolle: b[1] -= b[3] * dt; b[0] += math.sin(s.t * 3 + b[3]) * 6 * dp * dt
        s.bolle = [b for b in s.bolle if b[1] > 6 * dp]

    def svg(s, k=''):
        w, h, dp, t, c, sin = s.w, s.h, s.dp, s.t, s.c, math.sin
        fy, o = h - 16 * dp, []
        tr = lambda d, col, sw, a, extra='': o.append(f"<path d='{d}' fill='none' stroke='{col}' stroke-width='{sw * dp:.2f}' stroke-opacity='{a:.3f}' {extra}/>")
        o.append(f"<defs><linearGradient id='rg{k}' x1='0' y1='0' x2='0' y2='1'><stop offset='0' stop-color='#5EF7FF'/><stop offset='1' stop-color='#5EF7FF' stop-opacity='0'/></linearGradient>"
                 f"<linearGradient id='co{k}' x1='1' x2='0' y1='0' y2='0'><stop offset='0' stop-color='{c.az}' stop-opacity='.5'/><stop offset='1' stop-color='{c.mag}' stop-opacity='.31'/></linearGradient></defs>")
        for i in range(4):
            x = w * (.15 + i * .24) + sin(t * .3 + i) * 12 * dp
            o.append(f"<path d='M{x - 6 * dp},0 L{x + 10 * dp},0 L{x + 40 * dp},{h * .8} L{x - 2 * dp},{h * .8}Z' fill='url(#rg{k})' opacity='{.086 * (.5 + .5 * sin(t * .5 + i * 1.7)):.3f}'/>")
        tr('M' + ' L'.join(f"{x * 6 * dp:.1f},{4 * dp + sin(x * 6 / 22 + t * 1.4) * 1.5 * dp:.1f}" for x in range(int(w / 6 / dp) + 1)), c.az, 1, .27)
        for i in range(4): tr(f"M0,{fy + i * i * 1.2 * dp} H{w}", c.mag, .8, (110 - i * 20) / 255)
        n = int(w / 34 / dp) + 2
        for i in range(-n, n + 1): tr(f"M{w / 2 + i * 18 * dp},{fy} L{w / 2 + i * 34 * dp},{h}", c.mag, .8, .216)
        for cx, b, rw, rh in ((w * .7, fy + 2 * dp, 26 * dp, 12 * dp), (w * .25, fy + 3 * dp, 18 * dp, 9 * dp)):
            o.append(f"<path d='M{cx - rw},{b} Q{cx - rw * .9},{b - rh * 1.1} {cx - rw * .2},{b - rh} Q{cx + rw * .5},{b - rh * 1.25} {cx + rw},{b}Z' fill='#0B0B12' stroke='{c.az}' stroke-opacity='.47' stroke-width='{dp}'/>")
            tr(f"M{cx - rw * .5},{b - rh * .95} L{cx + rw * .1},{b - rh * 1.05}", c.verde, 1.6, .43)
        u, cx, b = 4.2 * dp, w * .36, fy + dp
        for q, y1, y2 in ((3, 1, 0), (.8, 5, 1), (2.6, 6, 5), (1.8, 9, 6)): tr(f"M{cx - q * u},{b - y1 * u} H{cx + q * u} V{b - y2 * u} H{cx - q * u}Z", c.az, 1.1, .59)
        tr(f"M{cx - 3.6 * u},{b - 9 * u} Q{cx},{b - 11.5 * u} {cx + 3.6 * u},{b - 9 * u}Z", c.az, 1.1, .59)
        o.append(f"<circle cx='{cx}' cy='{b - 11.6 * u}' r='{.6 * u}' fill='none' stroke='{c.az}' stroke-opacity='.59' stroke-width='{1.1 * dp}'/>")
        a = .6 + .4 * sin(t * 1.5)
        o.append(f"<rect x='{cx - 1.1 * u}' y='{b - 8.4 * u}' width='{2.2 * u}' height='{1.8 * u}' fill='{c.gi}' fill-opacity='{.55 * a:.3f}'/><circle cx='{cx}' cy='{b - 7.5 * u}' r='{5 * u}' fill='{c.gi}' fill-opacity='{.137 * a:.3f}'/>")

        def alga(x, alt, i):
            col = c.mag if i % 3 == 2 else c.verde if i % 2 == 0 else c.az
            for q in range(3):
                ox, A = (q - 1) * 5 * dp, alt * (1 if q == 1 else .7)
                P = [(x + ox + sin(t * .9 + i * 1.3 + q + j / 8 * 3) * 9 * dp * j / 8, fy + 3 * dp - A * j / 8) for j in range(9)]
                d = 'M' + ' L'.join(f'{X:.1f},{Y:.1f}' for X, Y in P)
                tr(d, col, 5, .11, "stroke-linecap='round'"); tr(d, col, 1.6, .67, "stroke-linecap='round'")
                for j in (2, 4, 6): X, Y = P[j]; tr(f"M{X:.1f},{Y:.1f} l{(1 if j // 2 % 2 == 0 else -1) * 6 * dp},{-5 * dp}", col, 1.1, .47)
        for g in s.alghe:
            if g[2] % 2: alga(*g)
        for n, f in enumerate(s.pesci): o.append(s.koi(f, f'{k}{n}', k))
        for g in s.alghe:
            if not g[2] % 2: alga(*g)
        for x, A, fa, q in s.erba:
            for j in (-1, 0, 1):
                tr(f"M{x + j * 2 * dp:.1f},{fy + 4 * dp:.1f} Q{x + j * 3 * dp:.1f},{fy - A * .5:.1f} {x + j * 4 * dp + sin(t * 1.2 + fa + j) * 3 * dp:.1f},{fy - A * (1 if j == 0 else .75):.1f}", (c.verde, c.az, c.verde2)[q], 1.3, .59, "stroke-linecap='round'")
        for x, y, v in s.cibo: o.append(f"<circle cx='{x:.1f}' cy='{y:.1f}' r='{1.5 * dp}' fill='{c.gi}' fill-opacity='{.86 * v:.2f}'/>")
        for x, y, r, _ in s.bolle: o.append(f"<circle cx='{x:.1f}' cy='{y:.1f}' r='{r:.1f}' fill='none' stroke='{c.az}' stroke-opacity='.55' stroke-width='{.9 * dp}'/>")
        return ''.join(o)

    def koi(s, f, k, g):
        L, dp, fa, c, sin = f['L'], s.dp, f['fase'], s.c, math.sin
        h, b, bt, pf = L * .27, sin(fa * .5) * .03 * L, sin(fa) * .09 * L, sin(fa * .7) * .05 * L
        al = .45 + .55 * f['prof']
        corpo_ = (f"M{.5 * L},{.02 * L} C{.48 * L},{-.3 * h} {.3 * L},{-.52 * h} {.08 * L},{-.52 * h} C{-.12 * L},{-.5 * h} {-.28 * L},{-.25 * h + b} {-.38 * L},{-.07 * L + b}"
                  f" L{-.38 * L},{.056 * L + b} C{-.25 * L},{.3 * h + b} {-.05 * L},{.5 * h} {.12 * L},{.48 * h} C{.32 * L},{.45 * h} {.47 * L},{.3 * h} {.5 * L},{.02 * L}Z")
        coda = (f"M{-.36 * L},{-.05 * L + b} C{-.48 * L},{-.12 * L + b} {-.58 * L},{-.24 * L + bt} {-.66 * L},{-.25 * L + bt} Q{-.56 * L},{bt * .5 + b} {-.66 * L},{.24 * L + bt}"
                f" C{-.58 * L},{.23 * L + bt} {-.48 * L},{.12 * L + b} {-.36 * L},{.05 * L + b}Z")
        pinne = (f"M{.14 * L},{-.5 * h} C{.06 * L},{-.95 * h} {-.12 * L},{-.9 * h} {-.24 * L},{-.42 * h + b}Z M{.26 * L},{.36 * h} Q{.2 * L},{.9 * h + pf} {.06 * L},{.85 * h + pf} Q{.14 * L},{.55 * h} {.2 * L},{.42 * h}Z"
                 f" M{-.06 * L},{.47 * h} Q{-.12 * L},{.85 * h - pf} {-.2 * L},{.75 * h - pf} Q{-.16 * L},{.5 * h} {-.12 * L},{.42 * h}Z")
        o = [f"<g transform='translate({f['x']:.1f} {f['y']:.1f}) scale({f['gir']:.3f} 1)' stroke='{c.az}' fill='none' opacity='{al:.2f}'><clipPath id='k{k}'><path d='{corpo_}'/></clipPath>",
             f"<path d='{corpo_}' stroke-width='{6 * dp * f['prof']}' stroke-opacity='.1'/><path d='{coda}{pinne}' fill='{c.az}' fill-opacity='.2' stroke-width='{.8 * dp}' stroke-opacity='.75'/>"]
        for i in range(-2, 3): o.append(f"<path d='M{-.38 * L},0 L{-.62 * L},{i * .1 * L + bt}' stroke-width='{.8 * dp}' stroke-opacity='.33'/>")
        o.append(f"<path d='{corpo_}' fill='url(#co{g})' stroke='none'/><g clip-path='url(#k{k})'>")
        for x, y, r in f['m']: o.append(f"<circle cx='{x * L}' cy='{(y - .06) * L}' r='{r * L}' fill='{f['col']}' fill-opacity='.6' stroke='none'/>")
        x = -.35
        while x < .45: o.append(f"<path d='M{(x + .025) * L},{-.173 * L} A{.05 * L},{.2 * L} 0 0 1 {(x + .025) * L},{.173 * L}' stroke-width='{.6 * dp}' stroke-opacity='.25'/>"); x += .07
        y = -.2 * L + s.t * 12 * dp % (3 * dp)
        while y < .2 * L: o.append(f"<path d='M{-.4 * L},{y} H{.52 * L}' stroke-width='{.6 * dp}' stroke-opacity='.25'/>"); y += 3 * dp
        o.append(f"</g><path d='{corpo_}' stroke-width='{1.3 * dp}'/><path d='M{.38 * L},{-.01 * L} L{-.34 * L},0' stroke-width='{.7 * dp}' stroke-opacity='.5'/>"
                 f"<circle cx='{.39 * L}' cy='{-.035 * L}' r='{1.4 * dp * max(.8, f['prof'])}' fill='#fff' stroke='none'/><path d='M{.294 * L},{-.094 * L} A{.07 * L},{.1 * L} 0 0 1 {.294 * L},{.094 * L}' stroke-width='{.8 * dp}' stroke-opacity='.5'/>"
                 f"<path d='M{.49 * L},{.05 * L} L{.56 * L},{.1 * L} M{.47 * L},{.07 * L} L{.52 * L},{.13 * L}' stroke-width='{.8 * dp}' stroke-opacity='.8'/></g>")
        return ''.join(o)


# ---------------------------------------------------------------- pezzi dell'interfaccia
def testo(x, y, s, dim, col='#F0F0F2', sp=0, peso=400, anc='start', extra=''):
    s = s.replace('&', '&amp;').replace("'", '&#39;')
    return f"<text x='{x}' y='{y}' font-family='Chakra Petch' font-size='{dim}' font-weight='{peso}' letter-spacing='{sp}' fill='{col}' text-anchor='{anc}' {extra}>{s}</text>"


def icona(cx, cy, d, pkg):
    n = os.path.join(IC, 'ds_' + ''.join(q if q.isalnum() else '_' for q in pkg.lower()) + '.png')
    b = base64.b64encode(open(n, 'rb').read()).decode()
    return f"<image x='{cx - d / 2}' y='{cy - d / 2}' width='{d}' height='{d}' filter='url(#tema)' href='data:image/png;base64,{b}'/>"


def tabler(cx, cy, d, nome, col, tipo='outline', sw=1.8):
    st = f"fill='{col}'" if tipo == 'filled' else f"fill='none' stroke='{col}' stroke-width='{sw}' stroke-linecap='round' stroke-linejoin='round'"
    return f"<g transform='translate({cx - d / 2} {cy - d / 2}) scale({d / 24})' {st}>{corpo(nome, tipo)}</g>"


def pannello(c, x, y, x2, y2, t=26):
    return (f"<path d='M{x + t},{y} H{x2} V{y2 - t} L{x2 - t},{y2} H{x} V{y + t}Z' fill='#000' stroke='{c.az}' stroke-opacity='.5' stroke-width='2.5'/>"
            f"<path d='M{x},{y + t} L{x + t},{y}' stroke='{c.gi}' stroke-width='6'/>")


def riga(c, x, x2, y, a=.3): return f"<path d='M{x},{y} H{x2}' stroke='{c.az}' stroke-opacity='{a}' stroke-width='2.5'/>"


def foglio(c, corpo_):
    r, g, b = (v / 244 for v in rgb(c.az))
    return (f"<svg xmlns='http://www.w3.org/2000/svg' width='{W}' height='{H}' viewBox='0 0 {W} {H}'><defs>"
            f"<filter id='tema' color-interpolation-filters='sRGB'><feColorMatrix values='0 {r:.3f} 0 0 0 0 {g:.3f} 0 0 0 0 {b:.3f} 0 0 0 0 0 0 1 0'/></filter>"
            f"<filter id='alone' x='-20%' y='-30%' width='140%' height='160%'><feGaussianBlur stdDeviation='11' result='b'/><feMerge><feMergeNode in='b'/><feMergeNode in='SourceGraphic'/></feMerge></filter>"
            f"</defs><rect width='{W}' height='{H}' fill='#000'/>{corpo_}</svg>")


T = {'it': dict(data='SABATO · 12 DIC', meteo='▲14° ▼8° · NUVOLOSO', naviga='NAVIGA', mappe='Mappe', rapidi=('Fotocamera', 'Calcolatri…', 'Sveglie'), agenda='AGENDA',
                ev=(('SAB', '12', '18:30 – 20:30', 'Prove con la band'), ('DOM', '13', '20:00 – 22:00', 'Cena da Yuki'), ('MAR', '15', '10:00 – 12:00', 'Mostra di ukiyo-e')),
                niente='Niente in riproduzione · tocca per apr…', schede=('SOCIAL', 'MEDIA', 'BANCHE', 'MISTO'), tutte='TUTTE LE APP', cerca='CERCA APP…',
                cat=('MEDIA', 'SOCIAL', 'BANCHE', 'LAVORO', 'GIOCHI'), imp='IMPOSTAZIONI',
                sez=(('HOME', ('Modifica blocchi', 'Transizioni', 'Doppio tocco')), ('SCHEDE', None), ('DOCK', ('App nel dock',)), ('ASPETTO', ('Colori', 'Icone')), ('ALTRO', ('Permessi', 'Backup', 'Guida', 'Lingua'))),
                nuova='+ Nuova scheda', dona=('SOSTIENI IL PROGETTO', 'Se ti piace il mio launcher, considera', 'una donazione!', 'DONA SU KO-FI'), lingua='Italiano'),
     'en': dict(data='SATURDAY · 12 DEC', meteo='▲14° ▼8° · CLOUDY', naviga='NAVIGATE', mappe='Maps', rapidi=('Camera', 'Calculator', 'Alarms'), agenda='AGENDA',
                ev=(('SAT', '12', '18:30 – 20:30', 'Band rehearsal'), ('SUN', '13', '20:00 – 22:00', "Dinner at Yuki's"), ('TUE', '15', '10:00 – 12:00', 'Ukiyo-e exhibition')),
                niente='Nothing playing · tap to open', schede=('SOCIAL', 'MEDIA', 'BANKING', 'MIXED'), tutte='ALL APPS', cerca='SEARCH APPS…',
                cat=('MEDIA', 'SOCIAL', 'BANKING', 'WORK', 'GAMES'), imp='SETTINGS',
                sez=(('HOME', ('Edit blocks', 'Transitions', 'Double tap')), ('TABS', None), ('DOCK', ('Dock apps',)), ('APPEARANCE', ('Colors', 'Icons')), ('MORE', ('Permissions', 'Backup', 'Guide', 'Language'))),
                nuova='+ New tab', dona=('SUPPORT THE PROJECT', 'If you like my launcher, consider', 'making a donation!', 'DONATE ON KO-FI'), lingua='English')}


def home(l, tema='Samurai', seme=11):
    c, t, o = Colori(tema), T[l], []
    o += [testo(38, 156, '11:42', 158, c.az, 0, 600, extra="filter='url(#alone)'"), testo(42, 239, t['data'], 40, c.ro, 9, 600),
          tabler(440, 70, 76, 'cloud', c.az), testo(488, 95, '11°', 68, '#F0F0F2', 0, 600), testo(408, 154, 'TOKYO', 27, c.az, 6), testo(408, 189, t['meteo'], 24, '#8A8F99'),
          f"<text x='1024' y='186' font-family='Yuji Boku' font-size='168' fill='{c.ro}' text-anchor='end' filter='url(#alone)'>侍</text>",
          f"<path d='M36,346 H184' stroke='{c.gi}' stroke-width='5'/>", riga(c, 194, 1042, 346),
          pannello(c, 38, 370, 530, 714), testo(68, 417, t['naviga'], 27, c.az, 6, 600)]
    for x, p, n in ((172, 'com.waze', 'Waze'), (392, 'com.google.android.apps.maps', t['mappe'])): o += [icona(x, 498, 116, p), testo(x, 591, n, 27, anc='middle')]
    for x, d, p, n in zip((115, 288, 457), (144, 134, 134), ('com.nothing.camera', 'com.google.android.calculator', 'com.google.android.deskclock'), t['rapidi']):
        o += [icona(x, 823, d, p), testo(x, 927, n, 28, anc='middle')]
    o += [pannello(c, 552, 370, 1042, 956), testo(581, 423, t['agenda'], 28, c.az, 6, 600), riga(c, 580, 1020, 446)]
    for i, (g, n, ora, tit) in enumerate(t['ev']):
        y, q = 466 + i * 130, c.ro if i == 0 else c.az
        o += [f"<rect x='578' y='{y}' width='94' height='102' rx='5' fill='{q}' fill-opacity='.13' stroke='{q}' stroke-opacity='.7' stroke-width='2.5'/>", testo(626, y + 31, g, 20, q, 2, 600, 'middle'),
              testo(625, y + 77, n, 38, peso=600, anc='middle'), testo(694, y + 33, ora, 26, q), testo(694, y + 84, tit, 34, peso=600)]
    o += [pannello(c, 38, 980, 1042, 1200), "<rect x='74' y='1030' width='120' height='120' fill='#14101E'/>", tabler(134, 1090, 88, 'music', c.az),
          testo(220, 1068, 'Spotify', 36, peso=600), testo(220, 1115, t['niente'], 27, '#8A8F99'), "<rect x='220' y='1142' width='490' height='5' rx='2' fill='#33303D'/>"]
    for x, n in ((773, 'player-skip-back'), (870, 'player-play'), (964, 'player-skip-forward')): o.append(tabler(x, 1091, 62, n, c.az, 'filled'))
    o += [pannello(c, 38, 1224, 1042, 2174), tabler(92, 1275, 54, 'search', c.ro, sw=2)]
    x = 151
    for n in t['schede']: o.append(testo(x, 1281, n, 31, '#8A8F99', 5)); x += len(n) * 25 + 46
    o += [tabler(983, 1276, 68, 'layout-grid', c.az), riga(c, 64, 1018, 1320)]
    a = Acquario(954, 830, 2.625, c, seme)
    for _ in range(4000):   # attimo buono: koi di profilo, dentro il quadro e ben distanziate
        a.avanza(1 / 20)
        f = a.pesci
        if a.t > 12 and all(abs(q['gir']) > .95 and .1 * a.w < q['x'] < .9 * a.w for q in f) and all(
                math.hypot(q['x'] - z['x'], (q['y'] - z['y']) * 1.6) > 230 for i, q in enumerate(f) for z in f[:i]): break
    o.append(f"<clipPath id='ac'><rect x='64' y='1322' width='954' height='830'/></clipPath><g clip-path='url(#ac)'><g transform='translate(64 1322)'>{a.svg()}</g></g>")
    for x, p in zip((138, 338, 539, 740, 941), ('com.google.android.dialer', 'com.android.chrome', 'com.whatsapp', 'org.telegram.messenger', 'com.google.android.apps.messaging')): o.append(icona(x, 2298, 142, p))
    return foglio(c, ''.join(o))


APP = (('com.letterboxd.letterboxd Letterboxd', 'com.netflix.mediaclient Netflix', 'com.amazon.avod.thirdpartyclient Prime Video', 'com.shazam.android Shazam', 'com.soundcloud.android SoundCloud', 'com.spotify.music Spotify', 'com.google.android.youtube YouTube', 'com.google.android.apps.youtube.music YouTube Music'),
       ('com.discord Discord', 'com.facebook.katana Facebook', 'com.instagram.android Instagram', 'com.linkedin.android LinkedIn', 'com.pinterest Pinterest', 'com.reddit.frontpage Reddit', 'org.telegram.messenger Telegram', 'com.instagram.barcelona Threads', 'com.zhiliaoapp.musically TikTok', 'tv.twitch.android.app Twitch', 'com.whatsapp WhatsApp', 'com.twitter.android X'),
       ('com.paypal.android.p2pmobile PayPal',), ('com.openai.chatgpt ChatGPT', 'com.google.android.apps.docs Drive', 'com.google.android.gm Gmail', 'com.google.android.keep Keep'))


def cassetto(l):
    c, t = Colori('Samurai'), T[l]
    o = [testo(48, 85, t['tutte'], 45, c.az, 9, 600), f"<path d='M990,55 L1023,88 M1023,55 L990,88' stroke='#9AA0AA' stroke-width='4'/><path d='M43,130 H173' stroke='{c.gi}' stroke-width='5'/>", riga(c, 184, 1037, 130),
         f"<rect x='43' y='161' width='994' height='96' fill='#0D0B14' stroke='{c.ro}' stroke-opacity='.75' stroke-width='3'/>", tabler(94, 209, 56, 'search', c.ro, sw=2), testo(149, 222, t['cerca'], 37, '#8A8F99', 3)]
    x = 43
    for n in t['cat'] + ('SHOPPING',):
        w = len(n) * 21 + 48
        o += [f"<rect x='{x}' y='285' width='{w}' height='68' fill='none' stroke='{c.az}' stroke-opacity='.5' stroke-width='2.5'/>", testo(x + w / 2, 329, n, 28, '#8A8F99', 3, anc='middle')]; x += w + 22
    y = 437
    for n, l_ in zip(t['cat'], APP):
        o += [testo(47, y, n, 32, c.ro, 7, 600), f"<path d='M{47 + len(n) * 29 + 20},{y - 11} H1037' stroke='{c.ro}' stroke-opacity='.45' stroke-width='2.5'/>"]
        for i, a in enumerate(l_):
            p, nome = a.split(' ', 1); cx, cy = 166 + i % 4 * 249, y + 122 + i // 4 * 235
            o += [icona(cx, cy, 146, p), testo(cx, cy + 115, nome, 28, anc='middle')]
        y += 122 + (len(l_) - 1) // 4 * 235 + 217
    return foglio(c, ''.join(o))


def impostazioni(l):
    c, t = Colori('Samurai'), T[l]
    fr = lambda y: f"<path d='M1018,{y - 22} l8,8 l-8,8' fill='none' stroke='{c.gi}' stroke-width='4'/>"
    o = [f"<path d='M78,78 L60,96 L78,114' fill='none' stroke='{c.az}' stroke-width='7'/>", testo(124, 118, t['imp'], 68, c.az, 9, 600), f"<text x='1024' y='132' font-family='Yuji Boku' font-size='112' fill='{c.ro}' text-anchor='end' filter='url(#alone)'>侍</text>"]
    o += [pannello(c, 54, 225, 1026, 680, 32), testo(91, 282, t['dona'][0], 29, c.az, 7, 600), riga(c, 91, 994, 305), testo(91, 375, t['dona'][1], 45), testo(91, 433, t['dona'][2], 45),
          f"<path d='M123,510 H994 V620 L962,652 H91 V542Z' fill='{c.az}'/>", testo(546, 596, t['dona'][3], 42, '#000', 8, 600, 'middle')]
    for (n, voci), y in zip(t['sez'], (777, 1227, 1900, 2143, 2492)):
        o += [testo(56, y, n, 29, c.az, 7, 600), riga(c, 54, 1026, y + 27)]
        if voci is None:
            for i, s in enumerate(t['schede']): yy = y + 117 + i * 106; o += [f"<path d='M56,{yy - 24} h21 m-21,9 h21 m-21,9 h21' stroke='#B8BCC6' stroke-width='3'/>", testo(107, yy, s, 42), fr(yy)]
            o.append(testo(54, y + 541, t['nuova'], 42, c.gi, 0, 600)); continue
        for i, s in enumerate(voci):
            yy = y + 115 + i * 103; o += [testo(54, yy, s, 44), fr(yy)]
            if i == 3: o.append(testo(992, yy, t['lingua'], 37, c.gi, anc='end'))
    return foglio(c, ''.join(o))


def png(svg, dest, w):
    subprocess.run(['rsvg-convert', '--unlimited', '-w', str(w), '-o', dest], input=svg.encode(), check=True)


def acquario():
    w, h, dp, fps, sec = 560, 300, 1.45, 15, 10
    a = Acquario(w, h, dp, Colori('Samurai'), 5, 6, (.05, .11, .88, .95, .6, .74), 40)
    for _ in range(120): a.avanza(1 / 20)
    d = tempfile.mkdtemp()
    try:
        for i in range(fps * sec):
            if i == 30: a.tocco(w * .5, h * .25)
            if i == 95: a.tocco(w * .78, h * .3)
            a.avanza(1 / fps)
            png(f"<svg xmlns='http://www.w3.org/2000/svg' width='{w}' height='{h}'><rect width='{w}' height='{h}' fill='#000'/>{a.svg()}</svg>", f'{d}/{i:03}.png', w)
        subprocess.run(['ffmpeg', '-loglevel', 'error', '-y', '-threads', '1', '-framerate', str(fps), '-i', f'{d}/%03d.png', '-vf', 'split[a][b];[a]palettegen=max_colors=224[p];[b][p]paletteuse=dither=none', os.path.join(OUT, 'aquarium.gif')], check=True)
    finally:
        shutil.rmtree(d)


def social():
    """Immagine 1280x640 che appare quando si condivide il link."""
    c = Colori('Samurai')
    a = Acquario(1280, 640, 2.3, c, 5, 5, (.03, .08, .9, .96, .83), 60)
    for _ in range(300): a.avanza(1 / 20)
    for f, (x, y, v) in zip(a.pesci, ((330, 130, 1), (215, 440, 1), (1010, 150, -1), (1075, 440, -1), (800, 545, 1))): f.update(x=x, y=y, gir=v)   # lontane dal testo
    m = lambda y, s_, d, col, sp, extra='': testo(640 + sp / 2, y, s_, d, col, sp, 600, 'middle', extra)
    return foglio(c, a.svg() + f"<text x='640' y='225' font-family='Yuji Boku' font-size='170' fill='{c.ro}' text-anchor='middle' filter='url(#alone)'>侍</text>"
                  + m(335, 'DAEMON SAMURAI', 80, c.az, 8, "filter='url(#alone)'") + f"<path d='M490,368 H790' stroke='{c.gi}' stroke-width='5'/>"
                  + m(425, 'ANDROID LAUNCHER', 36, '#F0F0F2', 12) + m(472, 'FREE · OPEN SOURCE', 26, '#B8BCC6', 7)
                  ).replace(f"width='{W}' height='{H}' viewBox='0 0 {W} {H}'", "width='1280' height='640' viewBox='0 0 1280 640'").replace(f"<rect width='{W}' height='{H}'", "<rect width='1280' height='640'")


if __name__ == '__main__':
    cosa = sys.argv[1:] or ['schermate', 'temi', 'acquario', 'social']
    os.makedirs(OUT, exist_ok=True)
    if 'schermate' in cosa:
        for l in T:
            for n, f in (('home', home), ('drawer', cassetto), ('settings', impostazioni)): png(f(l), f'{OUT}/{n}-{l}.png', 720)
    if 'temi' in cosa:
        d = tempfile.mkdtemp()
        for i, n in enumerate(TEMI): png(home('en', n, 11 + i), f'{d}/{i}.png', 340)
        subprocess.run(['ffmpeg', '-loglevel', 'error', '-y'] + sum((['-i', f'{d}/{i}.png'] for i in range(6)), []) + ['-filter_complex', ''.join(f'[{i}]pad=iw+16:ih+16:8:8:0x16161C[v{i}];' for i in range(6)) + ''.join(f'[v{i}]' for i in range(6)) + 'hstack=6', f'{OUT}/themes.png'], check=True)
        shutil.rmtree(d)
    if 'acquario' in cosa: acquario()
    if 'social' in cosa: png(social(), f'{OUT}/social.png', 1280)
