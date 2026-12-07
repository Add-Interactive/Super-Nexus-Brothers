package com.addinteractive.supernexus;

import android.app.Notification;
import android.content.SharedPreferences;
import android.os.Bundle;
import android.service.notification.NotificationListenerService;
import android.service.notification.StatusBarNotification;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/** v0.8: notification listener — feeds the in-world unread badges and the
 *  map MAIL signpost panel. Everything is best-effort and guarded: if the
 *  user never enables notification access, this service simply never runs
 *  and the game behaves exactly as before. Notification text lives only in
 *  this holder (in memory) for the panel; counts are also persisted so the
 *  badges approximately survive process death. */
public class NotifListener extends NotificationListenerService {

    public static class Item {
        public String pkg, label, title, text;
        public long when;
    }

    public static volatile boolean connected = false;
    public static final Map<String, Integer> counts = new LinkedHashMap<>();
    public static final List<Item> latest = new ArrayList<>();

    @Override public void onListenerConnected() {
        connected = true;
        try {
            // seed from whatever is currently in the shade
            StatusBarNotification[] act = getActiveNotifications();
            synchronized (latest) {
                counts.clear(); latest.clear();
                if (act != null) {
                    for (StatusBarNotification sbn : act) addLocked(sbn, false);
                }
            }
            persist();
        } catch (Exception ignored) {}
    }

    @Override public void onListenerDisconnected() { connected = false; }

    @Override public void onNotificationPosted(StatusBarNotification sbn) {
        try {
            synchronized (latest) { addLocked(sbn, true); }
            persist();
        } catch (Exception ignored) {}
    }

    @Override public void onNotificationRemoved(StatusBarNotification sbn) {
        try {
            String pkg = sbn.getPackageName();
            synchronized (latest) {
                counts.remove(pkg);
                for (int i = latest.size() - 1; i >= 0; i--)
                    if (latest.get(i).pkg.equals(pkg)) latest.remove(i);
            }
            persist();
        } catch (Exception ignored) {}
    }

    private void addLocked(StatusBarNotification sbn, boolean countIt) {
        if (sbn == null) return;
        String pkg = sbn.getPackageName();
        if (pkg == null || pkg.equals(getPackageName())) return;
        Notification n = sbn.getNotification();
        if (n == null) return;
        if ((n.flags & Notification.FLAG_GROUP_SUMMARY) != 0) return;   // skip group headers
        if (countIt) {
            Integer c = counts.get(pkg);
            counts.put(pkg, c == null ? 1 : c + 1);
        } else {
            counts.put(pkg, (counts.containsKey(pkg) ? counts.get(pkg) : 0) + 1);
        }
        Item it = new Item();
        it.pkg = pkg;
        it.when = sbn.getPostTime();
        it.label = pkg;
        try {
            CharSequence lbl = getPackageManager().getApplicationLabel(
                    getPackageManager().getApplicationInfo(pkg, 0));
            if (lbl != null) it.label = String.valueOf(lbl);
        } catch (Exception ignored) {}
        Bundle ex = n.extras;
        CharSequence t = ex != null ? ex.getCharSequence(Notification.EXTRA_TITLE) : null;
        CharSequence x = ex != null ? ex.getCharSequence(Notification.EXTRA_TEXT) : null;
        if (x == null && ex != null) x = ex.getCharSequence(Notification.EXTRA_BIG_TEXT);
        it.title = t != null ? String.valueOf(t) : "";
        it.text = x != null ? String.valueOf(x) : "";
        // newest first, replace any older entry for the same conversation-ish key
        for (int i = latest.size() - 1; i >= 0; i--) {
            Item o = latest.get(i);
            if (o.pkg.equals(pkg) && o.title.equals(it.title)) latest.remove(i);
        }
        latest.add(0, it);
        while (latest.size() > 15) latest.remove(latest.size() - 1);
    }

    /** Counts -> prefs as "pkg=count;pkg=count" so GameView can badge even
     *  before the service has connected in this process. */
    private void persist() {
        try {
            StringBuilder sb = new StringBuilder();
            synchronized (latest) {
                for (Map.Entry<String, Integer> e : counts.entrySet()) {
                    if (sb.length() > 0) sb.append(';');
                    sb.append(e.getKey()).append('=').append(e.getValue());
                }
            }
            SharedPreferences sp = getSharedPreferences("supernexus", MODE_PRIVATE);
            sp.edit().putString("notif_counts", sb.toString()).apply();
        } catch (Exception ignored) {}
    }
}
