package com.floatingcalculator.app;

import android.app.Notification;
import android.app.NotificationChannel;
import android.app.NotificationManager;
import android.app.PendingIntent;
import android.app.Service;
import android.annotation.SuppressLint;
import android.content.Context;
import android.content.Intent;
import android.content.SharedPreferences;
import android.content.pm.ServiceInfo;
import android.content.res.Configuration;
import android.graphics.Color;
import android.graphics.Insets;
import android.graphics.PixelFormat;
import android.graphics.Point;
import android.graphics.Rect;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.hardware.display.DisplayManager;
import android.os.Build;
import android.os.Handler;
import android.os.IBinder;
import android.os.Looper;
import android.provider.Settings;
import android.view.Display;
import android.view.Gravity;
import android.view.MotionEvent;
import android.view.Surface;
import android.view.View;
import android.view.ViewConfiguration;
import android.view.WindowInsets;
import android.view.WindowManager;
import android.view.WindowMetrics;
import android.widget.LinearLayout;
import android.widget.SeekBar;
import android.widget.TextView;

/** A touchable, user-started application overlay rather than a video PiP activity. */
public final class FloatingCalculatorService extends Service {
    public static final String ACTION_SHOW = "com.floatingcalculator.app.SHOW";
    public static final String ACTION_STOP = "com.floatingcalculator.app.STOP";
    public static final String ACTION_READY = "com.floatingcalculator.app.READY";
    public static final String ACTION_CLOSED = "com.floatingcalculator.app.CLOSED";
    public static final String ACTION_ERROR = "com.floatingcalculator.app.ERROR";
    public static final String EVENT_PERMISSION = "com.floatingcalculator.app.INTERNAL_EVENT";
    private static final String CHANNEL_ID = "floating_calculator";
    private static final int NOTIFICATION_ID = 1001;
    private static final int MIN_WIDTH_DP = 160;
    private static final int MIN_HEIGHT_DP = 280;
    private static volatile boolean running;
    private final Handler handler = new Handler(Looper.getMainLooper());
    private final Rect safeBounds = new Rect();
    private WindowManager windowManager;
    private Context windowContext;
    private WindowManager.LayoutParams windowParams;
    private LinearLayout root;
    private CalculatorPanel panel;
    private TextView collapsedTitle;
    private TextView opacityValue;
    private CalculatorState state;
    private SharedPreferences preferences;
    private boolean attached;
    private boolean collapsed;
    private float preferredWidth;
    private float preferredHeight;
    private float opacity;
    private final Runnable stateListener = this::updateCollapsedText;
    private final Runnable permissionCheck = new Runnable() {
        @Override public void run() {
            if (!Settings.canDrawOverlays(FloatingCalculatorService.this)) {
                reportError("화면 표시 권한이 해제되어 계산기 창을 닫았습니다");
                stopSelf();
            } else handler.postDelayed(this, 1500);
        }
    };

    public static boolean isRunning() { return running; }

    @Override public void onCreate() {
        super.onCreate();
        state = CalculatorState.get(this);
        state.addListener(stateListener);
        preferences = getSharedPreferences("floating_window", MODE_PRIVATE);
        preferredWidth = preferences.getFloat("widthDp", 224);
        preferredHeight = preferences.getFloat("heightDp", 360);
        float savedOpacity = preferences.getFloat("opacity", .85f);
        opacity = Float.isFinite(savedOpacity) ? Math.max(.3f, Math.min(1f, savedOpacity)) : .85f;
        // A window context keeps overlay resources and metrics correct on modern Android.
        windowContext = this;
        if (Build.VERSION.SDK_INT >= 30) {
            Display display = getSystemService(DisplayManager.class).getDisplay(Display.DEFAULT_DISPLAY);
            if (display != null) {
                windowContext = createDisplayContext(display)
                        .createWindowContext(WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY, null);
            }
        }
        windowManager = windowContext.getSystemService(WindowManager.class);
        createNotificationChannel();
    }

