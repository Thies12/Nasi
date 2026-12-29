package nl.nasi.app.ui.common

import android.os.Build
import androidx.compose.foundation.systemGestureExclusion
import androidx.compose.ui.Modifier
import androidx.compose.ui.window.DialogProperties

actual fun Modifier.ownGestures(): Modifier = systemGestureExclusion()

actual val canBlur: Boolean = Build.VERSION.SDK_INT >= Build.VERSION_CODES.S

actual fun fullScreenDialog() = DialogProperties(usePlatformDefaultWidth = false, decorFitsSystemWindows = false)
