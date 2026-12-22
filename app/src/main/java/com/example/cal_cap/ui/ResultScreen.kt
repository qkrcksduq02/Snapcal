package com.example.cal_cap.ui

import android.app.DatePickerDialog
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilledTonalIconButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.example.cal_cap.AppViewModel
import com.example.cal_cap.Draft
import com.example.cal_cap.DraftItem
import com.example.cal_cap.data.Food
import com.example.cal_cap.data.FoodList
import com.example.cal_cap.data.Meal
import com.example.cal_cap.data.quantityText
import java.time.LocalDate
import java.time.format.DateTimeFormatter
import java.util.Locale
import kotlin.math.roundToInt

private val amounts = listOf(0.5, 1.0, 2.0, 3.0) // 한 번에 고르는 양
private const val STEP = 0.25 // −/+ 로 조절하는 양
private const val MAX_AMOUNT = 10.0
private const val ADD = -1 // 검색 창을 '추가' 용도로 열었음을 뜻한다.

@Composable
fun MealChips(selected: Meal, onSelect: (Meal) -> Unit) {
    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        Meal.entries.forEach {
            FilterChip(selected = it == selected, onClick = { onSelect(it) }, label = { Text(it.label) })
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun ResultScreen(vm: AppViewModel, draft: Draft) {
    val context = LocalContext.current
    // 검색 창: null 이면 닫힘, ADD 면 추가, 0 이상이면 그 번호의 음식을 교체
    // 사진 없이 새로 기록할 때는 바로 검색 창을 연다.
    val manual = !draft.isEdit && draft.photo == null && !draft.analyzing
    var searchFor by rememberSaveable { mutableStateOf(if (manual && draft.items.isEmpty()) ADD else null) }

    Column(Modifier.fillMaxSize()) {
        Column(
            Modifier.weight(1f).verticalScroll(rememberScrollState()).padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            ScreenTitle(if (draft.isEdit) "기록 수정" else if (manual) "음식 기록" else "인식 결과")

            draft.photo?.let {
                Photo(vm.photos.file(it), Modifier.fillMaxWidth().height(220.dp).clip(RoundedCornerShape(16.dp)))
            }

            if (draft.analyzing) Row(verticalAlignment = Alignment.CenterVertically) {
                CircularProgressIndicator(Modifier.size(24.dp))
                Spacer(Modifier.width(12.dp))
                Text("음식을 알아보는 중이에요…")
            }
            draft.message?.let { Text(it, color = MaterialTheme.colorScheme.error) }

            if (draft.candidates.isNotEmpty()) WhiteCard {
                Column {
                    Text("이 음식이 맞나요?", fontWeight = FontWeight.Bold)
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        draft.candidates.forEach { c ->
                            FilterChip(
                                selected = draft.items.firstOrNull()?.food == c.food,
                                onClick = {
                                    if (draft.items.isEmpty()) draft.items.add(DraftItem(c.food))
                                    else draft.items[0] = draft.items[0].copy(food = c.food)
                                },
                                label = { Text("${c.food.name} ${percent(c.score)}") },
                            )
                        }
                    }
                }
            }

            draft.items.forEachIndexed { i, item ->
                ItemCard(
                    item = item,
                    onAmount = { draft.items[i] = item.copy(amount = it) },
                    onChange = { searchFor = i },
                    onRemove = if (draft.items.size > 1) ({ draft.items.removeAt(i) }) else null,
                )
            }

            OutlinedButton(
                onClick = { searchFor = ADD },
                enabled = !draft.analyzing,
                modifier = Modifier.fillMaxWidth(),
            ) { Text(if (draft.items.isEmpty()) "음식 검색" else "+ 음식 추가") }

            WhiteCard {
                Column {
                    Text("끼니", fontWeight = FontWeight.Bold)
                    MealChips(draft.meal) { draft.meal = it }
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text("날짜", fontWeight = FontWeight.Bold)
                        TextButton(onClick = {
                            val d = draft.date
                            DatePickerDialog(
                                context,
                                { _, y, m, day -> draft.date = LocalDate.of(y, m + 1, day) },
                                d.year, d.monthValue - 1, d.dayOfMonth
                            ).apply { datePicker.maxDate = System.currentTimeMillis() }.show()
                        }) {
                            Text(draft.date.format(DateTimeFormatter.ofPattern("yyyy년 M월 d일 (E)", Locale.KOREAN)))
                        }
                    }
                }
            }
        }

        HorizontalDivider()
        Row(Modifier.padding(16.dp), verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) {
                Text("합계", style = MaterialTheme.typography.bodySmall)
                Text(
                    kcalText(draft.items.sumOf { it.food.kcal * it.amount }),
                    style = MaterialTheme.typography.titleLarge,
                    fontWeight = FontWeight.Bold,
                )
            }
            TextButton(onClick = vm::cancelDraft) { Text("취소") }
            Button(onClick = vm::saveDraft, enabled = draft.items.isNotEmpty() && !draft.analyzing) { Text("저장") }
        }
    }

    searchFor?.let { target ->
        SearchDialog(
            foodList = vm.foodList,
            frequent = remember(vm.version) { vm.frequentFoods() },
            onPick = { food ->
                if (target == ADD) draft.items.add(DraftItem(food))
                else draft.items[target] = draft.items[target].copy(food = food)
                searchFor = null
            },
            onDismiss = { searchFor = null },
        )
    }
}

