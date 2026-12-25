package com.example

import android.content.Intent
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onAllNodesWithTag
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performScrollToNode
import androidx.test.core.app.ApplicationProvider
import com.example.data.repository.BatteryRepository
import com.example.service.BatteryMonitorService
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Robolectric
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34], qualifiers = "w411dp-h891dp-xhdpi")
class ExampleRobolectricTest {

    @get:Rule
    val composeTestRule = createAndroidComposeRule<MainActivity>()

    private fun dismissOnboardingIfVisible() {
        composeTestRule.waitForIdle()
        val onboardingBtns = composeTestRule.onAllNodesWithTag("finish_onboarding_calculating_btn")
        if (onboardingBtns.fetchSemanticsNodes().isNotEmpty()) {
            val bgBtns = composeTestRule.onAllNodesWithTag("onboarding_bg_settings_btn")
            if (bgBtns.fetchSemanticsNodes().isNotEmpty()) {
                bgBtns[0].performScrollTo().performClick()
                composeTestRule.waitForIdle()
            }
            val usageBtns = composeTestRule.onAllNodesWithTag("onboarding_usage_settings_btn")
            if (usageBtns.fetchSemanticsNodes().isNotEmpty()) {
                usageBtns[0].performScrollTo().performClick()
                composeTestRule.waitForIdle()
            }
            onboardingBtns[0].performClick()
            composeTestRule.waitForIdle()
        }
    }

    @Test
    fun testFirstLaunchCalibratingScreenAndComponents() {
        composeTestRule.waitForIdle()
        val modals = composeTestRule.onAllNodesWithTag("first_launch_calibration_modal")
        if (modals.fetchSemanticsNodes().isNotEmpty()) {
            composeTestRule.onNodeWithTag("first_launch_calibration_modal").assertIsDisplayed()
            // Verify compact permission strip + expanded About Your Battery showcase
            composeTestRule.onNodeWithTag("about_your_battery_hero").performScrollTo().assertIsDisplayed()
            composeTestRule.onNodeWithTag("about_your_battery_specs_card").performScrollTo().assertIsDisplayed()

            val bgBtns = composeTestRule.onAllNodesWithTag("onboarding_bg_settings_btn")
            if (bgBtns.fetchSemanticsNodes().isNotEmpty()) {
                bgBtns[0].performScrollTo().performClick()
                composeTestRule.waitForIdle()
            }
            val usageBtns = composeTestRule.onAllNodesWithTag("onboarding_usage_settings_btn")
            if (usageBtns.fetchSemanticsNodes().isNotEmpty()) {
                usageBtns[0].performScrollTo().performClick()
                composeTestRule.waitForIdle()
            }
            val autoResetBtns = composeTestRule.onAllNodesWithTag("onboarding_auto_reset_btn")
            if (autoResetBtns.fetchSemanticsNodes().isNotEmpty()) {
                autoResetBtns[0].performScrollTo().assertIsDisplayed()
            }
            composeTestRule.onNodeWithTag("finish_onboarding_calculating_btn").performClick()
            composeTestRule.waitForIdle()
        }
        composeTestRule.onNodeWithTag("dashboard_lazy_column").assertIsDisplayed()
        println("TEST_1_FIRST_LAUNCH_AND_COMPONENTS_PASSED")
    }

