package com.floatingcalculator.app;

import static org.junit.Assert.*;

import android.app.Activity;
import android.content.Context;
import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.os.Looper;
import android.view.View;
import android.view.ViewGroup;
import android.widget.ScrollView;
import android.widget.TextView;
import java.io.File;
import java.io.FileOutputStream;
import java.lang.reflect.Field;
import java.util.ArrayList;
import java.util.List;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.Robolectric;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.RuntimeEnvironment;
import org.robolectric.Shadows;
import org.robolectric.android.controller.ActivityController;
import org.robolectric.annotation.Config;
import org.robolectric.annotation.GraphicsMode;

/** Short landscape overlays must retain readable, reachable scientific keys. */
@RunWith(RobolectricTestRunner.class)
@Config(sdk = 34, qualifiers = "ko-rKR-w800dp-h360dp-land-mdpi")
@GraphicsMode(GraphicsMode.Mode.NATIVE)
public class CalculatorCompactLayoutTest {
    private int panelWidth = 200, panelHeight = 238;

    @Test public void smallerBasicWindowRetainsReadableKeys() throws Exception {
        panelWidth = 154; panelHeight = 218;
        verifyCompactKeys(false, "smaller-basic.png");
    }
    @Test public void smallerErrorWindowRetainsReadableKeys() throws Exception {
        panelWidth = 154; panelHeight = 218;
        verifyCompactKeys(false, "smaller-error.png", true);
    }
    @Test public void smallerScientificWindowRemainsReachable() throws Exception {
        panelWidth = 154; panelHeight = 218;
        verifyCompactKeys(true, "smaller-scientific.png");
    }
    @Test public void scaledMinimumRetainsLargeFontLabels() throws Exception {
        RuntimeEnvironment.setFontScale(1.5f);
        panelWidth = 234; panelHeight = 327;
        verifyCompactKeys(false, "smaller-large-font.png", true);
    }

    @Test public void shortLandscapeScientificKeysFitAndRemainReachable() throws Exception {
        verifyCompactKeys(true, "compact-minimum-scientific.png");
    }

    @Test public void minimumCompactBasicKeysFitWithoutScrolling() throws Exception {
        verifyCompactKeys(false, "compact-minimum-basic.png");
    }

    @Test public void minimumCompactErrorKeepsResultDeleteAndBasicKeysReadable() throws Exception {
        verifyCompactKeys(false, "compact-minimum-error.png", true);
    }

    @Test
    public void largeFontScientificKeysRemainReadableAndReachableByScrolling() throws Exception {
        RuntimeEnvironment.setFontScale(1.5f);
        verifyCompactKeys(true, "compact-minimum-large-font.png");
    }

    private void verifyCompactKeys(boolean scientific, String preview) throws Exception {
        verifyCompactKeys(scientific, preview, false);
    }

    private void verifyCompactKeys(boolean scientific, String preview, boolean error) throws Exception {
        Context context = RuntimeEnvironment.getApplication();
        context.getSharedPreferences("calculator", Context.MODE_PRIVATE).edit().clear().commit();
        Field singleton = CalculatorState.class.getDeclaredField("instance");
        singleton.setAccessible(true);
        singleton.set(null, null);
        CalculatorState state = CalculatorState.get(context);
        ActivityController<Activity> host = Robolectric.buildActivity(Activity.class).setup().visible();
        CalculatorPanel panel = new CalculatorPanel(host.get(), state, true, null, () -> {});
        host.get().setContentView(panel, new ViewGroup.LayoutParams(panelWidth, panelHeight));
        try {
            layout(panel);
            List<TextView> buttons = buttons(panel);
            TextView scientificToggle = button(buttons, "공학");
            if (scientific) assertTrue(scientificToggle.performClick());
            state.input(error ? "1÷0" : "sin(30)+sqrt(81)");
            if (error) state.evaluate();
            layout(panel);
            render(panel, preview);
            buttons = buttons(panel);
            if (scientific) assertNotNull(button(buttons, "sin"));
            assertNotNull(button(buttons, "="));
            assertNull(button(buttons, "%"));
            assertNull(button(buttons, "xʸ"));
            if (error) {
                assertFalse(state.getError().isEmpty());
                assertTextFits(description(panel, "계산 결과 0"));
                assertTextFits(button(buttons, "⌫"));
                assertTextFits(description(panel, state.getError()));
            }
            if (!scientific) {
                // Check the initial viewport before reachability helpers scroll it.
                for (TextView button : buttons) {
                    if ("0123456789=÷×−+".contains(button.getText())) {
                        assertTrue("Basic key must remain at least 20dp tall: " + button.getText(),
                                button.getHeight() >= 20);
                        assertTrue("Numeric text must remain at least 14sp", button.getTextSize() / panel.getResources().getDisplayMetrics().scaledDensity >= 14f);
                        assertFullyInside(button, keypadViewport(button, panel));
                    }
                }
            }
            for (TextView button : buttons) {
                int available = button.getHeight() - button.getCompoundPaddingTop()
                        - button.getCompoundPaddingBottom();
                assertNotNull("Text layout missing: " + button.getText(), button.getLayout());
                assertTrue("Button text must fit vertically: " + button.getText()
                                + " (line=" + button.getLayout().getHeight() + ", available=" + available + ")",
                        button.getLayout().getHeight() <= available);
                for (int line = 0; line < button.getLayout().getLineCount(); line++)
                    assertEquals("Button label must not be ellipsized: " + button.getText(),
                            0, button.getLayout().getEllipsisCount(line));
                assertReachable(button, panel);
            }
            if (error) {
                assertTrue(button(buttons, "AC").performClick());
                assertTrue(button(buttons, "7").performClick());
                assertTrue(button(buttons, "=").performClick());
                assertEquals("7", state.getResult());
            } else {
                assertTrue(button(buttons, "+").performClick());
                assertTrue(button(buttons, "1").performClick());
                assertTrue(button(buttons, "=").performClick());
                assertEquals("10.5", state.getResult());
            }
        } finally {
            panel.dispose();
            host.pause().stop().destroy();
        }
    }

