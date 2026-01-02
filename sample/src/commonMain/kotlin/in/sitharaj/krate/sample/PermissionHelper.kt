package `in`.sitharaj.krate.sample

import androidx.compose.runtime.Composable

/**
 * Platform-specific permission state
 */
enum class PermissionState {
    GRANTED,
    DENIED,
    NOT_DETERMINED
}

/**
 * Platform-specific storage permission helper
 */
expect class StoragePermissionHelper {
    /**
     * Check if storage permission is granted
     */
    fun checkPermission(): PermissionState
    
    /**
     * Request storage permission
     * @param onResult callback with permission result
     */
    fun requestPermission(onResult: (Boolean) -> Unit)
}

/**
 * Create platform-specific permission helper
 */
@Composable
expect fun rememberStoragePermissionHelper(): StoragePermissionHelper

/**
 * Whether the current platform requires explicit permission for external storage
 */
expect val platformRequiresStoragePermission: Boolean