    @Test
    fun testDashboardTelemetryWattsHealthBarAndDeepSleep() {
        dismissOnboardingIfVisible()

        // Verify AccuBattery 3-mode runtime strip & Electron vitals strip
        composeTestRule.onNodeWithTag("dashboard_runtime_modes_strip").assertIsDisplayed()
        composeTestRule.onNodeWithTag("dashboard_lazy_column")
            .performScrollToNode(hasTestTag("dashboard_vitals_strip"))
        composeTestRule.onNodeWithTag("dashboard_vitals_strip").assertIsDisplayed()

        // Verify all 4 hardware telemetry tiles + Live Charging Curve card
        composeTestRule.onNodeWithTag("dashboard_lazy_column")
            .performScrollToNode(hasTestTag("tile_telemetry_current"))
        composeTestRule.onNodeWithTag("tile_telemetry_current").assertIsDisplayed()
        composeTestRule.onNodeWithTag("dashboard_lazy_column")
            .performScrollToNode(hasTestTag("charging_wattage_curve_card"))
        composeTestRule.onNodeWithTag("charging_wattage_curve_card").assertIsDisplayed()
        composeTestRule.onNodeWithTag("dashboard_lazy_column")
            .performScrollToNode(hasTestTag("tile_telemetry_voltage"))
        composeTestRule.onNodeWithTag("tile_telemetry_voltage").assertIsDisplayed()
        composeTestRule.onNodeWithTag("tile_telemetry_temp").assertIsDisplayed()
        composeTestRule.onNodeWithTag("tile_telemetry_watts").assertIsDisplayed()

        // Verify compact Battery Health Statistics Bar under telemetry
        composeTestRule.onNodeWithTag("dashboard_lazy_column")
            .performScrollToNode(hasTestTag("dashboard_health_card"))
        composeTestRule.onNodeWithTag("dashboard_health_card").assertIsDisplayed()

        // Verify Deep Sleep & Standby section on Dashboard
        composeTestRule.onNodeWithTag("dashboard_lazy_column")
            .performScrollToNode(hasTestTag("deep_sleep_standby_card"))
        composeTestRule.onNodeWithTag("deep_sleep_standby_card").assertIsDisplayed()
        println("TEST_2_DASHBOARD_WATTS_HEALTH_BAR_DEEP_SLEEP_PASSED")
    }

    @Test
    fun testTelemetryTrendDialogAndRecorder() {
        dismissOnboardingIfVisible()

        // Tap Live Current telemetry card to open Live Trend & Recorder dialog
        composeTestRule.onNodeWithTag("dashboard_lazy_column")
            .performScrollToNode(hasTestTag("tile_telemetry_current"))
        composeTestRule.onNodeWithTag("tile_telemetry_current").performClick()
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("telemetry_trend_dialog").assertIsDisplayed()

        // Close trend dialog
        composeTestRule.onNodeWithTag("close_trend_dialog_btn").performClick()
        composeTestRule.waitForIdle()

        // Tap Power (Watts) telemetry card to open Watts Trend & Recorder dialog
        composeTestRule.onNodeWithTag("dashboard_lazy_column")
            .performScrollToNode(hasTestTag("tile_telemetry_watts"))
        composeTestRule.onNodeWithTag("tile_telemetry_watts").performClick()
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("telemetry_trend_dialog").assertIsDisplayed()
        composeTestRule.onNodeWithTag("close_trend_dialog_btn").performClick()
        composeTestRule.waitForIdle()
        println("TEST_3_TELEMETRY_TREND_AND_RECORDER_PASSED")
    }

    @Test
    fun testSettingsBackgroundMonitorAndRefreshIntervals() {
        dismissOnboardingIfVisible()

        // Navigate to Settings tab
        composeTestRule.onNodeWithTag("nav_tab_settings").performClick()
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("settings_screen").assertIsDisplayed()

        // Verify Battery Background Monitor, Auto-Reset toggle, manual reset button & 1-3-5-10s refresh chips
        composeTestRule.onNodeWithTag("bg_service_switch").performScrollTo().assertIsDisplayed()
        composeTestRule.onNodeWithTag("bg_auto_reset_switch").performScrollTo().assertIsDisplayed()
        composeTestRule.onNodeWithTag("manual_bg_reset_btn").performScrollTo().assertIsDisplayed().performClick()
        composeTestRule.onNodeWithTag("refresh_rate_1").performScrollTo().assertIsDisplayed().performClick()
        composeTestRule.onNodeWithTag("refresh_rate_3").performScrollTo().assertIsDisplayed().performClick()
        composeTestRule.onNodeWithTag("refresh_rate_5").performScrollTo().assertIsDisplayed().performClick()
        composeTestRule.onNodeWithTag("refresh_rate_10").performScrollTo().assertIsDisplayed().performClick()

        // Verify wired Diagnostics Bench mode selector and Glass reset confirmation sheet
        composeTestRule.onNodeWithTag("settings_screen")
            .performScrollToNode(hasTestTag("bench_mode_SUPER_CHARGE_65W"))
        composeTestRule.onNodeWithTag("bench_mode_SUPER_CHARGE_65W").performScrollTo().assertIsDisplayed().performClick()
        composeTestRule.onNodeWithTag("bench_mode_LIVE_HARDWARE").performScrollTo().assertIsDisplayed().performClick()

        composeTestRule.onNodeWithTag("settings_screen")
            .performScrollToNode(hasTestTag("settings_reset_calibration_btn"))
        composeTestRule.onNodeWithTag("settings_reset_calibration_btn").performScrollTo().performClick()
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("reset_calibration_confirm_dialog").assertIsDisplayed()
        composeTestRule.waitForIdle()
        println("TEST_4_SETTINGS_BG_MONITOR_AUTO_RESET_AND_REFRESH_PASSED")
    }

