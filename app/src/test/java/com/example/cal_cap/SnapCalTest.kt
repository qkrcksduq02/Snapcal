package com.example.cal_cap

import com.example.cal_cap.data.Activity
import com.example.cal_cap.data.FoodList
import com.example.cal_cap.data.Meal
import com.example.cal_cap.data.Profile
import com.example.cal_cap.data.Treadmill
import com.example.cal_cap.data.coachMessage
import com.example.cal_cap.data.macroGoal
import com.example.cal_cap.data.minutesText
import com.example.cal_cap.data.quantityText
import com.example.cal_cap.data.rankFoods
import com.example.cal_cap.data.streak
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File
import java.time.LocalDate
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

    @Test fun `모든 음식에 영양값 출처가 있다`() {
        foods.foods.forEach { assertTrue(it.name, it.source in setOf("식약처", "식약처 제품평균", "추정")) }
        // 식약처 비빔밥: 100g당 142kcal
        assertEquals(639.0, foods.search("비빔밥").first().kcal, 1.0)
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

    @Test fun `먹은 양을 무게로 보여 준다`() {
        assertEquals("약 338g", foods.findByName("비빔밥")!!.quantityText(0.75))
        assertEquals("약 300g", foods.findByName("삼겹살구이")!!.quantityText(2.0)) // 1인분(구운 것 150g)
        foods.foods.forEach { assertTrue(it.name, it.quantityText(1.0) != null) }
        assertEquals(null, foods.foods[0].copy(serving = "직접 입력").quantityText(1.0))
    }

    @Test fun `띄어쓰기를 무시하고 검색한다`() {
        assertEquals("김치찌개", foods.search("김치 찌개").first().name)
        assertTrue(foods.search("없는음식이름").isEmpty())
    }

    @Test fun `권장 칼로리를 계산한다`() {
        // (10*70 + 6.25*175 - 5*24 + 5) * 1.375 = 2308.3
        assertEquals(2310, Profile(true, 175.0, 70.0, 24, Activity.LIGHT).goal)
    }

    @Test fun `연속 기록일을 센다`() {
        val today = LocalDate.of(2026, 3, 1)
        fun ago(vararg n: Long) = n.map { today.minusDays(it) }.toSet()
        assertEquals(0, streak(emptySet(), today))
        assertEquals(3, streak(ago(0, 1, 2, 4), today))
        assertEquals(2, streak(ago(1, 2), today)) // 오늘은 아직 기록 전
        assertEquals(0, streak(ago(2, 3), today))
    }

    @Test fun `런닝머신 시간을 계산한다`() {
        // 달리기: 511 / (7.3 * 70) = 1시간, 걷기: 231 / (3.3 * 70) = 1시간
        assertEquals(60, Treadmill.RUN.minutes(511.0, 70.0))
        assertEquals(60, Treadmill.WALK.minutes(231.0, 70.0))
        assertEquals(listOf("45분", "1시간", "1시간 5분"), listOf(45, 60, 65).map { minutesText(it) })
    }

    @Test fun `탄단지 목표를 합치면 권장 칼로리가 된다`() {
        val g = macroGoal(2000)
        assertEquals(2000.0, g.carb * 4 + g.protein * 4 + g.fat * 9, 0.01)
    }

    @Test fun `섭취량에 따라 한마디가 달라진다`() {
        assertTrue("첫 끼" in coachMessage(8, 0.0, 2000))
        assertTrue("1,300kcal" in coachMessage(13, 700.0, 2000))
        assertTrue("든든하게 챙겨" in coachMessage(19, 700.0, 2000))
        assertTrue("딱 맞게" in coachMessage(20, 2000.0, 2000))
        assertTrue("조금 넘었어요" in coachMessage(20, 2100.0, 2000))
        assertTrue("하루쯤은 괜찮아요" in coachMessage(20, 2500.0, 2000))
    }

    @Test fun `시간대에 맞는 끼니를 고른다`() {
        assertEquals(Meal.BREAKFAST, mealFor(LocalTime.of(8, 0)))
        assertEquals(Meal.LUNCH, mealFor(LocalTime.of(12, 30)))
        assertEquals(Meal.DINNER, mealFor(LocalTime.of(19, 0)))
        assertEquals(Meal.SNACK, mealFor(LocalTime.of(23, 0)))
    }
}
