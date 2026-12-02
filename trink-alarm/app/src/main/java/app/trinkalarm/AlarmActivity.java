package app.trinkalarm;

import android.animation.ArgbEvaluator;
import android.animation.ValueAnimator;
import android.app.Activity;
import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;
import android.content.IntentFilter;
import android.graphics.Color;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.os.Build;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.util.TypedValue;
import android.view.Gravity;
import android.view.WindowManager;
import android.widget.Button;
import android.widget.LinearLayout;
import android.widget.TextView;

/** Vollbild-Alarm: blinkender Bildschirm mit der Nachricht. */
public class AlarmActivity extends Activity {
    static final String ACTION_CLOSE = "app.trinkalarm.CLOSE";

    private ValueAnimator flash;
    private final Handler handler = new Handler(Looper.getMainLooper());
    private final BroadcastReceiver closeReceiver = new BroadcastReceiver() {
        @Override
        public void onReceive(Context c, Intent i) {
            finish();
        }
    };

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setShowWhenLocked(true);
        setTurnScreenOn(true);
        getWindow().addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON);

        LinearLayout root = new LinearLayout(this);
        root.setOrientation(LinearLayout.VERTICAL);
        root.setGravity(Gravity.CENTER);
        int pad = dp(32);
        root.setPadding(pad, pad, pad, pad);

        TextView drop = new TextView(this);
        drop.setText("💧");
        drop.setTextSize(TypedValue.COMPLEX_UNIT_SP, 96);
        drop.setGravity(Gravity.CENTER);
        root.addView(drop);

        TextView msg = new TextView(this);
        msg.setText(Notifier.MESSAGE);
        msg.setTextColor(Color.WHITE);
        msg.setTextSize(TypedValue.COMPLEX_UNIT_SP, 44);
        msg.setTypeface(Typeface.DEFAULT_BOLD);
        msg.setGravity(Gravity.CENTER);
        msg.setShadowLayer(12, 0, 4, 0x66000000);
        LinearLayout.LayoutParams mlp = new LinearLayout.LayoutParams(-1, -2);
        mlp.topMargin = dp(24);
        mlp.bottomMargin = dp(56);
        root.addView(msg, mlp);

        Button done = new Button(this);
        done.setText("¡Hecho! 💧");
        done.setAllCaps(false);
        done.setTextSize(TypedValue.COMPLEX_UNIT_SP, 26);
        done.setTextColor(0xFF01579B);
        GradientDrawable bg = new GradientDrawable();
        bg.setColor(Color.WHITE);
        bg.setCornerRadius(dp(40));
        done.setBackground(bg);
        done.setPadding(dp(40), dp(18), dp(40), dp(18));
        done.setOnClickListener(v -> {
            Notifier.dismiss(this);
            finish();
        });
        root.addView(done, new LinearLayout.LayoutParams(-2, -2));

        setContentView(root);

        // Bildschirm "aufleuchten" lassen: zwischen Blau und Türkis pulsieren
        flash = ValueAnimator.ofObject(new ArgbEvaluator(), 0xFF01579B, 0xFF00E5FF);
        flash.setDuration(700);
        flash.setRepeatCount(ValueAnimator.INFINITE);
        flash.setRepeatMode(ValueAnimator.REVERSE);
        flash.addUpdateListener(a -> root.setBackgroundColor((int) a.getAnimatedValue()));
        flash.start();

        IntentFilter f = new IntentFilter(ACTION_CLOSE);
        if (Build.VERSION.SDK_INT >= 33) {
            registerReceiver(closeReceiver, f, Context.RECEIVER_NOT_EXPORTED);
        } else {
            registerReceiver(closeReceiver, f);
        }
        handler.postDelayed(this::finish, 10 * 60 * 1000L); // nach 10 Min. von selbst schließen
    }

    @Override
    protected void onDestroy() {
        if (flash != null) flash.cancel();
        handler.removeCallbacksAndMessages(null);
        unregisterReceiver(closeReceiver);
        super.onDestroy();
    }

    private int dp(int v) {
        return Math.round(v * getResources().getDisplayMetrics().density);
    }
}
