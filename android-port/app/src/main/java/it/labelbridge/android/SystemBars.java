package it.labelbridge.android;

import android.app.Activity;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.Paint;
import android.os.Build;
import android.view.View;
import android.view.Window;
import android.view.WindowManager;
import android.widget.FrameLayout;
import androidx.core.graphics.Insets;
import androidx.core.view.ViewCompat;
import androidx.core.view.WindowCompat;
import androidx.core.view.WindowInsetsCompat;
import androidx.core.view.WindowInsetsControllerCompat;

/** Explicit protection behind system navigation, including enforced edge-to-edge. */
final class SystemBars {
    static final int NAVIGATION = Color.rgb(19, 47, 59);
    static final int BACKGROUND = Color.rgb(242, 246, 248);
    private SystemBars() { }
    static void setContent(Activity activity, View content) {
        Window window = activity.getWindow();
        WindowCompat.setDecorFitsSystemWindows(window, false);
        window.setStatusBarColor(BACKGROUND);
        window.setNavigationBarColor(NAVIGATION);
        if (Build.VERSION.SDK_INT >= 28) window.setNavigationBarDividerColor(NAVIGATION);
        if (Build.VERSION.SDK_INT >= 29) window.setNavigationBarContrastEnforced(false);
        WindowInsetsControllerCompat controller = WindowCompat.getInsetsController(window, window.getDecorView());
        controller.setAppearanceLightStatusBars(true);
        controller.setAppearanceLightNavigationBars(false);
        window.setSoftInputMode(WindowManager.LayoutParams.SOFT_INPUT_ADJUST_RESIZE);
        NavigationBackground root = new NavigationBackground(activity);
        root.setId(R.id.system_bars_root);
        root.addView(content, new FrameLayout.LayoutParams(-1, -1));
        ViewCompat.setOnApplyWindowInsetsListener(root, (view, insets) -> {
            Insets space = insets.getInsets(WindowInsetsCompat.Type.systemBars()
                    | WindowInsetsCompat.Type.displayCutout() | WindowInsetsCompat.Type.ime());
            FrameLayout.LayoutParams params = (FrameLayout.LayoutParams) content.getLayoutParams();
            params.setMargins(space.left, space.top, space.right, space.bottom);
            content.setLayoutParams(params);
            root.navigation = insets.getInsets(WindowInsetsCompat.Type.navigationBars());
            root.invalidate();
            return insets;
        });
        activity.setContentView(root);
        ViewCompat.requestApplyInsets(root);
    }
    private static final class NavigationBackground extends FrameLayout {
        private Insets navigation = Insets.NONE;
        private final Paint paint = new Paint();
        NavigationBackground(Activity activity) {
            super(activity); setBackgroundColor(BACKGROUND); setWillNotDraw(false); paint.setColor(NAVIGATION);
        }
        @Override protected void onDraw(Canvas canvas) {
            super.onDraw(canvas);
            if (navigation.bottom > 0) canvas.drawRect(0, getHeight() - navigation.bottom, getWidth(), getHeight(), paint);
            if (navigation.left > 0) canvas.drawRect(0, 0, navigation.left, getHeight(), paint);
            if (navigation.right > 0) canvas.drawRect(getWidth() - navigation.right, 0, getWidth(), getHeight(), paint);
        }
    }
}
