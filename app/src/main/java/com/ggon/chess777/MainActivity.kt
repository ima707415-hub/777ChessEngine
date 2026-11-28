package com.ggon.chess777

import android.app.Activity
import android.animation.ValueAnimator
import android.media.AudioManager
import android.media.ToneGenerator
import android.app.AlertDialog
import android.os.Bundle
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.Typeface
import android.view.MotionEvent
import android.view.View
import android.widget.Button
import android.widget.CheckBox
import android.widget.SeekBar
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
  private var soundEnabled = true
  private var animationEnabled = true
  private var animationSpeed = 220
  private var toneGenerator: ToneGenerator? = null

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

    soundEnabled = preferences.getBoolean("sound", true)
    animationEnabled = preferences.getBoolean("animation", true)
    animationSpeed = preferences.getInt("animation_speed", 220)
    toneGenerator = try { ToneGenerator(AudioManager.STREAM_MUSIC, 55) } catch (_: RuntimeException) { null }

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
    boardView.animationsEnabled = animationEnabled
    boardView.animationDuration = animationSpeed.toLong()
    root.addView(boardView)

    val actions = LinearLayout(this).apply { orientation = LinearLayout.HORIZONTAL }
    actions.addView(Button(this).apply {
      text = "Новая партия"
      layoutParams = LinearLayout.LayoutParams(0, dp(52), 1f)
      setOnClickListener {
        nativeNewGame()
        boardView.clearSelection()
        refreshPosition()
        status.text = "Новая партия. Ваш ход — белые."
      }
    })
    actions.addView(Button(this).apply {
      text = "Настройки"
      layoutParams = LinearLayout.LayoutParams(0, dp(52), 1f)
      setOnClickListener { showSettings() }
    })
    root.addView(actions)

    setContentView(root)
    refreshPosition()
  }

  private fun playHumanMove(from: Int, to: Int) {
    val fen = nativeGetFen()
    val captured = boardView.pieceAt(to) != '.'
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

    boardView.updateFen(nativeGetFen(), move)
    playSound(captured)
    status.text = "Ваш ход: ${move.uppercase()}. Движок думает…"
    boardView.isEnabled = false

    Thread {
      var reply = "0000"
      var failure: String? = null
      try { reply = nativeBestMove(4) } catch (error: RuntimeException) { failure = error.message ?: "ошибка" }
      runOnUiThread {
        if (failure != null) {
          status.text = "Ваш ход принят, но движок не смог ответить: $failure"
        } else if (reply == "0000") {
          refreshPosition()
          status.text = "Партия завершена. Нет доступных ходов."
        } else {
          val target = (reply[3] - '1') * 8 + (reply[2] - 'a')
          val engineCapture = boardView.pieceAt(target) != '.'
          boardView.updateFen(nativeGetFen(), reply)
          playSound(engineCapture)
          status.text = "Движок ответил: ${reply.uppercase()}. Ваш ход."
        }
        boardView.isEnabled = true
      }
    }.start()
  }

  private fun playSound(capture: Boolean) {
    if (!soundEnabled) return
    try {
      toneGenerator?.startTone(if (capture) ToneGenerator.TONE_PROP_ACK else ToneGenerator.TONE_PROP_BEEP, if (capture) 110 else 65)
    } catch (_: RuntimeException) { }
  }

  private fun showSettings() {
    val content = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL; setPadding(dp(22), dp(8), dp(22), dp(4)) }
    val soundCheck = CheckBox(this).apply { text = "Звуки ходов"; isChecked = soundEnabled }
    val animationCheck = CheckBox(this).apply { text = "Анимация перемещения фигур"; isChecked = animationEnabled }
    val speedLabel = TextView(this).apply { text = "Скорость анимации"; textSize = 15f; setPadding(0, dp(12), 0, 0) }
    val speedBar = SeekBar(this).apply { max = 400; progress = (animationSpeed - 100).coerceIn(0, 400) }
    content.addView(soundCheck); content.addView(animationCheck); content.addView(speedLabel); content.addView(speedBar)
    AlertDialog.Builder(this).setTitle("Настройки").setView(content).setNegativeButton("Отмена", null)
      .setPositiveButton("Сохранить") { _, _ ->
        soundEnabled = soundCheck.isChecked
        animationEnabled = animationCheck.isChecked
        animationSpeed = speedBar.progress + 100
        preferences.edit().putBoolean("sound", soundEnabled).putBoolean("animation", animationEnabled).putInt("animation_speed", animationSpeed).apply()
        boardView.animationsEnabled = animationEnabled
        boardView.animationDuration = animationSpeed.toLong()
      }.show()
  }

  override fun onDestroy() { toneGenerator?.release(); toneGenerator = null; super.onDestroy() }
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
    private var movingPiece: Char = '.'
    private var movingFrom = -1
    private var movingTo = -1
    private var animationProgress = 0f
    private var moveAnimator: ValueAnimator? = null
    var animationsEnabled = true
    var animationDuration = 220L
    var onMoveAttempt: ((Int, Int) -> Unit)? = null

    fun pieceAt(square: Int): Char = squares.getOrElse(square) { '.' }

    private fun uciSquare(uci: String, offset: Int): Int {
      if (uci.length < offset + 2) return -1
      val file = uci[offset] - 'a'
      val rank = uci[offset + 1] - '1'
      return if (file in 0..7 && rank in 0..7) rank * 8 + file else -1
    }

    fun updateFen(fen: String, move: String? = null) {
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
      val previous = squares.copyOf()
      moveAnimator?.cancel()
      movingPiece = '.'
      squares = next
      whiteToMove = fields.getOrNull(1) != "b"
      selected = null
      val from = move?.let { uciSquare(it, 0) } ?: -1
      val to = move?.let { uciSquare(it, 2) } ?: -1
      if (animationsEnabled && from in 0..63 && to in 0..63 && previous[from] != '.') {
        movingFrom = from
        movingTo = to
        movingPiece = squares[to]
        squares[to] = '.'
        animationProgress = 0f
        moveAnimator = ValueAnimator.ofFloat(0f, 1f).apply {
          duration = animationDuration
          addUpdateListener { animationProgress = it.animatedValue as Float; invalidate() }
          addListener(object : android.animation.AnimatorListenerAdapter() {
            override fun onAnimationEnd(animation: android.animation.Animator) {
              if (movingPiece != '.' && movingTo in 0..63) squares[movingTo] = movingPiece
              movingPiece = '.'
              invalidate()
            }
          })
          start()
        }
      }
      invalidate()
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
          if (piece != '.') {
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
      if (movingPiece != '.' && movingFrom >= 0 && movingTo >= 0) {
        val fromFile = movingFrom % 8
        val fromRank = movingFrom / 8
        val toFile = movingTo % 8
        val toRank = movingTo / 8
        val centerX = left + (fromFile + (toFile - fromFile) * animationProgress + 0.5f) * cell
        val centerY = top + (7f - (fromRank + (toRank - fromRank) * animationProgress) + 0.5f) * cell
        drawPiece(canvas, movingPiece, centerX, centerY, cell)
      }
    }

    private fun drawPiece(canvas: Canvas, piece: Char, centerX: Float, centerY: Float, cell: Float) {
      val symbol = when (piece) {
        'K' -> "♔"; 'Q' -> "♕"; 'R' -> "♖"; 'B' -> "♗"; 'N' -> "♘"; 'P' -> "♙"
        'k' -> "♚"; 'q' -> "♛"; 'r' -> "♜"; 'b' -> "♝"; 'n' -> "♞"; 'p' -> "♟"
        else -> return
      }
      piecePaint.textSize = cell * 0.76f
      piecePaint.style = Paint.Style.STROKE
      piecePaint.strokeWidth = cell * 0.025f
      piecePaint.color = if (piece.isUpperCase()) Color.rgb(55, 48, 40) else Color.WHITE
      val baseline = centerY - (piecePaint.fontMetrics.ascent + piecePaint.fontMetrics.descent) / 2f
      canvas.drawText(symbol, centerX, baseline, piecePaint)
      piecePaint.style = Paint.Style.FILL
      piecePaint.color = if (piece.isUpperCase()) Color.WHITE else Color.rgb(35, 35, 35)
      canvas.drawText(symbol, centerX, baseline, piecePaint)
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
