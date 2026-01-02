package `in`.sitharaj.krate.sample

import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember

// WASM uses in-memory/OPFS which doesn't need explicit permission
actual val platformRequiresStoragePermission: Boolean = false

actual class StoragePermissionHelper {
    actual fun checkPermission(): PermissionState {
        return PermissionState.GRANTED
    }
    
    actual fun requestPermission(onResult: (Boolean) -> Unit) {
        onResult(true)
    }
}

@Composable
actual fun rememberStoragePermissionHelper(): StoragePermissionHelper {
    return remember { StoragePermissionHelper() }
}
