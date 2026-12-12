// Daemon Samurai Launcher · Copyright © 2026 Bjørn (Santa Apps)
// SPDX-License-Identifier: GPL-3.0-only
package com.daemonsamurai.launcher;

import android.app.PendingIntent;
import android.content.ComponentName;
import android.content.Intent;
import android.os.Build;
import android.service.quicksettings.Tile;
import android.service.quicksettings.TileService;

/** Pulsante della tendina che spegne lo schermo da qualsiasi app. */
public class Tessera extends TileService {
    @Override public void onStartListening() {
        Tile t = getQsTile();
        if (t == null) return;
        t.setState(Tile.STATE_INACTIVE);   // è un'azione, non un interruttore
        t.updateTile();
    }

    @Override public void onClick() {
        if (Spegni.schermo()) return;
        // servizio non attivo: si aprono le impostazioni del launcher
        Intent i = new Intent(Intent.ACTION_MAIN).setComponent(new ComponentName(getPackageName(), "com.daemonsamurai.launcher.Impostazioni"))
                .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
        if (Build.VERSION.SDK_INT >= 34) startActivityAndCollapse(PendingIntent.getActivity(this, 0, i, PendingIntent.FLAG_IMMUTABLE));
        else startActivityAndCollapse(i);
    }
}
