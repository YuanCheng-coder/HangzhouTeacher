package com.hzedu.recruit.ui

import android.app.TimePickerDialog
import android.content.Context
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import java.time.LocalDateTime

@Composable
fun ReminderTimeCard(
    hour: Int,
    minute: Int,
    enabled: Boolean,
    onClick: () -> Unit,
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(16.dp))
            .background(MaterialTheme.colorScheme.surface)
            .clickable(onClick = onClick)
            .padding(horizontal = 16.dp, vertical = 14.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(modifier = Modifier.weight(1f)) {
            Text("每天更新提醒", fontWeight = FontWeight.SemiBold)
            Text(
                text = if (enabled) {
                    "下次提醒 ${nextReminderLabel(hour, minute)}，点这里修改"
                } else {
                    "提醒已关闭，点这里设定时间并打开"
                },
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.7f),
            )
        }
        Text(
            text = "%02d:%02d".format(hour, minute),
            color = MaterialTheme.colorScheme.primary,
            fontSize = 28.sp,
            fontWeight = FontWeight.Bold,
        )
    }
}

fun showReminderTimePicker(
    context: Context,
    hour: Int,
    minute: Int,
    onPicked: (Int, Int) -> Unit,
) {
    TimePickerDialog(
        context,
        { _, pickedHour, pickedMinute -> onPicked(pickedHour, pickedMinute) },
        hour,
        minute,
        true,
    ).show()
}

fun nextReminderLabel(hour: Int, minute: Int): String {
    val now = LocalDateTime.now()
    val todayAt = now.toLocalDate().atTime(hour, minute)
    val target = if (todayAt.isAfter(now.plusSeconds(5))) todayAt else todayAt.plusDays(1)
    val day = if (target.toLocalDate() == now.toLocalDate()) "今天" else "明天"
    return "$day %02d:%02d".format(hour, minute)
}
