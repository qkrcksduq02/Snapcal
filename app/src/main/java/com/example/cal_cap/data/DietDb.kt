package com.example.cal_cap.data

import android.content.ContentValues
import android.content.Context
import android.database.sqlite.SQLiteDatabase
import android.database.sqlite.SQLiteOpenHelper
import java.time.LocalDate

enum class Meal(val label: String) {
    BREAKFAST("아침"), LUNCH("점심"), DINNER("저녁"), SNACK("간식")
}

/** 먹은 음식 한 건. food 는 1인분 기준이고 amount 는 먹은 양(인분)이다. */
data class DietRecord(
    val id: Long = 0,
    val date: LocalDate,
    val meal: Meal,
    val food: Food,
    val amount: Double,
    val photo: String?,
) {
    val kcal get() = food.kcal * amount
    val carb get() = food.carb * amount
    val protein get() = food.protein * amount
    val fat get() = food.fat * amount
}

class DietDb(context: Context) : SQLiteOpenHelper(context, "diet.db", null, 2) {

    override fun onCreate(db: SQLiteDatabase) {
        db.execSQL(
            """CREATE TABLE record (
                id INTEGER PRIMARY KEY AUTOINCREMENT,
                date TEXT NOT NULL,
                meal TEXT NOT NULL,
                name TEXT NOT NULL,
                serving TEXT NOT NULL,
                kcal REAL NOT NULL,
                carb REAL NOT NULL,
                protein REAL NOT NULL,
                fat REAL NOT NULL,
                amount REAL NOT NULL,
                photo TEXT)"""
        )
        db.execSQL("CREATE INDEX idx_record_date ON record(date)")
    }

    override fun onUpgrade(db: SQLiteDatabase, oldVersion: Int, newVersion: Int) {
        // 버전 1은 함께 추가한 음식에도 같은 사진을 붙였다. 먼저 저장된 음식에만 남긴다.
        if (oldVersion < 2) db.execSQL(
            """UPDATE record SET photo = NULL WHERE photo IS NOT NULL
               AND id NOT IN (SELECT MIN(id) FROM record WHERE photo IS NOT NULL GROUP BY photo)"""
        )
    }

    /** 여러 건을 한 번에 저장한다. id 가 0이면 추가, 아니면 수정한다. */
    fun save(records: List<DietRecord>) {
        val db = writableDatabase
        db.beginTransaction()
        try {
            for (r in records) {
                val values = values(r)
                if (r.id == 0L) db.insertOrThrow("record", null, values)
                else db.update("record", values, "id = ?", arrayOf(r.id.toString()))
            }
            db.setTransactionSuccessful()
        } finally {
            db.endTransaction()
        }
    }

    /** 방금 삭제한 기록을 같은 번호로 되살린다. */
    fun restore(r: DietRecord) {
        writableDatabase.insertOrThrow("record", null, values(r).apply { put("id", r.id) })
    }

    private fun values(r: DietRecord) = ContentValues().apply {
        put("date", r.date.toString())
        put("meal", r.meal.name)
        put("name", r.food.name)
        put("serving", r.food.serving)
        put("kcal", r.food.kcal)
        put("carb", r.food.carb)
        put("protein", r.food.protein)
        put("fat", r.food.fat)
        put("amount", r.amount)
        put("photo", r.photo)
    }

    /** since 이후 자주 먹은 음식. 횟수가 같으면 최근에 먹은 것이 먼저이고, 영양값은 마지막 기록의 것이다. */
    fun frequentFoods(since: LocalDate, limit: Int): List<Food> =
        readableDatabase.rawQuery(
            """SELECT name, serving, kcal, carb, protein, fat, MAX(id) AS last, COUNT(*) AS times
               FROM record WHERE date >= ? GROUP BY name ORDER BY times DESC, last DESC LIMIT $limit""",
            arrayOf(since.toString())
        ).use { c ->
            buildList {
                while (c.moveToNext()) add(
                    Food(c.getString(0), c.getString(1), c.getDouble(2), c.getDouble(3), c.getDouble(4), c.getDouble(5))
                )
            }
        }

    fun delete(id: Long) {
        writableDatabase.delete("record", "id = ?", arrayOf(id.toString()))
    }

    /** from 부터 to 까지(양 끝 포함)의 기록 */
    fun between(from: LocalDate, to: LocalDate): List<DietRecord> =
        readableDatabase.query(
            "record", null, "date BETWEEN ? AND ?",
            arrayOf(from.toString(), to.toString()), null, null, "date, id"
        ).use { c ->
            fun s(column: String) = c.getString(c.getColumnIndexOrThrow(column))
            fun d(column: String) = c.getDouble(c.getColumnIndexOrThrow(column))
            buildList {
                while (c.moveToNext()) add(
                    DietRecord(
                        id = c.getLong(c.getColumnIndexOrThrow("id")),
                        date = LocalDate.parse(s("date")),
                        meal = Meal.valueOf(s("meal")),
                        food = Food(s("name"), s("serving"), d("kcal"), d("carb"), d("protein"), d("fat")),
                        amount = d("amount"),
                        photo = s("photo"),
                    )
                )
            }
        }

    /** 기록이 하나라도 있는 날짜들 */
    fun recordedDates(): Set<LocalDate> =
        readableDatabase.query(true, "record", arrayOf("date"), null, null, null, null, null, null).use { c ->
            buildSet { while (c.moveToNext()) add(LocalDate.parse(c.getString(0))) }
        }

    fun isPhotoUsed(photo: String): Boolean =
        readableDatabase.query("record", arrayOf("id"), "photo = ?", arrayOf(photo), null, null, null, "1")
            .use { it.count > 0 }
}
