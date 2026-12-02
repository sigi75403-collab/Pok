package app.trinkalarm;

import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;

public class AlarmReceiver extends BroadcastReceiver {
    @Override
    public void onReceive(Context ctx, Intent intent) {
        String action = intent.getAction();
        if (Schedule.ACTION_DISMISS.equals(action)) {
            Notifier.dismiss(ctx);
            ctx.sendBroadcast(new Intent(AlarmActivity.ACTION_CLOSE).setPackage(ctx.getPackageName()));
            return;
        }
        if (Schedule.ACTION_ALARM.equals(action)) {
            Notifier.show(ctx);
            Schedule.update(ctx); // gleich den nächsten Termin planen
        } else if (Schedule.ACTION_TEST.equals(action)) {
            Notifier.show(ctx);
        }
    }
}
