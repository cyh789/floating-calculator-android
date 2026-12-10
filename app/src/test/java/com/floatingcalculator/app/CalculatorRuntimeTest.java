package com.floatingcalculator.app;

import static org.junit.Assert.*;

import android.app.Activity;
import android.content.ClipboardManager;
import android.content.Context;
import android.content.Intent;
import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.os.Looper;
import android.view.View;
import android.view.ViewGroup;
import android.view.WindowManager;
import android.view.inspector.WindowInspector;
import android.widget.TextView;
import java.io.File;
import java.io.FileOutputStream;
import java.lang.reflect.Field;
import java.util.List;
import org.junit.Before;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.Robolectric;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.RuntimeEnvironment;
import org.robolectric.Shadows;
import org.robolectric.android.controller.ActivityController;
import org.robolectric.android.controller.ServiceController;
import org.robolectric.annotation.Config;
import org.robolectric.annotation.GraphicsMode;
import org.robolectric.shadows.ShadowSettings;

/** Native JVM checks: these do not emulate device overlay or foreground-service policy. */
@RunWith(RobolectricTestRunner.class)
@Config(sdk = 34, qualifiers = "ko-rKR-w360dp-h800dp-mdpi")
@GraphicsMode(GraphicsMode.Mode.NATIVE)
public class CalculatorRuntimeTest {
    private Context context;
    private CalculatorState state;

    @Before public void resetState() throws Exception {
        context = RuntimeEnvironment.getApplication();
        context.getSharedPreferences("calculator", Context.MODE_PRIVATE).edit().clear().commit();
        context.getSharedPreferences("floating_window", Context.MODE_PRIVATE).edit().clear().commit();
        Field singleton = CalculatorState.class.getDeclaredField("instance");
        singleton.setAccessible(true);
        singleton.set(null, null);
        state = CalculatorState.get(context);
        ShadowSettings.setCanDrawOverlays(false);
    }

    @Test public void keypadUpdatesBothSurfacesAndCopiesTheResult() throws Exception {
        CalculatorPanel main = new CalculatorPanel(context, state, false, () -> {}, () -> {});
        CalculatorPanel floating = new CalculatorPanel(context, state, true, null, () -> {});
        try {
            layout(main, 360, 620);
            layout(floating, 248, 330);
            click(main, "1"); click(main, "+"); click(main, "2"); click(main, "=");
            assertEquals("3", state.getResult());
            assertNotNull(findDescription(main, "계산 결과 3"));
            assertNotNull(findDescription(floating, "계산 결과 3"));
            click(floating, "복사");
            ClipboardManager clipboard = context.getSystemService(ClipboardManager.class);
            assertNotNull(clipboard.getPrimaryClip());
            assertEquals("3", clipboard.getPrimaryClip().getItemAt(0).getText().toString());
            assertEquals(1, state.getHistory().size());
            click(floating, "+"); click(floating, "4"); click(floating, "=");
            assertNotNull(findDescription(main, "계산 결과 7"));
            assertEquals(2, state.getHistory().size());
        } finally {
            main.dispose();
            floating.dispose();
        }
        assertEquals("Removed surfaces must release model listeners", 0, listenerCount());
    }

    @Test public void powersReuseNegativeResultsAsOneBaseOnBothSurfaces() throws Exception {
        CalculatorPanel main = new CalculatorPanel(context, state, false, () -> {}, () -> {});
        CalculatorPanel floating = new CalculatorPanel(context, state, true, null, () -> {});
        try {
            click(main, "2"); click(main, "−"); click(main, "5"); click(main, "=");
            assertEquals("-3", state.getResult());
            click(main, "xʸ"); click(main, "2"); click(main, "=");
            assertEquals("9", state.getResult());
            assertNotNull(findDescription(main, "계산 결과 9"));
            assertNotNull(findDescription(floating, "계산 결과 9"));

            state.clear();
            state.input("−10000000000^2");
            state.evaluate();
            assertEquals("-1E+20", state.getResult());
            click(main, "xʸ"); click(main, "2"); click(main, "=");
            assertEquals("1E+40", state.getResult());
            assertNotNull(findDescription(main, "계산 결과 1E+40"));
            assertNotNull(findDescription(floating, "계산 결과 1E+40"));
            assertNull("The compact keypad omits the power utility", findButton(floating, "xʸ"));
            assertNull("The compact keypad omits the percent utility", findButton(floating, "%"));
            assertNotNull("Full screen retains percentage calculations", findButton(main, "%"));

            // A newly entered unary minus still follows the engine's power precedence.
            state.clear();
            click(main, "−"); click(main, "3"); click(main, "xʸ");
            click(main, "2"); click(main, "=");
            assertEquals("-9", state.getResult());
        } finally {
            main.dispose();
            floating.dispose();
        }
        assertEquals(0, listenerCount());
    }

