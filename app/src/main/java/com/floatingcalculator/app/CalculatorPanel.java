package com.floatingcalculator.app;

import android.content.ClipData;
import android.annotation.SuppressLint;
import android.content.ClipboardManager;
import android.content.Context;
import android.content.res.ColorStateList;
import android.graphics.Color;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.graphics.drawable.RippleDrawable;
import android.os.Looper;
import android.text.TextUtils;
import android.util.TypedValue;
import android.view.Gravity;
import android.view.HapticFeedbackConstants;
import android.view.View;
import android.widget.HorizontalScrollView;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;
import android.widget.Toast;

/** A shared calculator surface for the full activity and the floating window. */
@SuppressLint("ViewConstructor") // Constructed programmatically with a shared state and callbacks.
public final class CalculatorPanel extends LinearLayout {
    private static final int PANEL = 0xFF171D29;
    private static final int DISPLAY = 0xFF101620;
    private static final int NUMBER = 0xFF28303F;
    private static final int SECONDARY = 0xFF222A38;
    private static final int OPERATOR = 0xFF383448;
    private static final int LILAC = 0xFFCABBFF;
    private static final int TEXT = 0xFFF6F3FF;
    private static final int MUTED = 0xFF9BA8BE;
    private static final int ERROR = 0xFFFFB5BC;

    private final CalculatorState state;
    private final boolean compact;
    private final Runnable stateListener;
    private final TextView expression;
    private final TextView result;
    private final TextView error;
    private final TextView degreeButton;
    private final TextView scienceButton;
    private final LinearLayout toolbar;
    private final HorizontalScrollView expressionScroll;
    private final LinearLayout content;
    private final LinearLayout displayColumn;
    private final LinearLayout display;
    private final LinearLayout keypad;
    private final View keypadViewport;
    private final LinearLayout scienceRows;
    private boolean scienceVisible;
    private boolean disposed;

