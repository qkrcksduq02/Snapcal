package com.example.cal_cap.data

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Matrix
import android.net.Uri
import androidx.core.graphics.scale
import androidx.exifinterface.media.ExifInterface
import java.io.File
import java.util.UUID

/** 사진을 앱 내부 저장소(files/photos)에 보관한다. DB에는 파일 이름만 저장한다. */
class PhotoStore(private val context: Context) {
    private val dir = File(context.filesDir, "photos").apply { mkdirs() }

    fun file(name: String) = File(dir, name)

    fun save(bitmap: Bitmap): String {
        val name = "${UUID.randomUUID()}.jpg"
        file(name).outputStream().use { bitmap.compress(Bitmap.CompressFormat.JPEG, 88, it) }
        return name
    }

    fun names(): List<String> = dir.list().orEmpty().toList()

    fun delete(name: String) {
        file(name).delete()
    }

    /** 앨범에서 고른 사진을 똑바로 세워서 읽는다. 읽을 수 없으면 null */
    fun read(uri: Uri): Bitmap? {
        val resolver = context.contentResolver
        val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        resolver.openInputStream(uri)?.use { BitmapFactory.decodeStream(it, null, bounds) }
        var sample = 1
        while (maxOf(bounds.outWidth, bounds.outHeight) / (sample * 2) >= MAX_SIZE) sample *= 2
        val options = BitmapFactory.Options().apply { inSampleSize = sample }
        val bitmap = resolver.openInputStream(uri)?.use { BitmapFactory.decodeStream(it, null, options) }
            ?: return null
        val degrees = resolver.openInputStream(uri)?.use { ExifInterface(it).rotationDegrees } ?: 0
        return upright(bitmap, degrees)
    }

    companion object {
        private const val MAX_SIZE = 1280

        /** 회전을 바로잡고 너무 큰 사진은 줄인다. */
        fun upright(bitmap: Bitmap, degrees: Int): Bitmap {
            val ratio = MAX_SIZE.toFloat() / maxOf(bitmap.width, bitmap.height)
            val small = if (ratio < 1f) {
                bitmap.scale((bitmap.width * ratio).toInt(), (bitmap.height * ratio).toInt())
            } else bitmap
            if (degrees == 0) return small
            val matrix = Matrix().apply { postRotate(degrees.toFloat()) }
            return Bitmap.createBitmap(small, 0, 0, small.width, small.height, matrix, true)
        }
    }
}
