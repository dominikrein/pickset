package app.pickset.ui

import android.content.Context
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.SnackbarResult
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
import app.pickset.AppViewModel
import app.pickset.Screen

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

    val snackbar = remember { SnackbarHostState() }
    LaunchedEffect(vm.undoToken) {
        // One-shot: not shown again after the activity is recreated.
        if (vm.undoPending) {
            vm.undoPending = false
            val result = snackbar.showSnackbar("Kollektion gespeichert", actionLabel = "Rückgängig")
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
            if (!onboarded) {
                Onboarding(vm, onFinish = {
                    prefs.edit().putBoolean("onboarded", true).apply()
                    onboarded = true
                    recheck()
                })
            } else if (!granted) {
                PermissionScreen { launcher.launch(photoPermissions()) }
            } else {
                when (val screen = vm.screen) {
                    Screen.Days -> DaysScreen(
                        vm,
                        onMorePhotos = if (partial) ({ launcher.launch(photoPermissions()) }) else null,
                    )
                    is Screen.Review -> SetScreen(vm)
                    is Screen.Summary -> SummaryScreen(vm, screen.day)
                    Screen.Albums -> AlbumsScreen(vm)
                }
            }
        }
    }
}
