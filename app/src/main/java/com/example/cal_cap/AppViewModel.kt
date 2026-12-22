package com.example.cal_cap

import android.app.Application
import android.graphics.Bitmap
import android.net.Uri
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.cal_cap.data.Candidate
import com.example.cal_cap.data.DietDb
import com.example.cal_cap.data.DietRecord
import com.example.cal_cap.data.Food
import com.example.cal_cap.data.FoodClassifier
import com.example.cal_cap.data.FoodList
import com.example.cal_cap.data.Meal
import com.example.cal_cap.data.PhotoStore
import com.example.cal_cap.data.Profile
import com.example.cal_cap.data.ProfileStore
import com.example.cal_cap.data.streak
import com.example.cal_cap.ui.kcalText
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.time.LocalDate
import java.time.LocalTime

enum class Screen { HOME, CALENDAR, CAMERA, STATS, SETTINGS, RESULT }

/** 화면 아래에 잠깐 띄우는 안내. deleted 가 있으면 '실행 취소'로 되살릴 수 있다. */
class Notice(val text: String, val deleted: DietRecord? = null)

data class DraftItem(val food: Food, val amount: Double = 1.0)

/** 결과 화면에서 저장하기 전까지 편집 중인 내용 */
class Draft(date: LocalDate, meal: Meal, val recordId: Long = 0) {
    var date by mutableStateOf(date)
    var meal by mutableStateOf(meal)
    var photo by mutableStateOf<String?>(null)
    var candidates by mutableStateOf(emptyList<Candidate>())
    var analyzing by mutableStateOf(false)
    var message by mutableStateOf<String?>(null)
    val items = mutableStateListOf<DraftItem>()
    val isEdit get() = recordId != 0L
}

fun mealFor(time: LocalTime): Meal = when (time.hour) {
    in 5..10 -> Meal.BREAKFAST
    in 11..15 -> Meal.LUNCH
    in 17..21 -> Meal.DINNER
    else -> Meal.SNACK
}

class AppViewModel(app: Application) : AndroidViewModel(app) {
    private val db = DietDb(app)
    private val profileStore = ProfileStore(app)
    val photos = PhotoStore(app)
    val foodList = FoodList.load(app)
    private val classifier by lazy { FoodClassifier(app, foodList) }

    var screen by mutableStateOf(Screen.HOME)
    var profile by mutableStateOf(profileStore.load())
        private set
    var draft by mutableStateOf<Draft?>(null)
        private set
    var captureMeal by mutableStateOf(mealFor(LocalTime.now()))
    var calendarDate by mutableStateOf(LocalDate.now())

    /** 기록이 바뀔 때마다 1씩 늘어나며, 화면은 이 값을 보고 다시 읽는다. */
    var version by mutableIntStateOf(0)
        private set

    var notice by mutableStateOf<Notice?>(null)
        private set

    init {
        // 저장 전에 앱이 강제 종료되어 남은 사진을 지운다.
        photos.names().filterNot { db.isPhotoUsed(it) }.forEach { photos.delete(it) }
    }

    private var returnTo = Screen.HOME
    private var analysis: Job? = null

    fun records(from: LocalDate, to: LocalDate = from) = db.between(from, to)

    fun streak(today: LocalDate): Int = streak(db.recordedDates(), today)

    /** 최근 30일 동안 자주 먹은 음식. 목록에 있는 음식은 목록의 최신 영양값을 쓴다. */
    fun frequentFoods(): List<Food> =
        db.frequentFoods(LocalDate.now().minusDays(30), 6).map { foodList.findByName(it.name) ?: it }

    fun saveProfile(p: Profile) {
        profileStore.save(p)
        profile = p
        screen = Screen.HOME
    }

    fun openCamera() {
        captureMeal = mealFor(LocalTime.now())
        screen = Screen.CAMERA
    }

    fun startFromGallery(uri: Uri) = startAnalysis { photos.read(uri) }

    fun startFromCamera(bitmap: Bitmap, degrees: Int) = startAnalysis { PhotoStore.upright(bitmap, degrees) }

    /** 사진 없이 검색으로 기록 */
    fun startWithoutPhoto() = openDraft(Draft(LocalDate.now(), captureMeal), Screen.HOME)

