package com.example.fakecam

import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Matrix
import android.net.Uri
import android.os.Bundle
import android.provider.Settings
import android.view.Gravity
import android.view.View
import android.widget.Button
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.TextView
import android.widget.Toast
import androidx.activity.result.contract.ActivityResultContracts
import androidx.appcompat.app.AlertDialog
import androidx.appcompat.app.AppCompatActivity
import androidx.exifinterface.media.ExifInterface
import java.io.ByteArrayInputStream
import java.io.File

class MainActivity : AppCompatActivity() {

    private lateinit var preview: ImageView
    private lateinit var status: TextView

    private val pickImage = registerForActivityResult(
        ActivityResultContracts.GetContent()
    ) { uri ->
        if (uri == null) return@registerForActivityResult
        try {
            val bmp = loadFixed(uri)
            File(filesDir, CaptureActivity.FAKE_FILE).outputStream().use {
                bmp.compress(Bitmap.CompressFormat.JPEG, 95, it)
            }
            refresh()
            toast("Картинка сохранена ✅")
        } catch (e: Exception) {
            toast("Не получилось: ${e.message}")
        }
    }

    private val testCapture = registerForActivityResult(
        ActivityResultContracts.TakePicturePreview()
    ) { bmp ->
        if (bmp != null) {
            preview.setImageBitmap(bmp)
            toast("Работает! Вот что получило приложение ✅")
        } else {
            toast("Тест отменён. В списке нужно выбрать FakeCam")
        }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        val root = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(20), dp(32), dp(20), dp(32))
        }

        root.addView(text("FakeCam", 30f, bold = true))
        root.addView(text("Подставляет твою картинку вместо фото с камеры", 15f))
        status = text("", 16f, bold = true).also { it.setPadding(0, dp(16), 0, dp(8)) }
        root.addView(status)

        root.addView(step("Шаг 1. Выбери картинку"))
        preview = ImageView(this).apply {
            scaleType = ImageView.ScaleType.CENTER_INSIDE
            layoutParams = LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT, dp(220)
            )
        }
        root.addView(preview)
        root.addView(button("Выбрать картинку") { pickImage.launch("image/*") })

        root.addView(step("Шаг 2. Проверь, что работает"))
        root.addView(text("Нажми кнопку, в списке выбери FakeCam и «Только сейчас».", 14f))
        root.addView(button("Проверить") { testCapture.launch(null) })

        root.addView(step("Шаг 3. Пользуйся"))
        root.addView(
            text(
                "Открой любое приложение, нажми «Сделать фото» и в списке выбери FakeCam. " +
                    "Советую нажимать «Только сейчас», а не «Всегда», чтобы обычная камера " +
                    "продолжала работать.",
                14f
            )
        )

        root.addView(step("Что-то не так?"))
        root.addView(button("Открывается обычная камера") { showHelp() })

        setContentView(ScrollView(this).apply { addView(root) })
        refresh()
    }

    private fun refresh() {
        val f = File(filesDir, CaptureActivity.FAKE_FILE)
        if (f.exists()) {
            status.text = "✅ Картинка выбрана, всё готово"
            preview.setImageBitmap(BitmapFactory.decodeFile(f.absolutePath))
        } else {
            status.text = "⚠️ Картинка ещё не выбрана. Начни с шага 1"
        }
    }

    private fun showHelp() {
        AlertDialog.Builder(this)
            .setTitle("Открывается обычная камера")
            .setMessage(
                "Скорее всего, раньше ты выбрал обычную камеру с пунктом «Всегда». " +
                    "Нажми «Открыть настройки», найди приложение Камера и выбери " +
                    "«Открывать по умолчанию» → «Удалить настройки по умолчанию». " +
                    "После этого Android снова будет спрашивать, чем делать фото."
            )
            .setPositiveButton("Открыть настройки") { _, _ ->
                try {
                    startActivity(android.content.Intent(Settings.ACTION_APPLICATION_SETTINGS))
                } catch (e: Exception) {
                    toast("Открой настройки → Приложения вручную")
                }
            }
            .setNegativeButton("Закрыть", null)
            .show()
    }

    private fun loadFixed(uri: Uri): Bitmap {
        val bytes = contentResolver.openInputStream(uri)?.use { it.readBytes() }
            ?: error("Не удалось прочитать файл")

        val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        BitmapFactory.decodeByteArray(bytes, 0, bytes.size, bounds)
        var sample = 1
        while (maxOf(bounds.outWidth, bounds.outHeight) / sample > 3000) sample *= 2

        var bmp = BitmapFactory.decodeByteArray(
            bytes, 0, bytes.size, BitmapFactory.Options().apply { inSampleSize = sample }
        ) ?: error("Это не картинка")

        val orientation = ExifInterface(ByteArrayInputStream(bytes)).getAttributeInt(
            ExifInterface.TAG_ORIENTATION, ExifInterface.ORIENTATION_NORMAL
        )
        val degrees = when (orientation) {
            ExifInterface.ORIENTATION_ROTATE_90 -> 90f
            ExifInterface.ORIENTATION_ROTATE_180 -> 180f
            ExifInterface.ORIENTATION_ROTATE_270 -> 270f
            else -> 0f
        }
        if (degrees != 0f) {
            val m = Matrix().apply { postRotate(degrees) }
            bmp = Bitmap.createBitmap(bmp, 0, 0, bmp.width, bmp.height, m, true)
        }
        return bmp
    }

    private fun dp(v: Int) = (v * resources.displayMetrics.density).toInt()

    private fun toast(s: String) = Toast.makeText(this, s, Toast.LENGTH_LONG).show()

    private fun text(s: String, size: Float, bold: Boolean = false) = TextView(this).apply {
        text = s
        textSize = size
        if (bold) setTypeface(typeface, android.graphics.Typeface.BOLD)
    }

    private fun step(s: String): View = text(s, 18f, bold = true).apply {
        setPadding(0, dp(24), 0, dp(8))
    }

    private fun button(label: String, onClick: () -> Unit) = Button(this).apply {
        text = label
        isAllCaps = false
        gravity = Gravity.CENTER
        setOnClickListener { onClick() }
    }
}
