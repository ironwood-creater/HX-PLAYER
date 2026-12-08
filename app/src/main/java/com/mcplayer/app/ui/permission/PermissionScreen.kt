package com.mcplayer.app.ui.permission

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.WifiOff
import androidx.compose.material3.Button
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import com.mcplayer.app.R
import com.mcplayer.app.ui.theme.McTheme

/**
 * The friendly screen shown before Android's permission dialog.
 * It explains why MC Player needs access, so users can decide with confidence.
 */
@Composable
fun PermissionScreen(
    blockedBySystem: Boolean,
    onAllowClick: () -> Unit,
    onOpenSettingsClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Surface(modifier = modifier.fillMaxSize(), color = MaterialTheme.colorScheme.background) {
        Column(
            modifier = Modifier
                .safeDrawingPadding()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 28.dp, vertical = 32.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Spacer(Modifier.height(24.dp))
            Image(
                painter = painterResource(R.drawable.mc_logo),
                contentDescription = stringResource(R.string.cd_logo),
                modifier = Modifier.size(96.dp),
            )
            Spacer(Modifier.height(28.dp))
            Text(
                text = stringResource(R.string.permission_title),
                style = MaterialTheme.typography.headlineSmall,
                textAlign = TextAlign.Center,
            )
            Spacer(Modifier.height(12.dp))
            Text(
                text = stringResource(R.string.permission_body),
                style = MaterialTheme.typography.bodyLarge,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                textAlign = TextAlign.Center,
                modifier = Modifier.widthIn(max = 420.dp),
            )
            Spacer(Modifier.height(28.dp))

            Column(
                verticalArrangement = Arrangement.spacedBy(14.dp),
                modifier = Modifier.widthIn(max = 420.dp),
            ) {
                ReassurancePoint(Icons.Rounded.Lock, stringResource(R.string.permission_point_private))
                ReassurancePoint(Icons.Rounded.Edit, stringResource(R.string.permission_point_read_only))
                ReassurancePoint(Icons.Rounded.WifiOff, stringResource(R.string.permission_point_offline))
            }

            Spacer(Modifier.height(36.dp))

            AnimatedVisibility(visible = blockedBySystem) {
                Text(
                    text = stringResource(R.string.permission_denied_forever),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.secondary,
                    textAlign = TextAlign.Center,
                    modifier = Modifier
                        .widthIn(max = 420.dp)
                        .padding(bottom = 16.dp),
                )
            }

            // Big, easy-to-hit buttons (56dp tall).
            if (blockedBySystem) {
                Button(
                    onClick = onOpenSettingsClick,
                    modifier = Modifier.fillMaxWidth().widthIn(max = 420.dp).height(56.dp),
                ) { Text(stringResource(R.string.permission_open_settings)) }
                Spacer(Modifier.height(8.dp))
                OutlinedButton(
                    onClick = onAllowClick,
                    modifier = Modifier.fillMaxWidth().widthIn(max = 420.dp).height(56.dp),
                ) { Text(stringResource(R.string.permission_allow)) }
            } else {
                Button(
                    onClick = onAllowClick,
                    modifier = Modifier.fillMaxWidth().widthIn(max = 420.dp).height(56.dp),
                ) { Text(stringResource(R.string.permission_allow)) }
            }
        }
    }
}

@Composable
private fun ReassurancePoint(icon: ImageVector, text: String) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        Surface(
            shape = MaterialTheme.shapes.medium,
            color = MaterialTheme.colorScheme.primaryContainer,
            modifier = Modifier.size(40.dp),
        ) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.onPrimaryContainer,
                modifier = Modifier.padding(9.dp),
            )
        }
        Text(
            text = text,
            style = MaterialTheme.typography.bodyMedium,
            modifier = Modifier.padding(start = 14.dp),
        )
    }
}

@Preview(showBackground = true, backgroundColor = 0xFF0E0E14)
@Composable
private fun PermissionScreenPreview() {
    McTheme { PermissionScreen(blockedBySystem = false, onAllowClick = {}, onOpenSettingsClick = {}) }
}