    public CalculatorPanel(Context context, CalculatorState state, boolean compact,
                           Runnable onFloat, Runnable onHistory) {
        super(context);
        this.state = state;
        this.compact = compact;
        setOrientation(VERTICAL);
        setPadding(dp(compact ? 6 : 16), dp(compact ? 3 : 16),
                dp(compact ? 6 : 16), dp(compact ? 3 : 16));
        setBackground(rounded(PANEL, compact ? 22 : 28, 0xFF30394B));
        setImportantForAccessibility(IMPORTANT_FOR_ACCESSIBILITY_NO);

        toolbar = new LinearLayout(context);
        toolbar.setGravity(Gravity.CENTER_VERTICAL);
        if (!compact) {
            TextView title = new TextView(context);
            title.setText("계산기");
            title.setTextColor(TEXT);
            title.setTypeface(Typeface.create("sans-serif-medium", Typeface.NORMAL));
            title.setSingleLine(true);
            title.setAutoSizeTextTypeUniformWithConfiguration(12, 20, 1,
                    TypedValue.COMPLEX_UNIT_SP);
            toolbar.addView(title, new LayoutParams(0, LayoutParams.MATCH_PARENT, 1.35f));
        }

        degreeButton = toolbarButton("DEG", "각도 단위 변경", () -> state.toggleDegrees());
        toolbar.addView(degreeButton, toolbarParams());
        scienceButton = toolbarButton("공학", "공학 함수 펼치기", this::toggleScience);
        toolbar.addView(scienceButton, toolbarParams());
        if (onHistory != null) {
            toolbar.addView(toolbarButton("기록", "계산 기록 보기", onHistory), toolbarParams());
        }
        toolbar.addView(toolbarButton("복사", "계산 결과 복사", this::copyResult), toolbarParams());
        if (compact && onFloat != null) {
            toolbar.addView(toolbarButton("창", "플로팅 계산기 열기", onFloat), toolbarParams());
        }
        addView(toolbar, new LayoutParams(LayoutParams.MATCH_PARENT, dp(compact ? 24 : 38)));

        content = new LinearLayout(context);
        content.setOrientation(VERTICAL);
        addView(content, new LayoutParams(LayoutParams.MATCH_PARENT, 0, 1f));
        displayColumn = new LinearLayout(context);
        displayColumn.setOrientation(VERTICAL);
        content.addView(displayColumn, new LayoutParams(LayoutParams.MATCH_PARENT,
                LayoutParams.WRAP_CONTENT));

        display = new LinearLayout(context);
        display.setOrientation(VERTICAL);
        display.setPadding(dp(12), dp(5), dp(8), dp(5));
        display.setMinimumHeight(dp(compact ? 58 : 64));
        display.setBackground(rounded(DISPLAY, 17, Color.TRANSPARENT));
        LayoutParams displayParams = new LayoutParams(LayoutParams.MATCH_PARENT, dp(64));
        displayParams.topMargin = dp(compact ? 4 : 8);
        displayParams.bottomMargin = dp(compact ? 4 : 5);
        displayColumn.addView(display, displayParams);

        LinearLayout expressionRow = new LinearLayout(context);
        expressionRow.setGravity(Gravity.CENTER_VERTICAL);
        expressionScroll = new HorizontalScrollView(context);
        expressionScroll.setHorizontalScrollBarEnabled(false);
        expressionScroll.setFillViewport(true);
        expressionScroll.setOverScrollMode(OVER_SCROLL_NEVER);
        expression = new TextView(context);
        expression.setTextColor(MUTED);
        expression.setSingleLine(true);
        expression.setGravity(Gravity.END | Gravity.CENTER_VERTICAL);
        expression.setIncludeFontPadding(false);
        expression.setTextSize(TypedValue.COMPLEX_UNIT_SP, compact ? 20 : 25);
        expressionScroll.addView(expression, new HorizontalScrollView.LayoutParams(
                LayoutParams.WRAP_CONTENT, LayoutParams.MATCH_PARENT));
        expressionRow.addView(expressionScroll,
                new LayoutParams(0, LayoutParams.MATCH_PARENT, 1f));
        TextView backspace = makeButton("⌫", SECONDARY, MUTED,
                compact ? 22 : 24, "한 글자 지우기, 길게 누르면 모두 지우기", state::backspace);
        backspace.setOnLongClickListener(v -> {
            v.performHapticFeedback(HapticFeedbackConstants.LONG_PRESS);
            state.clear();
            return true;
        });
        LayoutParams backspaceParams = new LayoutParams(dp(compact ? 34 : 40),
                LayoutParams.MATCH_PARENT);
        backspaceParams.leftMargin = dp(6);
        expressionRow.addView(backspace, backspaceParams);
        display.addView(expressionRow, new LayoutParams(LayoutParams.MATCH_PARENT, 0, 1f));

        result = new TextView(context);
        result.setTextColor(TEXT);
        result.setTypeface(Typeface.create("sans-serif-medium", Typeface.NORMAL));
        result.setGravity(Gravity.END | Gravity.CENTER_VERTICAL);
        result.setSingleLine(true);
        result.setHorizontallyScrolling(false);
        result.setIncludeFontPadding(false);
        result.setAutoSizeTextTypeUniformWithConfiguration(16, compact ? 37 : 49, 1,
                TypedValue.COMPLEX_UNIT_SP);
        result.setOnLongClickListener(v -> {
            copyResult();
            return true;
        });
        display.addView(result, new LayoutParams(LayoutParams.MATCH_PARENT, 0, 1.4f));
        error = new TextView(context);
        error.setTextColor(ERROR);
        error.setTextSize(TypedValue.COMPLEX_UNIT_SP, compact ? 11 : 12);
        error.setGravity(Gravity.END);
        error.setSingleLine(true);
        error.setEllipsize(TextUtils.TruncateAt.END);
        error.setAccessibilityLiveRegion(ACCESSIBILITY_LIVE_REGION_POLITE);
        display.addView(error, new LayoutParams(LayoutParams.MATCH_PARENT,
                LayoutParams.WRAP_CONTENT));

        if (!compact) {
            LinearLayout utility = new LinearLayout(context);
            utility.setGravity(Gravity.CENTER_VERTICAL);
            utility.addView(makeButton("%", SECONDARY, LILAC, 17,
                    "백분율", () -> state.input("%")), utilityParams());
            utility.addView(makeButton("xʸ", SECONDARY, LILAC, 17,
                    "거듭제곱", () -> state.input("^")), utilityParams());
            utility.addView(new View(context), new LayoutParams(0, 1, 1f));
            if (onFloat != null) {
                TextView floatButton = makeButton("▣  플로팅 열기", OPERATOR, LILAC, 14,
                        "다른 앱 위에 플로팅 계산기 열기", onFloat);
                LayoutParams floatParams = new LayoutParams(0, LayoutParams.MATCH_PARENT, 3.1f);
                floatParams.leftMargin = dp(5);
                utility.addView(floatButton, floatParams);
            }
            LayoutParams utilityRowParams = new LayoutParams(LayoutParams.MATCH_PARENT, dp(34));
            utilityRowParams.bottomMargin = dp(4);
            displayColumn.addView(utility, utilityRowParams);
        }

        keypad = new LinearLayout(context) {
            @Override protected void onMeasure(int widthMeasureSpec, int heightMeasureSpec) {
                if (compact && MeasureSpec.getMode(heightMeasureSpec) == MeasureSpec.UNSPECIFIED) {
                    // ScrollView must start at the readable minimum, then fill its viewport.
                    // Measuring natural key text sizes would also scroll normal-height panels.
                    heightMeasureSpec = MeasureSpec.makeMeasureSpec(getMinimumHeight(), MeasureSpec.EXACTLY);
                }
                super.onMeasure(widthMeasureSpec, heightMeasureSpec);
            }
        };
        keypad.setOrientation(VERTICAL);
        if (compact) {
            ScrollView scroll = new ScrollView(context);
            scroll.setFillViewport(true);
            scroll.setScrollbarFadingEnabled(false);
            scroll.addView(keypad, new ScrollView.LayoutParams(LayoutParams.MATCH_PARENT,
                    LayoutParams.MATCH_PARENT));
            keypadViewport = scroll;
        } else keypadViewport = keypad;
        content.addView(keypadViewport, new LayoutParams(LayoutParams.MATCH_PARENT, 0, 1f));
        scienceRows = new LinearLayout(context);
        scienceRows.setOrientation(VERTICAL);
        addScienceRow(new String[]{"sin", "cos", "tan", "√"},
                new String[]{"sin(", "cos(", "tan(", "sqrt("},
                new String[]{"사인", "코사인", "탄젠트", "제곱근"});
        addScienceRow(new String[]{"ln", "log", "π", "e"},
                new String[]{"ln(", "log(", "π", "e"},
                new String[]{"자연 로그", "상용 로그", "원주율", "자연 상수"});
        scienceRows.setVisibility(GONE);
        keypad.addView(scienceRows, new LayoutParams(LayoutParams.MATCH_PARENT, 0, 2f));
        addBasicRow(new String[]{"AC", "(", ")", "÷"});
        addBasicRow(new String[]{"7", "8", "9", "×"});
        addBasicRow(new String[]{"4", "5", "6", "−"});
        addBasicRow(new String[]{"1", "2", "3", "+"});
        addBasicRow(new String[]{"±", "0", ".", "="});

        expressionScroll.addOnLayoutChangeListener((v, left, top, right, bottom,
                                                   oldLeft, oldTop, oldRight, oldBottom) -> {
            if (right - left != oldRight - oldLeft || bottom - top != oldBottom - oldTop)
                fitExpression();
        });
        stateListener = this::refresh;
        state.addListener(stateListener);
        refresh();
    }

