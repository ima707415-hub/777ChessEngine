package com.ggon.chess777

import android.app.Activity
import android.os.Bundle
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.Typeface
import android.view.MotionEvent
import android.view.View
import android.widget.Button
import android.widget.SeekBar
import android.widget.Switch
import android.app.AlertDialog
import android.media.AudioManager
import android.media.ToneGenerator
import android.animation.ValueAnimator
import android.view.animation.DecelerateInterpolator
import android.widget.LinearLayout
import android.widget.TextView
import kotlin.math.min

class MainActivity : Activity() {
  private external fun nativeNewGame()
  private external fun nativePlayMove(move: String): Boolean
  private external fun nativeBestMove(depth: Int): String
  private external fun nativeGetFen(): String

  private lateinit var status: TextView
  private lateinit var boardView: ChessBoardView
  private val preferences by lazy { getSharedPreferences("chess_settings", MODE_PRIVATE) }
  private var animationDuration: Int
    get() = preferences.getInt("animation_duration", 280)
    set(value) { preferences.edit().putInt("animation_duration", value).apply() }
  private var moveSoundEnabled: Boolean
    get() = preferences.getBoolean("move_sound", true)
    set(value) { preferences.edit().putBoolean("move_sound", value).apply() }

  override fun onCreate(savedInstanceState: Bundle?) {
    super.onCreate(savedInstanceState)
    if (BuildConfig.DIAGNOSTIC_MODE) {
      showDiagnostic()
      return
    }

    try {
      System.loadLibrary("777chess")
    } catch (error: UnsatisfiedLinkError) {
      showStartupError("Не удалось загрузить нативный движок 777chess.\n\nПодробности: ${error.message}")
      return
    } catch (error: SecurityException) {
      showStartupError("Android запретил загрузку нативного движка.\n\nПодробности: ${error.message}")
      return
    }

    try {
      nativeNewGame()
      showGame()
    } catch (error: LinkageError) {
      showStartupError("Ошибка связи приложения с нативным движком.\n\nПодробности: ${error.message}")
    }
  }

  private fun showStartupError(message: String) {
    val text = TextView(this).apply {
      text = "777ChessEngine\n\n$message"
      textSize = 17f
      setPadding(28, 36, 28, 24)
    }
    setContentView(text)
  }

  private fun showGame() {
    val root = LinearLayout(this).apply {
      orientation = LinearLayout.VERTICAL
      setPadding(dp(12), dp(18), dp(12), dp(12))
      setBackgroundColor(Color.rgb(245, 242, 234))
    }

    root.addView(TextView(this).apply {
      text = "777ChessEngine"
      textSize = 25f
      typeface = Typeface.DEFAULT_BOLD
      setTextColor(Color.rgb(35, 38, 42))
    })

    status = TextView(this).apply {
      text = "Белые ходят первыми. Выбери фигуру, затем клетку."
      textSize = 15f
      setTextColor(Color.rgb(45, 48, 52))
      setPadding(0, dp(8), 0, dp(8))
    }
    root.addView(status)

    boardView = ChessBoardView(this).apply {
      layoutParams = LinearLayout.LayoutParams(
        LinearLayout.LayoutParams.MATCH_PARENT, 0, 1f
      )
      minimumHeight = dp(280)
      onMoveAttempt = { from, to -> playHumanMove(from, to) }
    }
    root.addView(boardView)

    root.addView(Button(this).apply {
      text = "Настройки"
      setOnClickListener { showSettings() }
    })

    root.addView(Button(this).apply {
      text = "Новая партия"
      setOnClickListener {
        nativeNewGame()
        boardView.clearSelection()
        refreshPosition()
        status.text = "Новая партия. Ваш ход — белые."
      }
    })

    setContentView(root)
    refreshPosition()
  }