    @SuppressLint("RtlHardcoded") // Overlay x/y are physical coordinates; keypad explicitly uses LTR.
    @Override public int onStartCommand(Intent intent, int flags, int startId) {
        if (intent != null && ACTION_STOP.equals(intent.getAction())) {
            stopSelf();
            return START_NOT_STICKY;
        }
        try {
            Notification notification = createNotification();
            if (Build.VERSION.SDK_INT >= 34) {
                startForeground(NOTIFICATION_ID, notification, ServiceInfo.FOREGROUND_SERVICE_TYPE_SPECIAL_USE);
            } else startForeground(NOTIFICATION_ID, notification);
            if (!Settings.canDrawOverlays(this)) {
                reportError("다른 앱 위에 표시 권한을 먼저 허용해 주세요");
                stopSelf();
                return START_NOT_STICKY;
            }
            if (!attached) {
                updateSafeBounds();
                windowParams = new WindowManager.LayoutParams(dp(preferredWidth), dp(preferredHeight),
                        WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY,
                        WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE
                                | WindowManager.LayoutParams.FLAG_NOT_TOUCH_MODAL
                                | WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN,
                        PixelFormat.TRANSLUCENT);
                // Coordinates are physical screen coordinates, independent of language direction.
                windowParams.gravity = Gravity.TOP | Gravity.LEFT;
                // Keep the translucent window's compositor alpha at 1; content alpha is adjustable.
                windowParams.alpha = 1f;
                windowParams.x = preferences.getInt("x", safeBounds.right - dp(preferredWidth) - dp(12));
                windowParams.y = preferences.getInt("y", safeBounds.top + dp(72));
                root = new LinearLayout(windowContext);
                root.setOrientation(LinearLayout.VERTICAL);
                root.setLayoutDirection(View.LAYOUT_DIRECTION_LTR);
                root.setBackground(background(Color.rgb(23, 23, 35), 22));
                root.setClipToOutline(true);
                root.setElevation(dp(10));
                root.setAlpha(opacity);
                buildExpandedContent();
                applyDimensions();
                windowManager.addView(root, windowParams);
                attached = true;
                running = true;
                handler.postDelayed(permissionCheck, 1500);
            } else if (collapsed) {
                collapsed = false;
                buildExpandedContent();
                applyDimensions();
                updateWindow();
            }
            sendBroadcast(new Intent(ACTION_READY).setPackage(getPackageName()), EVENT_PERMISSION);
        } catch (RuntimeException exception) {
            reportError("계산기 창을 열지 못했습니다. 화면 표시 권한을 확인해 주세요");
            stopSelf();
        }
        // Android 15+ does not permit starting a fresh overlay blindly in the background.
        return START_NOT_STICKY;
    }

    private void buildExpandedContent() {
        disposePanel();
        root.removeAllViews();
        collapsedTitle = null;
        LinearLayout header = new LinearLayout(windowContext);
        header.setGravity(Gravity.CENTER_VERTICAL);
        header.setPadding(dp(8), 0, dp(2), 0);
        TextView title = text("⠿  계산기", 13, Color.rgb(210, 198, 237));
        title.setTypeface(Typeface.DEFAULT, Typeface.BOLD);
        title.setSingleLine(true);
        title.setAutoSizeTextTypeUniformWithConfiguration(8, 13, 1, android.util.TypedValue.COMPLEX_UNIT_SP);
        title.setContentDescription("계산기 제목줄, 끌어서 창 이동");
        installDrag(title, false);
        header.addView(title, new LinearLayout.LayoutParams(0, -1, 1));
        header.addView(control("−", "창 접기", this::toggleCollapsed), new LinearLayout.LayoutParams(dp(32), -1));
        header.addView(control("↗", "전체 화면으로 열기", () -> openActivity(false)), new LinearLayout.LayoutParams(dp(32), -1));
        header.addView(control("×", "계산기 창 닫기", this::stopSelf), new LinearLayout.LayoutParams(dp(32), -1));
        root.addView(header, new LinearLayout.LayoutParams(-1, dp(34)));

        panel = new CalculatorPanel(windowContext, state, true, null, () -> openActivity(true));
        LinearLayout.LayoutParams panelLayout = new LinearLayout.LayoutParams(-1, 0, 1);
        panelLayout.leftMargin = dp(3);
        panelLayout.rightMargin = dp(3);
        root.addView(panel, panelLayout);

        LinearLayout footer = new LinearLayout(windowContext);
        footer.setGravity(Gravity.CENTER_VERTICAL);
        footer.setPadding(dp(6), 0, dp(2), 0);
        opacityValue = text(opacityLabel(), 10, Color.rgb(206, 195, 235));
        opacityValue.setGravity(Gravity.CENTER);
        footer.addView(opacityValue, new LinearLayout.LayoutParams(dp(36), -1));
        SeekBar opacitySlider = new SeekBar(windowContext);
        opacitySlider.setMin(30);
        opacitySlider.setMax(100);
        opacitySlider.setProgress(Math.round(opacity * 100));
        opacitySlider.setContentDescription("창 불투명도 조절");
        opacitySlider.setProgressTintList(android.content.res.ColorStateList.valueOf(Color.rgb(202, 187, 255)));
        opacitySlider.setThumbTintList(android.content.res.ColorStateList.valueOf(Color.rgb(202, 187, 255)));
        opacitySlider.setOnSeekBarChangeListener(new SeekBar.OnSeekBarChangeListener() {
            @Override public void onProgressChanged(SeekBar slider, int progress, boolean fromUser) {
                opacity = progress / 100f;
                root.setAlpha(opacity);
                opacityValue.setText(opacityLabel());
                saveWindow();
            }
            @Override public void onStartTrackingTouch(SeekBar slider) { }
            @Override public void onStopTrackingTouch(SeekBar slider) { }
        });
        footer.addView(opacitySlider, new LinearLayout.LayoutParams(0, -1, 1));
        TextView resize = control("↘", "끌어서 창 크기 조절", () -> { });
        installResize(resize);
        footer.addView(resize, new LinearLayout.LayoutParams(dp(32), -1));
        root.addView(footer, new LinearLayout.LayoutParams(-1, dp(28)));
    }

