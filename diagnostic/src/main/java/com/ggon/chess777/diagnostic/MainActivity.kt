package com.ggon.chess777.diagnostic

import android.app.Activity
import android.os.Build
import android.os.Bundle
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.TextView

class MainActivity : Activity() {
  override fun onCreate(savedInstanceState: Bundle?) {
    super.onCreate(savedInstanceState)
    val details = """
      777ChessEngine — диагностика

      Интерфейс Android запущен успешно.

      Производитель: ${Build.MANUFACTURER}
      Модель: ${Build.MODEL}
      Android: ${Build.VERSION.RELEASE}
      SDK: ${Build.VERSION.SDK_INT}
      ABI: ${Build.SUPPORTED_ABIS.joinToString()}

      Эта диагностическая сборка не подключает C++,
      JNI или библиотеки .so.
    """.trimIndent()
    val text = TextView(this).apply {
      this.text = details
      textSize = 17f
      setPadding(28, 36, 28, 24)
    }
    val content = LinearLayout(this).apply {
      orientation = LinearLayout.VERTICAL
      addView(text)
    }
    setContentView(ScrollView(this).apply { addView(content) })
  }
}
