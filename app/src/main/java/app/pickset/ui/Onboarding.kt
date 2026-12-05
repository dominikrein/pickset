package app.pickset.ui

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
import app.pickset.AppViewModel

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
            Step.WELCOME -> PrimaryButton("Los geht's") { step = Step.HOW }
            Step.HOW -> PrimaryButton("Weiter") { step = Step.PHOTOS }
            Step.PHOTOS -> Unit // the permission step has its own buttons
            Step.ALBUMS -> Button(
                onClick = {
                    selection?.let { vm.setAlbums(it) }
                    onFinish()
                },
                enabled = !selection.isNullOrEmpty(),
                modifier = Modifier.fillMaxWidth().height(56.dp),
            ) { Text(albumButtonLabel(selection), fontSize = 16.sp, fontWeight = FontWeight.SemiBold) }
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
    BigIcon(PicksetIcons.Collection)
    Title("Willkommen bei Pickset")
    Body(
        "Pickset findet ähnliche Fotos in deiner Galerie, zeigt sie nebeneinander mit gleichem Zoom " +
            "und hilft dir, nur die besten zu behalten.",
    )
    Spacer(Modifier.height(20.dp))
    FeatureRow(
        PicksetIcons.Lock,
        "Alles bleibt auf deinem Handy",
        "Pickset hat keinen Internetzugriff. Fotos werden nur auf dem Gerät analysiert.",
    )
}

@Composable
private fun HowStep() {
    Title("So funktioniert's")
    FeatureRow(
        PicksetIcons.Collection,
        "Kollektionen pro Tag",
        "Fotos, die kurz nacheinander entstanden sind und sich ähneln, landen in einer Kollektion.",
    )
    FeatureRow(
        PicksetIcons.Area,
        "Vergleichszoom",
        "Alle Fotos einer Kollektion zeigen denselben Ausschnitt. Den wählst du in der Minikarte unten links: " +
            "Gesicht, ganzes Bild oder ein Bereich, mit 2×, 3× oder 5×.",
    )
    FeatureRow(
        PicksetIcons.Tip,
        "Tipp",
        "Das schärfste Foto mit offenen Augen bekommt einen goldenen Rahmen.",
    )
    FeatureRow(
        PicksetIcons.Shaky,
        "Warnhinweise",
        "Symbole am Vorschaubild zeigen, wenn ein Foto unscharf oder verwackelt ist oder jemand die Augen zu hat.",
    )
    FeatureRow(
        PicksetIcons.Cross,
        "Schlechte antippen",
        "Tippe auf Fotos, die weg können: Sie bekommen ein rotes X. Alles ohne X bleibt. " +
            "Lange drücken zeigt ein Foto im Vollbild. " +
            "Lieber die besten antippen? Das lässt sich in den Einstellungen umstellen.",
        iconTint = Reject,
    )
    FeatureRow(
        PicksetIcons.Trash,
        "Aufräumen",
        "Aussortierte verschiebst du am Ende in den Papierkorb, immer mit Bestätigung durch Android. " +
            "Dort lassen sie sich 30 Tage lang wiederherstellen.",
    )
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

    BigIcon(PicksetIcons.Photos)
    Title("Zugriff auf deine Fotos")
    Body(
        "Damit Pickset ähnliche Fotos findet, muss es deine Galerie lesen dürfen. " +
            "Die Fotos werden nur auf dem Gerät analysiert und nie hochgeladen.",
    )
    if (Build.VERSION.SDK_INT >= 34) {
        Spacer(Modifier.height(12.dp))
        Body("Du kannst auch nur ausgewählte Fotos freigeben und später jederzeit mehr erlauben.")
    }
    if (denied) {
        Spacer(Modifier.height(16.dp))
        Text(
            if (permanentlyDenied) {
                "Der Zugriff wurde abgelehnt. Du kannst ihn in den App-Einstellungen unter „Berechtigungen“ erteilen."
            } else {
                "Ohne Zugriff auf Fotos kann Pickset nichts sortieren."
            },
            color = Coral,
            fontSize = 15.sp,
        )
    }
    Spacer(Modifier.height(28.dp))
    if (hasPhotoPermission(context)) {
        PrimaryButton("Weiter", onGranted)
    } else if (permanentlyDenied) {
        PrimaryButton("Einstellungen öffnen") { openAppSettings(context) }
    } else {
        PrimaryButton("Fotos freigeben") { launcher.launch(photoPermissions()) }
    }
}

@Composable
private fun AlbumsStep(vm: AppViewModel, selection: Set<Long>?, onChange: (Set<Long>) -> Unit) {
    LaunchedEffect(Unit) { vm.loadAlbums() }
    BigIcon(PicksetIcons.Album)
    Title("Welche Alben?")
    Body("Wähle die Alben, die du aufräumen willst. Das lässt sich später in der Tagesübersicht ändern.")
    Spacer(Modifier.height(20.dp))
    when {
        vm.loadingAlbums && vm.albums.isEmpty() -> CircularProgressIndicator(color = Coral)
        vm.albums.isEmpty() -> Body("Keine Alben gefunden.")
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
        BigIcon(PicksetIcons.Photos)
        Text("Kein Zugriff auf Fotos", fontSize = 26.sp, fontWeight = FontWeight.Bold, fontFamily = FontFamily.Serif)
        Body("Pickset braucht Zugriff auf deine Galerie, um ähnliche Fotos zu finden. Alles bleibt auf dem Gerät.")
        Button(onClick = onRequest) { Text("Fotos freigeben") }
        TextButton(onClick = { openAppSettings(context) }) { Text("App-Einstellungen öffnen") }
    }
}
