package com.example.cal_cap.data

import java.time.LocalDate
import java.util.Locale
import kotlin.math.ceil
import kotlin.math.roundToInt

/** 하루 탄단지 목표(g). 권장 칼로리를 탄수화물 55%, 단백질 20%, 지방 25%로 나눈다. */
data class MacroGoal(val carb: Double, val protein: Double, val fat: Double)

fun macroGoal(kcal: Int) = MacroGoal(kcal * 0.55 / 4, kcal * 0.20 / 4, kcal * 0.25 / 9)

/** 오늘까지 며칠 연속으로 기록했는지 센다. 오늘 기록이 아직 없으면 어제까지의 연속일이다. */
fun streak(dates: Set<LocalDate>, today: LocalDate): Int {
    val start = if (today in dates) today else today.minusDays(1)
    return generateSequence(start) { it.minusDays(1) }.takeWhile { it in dates }.count()
}

/** 런닝머신 운동. met 은 운동 강도(가만히 있을 때 = 1)로, Compendium of Physical Activities 값이다. */
enum class Treadmill(val label: String, val met: Double) {
    WALK("빠르게 걷기 (시속 5.6km)", 4.3),
    RUN("달리기 (시속 8km)", 8.3);

    /**
     * kcal 를 쓰는 데 걸리는 시간(분). 1MET = 체중 1kg당 시간당 1kcal.
     * 가만히 있어도 쓰는 1MET 는 하루 권장 칼로리에 이미 들어 있어 뺀다.
     */
    fun minutes(kcal: Double, weight: Double): Int = ceil(kcal / ((met - 1) * weight) * 60).toInt()
}

fun minutesText(minutes: Int): String = when {
    minutes < 60 -> "${minutes}분"
    minutes % 60 == 0 -> "${minutes / 60}시간"
    else -> "${minutes / 60}시간 ${minutes % 60}분"
}

/** 시간대와 섭취량에 맞는 한마디. 많이 먹은 날에도 나무라거나 굶으라고 하지 않는다. */
fun coachMessage(hour: Int, total: Double, goal: Int): String {
    val left = goal - total
    val leftText = String.format(Locale.KOREA, "%,d", (left / 10).roundToInt() * 10)
    return when {
        total <= 0 -> when (hour) {
            in 5..10 -> "좋은 아침이에요! 첫 끼를 기록해 볼까요?"
            in 11..16 -> "오늘 드신 음식을 기록해 볼까요?"
            in 17..21 -> "하루가 가기 전에 오늘 식사를 남겨 보세요."
            else -> "편안한 밤이에요. 내일도 함께 기록해요."
        }
        total > goal * 1.2 -> "오늘은 든든하게 드셨네요. 하루쯤은 괜찮아요, 내일 평소대로 드시면 돼요."
        total > goal -> "목표를 조금 넘었어요. 이 정도는 금방 균형을 찾을 수 있어요."
        total >= goal * 0.9 -> "목표에 딱 맞게 드셨어요. 오늘도 잘하셨어요!"
        hour in 5..10 -> "좋은 출발이에요! 오늘 ${leftText}kcal 더 드실 수 있어요."
        hour in 11..16 -> "잘하고 있어요. 남은 끼니에 ${leftText}kcal를 나눠 드세요."
        hour in 17..21 && total < goal * 0.5 -> "아직 많이 부족해요. 저녁은 든든하게 챙겨 드세요."
        hour in 17..21 -> "잘하고 있어요. 저녁까지 ${leftText}kcal 여유가 있어요."
        total < goal * 0.5 -> "오늘은 적게 드셨네요. 내일은 끼니를 잘 챙겨 드세요."
        else -> "오늘 하루도 수고하셨어요. 푹 쉬세요!"
    }
}
