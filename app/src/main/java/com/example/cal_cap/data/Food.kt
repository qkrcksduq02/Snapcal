package com.example.cal_cap.data

import android.content.Context

/** 음식 1인분의 영양 정보 */
data class Food(
    val name: String,
    val serving: String,
    val kcal: Double,
    val carb: Double,
    val protein: Double,
    val fat: Double,
    val labels: List<String> = emptyList(), // 인식 모델이 쓰는 영어 이름들
)

/** assets/foods.csv 에 들어 있는 음식 목록 */
class FoodList(val foods: List<Food>) {

    private val byLabel: Map<String, List<Food>> =
        foods.flatMap { food -> food.labels.map { it to food } }
            .groupBy({ it.first }, { it.second })

    fun findByLabel(label: String): List<Food> = byLabel[label].orEmpty()

    /** 띄어쓰기를 무시하고 이름으로 검색한다. 앞부분이 일치하는 음식을 먼저 보여 준다. */
    fun search(query: String): List<Food> {
        val q = query.filterNot { it.isWhitespace() }
        if (q.isEmpty()) return foods
        return foods
            .filter { it.name.filterNot { c -> c.isWhitespace() }.contains(q, ignoreCase = true) }
            .sortedByDescending { it.name.startsWith(q) }
    }

    companion object {
        fun load(context: Context): FoodList =
            FoodList(context.assets.open("foods.csv").bufferedReader().useLines { parse(it) })

        fun parse(lines: Sequence<String>): List<Food> = lines.drop(1)
            .filter { it.isNotBlank() }
            .map { line ->
                val c = line.split(",")
                Food(
                    name = c[0],
                    labels = c[1].split("|").filter { it.isNotEmpty() },
                    serving = c[2],
                    kcal = c[3].toDouble(),
                    carb = c[4].toDouble(),
                    protein = c[5].toDouble(),
                    fat = c[6].trim().toDouble(),
                )
            }.toList()
    }
}
