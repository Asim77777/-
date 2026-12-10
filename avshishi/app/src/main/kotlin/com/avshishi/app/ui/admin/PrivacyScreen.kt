package com.avshishi.app.ui.admin

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.avshishi.app.ui.AvTopBar
import com.avshishi.app.ui.SectionCard
import com.avshishi.app.ui.SwitchRow
import com.avshishi.app.ui.theme.AvColors

@Composable
fun PrivacyScreen(vm: AdminViewModel, onBack: () -> Unit) {
    val settings by vm.settings.collectAsStateWithLifecycle()
    val s = settings ?: return
    Scaffold(containerColor = AvColors.Background, topBar = { AvTopBar("פרטיות, הרשאות ומדיניות", onBack) }) { padding ->
        Column(
            Modifier.fillMaxSize().padding(padding).verticalScroll(rememberScrollState()).padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            SectionCard("הרשאות", subtitle = "אבשישי מבקש רק את ההרשאות האלה. אין גישה לתמונות, לאנשי קשר, להודעות או לאפליקציות אחרות.") {
                PermissionRows()
            }
            SectionCard("מדיניות קבועה", subtitle = "הכללים האלה קבועים בקוד ואי אפשר לכבות אותם.", accent = AvColors.AccentDim) {
                Rule("כל פעולה דורשת אישור מפורש שלך, גם פעולה שגרתית.")
                Rule("אין תשובה או סגירת כרטיס = אין פעולה.")
                Rule("WhatsApp ו-Google Photos: חסומים לחלוטין.", AvColors.Danger)
                Rule("בנקאות ותשלומים: חסומים.", AvColors.Danger)
                Rule("פעולות חיצוניות (מייל, יומן, הודעות, שיחות): סימולציה בלבד בגרסה זו. שום דבר לא נשלח.")
                Rule("שליחה לענן: רק אחרי שראית בדיוק מה יישלח ואישרת.")
                Rule("אבשישי לעולם לא יאמר שביצע פעולה שלא ביצע.")
                Rule("כל פעולה, אישור, דחייה ושינוי הגדרה נרשמים ביומן הפעילות.")
                Rule("מילת ההפעלה: השמע נבדק רק בזיכרון הטלפון, 100 אלפיות שנייה בכל פעם, ולא נשמר ולא נשלח.")
                Rule("אחרי \"אבשישי\" כשהטלפון נעול: רק שאלות כלליות. זיכרון, משימות ופעולות רק אחרי פתיחת הנעילה.")
                Rule("פעולה שהוצעה בבקשה קולית מאושרת רק בלחיצה בהתראה או באפליקציה, לעולם לא בקול. אישור בהתראה מחייב פתיחת נעילה.")
            }
            SectionCard("זיכרון") {
                SwitchRow(
                    "לשמור אוטומטית כשאתה אומר \"תזכור ש…\"", s.autoSaveMemories,
                    { v -> vm.update("שמירה אוטומטית של זיכרונות: ${if (v) "פעיל" else "כבוי"}") { it.copy(autoSaveMemories = v) } },
                    hint = "כבוי = גם בקשה מפורשת לזכור תוצג לאישור. זיכרון שאבשישי מציע בעצמו תמיד דורש אישור.",
                )
                Text(
                    "נשמרים רק החלטות, העדפות ועובדות שביקשת, לא תמלול של השיחות. השיחה הנוכחית נמחקת כשאתה פותח שיחה חדשה.",
                    style = MaterialTheme.typography.bodySmall, color = AvColors.TextDim,
                )
            }
            SectionCard("מה עובד בלי אינטרנט") {
                Rule("שיחה עם המודל המקומי (אחרי שהורד)", AvColors.Ok)
                Rule("זיכרון, משימות ותזכורות", AvColors.Ok)
                Rule("זיהוי דיבור, אם יש חבילת שפה מקומית", AvColors.Ok)
                Rule("מילת ההפעלה \"אבשישי\"", AvColors.Ok)
                Rule("הקראה בקול מקומי", AvColors.Ok)
                Rule("גיבוי ושחזור", AvColors.Ok)
                Rule("ענן (Gemini) והורדת מודלים: דורשים אינטרנט", AvColors.Approval)
            }
            SectionCard("איפה הנתונים שלך") {
                Text(
                    "הכול נשמר רק בטלפון, במסד נתונים מוצפן (SQLCipher). מפתח ההצפנה ומפתח ה-API שמורים ב-Android Keystore. " +
                        "הגיבוי האוטומטי של אנדרואיד כבוי, כדי שהנתונים לא יעלו לענן בלי ידיעתך. גיבוי נעשה רק ידנית, בקובץ מוצפן בסיסמה שלך.",
                    style = MaterialTheme.typography.bodyMedium,
                )
            }
        }
    }
}

@Composable
private fun Rule(text: String, color: Color = AvColors.Accent) {
    Row {
        Text("•", color = color)
        androidx.compose.foundation.layout.Spacer(Modifier.width(8.dp))
        Text(text, style = MaterialTheme.typography.bodyMedium)
    }
}
