package com.feenhaqqi.app;

import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;
import android.app.Notification;
import android.app.NotificationManager;
import android.app.PendingIntent;
import android.os.Build;

public class ReminderReceiver extends BroadcastReceiver {

    @Override
    public void onReceive(Context context, Intent intent) {
        String name = intent.getStringExtra("name");
        int days = intent.getIntExtra("days", 0);
        String id = intent.getStringExtra("id");

        NotificationHelper.createChannel(context);

        showNotification(context,
            "تذكير بضمان منتجك",
            "ضمان " + (name == null ? "منتجك" : name)
            + " ينتهي خلال " + days + " أيام",
            ((id == null ? "item" : id) + days).hashCode());
    }

    public static void showTestNotification(Context context) {
        NotificationHelper.createChannel(context);
        showNotification(context,
            "اختبار التنبيهات",
            "ممتاز! إشعارات تطبيق فين حقي تعمل بنجاح.",
            999999);
    }

    private static void showNotification(
        Context context, String title, String message, int id) {

        Intent launch = context.getPackageManager()
            .getLaunchIntentForPackage(context.getPackageName());

        PendingIntent content = launch == null ? null :
            PendingIntent.getActivity(context, 0, launch,
                PendingIntent.FLAG_UPDATE_CURRENT |
                (Build.VERSION.SDK_INT >= 23 ?
                PendingIntent.FLAG_IMMUTABLE : 0));

        Notification.Builder builder =
            Build.VERSION.SDK_INT >= 26 ?
            new Notification.Builder(context, NotificationHelper.CHANNEL_ID) :
            new Notification.Builder(context);

        builder.setSmallIcon(android.R.drawable.ic_dialog_info)
            .setContentTitle(title)
            .setContentText(message)
            .setStyle(new Notification.BigTextStyle().bigText(message))
            .setAutoCancel(true);

        if (content != null) builder.setContentIntent(content);

        NotificationManager nm =
            (NotificationManager) context.getSystemService(
                Context.NOTIFICATION_SERVICE);

        if (nm != null) nm.notify(id, builder.build());
    }
}