    @Test public void nativeMainPortraitPreview() throws Exception {
        ActivityController<MainActivity> controller = Robolectric.buildActivity(MainActivity.class,
                new Intent(context, MainActivity.class).putExtra("showHistory", false)).setup();
        try {
            state.input("12800×1.1");
            View content = controller.get().findViewById(android.R.id.content);
            render(content, 360, 780, "main-portrait.png");
            assertNotNull(findDescription(content, "계산 결과 14080"));
            assertButtonsInside(content, content);
        } finally {
            controller.pause().stop().destroy();
        }
        assertEquals(0, listenerCount());
    }

    @Test @Config(qualifiers = "ko-rKR-w800dp-h360dp-land-mdpi")
    public void nativeMainLandscapeKeepsResultsAndScientificButtonsLegible() throws Exception {
        ActivityController<MainActivity> controller = Robolectric.buildActivity(MainActivity.class,
                new Intent(context, MainActivity.class).putExtra("showHistory", false)).setup();
        try {
            state.input("sqrt(144)+25");
            View content = controller.get().findViewById(android.R.id.content);
            layout(content, 800, 328);
            click(content, "공학");
            render(content, 800, 328, "main-landscape.png");
            TextView value = (TextView) findDescription(content, "계산 결과 37");
            assertNotNull(value);
            assertTrue("Landscape result must have space for a readable line", value.getHeight() >= 36);
            assertTrue("Scientific buttons must remain usable", findButton(content, "sin").getHeight() >= 18);
            assertButtonsInside(content, content);
        } finally {
            controller.pause().stop().destroy();
        }
        assertEquals(0, listenerCount());
    }

    @Test public void compactScientificDisplaySurvivesErrorsAndLongExpressions() throws Exception {
        ActivityController<Activity> host = Robolectric.buildActivity(Activity.class).setup().visible();
        CalculatorPanel panel = new CalculatorPanel(host.get(), state, true, null, () -> {});
        host.get().setContentView(panel, new ViewGroup.LayoutParams(248, 330));
        try {
            layout(panel, 248, 330);
            click(panel, "공학");
            state.input("sin(30)+sqrt(81)");
            render(panel, 248, 330, "compact-scientific.png");
            assertNotNull(findDescription(panel, "계산 결과 9.5"));
            assertButtonsInside(panel, panel);
            state.clear();
            state.input("1÷0");
            state.evaluate();
            render(panel, 248, 330, "compact-error.png");
            assertFalse(state.getError().isEmpty());
            assertNotNull(findDescription(panel, state.getError()));
            TextView value = (TextView) findDescription(panel, "계산 결과 0");
            assertNotNull(value);
            assertTrue("An error must not remove the result line", value.getHeight() >= 18);
            assertButtonsInside(panel, panel);
            state.clear();
            state.input("123456789012345678901234567890+3");
            render(panel, 248, 330, "compact-long-expression.png");
            assertNotNull(findDescription(panel, "계산식 " + state.getExpression()));
            assertTrue(findButton(panel, "=").getHeight() >= 18);
        } finally {
            panel.dispose();
            host.pause().stop().destroy();
        }
        assertEquals(0, listenerCount());
    }

