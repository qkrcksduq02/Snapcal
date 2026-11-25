package com.example.cal_cap

import com.example.cal_cap.data.Activity
import com.example.cal_cap.data.FoodList
import com.example.cal_cap.data.Meal
import com.example.cal_cap.data.Profile
import com.example.cal_cap.data.rankFoods
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File
import java.time.LocalTime

class SnapCalTest {
    private val foods = FoodList(File("src/main/assets/foods.csv").useLines { FoodList.parse(it) })
    private val labels = File("src/main/assets/labels.txt").readLines()

    @Test fun `라벨은 2024개이고 음식 목록의 라벨은 모두 모델에 있다`() {
        assertEquals(2024, labels.size)
        foods.foods.flatMap { it.labels }.forEach { assertTrue(it, it in labels) }
    }

    @Test fun `칼로리가 탄단지로 계산한 값과 비슷하다`() {
        foods.foods.forEach {
            val e = 4 * it.carb + 4 * it.protein + 9 * it.fat
            assertTrue(it.name, Math.abs(e - it.kcal) <= it.kcal * 0.12 + 8)
        }
    }

    @Test fun `같은 음식의 라벨 점수를 합쳐 순위를 매긴다`() {
        val scores = FloatArray(labels.size)
        scores[labels.indexOf("Bibimbap")] = 0.4f
        scores[labels.indexOf("Ramen")] = 0.3f
        scores[labels.indexOf("Chinese noodles")] = 0.2f
        val r = rankFoods(labels, scores, foods)
        assertEquals(listOf("라면", "비빔밥"), r.map { it.food.name })
        assertEquals(0.5f, r[0].score, 0.001f)
    }

    @Test fun `띄어쓰기를 무시하고 검색한다`() {
        assertEquals("김치찌개", foods.search("김치 찌개").first().name)
        assertTrue(foods.search("없는음식이름").isEmpty())
    }

    @Test fun `권장 칼로리를 계산한다`() {
        // (10*70 + 6.25*175 - 5*24 + 5) * 1.375 = 2308.3
        assertEquals(2310, Profile(true, 175.0, 70.0, 24, Activity.LIGHT).goal)
    }

    @Test fun `시간대에 맞는 끼니를 고른다`() {
        assertEquals(Meal.BREAKFAST, mealFor(LocalTime.of(8, 0)))
        assertEquals(Meal.LUNCH, mealFor(LocalTime.of(12, 30)))
        assertEquals(Meal.DINNER, mealFor(LocalTime.of(19, 0)))
        assertEquals(Meal.SNACK, mealFor(LocalTime.of(23, 0)))
    }
}
