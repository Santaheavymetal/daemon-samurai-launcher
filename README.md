<div align="center">

# 侍 Daemon Samurai Launcher

**A cyberpunk home screen for Android, with a living koi aquarium.**

[Italiano](README.it.md) · [Download](../../releases/latest) · [Questions](../../discussions) · [Report a bug](../../issues/new/choose)

![Android 12+](https://img.shields.io/badge/Android-12%2B-5EF7FF?style=flat-square&labelColor=000000)
![License GPL-3.0](https://img.shields.io/badge/license-GPL--3.0-FF5149?style=flat-square&labelColor=000000)
![No ads](https://img.shields.io/badge/ads-none-F3E600?style=flat-square&labelColor=000000)

<img src="docs/img/aquarium.gif" width="560" alt="Neon koi swimming in the aquarium">

</div>

Pure black, neon outlines, and koi that swim to wherever you touch. Free, open source, no ads and no tracking. The whole app is about half a megabyte.

## Preview

<div align="center">
<img src="docs/img/home-en.png" width="30%" alt="Home screen">
<img src="docs/img/drawer-en.png" width="30%" alt="App drawer">
<img src="docs/img/settings-en.png" width="30%" alt="Settings">
</div>

## Features

- **Aquarium.** Koi swim on your home screen and come to eat where you tap. Swipe sideways to open your app tabs.
- **Blocks.** Clock, weather, agenda, music, navigation, icons, folders and widgets from any app. Move and resize them freely, on up to 8 pages.
- **App drawer.** Swipe up for every app, sorted by category, with search.
- **Six themes**, or pick your own three colors.
- **Transitions.** 12 effects between pages and 8 for returning home.
- **Icons.** Works with most icon packs. Rename or hide any app.
- **Double tap** to turn off the screen or open an app.
- **Backup and restore** to a file you keep.
- **English and Italian.**

<div align="center">
<img src="docs/img/themes.png" width="90%" alt="The six themes">
</div>

## Install

You need Android 12 or later.

1. Download `daemon-samurai-launcher.apk` from the [latest release](../../releases/latest). `daemon-samurai-icons.apk` is the optional matching icon pack.
2. Open the file and allow the installation when Android asks.
3. Open **Daemon** and follow the guide.

### If Android blocks a permission

For apps installed outside the Play Store, Android may block notification, usage and accessibility access. To allow them:

1. Open the launcher's **App info**.
2. Tap **⋮** at the top and choose **Allow restricted settings**.
3. Go back and turn on the permission.

## Permissions

All of them are optional.

| Permission | Used for |
|---|---|
| Location | Local weather. You can pick a city instead |
| Calendar | Agenda |
| Notification access | Music controls and Google Maps directions |
| App usage | Sorting apps by most used |
| Microphone | Music bars. Android asks for it to read the sound level; nothing is recorded |
| Accessibility | Turning off the screen with a double tap. It cannot read the screen |

Calendar, notifications and app usage never leave your phone. The launcher goes online only for weather ([Open-Meteo](https://open-meteo.com)) and place names ([OpenStreetMap](https://www.openstreetmap.org/copyright)), which receive your coordinates or the city you type.

## Good to know

- Waze doesn't share its directions, so the navigation block only shows that it is running. Google Maps works fully.
- It was made on a Nothing Phone (3a). If something looks wrong on your phone, please [report it](../../issues/new/choose).

## Questions and ideas

- Need help, or want to show your setup? Use [Discussions](../../discussions).
- Found a bug or have an idea? [Open an issue](../../issues/new/choose). English and Italian are both fine.

## Support the project

The launcher is free and will stay free. If you like it, you can buy me a coffee on [Ko-fi](https://ko-fi.com/santaheavymetal).

## Translate

Copy [`launcher/assets/lingue/en.txt`](launcher/assets/lingue/en.txt), name it with your language code, translate the right side of each line and open a pull request.

## Build

Plain Java, no libraries and no Gradle. You need the Android SDK (build-tools and platform 35 or later), JDK 17, Python 3 and `rsvg-convert`.

```bash
export DAEMON_KS_PASS=choose-a-password
python3 genera_pacchetto.py && ./compila.sh   # icon pack; also creates your signing key
launcher/compila.sh                           # launcher
launcher/compila.sh installa                  # build and install over adb
```

Keep your `chiave-firma.jks` safe and never publish it.

## Credits and license

Copyright © 2026 Bjørn · Santa Apps. Code: [GPL-3.0](LICENSE).

- You can use the launcher freely, no credit needed.
- If you distribute copies or modified versions, keep the copyright notice, state your changes and publish the source under the same license.
- For a modified version, please use a different name and icon so it isn't confused with this one.

Work by others included in this project:

- Symbols: [Tabler Icons](https://tabler.io/icons), MIT.
- Ring style and Brave icon: Daemon-Icons, based on Simply Circles by [Jorge Cabrera (ju1464)](https://github.com/ju1464) and [Brokoli-mate](https://github.com/brokoli-mate), GPL-3.0.
- Font: [Chakra Petch](https://github.com/m4rc1e/Chakra-Petch), SIL Open Font License. The 侍 kanji is drawn with Yuji Boku, SIL Open Font License.

App names and logos belong to their owners. This project is not affiliated with them.
