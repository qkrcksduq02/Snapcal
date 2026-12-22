package com.example.cal_cap.ui

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LifecycleEventEffect
import com.example.cal_cap.AppViewModel
import com.example.cal_cap.data.Profile
import com.example.cal_cap.data.Treadmill
import com.example.cal_cap.data.coachMessage
import com.example.cal_cap.data.macroGoal
import com.example.cal_cap.data.minutesText
import com.example.cal_cap.ui.theme.CarbColor
import com.example.cal_cap.ui.theme.FatColor
import com.example.cal_cap.ui.theme.Over
import com.example.cal_cap.ui.theme.ProteinColor
import java.time.LocalDate
import java.time.LocalTime
import java.time.format.DateTimeFormatter
import java.util.Locale
import kotlin.math.roundToInt

@Composable
fun HomeScreen(vm: AppViewModel, profile: Profile) {
    val goal = profile.goal
    // 자정이 지난 뒤 앱으로 돌아오면 날짜를 새로 읽는다.
    var today by remember { mutableStateOf(LocalDate.now()) }
    var hour by remember { mutableIntStateOf(LocalTime.now().hour) }
    LifecycleEventEffect(Lifecycle.Event.ON_RESUME) {
        today = LocalDate.now()
        hour = LocalTime.now().hour
    }
    val records = remember(vm.version, today) { vm.records(today) }
    val total = records.sumOf { it.kcal }
    val streak = remember(vm.version, today) { vm.streak(today) }

    Column(
        Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Text(
            today.format(DateTimeFormatter.ofPattern("M월 d일 EEEE", Locale.KOREAN)),
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        ScreenTitle("오늘의 요약")
        CoachCard(coachMessage(hour, total, goal), streak, recordedToday = records.isNotEmpty())
        WhiteCard {
            Row(verticalAlignment = Alignment.CenterVertically) {
                GoalRing(total, goal)
                Spacer(Modifier.width(16.dp))
                val target = macroGoal(goal)
                Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    MacroBar("탄수화물", records.sumOf { it.carb }, target.carb, CarbColor)
                    MacroBar("단백질", records.sumOf { it.protein }, target.protein, ProteinColor)
                    MacroBar("지방", records.sumOf { it.fat }, target.fat, FatColor)
                }
            }
        }
        if (total > goal) TreadmillCard(total - goal, profile.weight)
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

/** 오늘의 한마디와 연속 기록일 */
@Composable
private fun CoachCard(message: String, streak: Int, recordedToday: Boolean) {
    WhiteCard {
        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Text(message, fontWeight = FontWeight.Bold)
            if (streak > 0) Text(
                if (recordedToday) "🔥 ${streak}일 연속 기록 중" else "🔥 ${streak}일 연속 기록 중 · 오늘도 기록하면 ${streak + 1}일째예요",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.primary,
            )
        }
    }
}

/** 목표 대비 섭취량 막대 */
@Composable
private fun MacroBar(name: String, gram: Double, goal: Double, color: Color) {
    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
            Text(name, style = MaterialTheme.typography.bodySmall)
            Text(
                "${gram.roundToInt()} / ${goal.roundToInt()}g",
                style = MaterialTheme.typography.bodySmall,
                fontWeight = FontWeight.Bold,
            )
        }
        Box(Modifier.fillMaxWidth().height(8.dp).clip(RoundedCornerShape(4.dp)).background(MaterialTheme.colorScheme.surfaceVariant)) {
            Box(Modifier.fillMaxWidth((gram / goal).coerceIn(0.0, 1.0).toFloat()).fillMaxHeight().background(color))
        }
    }
}

/** 목표를 넘은 만큼 쓰려면 런닝머신을 얼마나 해야 하는지 */
@Composable
private fun TreadmillCard(over: Double, weight: Double) {
    WhiteCard {
        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Text("🏃 초과한 ${kcalText(over)}, 런닝머신으로는?", fontWeight = FontWeight.Bold)
            Treadmill.entries.forEach {
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                    Text(it.label)
                    Text("약 ${minutesText(it.minutes(over, weight))}", fontWeight = FontWeight.Bold)
                }
            }
            Text(
                if (Treadmill.RUN.minutes(over, weight) > 60) "하루에 다 하기엔 많아요. 며칠에 나눠서 가볍게 움직여 보세요."
                else "체중 기준으로 계산한 참고용 시간이에요. 꼭 다 채우지 않아도 괜찮아요.",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
}

/** 목표 대비 섭취량 도넛 그래프 */
@Composable
private fun GoalRing(total: Double, goal: Int) {
    val over = total > goal
    val color = if (over) Over else MaterialTheme.colorScheme.primary
    val track = MaterialTheme.colorScheme.surfaceVariant
    Box(Modifier.size(140.dp), contentAlignment = Alignment.Center) {
        Canvas(Modifier.fillMaxSize()) {
            val w = 12.dp.toPx()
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
                style = MaterialTheme.typography.headlineSmall,
                fontWeight = FontWeight.Bold,
            )
            Text(
                String.format(Locale.KOREA, "/ %,d kcal", goal),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            Text(
                if (over) "${kcalText(total - goal)} 초과" else "${kcalText(goal - total)} 남음",
                color = color,
                fontWeight = FontWeight.Bold,
                style = MaterialTheme.typography.bodySmall,
            )
        }
    }
}
