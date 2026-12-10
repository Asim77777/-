package com.avshishi.app.ui.admin

import android.Manifest
import android.annotation.SuppressLint
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.PowerManager
import android.provider.Settings
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Slider
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import androidx.core.content.getSystemService
import androidx.core.net.toUri
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LifecycleEventEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.avshishi.app.data.AppSettings
import com.avshishi.app.ui.SectionCard
import com.avshishi.app.ui.StatusLine
import com.avshishi.app.ui.SwitchRow
import com.avshishi.app.ui.theme.AvColors
import com.avshishi.app.voice.MicUser
import com.avshishi.app.voice.WakeStatus
import com.avshishi.app.voice.WakeUnavailable
import com.avshishi.core.wake.WakeKeywords
import java.time.Instant
import java.time.ZoneId
import java.time.format.DateTimeFormatter

private val clock = DateTimeFormatter.ofPattern("HH:mm:ss")

fun wakeStatusText(st: WakeStatus, enabled: Boolean): Pair<String, Boolean?> = when (st) {
    WakeStatus.Listening -> "מקשיב" to true
    WakeStatus.Answering -> "שומע בקשה" to true
    WakeStatus.Starting -> "מתחיל…" to null
    is WakeStatus.Paused -> when {
        st.byUser -> "מושהה (מההתראה)"
        MicUser.CALL in st.users -> "מושהה בזמן שיחה"
        st.users.isEmpty() -> "המיקרופון תפוס באפליקציה אחרת"
        else -> "מושהה בזמן שימוש באפליקציה"
    } to null
    is WakeStatus.Unavailable -> when (st.reason) {
        WakeUnavailable.NOT_INCLUDED -> "לא כלול בגרסה הזו"
        WakeUnavailable.NATIVE_FAILED -> "הרכיב לא נטען בטלפון הזה"
        WakeUnavailable.NO_SPELLINGS -> "תקלה במודל"
    } to false
    WakeStatus.NeedsTap -> "אנדרואיד עצר את ההאזנה. פתח את האפליקציה כדי להמשיך" to false
    WakeStatus.NoPermission -> "חסרה הרשאת מיקרופון" to false
    WakeStatus.Off -> (if (enabled) "לא פועל כרגע" else "כבוי") to (if (enabled) false else null)
}

private fun Context.granted(p: String) = ContextCompat.checkSelfPermission(this, p) == PackageManager.PERMISSION_GRANTED