    private void buildCollapsedContent() {
        disposePanel();
        root.removeAllViews();
        LinearLayout row = new LinearLayout(windowContext);
        row.setGravity(Gravity.CENTER_VERTICAL);
        row.setPadding(dp(12), 0, dp(2), 0);
        collapsedTitle = text("", 15, Color.rgb(232, 221, 252));
        collapsedTitle.setMaxLines(1);
        collapsedTitle.setEllipsize(android.text.TextUtils.TruncateAt.END);
        collapsedTitle.setContentDescription("접힌 계산기, 누르면 펼치기, 끌어서 이동");
        collapsedTitle.setOnClickListener(v -> toggleCollapsed());
        installDrag(collapsedTitle, true);
        row.addView(collapsedTitle, new LinearLayout.LayoutParams(0, -1, 1));
        row.addView(control("×", "계산기 창 닫기", this::stopSelf), new LinearLayout.LayoutParams(dp(40), -1));
        root.addView(row, new LinearLayout.LayoutParams(-1, -1));
        updateCollapsedText();
    }

    private void updateCollapsedText() {
        if (collapsedTitle != null) {
            String value = state.getResult();
            if (value.isEmpty()) value = state.getPreview();
            if (value.isEmpty()) value = "계산기";
            collapsedTitle.setText(getString(R.string.collapsed_result, value));
        }
    }

    private void toggleCollapsed() {
        collapsed = !collapsed;
        if (collapsed) buildCollapsedContent(); else buildExpandedContent();
        applyDimensions();
        updateWindow();
    }

    private String opacityLabel() { return Math.round(opacity * 100) + "%"; }

    private void installDrag(View handle, boolean clickToExpand) {
        int slop = ViewConfiguration.get(windowContext).getScaledTouchSlop();
        handle.setOnTouchListener(new View.OnTouchListener() {
            private float downX, downY;
            private int startX, startY;
            private boolean moved;
            @Override public boolean onTouch(View view, MotionEvent event) {
                switch (event.getActionMasked()) {
                    case MotionEvent.ACTION_DOWN:
                        downX = event.getRawX(); downY = event.getRawY();
                        startX = windowParams.x; startY = windowParams.y;
                        moved = false;
                        return true;
                    case MotionEvent.ACTION_MOVE:
                        float deltaX = event.getRawX() - downX, deltaY = event.getRawY() - downY;
                        if (Math.abs(deltaX) > slop || Math.abs(deltaY) > slop) moved = true;
                        if (moved) {
                            windowParams.x = startX + Math.round(deltaX);
                            windowParams.y = startY + Math.round(deltaY);
                            clampPosition();
                            updateWindow();
                        }
                        return true;
                    case MotionEvent.ACTION_UP:
                        saveWindow();
                        if (!moved && clickToExpand) view.performClick();
                        return true;
                    case MotionEvent.ACTION_CANCEL:
                        saveWindow();
                        return true;
                    default: return false;
                }
            }
        });
    }