  private fun showSettings() {
    val content = LinearLayout(this).apply {
      orientation = LinearLayout.VERTICAL
      setPadding(dp(20), dp(12), dp(20), dp(4))
    }
    content.addView(TextView(this).apply {
      text = "Скорость анимации"
      textSize = 16f
    })
    val speedLabel = TextView(this).apply {
      text = animationDuration.toString() + " мс"
      textSize = 14f
    }
    content.addView(speedLabel)
    val speed = SeekBar(this).apply {
      max = 900
      progress = animationDuration - 100
      setOnSeekBarChangeListener(object : SeekBar.OnSeekBarChangeListener {
        override fun onProgressChanged(seekBar: SeekBar?, progress: Int, fromUser: Boolean) {
          speedLabel.text = (progress + 100).toString() + " мс"
        }
        override fun onStartTrackingTouch(seekBar: SeekBar?) {}
        override fun onStopTrackingTouch(seekBar: SeekBar?) {}
      })
    }
    content.addView(speed)
    val sound = Switch(this).apply {
      text = "Звук при ходе фигуры"
      isChecked = moveSoundEnabled
      setPadding(0, dp(12), 0, dp(4))
    }
    content.addView(sound)
    AlertDialog.Builder(this)
      .setTitle("Настройки")
      .setView(content)
      .setNegativeButton("Отмена", null)
      .setPositiveButton("Сохранить") { _, _ ->
        animationDuration = speed.progress + 100
        moveSoundEnabled = sound.isChecked
      }
      .show()
  }

  private fun pieceAt(fen: String, square: Int): Char {
    val ranks = fen.substringBefore(' ').split('/')
    val row = ranks.getOrNull(7 - square / 8) ?: return '.'
    var file = 0
    for (c in row) {
      if (c in '1'..'8') file += c - '0'
      else {
        if (file == square % 8) return c
        file++
      }
    }
    return '.'
  }

  private fun squareIndex(name: String): Int {
    if (name.length != 2) return -1
    val file = name[0] - 'a'
    val rank = name[1] - '1'
    return if (file in 0..7 && rank in 0..7) rank * 8 + file else -1
  }

  private fun animateMove(from: Int, to: Int, piece: Char) {
    boardView.animatePiece(from, to, piece, animationDuration)
    if (moveSoundEnabled) {
      try {
        val tone = ToneGenerator(AudioManager.STREAM_SYSTEM, 45)
        tone.startTone(ToneGenerator.TONE_PROP_BEEP, 65)
        tone.release()
      } catch (_: RuntimeException) { }
    }
  }

  private fun playHumanMove(from: Int, to: Int) {
    val fen = nativeGetFen()
    val movingPiece = pieceAt(fen, from)
    val placement = fen.substringBefore(' ')
    val ranks = placement.split('/')
    val fromRank = from / 8
    val fromFile = from % 8
    var piece = '.'
    var file = 0
    for (c in ranks[7 - fromRank]) {
      if (c in '1'..'8') {
        file += c - '0'
      } else {
        if (file == fromFile) {
          piece = c
          break
        }
        file++
      }
    }

    var move = squareName(from) + squareName(to)
    if ((piece == 'P' && to / 8 == 7) || (piece == 'p' && to / 8 == 0)) {
      move += "q"
    }

    if (!nativePlayMove(move)) {
      status.text = "Такой ход невозможен. Выбери другую клетку."
      boardView.clearSelection()
      return
    }

    refreshPosition()
    animateMove(from, to, movingPiece)
    status.text = "Ваш ход: ${move.uppercase()}. Движок думает…"
    boardView.isEnabled = false

    try {
      val beforeReply = nativeGetFen()
      val reply = nativeBestMove(4)
      refreshPosition()
      if (reply.length >= 4 && reply != "0000") {
        val replyFrom = squareIndex(reply.substring(0, 2))
        val replyTo = squareIndex(reply.substring(2, 4))
        animateMove(replyFrom, replyTo, pieceAt(beforeReply, replyFrom))
      }
      status.text = if (reply == "0000") {
        "Партия завершена. Нет доступных ходов."
      } else {
        "Движок ответил: ${reply.uppercase()}. Ваш ход."
      }
    } catch (error: RuntimeException) {
      status.text = "Ваш ход принят, но движок не смог ответить: ${error.message}"
    } finally {
      boardView.isEnabled = true
    }
  }

