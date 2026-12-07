package app.twinpic.ui

import app.twinpic.R
import androidx.compose.ui.res.stringResource
import android.Manifest
import android.app.Activity
import android.content.Context
import android.content.ContextWrapper
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.provider.Settings
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.ContextCompat
import app.twinpic.AppViewModel

/** Photo read permissions for the running Android version (without location). */
fun photoPermissions(): Array<String> = when {
    Build.VERSION.SDK_INT >= 34 -> arrayOf(
        Manifest.permission.READ_MEDIA_IMAGES,
        Manifest.permission.READ_MEDIA_VISUAL_USER_SELECTED,
    )
    Build.VERSION.SDK_INT >= 33 -> arrayOf(Manifest.permission.READ_MEDIA_IMAGES)
    else -> arrayOf(Manifest.permission.READ_EXTERNAL_STORAGE)
}

fun isGranted(context: Context, permission: String) =
    ContextCompat.checkSelfPermission(context, permission) == PackageManager.PERMISSION_GRANTED

fun hasPhotoPermission(context: Context) = photoPermissions().any { isGranted(context, it) }

/** Android 14+: the user shared only selected photos. */
fun hasPartialAccess(context: Context) = Build.VERSION.SDK_INT >= 34 &&
    !isGranted(context, Manifest.permission.READ_MEDIA_IMAGES) &&
    isGranted(context, Manifest.permission.READ_MEDIA_VISUAL_USER_SELECTED)

private fun Context.findActivity(): Activity? = when (this) {
    is Activity -> this
    is ContextWrapper -> baseContext.findActivity()
    else -> null
}

fun openAppSettings(context: Context) {
    context.startActivity(
        Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS, Uri.fromParts("package", context.packageName, null))
            .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK),
    )
}

private enum class Step { WELCOME, HOW, PHOTOS, ALBUMS }

/** First run: short introduction, photo permission with the reason, then the albums to review. */
@Composable
fun Onboarding(vm: AppViewModel, onFinish: () -> Unit) {
    var step by rememberSaveable { mutableStateOf(Step.WELCOME) }
    BackHandler(enabled = step != Step.WELCOME) { step = Step.entries[step.ordinal - 1] }
    val (selection, setSelection) = rememberAlbumSelection(vm)

    Column(Modifier.fillMaxSize().padding(24.dp)) {
        StepDots(step.ordinal, Step.entries.size)
        Column(
            Modifier.weight(1f).fillMaxWidth().verticalScroll(rememberScrollState()),
            verticalArrangement = Arrangement.Center,
        ) {
            when (step) {
                Step.WELCOME -> WelcomeStep()
                Step.HOW -> HowStep()
                Step.PHOTOS -> PhotosStep(onGranted = { step = Step.ALBUMS })
                Step.ALBUMS -> AlbumsStep(vm, selection, setSelection)
            }
        }
        Spacer(Modifier.height(12.dp))
        when (step) {
            Step.WELCOME -> PrimaryButton(stringResource(R.string.onboarding_start)) { step = Step.HOW }
            Step.HOW -> PrimaryButton(stringResource(R.string.next)) { step = Step.PHOTOS }
            Step.PHOTOS -> Unit // the permission step has its own buttons
            Step.ALBUMS -> Button(
                onClick = {
                    selection?.let { vm.setAlbums(it) }
                    onFinish()
                },
                enabled = !selection.isNullOrEmpty(),
                modifier = Modifier.fillMaxWidth().height(56.dp),
            ) { FitText(albumButtonLabel(selection), 16.sp, fontWeight = FontWeight.SemiBold) }
        }
    }
}

@Composable
private fun StepDots(current: Int, count: Int) {
    Row(Modifier.fillMaxWidth().padding(vertical = 8.dp), horizontalArrangement = Arrangement.Center) {
        repeat(count) { i ->
            Box(
                Modifier.padding(horizontal = 4.dp)
                    .size(width = if (i == current) 22.dp else 8.dp, height = 8.dp)
                    .clip(RoundedCornerShape(50))
                    .background(if (i <= current) Coral else Track),
            )
        }
    }
}

@Composable
private fun Title(text: String) {
    Text(text, fontSize = 30.sp, lineHeight = 38.sp, fontWeight = FontWeight.Bold, fontFamily = FontFamily.Serif)
    Spacer(Modifier.height(12.dp))
}

@Composable
private fun Body(text: String) {
    Text(text, color = Muted, fontSize = 16.sp, lineHeight = 23.sp)
}

@Composable
private fun PrimaryButton(text: String, onClick: () -> Unit) {
    Button(onClick = onClick, modifier = Modifier.fillMaxWidth().height(56.dp)) {
        Text(text, fontSize = 16.sp, fontWeight = FontWeight.SemiBold)
    }
}

@Composable
private fun BigIcon(icon: ImageVector) {
    Box(
        Modifier.size(72.dp).clip(CircleShape).background(Coral.copy(alpha = 0.16f)),
        contentAlignment = Alignment.Center,
    ) {
        Icon(icon, contentDescription = null, tint = Coral, modifier = Modifier.size(36.dp))
    }
    Spacer(Modifier.height(24.dp))
}