    /** Call before permanently removing this panel to release its model listener. */
    public void dispose() {
        disposed = true;
        state.removeListener(stateListener);
    }

    public void refresh() {
        if (disposed) return;
        if (Looper.myLooper() != Looper.getMainLooper()) {
            post(this::refresh);
            return;
        }
        String formula = nonNull(state.getExpression());
        expression.setText(formula.isEmpty() ? "0" : formula);
        expression.setContentDescription("계산식 " + (formula.isEmpty() ? "0" : formula));
        String evaluated = nonNull(state.getResult());
        String preview = nonNull(state.getPreview());
        String value = !evaluated.isEmpty() ? evaluated : !preview.isEmpty() ? preview : "0";
        result.setText(value);
        result.setTextColor(evaluated.isEmpty() && !preview.isEmpty() ? LILAC : TEXT);
        result.setContentDescription("계산 결과 " + value);
        String message = nonNull(state.getError());
        error.setText(message);
        error.setContentDescription(message);
        error.setVisibility(message.isEmpty() ? GONE : VISIBLE);
        degreeButton.setText(state.isDegrees() ? "DEG" : "RAD");
        degreeButton.setContentDescription(state.isDegrees()
                ? "현재 각도 단위는 도, 눌러서 라디안으로 변경"
                : "현재 각도 단위는 라디안, 눌러서 도로 변경");
        expressionScroll.post(() -> {
            if (!disposed) {
                fitExpression();
                expressionScroll.fullScroll(View.FOCUS_RIGHT);
            }
        });
    }