  private fun refreshPosition() {
    boardView.updateFen(nativeGetFen())
  }

  private fun squareName(square: Int): String {
    return "${'a' + (square % 8)}${'1' + (square / 8)}"
  }

  private fun dp(value: Int): Int =
    (value * resources.displayMetrics.density + 0.5f).toInt()

  private fun showDiagnostic() {
    val content = LinearLayout(this).apply {
      orientation = LinearLayout.VERTICAL
      setPadding(28, 36, 28, 28)
    }
    content.addView(TextView(this).apply {
      text = "777ChessEngine — диагностика"
      textSize = 24f
      typeface = Typeface.DEFAULT_BOLD
    })
    content.addView(TextView(this).apply {
      text = "Диагностический экран запущен успешно.\n\n" +
        "Эта сборка намеренно НЕ загружает нативную библиотеку 777chess и НЕ вызывает JNI.\n\n" +
        "Устройство: ${android.os.Build.MANUFACTURER} ${android.os.Build.MODEL}\n" +
        "Android: ${android.os.Build.VERSION.RELEASE} (API ${android.os.Build.VERSION.SDK_INT})\n" +
        "ABI: ${android.os.Build.SUPPORTED_ABIS.joinToString()}"
      textSize = 16f
      setPadding(0, 24, 0, 0)
    })
    setContentView(content)
  }

