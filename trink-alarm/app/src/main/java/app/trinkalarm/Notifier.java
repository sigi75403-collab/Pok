package app.trinkalarm;

import android.app.Notification;
import android.app.NotificationChannel;
import android.app.NotificationManager;
import android.app.PendingIntent;
import android.content.Context;
import android.content.Intent;
import android.graphics.Color;
import android.media.AudioAttributes;
import android.media.RingtoneManager;
import android.net.Uri;
import android.os.Build;

final class Notifier {
    static final String MESSAGE = "¡Carmen, es hora de beber!";
    private static final String CHANNEL = "trink_alarm";
    private static final int NOTIFICATION_ID = 42;

    private Notifier() {}

    static void ensureChannel(Context ctx) {
        NotificationManager nm = ctx.getSystemService(NotificationManager.class);
        if (nm.getNotificationChannel(CHANNEL) != null) return;
        NotificationChannel ch = new NotificationChannel(CHANNEL, "Trink-Alarm",
                NotificationManager.IMPORTANCE_HIGH);
        ch.setDescription("Erinnert alle 2 Stunden ans Trinken");
        Uri sound = RingtoneManager.getDefaultUri(RingtoneManager.TYPE_ALARM);
        if (sound == null) sound = RingtoneManager.getDefaultUri(RingtoneManager.TYPE_NOTIFICATION);
        ch.setSound(sound, new AudioAttributes.Builder()
                .setUsage(AudioAttributes.USAGE_ALARM)
                .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION)
                .build());
        ch.enableVibration(true);
        ch.setVibrationPattern(new long[]{0, 600, 400, 600, 400, 600});
        ch.enableLights(true);
        ch.setLightColor(Color.CYAN);
        ch.setLockscreenVisibility(Notification.VISIBILITY_PUBLIC);
        nm.createNotificationChannel(ch);
    }

    static boolean canUseFullScreen(Context ctx) {
        if (Build.VERSION.SDK_INT < 34) return true;
        return ctx.getSystemService(NotificationManager.class).canUseFullScreenIntent();
    }

    static void show(Context ctx) {
        ensureChannel(ctx);
        Intent open = new Intent(ctx, AlarmActivity.class)
                .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_NO_USER_ACTION);
        PendingIntent openPi = PendingIntent.getActivity(ctx, 0, open,
                PendingIntent.FLAG_UPDATE_CURRENT | PendingIntent.FLAG_IMMUTABLE);
        PendingIntent dismissPi = Schedule.broadcast(ctx, Schedule.ACTION_DISMISS, 3);

        Notification n = new Notification.Builder(ctx, CHANNEL)
                .setSmallIcon(R.drawable.ic_drop)
                .setColor(0xFF0288D1)
                .setContentTitle(MESSAGE)
                .setContentText("💧 Zeit für ein Glas Wasser")
                .setCategory(Notification.CATEGORY_ALARM)
                .setVisibility(Notification.VISIBILITY_PUBLIC)
                .setContentIntent(openPi)
                .setFullScreenIntent(openPi, true)
                .addAction(new Notification.Action.Builder(null, "¡Hecho! 💧", dismissPi).build())
                .setAutoCancel(true)
                .setTimeoutAfter(10 * 60 * 1000L)
                .build();
        n.flags |= Notification.FLAG_INSISTENT; // Ton wiederholt sich, bis bestätigt
        ctx.getSystemService(NotificationManager.class).notify(NOTIFICATION_ID, n);
    }

    static void dismiss(Context ctx) {
        ctx.getSystemService(NotificationManager.class).cancel(NOTIFICATION_ID);
    }
}
