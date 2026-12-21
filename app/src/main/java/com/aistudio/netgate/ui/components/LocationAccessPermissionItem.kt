package com.aistudio.netgate.ui.components
import io.eyram.iconsax.R as IconsaxR
import androidx.compose.ui.res.vectorResource

import android.content.Context
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LifecycleEventEffect
import com.aistudio.netgate.data.network.LocationAccessPermission
import com.aistudio.netgate.data.network.LocationAccessStatus
import com.aistudio.netgate.ui.theme.EmeraldPrimary
import com.aistudio.netgate.ui.theme.WarningAmber

/**
 * Manageable Location Access row shown in the Device & permissions list.
 *
 * It reads the shared [LocationAccessPermission] state, requests only on an explicit button tap,
 * and re-reads the state when the app resumes from Android Settings.
 */
@Composable
internal fun LocationAccessPermissionItem(
    modifier: Modifier = Modifier,
    context: Context = LocalContext.current,
    onPermissionChanged: () -> Unit = {}
) {
    val activity = remember(context) { LocationAccessPermission.findActivity(context) }
    var status by remember {
        mutableStateOf(LocationAccessPermission.status(context, activity))
    }
    var awaitingSettingsReturn by remember { mutableStateOf(false) }

    val permissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestMultiplePermissions()
    ) { results ->
        // Record request history only when Android returned at least one requested permission.
        val hasResult = LocationAccessPermission.containsRequestedPermission(results)
        if (hasResult) {
            LocationAccessPermission.markRequested(context)
        }
        // Always re-read the state so an empty result cannot leave the row stale.
        status = LocationAccessPermission.status(context, activity)
        if (hasResult) {
            onPermissionChanged()
        }
    }

    LifecycleEventEffect(Lifecycle.Event.ON_RESUME) {
        val refreshed = LocationAccessPermission.status(context, activity)
        val changed = refreshed != status
        status = refreshed
        if (changed || awaitingSettingsReturn) {
            awaitingSettingsReturn = false
            onPermissionChanged()
        }
    }

    LocationAccessPermissionRow(
        status = status,
        onRequest = {
            if (status == LocationAccessStatus.DENIED_REQUESTABLE) {
                permissionLauncher.launch(LocationAccessPermission.requestedPermissions())
            }
        },
        onOpenSettings = {
            awaitingSettingsReturn = true
            LocationAccessPermission.openAppDetailsSettings(context)
        },
        modifier = modifier
    )
}

@Composable
internal fun LocationAccessPermissionRow(
    status: LocationAccessStatus,
    onRequest: () -> Unit,
    onOpenSettings: () -> Unit,
    modifier: Modifier = Modifier
) {
    val accent = when (status) {
        LocationAccessStatus.GRANTED -> EmeraldPrimary
        LocationAccessStatus.DENIED_REQUESTABLE,
        LocationAccessStatus.PERMANENTLY_DENIED -> WarningAmber
    }
    val statusLabel = when (status) {
        LocationAccessStatus.GRANTED -> "Granted"
        LocationAccessStatus.DENIED_REQUESTABLE -> "Denied, requestable"
        LocationAccessStatus.PERMANENTLY_DENIED -> "Permanently denied"
    }
    val message = when (status) {
        LocationAccessStatus.GRANTED ->
            "Location access is granted. NetGate can show Wi-Fi SSIDs and nearby Wi-Fi scan results."
        LocationAccessStatus.DENIED_REQUESTABLE ->
            "Location access is used for Wi-Fi SSID visibility and nearby Wi-Fi scanning."
        LocationAccessStatus.PERMANENTLY_DENIED ->
            "Location access is permanently denied. Open app settings to allow Wi-Fi SSID visibility and nearby Wi-Fi scanning."
    }

    Column(
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = 14.dp, vertical = 10.dp),
        verticalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            IconsaxTwoToneIcon(
                imageVector = ImageVector.vectorResource(id = IconsaxR.drawable.twotone_map),
                contentDescription = null,
                primaryColor = accent,
                secondaryColor = accent.copy(alpha = 0.5f),
                iconSize = 18.dp,
                modifier = Modifier.size(18.dp)
            )
            Spacer(modifier = Modifier.width(10.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = "Location Access",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurface
                )
                Text(
                    text = statusLabel,
                    style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                    color = accent,
                    modifier = Modifier.testTag("location_access_status")
                )
                Text(
                    text = message,
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
        when (status) {
            LocationAccessStatus.GRANTED -> Unit
            LocationAccessStatus.DENIED_REQUESTABLE -> FilledTonalButton(
                onClick = onRequest,
                shape = RoundedCornerShape(10.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .height(44.dp)
                    .testTag("location_access_request_button")
            ) {
                Text("Grant Location Access", style = MaterialTheme.typography.labelMedium)
            }
            LocationAccessStatus.PERMANENTLY_DENIED -> FilledTonalButton(
                onClick = onOpenSettings,
                shape = RoundedCornerShape(10.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .height(44.dp)
                    .testTag("location_access_settings_button")
            ) {
                Text("Open App Settings", style = MaterialTheme.typography.labelMedium)
            }
        }
    }
}