    private void toggleScience() {
        scienceVisible = !scienceVisible;
        scienceRows.setVisibility(scienceVisible ? VISIBLE : GONE);
        scienceButton.setSelected(scienceVisible);
        scienceButton.setBackground(buttonBackground(scienceVisible ? OPERATOR : SECONDARY, 10));
        scienceButton.setTextColor(scienceVisible ? LILAC : MUTED);
        scienceButton.setContentDescription(scienceVisible ? "공학 함수 접기" : "공학 함수 펼치기");
        requestLayout();
    }

    @Override protected void onMeasure(int widthMeasureSpec, int heightMeasureSpec) {
        int width = MeasureSpec.getSize(widthMeasureSpec);
        int height = MeasureSpec.getSize(heightMeasureSpec);
        if (MeasureSpec.getMode(heightMeasureSpec) == MeasureSpec.UNSPECIFIED) height = dp(640);
        float fontScale = Math.max(1f, getResources().getConfiguration().fontScale);
        boolean narrow = compact && width < dp(190 * fontScale);
        int toolbarHeight = dp(compact ? (narrow ? 20 : 24) * fontScale : 38);
        if (compact) {
            display.setPadding(dp(8), dp(narrow ? 2 : 5), dp(6), dp(narrow ? 2 : 5));
            display.setMinimumHeight(dp(narrow ? 52 : 64));
            LayoutParams displayParams = (LayoutParams) display.getLayoutParams();
            displayParams.topMargin = dp(narrow ? 3 : 4);
            displayParams.bottomMargin = dp(narrow ? 3 : 4);
        }
        allocate(toolbar, LayoutParams.MATCH_PARENT, toolbarHeight, 0, 0);
        if (compact) {
            // Short landscape overlays scroll the keys instead of clipping their text.
            keypad.setMinimumHeight(dp((scienceVisible ? 7 : 5) * 24 * fontScale));
        }
        boolean landscape = !compact && width >= dp(500) && height <= dp(400);
        int orientation = landscape ? HORIZONTAL : VERTICAL;
        if (content.getOrientation() != orientation) content.setOrientation(orientation);
        if (landscape) {
            allocate(displayColumn, 0, LayoutParams.MATCH_PARENT, 0.95f, 0);
            allocate(keypadViewport, 0, LayoutParams.MATCH_PARENT, 1.55f, dp(12));
            allocate(display, LayoutParams.MATCH_PARENT, 0, 1f, 0);
        } else {
            // A weighted, zero-height display ignores minimumHeight under EXACTLY.
            // Allocate it explicitly before the keypad receives the remaining space.
            int columnExtra = dp(compact ? (narrow ? 6 : 8) : 13 + 34 + 4);
            int available = Math.max(0, height - getPaddingTop() - getPaddingBottom()
                    - toolbarHeight - columnExtra);
            float displayWeight = scienceVisible ? (compact ? 1.5f : 1.7f)
                    : (compact ? 1.75f : 2f);
            int rows = scienceVisible ? 7 : 5;
            int displayMinimum = dp((narrow ? 52 : 64) * (compact ? fontScale : 1));
            if (compact && error.getVisibility() == VISIBLE) {
                android.graphics.Paint.FontMetricsInt metrics = error.getPaint().getFontMetricsInt();
                displayMinimum += metrics.bottom - metrics.top
                        + error.getCompoundPaddingTop() + error.getCompoundPaddingBottom();
            }
            int displayHeight = Math.max(displayMinimum,
                    Math.round(available * displayWeight / (displayWeight + rows)));
            allocate(displayColumn, LayoutParams.MATCH_PARENT, displayHeight + columnExtra, 0, 0);
            allocate(keypadViewport, LayoutParams.MATCH_PARENT, 0, 1f, 0);
            allocate(display, LayoutParams.MATCH_PARENT, displayHeight, 0, 0);
        }
        super.onMeasure(widthMeasureSpec, heightMeasureSpec);
    }

