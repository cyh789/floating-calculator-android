package com.floatingcalculator.app;

import android.Manifest;
import android.annotation.SuppressLint;
import android.app.Activity;
import android.app.AlertDialog;
import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;
import android.content.IntentFilter;
import android.content.pm.PackageManager;
import android.content.res.Configuration;
import android.graphics.Color;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.net.Uri;
import android.os.Build;
import android.os.Bundle;
import android.provider.Settings;
import android.view.Gravity;
import android.view.View;
import android.view.WindowInsets;
import android.widget.Button;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;
import android.widget.Toast;
import java.util.List;

public final class MainActivity extends Activity {
    private static final int NOTIFICATION_REQUEST = 10;
    private CalculatorState state;
    private CalculatorPanel panel;
    private TextView permissionStatus;
    private Button stopButton;
    private boolean pendingPermission;
    private boolean pendingNotification;
    private boolean launchIntentPending;
    private boolean awaitingWindow;
    private boolean receiverRegistered;
    private final BroadcastReceiver windowReceiver = new BroadcastReceiver() {
        @Override public void onReceive(Context context, Intent intent) {
            updateStatus();
            if (FloatingCalculatorService.ACTION_READY.equals(intent.getAction()) && awaitingWindow) {
                awaitingWindow = false;
                moveTaskToBack(true);
            } else if (FloatingCalculatorService.ACTION_ERROR.equals(intent.getAction())) {
                awaitingWindow = false;
                Toast.makeText(MainActivity.this, intent.getStringExtra("message"), Toast.LENGTH_LONG).show();
            } else if (FloatingCalculatorService.ACTION_CLOSED.equals(intent.getAction())) {
                awaitingWindow = false;
            }
        }
    };