@Composable
fun WakeWordSection(vm: AdminViewModel, s: AppSettings) {
    val context = LocalContext.current
    val status by vm.wakeStatus.collectAsStateWithLifecycle()
    val lastHeard by vm.wakeLastHeard.collectAsStateWithLifecycle()
    var tick by remember { mutableIntStateOf(0) }
    LifecycleEventEffect(Lifecycle.Event.ON_RESUME) { tick++ }

    val askPermissions = rememberLauncherForActivityResult(ActivityResultContracts.RequestMultiplePermissions()) { result ->
        tick++
        if (result[Manifest.permission.RECORD_AUDIO] == true || context.granted(Manifest.permission.RECORD_AUDIO)) vm.setWakeWord(true, context)
    }

    SectionCard(
        "מילת הפעלה: \"אבשישי\"",
        subtitle = "אמור \"אבשישי\" גם כשהאפליקציה סגורה והמסך כבוי, ואחר כך את הבקשה. התשובה מוקראת בקול.",
    ) {
        if (!vm.wakeIncluded) {
            Text("בגרסה הזו אין את רכיב מילת ההפעלה. התקן את הגרסה מדף ה-Releases.", color = AvColors.Approval, style = MaterialTheme.typography.bodySmall)
        }
        SwitchRow(
            "להקשיב למילה \"אבשישי\"", s.wakeWordEnabled,
            { on ->
                if (on && !context.granted(Manifest.permission.RECORD_AUDIO)) {
                    askPermissions.launch(arrayOf(Manifest.permission.RECORD_AUDIO, Manifest.permission.POST_NOTIFICATIONS))
                } else {
                    vm.setWakeWord(on, context)
                }
            },
            hint = "הזיהוי נעשה על הטלפון. השמע לא נשמר ולא נשלח.",
        )
        val (text, good) = wakeStatusText(status, s.wakeWordEnabled)
        StatusLine("מצב", text, good)
        if (s.wakeWordEnabled) {
            Text(
                lastHeard?.let { "זוהה לאחרונה: ${Instant.ofEpochMilli(it).atZone(ZoneId.systemDefault()).format(clock)}" }
                    ?: "בדיקה חיה: אמור \"אבשישי\". תשמע צליל קצר, והשעה תופיע כאן.",
                style = MaterialTheme.typography.bodySmall, color = AvColors.TextDim,
            )
        }

        var level by remember(s.wakeThreshold) { mutableFloatStateOf(WakeKeywords.levelFor(s.wakeThreshold).toFloat()) }
        Text("רגישות: ${level.toInt()} מתוך ${WakeKeywords.LEVELS}", style = MaterialTheme.typography.bodyMedium)
        Slider(
            level, { level = it },
            valueRange = 1f..WakeKeywords.LEVELS.toFloat(), steps = WakeKeywords.LEVELS - 2,
            onValueChangeFinished = { vm.setWakeLevel(level.toInt()) },
        )
        Text(
            "נמוכה = פחות הפעלות בטעות, אבל צריך לומר ברור. גבוהה = מגיב בקלות, אבל עלול להתעורר גם ממילים דומות.",
            style = MaterialTheme.typography.bodySmall, color = AvColors.TextDim,
        )

        Button(onClick = {
            if (context.granted(Manifest.permission.RECORD_AUDIO)) vm.startCalibration()
            else askPermissions.launch(arrayOf(Manifest.permission.RECORD_AUDIO))
        }, enabled = vm.wakeIncluded) { Text("כיול לקול שלך") }
        Text(
            if (s.wakeCalibrated) "מכויל לקול שלך." else "עדיין לא כויל. מומלץ: 30 שניות במקום שקט, ומשפר מאוד את הזיהוי.",
            style = MaterialTheme.typography.bodySmall, color = if (s.wakeCalibrated) AvColors.Ok else AvColors.Approval,
        )
        if (s.wakeCalibrated) TextButton(onClick = { vm.resetWakeCalibration() }) { Text("חזור להגדרות ברירת המחדל") }

        key(tick) { BatteryRow(context) }

        Text(
            "כל עוד ההאזנה פעילה: הנקודה הירוקה של המיקרופון דולקת, יש התראה קבועה, והסוללה מתרוקנת מהר יותר. " +
                "בזמן שיחה, ובזמן שאבשישי מדבר או מקשיב בתוך האפליקציה, ההאזנה מושהית. " +
                "כשהטלפון נעול, אבשישי עונה רק על שאלות כלליות; זיכרון, משימות ופעולות רק אחרי פתיחת הנעילה. " +
                "פעולה שאבשישי מציע מחכה לאישור שלך בהתראה, לעולם לא באישור קולי.",
            style = MaterialTheme.typography.bodySmall, color = AvColors.TextDim,
        )
        Text(
            "אחרי הפעלה מחדש של הטלפון, אנדרואיד לא מאפשר לאפליקציה לפתוח את המיקרופון בעצמה: תופיע התראה \"הקש כדי להפעיל את אבשישי\", והקשה אחת מחזירה את ההאזנה.",
            style = MaterialTheme.typography.bodySmall, color = AvColors.TextDim,
        )
    }
    CalibrationDialog(vm)
}

