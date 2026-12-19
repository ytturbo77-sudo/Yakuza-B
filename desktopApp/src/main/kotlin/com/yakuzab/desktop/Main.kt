package com.yakuzab.desktop

import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Window
import androidx.compose.ui.window.WindowState
import androidx.compose.ui.window.application

fun main() = application {
    val controller = DesktopBrowserController()
    controller.startEngineSafely()

    Window(
        onCloseRequest = {
            controller.shutdown()
            exitApplication()
        },
        title = "Yakuza B",
        state = WindowState(width = 1280.dp, height = 820.dp),
    ) {
        DesktopBrowserWindow(controller)
    }
}
