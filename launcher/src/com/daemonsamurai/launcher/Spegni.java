// Daemon Samurai Launcher · Copyright © 2026 Bjørn (Santa Apps)
// SPDX-License-Identifier: GPL-3.0-only
package com.daemonsamurai.launcher;

import android.accessibilityservice.AccessibilityService;
import android.view.accessibility.AccessibilityEvent;

/** Serve solo a spegnere lo schermo col doppio tocco: non riceve eventi e non legge le finestre. */
public class Spegni extends AccessibilityService {
    static volatile Spegni attivo;

    @Override protected void onServiceConnected() { attivo = this; }
    @Override public boolean onUnbind(android.content.Intent i) { attivo = null; return super.onUnbind(i); }
    @Override public void onAccessibilityEvent(AccessibilityEvent e) {}
    @Override public void onInterrupt() {}

    static boolean schermo() {
        Spegni s = attivo;
        return s != null && s.performGlobalAction(GLOBAL_ACTION_LOCK_SCREEN);
    }
}
