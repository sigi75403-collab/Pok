package app.trinkalarm;

import android.Manifest;
import android.app.Activity;
import android.content.Intent;
import android.content.pm.PackageManager;
import android.graphics.Color;
import android.graphics.Typeface;
import android.net.Uri;
import android.os.Build;
import android.os.Bundle;
import android.provider.Settings;
import android.util.TypedValue;
import android.widget.Button;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.Switch;
import android.widget.TextView;
import android.widget.Toast;

import java.text.SimpleDateFormat;
import java.util.Calendar;
import java.util.Date;
import java.util.Locale;

public class MainActivity extends Activity {
    private TextView status;
    private Switch toggle;
    private LinearLayout warnings;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        Notifier.ensureChannel(this);

        LinearLayout col = new LinearLayout(this);
        col.setOrientation(LinearLayout.VERTICAL);
        int pad = dp(24);
        col.setPadding(pad, dp(48), pad, pad);

        TextView title = text("💧 Trink-Alarm", 30);
        title.setTypeface(Typeface.DEFAULT_BOLD);
        title.setTextColor(0xFF01579B);
        col.addView(title);

        col.addView(spaced(text("Täglich um 8, 10, 12, 14, 16, 18 und 20 Uhr (Ortszeit) "
                + "leuchtet der Bildschirm auf:\n„" + Notifier.MESSAGE + "“", 17), 12));

        toggle = new Switch(this);
        toggle.setText("Alarm aktiv");
        toggle.setTextSize(TypedValue.COMPLEX_UNIT_SP, 20);
        toggle.setOnCheckedChangeListener((b, on) -> {
            if (on != Schedule.isEnabled(this)) {
                Schedule.setEnabled(this, on);
                refresh();
            }
        });
        col.addView(spaced(toggle, 28));

        status = text("", 18);
        col.addView(spaced(status, 12));

        warnings = new LinearLayout(this);
        warnings.setOrientation(LinearLayout.VERTICAL);
        col.addView(spaced(warnings, 16));

        Button test = button("Test-Alarm in 10 Sekunden");
        test.setOnClickListener(v -> {
            Schedule.scheduleTest(this, 10);
            Toast.makeText(this, "Jetzt Bildschirm sperren – in 10 Sekunden klingelt es.",
                    Toast.LENGTH_LONG).show();
        });
        col.addView(spaced(test, 24));

        ScrollView sv = new ScrollView(this);
        sv.setBackgroundColor(0xFFE1F5FE);
        sv.addView(col);
        setContentView(sv);

        if (Build.VERSION.SDK_INT >= 33
                && checkSelfPermission(Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED) {
            requestPermissions(new String[]{Manifest.permission.POST_NOTIFICATIONS}, 1);
        }
    }

    @Override
    protected void onResume() {
        super.onResume();
        Schedule.update(this); // stellt sicher, dass der nächste Alarm geplant ist
        refresh();
    }

    @Override
    public void onRequestPermissionsResult(int code, String[] perms, int[] results) {
        refresh();
    }

    private void refresh() {
        boolean on = Schedule.isEnabled(this);
        toggle.setChecked(on);
        long next = Schedule.plannedNext(this);
        if (!on || next == 0) {
            status.setText("Alarm ist ausgeschaltet.");
        } else {
            status.setText("Nächster Alarm: " + describe(next));
        }

        warnings.removeAllViews();
        if (Build.VERSION.SDK_INT >= 33
                && checkSelfPermission(Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED) {
            addWarning("⚠️ Benachrichtigungen sind nicht erlaubt – ohne sie gibt es keinen Alarm.",
                    "Benachrichtigungen erlauben", appSettings(Settings.ACTION_APP_NOTIFICATION_SETTINGS));
        }
        if (!Notifier.canUseFullScreen(this)) {
            addWarning("⚠️ Vollbild-Anzeige ist nicht erlaubt – der Bildschirm kann sonst nicht aufleuchten.",
                    "Vollbild erlauben", appSettings("android.settings.MANAGE_APP_USE_FULL_SCREEN_INTENT"));
        }
        if (!Schedule.canScheduleExact(this)) {
            addWarning("⚠️ Exakte Alarme sind nicht erlaubt – der Alarm kann sich verspäten.",
                    "Alarme erlauben", appSettings(Settings.ACTION_REQUEST_SCHEDULE_EXACT_ALARM));
        }
    }

    private Intent appSettings(String action) {
        Intent i = new Intent(action);
        if (Settings.ACTION_APP_NOTIFICATION_SETTINGS.equals(action)) {
            i.putExtra(Settings.EXTRA_APP_PACKAGE, getPackageName());
        } else {
            i.setData(Uri.parse("package:" + getPackageName()));
        }
        return i;
    }

    private void addWarning(String msg, String label, Intent intent) {
        TextView t = text(msg, 16);
        t.setTextColor(0xFFB71C1C);
        warnings.addView(spaced(t, 12));
        Button b = button(label);
        b.setOnClickListener(v -> {
            try {
                startActivity(intent);
            } catch (Exception e) {
                startActivity(new Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS,
                        Uri.parse("package:" + getPackageName())));
            }
        });
        warnings.addView(b);
    }

    private String describe(long at) {
        Calendar now = Calendar.getInstance();
        Calendar c = Calendar.getInstance();
        c.setTimeInMillis(at);
        String time = new SimpleDateFormat("HH:mm", Locale.getDefault()).format(new Date(at));
        if (c.get(Calendar.DAY_OF_YEAR) == now.get(Calendar.DAY_OF_YEAR)
                && c.get(Calendar.YEAR) == now.get(Calendar.YEAR)) {
            return "heute, " + time + " Uhr";
        }
        return new SimpleDateFormat("EEEE", Locale.getDefault()).format(new Date(at)) + ", " + time + " Uhr";
    }

    private TextView text(String s, int sp) {
        TextView t = new TextView(this);
        t.setText(s);
        t.setTextSize(TypedValue.COMPLEX_UNIT_SP, sp);
        t.setTextColor(Color.rgb(33, 33, 33));
        return t;
    }

    private Button button(String label) {
        Button b = new Button(this);
        b.setText(label);
        b.setAllCaps(false);
        return b;
    }

    private <T extends android.view.View> T spaced(T v, int topDp) {
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(-1, -2);
        lp.topMargin = dp(topDp);
        v.setLayoutParams(lp);
        return v;
    }

    private int dp(int v) {
        return Math.round(v * getResources().getDisplayMetrics().density);
    }
}
