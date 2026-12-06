package com.aistudio.netgate.ui.components

import android.content.Context
import android.telephony.TelephonyManager
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.aistudio.netgate.data.network.SpeedTestPhase
import com.aistudio.netgate.data.network.SpeedTestState
import java.util.Locale

/**
 * Speed Test & Game Latency coordinator in Cyber Slate frosted-glass card style.
 * Fits OnePlus 10 Pro (~412dp) with clean card geometry and real live probes.
 */
@Composable
fun SpeedTestContent(
    state: SpeedTestState,
    activeNetworkLabel: String,
    onStartTest: () -> Unit,
    onStopTest: () -> Unit,
    onRunVideoTest: () -> Unit = {},
    bottomPadding: Dp = rememberBottomNavClearancePadding(),
    modifier: Modifier = Modifier
) {
    val animatedProgress by animateFloatAsState(
        targetValue = state.progress.coerceIn(0f, 1f),
        animationSpec = spring(stiffness = Spring.StiffnessLow),
        label = "speedTestProgress"
    )

    val displayedMbps = when (state.phase) {
        SpeedTestPhase.DOWNLOAD,
        SpeedTestPhase.UPLOAD,
        SpeedTestPhase.VIDEO_PLAYBACK -> state.liveSpeedMbps
        SpeedTestPhase.COMPLETED -> state.downloadMbps ?: 0.0
        else -> 0.0
    }

    val currentCountry = rememberCurrentCountryLabel()
    val connectionLabel = if (state.testedNetworkLabel.isNotEmpty() && state.phase != SpeedTestPhase.IDLE) {
        state.testedNetworkLabel
    } else {
        activeNetworkLabel
    }

    BoxWithConstraints(
        modifier = modifier
            .fillMaxSize()
            .testTag("speed_test_sheet")
    ) {
        val isWide = maxWidth >= 800.dp

        if (isWide) {
            Row(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(horizontal = 20.dp, vertical = 10.dp),
                horizontalArrangement = Arrangement.spacedBy(20.dp),
                verticalAlignment = Alignment.Top
            ) {
                Column(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxHeight()
                        .verticalScroll(rememberScrollState())
                        .padding(bottom = 24.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    SpeedTestHeroCard(
                        state = state,
                        displayedMbps = displayedMbps,
                        animatedProgress = animatedProgress,
                        networkLabel = connectionLabel,
                        countryLabel = currentCountry,
                        onStartTest = onStartTest,
                        onStopTest = onStopTest
                    )
                    SpeedTestMetricsBarCard(state = state)
                }

                Column(
                    modifier = Modifier
                        .weight(1f)
                        .verticalScroll(rememberScrollState())
                        .padding(bottom = 24.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    SpeedTestErrorBanner(errorMessage = state.errorMessage)
                    GameLatencySectionCard(
                        state = state,
                        currentCountry = currentCountry
                    )
                    VideoPlaybackTestCard(
                        state = state,
                        onRunVideoTest = onRunVideoTest,
                        onStopTest = onStopTest
                    )
                }
            }
        } else {
            Box(modifier = Modifier.fillMaxSize()) {
                Column(
                    modifier = Modifier
                        .fillMaxSize()
                        .widthIn(max = 680.dp)
                        .align(Alignment.TopCenter)
                        .verticalScroll(rememberScrollState())
                        .padding(horizontal = 4.dp)
                        .padding(top = 2.dp, bottom = bottomPadding),
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    // Card 1: Hero Speedometer Gauge + Waveform + Start Test
                    SpeedTestHeroCard(
                        state = state,
                        displayedMbps = displayedMbps,
                        animatedProgress = animatedProgress,
                        networkLabel = connectionLabel,
                        countryLabel = currentCountry,
                        onStartTest = onStartTest,
                        onStopTest = onStopTest
                    )

                    // Card 2: 5-Metric Telemetry Strip
                    SpeedTestMetricsBarCard(state = state)

                    // Error banner (if any)
                    SpeedTestErrorBanner(errorMessage = state.errorMessage)

                    // Card 3: Game Latency Section with Live Probes and 25 Custom Logos
                    GameLatencySectionCard(
                        state = state,
                        currentCountry = currentCountry,
                        modifier = Modifier.fillMaxWidth()
                    )

                    // Card 4: Video Playback Test
                    VideoPlaybackTestCard(
                        state = state,
                        onRunVideoTest = onRunVideoTest,
                        onStopTest = onStopTest,
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            }
        }
    }
}

@Composable
private fun SpeedTestErrorBanner(errorMessage: String?) {
    errorMessage?.let { err ->
        FrostedSurface(
            shape = RoundedCornerShape(14.dp),
            tintColor = MaterialTheme.colorScheme.errorContainer.copy(alpha = 0.65f),
            borderAccent = MaterialTheme.colorScheme.error,
            modifier = Modifier.fillMaxWidth()
        ) {
            Text(
                text = err,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onErrorContainer,
                modifier = Modifier.padding(12.dp)
            )
        }
    }
}

@Composable
internal fun rememberCurrentCountryLabel(): String {
    val context = LocalContext.current
    return remember(context) {
        resolveCurrentCountryName(context)
    }
}

private fun resolveCurrentCountryName(context: Context): String {
    val telephony = runCatching {
        context.getSystemService(Context.TELEPHONY_SERVICE) as? TelephonyManager
    }.getOrNull()

    val isoCode = listOfNotNull(
        telephony?.networkCountryIso?.trim(),
        telephony?.simCountryIso?.trim(),
        Locale.getDefault().country.trim()
    ).firstOrNull { it.length == 2 && it.all { ch -> ch.isLetter() } }

    if (!isoCode.isNullOrBlank()) {
        val display = Locale.Builder()
            .setRegion(isoCode.uppercase(Locale.US))
            .build()
            .getDisplayCountry(Locale.getDefault())
        if (display.isNotBlank()) return display
    }

    return Locale.getDefault().displayCountry.ifBlank { "Current Region" }
}
