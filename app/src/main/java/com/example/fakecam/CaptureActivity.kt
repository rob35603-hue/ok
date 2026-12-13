package com.example.fakecam

import android.app.Activity
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.provider.MediaStore
import android.widget.Toast
import java.io.File

class CaptureActivity : Activity() {

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        val source = File(filesDir, FAKE_FILE)
        if (!source.exists()) {
            Toast.makeText(this, "Сначала выбери картинку в FakeCam", Toast.LENGTH_LONG).show()
            setResult(RESULT_CANCELED)
            startActivity(Intent(this, MainActivity::class.java))
            finish()
            return
        }

        val outputUri: Uri? = if (Build.VERSION.SDK_INT >= 33) {
            intent.getParcelableExtra(MediaStore.EXTRA_OUTPUT, Uri::class.java)
        } else {
            @Suppress("DEPRECATION")
            intent.getParcelableExtra(MediaStore.EXTRA_OUTPUT)
        }

        try {
            if (outputUri != null) {
                contentResolver.openOutputStream(outputUri)?.use { out ->
                    source.inputStream().use { it.copyTo(out) }
                } ?: throw IllegalStateException("Нет доступа к файлу")
                setResult(RESULT_OK)
            } else {
                val full = BitmapFactory.decodeFile(source.absolutePath)
                val h = (256f * full.height / full.width).toInt().coerceAtLeast(1)
                val thumb = Bitmap.createScaledBitmap(full, 256, h, true)
                setResult(RESULT_OK, Intent().putExtra("data", thumb))
            }
        } catch (e: Exception) {
            Toast.makeText(this, "Ошибка: ${e.message}", Toast.LENGTH_LONG).show()
            setResult(RESULT_CANCELED)
        }
        finish()
    }

    companion object {
        const val FAKE_FILE = "fake.jpg"
    }
}