    @Test
    fun testBackgroundServiceDeepSleepAndTelemetry() {
        val context = ApplicationProvider.getApplicationContext<android.content.Context>()
        val repo = BatteryRepository.getInstance(context)

        val serviceController = Robolectric.buildService(BatteryMonitorService::class.java)
        serviceController.create().startCommand(0, 1)

        assertTrue("Background service should report running", repo.isBackgroundServiceRunning.value)

        // Simulate screen off -> standby / deep sleep tracking
        repo.onScreenStateChanged(false)
        val snapOff = repo.refreshLiveTelemetry(isScreenInteractive = false)
        assertTrue("Deep sleep percent should be valid", snapOff.deepSleepPercent in 0f..100f)
        assertTrue("Standby drain mA should be non-negative (0 while Calculating…)", snapOff.standbyDrainMa >= 0)

        // Simulate screen on -> resume interactive telemetry
        repo.onScreenStateChanged(true)
        val snapOn = repo.refreshLiveTelemetry(isScreenInteractive = true)
        assertTrue("Voltage mV should be valid", snapOn.voltageMv > 2000)

        serviceController.destroy()
        println("TEST_5_BACKGROUND_SERVICE_DEEP_SLEEP_STANDBY_PASSED")
    }

    @Test
    fun testAppUsageBatteryDrainAnalyzer() {
        dismissOnboardingIfVisible()

        // Navigate to Apps tab
        composeTestRule.onNodeWithTag("nav_tab_apps").performClick()
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("app_usage_screen").assertIsDisplayed()

        // Verify time filter chips (Today, Past 24h, 7 Days), Screen Time Battery Trend card, and drain category chips
        composeTestRule.onNodeWithTag("usage_filter_TODAY").assertIsDisplayed().performClick()
        composeTestRule.onNodeWithTag("usage_filter_LAST_24_HOURS").assertIsDisplayed().performClick()
        composeTestRule.onNodeWithTag("app_usage_screen")
            .performScrollToNode(hasTestTag("app_usage_screen_time_battery_trend_card"))
        composeTestRule.onNodeWithTag("app_usage_screen_time_battery_trend_card").assertIsDisplayed()
        composeTestRule.onNodeWithTag("app_usage_screen")
            .performScrollToNode(hasTestTag("drain_type_filter_ALL_APPS"))
        composeTestRule.onNodeWithTag("drain_type_filter_ALL_APPS").assertIsDisplayed().performClick()
        composeTestRule.onNodeWithTag("drain_type_filter_BACKGROUND_DRAIN").assertIsDisplayed().performClick()
        composeTestRule.onNodeWithTag("drain_type_filter_ALL_APPS").assertIsDisplayed().performClick()
        // Verify slim SOT & Standby summary link card navigates to SOT & Sleep tab
        composeTestRule.onNodeWithTag("app_usage_screen")
            .performScrollToNode(hasTestTag("app_usage_sot_standby_link_card"))
        composeTestRule.onNodeWithTag("app_usage_sot_standby_link_card").assertIsDisplayed().performClick()
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("deep_sleep_screen").assertIsDisplayed()
        println("TEST_7_APP_USAGE_BATTERY_DRAIN_ANALYZER_PASSED")
    }

