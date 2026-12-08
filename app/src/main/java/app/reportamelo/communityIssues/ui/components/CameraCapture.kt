package app.reportamelo.communityIssues.ui.components

import android.Manifest
import android.app.Activity
import android.content.ActivityNotFoundException
import android.content.Context
import android.content.ContextWrapper
import android.content.Intent
import android.content.pm.PackageManager
import android.graphics.Bitmap
import android.net.Uri
import android.provider.Settings
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.core.app.ActivityCompat
import androidx.core.content.ContextCompat
import app.reportamelo.communityIssues.R
import app.reportamelo.communityIssues.helpers.localized

private tailrec fun Context.findActivity(): Activity? = when (this) {
    is Activity -> this
    is ContextWrapper -> baseContext.findActivity()
    else -> null
}

/**
 * Captura una foto con la app de cámara del sistema (`TakePicturePreview`).
 *
 * La app declara `CAMERA` en el manifiesto, así que lanzar `ACTION_IMAGE_CAPTURE` sin el
 * permiso concedido lanza `SecurityException`. Este helper pide el permiso en runtime,
 * explica por qué cuando el sistema lo permite, manda a Ajustes cuando quedó denegado de
 * forma permanente y convierte los fallos al abrir la cámara en un aviso, no en un crash.
 *
 * Dibuja sus propios diálogos: llámalo desde la composición, no desde un callback.
 *
 * @return la acción que inicia la captura (pide el permiso primero si hace falta).
 */
@Composable
fun rememberCameraCapture(onPhotoCaptured: (Bitmap) -> Unit): () -> Unit {
    val context = LocalContext.current
    val currentOnPhotoCaptured by rememberUpdatedState(onPhotoCaptured)

    var errorMessage by remember { mutableStateOf<String?>(null) }
    var showRationaleDialog by remember { mutableStateOf(false) }
    var showSettingsDialog by remember { mutableStateOf(false) }

    val cameraLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.TakePicturePreview()
    ) { bitmap: Bitmap? ->
        if (bitmap != null) currentOnPhotoCaptured(bitmap)
    }

    val launchCameraSafely: () -> Unit = {
        try {
            cameraLauncher.launch(null)
        } catch (_: SecurityException) {
            showSettingsDialog = true
        } catch (_: ActivityNotFoundException) {
            errorMessage = localized(
                R.string.no_camera_application_is_available_on_this_device,
                "No camera application is available on this device."
            )
        } catch (e: Exception) {
            errorMessage = e.localizedMessage
                ?: localized(R.string.unable_to_open_the_camera, "Unable to open the camera.")
        }
    }

    val permissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { isGranted: Boolean ->
        if (isGranted) {
            launchCameraSafely()
        } else {
            val activity = context.findActivity()
            val shouldShowRationale = activity != null &&
                ActivityCompat.shouldShowRequestPermissionRationale(activity, Manifest.permission.CAMERA)
            if (shouldShowRationale) showRationaleDialog = true else showSettingsDialog = true
        }
    }

    errorMessage?.let { message ->
        AlertDialog(
            onDismissRequest = { errorMessage = null },
            title = { Text(stringResource(R.string.alert)) },
            text = { Text(message) },
            confirmButton = {
                TextButton(onClick = { errorMessage = null }) { Text("OK") }
            }
        )
    }

    if (showRationaleDialog) {
        AlertDialog(
            onDismissRequest = { showRationaleDialog = false },
            title = { Text(stringResource(R.string.camera_permission_required)) },
            text = {
                Text(stringResource(R.string.please_allow_camera_access_so_you_can_take_photos_of_the_community_iss))
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        showRationaleDialog = false
                        permissionLauncher.launch(Manifest.permission.CAMERA)
                    }
                ) {
                    Text(stringResource(R.string.try_again))
                }
            },
            dismissButton = {
                TextButton(onClick = { showRationaleDialog = false }) {
                    Text(stringResource(R.string.cancel))
                }
            }
        )
    }

    if (showSettingsDialog) {
        AlertDialog(
            onDismissRequest = { showSettingsDialog = false },
            title = { Text(stringResource(R.string.camera_access_disabled)) },
            text = {
                Text(stringResource(R.string.camera_permission_is_disabled_please_enable_camera_access_in_app_setti))
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        showSettingsDialog = false
                        runCatching {
                            val intent = Intent(
                                Settings.ACTION_APPLICATION_DETAILS_SETTINGS,
                                Uri.fromParts("package", context.packageName, null)
                            ).apply {
                                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                            }
                            context.startActivity(intent)
                        }
                    }
                ) {
                    Text(stringResource(R.string.open_settings))
                }
            },
            dismissButton = {
                TextButton(onClick = { showSettingsDialog = false }) {
                    Text(stringResource(R.string.cancel))
                }
            }
        )
    }

    return {
        val hasPermission = ContextCompat.checkSelfPermission(
            context,
            Manifest.permission.CAMERA
        ) == PackageManager.PERMISSION_GRANTED
        if (hasPermission) launchCameraSafely() else permissionLauncher.launch(Manifest.permission.CAMERA)
    }
}
