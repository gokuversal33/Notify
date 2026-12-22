package com.example.notify.composables

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.colorResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.notify.R
import com.example.notify.domain.TaskStatus
import com.example.notify.ui.theme.fontFamily

@Composable
fun Chip(text: String, background: Color, textColor: Color, modifier: Modifier = Modifier) {
    Text(
        text = text,
        color = textColor,
        fontSize = 12.sp,
        fontFamily = fontFamily,
        fontWeight = FontWeight.SemiBold,
        modifier = modifier
            .clip(CircleShape)
            .background(background)
            .padding(horizontal = 10.dp, vertical = 4.dp)
    )
}

@Composable
fun StatusChip(status: TaskStatus) {
    when (status) {
        TaskStatus.IN_PROGRESS -> Chip(status.label, Color(0xFFFEF3C7), Color(0xFFB45309))
        TaskStatus.TO_REVIEW -> Chip(status.label, Color(0xFFDBEAFE), Color(0xFF1D4ED8))
        TaskStatus.COMPLETED -> Chip(status.label, Color(0xFFDCFCE7), Color(0xFF15803D))
    }
}

@Composable
fun FilterChipRow(
    selected: TaskStatus?,
    onSelect: (TaskStatus?) -> Unit,
    modifier: Modifier = Modifier
) {
    Row(
        modifier = modifier
            .fillMaxWidth()
            .horizontalScroll(rememberScrollState())
            .padding(horizontal = 16.dp, vertical = 12.dp),
        horizontalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        FilterChipItem("All", selected == null) { onSelect(null) }
        TaskStatus.entries.forEach { status ->
            FilterChipItem(status.label, selected == status) { onSelect(status) }
        }
    }
}

@Composable
private fun FilterChipItem(label: String, isSelected: Boolean, onClick: () -> Unit) {
    val purple = colorResource(id = R.color.purpleMain)
    Text(
        text = label,
        color = if (isSelected) Color.White else Color(0xFF6B7280),
        fontSize = 14.sp,
        fontFamily = fontFamily,
        fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Normal,
        modifier = Modifier
            .clip(CircleShape)
            .background(if (isSelected) purple else Color.White)
            .border(
                BorderStroke(1.dp, if (isSelected) purple else Color(0xFFE5E7EB)),
                CircleShape
            )
            .clickable(onClick = onClick)
            .padding(horizontal = 16.dp, vertical = 8.dp)
    )
}