    private void assertReachable(TextView button, CalculatorPanel panel) {
        View viewport = panel;
        for (android.view.ViewParent parent = button.getParent(); parent instanceof View;
             parent = parent.getParent()) {
            if (parent instanceof ScrollView) {
                ScrollView scroll = (ScrollView) parent;
                int[] position = new int[2];
                int[] origin = new int[2];
                button.getLocationInWindow(position);
                scroll.getLocationInWindow(origin);
                scroll.scrollTo(0, scroll.getScrollY() + position[1] - origin[1]
                        - scroll.getPaddingTop());
                viewport = scroll;
                break;
            }
        }
        assertFullyInside(button, viewport);
    }

    private View keypadViewport(View button, CalculatorPanel panel) {
        for (android.view.ViewParent parent = button.getParent(); parent instanceof View;
             parent = parent.getParent()) {
            if (parent instanceof ScrollView) return (View) parent;
        }
        return panel;
    }

    private void assertTextFits(TextView view) {
        assertNotNull(view);
        assertNotNull(view.getLayout());
        assertTrue("Display text must fit vertically: " + view.getText(),
                view.getLayout().getHeight() <= view.getHeight()
                        - view.getCompoundPaddingTop() - view.getCompoundPaddingBottom());
    }

    private TextView description(View root, String description) {
        if (root.getVisibility() != View.VISIBLE) return null;
        if (root instanceof TextView && description.contentEquals(root.getContentDescription() == null
                ? "" : root.getContentDescription())) return (TextView) root;
        if (root instanceof ViewGroup) {
            ViewGroup group = (ViewGroup) root;
            for (int i = 0; i < group.getChildCount(); i++) {
                TextView found = description(group.getChildAt(i), description);
                if (found != null) return found;
            }
        }
        return null;
    }

    private void assertFullyInside(TextView button, View viewport) {
        int[] position = new int[2];
        int[] origin = new int[2];
        button.getLocationInWindow(position);
        viewport.getLocationInWindow(origin);
        assertTrue("Button must be reachable in viewport: " + button.getText(),
                position[0] >= origin[0] && position[1] >= origin[1]
                        && position[0] + button.getWidth() <= origin[0] + viewport.getWidth()
                        && position[1] + button.getHeight() <= origin[1] + viewport.getHeight());
    }

    private List<TextView> buttons(View view) {
        List<TextView> result = new ArrayList<>();
        collectButtons(view, result);
        return result;
    }

    private void collectButtons(View view, List<TextView> result) {
        if (view.getVisibility() != View.VISIBLE) return;
        if (view instanceof TextView && view.isClickable()) result.add((TextView) view);
        if (view instanceof ViewGroup) {
            ViewGroup group = (ViewGroup) view;
            for (int i = 0; i < group.getChildCount(); i++) collectButtons(group.getChildAt(i), result);
        }
    }

    private TextView button(List<TextView> buttons, String label) {
        for (TextView button : buttons) if (label.contentEquals(button.getText())) return button;
        return null;
    }

    private void layout(View view) {
        for (int frame = 0; frame < 3; frame++) {
            invalidateTree(view, true);
            view.measure(View.MeasureSpec.makeMeasureSpec(panelWidth, View.MeasureSpec.EXACTLY),
                    View.MeasureSpec.makeMeasureSpec(panelHeight, View.MeasureSpec.EXACTLY));
            view.layout(0, 0, panelWidth, panelHeight);
            view.getViewTreeObserver().dispatchOnPreDraw();
            Shadows.shadowOf(Looper.getMainLooper()).idle();
        }
    }

    private void render(View view, String name) throws Exception {
        String directory = System.getProperty("preview.dir");
        if (directory == null || directory.isEmpty()) return;
        File target = new File(directory);
        assertTrue(target.isDirectory() || target.mkdirs());
        Bitmap bitmap = Bitmap.createBitmap(panelWidth, panelHeight, Bitmap.Config.ARGB_8888);
        try {
            invalidateTree(view, false);
            view.draw(new Canvas(bitmap));
            try (FileOutputStream output = new FileOutputStream(new File(target, name))) {
                assertTrue(bitmap.compress(Bitmap.CompressFormat.PNG, 100, output));
            }
        } finally {
            bitmap.recycle();
        }
    }

    private void invalidateTree(View view, boolean forceLayout) {
        view.invalidate();
        if (forceLayout) view.forceLayout();
        if (view instanceof ViewGroup) {
            ViewGroup group = (ViewGroup) view;
            for (int i = 0; i < group.getChildCount(); i++)
                invalidateTree(group.getChildAt(i), forceLayout);
        }
    }
}