    @Override protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        state = CalculatorState.get(this);
        pendingPermission = savedInstanceState != null && savedInstanceState.getBoolean("pendingPermission");
        pendingNotification = savedInstanceState != null && savedInstanceState.getBoolean("pendingNotification");
        awaitingWindow = savedInstanceState != null && savedInstanceState.getBoolean("awaitingWindow");
        launchIntentPending = savedInstanceState == null || savedInstanceState.getBoolean("launchIntentPending");
        createContent();
    }

    private void createContent() {
        LinearLayout root = new LinearLayout(this);
        root.setOrientation(LinearLayout.VERTICAL);
        root.setBackgroundColor(Color.rgb(17, 18, 27));
        root.setPadding(dp(12), 0, dp(12), 0);
        // Target 36 uses edge-to-edge; protect both controls and keypad from system bars.
        root.setOnApplyWindowInsetsListener((view, insets) -> {
            if (Build.VERSION.SDK_INT >= 30) {
                android.graphics.Insets safe = insets.getInsets(WindowInsets.Type.systemBars() | WindowInsets.Type.displayCutout());
                view.setPadding(dp(12) + safe.left, safe.top + dp(8), dp(12) + safe.right, safe.bottom + dp(8));
            } else {
                view.setPadding(dp(12) + insets.getSystemWindowInsetLeft(), insets.getSystemWindowInsetTop() + dp(8),
                        dp(12) + insets.getSystemWindowInsetRight(), insets.getSystemWindowInsetBottom() + dp(8));
            }
            return insets;
        });

        LinearLayout header = new LinearLayout(this);
        header.setGravity(Gravity.CENTER_VERTICAL);
        TextView brand = text("플로팅 계산기", 18, Color.rgb(236, 233, 245));
        brand.setTypeface(Typeface.DEFAULT, Typeface.BOLD);
        header.addView(brand, new LinearLayout.LayoutParams(0, dp(38), 1));
        Button help = button("사용법", Color.rgb(40, 39, 57));
        help.setContentDescription("플로팅 계산기 사용법");
        help.setOnClickListener(v -> showHelp());
        header.addView(help, new LinearLayout.LayoutParams(dp(76), dp(38)));
        root.addView(header);

        LinearLayout card = new LinearLayout(this);
        card.setOrientation(LinearLayout.HORIZONTAL);
        card.setGravity(Gravity.CENTER_VERTICAL);
        card.setPadding(dp(12), dp(7), dp(7), dp(7));
        card.setBackground(rounded(Color.rgb(30, 29, 44), 16));
        permissionStatus = text("", 12, Color.rgb(201, 192, 220));
        permissionStatus.setMaxLines(2);
        card.addView(permissionStatus, new LinearLayout.LayoutParams(0, dp(42), 1));
        stopButton = button("창 닫기", Color.rgb(52, 43, 57));
        stopButton.setOnClickListener(v -> {
            stopService(new Intent(this, FloatingCalculatorService.class));
            updateStatus();
        });
        card.addView(stopButton, new LinearLayout.LayoutParams(dp(78), dp(40)));
        LinearLayout.LayoutParams cardLayout = new LinearLayout.LayoutParams(-1, -2);
        cardLayout.topMargin = dp(8);
        cardLayout.bottomMargin = dp(6);
        root.addView(card, cardLayout);
        if (getResources().getConfiguration().orientation == Configuration.ORIENTATION_LANDSCAPE) {
            card.setVisibility(View.GONE);
        }

        panel = new CalculatorPanel(this, state, false, this::requestFloatingWindow, this::showHistory);
        root.addView(panel, new LinearLayout.LayoutParams(-1, 0, 1));
        setContentView(root);
        root.requestApplyInsets();
    }

    // API 26-32 have no NOT_EXPORTED flag; our signature permission authenticates the sender.
    @SuppressLint("UnspecifiedRegisterReceiverFlag")
    @Override protected void onStart() {
        super.onStart();
        IntentFilter filter = new IntentFilter();
        filter.addAction(FloatingCalculatorService.ACTION_READY);
        filter.addAction(FloatingCalculatorService.ACTION_CLOSED);
        filter.addAction(FloatingCalculatorService.ACTION_ERROR);
        if (Build.VERSION.SDK_INT >= 33) registerReceiver(windowReceiver, filter,
                FloatingCalculatorService.EVENT_PERMISSION, null, Context.RECEIVER_NOT_EXPORTED);
        else registerReceiver(windowReceiver, filter, FloatingCalculatorService.EVENT_PERMISSION, null);
        receiverRegistered = true;
    }

    @Override protected void onResume() {
        super.onResume();
        updateStatus();
        panel.refresh();
        // Start only after onStart registered the READY/ERROR receiver and this activity is visible.
        if (launchIntentPending) {
            launchIntentPending = false;
            handleIntent(getIntent());
        }
        if (awaitingWindow && FloatingCalculatorService.isRunning()) {
            awaitingWindow = false;
            moveTaskToBack(true);
        }
        if (pendingPermission) {
            pendingPermission = false;
            if (Settings.canDrawOverlays(this)) requestNotificationsThenStart();
            else Toast.makeText(this, "‘플로팅 계산기’의 다른 앱 위에 표시 권한을 켜 주세요", Toast.LENGTH_LONG).show();
        }
    }

    @Override protected void onStop() {
        if (receiverRegistered) {
            unregisterReceiver(windowReceiver);
            receiverRegistered = false;
        }
        super.onStop();
    }

    @Override protected void onDestroy() {
        if (panel != null) panel.dispose();
        super.onDestroy();
    }

    @Override protected void onSaveInstanceState(Bundle outState) {
        outState.putBoolean("pendingPermission", pendingPermission);
        outState.putBoolean("pendingNotification", pendingNotification);
        outState.putBoolean("awaitingWindow", awaitingWindow);
        outState.putBoolean("launchIntentPending", launchIntentPending);
        super.onSaveInstanceState(outState);
    }

    @Override protected void onNewIntent(Intent intent) {
        super.onNewIntent(intent);
        setIntent(intent);
        // Cancel before onResume: an old permission callback or READY event can arrive first.
        if (isFullscreenIntent(intent)) cancelFloatingRequest();
        launchIntentPending = true;
    }

    private boolean isFullscreenIntent(Intent intent) {
        return intent.getBooleanExtra("closeOverlay", false) || intent.hasExtra("showHistory");
    }

    private void cancelFloatingRequest() {
        pendingPermission = false;
        pendingNotification = false;
        awaitingWindow = false;
    }

    private void handleIntent(Intent intent) {
        boolean closeOverlay = intent.getBooleanExtra("closeOverlay", false);
        boolean history = intent.getBooleanExtra("showHistory", false);
        // The overlay's fullscreen button deliberately sends showHistory=false.
        if (isFullscreenIntent(intent)) {
            cancelFloatingRequest();
            if (closeOverlay) stopService(new Intent(this, FloatingCalculatorService.class));
            intent.removeExtra("closeOverlay");
            intent.removeExtra("showHistory");
            if (history) getWindow().getDecorView().post(this::showHistory);
        } else if (!pendingPermission && !pendingNotification) {
            awaitingWindow = false;
            requestFloatingWindow();
        }
    }

    private void requestFloatingWindow() {
        if (!Settings.canDrawOverlays(this)) {
            new AlertDialog.Builder(this)
                    .setTitle("다른 앱 위에 계산기 띄우기")
                    .setMessage("작은 계산기 창을 사용하려면 ‘다른 앱 위에 표시’ 권한이 필요합니다. 다음 설정 화면에서 ‘플로팅 계산기’를 선택하고 권한을 켜 주세요.")
                    .setPositiveButton("설정 열기", (dialog, which) -> {
                        pendingPermission = true;
                        try {
                            startActivity(new Intent(Settings.ACTION_MANAGE_OVERLAY_PERMISSION,
                                    Uri.parse("package:" + getPackageName())));
                        } catch (android.content.ActivityNotFoundException exception) {
                            pendingPermission = false;
                            Toast.makeText(this, "설정 → 앱 → 특별한 앱 접근 → 다른 앱 위에 표시에서 허용해 주세요", Toast.LENGTH_LONG).show();
                        }
                    })
                    .setNegativeButton("나중에", null)
                    .show();
        } else requestNotificationsThenStart();
    }

    private void requestNotificationsThenStart() {
        if (pendingNotification) return;
        if (Build.VERSION.SDK_INT >= 33 && checkSelfPermission(Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED
                && !getPreferences(MODE_PRIVATE).getBoolean("notificationRequested", false)) {
            getPreferences(MODE_PRIVATE).edit().putBoolean("notificationRequested", true).apply();
            pendingNotification = true;
            requestPermissions(new String[] { Manifest.permission.POST_NOTIFICATIONS }, NOTIFICATION_REQUEST);
        } else startFloatingWindow();
    }

    @Override public void onRequestPermissionsResult(int requestCode, String[] permissions, int[] grantResults) {
        super.onRequestPermissionsResult(requestCode, permissions, grantResults);
        if (requestCode == NOTIFICATION_REQUEST && pendingNotification) {
            pendingNotification = false;
            startFloatingWindow();
        }
    }

    private void startFloatingWindow() {
        if (!Settings.canDrawOverlays(this)) return;
        awaitingWindow = true;
        try {
            startForegroundService(new Intent(this, FloatingCalculatorService.class)
                    .setAction(FloatingCalculatorService.ACTION_SHOW));
        } catch (RuntimeException exception) {
            awaitingWindow = false;
            Toast.makeText(this, "창을 열지 못했습니다. 앱을 다시 열고 권한을 확인해 주세요", Toast.LENGTH_LONG).show();
        }
    }

    private void updateStatus() {
        boolean running = FloatingCalculatorService.isRunning();
        permissionStatus.setText(running ? "작은 계산기 창이 열려 있어요\n알림 또는 ×로 닫을 수 있어요"
                : Settings.canDrawOverlays(this) ? "창모드 준비 완료\n‘플로팅 열기’를 눌러 시작하세요"
                : "다른 화면을 보며 계산하세요\n첫 실행 시 화면 표시 권한이 필요해요");
        stopButton.setVisibility(running ? View.VISIBLE : View.GONE);
    }

    private void showHistory() {
        List<CalculatorState.HistoryEntry> entries = state.getHistory();
        if (entries.isEmpty()) {
            new AlertDialog.Builder(this).setTitle("계산 기록").setMessage("계산 후 =를 누르면 최근 50개 기록이 여기에 저장됩니다.")
                    .setPositiveButton("확인", null).show();
            return;
        }
        ScrollView scroll = new ScrollView(this);
        LinearLayout list = new LinearLayout(this);
        list.setOrientation(LinearLayout.VERTICAL);
        list.setPadding(dp(20), dp(8), dp(20), dp(8));
        scroll.addView(list);
        AlertDialog dialog = new AlertDialog.Builder(this).setTitle("계산 기록 · 최근 " + entries.size() + "개")
                .setView(scroll).setPositiveButton("닫기", null)
                .setNeutralButton("기록 삭제", (ignored, which) -> state.clearHistory()).create();
        for (CalculatorState.HistoryEntry entry : entries) {
            TextView row = text(entry.expression + "\n= " + entry.result, 17, Color.rgb(230, 224, 244));
            row.setPadding(dp(8), dp(14), dp(8), dp(14));
            row.setContentDescription(entry.expression + " 결과 " + entry.result + ", 눌러서 다시 사용");
            row.setBackground(rounded(Color.rgb(41, 39, 57), 12));
            row.setOnClickListener(v -> { state.restore(entry); dialog.dismiss(); });
            LinearLayout.LayoutParams rowLayout = new LinearLayout.LayoutParams(-1, -2);
            rowLayout.bottomMargin = dp(8);
            list.addView(row, rowLayout);
        }
        dialog.show();
    }

    private void showHelp() {
        new AlertDialog.Builder(this).setTitle("작은 창 사용법")
                .setMessage("1. 앱을 열면 작은 계산기 창이 기본으로 열립니다. 처음에는 ‘다른 앱 위에 표시’ 권한을 허용하세요.\n2. 계산기 제목줄을 끌어 위치를 옮기세요.\n3. 오른쪽 아래 ↘를 끌어 창을 더 작게 줄이거나 키우세요.\n4. 하단 슬라이더로 불투명도를 30~100% 조절하세요. 낮출수록 뒤 화면이 잘 보입니다.\n5. −는 접기, ↗는 전체 화면, ×는 종료입니다.\n\n작은 창에서는 %와 거듭제곱 버튼을 제외했습니다. 필요하면 ↗ 전체 화면에서 사용하세요. 전체 화면에서는 ‘플로팅 열기’로 작은 창에 돌아갑니다. 접힌 창은 누르면 다시 펼쳐집니다. 크기와 불투명도는 저장되며 기록은 기기에만 저장됩니다.\n\n일부 보안 화면에서는 Android가 작은 창을 숨길 수 있습니다.")
                .setPositiveButton("확인", null).show();
    }

    private int dp(float value) { return Math.round(value * getResources().getDisplayMetrics().density); }
    private TextView text(String value, float size, int color) {
        TextView view = new TextView(this);
        view.setText(value);
        view.setTextSize(size);
        view.setTextColor(color);
        view.setGravity(Gravity.CENTER_VERTICAL);
        return view;
    }
    private Button button(String value, int color) {
        Button button = new Button(this);
        button.setText(value);
        button.setAllCaps(false);
        button.setTextSize(12);
        button.setTextColor(Color.rgb(232, 224, 245));
        button.setMinHeight(0);
        button.setMinimumHeight(0);
        button.setMinWidth(0);
        button.setMinimumWidth(0);
        button.setPadding(dp(8), 0, dp(8), 0);
        button.setBackground(rounded(color, 12));
        return button;
    }
    private GradientDrawable rounded(int color, float radius) {
        GradientDrawable drawable = new GradientDrawable();
        drawable.setColor(color);
        drawable.setCornerRadius(dp(radius));
        return drawable;
    }
}
