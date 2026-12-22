package com.example.cal_cap.ui

import android.graphics.BitmapFactory
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.cal_cap.AppViewModel
import com.example.cal_cap.data.DietRecord
import com.example.cal_cap.data.Meal
import com.example.cal_cap.ui.theme.CarbColor
import com.example.cal_cap.ui.theme.FatColor
import com.example.cal_cap.ui.theme.ProteinColor
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import java.util.Locale
import kotlin.math.roundToInt

fun kcalText(v: Double): String = String.format(Locale.KOREA, "%,d kcal", v.roundToInt())

/** 1.0 → "1인분", 0.5 → "0.5인분" */
fun amountText(v: Double): String =
    (if (v % 1.0 == 0.0) v.toInt().toString() else v.toString()) + "인분"

@Composable
fun WhiteCard(modifier: Modifier = Modifier, content: @Composable () -> Unit) {
    Card(
        modifier = modifier.fillMaxWidth(),
        shape = RoundedCornerShape(16.dp),
        colors = CardDefaults.cardColors(containerColor = Color.White),
    ) { Box(Modifier.padding(16.dp)) { content() } }
}

@Composable
fun ScreenTitle(text: String) {
    Text(
        text,
        style = MaterialTheme.typography.headlineSmall,
        fontWeight = FontWeight.Bold,
        modifier = Modifier.padding(vertical = 8.dp),
    )
}

/** 저장된 사진 파일을 화면 크기에 맞게 줄여서 보여 준다. */
@Composable
fun Photo(file: File, modifier: Modifier = Modifier, sample: Int = 1) {
    val image by produceState<ImageBitmap?>(null, file) {
        value = withContext(Dispatchers.IO) {
            val options = BitmapFactory.Options().apply { inSampleSize = sample }
            BitmapFactory.decodeFile(file.path, options)?.asImageBitmap()
        }
    }
    Box(modifier.background(MaterialTheme.colorScheme.surfaceVariant)) {
        image?.let {
            Image(it, contentDescription = "음식 사진", contentScale = ContentScale.Crop, modifier = Modifier.matchParentSize())
        }
    }
}

@Composable
fun Macros(carb: Double, protein: Double, fat: Double) {
    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceEvenly) {
        Macro("탄수화물", carb, CarbColor)
        Macro("단백질", protein, ProteinColor)
        Macro("지방", fat, FatColor)
    }
}

@Composable
private fun Macro(name: String, gram: Double, color: Color) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        Box(Modifier.size(8.dp).clip(RoundedCornerShape(4.dp)).background(color))
        Spacer(Modifier.width(6.dp))
        Text("$name ${gram.roundToInt()}g", style = MaterialTheme.typography.bodyMedium)
    }
}

/** 하루 기록을 끼니별로 묶어 보여 준다. 누르면 수정하고, ⋮ 메뉴에서 수정하거나 삭제한다. */
@Composable
fun MealSections(vm: AppViewModel, records: List<DietRecord>) {
    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        Meal.entries.forEach { meal ->
            val list = records.filter { it.meal == meal }
            if (list.isNotEmpty()) WhiteCard {
                Column {
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                        Text(meal.label, fontWeight = FontWeight.Bold)
                        Text(kcalText(list.sumOf { it.kcal }), fontWeight = FontWeight.Bold)
                    }
                    list.forEach { RecordRow(vm, it) }
                }
            }
        }
    }
}

@Composable
private fun RecordRow(vm: AppViewModel, record: DietRecord) {
    var menu by remember { mutableStateOf(false) }
    Row(
        Modifier.fillMaxWidth().clickable { vm.edit(record) }.padding(top = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        val shape = Modifier.size(52.dp).clip(RoundedCornerShape(10.dp))
        if (record.photo != null) {
            Photo(vm.photos.file(record.photo), shape, sample = 4)
        } else {
            Box(shape.background(MaterialTheme.colorScheme.primaryContainer), contentAlignment = Alignment.Center) {
                Text(record.food.name.take(1), color = MaterialTheme.colorScheme.onPrimaryContainer)
            }
        }
        Spacer(Modifier.width(12.dp))
        Column(Modifier.weight(1f)) {
            Text(record.food.name)
            Text(
                "${amountText(record.amount)} · ${kcalText(record.kcal)}",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
        Box {
            IconButton(onClick = { menu = true }) {
                Text(
                    "⋮",
                    Modifier.semantics { contentDescription = "${record.food.name} 메뉴" },
                    style = MaterialTheme.typography.titleLarge,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            DropdownMenu(expanded = menu, onDismissRequest = { menu = false }) {
                DropdownMenuItem(text = { Text("수정") }, onClick = { menu = false; vm.edit(record) })
                DropdownMenuItem(
                    text = { Text("삭제", color = MaterialTheme.colorScheme.error) },
                    onClick = { menu = false; vm.delete(record) },
                )
            }
        }
    }
}
