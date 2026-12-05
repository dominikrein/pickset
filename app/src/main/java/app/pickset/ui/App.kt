package app.pickset.ui

import android.Manifest
import android.content.Context
import android.content.pm.PackageManager
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Button
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.SnackbarResult
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.ContextCompat
import androidx.lifecycle.compose.LifecycleResumeEffect
import androidx.lifecycle.viewmodel.compose.viewModel
import app.pickset.AppViewModel
import app.pickset.Screen

private fun photoPermissions(): Array<String> = when {
    Build.VERSION.SDK_INT >= 34 -> arrayOf(
        Manifest.permission.READ_MEDIA_IMAGES,
        Manifest.permission.READ_MEDIA_VISUAL_USER_SELECTED,
        Manifest.permission.ACCESS_MEDIA_LOCATION,
    )
    Build.VERSION.SDK_INT >= 33 -> arrayOf(Manifest.permission.READ_MEDIA_IMAGES, Manifest.permission.ACCESS_MEDIA_LOCATION)
    else -> arrayOf(Manifest.permission.READ_EXTERNAL_STORAGE, Manifest.permission.ACCESS_MEDIA_LOCATION)
}

private fun isGranted(context: Context, permission: String) =
    ContextCompat.checkSelfPermission(context, permission) == PackageManager.PERMISSION_GRANTED

private fun hasPhotoPermission(context: Context) =
    photoPermissions().filter { it != Manifest.permission.ACCESS_MEDIA_LOCATION }.any { isGranted(context, it) }

/** Android 14+: the user shared only selected photos. */
private fun hasPartialAccess(context: Context) = Build.VERSION.SDK_INT >= 34 &&
    !isGranted(context, Manifest.permission.READ_MEDIA_IMAGES) &&
    isGranted(context, Manifest.permission.READ_MEDIA_VISUAL_USER_SELECTED)

@Composable
fun App(vm: AppViewModel = viewModel()) {
    val context = LocalContext.current
    var granted by remember { mutableStateOf(hasPhotoPermission(context)) }
    var partial by remember { mutableStateOf(hasPartialAccess(context)) }
    fun recheck() {
        granted = hasPhotoPermission(context)
        partial = hasPartialAccess(context)
        // Reload on every return to the app so new or deleted photos show up.
        if (granted) vm.refresh()
    }
    val launcher = rememberLauncherForActivityResult(ActivityResultContracts.RequestMultiplePermissions()) {
        recheck()
    }
    LifecycleResumeEffect(Unit) {
        recheck()
        onPauseOrDispose { }
    }

    val snackbar = remember { SnackbarHostState() }
    LaunchedEffect(vm.undoToken) {
        // One-shot: not shown again after the activity is recreated.
        if (vm.undoPending) {
            vm.undoPending = false
            val result = snackbar.showSnackbar("Set gespeichert", actionLabel = "Rückgängig")
            if (result == SnackbarResult.ActionPerformed) vm.undo() else vm.dropUndo()
        }
    }
    LaunchedEffect(vm.message) {
        vm.message?.let {
            snackbar.showSnackbar(it)
            vm.message = null
        }
    }

    Scaffold(snackbarHost = { SnackbarHost(snackbar) }, containerColor = Background) { padding ->
        Box(Modifier.fillMaxSize().padding(padding)) {
            if (!granted) {
                PermissionScreen { launcher.launch(photoPermissions()) }
            } else {
                when (val screen = vm.screen) {
                    Screen.Days -> DaysScreen(
                        vm,
                        onMorePhotos = if (partial) ({ launcher.launch(photoPermissions()) }) else null,
                    )
                    is Screen.Review -> SetScreen(vm)
                    is Screen.Summary -> SummaryScreen(vm, screen.day)
                }
            }
        }
    }
}

@Composable
private fun PermissionScreen(onRequest: () -> Unit) {
    Column(
        Modifier.fillMaxSize().padding(32.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp, Alignment.CenterVertically),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Text("Pickset", fontSize = 32.sp, fontWeight = FontWeight.Bold, fontFamily = FontFamily.Serif)
        Text(
            "Pickset sucht ähnliche Fotos, vergleicht sie mit synchronem Zoom und hilft dir, " +
                "die besten zu behalten. Alles passiert auf dem Gerät, die App hat keinen Internetzugriff.",
            color = Muted,
            textAlign = TextAlign.Center,
        )
        Button(onClick = onRequest) { Text("Zugriff auf Fotos erlauben") }
    }
}
