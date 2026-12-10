package com.avshishi.app.ui.onboarding

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.avshishi.app.ui.SectionCard
import com.avshishi.app.ui.admin.AdminViewModel
import com.avshishi.app.ui.admin.CloudSection
import com.avshishi.app.ui.admin.LocalModelSection
import com.avshishi.app.ui.admin.MessageDialog
import com.avshishi.app.ui.admin.PermissionRows
import com.avshishi.app.ui.admin.WakeWordSection
import com.avshishi.app.ui.theme.AvColors

private const val STEPS = 6

@Composable
fun OnboardingScreen(vm: AdminViewModel, onDone: () -> Unit) {
    val settings by vm.settings.collectAsStateWithLifecycle()
    val s = settings ?: return
    var step by rememberSaveable { mutableIntStateOf(0) }

    Surface(color = AvColors.Background, modifier = Modifier.fillMaxSize()) {
        Column(Modifier.fillMaxSize().safeDrawingPadding().padding(20.dp)) {
            LinearProgressIndicator(progress = { (step + 1f) / STEPS }, modifier = Modifier.fillMaxWidth())
            Spacer(Modifier.height(20.dp))
            Column(Modifier.weight(1f).verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(14.dp)) {
                when (step) {
                    0 -> {
                        Text("שלום. אני אבשישי.", style = MaterialTheme.typography.headlineMedium, fontWeight = FontWeight.Bold, color = AvColors.Accent)
                        Text("העוזר האישי שלך, בעברית, באנגלית ובצרפתית.", style = MaterialTheme.typography.titleMedium)
                        SectionCard("כך אני עובד") {
                            Text("• המוח שלי רץ בטלפון עצמו. מה שאתה אומר לא יוצא ממנו.")
                            Text("• לפני כל פעולה אני מציג כרטיס, ופועל רק אחרי שתאשר.")
                            Text("• ענן (Gemini) רק אם תרצה, ורק אחרי שתראה בדיוק מה יישלח.")
                            Text("• WhatsApp, Google Photos, בנקאות ותשלומים: חסומים.")
                            Text("• אני זוכר העדפות והחלטות שביקשת, לא את השיחות עצמן.")
                        }
                    }
                    1 -> {
                        Text("הרשאות", style = MaterialTheme.typography.headlineSmall)
                        Text("שלוש הרשאות בלבד. אפשר לדלג ולתת אותן אחר כך.", color = AvColors.TextDim)
                        SectionCard("נדרש לתכונות") { PermissionRows() }
                    }
                    2 -> {
                        Text("המוח המקומי", style = MaterialTheme.typography.headlineSmall)
                        Text(
                            "כדי לענות בלי אינטרנט צריך להוריד פעם אחת מודל AI לטלפון. ההורדה ממשיכה ברקע, ואפשר להמשיך בינתיים.",
                            color = AvColors.TextDim,
                        )
                        LocalModelSection(vm, s)
                    }
                    3 -> {
                        Text("ענן (לא חובה)", style = MaterialTheme.typography.headlineSmall)
                        Text(
                            "מפתח Gemini חינמי מאפשר תשובות חזקות יותר כשתבחר בכך. אפשר לדלג ולהוסיף אחר כך במרכז הניהול.",
                            color = AvColors.TextDim,
                        )
                        CloudSection(vm, s)
                    }
                    4 -> {
                        Text("מילת הפעלה (לא חובה)", style = MaterialTheme.typography.headlineSmall)
                        Text(
                            "אפשר לומר \"אבשישי\" גם כשהאפליקציה סגורה. אבשישי יקשיב ברקע, יענה בקול, ויציג התראה קבועה. אפשר לדלג ולהפעיל אחר כך בקול ודיבור.",
                            color = AvColors.TextDim,
                        )
                        WakeWordSection(vm, s)
                    }
                    else -> {
                        Text("מוכן.", style = MaterialTheme.typography.headlineMedium, fontWeight = FontWeight.Bold, color = AvColors.Accent)
                        SectionCard("נסה לומר") {
                            if (s.wakeWordEnabled) Text("\"אבשישי\" ואחרי הצליל: \"מה השעה?\"")
                            Text("\"תזכיר לי מחר ב-9 להתקשר לרופא\"")
                            Text("\"תזכור שאני מעדיף פגישות בבוקר\"")
                            Text("\"מה אתה זוכר עליי?\"")
                            Text("\"Explain this in simple English\"")
                        }
                        SectionCard("פתיחה מהירה") {
                            Text("הגדר לחיצה כפולה על מקש הצד או אריח בהגדרות המהירות. ההוראות נמצאות במרכז הניהול ← אבטחה, גיבוי והפעלה מהירה.")
                        }
                    }
                }
            }
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                if (step > 0) TextButton(onClick = { step-- }) { Text("חזרה") } else Spacer(Modifier)
                if (step < STEPS - 1) Row {
                    if (step in 2..4) TextButton(onClick = { step++ }) { Text("דלג") }
                    Button(onClick = { step++ }) { Text("המשך") }
                } else Button(onClick = onDone) { Text("בוא נתחיל") }
            }
        }
    }
    MessageDialog(vm)
}
