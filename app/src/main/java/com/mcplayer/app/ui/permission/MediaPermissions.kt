package com.mcplayer.app.ui.permission

import android.Manifest
import android.app.Activity
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.provider.Settings
import androidx.activity.compose.LocalActivity
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalContext
import androidx.core.content.ContextCompat
import androidx.lifecycle.compose.LifecycleResumeEffect

/** How much of the user's videos and photos MC Player may read. */
enum class MediaAccess {
    /** Every video and photo on the device. */
    Full,

    /** Android 14+: only the files the user picked in the system dialog (or only one of the two kinds). */
    Partial,

    /** Nothing yet. */
    Denied,
}

/**
 * Which permission to ask for depends on the Android version:
 *  - Android 13+ : READ_MEDIA_VIDEO + READ_MEDIA_IMAGES (videos and photos only;
 *                  Android shows them as one "Photos and videos" question)
 *  - Android 14+ : also READ_MEDIA_VISUAL_USER_SELECTED, so users may share just some files
 *  - Android 12 and older: READ_EXTERNAL_STORAGE
 * We never ask for MANAGE_EXTERNAL_STORAGE ("All files access"), which Google Play restricts.
 */
object MediaPermissions {

    val toRequest: Array<String> = when {
        Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE -> arrayOf(
            Manifest.permission.READ_MEDIA_VIDEO,
            Manifest.permission.READ_MEDIA_IMAGES,
            Manifest.permission.READ_MEDIA_VISUAL_USER_SELECTED,
        )
        Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU -> arrayOf(
            Manifest.permission.READ_MEDIA_VIDEO,
            Manifest.permission.READ_MEDIA_IMAGES,
        )
        else -> arrayOf(Manifest.permission.READ_EXTERNAL_STORAGE)
    }

    fun currentAccess(context: Context): MediaAccess {
        fun granted(permission: String) =
            ContextCompat.checkSelfPermission(context, permission) == PackageManager.PERMISSION_GRANTED

        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.TIRAMISU) {
            return if (granted(Manifest.permission.READ_EXTERNAL_STORAGE)) MediaAccess.Full else MediaAccess.Denied
        }
        val videos = granted(Manifest.permission.READ_MEDIA_VIDEO)
        val photos = granted(Manifest.permission.READ_MEDIA_IMAGES)
        val selected = Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE &&
            granted(Manifest.permission.READ_MEDIA_VISUAL_USER_SELECTED)
        return when {
            videos && photos -> MediaAccess.Full
            videos || photos || selected -> MediaAccess.Partial
            else -> MediaAccess.Denied
        }
    }

    /** Opens MC Player's page in system Settings, where the user can turn the permission on. */
    fun openAppSettings(context: Context) {
        val intent = Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS, Uri.fromParts("package", context.packageName, null))
            .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        context.startActivity(intent)
    }
}

/**
 * Shows the permission explanation screen until the user allows access,
 * then shows [content].
 *
 * We only ask when the user taps "Allow access" on our explanation screen,
 * never by surprise, as Google Play recommends.
 *
 * [content] receives the current [MediaAccess] and a function that shows the
 * system dialog again (used by the "Allow all" banner for partial access).
 * [onPermissionScreenShown] is called when the explanation screen appears
 * (MainActivity then removes the launch logo).
 */
@Composable
fun MediaPermissionGate(
    onPermissionScreenShown: () -> Unit = {},
    content: @Composable (access: MediaAccess, requestAccess: () -> Unit) -> Unit,
) {
    val context = LocalContext.current
    val activity = LocalActivity.current
    var access by remember { mutableStateOf(MediaPermissions.currentAccess(context)) }
    // True when Android will no longer show the dialog ("Don't ask again").
    var blockedBySystem by rememberSaveable { mutableStateOf(false) }

    val launcher = rememberLauncherForActivityResult(ActivityResultContracts.RequestMultiplePermissions()) {
        access = MediaPermissions.currentAccess(context)
        blockedBySystem = access == MediaAccess.Denied && activity != null && !activity.shouldExplainAgain()
    }
    val requestAccess = { launcher.launch(MediaPermissions.toRequest) }

    // Check again whenever the user comes back to the app (they may have changed it in Settings).
    LifecycleResumeEffect(Unit) {
        access = MediaPermissions.currentAccess(context)
        onPauseOrDispose { }
    }

    if (access == MediaAccess.Denied) {
        LaunchedEffect(Unit) { onPermissionScreenShown() }
        PermissionScreen(
            blockedBySystem = blockedBySystem,
            onAllowClick = requestAccess,
            onOpenSettingsClick = { MediaPermissions.openAppSettings(context) },
        )
    } else {
        content(access, requestAccess)
    }
}

/** Android's hint: true if the user said "no" once but may still be asked again. */
private fun Activity.shouldExplainAgain(): Boolean =
    MediaPermissions.toRequest.any { shouldShowRequestPermissionRationale(it) }
