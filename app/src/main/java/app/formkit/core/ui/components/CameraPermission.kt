package app.formkit.core.ui.components

import android.Manifest
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.provider.Settings
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.material3.SnackbarDuration
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.SnackbarResult
import androidx.compose.runtime.Composable
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.core.content.ContextCompat
import app.formkit.R
import kotlinx.coroutines.launch

fun Context.hasCameraPermission(): Boolean =
    ContextCompat.checkSelfPermission(this, Manifest.permission.CAMERA) == PackageManager.PERMISSION_GRANTED

fun Context.openAppSettings() {
    runCatching {
        startActivity(
            Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS, Uri.fromParts("package", packageName, null))
                .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK),
        )
    }
}

/**
 * Returns an action that runs [onGranted] once FormKit may use the camera, asking first if needed.
 *
 * FormKit declares the camera permission because Scan has its own viewfinder, and an app that
 * declares it but hasn't been granted it can't hand a photo request to the camera app either:
 * Android throws a SecurityException instead. So Take photo asks for it the same way Scan does,
 * and a refusal shows [deniedMessage] with a way to Settings.
 */
@Composable
fun rememberCameraPermissionGate(
    snackbarHostState: SnackbarHostState,
    deniedMessage: String,
    onGranted: () -> Unit,
): () -> Unit {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val settingsLabel = stringResource(R.string.scan_camera_settings)
    val currentOnGranted = rememberUpdatedState(onGranted)
    val permission = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
        if (granted) {
            currentOnGranted.value()
        } else {
            scope.launch { showCameraDenied(snackbarHostState, deniedMessage, settingsLabel, context) }
        }
    }
    return {
        if (context.hasCameraPermission()) currentOnGranted.value() else permission.launch(Manifest.permission.CAMERA)
    }
}

/** The refusal message, with a Settings button that opens FormKit's page in the phone's settings. */
suspend fun showCameraDenied(snackbarHostState: SnackbarHostState, message: String, settingsLabel: String, context: Context) {
    val result = snackbarHostState.showSnackbar(message, actionLabel = settingsLabel, duration = SnackbarDuration.Long)
    if (result == SnackbarResult.ActionPerformed) context.openAppSettings()
}