    @Test
    fun testDeepSleepSectionAndNavigation() {
        dismissOnboardingIfVisible()

        // Navigate to SOT & Sleep tab and verify consolidated SOT Lost, Standby Lost, Power Share Split & tiles
        composeTestRule.onNodeWithTag("nav_tab_deep_sleep").performClick()
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("deep_sleep_screen").assertIsDisplayed()
        composeTestRule.onNodeWithTag("deep_sleep_screen")
            .performScrollToNode(hasTestTag("deep_sleep_sot_standby_card"))
        composeTestRule.onNodeWithTag("deep_sleep_sot_standby_card").assertIsDisplayed()
        composeTestRule.onNodeWithTag("deep_sleep_screen")
            .performScrollToNode(hasTestTag("deep_sleep_tile_duration"))
        composeTestRule.onNodeWithTag("deep_sleep_tile_duration").assertIsDisplayed()
        composeTestRule.onNodeWithTag("deep_sleep_tile_awake").assertIsDisplayed()
        composeTestRule.onNodeWithTag("deep_sleep_screen")
            .performScrollToNode(hasTestTag("deep_sleep_tile_bg_drain"))
        composeTestRule.onNodeWithTag("deep_sleep_tile_bg_drain").assertIsDisplayed()
        println("TEST_8_DEEP_SLEEP_SECTION_PASSED")
    }

    @Test
    fun testHealthScreenAndThemePicker() {
        dismissOnboardingIfVisible()

        // Navigate to Health tab and verify Battery Condition + AccuBattery Wear Guard + 30-day history + calibration button
        composeTestRule.onNodeWithTag("nav_tab_health").performClick()
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("health_screen_list").assertIsDisplayed()
        composeTestRule.onNodeWithTag("health_screen_list")
            .performScrollToNode(hasTestTag("accu_wear_protection_card"))
        composeTestRule.onNodeWithTag("accu_wear_protection_card").assertIsDisplayed()
        composeTestRule.onNodeWithTag("charge_target_chip_80").assertIsDisplayed().performClick()
        composeTestRule.onNodeWithTag("charge_target_chip_85").assertIsDisplayed().performClick()
        composeTestRule.waitForIdle()

        composeTestRule.onNodeWithTag("health_screen_list")
            .performScrollToNode(hasTestTag("historical_health_30d_chart_card"))
        composeTestRule.onNodeWithTag("historical_health_30d_chart_card").assertIsDisplayed()
        composeTestRule.onNodeWithTag("health_screen_list")
            .performScrollToNode(hasTestTag("health_record_charge_btn"))
        composeTestRule.onNodeWithTag("health_record_charge_btn").assertIsDisplayed()

        // Verify Glass Bottom Sheet Theme Picker modal opens and supports both Pure Glass OLED & Cyber Plasma
        composeTestRule.onNodeWithTag("theme_picker_button").performClick()
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("theme_option_pure_glass_oled").assertIsDisplayed()
        composeTestRule.onNodeWithTag("theme_option_cyber_plasma").assertIsDisplayed().performClick()
        composeTestRule.waitForIdle()
        println("TEST_9_HEALTH_SCREEN_AND_THEME_PICKER_PASSED")
    }

