# Daemon Samurai Launcher · Copyright © 2026 Bjørn (Santa Apps)
# SPDX-License-Identifier: GPL-3.0-only
# Pacchetto Android -> simbolo Tabler (si preferisce la versione "filled" se esiste).
# Le app non in elenco ricevono l'iniziale del nome (vedi genera_pacchetto.py).
# I commenti "# sezione" diventano le categorie del cassetto (launcher/prepara.py).
# Le proprie app si aggiungono in personale/mappa.py (escluso da git): stesso formato, vince su questo.
MAPPA = {
    # sistema / Google / Nothing
    'com.android.chrome': 'brand-chrome',
    'com.android.settings': 'settings',
    'com.android.vending': 'brand-google-play',
    'com.google.android.apps.bard': 'sparkles',
    'com.google.android.apps.docs': 'brand-google-drive',
    'com.google.android.apps.docs.editors.docs': 'file-text',
    'com.google.android.apps.docs.editors.sheets': 'table',
    'com.google.android.apps.docs.editors.slides': 'presentation',
    'com.google.android.apps.maps': 'brand-google-maps',
    'com.google.android.apps.messaging': 'message-circle',
    'com.google.android.apps.nbu.files': 'folder',
    'com.google.android.apps.photos': 'brand-google-photos',
    'com.google.android.apps.tachyon': 'video',
    'com.google.android.apps.youtube.music': 'brand-youtube',
    'com.google.android.apps.authenticator2': 'shield-lock',
    'com.google.android.apps.chromecast.app': 'home',
    'com.google.android.apps.googleassistant': 'microphone',
    'com.google.android.apps.subscriptions.red': 'brand-google-one',
    'com.google.android.apps.walletnfcrel': 'wallet',
    'com.google.android.calculator': 'calculator',
    'com.google.android.calendar': 'calendar',
    'com.google.android.contacts': 'address-book',
    'com.google.android.deskclock': 'alarm',
    'com.google.android.dialer': 'phone',
    'com.google.android.gm': 'brand-gmail',
    'com.google.android.googlequicksearchbox': 'brand-google',
    'com.google.android.inputmethod.latin': 'keyboard',
    'com.google.android.keep': 'bulb',
    'com.google.android.play.games': 'device-gamepad-2',
    'com.google.android.youtube': 'brand-youtube',
    'com.google.ar.lens': 'camera-search',
    'com.nothing.camera': 'camera',
    'com.nothing.gallery': 'photo',
    'com.nothing.soundrecorder': 'microphone',
    'com.nothing.weather': 'cloud',
    'com.touchtype.swiftkey': 'keyboard',
    'org.fdroid.fdroid': 'brand-android',
    'com.truecaller': 'phone-call',
    # messaggi / social
    'com.whatsapp': 'brand-whatsapp',
    'org.telegram.messenger': 'telegram',
    'com.instagram.android': 'brand-instagram',
    'com.instagram.barcelona': 'brand-threads',
    'com.facebook.katana': 'brand-facebook',
    'com.facebook.orca': 'brand-messenger',
    'com.discord': 'brand-discord',
    'com.twitter.android': 'brand-x',
    'com.reddit.frontpage': 'brand-reddit',
    'com.pinterest': 'brand-pinterest',
    'com.tumblr': 'brand-tumblr',
    'com.linkedin.android': 'brand-linkedin',
    'com.zhiliaoapp.musically': 'brand-tiktok',
    'tv.twitch.android.app': 'brand-twitch',
    # musica / video
    'com.spotify.music': 'brand-spotify',
    'com.netflix.mediaclient': 'netflix',
    'com.amazon.avod.thirdpartyclient': 'prime',
    'com.dazn': 'ball-football',
    'com.soundcloud.android': 'brand-soundcloud',
    'com.bandcamp.android': 'brand-bandcamp',
    'com.shazam.android': 'brand-shazam',
    'com.letterboxd.letterboxd': 'brand-letterboxd',
    'com.niksoftware.snapseed': 'brand-snapseed',
    'com.canva.editor': 'palette',
    'wp.wattpad': 'book',
    # giochi
    'com.chess': 'chess-knight',
    'com.nintendo.znca': 'device-nintendo',
    'com.valvesoftware.android.steam.community': 'brand-steam',
    'com.valvesoftware.steamlink': 'device-gamepad',
    'com.duolingo': 'duolingo',
    # soldi / banche
    'com.paypal.android.p2pmobile': 'brand-paypal',
    'com.revolut.revolut': 'building-bank',
    'de.number26.android': 'building-bank',
    # shopping
    'com.amazon.mShop.android.shopping': 'brand-amazon',
    'com.alibaba.aliexpresshd': 'shopping-bag',
    'com.ebay.mobile': 'gavel',
    'com.etsy.android': 'brand-etsy',
    'fr.vinted': 'brand-vinted',
    'com.ingka.ikea.app': 'armchair',
    'com.decathlon.app': 'run',
    # spesa / cibo
    'com.app.tgtg': 'leaf',
    'com.deliveroo.orderapp': 'brand-deliveroo',
    'com.glovo': 'moped',
    'com.mcdonalds.mobileapp': 'brand-mcdonalds',
    # viaggi / trasporti
    'com.waze': 'brand-waze',
    'com.ubercab': 'brand-uber',
    'com.airbnb.android': 'brand-airbnb',
    'com.booking': 'brand-booking',
    'com.tripadvisor.tripadvisor': 'brand-tripadvisor',
    'net.skyscanner.android.main': 'plane',
    'com.thetrainline': 'train',
    # casa / dispositivi
    'com.tuya.smartlife': 'smart-home',
    'ch.protonvpn.android': 'shield-lock',
    # lavoro / servizi
    'com.indeed.android.jobsearch': 'briefcase',
    'com.adobe.scan.android': 'scan',
    'com.brave.browser': 'brand-brave',
    # AI
    'com.anthropic.claude': 'sparkles',
    'com.openai.chatgpt': 'brand-openai',
    # scienza / natura
    'org.plantnet': 'plant',
}

# app personali (personale/mappa.py, escluso da git): aggiungono o sostituiscono voci
import os as _os
_PERS = _os.path.join(_os.path.dirname(_os.path.abspath(__file__)), 'personale', 'mappa.py')
if _os.path.exists(_PERS):
    _g = {}
    exec(open(_PERS).read(), _g)
    MAPPA.update(_g.get('MAPPA', {}))