@Composable
private fun FeatureRow(icon: ImageVector, title: String, text: String, iconTint: Color = Coral) {
    Row(Modifier.fillMaxWidth().padding(vertical = 10.dp)) {
        Icon(icon, contentDescription = null, tint = iconTint, modifier = Modifier.size(26.dp).padding(top = 2.dp))
        Spacer(Modifier.width(16.dp))
        Column {
            Text(title, fontWeight = FontWeight.SemiBold, fontSize = 17.sp)
            Text(text, color = Muted, fontSize = 15.sp, lineHeight = 21.sp)
        }
    }
}

@Composable
private fun WelcomeStep() {
    BigIcon(TwinpicIcons.Collection)
    Title(stringResource(R.string.welcome_title))
    Body(stringResource(R.string.welcome_text))
    Spacer(Modifier.height(20.dp))
    FeatureRow(TwinpicIcons.Lock, stringResource(R.string.offline_title), stringResource(R.string.offline_text))
}

@Composable
private fun HowStep() {
    Title(stringResource(R.string.how_title))
    FeatureRow(TwinpicIcons.Collection, stringResource(R.string.how_collections_title), stringResource(R.string.how_collections_text))
    FeatureRow(TwinpicIcons.Area, stringResource(R.string.how_zoom_title), stringResource(R.string.how_zoom_text))
    FeatureRow(TwinpicIcons.Tip, stringResource(R.string.tip), stringResource(R.string.how_tip_text))
    FeatureRow(TwinpicIcons.Shaky, stringResource(R.string.how_warnings_title), stringResource(R.string.how_warnings_text))
    FeatureRow(
        TwinpicIcons.Cross,
        stringResource(R.string.how_reject_title),
        stringResource(R.string.how_reject_text),
        iconTint = Reject,
    )
    FeatureRow(TwinpicIcons.Trash, stringResource(R.string.how_cleanup_title), stringResource(R.string.how_cleanup_text))
}

@Composable
private fun PhotosStep(onGranted: () -> Unit) {
    val context = LocalContext.current
    var denied by rememberSaveable { mutableStateOf(false) }
    var permanentlyDenied by rememberSaveable { mutableStateOf(false) }
    val launcher = rememberLauncherForActivityResult(ActivityResultContracts.RequestMultiplePermissions()) {
        if (hasPhotoPermission(context)) {
            onGranted()
        } else {
            denied = true
            // No rationale after a denial means "don't ask again": only the settings can help.
            val activity = context.findActivity()
            permanentlyDenied = activity != null && photoPermissions().none {
                activity.shouldShowRequestPermissionRationale(it)
            }
        }
    }

    BigIcon(TwinpicIcons.Photos)
    Title(stringResource(R.string.photos_title))
    Body(stringResource(R.string.photos_text))
    if (Build.VERSION.SDK_INT >= 34) {
        Spacer(Modifier.height(12.dp))
        Body(stringResource(R.string.photos_partial))
    }
    if (denied) {
        Spacer(Modifier.height(16.dp))
        Text(
            if (permanentlyDenied) {
                stringResource(R.string.photos_denied_permanent)
            } else {
                stringResource(R.string.photos_denied)
            },
            color = Coral,
            fontSize = 15.sp,
        )
    }
    Spacer(Modifier.height(28.dp))
    if (hasPhotoPermission(context)) {
        PrimaryButton(stringResource(R.string.next), onGranted)
    } else if (permanentlyDenied) {
        PrimaryButton(stringResource(R.string.open_settings)) { openAppSettings(context) }
    } else {
        PrimaryButton(stringResource(R.string.grant_photos)) { launcher.launch(photoPermissions()) }
    }
}

@Composable
private fun AlbumsStep(vm: AppViewModel, selection: Set<Long>?, onChange: (Set<Long>) -> Unit) {
    LaunchedEffect(Unit) { vm.loadAlbums() }
    BigIcon(TwinpicIcons.Album)
    Title(stringResource(R.string.albums_title))
    Body(stringResource(R.string.albums_text))
    Spacer(Modifier.height(20.dp))
    when {
        vm.loadingAlbums && vm.albums.isEmpty() -> CircularProgressIndicator(color = Coral)
        vm.albums.isEmpty() -> Body(stringResource(R.string.no_albums))
        selection != null -> AlbumList(vm.albums, selection, onChange)
    }
}

/** Shown when photo access was revoked after the first run. */
@Composable
fun PermissionScreen(onRequest: () -> Unit) {
    val context = LocalContext.current
    Column(
        Modifier.fillMaxSize().padding(32.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp, Alignment.CenterVertically),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        BigIcon(TwinpicIcons.Photos)
        Text(stringResource(R.string.no_access_title), fontSize = 26.sp, fontWeight = FontWeight.Bold, fontFamily = FontFamily.Serif)
        Body(stringResource(R.string.no_access_text))
        Button(onClick = onRequest) { Text(stringResource(R.string.grant_photos)) }
        TextButton(onClick = { openAppSettings(context) }) { Text(stringResource(R.string.open_app_settings)) }
    }
}
