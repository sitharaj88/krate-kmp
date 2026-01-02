package `in`.sitharaj.krate

import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember

/**
 * Remembers a Krate instance for file system operations.
 */
@Composable
public expect fun rememberKrate(): Krate
