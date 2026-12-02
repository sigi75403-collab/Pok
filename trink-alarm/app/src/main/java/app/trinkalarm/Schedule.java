package app.trinkalarm;

import android.app.AlarmManager;
import android.app.PendingIntent;
import android.content.Context;
import android.content.Intent;
import android.content.SharedPreferences;
import android.os.Build;

import java.util.Calendar;

/** Plant die Alarme: täglich 8, 10, 12, 14, 16, 18 und 20 Uhr Ortszeit. */
final class Schedule {
    static final int FIRST_HOUR = 8;
    static final int LAST_HOUR = 20;
    static final int STEP_HOURS = 2;

    static final String ACTION_ALARM = "app.trinkalarm.ALARM";
    static final String ACTION_TEST = "app.trinkalarm.TEST";
    static final String ACTION_DISMISS = "app.trinkalarm.DISMISS";

    private static final String PREFS = "trinkalarm";
    private static final String KEY_ENABLED = "enabled";
    private static final String KEY_NEXT = "next";

    private Schedule() {}

    /** Nächster Alarmzeitpunkt strikt nach {@code now} in der aktuellen Zeitzone. */
    static long nextTrigger(long now) {
        Calendar base = Calendar.getInstance();
        base.setTimeInMillis(now);
        base.set(Calendar.MINUTE, 0);
        base.set(Calendar.SECOND, 0);
        base.set(Calendar.MILLISECOND, 0);
        for (int day = 0; day <= 1; day++) {
            for (int h = FIRST_HOUR; h <= LAST_HOUR; h += STEP_HOURS) {
                Calendar c = (Calendar) base.clone();
                c.add(Calendar.DAY_OF_YEAR, day);
                c.set(Calendar.HOUR_OF_DAY, h);
                if (c.getTimeInMillis() > now) return c.getTimeInMillis();
            }
        }
        throw new IllegalStateException("kein Alarm gefunden");
    }

    private static SharedPreferences prefs(Context ctx) {
        return ctx.getSharedPreferences(PREFS, Context.MODE_PRIVATE);
    }

    static boolean isEnabled(Context ctx) {
        return prefs(ctx).getBoolean(KEY_ENABLED, true);
    }

    static void setEnabled(Context ctx, boolean enabled) {
        prefs(ctx).edit().putBoolean(KEY_ENABLED, enabled).apply();
        update(ctx);
    }

    /** Geplanter nächster Alarm oder 0, wenn ausgeschaltet. */
    static long plannedNext(Context ctx) {
        return isEnabled(ctx) ? prefs(ctx).getLong(KEY_NEXT, 0) : 0;
    }

    static boolean canScheduleExact(Context ctx) {
        if (Build.VERSION.SDK_INT < 31) return true;
        return ctx.getSystemService(AlarmManager.class).canScheduleExactAlarms();
    }

    /** (Neu-)Planung des nächsten Alarms bzw. Abbruch, wenn ausgeschaltet. */
    static void update(Context ctx) {
        AlarmManager am = ctx.getSystemService(AlarmManager.class);
        PendingIntent op = broadcast(ctx, ACTION_ALARM, 1);
        if (!isEnabled(ctx)) {
            am.cancel(op);
            prefs(ctx).edit().remove(KEY_NEXT).apply();
            return;
        }
        long at = nextTrigger(System.currentTimeMillis());
        setAlarm(ctx, at, op);
        prefs(ctx).edit().putLong(KEY_NEXT, at).apply();
    }

    /** Test-Alarm in einigen Sekunden, ohne den Tagesplan zu verändern. */
    static void scheduleTest(Context ctx, int seconds) {
        setAlarm(ctx, System.currentTimeMillis() + seconds * 1000L, broadcast(ctx, ACTION_TEST, 2));
    }

    private static void setAlarm(Context ctx, long at, PendingIntent op) {
        AlarmManager am = ctx.getSystemService(AlarmManager.class);
        if (canScheduleExact(ctx)) {
            Intent show = new Intent(ctx, MainActivity.class);
            PendingIntent showPi = PendingIntent.getActivity(ctx, 0, show,
                    PendingIntent.FLAG_UPDATE_CURRENT | PendingIntent.FLAG_IMMUTABLE);
            am.setAlarmClock(new AlarmManager.AlarmClockInfo(at, showPi), op);
        } else {
            am.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, at, op);
        }
    }

    static PendingIntent broadcast(Context ctx, String action, int requestCode) {
        Intent i = new Intent(ctx, AlarmReceiver.class).setAction(action);
        return PendingIntent.getBroadcast(ctx, requestCode, i,
                PendingIntent.FLAG_UPDATE_CURRENT | PendingIntent.FLAG_IMMUTABLE);
    }
}
