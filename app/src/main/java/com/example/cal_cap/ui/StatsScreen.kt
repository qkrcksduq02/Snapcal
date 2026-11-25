package com.example.cal_cap.ui

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.text.drawText
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.unit.dp
import com.example.cal_cap.AppViewModel
import com.example.cal_cap.ui.theme.Over
import java.time.LocalDate
import java.time.format.DateTimeFormatter
import java.util.Locale
import kotlin.math.roundToInt

@Composable
fun StatsScreen(vm: AppViewModel, goal: Int) {
    val today = LocalDate.now()
    val days = (6L downTo 0L).map { today.minusDays(it) }
    val records = remember(vm.version, today) { vm.records(days.first(), today) }
    val totals = days.map { day -> records.filter { it.date == day }.sumOf { it.kcal } }
    val recorded = totals.filter { it > 0 }
    val average = if (recorded.isEmpty()) 0.0 else recorded.average()

    Column(
        Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        ScreenTitle("최근 일주일")
        WhiteCard {
            Column {
                Text("하루 섭취량 (kcal)", fontWeight = FontWeight.Bold)
                Text(
                    "점선: 목표 ${kcalText(goal.toDouble())} · 초과한 날은 붉은색",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                WeekChart(days, totals, goal)
            }
        }
        WhiteCard {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                StatRow("기록한 날 하루 평균", kcalText(average))
                StatRow("기록한 날", "${recorded.size}일")
                StatRow("목표 이내인 날", "${recorded.count { it <= goal }}일")
            }
        }
        if (recorded.isNotEmpty()) WhiteCard {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text("하루 평균 영양소", fontWeight = FontWeight.Bold)
                val n = recorded.size
                Macros(records.sumOf { it.carb } / n, records.sumOf { it.protein } / n, records.sumOf { it.fat } / n)
            }
        }
    }
}

@Composable
private fun StatRow(label: String, value: String) {
    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
        Text(label)
        Text(value, fontWeight = FontWeight.Bold)
    }
}

@Composable
private fun WeekChart(days: List<LocalDate>, totals: List<Double>, goal: Int) {
    val measurer = rememberTextMeasurer()
    val style = MaterialTheme.typography.labelSmall.copy(color = MaterialTheme.colorScheme.onSurfaceVariant)
    val primary = MaterialTheme.colorScheme.primary
    val lineColor = MaterialTheme.colorScheme.onSurfaceVariant
    val dayFormat = DateTimeFormatter.ofPattern("E", Locale.KOREAN)

    Canvas(Modifier.fillMaxWidth().height(220.dp).padding(top = 16.dp)) {
        val top = 20.dp.toPx()
        val bottom = size.height - 24.dp.toPx()
        val max = maxOf(goal.toDouble(), totals.max()) * 1.05
        val slot = size.width / days.size
        val barWidth = 22.dp.toPx()
        fun y(v: Double) = bottom - ((v / max) * (bottom - top)).toFloat()

        drawLine(
            lineColor, Offset(0f, y(goal.toDouble())), Offset(size.width, y(goal.toDouble())),
            strokeWidth = 1.dp.toPx(), pathEffect = PathEffect.dashPathEffect(floatArrayOf(12f, 10f)),
        )
        days.forEachIndexed { i, day ->
            val center = slot * i + slot / 2
            val v = totals[i]
            if (v > 0) {
                drawRoundRect(
                    if (v > goal) Over else primary,
                    Offset(center - barWidth / 2, y(v)),
                    Size(barWidth, bottom - y(v)),
                    CornerRadius(4.dp.toPx()),
                )
                val label = measurer.measure("${v.roundToInt()}", style)
                drawText(label, topLeft = Offset(center - label.size.width / 2, y(v) - label.size.height))
            }
            val name = measurer.measure(day.format(dayFormat), style)
            drawText(name, topLeft = Offset(center - name.size.width / 2, bottom + 6.dp.toPx()))
        }
    }
}
