package com.avshishi.app.ui.admin

import android.content.Context
import android.content.ContextWrapper
import android.content.Intent
import android.net.Uri
import android.provider.Settings
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.unit.dp
import androidx.fragment.app.FragmentActivity
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.avshishi.app.security.AppLock
import com.avshishi.app.ui.AvTopBar
import com.avshishi.app.ui.SectionCard
import com.avshishi.app.ui.SwitchRow
import com.avshishi.app.ui.theme.AvColors
import java.time.LocalDate

tailrec fun Context.findFragmentActivity(): FragmentActivity? = when (this) {
    is FragmentActivity -> this
    is ContextWrapper -> baseContext.findFragmentActivity()
    else -> null
}

private const val MIN_PASSWORD = 8

@Composable
fun SecurityScreen(vm: AdminViewModel, onBack: () -> Unit) {
    val settings by vm.settings.collectAsStateWithLifecycle()
    val busy by vm.busy.collectAsStateWithLifecycle()
    val s = settings ?: return
    val context = LocalContext.current
    val activity = context.findFragmentActivity()
    val lockAvailable = activity?.let { AppLock.available(it) } == true

    var exportPassword by remember { mutableStateOf<CharArray?>(null) }
    var askExportPassword by remember { mutableStateOf(false) }
    var importUri by remember { mutableStateOf<Uri?>(null) }

    val createDoc = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("application/octet-stream")) { uri ->
        val pwd = exportPassword
        exportPassword = null
        if (uri != null && pwd != null) vm.export(uri, pwd) else pwd?.fill(' ')
    }
    val openDoc = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri -> importUri = uri }

    Scaffold(containerColor = AvColors.Background, topBar = { AvTopBar("אבטחה, גיבוי והפעלה מהירה", onBack) }) { padding ->
        Column(
            Modifier.fillMaxSize().padding(padding).verticalScroll(rememberScrollState()).padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            SectionCard("נעילת האפליקציה") {
                SwitchRow(
                    "לנעול בטביעת אצבע, פנים או קוד", s.appLockEnabled,
                    { v ->
                        if (v) vm.update("נעילת אפליקציה: פעילה") { it.copy(appLockEnabled = true) }
                        else if (activity != null && lockAvailable) {
                            // Turning protection off needs the owner's confirmation.
                            AppLock.prompt(activity, onSuccess = { vm.update("נעילת אפליקציה: כבויה") { it.copy(appLockEnabled = false) } }, onFail = {})
                        } else vm.update("נעילת אפליקציה: כבויה") { it.copy(appLockEnabled = false) }
                    },
                    hint = "ננעל בכל פתיחה ואחרי 2 דקות ברקע.",
                )
                if (!lockAvailable) Text(
                    "לא מוגדרת נעילת מסך בטלפון, ולכן הנעילה לא פעילה. הגדר נעילת מסך (קוד, טביעת אצבע) בהגדרות הטלפון.",
                    color = AvColors.Approval, style = MaterialTheme.typography.bodySmall,
                )
            }

            SectionCard("גיבוי מוצפן", subtitle = "זיכרונות, משימות, הגדרות ויומן, בקובץ מוצפן (AES-256) בסיסמה שתבחר. מפתח ה-API והמודל לא נכללים.") {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Button(onClick = { askExportPassword = true }, enabled = !busy) { Text("שמור גיבוי") }
                    OutlinedButton(onClick = { openDoc.launch(arrayOf("*/*")) }, enabled = !busy) { Text("שחזר מגיבוי") }
                }
                Text(
                    "אפשר לשמור את הקובץ בתיקיית ההורדות, בכרטיס זיכרון או בכל אחסון שתבחר. בלי הסיסמה אי אפשר לשחזר.",
                    style = MaterialTheme.typography.bodySmall, color = AvColors.TextDim,
                )
            }

            SectionCard("הפעלה מהירה", subtitle = "במקום מילת הפעלה, שתי נגיעות פותחות את אבשישי ישר להאזנה.") {
                Step("1", "מקש הצד (סמסונג): הגדרות ← תכונות מתקדמות ← מקש צד (Side button) ← לחיצה כפולה ← פתח אפליקציה ← אבשישי.")
                Step("2", "אריח בהגדרות המהירות: משוך את שורת ההתראות פעמיים למטה ← עריכה (עיפרון) ← גרור את \"אבשישי\" לאריחים הפעילים.")
                Step("3", "לחיצה ארוכה על אייקון האפליקציה ← \"הקשב\". אפשר גם לגרור את הקיצור למסך הבית.")
                Step("4", "עוזר דיגיטלי (לא בטוח שנתמך): הגדרות ← אפליקציות ← אפליקציות ברירת מחדל ← אפליקציית עוזר דיגיטלי. אם אבשישי מופיע, בחר בו.")
                OutlinedButton(onClick = {
                    runCatching { context.startActivity(Intent(Settings.ACTION_MANAGE_DEFAULT_APPS_SETTINGS).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)) }
                }) { Text("פתח אפליקציות ברירת מחדל") }
            }
        }
    }

    if (askExportPassword) PasswordDialog(
        title = "סיסמה לגיבוי",
        confirmTwice = true,
        warning = "בחר סיסמה חזקה ושמור אותה. אין דרך לשחזר אותה.",
        onDismiss = { askExportPassword = false },
    ) { pwd ->
        askExportPassword = false
        exportPassword = pwd
        createDoc.launch("avshishi-backup-${LocalDate.now()}.avsb")
    }
    importUri?.let { uri ->
        PasswordDialog(
            title = "שחזור מגיבוי",
            confirmTwice = false,
            warning = "השחזור מחליף את כל הזיכרונות והמשימות הנוכחיים בתוכן הגיבוי.",
            onDismiss = { importUri = null },
        ) { pwd ->
            importUri = null
            vm.import(uri, pwd)
        }
    }
    MessageDialog(vm)
}

