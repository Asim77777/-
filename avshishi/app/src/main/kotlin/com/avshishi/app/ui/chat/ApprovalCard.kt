package com.avshishi.app.ui.chat

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.unit.dp
import com.avshishi.app.ActionExecutor
import com.avshishi.app.ApprovalCardModel
import com.avshishi.app.ui.Format
import com.avshishi.app.ui.tasks.TaskDraft
import com.avshishi.app.ui.tasks.TaskEditorDialog
import com.avshishi.app.ui.theme.AvColors
import com.avshishi.core.policy.ProposedAction

/**
 * Shows exactly what would happen, why approval is needed, and lets the user approve, edit or reject.
 * Closing without a choice changes nothing.
 */
@Composable
fun ApprovalCard(card: ApprovalCardModel, onApprove: (ProposedAction?) -> Unit, onDeny: () -> Unit) {
    var editing by remember { mutableStateOf(false) }
    var showSystem by remember { mutableStateOf(false) }
    val a = card.action

    Surface(
        shape = RoundedCornerShape(16.dp),
        color = AvColors.SurfaceHigh,
        border = BorderStroke(1.dp, AvColors.Approval),
        modifier = Modifier.fillMaxWidth(),
    ) {
        Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Text(
                when (a) {
                    is ProposedAction.CreateTask -> "משימה מוצעת"
                    is ProposedAction.SaveMemory -> "לשמור בזיכרון?"
                    is ProposedAction.DeleteMemory -> "למחוק מהזיכרון?"
                    is ProposedAction.SendToCloud -> "שליחה לענן (${a.provider})"
                    is ProposedAction.External -> "פעולה חיצונית: ${ActionExecutor.kindName(a.kind)} (סימולציה)"
                },
                style = MaterialTheme.typography.titleSmall,
                color = AvColors.Approval,
            )
            when (a) {
                is ProposedAction.CreateTask -> {
                    Text(a.title, style = MaterialTheme.typography.bodyLarge)
                    Text("מועד: ${Format.due(a.due)}  ·  קטגוריה: ${a.category}", style = MaterialTheme.typography.bodySmall, color = AvColors.TextDim)
                    if (a.due != null) Text("תישלח תזכורת בזמן הזה.", style = MaterialTheme.typography.bodySmall, color = AvColors.TextDim)
                }
                is ProposedAction.SaveMemory -> Text(a.content, style = MaterialTheme.typography.bodyLarge)
                is ProposedAction.DeleteMemory -> Text(a.content, style = MaterialTheme.typography.bodyLarge)
                is ProposedAction.SendToCloud -> {
                    Text("זה בדיוק מה שיישלח ל-Google Gemini:", style = MaterialTheme.typography.bodySmall, color = AvColors.TextDim)
                    Text(
                        a.payload,
                        style = MaterialTheme.typography.bodyMedium,
                        modifier = Modifier.fillMaxWidth().background(AvColors.Background, RoundedCornerShape(8.dp)).padding(10.dp),
                    )
                    val withMemories = card.cloud?.request?.systemPrompt?.contains("מידע שמור") == true
                    Text(
                        if (withMemories) "יחד עם הוראות המערכת, כולל פריטים מהזיכרון שלך (כך הגדרת)."
                        else "יחד עם הוראות המערכת: תאריך, שעה וכללי התנהגות. בלי מידע מהזיכרון שלך ובלי היסטוריית השיחה.",
                        style = MaterialTheme.typography.bodySmall, color = AvColors.TextDim,
                    )
                    TextButton(onClick = { showSystem = !showSystem }) { Text(if (showSystem) "הסתר הוראות מערכת" else "הצג הוראות מערכת") }
                    AnimatedVisibility(showSystem) {
                        Text(
                            card.cloud?.request?.systemPrompt.orEmpty(),
                            style = MaterialTheme.typography.bodySmall.copy(fontFamily = FontFamily.Monospace),
                            color = AvColors.TextDim,
                            modifier = Modifier.fillMaxWidth().background(AvColors.Background, RoundedCornerShape(8.dp)).padding(10.dp),
                        )
                    }
                    Text(
                        "שים לב: בשכבה החינמית של Gemini, Google עשויה להשתמש בתוכן לשיפור השירות.",
                        style = MaterialTheme.typography.bodySmall, color = AvColors.Approval,
                    )
                }
                is ProposedAction.External -> {
                    Text(a.summary, style = MaterialTheme.typography.bodyLarge)
                    Text("בגרסה הזו אין חיבור לשירות. אישור רק יירשם ביומן הפעילות.", style = MaterialTheme.typography.bodySmall, color = AvColors.TextDim)
                }
            }
            Text("למה צריך אישור: שום פעולה לא מתבצעת בלי אישור מפורש שלך.", style = MaterialTheme.typography.labelSmall, color = AvColors.TextDim)
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Button(
                    onClick = { onApprove(null) },
                    colors = ButtonDefaults.buttonColors(containerColor = AvColors.Approval, contentColor = AvColors.Background),
                ) { Text(if (a is ProposedAction.SendToCloud) "שלח" else "אשר") }
                if (a is ProposedAction.CreateTask || a is ProposedAction.SaveMemory) {
                    OutlinedButton(onClick = { editing = true }) { Text("ערוך") }
                }
                OutlinedButton(onClick = onDeny) { Text("דחה") }
            }
        }
    }

    if (editing) {
        when (a) {
            is ProposedAction.CreateTask -> TaskEditorDialog(
                initial = TaskDraft(a.title, a.due, a.category, a.notes),
                title = "עריכת משימה",
                confirmLabel = "אשר ושמור",
                onDismiss = { editing = false },
                onConfirm = { d -> editing = false; onApprove(ProposedAction.CreateTask(d.title, d.due, d.category, d.notes)) },
            )
            is ProposedAction.SaveMemory -> {
                var text by remember { mutableStateOf(a.content) }
                AlertDialog(
                    onDismissRequest = { editing = false },
                    title = { Text("עריכת זיכרון") },
                    text = { OutlinedTextField(text, { text = it }, modifier = Modifier.fillMaxWidth()) },
                    confirmButton = {
                        TextButton(onClick = {
                            editing = false
                            if (text.isNotBlank()) onApprove(a.copy(content = text.trim()))
                        }) { Text("אשר ושמור") }
                    },
                    dismissButton = { TextButton(onClick = { editing = false }) { Text("ביטול") } },
                )
            }
            else -> editing = false
        }
    }
}
