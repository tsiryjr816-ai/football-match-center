package mg.outil.boutonretour;

import android.app.Activity;
import android.app.AlertDialog;
import android.content.Intent;
import android.content.SharedPreferences;
import android.content.pm.PackageManager;
import android.content.pm.ResolveInfo;
import android.os.Bundle;
import android.provider.Settings;
import android.widget.Button;
import android.widget.LinearLayout;
import android.widget.TextView;
import android.widget.Toast;

import java.util.Collections;
import java.util.List;

public class MainActivity extends Activity {

    private TextView status;

    @Override
    protected void onCreate(Bundle state) {
        super.onCreate(state);
        LinearLayout layout = new LinearLayout(this);
        layout.setOrientation(LinearLayout.VERTICAL);
        int pad = (int) (24 * getResources().getDisplayMetrics().density);
        layout.setPadding(pad, pad, pad, pad);

        status = new TextView(this);
        status.setTextSize(17);
        status.setPadding(0, 0, 0, pad);
        layout.addView(status);

        add(layout, "1. Choisir une application", this::chooseApp);
        add(layout, "2. Activer l'accessibilité", () ->
                startActivity(new Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS)));
        add(layout, "3. START", this::start);
        add(layout, "STOP", this::stop);
        setContentView(layout);
    }

    @Override
    protected void onResume() {
        super.onResume();
        updateStatus();
    }

    private void add(LinearLayout layout, String text, Runnable action) {
        Button b = new Button(this);
        b.setText(text);
        b.setOnClickListener(v -> action.run());
        layout.addView(b);
    }

    private SharedPreferences prefs() {
        return getSharedPreferences("config", MODE_PRIVATE);
    }

    private void updateStatus() {
        status.setText("Application : " + prefs().getString("name", "aucune")
                + "\nAccessibilité : " + (BackService.instance != null ? "activée" : "désactivée")
                + "\nBouton : " + (prefs().getBoolean("running", false) ? "démarré" : "arrêté"));
    }

    private void chooseApp() {
        PackageManager pm = getPackageManager();
        Intent main = new Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_LAUNCHER);
        List<ResolveInfo> apps = pm.queryIntentActivities(main, 0);
        Collections.sort(apps, new ResolveInfo.DisplayNameComparator(pm));
        String[] names = new String[apps.size()];
        for (int i = 0; i < names.length; i++) names[i] = apps.get(i).loadLabel(pm).toString();

        new AlertDialog.Builder(this)
                .setTitle("Choisir une application")
                .setItems(names, (dialog, i) -> {
                    prefs().edit()
                            .putString("target", apps.get(i).activityInfo.packageName)
                            .putString("name", names[i])
                            .apply();
                    updateStatus();
                })
                .show();
    }

    private void start() {
        String target = prefs().getString("target", null);
        if (target == null) {
            toast("Choisissez d'abord une application");
            return;
        }
        if (BackService.instance == null) {
            toast("Activez d'abord l'accessibilité");
            return;
        }
        Intent launch = getPackageManager().getLaunchIntentForPackage(target);
        if (launch == null) {
            toast("Impossible d'ouvrir cette application");
            return;
        }
        prefs().edit().putBoolean("running", true).apply();
        updateStatus();
        startActivity(launch);
    }

    private void stop() {
        prefs().edit().putBoolean("running", false).apply();
        if (BackService.instance != null) BackService.instance.refresh();
        updateStatus();
    }

    private void toast(String text) {
        Toast.makeText(this, text, Toast.LENGTH_LONG).show();
    }
}
