package com.still.launcher

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.runtime.getValue
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.lifecycleScope
import com.still.launcher.data.BlockReason
import com.still.launcher.data.LaunchDecision
import com.still.launcher.ui.screens.BlockedAppOverlay
import com.still.launcher.ui.theme.StillTheme
import kotlinx.coroutines.launch

/**
 * Full-screen interception activity launched by AppBlockerService whenever a blocked,
 * over-limit, or Focus/Downtime-paused app is opened from notifications or recents.
 */
class BlockedAppActivity : ComponentActivity() {

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()

        val app = application as StillApplication
        val pkg = intent.getStringExtra(EXTRA_PACKAGE_NAME).orEmpty()
        val displayName = intent.getStringExtra(EXTRA_DISPLAY_NAME).orEmpty().ifBlank { pkg }
        val reason = runCatching {
            BlockReason.valueOf(intent.getStringExtra(EXTRA_REASON_NAME).orEmpty())
        }.getOrDefault(BlockReason.ALWAYS_BLOCKED)
        val detail = intent.getStringExtra(EXTRA_DETAIL).orEmpty()
            .ifBlank { "$displayName is currently paused to protect your focus." }
        val allowOverride = intent.getBooleanExtra(EXTRA_ALLOW_OVERRIDE, false)
        val unlockAt = intent.getLongExtra(EXTRA_UNLOCK_AT, -1L).takeIf { it > 0L }

        val decision = LaunchDecision.Block(
            packageName = pkg,
            displayName = displayName,
            reason = reason,
            detail = detail,
            allowOverride = allowOverride,
            unlockAtMillis = unlockAt
        )

        setContent {
            val prefs by app.preferencesStore.preferencesFlow
                .collectAsStateWithLifecycle(initialValue = com.still.launcher.data.LauncherPreferences())

            StillTheme(
                themeMode = prefs.themeMode,
                palette = prefs.palette
            ) {
                BlockedAppOverlay(
                    decision = decision,
                    onGoHome = {
                        app.appRepository.goHome()
                        finish()
                    },
                    onOverride = {
                        lifecycleScope.launch {
                            app.preferencesStore.grantTemporaryAccess(pkg, durationMinutes = 5)
                            app.appRepository.launchApp(pkg)
                            finish()
                        }
                    }
                )
            }
        }
    }

    companion object {
        const val EXTRA_PACKAGE_NAME = "pkg"
        const val EXTRA_DISPLAY_NAME = "display_name"
        const val EXTRA_REASON_NAME = "reason_name"
        const val EXTRA_DETAIL = "detail"
        const val EXTRA_ALLOW_OVERRIDE = "allow_override"
        const val EXTRA_UNLOCK_AT = "unlock_at"
    }
}
