package com.zeng133.jxwnotificationhelper;

import android.service.notification.NotificationListenerService;
import android.service.notification.StatusBarNotification;
import android.os.Build;
import android.content.SharedPreferences;

public class DiagnosticNotificationListener extends NotificationListenerService {

    private static final String PREFS = "notification_diagnostics";

    @Override
    public void onListenerConnected() {
        super.onListenerConnected();
        SharedPreferences prefs = getSharedPreferences(PREFS, MODE_PRIVATE);
        prefs.edit()
                .putBoolean("listener_connected", true)
                .putLong("listener_connected_at", System.currentTimeMillis())
                .apply();
    }

    @Override
    public void onNotificationPosted(StatusBarNotification sbn) {
        if (sbn == null) return;

        String channelId = "not available";
        if (Build.VERSION.SDK_INT >= 26 && sbn.getNotification() != null) {
            String value = sbn.getNotification().getChannelId();
            if (value != null) channelId = value;
        }

        SharedPreferences prefs = getSharedPreferences(PREFS, MODE_PRIVATE);
        int count = prefs.getInt("callback_count", 0) + 1;
        prefs.edit()
                .putInt("callback_count", count)
                .putString("last_package", sbn.getPackageName())
                .putString("last_channel", channelId)
                .putInt("last_notification_id", sbn.getId())
                .putLong("last_callback_at", System.currentTimeMillis())
                .putString("last_event", "POSTED")
                .apply();
    }

    @Override
    public void onNotificationRemoved(StatusBarNotification sbn) {
        if (sbn == null) return;

        SharedPreferences prefs = getSharedPreferences(PREFS, MODE_PRIVATE);
        prefs.edit()
                .putString("last_removed_package", sbn.getPackageName())
                .putLong("last_removed_at", System.currentTimeMillis())
                .putString("last_event", "REMOVED")
                .apply();
    }
}