    @Test public void overlayCreatesOneWindowAndReleasesWindowAndListenersOnClose() throws Exception {
        ShadowSettings.setCanDrawOverlays(true);
        int baselineWindows = WindowInspector.getGlobalWindowViews().size();
        int baselineListeners = listenerCount();
        ServiceController<FloatingCalculatorService> controller = Robolectric.buildService(
                FloatingCalculatorService.class,
                new Intent(context, FloatingCalculatorService.class).setAction(FloatingCalculatorService.ACTION_SHOW));
        controller.create();
        FloatingCalculatorService service = controller.get();
        try {
            controller.startCommand(0, 1);
            assertTrue("A permitted, user-started overlay should attach", FloatingCalculatorService.isRunning());
            View overlay = serviceRoot(service);
            assertNotNull(overlay);
            assertTrue(WindowInspector.getGlobalWindowViews().contains(overlay));
            assertNotNull(Shadows.shadowOf(service).getLastForegroundNotification());
            assertEquals(baselineListeners + 2, listenerCount());
            WindowManager.LayoutParams params = (WindowManager.LayoutParams) overlay.getLayoutParams();
            state.input("2480×1.1");
            state.evaluate();
            render(overlay, params.width, params.height, "overlay-standard.png");
            click(overlay, "−");
            assertEquals("Collapsing should release the expanded panel listener", baselineListeners + 1, listenerCount());
            View collapsedResult = findDescription(overlay, "접힌 계산기, 누르면 펼치기, 끌어서 이동");
            assertNotNull(collapsedResult);
            collapsedResult.performClick();
            assertEquals(baselineListeners + 2, listenerCount());
            assertEquals("Reopening must reuse the existing window", baselineWindows + 1,
                    WindowInspector.getGlobalWindowViews().size());
            assertNotNull(findDescription(overlay, "계산 결과 2728"));
            click(overlay, "−");
            controller.startCommand(0, 2);
            assertEquals("An app-icon SHOW request must reuse the same window", baselineWindows + 1,
                    WindowInspector.getGlobalWindowViews().size());
            assertNotNull(findDescription(overlay, "계산 결과 2728"));
            click(overlay, "×");
            assertTrue(Shadows.shadowOf(service).isStoppedBySelf());
        } finally {
            controller.destroy();
        }
        assertFalse(FloatingCalculatorService.isRunning());
        assertEquals(baselineWindows, WindowInspector.getGlobalWindowViews().size());
        assertEquals(baselineListeners, listenerCount());
        assertTrue(Shadows.shadowOf(service).isForegroundStopped());
    }

    @Test public void deniedOverlayPermissionStopsWithoutAttachingWindow() throws Exception {
        int windows = WindowInspector.getGlobalWindowViews().size();
        ServiceController<FloatingCalculatorService> controller = Robolectric.buildService(
                FloatingCalculatorService.class,
                new Intent(context, FloatingCalculatorService.class).setAction(FloatingCalculatorService.ACTION_SHOW));
        controller.create();
        try {
            controller.startCommand(0, 1);
            assertFalse(FloatingCalculatorService.isRunning());
            assertTrue(Shadows.shadowOf(controller.get()).isStoppedBySelf());
            assertEquals(windows, WindowInspector.getGlobalWindowViews().size());
        } finally {
            controller.destroy();
        }
        assertEquals(0, listenerCount());
    }

    private void render(View view, int width, int height, String name) throws Exception {
        layout(view, width, height);
        String directory = System.getProperty("preview.dir");
        if (directory == null || directory.isEmpty()) return;
        File target = new File(directory);
        assertTrue(target.isDirectory() || target.mkdirs());
        Bitmap bitmap = Bitmap.createBitmap(width, height, Bitmap.Config.ARGB_8888);
        Canvas canvas = new Canvas(bitmap);
        canvas.drawColor(0xFF11121B);
        invalidateTree(view, false);
        view.draw(canvas);
        try (FileOutputStream output = new FileOutputStream(new File(target, name))) {
            assertTrue(bitmap.compress(Bitmap.CompressFormat.PNG, 100, output));
        } finally {
            bitmap.recycle();
        }
    }

