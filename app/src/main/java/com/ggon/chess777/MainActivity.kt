package com.ggon.chess777
import android.app.Activity
import android.os.Bundle
import android.graphics.Typeface
import android.widget.Button
import android.widget.EditText
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.TextView
class MainActivity : Activity() {
  companion object { init { System.loadLibrary("777chess") } }
  private external fun nativeNewGame()
  private external fun nativePlayMove(move: String): Boolean
  private external fun nativeBestMove(depth: Int): String
  private external fun nativeGetFen(): String
  private lateinit var status: TextView
  private lateinit var fenView: TextView
  private lateinit var moveInput: EditText
  override fun onCreate(savedInstanceState: Bundle?) {
    super.onCreate(savedInstanceState)
    nativeNewGame()
    val content = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL; setPadding(24, 28, 24, 24) }
    content.addView(TextView(this).apply { text = "777ChessEngine"; textSize = 26f; typeface = Typeface.DEFAULT_BOLD })
    status = TextView(this).apply { textSize = 16f; text = "Новая партия" }
    moveInput = EditText(this).apply { hint = "Ваш ход, например e2e4"; singleLine = true }
    fenView = TextView(this).apply { textSize = 13f }
    content.addView(status)
    content.addView(moveInput)
    content.addView(Button(this).apply {
      text = "Сделать мой ход"
      setOnClickListener {
        val move = moveInput.text.toString().trim()
        if (nativePlayMove(move)) { status.text = "Принят ход: $move"; moveInput.text.clear(); refreshPosition() }
        else status.text = "Некорректный ход. Формат: e2e4 или e7e8q."
      }
    })
    content.addView(Button(this).apply {
      text = "Ход движка (глубина 4)"
      setOnClickListener { val move = nativeBestMove(4); status.text = if (move == "0000") "Нет доступных ходов" else "Ход движка: $move"; refreshPosition() }
    })
    content.addView(Button(this).apply {
      text = "Новая партия"
      setOnClickListener { nativeNewGame(); status.text = "Новая партия"; moveInput.text.clear(); refreshPosition() }
    })
    content.addView(TextView(this).apply { text = "Текущая позиция (FEN):"; setPadding(0, 20, 0, 6); typeface = Typeface.DEFAULT_BOLD })
    content.addView(fenView)
    setContentView(ScrollView(this).apply { addView(content) })
    refreshPosition()
  }
  private fun refreshPosition() { fenView.text = nativeGetFen() }
}