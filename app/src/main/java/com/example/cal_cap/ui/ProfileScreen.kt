package com.example.cal_cap.ui

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.FilterChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.cal_cap.data.Activity
import com.example.cal_cap.data.Profile

/** 처음 실행 시 정보 입력(profile == null)과 설정 화면을 함께 쓴다. */
@Composable
fun ProfileScreen(profile: Profile?, onSave: (Profile) -> Unit) {
    var male by rememberSaveable { mutableStateOf(profile?.male ?: true) }
    var height by rememberSaveable { mutableStateOf(profile?.height?.let(::plain) ?: "") }
    var weight by rememberSaveable { mutableStateOf(profile?.weight?.let(::plain) ?: "") }
    var age by rememberSaveable { mutableStateOf(profile?.age?.toString() ?: "") }
    var activity by rememberSaveable { mutableStateOf(profile?.activity ?: Activity.LIGHT) }

    val h = height.toDoubleOrNull()?.takeIf { it in 100.0..250.0 }
    val w = weight.toDoubleOrNull()?.takeIf { it in 25.0..300.0 }
    val a = age.toIntOrNull()?.takeIf { it in 10..110 }
    val input = if (h != null && w != null && a != null) Profile(male, h, w, a, activity) else null

    Column(
        Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        ScreenTitle(if (profile == null) "찰칵칼로리 시작하기" else "목표 설정")
        Text("입력한 정보로 하루 권장 칼로리를 계산해 목표로 정해요.")
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            FilterChip(male, { male = true }, label = { Text("남성") })
            FilterChip(!male, { male = false }, label = { Text("여성") })
        }
        NumberField("키 (cm, 100~250)", height, height.isNotEmpty() && h == null) { height = it }
        NumberField("몸무게 (kg, 25~300)", weight, weight.isNotEmpty() && w == null) { weight = it }
        NumberField("나이 (10~110)", age, age.isNotEmpty() && a == null) { age = it }
        Text("활동량", fontWeight = FontWeight.Bold)
        Column {
            Activity.entries.forEach {
                Row(
                    Modifier.fillMaxWidth().clickable { activity = it },
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    RadioButton(selected = activity == it, onClick = { activity = it })
                    Text(it.label)
                }
            }
        }
        WhiteCard {
            Column {
                Text("하루 목표")
                Text(
                    input?.let { kcalText(it.goal.toDouble()) } ?: "정보를 모두 입력해 주세요",
                    style = MaterialTheme.typography.headlineSmall,
                    color = MaterialTheme.colorScheme.primary,
                    fontWeight = FontWeight.Bold,
                )
            }
        }
        Button(
            onClick = { input?.let(onSave) },
            enabled = input != null,
            modifier = Modifier.fillMaxWidth(),
        ) { Text(if (profile == null) "시작하기" else "저장") }
    }
}

private fun plain(v: Double): String = if (v % 1.0 == 0.0) v.toInt().toString() else v.toString()
