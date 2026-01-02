package `in`.sitharaj.krate.sample

import android.Manifest
import android.content.pm.PackageManager
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.runtime.*
import androidx.compose.ui.platform.LocalContext
import androidx.core.content.ContextCompat

actual val platformRequiresStoragePermission: Boolean = true

actual class StoragePermissionHelper(
    private val context: android.content.Context,
    private val requestPermissionLauncher: ((Boolean) -> Unit) -> Unit
) {
    actual fun checkPermission(): PermissionState {
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
            // Android 11+ uses scoped storage, most locations work without permission
            // But for legacy external storage access, we might need MANAGE_EXTERNAL_STORAGE
            PermissionState.GRANTED
        } else if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.M) {
            val readGranted = ContextCompat.checkSelfPermission(
                context, 
                Manifest.permission.READ_EXTERNAL_STORAGE
            ) == PackageManager.PERMISSION_GRANTED
            
            val writeGranted = ContextCompat.checkSelfPermission(
                context,
                Manifest.permission.WRITE_EXTERNAL_STORAGE
            ) == PackageManager.PERMISSION_GRANTED
            
            when {
                readGranted && writeGranted -> PermissionState.GRANTED
                else -> PermissionState.DENIED
            }
        } else {
            PermissionState.GRANTED
        }
    }
    
    actual fun requestPermission(onResult: (Boolean) -> Unit) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
            // Android 11+: Scoped storage handles most cases
            onResult(true)
        } else if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.M) {
            requestPermissionLauncher(onResult)
        } else {
            onResult(true)
        }
    }
}

@Composable
actual fun rememberStoragePermissionHelper(): StoragePermissionHelper {
    val context = LocalContext.current
    var pendingCallback by remember { mutableStateOf<((Boolean) -> Unit)?>(null) }
    
    val launcher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestMultiplePermissions()
    ) { permissions ->
        val allGranted = permissions.values.all { it }
        pendingCallback?.invoke(allGranted)
        pendingCallback = null
    }
    
    val requestLauncher: ((Boolean) -> Unit) -> Unit = { callback ->
        pendingCallback = callback
        launcher.launch(
            arrayOf(
                Manifest.permission.READ_EXTERNAL_STORAGE,
                Manifest.permission.WRITE_EXTERNAL_STORAGE
            )
        )
    }
    
    return remember(context) { StoragePermissionHelper(context, requestLauncher) }
}
