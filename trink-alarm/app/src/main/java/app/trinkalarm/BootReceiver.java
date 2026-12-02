package app.trinkalarm;

import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;

/** Nach Neustart, Update oder Zeit-/Zeitzonenwechsel neu planen. */
public class BootReceiver extends BroadcastReceiver {
    @Override
    public void onReceive(Context ctx, Intent intent) {
        Schedule.update(ctx);
    }
}
