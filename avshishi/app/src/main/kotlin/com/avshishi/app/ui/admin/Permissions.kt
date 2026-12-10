package com.avshishi.app.ui.admin

import android.Manifest
import android.app.AlarmManager
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.provider.Settings
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import androidx.core.content.getSystemService
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LifecycleEventEffect
import com.avshishi.app.ui.theme.AvColors

object Perms {
    fun mic(c: Context) = granted(c, Manifest.permission.RECORD_AUDIO)
    fun notifications(c: Context) = Build.VERSION.SDK_INT < 33 || granted(c, Manifest.permission.POST_NOTIFICATIONS)
    fun exactAlarms(c: Context) = c.getSystemService<AlarmManager>()?.canScheduleExactAlarms() == true
    private fun granted(c: Context, p: String) = ContextCompat.checkSelfPermission(c, p) == PackageManager.PERMISSION_GRANTED
}

/** The three permissions Avshishi uses, each with its status and a button to grant it. Nothing else is requested. */
@Composable
fun PermissionRows() {
    val context = LocalContext.current
    var tick by remember { mutableIntStateOf(0) }
    LifecycleEventEffect(Lifecycle.Event.ON_RESUME) { tick++ }
    val launcher = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { tick++ }
    key(tick) { Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        PermissionRow(
            "מיקרופון", "כדי לדבר עם אבשישי: כשלחצת על המיקרופון, או ברקע אם הפעלת את מילת ההפעלה \"אבשישי\".", Perms.mic(context),
        ) { launcher.launch(Manifest.permission.RECORD_AUDIO) }
        PermissionRow(
            "התראות", "כדי להציג תזכורות, אישורים לפעולות ממילת ההפעלה, ואת ההתראה הקבועה של ההאזנה.", Perms.notifications(context),
        ) { if (Build.VERSION.SDK_INT >= 33) launcher.launch(Manifest.permission.POST_NOTIFICATIONS) }
        PermissionRow(
            "תזכורות בזמן מדויק", "בלי זה התזכורת עלולה להגיע באיחור של כמה דקות.", Perms.exactAlarms(context),
        ) {
            context.startActivity(
                Intent(Settings.ACTION_REQUEST_SCHEDULE_EXACT_ALARM, Uri.parse("package:${context.packageName}"))
                    .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK),
            )
        }
    } }
}

@Composable
private fun PermissionRow(title: String, why: String, granted: Boolean, request: () -> Unit) {
    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
        Column(Modifier.weight(1f)) {
            Text(title, style = MaterialTheme.typography.bodyLarge)
            Text(why, style = MaterialTheme.typography.bodySmall, color = AvColors.TextDim)
        }
        if (granted) Text("ניתנה ✓", color = AvColors.Ok, style = MaterialTheme.typography.labelLarge)
        else OutlinedButton(onClick = request) { Text("אפשר") }
    }
}
