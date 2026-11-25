package com.example.cal_cap.data

import android.content.Context
import androidx.core.content.edit
import kotlin.math.roundToInt

enum class Activity(val label: String, val factor: Double) {
    LOW("거의 운동 안 함", 1.2),
    LIGHT("가벼운 운동 (주 1~3회)", 1.375),
    MEDIUM("보통 운동 (주 3~5회)", 1.55),
    HIGH("심한 운동 (주 6~7회)", 1.725),
}

data class Profile(
    val male: Boolean,
    val height: Double,
    val weight: Double,
    val age: Int,
    val activity: Activity,
) {
    /** 하루 권장 칼로리: 기초대사량(Mifflin-St Jeor 공식) × 활동량 */
    val goal: Int
        get() {
            val bmr = 10 * weight + 6.25 * height - 5 * age + if (male) 5 else -161
            return (bmr * activity.factor / 10).roundToInt() * 10
        }
}

class ProfileStore(context: Context) {
    private val pref = context.getSharedPreferences("profile", Context.MODE_PRIVATE)

    fun load(): Profile? {
        if (!pref.contains("height")) return null
        return Profile(
            male = pref.getBoolean("male", true),
            height = pref.getFloat("height", 170f).toDouble(),
            weight = pref.getFloat("weight", 65f).toDouble(),
            age = pref.getInt("age", 20),
            activity = Activity.valueOf(pref.getString("activity", null) ?: Activity.LIGHT.name),
        )
    }

    fun save(p: Profile) = pref.edit {
        putBoolean("male", p.male)
        putFloat("height", p.height.toFloat())
        putFloat("weight", p.weight.toFloat())
        putInt("age", p.age)
        putString("activity", p.activity.name)
    }
}
