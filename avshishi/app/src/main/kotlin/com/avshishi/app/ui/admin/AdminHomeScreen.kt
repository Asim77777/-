package com.avshishi.app.ui.admin

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.filled.History
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.Memory
import androidx.compose.material.icons.filled.RecordVoiceOver
import androidx.compose.material.icons.filled.Shield
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.avshishi.app.ai.DownloadState
import com.avshishi.app.ai.EngineState
import com.avshishi.app.ui.AvTopBar
import com.avshishi.app.ui.SectionCard
import com.avshishi.app.ui.StatusLine
import com.avshishi.app.ui.theme.AvColors
import com.avshishi.core.router.RouterMode

object AdminRoutes {
    const val MODELS = "admin/models"
    const val VOICE = "admin/voice"
    const val PRIVACY = "admin/privacy"
    const val AUDIT = "admin/audit"
    const val SECURITY = "admin/security"
}

@Composable
fun AdminHomeScreen(vm: AdminViewModel, open: (String) -> Unit) {
    val settings by vm.settings.collectAsStateWithLifecycle()
    val download by vm.download.collectAsStateWithLifecycle()
    val engine by vm.engine.collectAsStateWithLifecycle()
    val online by vm.online.collectAsStateWithLifecycle()
    val cloudKey by vm.cloudKeySet.collectAsStateWithLifecycle()
    val s = settings ?: return

    Scaffold(containerColor = AvColors.Background, topBar = { AvTopBar("מרכז ניהול") }) { padding ->
        LazyColumn(Modifier.fillMaxSize().padding(padding), contentPadding = PaddingValues(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            item {
                SectionCard("מצב המערכת") {
                    val local = when {
                        download != DownloadState.Ready -> "לא הותקן" to false
                        engine is EngineState.Ready -> "פעיל (${(engine as EngineState.Ready).backend})" to true
                        engine is EngineState.Failed -> "שגיאה" to false
                        else -> "מותקן" to true
                    }
                    StatusLine("מודל מקומי", local.first, local.second)
                    StatusLine("ענן (Gemini)", if (cloudKey) "מוגדר, באישור בלבד" else "לא מוגדר", if (cloudKey) true else null)
                    StatusLine(
                        "ניתוב",
                        when (s.routerMode) {
                            RouterMode.LOCAL_ONLY -> "מקומי בלבד"
                            RouterMode.HYBRID -> "משולב"
                            RouterMode.CLOUD_PREFERRED -> "ענן קודם (באישור)"
                        },
                        null,
                    )
                    StatusLine("רשת", if (online) "מחובר" else "לא מחובר", if (online) true else null)
                    StatusLine("נעילה", if (s.appLockEnabled) "פעילה" else "כבויה", s.appLockEnabled)
                }
            }
            item { NavRow(Icons.Filled.Memory, "מודלים ומוח", "מודל מקומי, מנוע, ניתוב וענן", AdminRoutes.MODELS, open) }
            item { NavRow(Icons.Filled.RecordVoiceOver, "קול ודיבור", "קול גברי, גובה ומהירות, זיהוי דיבור", AdminRoutes.VOICE, open) }
            item { NavRow(Icons.Filled.Shield, "פרטיות, הרשאות ומדיניות", "מה מותר, מה חסום, ומה עובד בלי אינטרנט", AdminRoutes.PRIVACY, open) }
            item { NavRow(Icons.Filled.History, "יומן פעילות", "כל פעולה, אישור ודחייה", AdminRoutes.AUDIT, open) }
            item { NavRow(Icons.Filled.Lock, "אבטחה, גיבוי והפעלה מהירה", "נעילה, גיבוי מוצפן, מקש צד ואריח", AdminRoutes.SECURITY, open) }
        }
    }
}

@Composable
private fun NavRow(icon: ImageVector, title: String, subtitle: String, route: String, open: (String) -> Unit) {
    Surface(
        shape = RoundedCornerShape(16.dp), color = AvColors.Surface, border = BorderStroke(1.dp, AvColors.Outline),
        modifier = Modifier.fillMaxWidth().clickable { open(route) },
    ) {
        Row(Modifier.padding(16.dp), verticalAlignment = Alignment.CenterVertically) {
            Icon(icon, contentDescription = null, tint = AvColors.Accent)
            Spacer(Modifier.width(14.dp))
            Column(Modifier.weight(1f)) {
                Text(title, style = MaterialTheme.typography.titleSmall)
                Text(subtitle, style = MaterialTheme.typography.bodySmall, color = AvColors.TextDim)
            }
            Icon(Icons.AutoMirrored.Filled.KeyboardArrowRight, contentDescription = null, tint = AvColors.TextDim)
        }
    }
}