    @Test
    fun testApplicationIdMainActivity() {
        val controller = Robolectric.buildActivity(MainActivity::class.java)
        controller.create().start().resume()

        // Verify BatteryChangedBroadcastReceiver parses ACTION_BATTERY_CHANGED intent accurately
        val batteryIntent = Intent(Intent.ACTION_BATTERY_CHANGED).apply {
            putExtra(android.os.BatteryManager.EXTRA_LEVEL, 82)
            putExtra(android.os.BatteryManager.EXTRA_SCALE, 100)
            putExtra(android.os.BatteryManager.EXTRA_VOLTAGE, 4180)
            putExtra(android.os.BatteryManager.EXTRA_TEMPERATURE, 315)
            putExtra(android.os.BatteryManager.EXTRA_STATUS, android.os.BatteryManager.BATTERY_STATUS_CHARGING)
            putExtra(android.os.BatteryManager.EXTRA_PLUGGED, android.os.BatteryManager.BATTERY_PLUGGED_AC)
        }
        val telemetry = com.example.data.telemetry.BatteryChangedBroadcastReceiver.parseIntent(batteryIntent)
        assertTrue(telemetry.levelPercent == 82)
        assertTrue(telemetry.voltageMv == 4180)
        assertTrue(telemetry.temperatureC == 31.5f)
        assertTrue(telemetry.isCharging)

        // Verify 60% charge limit clamping & fastBootPrefs sync persistence
        val context = ApplicationProvider.getApplicationContext<android.content.Context>()
        val repo = BatteryRepository.getInstance(context)
        kotlinx.coroutines.runBlocking {
            repo.updateChargeLimitAlert(60)
        }
        assertTrue("Charge limit 60% should persist without 70% clamp", repo.getInitialUserSettingsSync().chargeLimitAlertPercent == 60)
        println("TEST_6_APPLICATION_ID_MAIN_ACTIVITY_RESUMED_SUCCESSFULLY")
    }

    @Test
    fun testV31ReleaseFeaturesAndSotSleepAccuracy() {
        // 1. BootCompletedReceiver restarts monitor on both boot and package update
        assertTrue(com.example.service.BootCompletedReceiver.shouldRestartMonitor(Intent.ACTION_BOOT_COMPLETED))
        assertTrue(com.example.service.BootCompletedReceiver.shouldRestartMonitor(Intent.ACTION_MY_PACKAGE_REPLACED))
        assertTrue(!com.example.service.BootCompletedReceiver.shouldRestartMonitor(Intent.ACTION_BATTERY_LOW))

        // 2. BatteryLossCalculator returns 0% awake (not 100%) when no standby data exists
        val freshUnplugged = com.example.data.telemetry.LiveBatterySnapshot.default().copy(
            socPercent = 98,
            usedPercentSinceLastCharge = 2,
            realScreenOnTimeMs = 10 * 60_000L,
            realBackgroundTimeMs = 0L,
            deepSleepTimeMs = 0L,
            sessionResetReason = "Since Unplugged"
        )
        val freshLoss = com.example.data.telemetry.BatteryLossCalculator.compute(
            snap = freshUnplugged,
            usageTodayScreenOnMs = 5 * 3_600_000L,
            designCapacityMah = 4500
        )
        assertTrue("Expected 0% deep sleep with no standby data", freshLoss.deepSleepPercent == 0f)
        assertTrue("Expected 0% awake standby with no standby data", freshLoss.awakeStandbyPercent == 0f)
        assertTrue(
            "Expected unplugged session SOT not inflated by Midnight UsageStats",
            freshLoss.effectiveScreenOnMs == 10 * 60_000L
        )

        // 3. Settings About Battery Pulse card opens & dismisses What's New dialog
        dismissOnboardingIfVisible()
        composeTestRule.onNodeWithTag("nav_tab_settings").performClick()
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("settings_screen")
            .performScrollToNode(hasTestTag("settings_about_card"))
        composeTestRule.onNodeWithTag("settings_about_card").assertIsDisplayed()
        composeTestRule.onNodeWithTag("settings_screen")
            .performScrollToNode(hasTestTag("open_whats_new_btn"))
        composeTestRule.onNodeWithTag("open_whats_new_btn").performClick()
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("whats_new_dialog").assertIsDisplayed()
        composeTestRule.onNodeWithTag("close_whats_new_btn").performClick()
        composeTestRule.waitForIdle()
        println("TEST_10_V31_RELEASE_AND_SOT_SLEEP_PASSED")
    }
}
