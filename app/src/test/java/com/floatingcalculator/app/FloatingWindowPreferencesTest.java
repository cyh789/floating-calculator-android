package com.floatingcalculator.app;

import static org.junit.Assert.*;

import android.content.Context;
import android.content.Intent;
import android.content.SharedPreferences;
import android.content.res.Configuration;
import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.graphics.Rect;
import android.os.Looper;
import android.view.MotionEvent;
import android.view.View;
import android.view.ViewGroup;
import android.view.WindowManager;
import android.widget.SeekBar;
import android.widget.TextView;
import java.io.File;
import java.io.FileOutputStream;
import java.lang.reflect.Field;
import org.junit.Before;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.Robolectric;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.RuntimeEnvironment;
import org.robolectric.Shadows;
import org.robolectric.android.controller.ServiceController;
import org.robolectric.annotation.Config;
import org.robolectric.annotation.GraphicsMode;
import org.robolectric.shadows.ShadowSettings;

/** User gestures and persisted preferences, independent of real-device overlay policy. */
@RunWith(RobolectricTestRunner.class)
@Config(sdk = 34, qualifiers = "ko-rKR-w360dp-h800dp-mdpi")
@GraphicsMode(GraphicsMode.Mode.NATIVE)
public class FloatingWindowPreferencesTest {
    private Context context;
    private SharedPreferences preferences;

    @Before public void reset() throws Exception {
        context = RuntimeEnvironment.getApplication();
        preferences = context.getSharedPreferences("floating_window", Context.MODE_PRIVATE);
        preferences.edit().clear().commit();
        context.getSharedPreferences("calculator", Context.MODE_PRIVATE).edit().clear().commit();
        Field singleton = CalculatorState.class.getDeclaredField("instance");
        singleton.setAccessible(true);
        singleton.set(null, null);
        ShadowSettings.setCanDrawOverlays(true);
    }

    @Test public void freshWindowIsSmallerAndTranslucentByDefault() throws Exception {
        ServiceController<FloatingCalculatorService> controller = start();
        try {
            View root = root(controller);
            assertEquals(224, params(root).width);
            assertEquals(360, params(root).height);
            assertEquals(.85f, root.getAlpha(), .001f);
            assertEquals(1f, params(root).alpha, 0f);
            SeekBar slider = slider(root);
            assertEquals(30, slider.getMin());
            assertEquals(100, slider.getMax());
            assertEquals(85, slider.getProgress());
            layout(root);
            render(root, "overlay-opacity-30-simulation.png", .3f);
            render(root, "overlay-opacity-85-simulation.png", .85f);
            render(root, "overlay-opacity-100-simulation.png", 1f);
        } finally { controller.destroy(); }
    }

    @Test public void existingDimensionsAndOpacityArePreserved() throws Exception {
        preferences.edit().putFloat("widthDp", 300).putFloat("heightDp", 484)
                .putFloat("opacity", .8f).commit();
        ServiceController<FloatingCalculatorService> controller = start();
        try {
            View root = root(controller);
            assertEquals(300, params(root).width);
            assertEquals(484, params(root).height);
            assertEquals(.8f, root.getAlpha(), .001f);
            assertEquals(80, slider(root).getProgress());
        } finally { controller.destroy(); }
    }

    @Test public void resizeGestureReachesMinimumAndPersistsOnRestart() throws Exception {
        ServiceController<FloatingCalculatorService> controller = start();
        try {
            View root = root(controller);
            layout(root);
            View handle = description(root, "끌어서 창 크기 조절");
            assertNotNull(handle);
            touch(handle, MotionEvent.ACTION_DOWN, 10, 10);
            touch(handle, MotionEvent.ACTION_MOVE, -1000, -1000);
            touch(handle, MotionEvent.ACTION_UP, -1000, -1000);
            assertEquals(160, params(root).width);
            assertEquals(280, params(root).height);
            assertEquals(160f, preferences.getFloat("widthDp", 0), .001f);
            assertEquals(280f, preferences.getFloat("heightDp", 0), .001f);
            layout(root);
            assertNotNull(description(root, "계산하기"));
            render(root, "overlay-minimum.png");
        } finally { controller.destroy(); }
        controller = start();
        try {
            assertEquals(160, params(root(controller)).width);
            assertEquals(280, params(root(controller)).height);
        } finally { controller.destroy(); }
    }