@Composable
private fun Step(n: String, text: String) {
    Row {
        Text("$n.", color = AvColors.Accent, modifier = Modifier.padding(end = 8.dp))
        Text(text, style = MaterialTheme.typography.bodyMedium)
    }
}

@Composable
private fun PasswordDialog(title: String, confirmTwice: Boolean, warning: String, onDismiss: () -> Unit, onConfirm: (CharArray) -> Unit) {
    var p1 by remember { mutableStateOf("") }
    var p2 by remember { mutableStateOf("") }
    val tooShort = confirmTwice && p1.length < MIN_PASSWORD
    val mismatch = confirmTwice && p1 != p2
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(title) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(warning, style = MaterialTheme.typography.bodySmall, color = AvColors.Approval)
                OutlinedTextField(
                    p1, { p1 = it }, label = { Text("סיסמה") }, singleLine = true,
                    visualTransformation = PasswordVisualTransformation(),
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Password),
                    modifier = Modifier.fillMaxWidth(),
                )
                if (confirmTwice) {
                    OutlinedTextField(
                        p2, { p2 = it }, label = { Text("שוב, לאימות") }, singleLine = true,
                        visualTransformation = PasswordVisualTransformation(),
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Password),
                        modifier = Modifier.fillMaxWidth(),
                    )
                    if (p1.isNotEmpty() && tooShort) Text("לפחות $MIN_PASSWORD תווים.", color = AvColors.Danger, style = MaterialTheme.typography.bodySmall)
                    else if (p2.isNotEmpty() && mismatch) Text("הסיסמאות לא תואמות.", color = AvColors.Danger, style = MaterialTheme.typography.bodySmall)
                }
            }
        },
        confirmButton = {
            TextButton(onClick = { onConfirm(p1.toCharArray()); p1 = ""; p2 = "" }, enabled = p1.isNotEmpty() && !tooShort && !mismatch) { Text("המשך") }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("ביטול") } },
    )
}