@SuppressLint("BatteryLife") // a personal, sideloaded assistant that must keep listening
@Composable
private fun BatteryRow(context: Context) {
    val pm = context.getSystemService<PowerManager>()
    val unrestricted = pm?.isIgnoringBatteryOptimizations(context.packageName) == true
    StatusLine("פעולה ברקע", if (unrestricted) "ללא הגבלת סוללה" else "מוגבלת על ידי חיסכון בסוללה", unrestricted)
    if (!unrestricted) {
        OutlinedButton(onClick = {
            runCatching {
                context.startActivity(
                    Intent(Settings.ACTION_REQUEST_IGNORE_BATTERY_OPTIMIZATIONS, "package:${context.packageName}".toUri())
                        .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK),
                )
            }
        }) { Text("אפשר לאבשישי לפעול ברקע") }
    }
    Text(
        "בסמסונג, בנוסף: הגדרות ← סוללה ← הגבלות שימוש ברקע ← \"אפליקציות שאף פעם לא נכנסות למצב שינה\" ← הוסף את אבשישי. " +
            "וגם: הגדרות ← אפליקציות ← אבשישי ← סוללה ← \"ללא הגבלה\".",
        style = MaterialTheme.typography.bodySmall, color = AvColors.TextDim,
    )
}

@Composable
private fun CalibrationDialog(vm: AdminViewModel) {
    val st by vm.calibration.collectAsStateWithLifecycle()
    if (st == CalibrationUi.Idle) return
    val finished = st is CalibrationUi.Done || st is CalibrationUi.Failed
    AlertDialog(
        onDismissRequest = { if (finished) vm.closeCalibration() },
        title = { Text("כיול לקול שלך") },
        text = {
            Column(Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                when (val x = st) {
                    is CalibrationUi.GetReady -> {
                        Text("הקלטה ${x.n} מתוך ${AdminViewModel.WAKE_CLIPS}: התכונן…")
                        LinearProgressIndicator(progress = { (x.n - 1f) / (AdminViewModel.WAKE_CLIPS + 1) }, Modifier.fillMaxWidth())
                    }
                    is CalibrationUi.SayWord -> {
                        Text("אמור עכשיו: \"אבשישי\"", style = MaterialTheme.typography.headlineSmall, color = AvColors.Accent)
                        Text("הקלטה ${x.n} מתוך ${AdminViewModel.WAKE_CLIPS}. בקול ובקצב הרגילים שלך.", color = AvColors.TextDim)
                        LinearProgressIndicator(Modifier.fillMaxWidth())
                    }
                    CalibrationUi.SpeakNormally -> {
                        Text("עכשיו דבר 10 שניות על כל דבר, בלי לומר \"אבשישי\".", style = MaterialTheme.typography.titleMedium)
                        Text("למשל: ספר מה עשית היום. כך אבשישי לומד מה לא להפעיל.", color = AvColors.TextDim)
                        LinearProgressIndicator(Modifier.fillMaxWidth())
                    }
                    CalibrationUi.Analyzing -> {
                        Text("בודק את ההקלטות על הטלפון…")
                        LinearProgressIndicator(Modifier.fillMaxWidth())
                    }
                    is CalibrationUi.Done -> {
                        Text("הכיול נשמר. זוהו ${x.caught} מתוך ${x.of} הקלטות, בלי הפעלות בטעות. רגישות: ${x.level} מתוך ${WakeKeywords.LEVELS}.", color = AvColors.Ok)
                        Text("ההקלטות נמחקו. נשמרו רק הכתיבים והרגישות שנבחרו.", color = AvColors.TextDim, style = MaterialTheme.typography.bodySmall)
                    }
                    is CalibrationUi.Failed -> Text(x.text, color = AvColors.Approval)
                    CalibrationUi.Idle -> Unit
                }
            }
        },
        confirmButton = {
            if (finished) TextButton(onClick = { vm.closeCalibration() }) { Text("סגור") }
        },
        dismissButton = {
            if (!finished) TextButton(onClick = { vm.closeCalibration() }) { Text("ביטול") }
        },
    )
}
