package com.floatingcalculator.app;

import static org.junit.Assert.*;

import android.Manifest;
import android.app.AlertDialog;
import android.app.Application;
import android.content.Context;
import android.content.Intent;
import android.content.pm.PackageManager;
import android.os.Looper;
import android.provider.Settings;
import java.lang.reflect.Field;
import org.junit.Before;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.Robolectric;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.RuntimeEnvironment;
import org.robolectric.Shadows;
import org.robolectric.android.controller.ActivityController;
import org.robolectric.annotation.Config;
import org.robolectric.shadows.ShadowAlertDialog;
import org.robolectric.shadows.ShadowSettings;

/** Launch and permission flows; device foreground-service policy still needs a phone. */
@RunWith(RobolectricTestRunner.class)
@Config(sdk = 34, qualifiers = "ko-rKR-w360dp-h800dp-mdpi")
public class MainActivityLaunchTest {
    private Application application;

    @Before public void reset() throws Exception {
        application = RuntimeEnvironment.getApplication();
        application.getSharedPreferences("calculator", Context.MODE_PRIVATE).edit().clear().commit();
        application.getSharedPreferences("floating_window", Context.MODE_PRIVATE).edit().clear().commit();
        Field singleton = CalculatorState.class.getDeclaredField("instance");
        singleton.setAccessible(true);
        singleton.set(null, null);
        ShadowSettings.setCanDrawOverlays(true);
        Shadows.shadowOf(application).grantPermissions(Manifest.permission.POST_NOTIFICATIONS);
    }

    @Test public void launcherStartsFloatingAndWaitsForReadyBeforeHidingActivity() {
        ActivityController<MainActivity> controller = launch();
        try {
            assertShowRequested();
            assertFalse(Shadows.shadowOf(controller.get()).isTaskMovedToBack());
            sendReady();
            assertTrue(Shadows.shadowOf(controller.get()).isTaskMovedToBack());
            assertNull(Shadows.shadowOf(application).getNextStartedService());
        } finally { destroy(controller); }
    }

    @Test public void noOverlayPermissionShowsExplanationOnceAndLaterKeepsFullscreen() {
        ShadowSettings.setCanDrawOverlays(false);
        ActivityController<MainActivity> controller = launch();
        try {
            AlertDialog explanation = ShadowAlertDialog.getLatestAlertDialog();
            assertNotNull(explanation);
            assertTrue(explanation.isShowing());
            assertEquals("다른 앱 위에 계산기 띄우기", Shadows.shadowOf(explanation).getTitle());
            explanation.getButton(AlertDialog.BUTTON_NEGATIVE).performClick();
            Shadows.shadowOf(Looper.getMainLooper()).idle();
            controller.pause().resume();
            assertFalse(explanation.isShowing());
            assertSame(explanation, ShadowAlertDialog.getLatestAlertDialog());
            assertNull(Shadows.shadowOf(application).getNextStartedService());
        } finally { destroy(controller); }
    }

    @Test public void grantingOverlayInSettingsStartsFloatingOnReturn() {
        ShadowSettings.setCanDrawOverlays(false);
        ActivityController<MainActivity> controller = launch();
        try {
            openOverlaySettings();
            controller.pause().stop();
            ShadowSettings.setCanDrawOverlays(true);
            controller.start().resume();
            assertShowRequested();
        } finally { destroy(controller); }
    }

    @Test public void denyingOverlayInSettingsDoesNotLoopOrStartService() {
        ShadowSettings.setCanDrawOverlays(false);
        ActivityController<MainActivity> controller = launch();
        try {
            openOverlaySettings();
            controller.pause().stop().start().resume();
            controller.pause().resume();
            assertNull(Shadows.shadowOf(application).getNextStartedService());
            assertFalse(ShadowAlertDialog.getLatestAlertDialog().isShowing());
        } finally { destroy(controller); }
    }

    @Test public void notificationDenialStillStartsFloatingOnlyOnce() {
        Shadows.shadowOf(application).denyPermissions(Manifest.permission.POST_NOTIFICATIONS);
        ActivityController<MainActivity> controller = launch();
        try {
            assertNull(Shadows.shadowOf(application).getNextStartedService());
            denyNotifications(controller.get());
            assertShowRequested();
            denyNotifications(controller.get());
            assertNull(Shadows.shadowOf(application).getNextStartedService());
        } finally { destroy(controller); }
    }

    @Test public void recreationDoesNotRepeatAutomaticLaunch() {
        ActivityController<MainActivity> controller = launch();
        try {
            assertShowRequested();
            controller.recreate();
            assertNull(Shadows.shadowOf(application).getNextStartedService());
        } finally { destroy(controller); }
    }

