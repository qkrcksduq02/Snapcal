package com.example.cal_cap.ui

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LifecycleEventEffect
import com.example.cal_cap.AppViewModel
import com.example.cal_cap.ui.theme.Over
import java.time.LocalDate
import java.time.format.DateTimeFormatter
import java.util.Locale
import kotlin.math.roundToInt

@Composable
fun HomeScreen(vm: AppViewModel, goal: Int) {
    // 자정이 지난 뒤 앱으로 돌아오면 날짜를 새로 읽는다.
    var today by remember { mutableStateOf(LocalDate.now()) }
    LifecycleEventEffect(Lifecycle.Event.ON_RESUME) { today = LocalDate.now() }
    val records = remember(vm.version, today) { vm.records(today) }
    val total = records.sumOf { it.kcal }

    Column(
        Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Text(
            today.format(DateTimeFormatter.ofPattern("M월 d일 EEEE", Locale.KOREAN)),
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        ScreenTitle("오늘의 요약")
        WhiteCard {
            Column(horizontalAlignment = Alignment.CenterHorizontally, modifier = Modifier.fillMaxWidth()) {
                GoalRing(total, goal)
                Spacer(Modifier.height(16.dp))
                Macros(records.sumOf { it.carb }, records.sumOf { it.protein }, records.sumOf { it.fat })
            }
        }
        if (records.isEmpty()) {
            WhiteCard {
                Column(Modifier.fillMaxWidth(), horizontalAlignment = Alignment.CenterHorizontally) {
                    Text("아직 오늘 기록이 없어요.\n음식 사진을 찍어 첫 끼니를 기록해 보세요.", textAlign = TextAlign.Center)
                    Spacer(Modifier.height(12.dp))
                    Button(onClick = vm::openCamera) { Text("음식 촬영하기") }
                }
            }
        } else {
            MealSections(vm, records)
        }
    }
}

/** 목표 대비 섭취량 도넛 그래프 */
@Composable
private fun GoalRing(total: Double, goal: Int) {
    val over = total > goal
    val color = if (over) Over else MaterialTheme.colorScheme.primary
    val track = MaterialTheme.colorScheme.surfaceVariant
    Box(Modifier.size(200.dp), contentAlignment = Alignment.Center) {
        Canvas(Modifier.fillMaxSize()) {
            val w = 18.dp.toPx()
            val stroke = Stroke(w, cap = StrokeCap.Round)
            val topLeft = Offset(w / 2, w / 2)
            val arc = Size(size.width - w, size.height - w)
            drawArc(track, 0f, 360f, false, topLeft, arc, style = stroke)
            val sweep = (total / goal).coerceIn(0.0, 1.0).toFloat() * 360f
            if (sweep > 0f) drawArc(color, -90f, sweep, false, topLeft, arc, style = stroke)
        }
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            Text(
                String.format(Locale.KOREA, "%,d", total.roundToInt()),
                style = MaterialTheme.typography.displaySmall,
                fontWeight = FontWeight.Bold,
            )
            Text(
                String.format(Locale.KOREA, "/ %,d kcal", goal),
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            Text(
                if (over) "${kcalText(total - goal)} 초과" else "${kcalText(goal - total)} 남음",
                color = color,
                fontWeight = FontWeight.Bold,
                style = MaterialTheme.typography.bodyMedium,
            )
        }
    }
}
