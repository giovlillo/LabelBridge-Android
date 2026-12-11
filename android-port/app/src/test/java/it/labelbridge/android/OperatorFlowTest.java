package it.labelbridge.android;

import android.app.Activity;
import android.content.Intent;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.view.View;
import android.widget.*;
import androidx.core.graphics.Insets;
import androidx.core.view.ViewCompat;
import androidx.core.view.WindowInsetsCompat;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.*;
import org.robolectric.annotation.*;
import java.util.*;
import local.wlcs.BridgeConfig;
import static org.junit.Assert.*;

@RunWith(RobolectricTestRunner.class)
@Config(sdk = 28)
@LooperMode(LooperMode.Mode.PAUSED)
public class OperatorFlowTest {
    private List<View> flatten(View root) {
        List<View> views = new ArrayList<>(); views.add(root);
        if (root instanceof android.view.ViewGroup) {
            android.view.ViewGroup group = (android.view.ViewGroup) root;
            for (int i=0;i<group.getChildCount();i++) views.addAll(flatten(group.getChildAt(i)));
        }
        return views;
    }
    private Button button(Activity activity, String label) {
        for (View view : flatten(activity.findViewById(android.R.id.content)))
            if (view instanceof Button && label.contentEquals(((Button)view).getText())) return (Button)view;
        throw new AssertionError("Missing button: " + label);
    }
    @Test public void operatorActionsPrecedeSettingsAndUseSavedConfiguration() {
        SettingsStore settings = new SettingsStore(RuntimeEnvironment.getApplication());
        settings.save(new BridgeConfig("192.0.2.5", "Zebra reparto",9100,1412,1443));
        org.robolectric.android.controller.ActivityController<MainActivity> controller = Robolectric.buildActivity(MainActivity.class).setup();
        MainActivity activity = controller.get(); List<View> views = flatten(activity.findViewById(android.R.id.content));
        for (View view : views) if (view instanceof TextView)
            assertFalse("Manufacturer must not be hardcoded in the UI", ((TextView)view).getText().toString().contains("UTAX"));
        assertNotNull(button(activity,"Aggiorna stampanti di rete"));
        EditText first = null; for (View view : views) if (view instanceof EditText) { first=(EditText)view; break; }
        assertNotNull(first); assertFalse(first.isShown()); assertFalse(first.hasFocus());
        assertTrue(views.indexOf(button(activity,"Apri GLS nell’app")) < views.indexOf(first));
        assertTrue(views.indexOf(button(activity,"Apri GLS nel browser esterno")) < views.indexOf(first));
        button(activity,"Mostra impostazioni").performClick(); assertTrue(first.isShown());
        first.setText("invalid address accidentally typed");
        button(activity,"Apri GLS nell’app").performClick();
        assertEquals("192.0.2.5", settings.get().host);
        Intent opened = Shadows.shadowOf(activity).getNextStartedActivity();
        assertEquals(BrowserActivity.class.getName(), opened.getComponent().getClassName());
        controller.pause().stop().destroy();
    }
    @Test public void newInstallCannotOpenGlsUntilConfigurationIsSaved() {
        RuntimeEnvironment.getApplication().getSharedPreferences("printer",0).edit().clear().commit();
        org.robolectric.android.controller.ActivityController<MainActivity> controller = Robolectric.buildActivity(MainActivity.class).setup();
        MainActivity activity = controller.get();
        button(activity,"Apri GLS nell’app").performClick();
        assertNull(Shadows.shadowOf(activity).getNextStartedActivity());
        assertNotNull(button(activity,"Nascondi impostazioni"));
        controller.pause().stop().destroy();
    }
    private void verifyNavigationProtection() {
        // The synthetic insets describe this test window, not Robolectric's
        // attached decor window (whose stable navigation inset is zero on P).
        org.robolectric.android.controller.ActivityController<Activity> controller = Robolectric.buildActivity(Activity.class).create();
        Activity activity = controller.get(); View content = new View(activity);
        SystemBars.setContent(activity, content);
        View root = activity.findViewById(R.id.system_bars_root);
        WindowInsetsCompat insets = new WindowInsetsCompat.Builder()
                .setStableInsets(Insets.of(0,24,0,72))
                .setInsets(WindowInsetsCompat.Type.statusBars(), Insets.of(0,24,0,0))
                .setInsets(WindowInsetsCompat.Type.navigationBars(), Insets.of(0,0,0,72)).build();
        ViewCompat.dispatchApplyWindowInsets(root, insets);
        FrameLayout.LayoutParams params = (FrameLayout.LayoutParams)content.getLayoutParams();
        assertEquals(24, params.topMargin); assertEquals(72, params.bottomMargin);
        root.measure(View.MeasureSpec.makeMeasureSpec(1080, View.MeasureSpec.EXACTLY), View.MeasureSpec.makeMeasureSpec(1600, View.MeasureSpec.EXACTLY));
        root.layout(0,0,1080,1600);
        final boolean[] darkBottom = {false};
        final List<String> rectangles = new ArrayList<>();
        Canvas recording = new Canvas() {
            @Override public void drawRect(float left,float top,float right,float bottom,Paint paint) {
                rectangles.add(left + "," + top + "," + right + "," + bottom + ":" + paint.getColor());
                if (top==1528 && bottom==1600 && paint.getColor()==SystemBars.NAVIGATION) darkBottom[0]=true;
            }
        };
        root.draw(recording);
        assertTrue("Dark protection absent: size=" + root.getWidth() + "x" + root.getHeight()
                + ", navigation=" + org.robolectric.util.ReflectionHelpers.getField(root,"navigation") + ", rectangles=" + rectangles,darkBottom[0]);
        assertEquals(0, activity.getWindow().getDecorView().getSystemUiVisibility() & View.SYSTEM_UI_FLAG_LIGHT_NAVIGATION_BAR);
        controller.destroy();
    }
    @Test @GraphicsMode(GraphicsMode.Mode.NATIVE)
    public void navigationButtonsHaveDarkProtectionAndLightIconsOnAndroid9() { verifyNavigationProtection(); }
    @Test @Config(sdk = 35) @GraphicsMode(GraphicsMode.Mode.NATIVE)
    public void navigationProtectionAlsoWorksWithAndroid15EdgeToEdge() { verifyNavigationProtection(); }
}