private fun sourceText(source: String): String? = when (source) {
    "식약처" -> "영양 정보: 식약처 식품영양성분 DB"
    "식약처 제품평균" -> "영양 정보: 식약처 DB의 비슷한 제품 평균"
    "추정" -> "영양 정보: 식약처 자료가 없어 추정한 값"
    else -> null // 직접 입력했거나 이미 저장한 기록
}

private fun percent(score: Float): String {
    val p = (score * 100).roundToInt().coerceAtMost(100)
    return if (p < 1) "1% 미만" else "$p%"
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun ItemCard(item: DraftItem, onAmount: (Double) -> Unit, onChange: () -> Unit, onRemove: (() -> Unit)?) {
    val food = item.food
    WhiteCard {
        Column {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f)) {
                    Text(food.name, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                    Text(
                        "1인분 기준 ${food.serving}",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                TextButton(onClick = onChange) { Text("변경") }
                if (onRemove != null) TextButton(onClick = onRemove) {
                    Text("빼기", color = MaterialTheme.colorScheme.error)
                }
            }
            Text(
                kcalText(food.kcal * item.amount),
                style = MaterialTheme.typography.headlineSmall,
                color = MaterialTheme.colorScheme.primary,
                fontWeight = FontWeight.Bold,
            )
            Row(verticalAlignment = Alignment.CenterVertically) {
                FilledTonalIconButton(
                    onClick = { onAmount((item.amount - STEP).coerceAtLeast(STEP)) },
                    enabled = item.amount > STEP,
                ) { Text("−", Modifier.semantics { contentDescription = "양 줄이기" }, style = MaterialTheme.typography.titleLarge) }
                Column(Modifier.weight(1f), horizontalAlignment = Alignment.CenterHorizontally) {
                    Text(amountText(item.amount), fontWeight = FontWeight.Bold)
                    food.quantityText(item.amount)?.let {
                        Text(it, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                }
                FilledTonalIconButton(
                    onClick = { onAmount((item.amount + STEP).coerceAtMost(MAX_AMOUNT)) },
                    enabled = item.amount < MAX_AMOUNT,
                ) { Text("+", Modifier.semantics { contentDescription = "양 늘리기" }, style = MaterialTheme.typography.titleLarge) }
            }
            FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                amounts.forEach {
                    FilterChip(selected = item.amount == it, onClick = { onAmount(it) }, label = { Text(amountText(it)) })
                }
            }
            Macros(food.carb * item.amount, food.protein * item.amount, food.fat * item.amount)
            sourceText(food.source)?.let {
                Text(
                    it,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
    }
}

@Composable
private fun SearchDialog(foodList: FoodList, frequent: List<Food>, onPick: (Food) -> Unit, onDismiss: () -> Unit) {
    var query by rememberSaveable { mutableStateOf("") }
    var custom by rememberSaveable { mutableStateOf(false) }
    if (custom) {
        CustomFoodDialog(query, onPick, onDismiss)
        return
    }
    val result = remember(query) { foodList.search(query) }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("음식 검색") },
        text = {
            Column {
                OutlinedTextField(
                    value = query,
                    onValueChange = { query = it },
                    placeholder = { Text("예: 김치찌개") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth(),
                )
                if (result.isEmpty()) {
                    Text("목록에 없는 음식이에요. 직접 입력해 주세요.", Modifier.padding(vertical = 16.dp))
                }
                LazyColumn(Modifier.heightIn(max = 320.dp)) {
                    if (query.isBlank() && frequent.isNotEmpty()) {
                        item { ListHeader("자주 먹은 음식") }
                        items(frequent) { FoodRow(it, onPick) }
                        item { ListHeader("전체 음식") }
                    }
                    items(result) { FoodRow(it, onPick) }
                }
            }
        },
        confirmButton = { TextButton(onClick = { custom = true }) { Text("직접 입력") } },
        dismissButton = { TextButton(onClick = onDismiss) { Text("닫기") } },
    )
}

@Composable
private fun ListHeader(text: String) {
    Text(
        text,
        Modifier.padding(top = 16.dp, bottom = 4.dp),
        style = MaterialTheme.typography.labelLarge,
        color = MaterialTheme.colorScheme.primary,
    )
}

@Composable
private fun FoodRow(food: Food, onPick: (Food) -> Unit) {
    Row(
        Modifier.fillMaxWidth().clickable { onPick(food) }.padding(vertical = 12.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
    ) {
        Text("${food.name} · ${food.serving}", Modifier.weight(1f))
        Text(kcalText(food.kcal))
    }
    HorizontalDivider()
}

@Composable
private fun CustomFoodDialog(initialName: String, onPick: (Food) -> Unit, onDismiss: () -> Unit) {
    var name by rememberSaveable { mutableStateOf(initialName) }
    var kcal by rememberSaveable { mutableStateOf("") }
    var carb by rememberSaveable { mutableStateOf("") }
    var protein by rememberSaveable { mutableStateOf("") }
    var fat by rememberSaveable { mutableStateOf("") }

    // 비워 둔 탄단지는 0으로 본다. 잘못된 숫자는 null
    fun macro(s: String): Double? =
        if (s.isBlank()) 0.0 else s.toDoubleOrNull()?.takeIf { it in 0.0..1000.0 }

    val food = run {
        val k = kcal.toDoubleOrNull()?.takeIf { it in 0.0..5000.0 }
        val c = macro(carb)
        val p = macro(protein)
        val f = macro(fat)
        if (name.isBlank() || k == null || c == null || p == null || f == null) null
        else Food(name.trim(), "직접 입력", k, c, p, f)
    }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("음식 직접 입력") },
        text = {
            Column(
                Modifier.verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                OutlinedTextField(name, { name = it }, label = { Text("음식 이름") }, singleLine = true)
                NumberField("1인분 칼로리 (kcal)", kcal) { kcal = it }
                NumberField("탄수화물 (g, 선택)", carb) { carb = it }
                NumberField("단백질 (g, 선택)", protein) { protein = it }
                NumberField("지방 (g, 선택)", fat) { fat = it }
            }
        },
        confirmButton = {
            TextButton(onClick = { food?.let(onPick) }, enabled = food != null) { Text("확인") }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("취소") } },
    )
}

@Composable
fun NumberField(label: String, value: String, isError: Boolean = false, onChange: (String) -> Unit) {
    OutlinedTextField(
        value = value,
        onValueChange = onChange,
        label = { Text(label) },
        isError = isError,
        singleLine = true,
        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
        modifier = Modifier.fillMaxWidth(),
    )
}