    private void layout(View view, int width, int height) {
        // mdpi qualifiers make these representative dimensions equal to dp.
        for (int frame = 0; frame < 3; frame++) {
            invalidateTree(view, true);
            view.measure(View.MeasureSpec.makeMeasureSpec(width, View.MeasureSpec.EXACTLY),
                    View.MeasureSpec.makeMeasureSpec(height, View.MeasureSpec.EXACTLY));
            view.layout(0, 0, width, height);
            view.getViewTreeObserver().dispatchOnPreDraw();
            Shadows.shadowOf(Looper.getMainLooper()).idle();
        }
    }

    private void invalidateTree(View view, boolean forceLayout) {
        // Each preview uses a fresh bitmap, so redraw even unchanged opaque
        // children that Android would otherwise reuse from the previous frame.
        view.invalidate();
        if (forceLayout) view.forceLayout();
        if (view instanceof ViewGroup) {
            ViewGroup group = (ViewGroup) view;
            for (int i = 0; i < group.getChildCount(); i++)
                invalidateTree(group.getChildAt(i), forceLayout);
        }
    }

    private void click(View root, String label) {
        View button = findButton(root, label);
        assertNotNull("Missing button " + label, button);
        assertTrue(button.performClick());
    }

    private View findButton(View root, String label) {
        if (root.getVisibility() != View.VISIBLE) return null;
        if (root instanceof TextView && root.isClickable()
                && label.equals(((TextView) root).getText().toString())) return root;
        if (root instanceof ViewGroup) {
            ViewGroup group = (ViewGroup) root;
            for (int i = 0; i < group.getChildCount(); i++) {
                View found = findButton(group.getChildAt(i), label);
                if (found != null) return found;
            }
        }
        return null;
    }

    private View findDescription(View root, String description) {
        if (root.getVisibility() != View.VISIBLE) return null;
        if (description.contentEquals(root.getContentDescription() == null
                ? "" : root.getContentDescription())) return root;
        if (root instanceof ViewGroup) {
            ViewGroup group = (ViewGroup) root;
            for (int i = 0; i < group.getChildCount(); i++) {
                View found = findDescription(group.getChildAt(i), description);
                if (found != null) return found;
            }
        }
        return null;
    }

    private void assertButtonsInside(View view, View outer) {
        if (view.getVisibility() != View.VISIBLE) return;
        if (view.isClickable() && view instanceof TextView) {
            int[] position = new int[2];
            int[] origin = new int[2];
            view.getLocationInWindow(position);
            outer.getLocationInWindow(origin);
            // A TextView's own single-line scroll aligns its text; that offset
            // does not change the outer rectangle that receives touches.
            android.graphics.Rect bounds = new android.graphics.Rect(position[0] - origin[0],
                    position[1] - origin[1], position[0] - origin[0] + view.getWidth(),
                    position[1] - origin[1] + view.getHeight());
            assertTrue("Button must have positive size: " + ((TextView) view).getText(),
                    bounds.width() > 0 && bounds.height() > 0);
            assertTrue("Button outside its calculator: " + ((TextView) view).getText()
                            + " " + bounds + " in " + outer.getWidth() + "x" + outer.getHeight(),
                    bounds.left >= 0 && bounds.top >= 0
                            && bounds.right <= outer.getWidth() && bounds.bottom <= outer.getHeight());
        }
        if (view instanceof ViewGroup) {
            ViewGroup group = (ViewGroup) view;
            for (int i = 0; i < group.getChildCount(); i++) assertButtonsInside(group.getChildAt(i), outer);
        }
    }

    private int listenerCount() throws Exception {
        Field field = CalculatorState.class.getDeclaredField("listeners");
        field.setAccessible(true);
        return ((List<?>) field.get(state)).size();
    }

    private View serviceRoot(FloatingCalculatorService service) throws Exception {
        Field field = FloatingCalculatorService.class.getDeclaredField("root");
        field.setAccessible(true);
        return (View) field.get(service);
    }
}