    private void installResize(View handle) {
        handle.setOnTouchListener(new View.OnTouchListener() {
            private float downX, downY;
            private int initialWidth, initialHeight;
            private boolean moved;
            @Override public boolean onTouch(View view, MotionEvent event) {
                switch (event.getActionMasked()) {
                    case MotionEvent.ACTION_DOWN:
                        downX = event.getRawX(); downY = event.getRawY();
                        initialWidth = windowParams.width; initialHeight = windowParams.height;
                        moved = false;
                        return true;
                    case MotionEvent.ACTION_MOVE:
                        moved = true;
                        int maximumWidth = safeBounds.width();
                        int maximumHeight = safeBounds.height();
                        int width = Math.max(Math.min(minimumWidth(), maximumWidth),
                                Math.min(maximumWidth, initialWidth + Math.round(event.getRawX() - downX)));
                        int height = Math.max(Math.min(minimumHeight(), maximumHeight),
                                Math.min(maximumHeight, initialHeight + Math.round(event.getRawY() - downY)));
                        preferredWidth = width / density();
                        preferredHeight = height / density();
                        applyDimensions();
                        updateWindow();
                        return true;
                    case MotionEvent.ACTION_UP:
                        saveWindow();
                        if (!moved) view.performClick();
                        return true;
                    case MotionEvent.ACTION_CANCEL:
                        saveWindow();
                        return true;
                    default: return false;
                }
            }
        });
    }

    private int minimumWidth() {
        return dp(MIN_WIDTH_DP * Math.max(1f, getResources().getConfiguration().fontScale));
    }

    private int minimumHeight() {
        // Header/footer stay fixed; reserve readable panel space including an error line.
        return dp(62 + (MIN_HEIGHT_DP - 62) * Math.max(1f, getResources().getConfiguration().fontScale));
    }

    private void applyDimensions() {
        windowParams.width = Math.min(safeBounds.width(), collapsed ? dp(190) : Math.max(minimumWidth(), dp(preferredWidth)));
        windowParams.height = Math.min(safeBounds.height(), collapsed ? dp(54) : Math.max(minimumHeight(), dp(preferredHeight)));
        clampPosition();
    }

    private void clampPosition() {
        windowParams.x = Math.max(safeBounds.left, Math.min(windowParams.x, safeBounds.right - windowParams.width));
        windowParams.y = Math.max(safeBounds.top, Math.min(windowParams.y, safeBounds.bottom - windowParams.height));
    }

    private void updateWindow() {
        if (!attached) return;
        try { windowManager.updateViewLayout(root, windowParams); }
        catch (RuntimeException exception) {
            reportError("화면 표시 권한이 변경되어 창을 닫았습니다");
            stopSelf();
        }
    }

    @SuppressWarnings("deprecation")
    private void updateSafeBounds() {
        if (Build.VERSION.SDK_INT >= 30) {
            WindowMetrics metrics = windowManager.getMaximumWindowMetrics();
            Rect bounds = metrics.getBounds();
            Insets bars = metrics.getWindowInsets().getInsetsIgnoringVisibility(
                    WindowInsets.Type.systemBars() | WindowInsets.Type.displayCutout());
            safeBounds.set(bounds.left + bars.left, bounds.top + bars.top,
                    bounds.right - bars.right, bounds.bottom - bars.bottom);
        } else {
            Point size = new Point();
            Point usable = new Point();
            Display display = windowManager.getDefaultDisplay();
            display.getRealSize(size);
            display.getSize(usable);
            int status = systemDimension("status_bar_height");
            int sideNavigation = Math.max(0, size.x - usable.x);
            int bottomNavigation = Math.max(0, size.y - usable.y);
            boolean onLeft = sideNavigation > 0 && display.getRotation() == Surface.ROTATION_270;
            safeBounds.set(onLeft ? sideNavigation : 0, status,
                    size.x - (onLeft ? 0 : sideNavigation), size.y - bottomNavigation);
        }
        int margin = dp(4);
        if (safeBounds.width() > margin * 2 && safeBounds.height() > margin * 2) safeBounds.inset(margin, margin);
    }

    // Only used for the API 26-29 fallback; these framework dimensions have no public R IDs.
    @SuppressLint("DiscouragedApi")
    private int systemDimension(String name) {
        int resource = getResources().getIdentifier(name, "dimen", "android");
        return resource == 0 ? 0 : getResources().getDimensionPixelSize(resource);
    }

    @Override public void onConfigurationChanged(Configuration configuration) {
        super.onConfigurationChanged(configuration);
        if (!attached) return;
        updateSafeBounds();
        root.setBackground(background(Color.rgb(23, 23, 35), 22));
        root.setElevation(dp(10));
        if (collapsed) buildCollapsedContent(); else buildExpandedContent();
        applyDimensions();
        updateWindow();
    }

