package app.twinpic.ui

import androidx.compose.ui.unit.dp
import androidx.compose.ui.Alignment
import androidx.compose.foundation.layout.widthIn
import app.twinpic.R
import androidx.compose.ui.res.stringResource
import android.content.Context
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.lifecycle.compose.LifecycleResumeEffect
import androidx.lifecycle.viewmodel.compose.viewModel
import app.twinpic.AppViewModel
import app.twinpic.CrashReporter
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import app.twinpic.Screen

@Composable
fun App(vm: AppViewModel = viewModel()) {
    val context = LocalContext.current
    val prefs = remember { context.getSharedPreferences("app", Context.MODE_PRIVATE) }
    var onboarded by remember { mutableStateOf(prefs.getBoolean("onboarded", false)) }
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

    // Offer the report of the last crash once per start; it stays available in the settings.
    var crashReport by remember { mutableStateOf(CrashReporter.pending(context)) }
    crashReport?.let { report ->
        AlertDialog(
            onDismissRequest = { crashReport = null },
            title = { Text(stringResource(R.string.crash_title)) },
            text = {
                Text(stringResource(R.string.crash_text))
            },
            confirmButton = {
                TextButton(onClick = {
                    context.startActivity(CrashReporter.shareIntent(context, report))
                    CrashReporter.discard(context)
                    crashReport = null
                }) { Text(stringResource(R.string.send)) }
            },
            dismissButton = {
                TextButton(onClick = {
                    CrashReporter.discard(context)
                    crashReport = null
                }) { Text(stringResource(R.string.discard)) }
            },
            containerColor = Panel,
        )
    }

    val snackbar = remember { SnackbarHostState() }
    LaunchedEffect(vm.message) {
        vm.message?.let {
            snackbar.showSnackbar(it)
            vm.message = null
        }
    }

    Scaffold(snackbarHost = { SnackbarHost(snackbar) }, containerColor = Background) { padding ->
        Box(Modifier.fillMaxSize().padding(padding)) {
            if (!onboarded) {
                Readable {
                    Onboarding(vm, onFinish = {
                        prefs.edit().putBoolean("onboarded", true).apply()
                        onboarded = true
                        recheck()
                    })
                }
            } else if (!granted) {
                Readable { PermissionScreen { launcher.launch(photoPermissions()) } }
            } else {
                when (val screen = vm.screen) {
                    Screen.Days -> DaysScreen(
                        vm,
                        onMorePhotos = if (partial) ({ launcher.launch(photoPermissions()) }) else null,
                    )
                    is Screen.Review -> SetScreen(vm)
                    is Screen.Summary -> Readable { SummaryScreen(vm, screen.day) }
                    Screen.Albums -> Readable { AlbumsScreen(vm) }
                    Screen.Settings -> Readable { SettingsScreen(vm) }
                }
            }
            vm.celebration?.let { FireworksOverlay(it) { vm.celebration = null } }
        }
    }
}

/** Keeps text screens at a readable width on tablets and in landscape. */
@Composable
private fun Readable(content: @Composable () -> Unit) {
    Box(Modifier.fillMaxSize(), contentAlignment = Alignment.TopCenter) {
        Box(Modifier.widthIn(max = 640.dp).fillMaxSize()) { content() }
    }
}
