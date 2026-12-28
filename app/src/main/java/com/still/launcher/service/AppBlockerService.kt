package com.still.launcher.service

import android.accessibilityservice.AccessibilityService
import android.content.Intent
import android.view.accessibility.AccessibilityEvent
import com.still.launcher.BlockedAppActivity
import com.still.launcher.StillApplication
import com.still.launcher.data.LaunchDecision
import com.still.launcher.data.LauncherPreferences
import com.still.launcher.util.BlockPolicyEngine
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.launch

/**
 * Lightweight, privacy-first AccessibilityService that observes ONLY the foreground
 * package name (no window content is ever retrieved) so blocked apps, daily limits,
 * Focus Sessions, and Downtime are enforced even if opened from notifications or recents.
 */
class AppBlockerService : AccessibilityService() {

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Default)

    @Volatile
    private var latestPreferences: LauncherPreferences = LauncherPreferences()

    @Volatile
    private var homeLauncherPackages: Set<String> = emptySet()

    private var lastInterceptedPackage: String? = null
    private var lastInterceptEpoch: Long = 0L

    override fun onCreate() {
        super.onCreate()
        val app = application as? StillApplication ?: return
        homeLauncherPackages = app.appRepository.getInstalledHomeLauncherPackages()
        scope.launch {
            app.preferencesStore.preferencesFlow.collectLatest { prefs ->
                latestPreferences = prefs
            }
        }
    }

    override fun onAccessibilityEvent(event: AccessibilityEvent?) {
        if (event == null || event.eventType != AccessibilityEvent.TYPE_WINDOW_STATE_CHANGED) return
        val pkg = event.packageName?.toString() ?: return

        val ownPkg = packageName
        val safeLaunchers = homeLauncherPackages
        if (pkg == ownPkg || BlockPolicyEngine.isAlwaysSafePackage(pkg, ownPkg, safeLaunchers)) {
            if (pkg != ownPkg) {
                lastInterceptedPackage = null
            }
            return
        }

        val now = System.currentTimeMillis()
        if (pkg == lastInterceptedPackage && now - lastInterceptEpoch < 1_500L) return

        val app = application as? StillApplication ?: return
        val prefs = latestPreferences
        val rule = prefs.rules[pkg]
        val needsCheck = rule?.isBlocked == true ||
            (rule?.dailyLimitMinutes ?: 0) > 0 ||
            prefs.focusSession.isActive(now) ||
            com.still.launcher.util.FocusScheduleEngine.activeBlockAt(prefs.scheduledFocusBlocks, now) != null ||
            BlockPolicyEngine.isDowntimeActive(prefs.downtime, now)

        if (!needsCheck) return

        val usage = app.usageStatsRepository.getTodayUsageForPackage(pkg)
        val displayName = rule?.alias?.takeIf { it.isNotBlank() } ?: app.appRepository.getAppLabel(pkg)

        val decision = BlockPolicyEngine.evaluate(
            packageName = pkg,
            displayName = displayName,
            preferences = prefs,
            usedTodayMillis = usage.totalTimeMillis,
            opensToday = usage.openCount,
            nowMillis = now,
            ownPackageName = ownPkg,
            extraSafePackages = safeLaunchers
        )

        if (decision is LaunchDecision.Block) {
            lastInterceptedPackage = pkg
            lastInterceptEpoch = now
            val intent = Intent(this, BlockedAppActivity::class.java).apply {
                addFlags(
                    Intent.FLAG_ACTIVITY_NEW_TASK or
                        Intent.FLAG_ACTIVITY_CLEAR_TOP or
                        Intent.FLAG_ACTIVITY_SINGLE_TOP
                )
                putExtra(BlockedAppActivity.EXTRA_PACKAGE_NAME, decision.packageName)
                putExtra(BlockedAppActivity.EXTRA_DISPLAY_NAME, decision.displayName)
                putExtra(BlockedAppActivity.EXTRA_REASON_NAME, decision.reason.name)
                putExtra(BlockedAppActivity.EXTRA_DETAIL, decision.detail)
                putExtra(BlockedAppActivity.EXTRA_ALLOW_OVERRIDE, decision.allowOverride)
                putExtra(BlockedAppActivity.EXTRA_UNLOCK_AT, decision.unlockAtMillis ?: -1L)
            }
            startActivity(intent)
        }
    }

    override fun onInterrupt() {
        // Nothing to release
    }

    override fun onDestroy() {
        scope.cancel()
        super.onDestroy()
    }
}