    private void allocate(View view, int width, int height, float weight, int leftMargin) {
        LayoutParams params = (LayoutParams) view.getLayoutParams();
        if (params.width != width || params.height != height || params.weight != weight
                || params.leftMargin != leftMargin) {
            params.width = width;
            params.height = height;
            params.weight = weight;
            params.leftMargin = leftMargin;
            view.setLayoutParams(params);
        }
    }

    private void addScienceRow(String[] labels, String[] inputs, String[] descriptions) {
        LinearLayout row = new LinearLayout(getContext());
        for (int i = 0; i < labels.length; i++) {
            final String input = inputs[i];
            TextView button = makeButton(labels[i], SECONDARY, LILAC, compact ? 18 : 21,
                    descriptions[i], () -> state.input(input));
            row.addView(button, keyParams());
        }
        scienceRows.addView(row, new LayoutParams(LayoutParams.MATCH_PARENT, 0, 1f));
    }

    private void addBasicRow(String[] labels) {
        LinearLayout row = new LinearLayout(getContext());
        for (String label : labels) {
            int background = NUMBER;
            int foreground = TEXT;
            String description = label;
            Runnable action;
            switch (label) {
                case "AC":
                    background = 0xFF403344;
                    foreground = 0xFFFFC5DA;
                    description = "모두 지우기";
                    action = state::clear;
                    break;
                case "±":
                    description = "부호 변경";
                    action = state::toggleSign;
                    break;
                case "=":
                    background = LILAC;
                    foreground = 0xFF201B31;
                    description = "계산하기";
                    action = state::evaluate;
                    break;
                default:
                    action = () -> state.input(label);
                    if ("÷×−+".contains(label)) {
                        background = OPERATOR;
                        foreground = LILAC;
                        if (label.equals("÷")) description = "나누기";
                        if (label.equals("×")) description = "곱하기";
                        if (label.equals("−")) description = "빼기";
                        if (label.equals("+")) description = "더하기";
                    } else if (label.equals("(")) {
                        background = SECONDARY;
                        foreground = LILAC;
                        description = "여는 괄호";
                    } else if (label.equals(")")) {
                        background = SECONDARY;
                        foreground = LILAC;
                        description = "닫는 괄호";
                    } else if (label.equals(".")) {
                        description = "소수점";
                    }
            }
            row.addView(makeButton(label, background, foreground,
                    compact ? 27 : 34, description, action), keyParams());
        }
        keypad.addView(row, new LayoutParams(LayoutParams.MATCH_PARENT, 0, 1f));
    }

    private TextView toolbarButton(String label, String description, Runnable action) {
        return makeButton(label, SECONDARY, MUTED, compact ? 11 : 12, description, action);
    }