    private void saveWindow() {
        if (windowParams == null) return;
        preferences.edit().putInt("x", windowParams.x).putInt("y", windowParams.y)
                .putFloat("widthDp", preferredWidth).putFloat("heightDp", preferredHeight)
                .putFloat("opacity", opacity).apply();
    }

    private void openActivity(boolean history) {
        Intent intent = new Intent(this, MainActivity.class)
                .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_SINGLE_TOP)
                .putExtra("showHistory", history);
        try { startActivity(intent); stopSelf(); }
        catch (RuntimeException exception) { reportError("전체 화면을 열지 못했습니다. 앱 아이콘을 눌러 열어 주세요"); }
    }

    private void createNotificationChannel() {
        NotificationChannel channel = new NotificationChannel(CHANNEL_ID, "플로팅 계산기 실행", NotificationManager.IMPORTANCE_LOW);
        channel.setDescription("계산기 창이 열려 있는 동안 표시되는 알림");
        channel.setShowBadge(false);
        getSystemService(NotificationManager.class).createNotificationChannel(channel);
    }

    private Notification createNotification() {
        PendingIntent open = PendingIntent.getActivity(this, 0,
                new Intent(this, MainActivity.class).putExtra("closeOverlay", true)
                        .addFlags(Intent.FLAG_ACTIVITY_SINGLE_TOP),
                PendingIntent.FLAG_UPDATE_CURRENT | PendingIntent.FLAG_IMMUTABLE);
        PendingIntent close = PendingIntent.getService(this, 1,
                new Intent(this, FloatingCalculatorService.class).setAction(ACTION_STOP),
                PendingIntent.FLAG_UPDATE_CURRENT | PendingIntent.FLAG_IMMUTABLE);
        return new Notification.Builder(this, CHANNEL_ID)
                .setSmallIcon(R.drawable.ic_notification)
                .setContentTitle("계산기 창 실행 중")
                .setContentText("눌러서 전체 화면 · 창의 × 또는 종료로 닫기")
                .setContentIntent(open)
                .addAction(new Notification.Action.Builder(null, "창 종료", close).build())
                .setOngoing(true).setOnlyAlertOnce(true)
                .setCategory(Notification.CATEGORY_SERVICE).build();
    }

    private void reportError(String message) {
        sendBroadcast(new Intent(ACTION_ERROR).setPackage(getPackageName()).putExtra("message", message), EVENT_PERMISSION);
    }

    private void disposePanel() {
        if (panel != null) { panel.dispose(); panel = null; }
    }

    @Override public void onDestroy() {
        handler.removeCallbacksAndMessages(null);
        saveWindow();
        disposePanel();
        state.removeListener(stateListener);
        if (attached) {
            try { windowManager.removeViewImmediate(root); }
            catch (RuntimeException ignored) { }
            attached = false;
        }
        running = false;
        stopForeground(STOP_FOREGROUND_REMOVE);
        sendBroadcast(new Intent(ACTION_CLOSED).setPackage(getPackageName()), EVENT_PERMISSION);
        super.onDestroy();
    }

    @Override public IBinder onBind(Intent intent) { return null; }
    private float density() { return windowContext.getResources().getDisplayMetrics().density; }
    private int dp(float value) { return Math.round(value * density()); }
    private TextView text(String value, float size, int color) {
        TextView view = new TextView(windowContext);
        view.setText(value);
        view.setTextSize(size);
        view.setTextColor(color);
        view.setGravity(Gravity.CENTER_VERTICAL);
        view.setIncludeFontPadding(false);
        return view;
    }
    private TextView control(String value, String description, Runnable action) {
        TextView view = text(value, 22, Color.rgb(206, 195, 235));
        view.setGravity(Gravity.CENTER);
        view.setContentDescription(description);
        view.setBackground(new android.graphics.drawable.RippleDrawable(
                android.content.res.ColorStateList.valueOf(Color.argb(48, 210, 190, 255)), null,
                background(Color.WHITE, 12)));
        view.setOnClickListener(v -> action.run());
        return view;
    }
    private GradientDrawable background(int color, float radius) {
        GradientDrawable drawable = new GradientDrawable();
        drawable.setColor(color);
        drawable.setCornerRadius(dp(radius));
        drawable.setStroke(dp(1), Color.rgb(57, 50, 75));
        return drawable;
    }
}
