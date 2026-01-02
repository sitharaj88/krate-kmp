package `in`.sitharaj.krate.sample

import androidx.compose.ui.window.Window
import androidx.compose.ui.window.application

fun main() = application {
    Window(
        onCloseRequest = ::exitApplication,
        title = "Krate File Manager"
    ) {
        App()
    }
}