    private TextView makeButton(String label, int background, int foreground, int maxTextSize,
                                String description, Runnable action) {
        TextView button = new TextView(getContext());
        button.setText(label);
        button.setGravity(Gravity.CENTER);
        button.setTextColor(foreground);
        button.setTypeface(Typeface.create("sans-serif-medium", Typeface.NORMAL));
        button.setSingleLine(true);
        button.setHorizontallyScrolling(false);
        button.setEllipsize(TextUtils.TruncateAt.END);
        button.setIncludeFontPadding(false);
        button.setPadding(dp(3), dp(compact ? 1 : 2), dp(3), dp(compact ? 1 : 2));
        button.setAutoSizeTextTypeUniformWithConfiguration(Math.min(10, maxTextSize),
                maxTextSize, 1, TypedValue.COMPLEX_UNIT_SP);
        button.setBackground(buttonBackground(background, compact ? 12 : 16));
        button.setContentDescription(description);
        button.setFocusable(true);
        button.setOnClickListener(v -> {
            if (!disposed) {
                v.performHapticFeedback(HapticFeedbackConstants.KEYBOARD_TAP);
                action.run();
            }
        });
        return button;
    }

    private void copyResult() {
        String value = nonNull(state.getResult());
        if (value.isEmpty()) value = nonNull(state.getPreview());
        if (value.isEmpty()) value = nonNull(state.getExpression());
        if (value.isEmpty()) value = "0";
        ClipboardManager clipboard = (ClipboardManager) getContext()
                .getSystemService(Context.CLIPBOARD_SERVICE);
        if (clipboard != null) {
            clipboard.setPrimaryClip(ClipData.newPlainText("계산 결과", value));
            announceForAccessibility("계산 결과를 복사했습니다");
            if (android.os.Build.VERSION.SDK_INT < 33) {
                Toast.makeText(getContext(), "계산 결과를 복사했습니다", Toast.LENGTH_SHORT).show();
            }
        }
    }

    private void fitExpression() {
        int available = expressionScroll.getWidth();
        if (available <= 0) return;
        float maximum = compact ? 20 : 25;
        float minimum = compact ? 14 : 16;
        expression.setTextSize(TypedValue.COMPLEX_UNIT_SP, maximum);
        float lineHeight = expression.getPaint().descent() - expression.getPaint().ascent();
        if (expressionScroll.getHeight() > 0 && lineHeight > expressionScroll.getHeight()) {
            maximum = Math.max(minimum, maximum * expressionScroll.getHeight() / lineHeight);
            expression.setTextSize(TypedValue.COMPLEX_UNIT_SP, maximum);
        }
        float measured = expression.getPaint().measureText(expression.getText().toString());
        if (measured > available) {
            expression.setTextSize(TypedValue.COMPLEX_UNIT_SP,
                    Math.max(minimum, maximum * available / measured));
        }
    }

    private LayoutParams toolbarParams() {
        LayoutParams params = new LayoutParams(0, LayoutParams.MATCH_PARENT, 0.85f);
        params.leftMargin = dp(4);
        return params;
    }

    private LayoutParams utilityParams() {
        LayoutParams params = new LayoutParams(0, LayoutParams.MATCH_PARENT, 0.8f);
        params.rightMargin = dp(5);
        return params;
    }

    private LayoutParams keyParams() {
        LayoutParams params = new LayoutParams(0, LayoutParams.MATCH_PARENT, 1f);
        int gap = dp(compact ? 2 : 3);
        params.setMargins(gap, gap, gap, gap);
        return params;
    }

    private RippleDrawable buttonBackground(int color, int radius) {
        return new RippleDrawable(ColorStateList.valueOf(0x32FFFFFF),
                rounded(color, radius, Color.TRANSPARENT),
                rounded(Color.WHITE, radius, Color.TRANSPARENT));
    }

    private GradientDrawable rounded(int color, int radius, int stroke) {
        GradientDrawable drawable = new GradientDrawable();
        drawable.setColor(color);
        drawable.setCornerRadius(dp(radius));
        if (stroke != Color.TRANSPARENT) drawable.setStroke(dp(1), stroke);
        return drawable;
    }

    private int dp(float value) {
        return Math.round(value * getResources().getDisplayMetrics().density);
    }

    private static String nonNull(String value) {
        return value == null ? "" : value;
    }
}
