package com.example.petportion;

import android.Manifest;
import android.app.AlarmManager;
import android.app.NotificationChannel;
import android.app.NotificationManager;
import android.app.PendingIntent;
import android.content.Context;
import android.content.Intent;
import android.content.SharedPreferences;
import android.content.pm.PackageManager;
import android.os.Build;

import androidx.core.app.NotificationCompat;
import androidx.core.content.ContextCompat;

import java.util.Calendar;

final class FeedingReminder {
    static final String CHANNEL = "feeding";
    static final String ACTION = "com.example.petportion.FEEDING_REMINDER";
    private static final int REQUEST_CODE = 301;

    private FeedingReminder() {}

    static SharedPreferences settings(Context context) {
        String id = AccountStore.activeId(context);
        String name = "guest".equals(id) ? "feeding_reminder" : "feeding_reminder_" + id;
        return context.getSharedPreferences(name, Context.MODE_PRIVATE);
    }

    static void schedule(Context context) {
        SharedPreferences settings = settings(context);
        AlarmManager alarms = context.getSystemService(AlarmManager.class);
        PendingIntent operation = alarmIntent(context, PendingIntent.FLAG_UPDATE_CURRENT);
        if (!settings.getBoolean("enabled", false)) {
            alarms.cancel(operation);
            operation.cancel();
            return;
        }

        Calendar next = Calendar.getInstance();
        next.set(Calendar.HOUR_OF_DAY, settings.getInt("hour", 19));
        next.set(Calendar.MINUTE, settings.getInt("minute", 0));
        next.set(Calendar.SECOND, 0);
        next.set(Calendar.MILLISECOND, 0);
        if (next.getTimeInMillis() <= System.currentTimeMillis()) {
            next.add(Calendar.DAY_OF_YEAR, 1);
            next.set(Calendar.HOUR_OF_DAY, settings.getInt("hour", 19));
        }
        alarms.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, next.getTimeInMillis(), operation);
    }

    static void restoreIfMissing(Context context) {
        if (settings(context).getBoolean("enabled", false)
                && alarmIntent(context, PendingIntent.FLAG_NO_CREATE) == null) {
            schedule(context);
        }
    }

    private static PendingIntent alarmIntent(Context context, int flag) {
        return PendingIntent.getBroadcast(context, REQUEST_CODE,
                new Intent(context, FeedingReminderReceiver.class).setAction(ACTION),
                flag | PendingIntent.FLAG_IMMUTABLE);
    }

    static void ensureChannel(Context context) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            NotificationManager manager = context.getSystemService(NotificationManager.class);
            manager.createNotificationChannel(new NotificationChannel(CHANNEL,
                    context.getString(R.string.reminders), NotificationManager.IMPORTANCE_DEFAULT));
        }
    }

    static boolean canNotify(Context context) {
        NotificationManager manager = context.getSystemService(NotificationManager.class);
        if (!manager.areNotificationsEnabled()) {
            return false;
        }
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            NotificationChannel channel = manager.getNotificationChannel(CHANNEL);
            return channel == null || channel.getImportance() != NotificationManager.IMPORTANCE_NONE;
        }
        return true;
    }

    static void notifyNow(Context context) {
        ensureChannel(context);
        if (!canNotify(context) || (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU
                && ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS)
                != PackageManager.PERMISSION_GRANTED)) {
            return;
        }

        Intent[] screens = {new Intent(context, MainActivity.class).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK),
                new Intent(context, DiaryActivity.class)};
        PendingIntent openDiary = PendingIntent.getActivities(context, REQUEST_CODE, screens,
                PendingIntent.FLAG_UPDATE_CURRENT | PendingIntent.FLAG_IMMUTABLE);
        context.getSystemService(NotificationManager.class).notify(REQUEST_CODE,
                new NotificationCompat.Builder(context, CHANNEL)
                        .setSmallIcon(R.drawable.ic_reminder_status)
                        .setContentTitle(context.getString(R.string.reminder_title))
                        .setContentText(context.getString(R.string.reminder_body))
                        .setContentIntent(openDiary)
                        .setAutoCancel(true)
                        .build());
    }
}
