package mg.outil.boutonretour;

import android.accessibilityservice.AccessibilityService;
import android.content.SharedPreferences;
import android.graphics.Color;
import android.graphics.PixelFormat;
import android.graphics.drawable.GradientDrawable;
import android.util.DisplayMetrics;
import android.view.Gravity;
import android.view.MotionEvent;
import android.view.View;
import android.view.ViewConfiguration;
import android.view.WindowManager;
import android.view.accessibility.AccessibilityEvent;
import android.view.accessibility.AccessibilityNodeInfo;
import android.view.accessibility.AccessibilityWindowInfo;
import android.widget.TextView;

public class BackService extends AccessibilityService {

    static BackService instance;

    private WindowManager wm;
    private TextView button;
    private WindowManager.LayoutParams params;

    @Override
    protected void onServiceConnected() {
        instance = this;
        wm = (WindowManager) getSystemService(WINDOW_SERVICE);
        refresh();
    }

    @Override
    public void onAccessibilityEvent(AccessibilityEvent event) {
        refresh();
    }

    @Override
    public void onInterrupt() { }

    @Override
    public void onDestroy() {
        hide();
        instance = null;
        super.onDestroy();
    }

    private SharedPreferences prefs() {
        return getSharedPreferences("config", MODE_PRIVATE);
    }

    /** Affiche le bouton seulement si l'application choisie est devant. */
    void refresh() {
        if (!prefs().getBoolean("running", false)) {
            hide();
            return;
        }
        String current = foregroundPackage();
        if (current == null) return; // inconnu : on ne change rien
        if (current.equals(prefs().getString("target", ""))) show();
        else hide();
    }

    private String foregroundPackage() {
        // Les fenêtres sont triées de la plus haute à la plus basse.
        // Le clavier et la barre système sont ignorés.
        for (AccessibilityWindowInfo w : getWindows()) {
            if (w.getType() != AccessibilityWindowInfo.TYPE_APPLICATION) continue;
            AccessibilityNodeInfo root = w.getRoot();
            if (root == null || root.getPackageName() == null) return null;
            return root.getPackageName().toString();
        }
        return null;
    }

    private void show() {
        if (button != null) return;
        float density = getResources().getDisplayMetrics().density;
        int size = (int) (56 * density);

        button = new TextView(this);
        button.setText("\u25C0");
        button.setTextColor(Color.WHITE);
        button.setTextSize(20);
        button.setGravity(Gravity.CENTER);
        button.setContentDescription("Retour");
        GradientDrawable circle = new GradientDrawable();
        circle.setShape(GradientDrawable.OVAL);
        circle.setColor(0xCC222222);
        circle.setStroke((int) (2 * density), Color.WHITE);
        button.setBackground(circle);

        params = new WindowManager.LayoutParams(
                size, size,
                WindowManager.LayoutParams.TYPE_ACCESSIBILITY_OVERLAY,
                WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE,
                PixelFormat.TRANSLUCENT);
        params.gravity = Gravity.TOP | Gravity.START;
        params.x = prefs().getInt("x", 0);
        params.y = prefs().getInt("y", (int) (300 * density));
        clamp(size);

        button.setOnTouchListener(new View.OnTouchListener() {
            int startX, startY;
            float downX, downY;
            boolean moved;

            @Override
            public boolean onTouch(View v, MotionEvent e) {
                switch (e.getActionMasked()) {
                    case MotionEvent.ACTION_DOWN:
                        startX = params.x;
                        startY = params.y;
                        downX = e.getRawX();
                        downY = e.getRawY();
                        moved = false;
                        return true;
                    case MotionEvent.ACTION_MOVE: {
                        float dx = e.getRawX() - downX;
                        float dy = e.getRawY() - downY;
                        int slop = ViewConfiguration.get(BackService.this).getScaledTouchSlop();
                        if (Math.abs(dx) > slop || Math.abs(dy) > slop) moved = true;
                        if (moved) {
                            params.x = startX + (int) dx;
                            params.y = startY + (int) dy;
                            clamp(size);
                            wm.updateViewLayout(v, params);
                        }
                        return true;
                    }
                    case MotionEvent.ACTION_UP:
                        if (moved) {
                            prefs().edit().putInt("x", params.x).putInt("y", params.y).apply();
                        } else {
                            performGlobalAction(GLOBAL_ACTION_BACK);
                        }
                        return true;
                    default:
                        return false;
                }
            }
        });
        wm.addView(button, params);
    }

    private void clamp(int size) {
        DisplayMetrics m = getResources().getDisplayMetrics();
        params.x = Math.max(0, Math.min(params.x, m.widthPixels - size));
        params.y = Math.max(0, Math.min(params.y, m.heightPixels - size));
    }

    private void hide() {
        if (button != null) {
            wm.removeView(button);
            button = null;
        }
    }
}
