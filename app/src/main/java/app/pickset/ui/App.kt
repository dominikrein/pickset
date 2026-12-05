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
    )
    Build.VERSION.SDK_INT >= 33 -> arrayOf(Manifest.permission.READ_MEDIA_IMAGES)
    else -> arrayOf(Manifest.permission.READ_EXTERNAL_STORAGE)
}

private fun hasPhotoPermission(context: Context) = photoPermissions().any {
    ContextCompat.checkSelfPermission(context, it) == PackageManager.PERMISSION_GRANTED
}

@Composable
fun App(vm: AppViewModel = viewModel()) {
    val context = LocalContext.current
    var granted by remember { mutableStateOf(hasPhotoPermission(context)) }
    val launcher = rememberLauncherForActivityResult(ActivityResultContracts.RequestMultiplePermissions()) {
        granted = hasPhotoPermission(context)
    }
    LifecycleResumeEffect(Unit) {
        granted = hasPhotoPermission(context)
        onPauseOrDispose { }
    }
    LaunchedEffect(granted) {
        if (granted) vm.refresh()
    }

    val snackbar = remember { SnackbarHostState() }
    LaunchedEffect(vm.undoToken) {
        if (vm.undoToken > 0) {
            val result = snackbar.showSnackbar("Set gespeichert", actionLabel = "Rückgängig")
            if (result == SnackbarResult.ActionPerformed) vm.undo()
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
                    Screen.Days -> DaysScreen(vm)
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