    @Test public void enlargedFontsPreventUnreadablySmallStoredWindow() throws Exception {
        RuntimeEnvironment.setFontScale(1.5f);
        preferences.edit().putFloat("widthDp", 100).putFloat("heightDp", 150).commit();
        ServiceController<FloatingCalculatorService> controller = start();
        try {
            assertEquals(240, params(root(controller)).width);
            assertEquals(389, params(root(controller)).height);
        } finally { controller.destroy(); }
    }

    @Test public void opacityGestureUpdatesImmediatelyAndSurvivesCollapseRotationAndRestart() throws Exception {
        ServiceController<FloatingCalculatorService> controller = start();
        try {
            View root = root(controller);
            layout(root);
            SeekBar slider = slider(root);
            dragSlider(slider, 0);
            assertOpacity(root, .3f, 30);
            assertNotNull(text(root, "30%"));
            dragSlider(slider, 1);
            assertOpacity(root, 1f, 100);
            dragSlider(slider, .5f);
            assertTrue(slider.getProgress() > 30 && slider.getProgress() < 100);
            float selected = slider.getProgress() / 100f;
            assertOpacity(root, selected, slider.getProgress());

            description(root, "창 접기").performClick();
            assertEquals(selected, root.getAlpha(), .001f);
            description(root, "접힌 계산기, 누르면 펼치기, 끌어서 이동").performClick();
            assertOpacity(root, selected, Math.round(selected * 100));

            RuntimeEnvironment.setQualifiers("ko-rKR-w800dp-h360dp-land-mdpi");
            Configuration configuration = new Configuration(context.getResources().getConfiguration());
            controller.get().onConfigurationChanged(configuration);
            assertOpacity(root, selected, Math.round(selected * 100));
            Rect safe = (Rect) field(controller.get(), "safeBounds");
            WindowManager.LayoutParams params = params(root);
            assertTrue(params.width <= safe.width() && params.height <= safe.height());
            assertTrue(params.x >= safe.left && params.y >= safe.top);
            assertTrue(params.x + params.width <= safe.right && params.y + params.height <= safe.bottom);
        } finally { controller.destroy(); }
        controller = start();
        try {
            View root = root(controller);
            float saved = preferences.getFloat("opacity", 0);
            assertOpacity(root, saved, Math.round(saved * 100));
        } finally { controller.destroy(); }
    }

    private void assertOpacity(View root, float expected, int progress) {
        assertEquals(expected, root.getAlpha(), .001f);
        assertEquals(1f, params(root).alpha, 0f);
        assertEquals(progress, slider(root).getProgress());
        assertEquals(expected, preferences.getFloat("opacity", 0), .001f);
    }

    private ServiceController<FloatingCalculatorService> start() {
        ServiceController<FloatingCalculatorService> controller = Robolectric.buildService(
                FloatingCalculatorService.class, new Intent(context, FloatingCalculatorService.class)
                        .setAction(FloatingCalculatorService.ACTION_SHOW));
        controller.create().startCommand(0, 1);
        assertTrue(FloatingCalculatorService.isRunning());
        return controller;
    }

    private View root(ServiceController<FloatingCalculatorService> controller) throws Exception {
        return (View) field(controller.get(), "root");
    }

    private Object field(Object object, String name) throws Exception {
        Field field = object.getClass().getDeclaredField(name);
        field.setAccessible(true);
        return field.get(object);
    }

    private WindowManager.LayoutParams params(View root) {
        return (WindowManager.LayoutParams) root.getLayoutParams();
    }