    @Test public void notificationRequestSurvivesRecreation() {
        Shadows.shadowOf(application).denyPermissions(Manifest.permission.POST_NOTIFICATIONS);
        ActivityController<MainActivity> controller = launch();
        try {
            assertNull(Shadows.shadowOf(application).getNextStartedService());
            controller.recreate();
            assertNull(Shadows.shadowOf(application).getNextStartedService());
            denyNotifications(controller.get());
            assertShowRequested();
        } finally { destroy(controller); }
    }

    @Test public void fullscreenHistoryAndNotificationIntentsDoNotReopenFloating() {
        Intent[] intents = {
                new Intent(application, MainActivity.class).putExtra("showHistory", false),
                new Intent(application, MainActivity.class).putExtra("showHistory", true),
                new Intent(application, MainActivity.class).putExtra("closeOverlay", true)
        };
        for (Intent intent : intents) {
            ActivityController<MainActivity> controller = Robolectric.buildActivity(MainActivity.class, intent).setup();
            try {
                Shadows.shadowOf(Looper.getMainLooper()).idle();
                assertNull(Shadows.shadowOf(application).getNextStartedService());
                assertFalse(Shadows.shadowOf(controller.get()).isTaskMovedToBack());
            } finally { destroy(controller); }
        }
    }

    @Test public void onlyANewLauncherIntentRepeatsFloatingLaunch() {
        ActivityController<MainActivity> controller = launch();
        try {
            assertShowRequested();
            controller.pause().resume();
            assertNull(Shadows.shadowOf(application).getNextStartedService());
            controller.pause().newIntent(launcherIntent()).resume();
            assertShowRequested();
        } finally { destroy(controller); }
    }

    @Test public void fullscreenIntentCancelsPendingNotificationCallback() {
        Shadows.shadowOf(application).denyPermissions(Manifest.permission.POST_NOTIFICATIONS);
        ActivityController<MainActivity> controller = launch();
        try {
            assertNull(Shadows.shadowOf(application).getNextStartedService());
            controller.pause().newIntent(new Intent(application, MainActivity.class)
                    .putExtra("showHistory", false));
            denyNotifications(controller.get());
            assertNull(Shadows.shadowOf(application).getNextStartedService());
            controller.resume();
            denyNotifications(controller.get());
            assertNull(Shadows.shadowOf(application).getNextStartedService());
        } finally { destroy(controller); }
    }

    @Test public void fullscreenIntentIgnoresALateReadyEvent() {
        ActivityController<MainActivity> controller = launch();
        try {
            assertShowRequested();
            controller.pause().newIntent(new Intent(application, MainActivity.class)
                    .putExtra("closeOverlay", true));
            sendReady();
            assertFalse(Shadows.shadowOf(controller.get()).isTaskMovedToBack());
            controller.resume();
            sendReady();
            assertFalse(Shadows.shadowOf(controller.get()).isTaskMovedToBack());
        } finally { destroy(controller); }
    }

    private ActivityController<MainActivity> launch() {
        return Robolectric.buildActivity(MainActivity.class, launcherIntent()).setup();
    }

    private Intent launcherIntent() {
        return new Intent(application, MainActivity.class).setAction(Intent.ACTION_MAIN)
                .addCategory(Intent.CATEGORY_LAUNCHER);
    }

    private void assertShowRequested() {
        Intent service = Shadows.shadowOf(application).getNextStartedService();
        assertNotNull("Opening the app should request the floating calculator", service);
        assertEquals(FloatingCalculatorService.ACTION_SHOW, service.getAction());
        assertEquals(FloatingCalculatorService.class.getName(), service.getComponent().getClassName());
    }

    private void sendReady() {
        application.sendBroadcast(new Intent(FloatingCalculatorService.ACTION_READY)
                .setPackage(application.getPackageName()), FloatingCalculatorService.EVENT_PERMISSION);
        Shadows.shadowOf(Looper.getMainLooper()).idle();
    }

    private void openOverlaySettings() {
        ShadowAlertDialog.getLatestAlertDialog().getButton(AlertDialog.BUTTON_POSITIVE).performClick();
        Shadows.shadowOf(Looper.getMainLooper()).idle();
        Intent settings = Shadows.shadowOf(application).getNextStartedActivity();
        assertNotNull(settings);
        assertEquals(Settings.ACTION_MANAGE_OVERLAY_PERMISSION, settings.getAction());
    }

    private void denyNotifications(MainActivity activity) {
        activity.onRequestPermissionsResult(10, new String[] {Manifest.permission.POST_NOTIFICATIONS},
                new int[] {PackageManager.PERMISSION_DENIED});
    }

    private void destroy(ActivityController<MainActivity> controller) {
        controller.pause().stop().destroy();
    }
}
