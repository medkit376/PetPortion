package com.example.petportion;

import android.Manifest;
import android.app.NotificationManager;
import android.app.PendingIntent;
import android.content.Intent;
import android.content.pm.PackageManager;
import android.os.Build;

import androidx.core.app.NotificationCompat;
import androidx.core.content.ContextCompat;

import com.google.firebase.messaging.FirebaseMessagingService;
import com.google.firebase.messaging.RemoteMessage;

public class CloudMessagingService extends FirebaseMessagingService {
    @Override public void onMessageReceived(RemoteMessage message) {
        if (CloudSync.user(this) == null || !CloudSync.pushEnabled(this)
                || !FeedingReminder.canNotify(this)
                || (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU
                && ContextCompat.checkSelfPermission(this, Manifest.permission.POST_NOTIFICATIONS)
                != PackageManager.PERMISSION_GRANTED)) {
            return;
        }
        String text = message.getData().get("body");
        if (text == null && message.getNotification() != null) {
            text = message.getNotification().getBody();
        }
        if (text == null || text.trim().isEmpty()) {
            return;
        }
        FeedingReminder.ensureChannel(this);
        PendingIntent open = PendingIntent.getActivity(this, 521,
                new Intent(this, MainActivity.class).addFlags(Intent.FLAG_ACTIVITY_CLEAR_TOP),
                PendingIntent.FLAG_IMMUTABLE | PendingIntent.FLAG_UPDATE_CURRENT);
        getSystemService(NotificationManager.class).notify(521,
                new NotificationCompat.Builder(this, FeedingReminder.CHANNEL)
                        .setSmallIcon(R.drawable.ic_reminder_status)
                        .setContentTitle(getString(R.string.app_name))
                        .setContentText(text)
                        .setStyle(new NotificationCompat.BigTextStyle().bigText(text))
                        .setContentIntent(open)
                        .setAutoCancel(true)
                        .build());
    }
}
