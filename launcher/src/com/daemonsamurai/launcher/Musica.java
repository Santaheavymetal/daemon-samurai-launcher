// Daemon Samurai Launcher · Copyright © 2026 Bjørn (Santa Apps)
// SPDX-License-Identifier: GPL-3.0-only
package com.daemonsamurai.launcher;

import android.app.Notification;
import android.os.Handler;
import android.os.Looper;
import android.service.notification.NotificationListenerService;
import android.service.notification.StatusBarNotification;

/**
 * Accesso alle notifiche: serve per le sessioni multimediali (Spotify ecc.)
 * e per leggere la notifica del navigatore in uso (riquadro NAVIGAZIONE).
 */
public class Musica extends NotificationListenerService {
    static volatile Musica attivo;
    static volatile Runnable avvisa;     // impostato da Main: ridisegna il riquadro navigazione

    /** Qualsiasi app che segnala ad Android una navigazione; Waze e Maps anche quando non lo dichiarano. */
    static boolean navigatore(StatusBarNotification s) {
        String p = s.getPackageName();
        return Notification.CATEGORY_NAVIGATION.equals(s.getNotification().category)
                || p.equals("com.waze") || p.equals("com.google.android.apps.maps");
    }

    /** La notifica di navigazione in corso (fissa), o null. */
    static StatusBarNotification navigazione() {
        Musica m = attivo;
        if (m == null) return null;
        try {
            StatusBarNotification scelta = null;
            for (StatusBarNotification s : m.getActiveNotifications()) {
                if (!navigatore(s) || !s.isOngoing()) continue;
                if (scelta == null || s.getPostTime() > scelta.getPostTime()) scelta = s;
            }
            return scelta;
        } catch (Exception e) { return null; }
    }

    void cambiato() {
        Runnable r = avvisa;
        if (r != null) new Handler(Looper.getMainLooper()).post(r);
    }

    @Override public void onListenerConnected() { attivo = this; cambiato(); }
    @Override public void onListenerDisconnected() { attivo = null; cambiato(); }
    @Override public void onNotificationPosted(StatusBarNotification s) { if (navigatore(s)) cambiato(); }
    @Override public void onNotificationRemoved(StatusBarNotification s) { if (navigatore(s)) cambiato(); }
}