    private SeekBar slider(View root) {
        View slider = description(root, "창 불투명도 조절");
        assertTrue("Opacity must expose a continuous slider", slider instanceof SeekBar);
        return (SeekBar) slider;
    }

    private void dragSlider(SeekBar slider, float fraction) {
        float start = slider.getPaddingLeft();
        float end = slider.getWidth() - slider.getPaddingRight();
        float x = start + (end - start) * fraction;
        touch(slider, MotionEvent.ACTION_DOWN, x, slider.getHeight() / 2f);
        touch(slider, MotionEvent.ACTION_MOVE, x, slider.getHeight() / 2f);
        touch(slider, MotionEvent.ACTION_UP, x, slider.getHeight() / 2f);
    }

    private void touch(View target, int action, float x, float y) {
        MotionEvent event = MotionEvent.obtain(0, 10, action, x, y, 0);
        try { assertTrue(target.dispatchTouchEvent(event)); }
        finally { event.recycle(); }
        Shadows.shadowOf(Looper.getMainLooper()).idle();
    }

    private View description(View view, String description) {
        if (view.getVisibility() != View.VISIBLE) return null;
        if (description.contentEquals(view.getContentDescription() == null ? "" : view.getContentDescription()))
            return view;
        if (view instanceof ViewGroup) {
            ViewGroup group = (ViewGroup) view;
            for (int i = 0; i < group.getChildCount(); i++) {
                View found = description(group.getChildAt(i), description);
                if (found != null) return found;
            }
        }
        return null;
    }

    private View text(View view, String text) {
        if (view instanceof TextView && text.contentEquals(((TextView) view).getText())) return view;
        if (view instanceof ViewGroup) {
            ViewGroup group = (ViewGroup) view;
            for (int i = 0; i < group.getChildCount(); i++) {
                View found = text(group.getChildAt(i), text);
                if (found != null) return found;
            }
        }
        return null;
    }

    private void layout(View root) {
        for (int frame = 0; frame < 3; frame++) {
            root.forceLayout();
            root.measure(View.MeasureSpec.makeMeasureSpec(params(root).width, View.MeasureSpec.EXACTLY),
                    View.MeasureSpec.makeMeasureSpec(params(root).height, View.MeasureSpec.EXACTLY));
            root.layout(0, 0, params(root).width, params(root).height);
            root.getViewTreeObserver().dispatchOnPreDraw();
            Shadows.shadowOf(Looper.getMainLooper()).idle();
        }
    }

    private void render(View root, String name) throws Exception {
        render(root, name, root.getAlpha());
    }

    private void render(View root, String name, float simulatedOpacity) throws Exception {
        String directory = System.getProperty("preview.dir");
        if (directory == null || directory.isEmpty()) return;
        File target = new File(directory);
        assertTrue(target.isDirectory() || target.mkdirs());
        Bitmap bitmap = Bitmap.createBitmap(root.getWidth(), root.getHeight(), Bitmap.Config.ARGB_8888);
        try {
            Canvas canvas = new Canvas(bitmap);
            // View.draw() does not compose the view's own alpha. Simulate the
            // content layer over a contrasting page; this is not device evidence.
            canvas.drawColor(0xFFE8EEF2);
            android.graphics.Paint background = new android.graphics.Paint();
            background.setColor(0xFF7795AF);
            for (int y = 12; y < root.getHeight(); y += 30)
                canvas.drawRect(10, y, root.getWidth() - 10, y + 4, background);
            int layer = canvas.saveLayerAlpha(0, 0, root.getWidth(), root.getHeight(),
                    Math.round(simulatedOpacity * 255));
            root.draw(canvas);
            canvas.restoreToCount(layer);
            try (FileOutputStream stream = new FileOutputStream(new File(target, name))) {
                assertTrue(bitmap.compress(Bitmap.CompressFormat.PNG, 100, stream));
            }
        } finally { bitmap.recycle(); }
    }
}
