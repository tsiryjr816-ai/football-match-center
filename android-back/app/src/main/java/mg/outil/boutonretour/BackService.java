package mg.outil.boutonretour;

import android.accessibilityservice.AccessibilityService;
import android.accessibilityservice.GestureDescription;
import android.app.KeyguardManager;
import android.graphics.Path;
import android.os.Handler;
import android.os.Looper;
import android.os.PowerManager;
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
    private static final long INTERVAL_MS = 5000;

    private TextView playButton;
    private TextView target;
    private WindowManager.LayoutParams targetParams;
    private boolean clicking;
    private final Handler handler = new Handler(Looper.getMainLooper());

    private final Runnable clickTask = new Runnable() {
        @Override
        public void run() {
            if (!clicking || target == null) return;
            PowerManager power = (PowerManager) getSystemService(POWER_SERVICE);
            KeyguardManager lock = (KeyguardManager) getSystemService(KEYGUARD_SERVICE);
            if (!power.isInteractive() || lock.isKeyguardLocked()) {
                setClicking(false); // écran éteint ou verrouillé
                return;
            }
            clickAtTarget();
            handler.postDelayed(this, INTERVAL_MS);
        }
    };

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
        float d = getResources().getDisplayMetrics().density;

        button = circle("\u25C0", "Retour", 0xCC222222, (int) (56 * d));
        params = place(button, (int) (56 * d), "x", "y", 0, (int) (300 * d),
                () -> performGlobalAction(GLOBAL_ACTION_BACK));

        playButton = circle("\u25B6", "Demarrer ou arreter le clic automatique", 0xCC1B7F3A, (int) (56 * d));
        place(playButton, (int) (56 * d), "px", "py", 0, (int) (370 * d),
                () -> setClicking(!clicking));

        target = circle("\u2295", "Position du clic automatique", 0x66D32F2F, (int) (48 * d));
        targetParams = place(target, (int) (48 * d), "tx", "ty", (int) (150 * d), (int) (300 * d),
                () -> { });
    }

    private TextView circle(String text, String label, int color, int size) {
        float d = getResources().getDisplayMetrics().density;
        TextView v = new TextView(this);
        v.setText(text);
        v.setTextColor(Color.WHITE);
        v.setTextSize(20);
        v.setGravity(Gravity.CENTER);
        v.setContentDescription(label);
        GradientDrawable shape = new GradientDrawable();
        shape.setShape(GradientDrawable.OVAL);
        shape.setColor(color);
        shape.setStroke((int) (2 * d), Color.WHITE);
        v.setBackground(shape);
        return v;
    }

    private WindowManager.LayoutParams place(View view, int size, String keyX, String keyY,
                                             int defaultX, int defaultY, Runnable onTap) {
        WindowManager.LayoutParams p = new WindowManager.LayoutParams(
                size, size,
                WindowManager.LayoutParams.TYPE_ACCESSIBILITY_OVERLAY,
                WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE,
                PixelFormat.TRANSLUCENT);
        p.gravity = Gravity.TOP | Gravity.START;
        p.x = prefs().getInt(keyX, defaultX);
        p.y = prefs().getInt(keyY, defaultY);
        clamp(p, size);

        view.setOnTouchListener(new View.OnTouchListener() {
            int startX, startY;
            float downX, downY;
            boolean moved;

            @Override
            public boolean onTouch(View v, MotionEvent e) {
                switch (e.getActionMasked()) {
                    case MotionEvent.ACTION_DOWN:
                        startX = p.x;
                        startY = p.y;
                        downX = e.getRawX();
                        downY = e.getRawY();
                        moved = false;
                        return true;
                    case MotionEvent.ACTION_MOVE: {
                        float dx = e.getRawX() - downX;
                        float dy = e.getRawY() - downY;
                        int slop = ViewConfiguration.get(BackService.this).getScaledTouchSlop();
                        if (Math.abs(dx) > slop || Math.abs(dy) > slop) moved = true;
                        if (moved && v.isAttachedToWindow()) {
                            p.x = startX + (int) dx;
                            p.y = startY + (int) dy;
                            clamp(p, size);
                            wm.updateViewLayout(v, p);
                        }
                        return true;
                    }
                    case MotionEvent.ACTION_UP:
                        if (moved) {
                            prefs().edit().putInt(keyX, p.x).putInt(keyY, p.y).apply();
                        } else {
                            onTap.run();
                        }
                        return true;
                    default:
                        return false;
                }
            }
        });
        wm.addView(view, p);
        return p;
    }

    private void clamp(WindowManager.LayoutParams p, int size) {
        DisplayMetrics m = getResources().getDisplayMetrics();
        p.x = Math.max(0, Math.min(p.x, m.widthPixels - size));
        p.y = Math.max(0, Math.min(p.y, m.heightPixels - size));
    }

    private void setClicking(boolean on) {
        clicking = on;
        handler.removeCallbacks(clickTask);
        if (target == null) return;
        // Pendant les clics, la cible laisse passer le toucher vers l'application.
        if (on) targetParams.flags |= WindowManager.LayoutParams.FLAG_NOT_TOUCHABLE;
        else targetParams.flags &= ~WindowManager.LayoutParams.FLAG_NOT_TOUCHABLE;
        wm.updateViewLayout(target, targetParams);
        playButton.setText(on ? "\u275A\u275A" : "\u25B6");
        if (on) handler.postDelayed(clickTask, INTERVAL_MS);
    }

    private void clickAtTarget() {
        int[] pos = new int[2];
        target.getLocationOnScreen(pos);
        Path path = new Path();
        path.moveTo(pos[0] + target.getWidth() / 2f, pos[1] + target.getHeight() / 2f);
        dispatchGesture(new GestureDescription.Builder()
                .addStroke(new GestureDescription.StrokeDescription(path, 0, 60))
                .build(), null, null);
    }

    private void hide() {
        clicking = false;
        handler.removeCallbacks(clickTask);
        if (button != null) {
            wm.removeView(button);
            wm.removeView(playButton);
            wm.removeView(target);
            button = null;
            playButton = null;
            target = null;
        }
    }
}
