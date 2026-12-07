package com.example.petportion;

import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;

public class FeedingReminderReceiver extends BroadcastReceiver {
    @Override public void onReceive(Context context, Intent intent) {
        if (FeedingReminder.ACTION.equals(intent.getAction())
                && FeedingReminder.settings(context).getBoolean("enabled", false)) {
            FeedingReminder.notifyNow(context);
        }
        FeedingReminder.schedule(context);
    }
}
