package com.zhelearn.csustplanet.ui.features.schedule

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

@Composable
internal fun CourseScheduleConflictCard(courses: List<Occurrence>, onSelect: (Occurrence) -> Unit, modifier: Modifier = Modifier) {
    var expanded by remember { mutableStateOf(false) }
    Box(modifier) {
        Column(
            modifier = Modifier.fillMaxSize().clip(RoundedCornerShape(6.dp))
                .background(Color(0xfff03c36)).drawBehind {
                    val stripe = 6.dp.toPx()
                    var x = -size.height
                    while (x < size.width) {
                        drawLine(Color.White.copy(alpha = 0.25f), Offset(x, size.height), Offset(x + size.height, 0f), strokeWidth = stripe)
                        x += stripe * 2
                    }
                }.clickable { expanded = true }.padding(2.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center,
        ) {
            Icon(Icons.Filled.Warning, contentDescription = null, tint = Color.White, modifier = Modifier.size(14.dp))
            Spacer(Modifier.height(4.dp))
            Text("课程冲突", color = Color.White, fontSize = 11.sp, lineHeight = 13.sp, fontWeight = FontWeight.Bold)
        }
        DropdownMenu(expanded = expanded, onDismissRequest = { expanded = false }, modifier = Modifier.heightIn(max = 360.dp)) {
            Text("存在课程冲突，请选择", modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp),
                style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
            courses.forEach { item ->
                DropdownMenuItem(text = {
                    Column {
                        Text("${item.course.name} (@${item.session.classroom ?: "未知"})")
                        Text("第${item.session.start}-${item.session.end}节", style = MaterialTheme.typography.bodySmall)
                    }
                }, onClick = { expanded = false; onSelect(item) })
            }
        }
    }
}