    /** 달력에서 고른 날짜에 기록. 아직 비어 있는 첫 끼니를 골라 둔다. */
    fun startOn(date: LocalDate) {
        val used = db.between(date, date).map { it.meal }
        val meal = Meal.entries.firstOrNull { it !in used } ?: Meal.SNACK
        openDraft(Draft(date, meal), Screen.CALENDAR)
    }

    private fun startAnalysis(load: () -> Bitmap?) {
        val d = Draft(LocalDate.now(), captureMeal).apply { analyzing = true }
        openDraft(d, Screen.HOME)
        analysis = viewModelScope.launch {
            try {
                val bitmap = withContext(Dispatchers.IO) { load() }
                if (bitmap == null) {
                    d.message = "사진을 읽을 수 없어요. 다른 사진을 골라 주세요."
                    return@launch
                }
                // 취소되어도 파일이 남지 않도록 저장 직후 초안에 연결한다.
                val name = withContext(Dispatchers.IO) { photos.save(bitmap) }
                d.photo = name
                d.candidates = withContext(Dispatchers.Default) { classifier.classify(bitmap) }
                val top = d.candidates.firstOrNull()
                when {
                    top == null -> d.message = "음식을 알아보지 못했어요. 검색해서 추가해 주세요."
                    top.score < 0.3f -> d.message = "확실하지 않아요. 후보를 확인하거나 검색해 주세요."
                }
                if (top != null && d.items.isEmpty()) d.items.add(DraftItem(top.food))
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                d.message = "사진을 처리하지 못했어요. 검색해서 추가해 주세요."
            } finally {
                d.analyzing = false
            }
        }
    }

    fun edit(record: DietRecord) {
        val d = Draft(record.date, record.meal, record.id)
        d.photo = record.photo
        d.items.add(DraftItem(record.food, record.amount))
        openDraft(d, screen)
    }

    private fun openDraft(d: Draft, from: Screen) {
        showNotice(null) // 안내가 저장 버튼을 가리지 않게 한다.
        draft = d
        returnTo = from
        screen = Screen.RESULT
    }

    /** 저장. 음식마다 기록 한 건이 되고, 사진은 찍은 음식인 첫 번째 기록에만 붙인다. */
    fun saveDraft() {
        val d = draft ?: return
        if (d.items.isEmpty()) return
        db.save(d.items.mapIndexed { i, item ->
            DietRecord(
                id = if (i == 0) d.recordId else 0,
                date = d.date, meal = d.meal, food = item.food, amount = item.amount,
                photo = if (i == 0) d.photo else null,
            )
        })
        version++
        val first = d.items.first().food.name
        val names = if (d.items.size > 1) "$first 외 ${d.items.size - 1}개" else first
        val kcal = kcalText(d.items.sumOf { it.food.kcal * it.amount })
        closeDraft()
        showNotice(Notice("$names, $kcal ${if (d.isEdit) "수정했어요" else "기록했어요"}"))
    }

    fun cancelDraft() {
        val d = draft
        analysis?.cancel()
        if (d != null && !d.isEdit) d.photo?.let { photos.delete(it) }
        closeDraft()
    }

    private fun closeDraft() {
        draft = null
        screen = returnTo
    }

    fun delete(record: DietRecord) {
        db.delete(record.id)
        version++
        showNotice(Notice("${record.food.name} 기록을 삭제했어요", record))
    }

    /** 새 안내를 띄우고 이전 안내를 마무리한다. */
    private fun showNotice(new: Notice?) {
        val old = notice
        notice = new
        // 되돌릴 기회가 지났으므로 남은 사진을 지운다.
        old?.deleted?.photo?.let { if (!db.isPhotoUsed(it)) photos.delete(it) }
    }

    /** 안내가 사라졌을 때 화면에서 부른다. */
    fun noticeDone(n: Notice, undo: Boolean) {
        if (notice !== n) return
        if (undo && n.deleted != null) {
            db.restore(n.deleted)
            version++
        }
        showNotice(null)
    }

    override fun onCleared() {
        val d = draft
        if (d != null && !d.isEdit) d.photo?.let { photos.delete(it) }
        db.close()
    }
}