  private class ChessBoardView(context: android.content.Context) : View(context) {
    private val boardPaint = Paint(Paint.ANTI_ALIAS_FLAG)
    private val piecePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
      textAlign = Paint.Align.CENTER
      typeface = Typeface.create("serif", Typeface.NORMAL)
    }
    private val selectionPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
      style = Paint.Style.STROKE
      strokeWidth = 4f
      color = Color.rgb(245, 190, 45)
    }
    private var squares = CharArray(64) { '.' }
    private var whiteToMove = true
    private var selected: Int? = null
    private var animationFrom = -1
    private var animationTo = -1
    private var animationPiece = '.'
    private var animationProgress = 1f
    var onMoveAttempt: ((Int, Int) -> Unit)? = null

    fun updateFen(fen: String) {
      val fields = fen.trim().split(Regex("\\s+"))
      if (fields.isEmpty()) return
      val ranks = fields[0].split('/')
      if (ranks.size != 8) return
      val next = CharArray(64) { '.' }
      for (fenRank in 0 until 8) {
        var file = 0
        for (c in ranks[fenRank]) {
          if (c in '1'..'8') {
            file += c - '0'
          } else if (file < 8) {
            next[(7 - fenRank) * 8 + file] = c
            file++
          }
        }
      }
      squares = next
      whiteToMove = fields.getOrNull(1) != "b"
      selected = null
      invalidate()
    }

    fun animatePiece(from: Int, to: Int, piece: Char, duration: Int) {
      if (from !in 0..63 || to !in 0..63 || piece == '.' || duration <= 100) return
      animationFrom = from
      animationTo = to
      animationPiece = piece
      animationProgress = 0f
      ValueAnimator.ofFloat(0f, 1f).apply {
        this.duration = duration.toLong()
        interpolator = DecelerateInterpolator()
        addUpdateListener {
          animationProgress = it.animatedValue as Float
          invalidate()
        }
        addListener(object : android.animation.AnimatorListenerAdapter() {
          override fun onAnimationEnd(animation: android.animation.Animator) {
            animationFrom = -1
            animationTo = -1
            animationPiece = '.'
            animationProgress = 1f
            invalidate()
          }
        })
        start()
      }
    }

    fun clearSelection() {
      selected = null
      invalidate()
    }

    override fun onDraw(canvas: Canvas) {
      super.onDraw(canvas)
      val boardSize = min(width, height).toFloat()
      val cell = boardSize / 8f
      val left = (width - boardSize) / 2f
      val top = (height - boardSize) / 2f

      for (rank in 0..7) {
        for (file in 0..7) {
          val x = left + file * cell
          val y = top + (7 - rank) * cell
          boardPaint.style = Paint.Style.FILL
          boardPaint.color = if ((rank + file) % 2 == 0)
            Color.rgb(238, 216, 181) else Color.rgb(181, 136, 99)
          canvas.drawRect(x, y, x + cell, y + cell, boardPaint)

          val index = rank * 8 + file
          if (selected == index) {
            canvas.drawRect(x + 2f, y + 2f, x + cell - 2f, y + cell - 2f, selectionPaint)
          }

          val piece = squares[index]
          if (piece != '.' && !(animationFrom == index && animationProgress < 1f)) {
            val symbol = when (piece) {
              'K' -> "♔"; 'Q' -> "♕"; 'R' -> "♖"
              'B' -> "♗"; 'N' -> "♘"; 'P' -> "♙"
              'k' -> "♚"; 'q' -> "♛"; 'r' -> "♜"
              'b' -> "♝"; 'n' -> "♞"; 'p' -> "♟"
              else -> ""
            }
            piecePaint.textSize = cell * 0.76f
            piecePaint.style = Paint.Style.STROKE
            piecePaint.strokeWidth = cell * 0.025f
            piecePaint.color = if (piece.isUpperCase()) Color.rgb(55, 48, 40) else Color.WHITE
            val metrics = piecePaint.fontMetrics
            val baseline = y + cell / 2f - (metrics.ascent + metrics.descent) / 2f
            canvas.drawText(symbol, x + cell / 2f, baseline, piecePaint)
            piecePaint.style = Paint.Style.FILL
            piecePaint.color = if (piece.isUpperCase()) Color.WHITE else Color.rgb(35, 35, 35)
            canvas.drawText(symbol, x + cell / 2f, baseline, piecePaint)
          }
        }
      }
    }


      if (animationFrom in 0..63 && animationTo in 0..63 && animationProgress < 1f) {
        val fromX = left + (animationFrom % 8 + 0.5f) * cell
        val fromY = top + (7 - animationFrom / 8 + 0.5f) * cell
        val toX = left + (animationTo % 8 + 0.5f) * cell
        val toY = top + (7 - animationTo / 8 + 0.5f) * cell
        val x = fromX + (toX - fromX) * animationProgress
        val y = fromY + (toY - fromY) * animationProgress
        val symbol = when (animationPiece) {
          'K' -> "♔"; 'Q' -> "♕"; 'R' -> "♖"; 'B' -> "♗"; 'N' -> "♘"; 'P' -> "♙"
          'k' -> "♚"; 'q' -> "♛"; 'r' -> "♜"; 'b' -> "♝"; 'n' -> "♞"; 'p' -> "♟"
          else -> ""
        }
        piecePaint.textSize = cell * 0.76f
        piecePaint.textAlign = Paint.Align.CENTER
        piecePaint.style = Paint.Style.FILL
        piecePaint.color = if (animationPiece.isUpperCase()) Color.WHITE else Color.rgb(35, 35, 35)
        val metrics = piecePaint.fontMetrics
        val baseline = y - (metrics.ascent + metrics.descent) / 2f
        canvas.drawText(symbol, x, baseline, piecePaint)
      }

    override fun onTouchEvent(event: MotionEvent): Boolean {
      if (!isEnabled) return true
      if (event.action != MotionEvent.ACTION_UP) return true

      val boardSize = min(width, height).toFloat()
      val cell = boardSize / 8f
      val left = (width - boardSize) / 2f
      val top = (height - boardSize) / 2f
      val file = ((event.x - left) / cell).toInt()
      val screenRank = ((event.y - top) / cell).toInt()
      if (file !in 0..7 || screenRank !in 0..7) return true
      val rank = 7 - screenRank
      val square = rank * 8 + file
      val current = selected

      if (current == null) {
        val piece = squares[square]
        if (piece != '.' && piece.isUpperCase() == whiteToMove) {
          selected = square
          invalidate()
        }
      } else if (current == square) {
        selected = null
        invalidate()
      } else {
        selected = null
        invalidate()
        onMoveAttempt?.invoke(current, square)
      }
      performClick()
      return true
    }

    override fun performClick(): Boolean {
      super.performClick()
      return true
    }
  }
}
