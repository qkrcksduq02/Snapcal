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
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.time.LocalDate
import java.time.LocalTime

enum class Screen { HOME, CALENDAR, CAMERA, STATS, SETTINGS, RESULT }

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

    init {
        // 저장 전에 앱이 강제 종료되어 남은 사진을 지운다.
        photos.names().filterNot { db.isPhotoUsed(it) }.forEach { photos.delete(it) }
    }

    private var returnTo = Screen.HOME
    private var analysis: Job? = null

    fun records(from: LocalDate, to: LocalDate = from) = db.between(from, to)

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
        draft = d
        returnTo = from
        screen = Screen.RESULT
    }

    /** 저장. 사진 한 장에 음식이 여러 개면 같은 사진을 공유하는 기록 여러 건이 된다. */
    fun saveDraft() {
        val d = draft ?: return
        if (d.items.isEmpty()) return
        db.save(d.items.mapIndexed { i, item ->
            DietRecord(
                id = if (i == 0) d.recordId else 0,
                date = d.date, meal = d.meal, food = item.food, amount = item.amount, photo = d.photo,
            )
        })
        version++
        closeDraft()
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
        record.photo?.let { if (!db.isPhotoUsed(it)) photos.delete(it) }
        version++
    }

    override fun onCleared() {
        val d = draft
        if (d != null && !d.isEdit) d.photo?.let { photos.delete(it) }
        db.close()
    }
}
