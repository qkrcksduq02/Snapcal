package com.example.cal_cap.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.example.cal_cap.AppViewModel
import com.example.cal_cap.ui.theme.Over
import java.time.LocalDate
import java.time.YearMonth

@Composable
fun CalendarScreen(vm: AppViewModel, goal: Int) {
    val selected = vm.calendarDate
    var month by remember { mutableStateOf(YearMonth.from(selected)) }
    val monthTotals = remember(vm.version, month) {
        vm.records(month.atDay(1), month.atEndOfMonth())
            .groupBy { it.date }
            .mapValues { (_, list) -> list.sumOf { it.kcal } }
    }
    val records = remember(vm.version, selected) { vm.records(selected) }

    Column(
        Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        ScreenTitle("지난 기록")
        WhiteCard {
            Column {
                Row(
                    Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    TextButton(onClick = { month = month.minusMonths(1) }) { Text("◀ 이전") }
                    Text("${month.year}년 ${month.monthValue}월", fontWeight = FontWeight.Bold)
                    TextButton(onClick = { month = month.plusMonths(1) }) { Text("다음 ▶") }
                }
                Row {
                    listOf("일", "월", "화", "수", "목", "금", "토").forEach {
                        Text(
                            it,
                            Modifier.weight(1f),
                            textAlign = TextAlign.Center,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }
                // 일요일부터 시작하도록 앞쪽 빈칸 수를 구한다.
                val blanks = month.atDay(1).dayOfWeek.value % 7
                val rows = (blanks + month.lengthOfMonth() + 6) / 7
                repeat(rows) { row ->
                    Row {
                        repeat(7) { col ->
                            val day = row * 7 + col - blanks + 1
                            Box(Modifier.weight(1f).height(44.dp), contentAlignment = Alignment.Center) {
                                if (day in 1..month.lengthOfMonth()) {
                                    val date = month.atDay(day)
                                    Day(date, date == selected, monthTotals[date], goal) { vm.calendarDate = date }
                                }
                            }
                        }
                    }
                }
                Row(
                    Modifier.padding(top = 8.dp),
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Dot(MaterialTheme.colorScheme.primary)
                    Text("목표 이내", style = MaterialTheme.typography.bodySmall)
                    Dot(Over)
                    Text("목표 초과", style = MaterialTheme.typography.bodySmall)
                }
            }
        }
        Row(verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) {
                Text("${selected.monthValue}월 ${selected.dayOfMonth}일", fontWeight = FontWeight.Bold)
                Text("총 ${kcalText(records.sumOf { it.kcal })}", fontWeight = FontWeight.Bold)
            }
            if (selected <= LocalDate.now()) {
                FilledTonalButton(onClick = { vm.startOn(selected) }) { Text("+ 음식 추가") }
            }
        }
        if (records.isEmpty()) {
            Text("이날은 기록이 없어요.", color = MaterialTheme.colorScheme.onSurfaceVariant)
        } else {
            MealSections(vm, records)
        }
    }
}

@Composable
private fun Dot(color: Color) = Box(Modifier.size(6.dp).clip(CircleShape).background(color))

@Composable
private fun Day(date: LocalDate, selected: Boolean, total: Double?, goal: Int, onClick: () -> Unit) {
    val primary = MaterialTheme.colorScheme.primary
    Column(
        Modifier.size(40.dp).clip(RoundedCornerShape(12.dp))
            .background(if (selected) MaterialTheme.colorScheme.primaryContainer else Color.Transparent)
            .clickable(onClick = onClick),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center,
    ) {
        Text(
            "${date.dayOfMonth}",
            fontWeight = if (date == LocalDate.now()) FontWeight.Bold else FontWeight.Normal,
            color = if (date == LocalDate.now()) primary else MaterialTheme.colorScheme.onSurface,
        )
        Dot(if (total == null) Color.Transparent else if (total > goal) Over else primary)
    }
}
