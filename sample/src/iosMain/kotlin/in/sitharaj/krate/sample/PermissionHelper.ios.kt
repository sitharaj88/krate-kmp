package `in`.sitharaj.krate.sample

import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember

// iOS uses sandboxed storage - no explicit permission needed for file system
actual val platformRequiresStoragePermission: Boolean = false

actual class StoragePermissionHelper {
    actual fun checkPermission(): PermissionState {
        // iOS apps have full access to their sandbox
        return PermissionState.GRANTED
    }
    
    actual fun requestPermission(onResult: (Boolean) -> Unit) {
        // No permission needed on iOS for file system access
        onResult(true)
    }
}

@Composable
actual fun rememberStoragePermissionHelper(): StoragePermissionHelper {
    return remember { StoragePermissionHelper() }
}
