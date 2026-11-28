package com.ggon.chessbattle

import android.app.Activity
import android.app.AlertDialog
import android.os.Bundle
import android.graphics.Color
import android.graphics.Typeface
import android.graphics.Canvas
import android.graphics.Paint
import android.view.View
import android.view.Gravity
import android.widget.Button
import android.widget.Spinner
import android.widget.ArrayAdapter
import android.widget.AdapterView
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.TextView
import java.io.BufferedReader
import java.io.BufferedWriter
import java.io.File
import java.io.InputStreamReader
import java.io.OutputStreamWriter
import java.util.concurrent.LinkedBlockingQueue
import java.util.concurrent.TimeUnit
import java.util.concurrent.atomic.AtomicBoolean

class MainActivity : Activity() {
  private val opponentNames = listOf("Stockfish 19", "GNU Chess 6.3.0", "Fruit 2.1", "Arasan 26.1")
  private val engineIds = mapOf("Stockfish 19" to "stockfish", "GNU Chess 6.3.0" to "gnuchess", "Fruit 2.1" to "fruit", "Arasan 26.1" to "arasan")
  private val engineBinaries = mapOf("Stockfish 19" to "libstockfish.so", "GNU Chess 6.3.0" to "libgnuchess.so", "Fruit 2.1" to "libfruit.so", "Arasan 26.1" to "libarasan.so")
  private lateinit var status: TextView
  private lateinit var scoreView: TextView
  private lateinit var logView: TextView
  private lateinit var boardView: ChessBoardView
  private lateinit var startButton: Button
  private lateinit var stopButton: Button
  private lateinit var opponentSpinner: Spinner
  private var selectedOpponent = "Stockfish 19"
  private val stopRequested = AtomicBoolean(false)
  private var matchThread: Thread? = null
  private val prefs by lazy { getSharedPreferences("battle_stats", MODE_PRIVATE) }

  private var wins777 = 0
  private val opponentWins = mutableMapOf<String, Int>()
  private var draws = 0

  override fun onCreate(savedInstanceState: Bundle?) {
    super.onCreate(savedInstanceState)
    wins777 = prefs.getInt("wins_777", 0)
    for (name in opponentNames) opponentWins[name] = prefs.getInt("wins_${'    draws = prefs.getInt("draws", 0)
    buildUi()
    showScore()
  }

  private fun buildUi() {
    val root = LinearLayout(this).apply {
      orientation = LinearLayout.VERTICAL
      setPadding(dp(16), dp(20), dp(16), dp(14))
      setBackgroundColor(Color.rgb(245, 242, 234))
    }
    root.addView(TextView(this).apply {
      text = "777 Chess Battle"
      textSize = 26f
      typeface = Typeface.DEFAULT_BOLD
      setTextColor(Color.rgb(35, 38, 42))
    })
    root.addView(TextView(this).apply {
      text = "Выбери соперника для 777ChessEngine. Сыграем две партии, меняя цвета."
      textSize = 15f
      setTextColor(Color.rgb(65, 68, 72))
      setPadding(0, dp(7), 0, dp(12))
    })

    scoreView = TextView(this).apply {
      textSize = 16f
      typeface = Typeface.DEFAULT_BOLD
      setTextColor(Color.rgb(35, 38, 42))
      setPadding(dp(10), dp(10), dp(10), dp(10))
      setBackgroundColor(Color.rgb(232, 225, 211))
    }
    root.addView(scoreView)

    root.addView(TextView(this).apply { text = "СОПЕРНИК"; textSize = 13f; typeface = Typeface.DEFAULT_BOLD; setTextColor(Color.rgb(65, 68, 72)) })
    opponentSpinner = Spinner(this)
    opponentSpinner.adapter = ArrayAdapter(this, android.R.layout.simple_spinner_dropdown_item, opponentNames)
    opponentSpinner.onItemSelectedListener = object : AdapterView.OnItemSelectedListener {
      override fun onItemSelected(parent: AdapterView<*>?, view: View?, position: Int, id: Long) { selectedOpponent = opponentNames[position]; showScore() }
      override fun onNothingSelected(parent: AdapterView<*>?) {}
    }
    root.addView(opponentSpinner)

    boardView = ChessBoardView(this)
    boardView.setPosition(ChessPosition().snapshot(), null)
    root.addView(boardView, LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, dp(340)))

    status = TextView(this).apply {
      text = "Готов к матчу. Будут сыграны две партии — по одной каждым цветом."
      textSize = 14f
      setTextColor(Color.rgb(45, 48, 52))
      setPadding(0, dp(12), 0, dp(10))
    }
    root.addView(status)

    val buttons = LinearLayout(this).apply { orientation = LinearLayout.HORIZONTAL }
    startButton = Button(this).apply {
      text = "Начать матч"
      layoutParams = LinearLayout.LayoutParams(0, dp(52), 1f)
      setOnClickListener { startMatch() }
    }
    stopButton = Button(this).apply {
      text = "Остановить"
      isEnabled = false
      layoutParams = LinearLayout.LayoutParams(0, dp(52), 1f)
      setOnClickListener { stopMatch() }
    }
    buttons.addView(startButton)
    buttons.addView(stopButton)
    root.addView(buttons)

    root.addView(TextView(this).apply {
      text = "ХОД ПАРТИЙ"
      textSize = 13f
      typeface = Typeface.DEFAULT_BOLD
      setTextColor(Color.rgb(75, 75, 75))
      setPadding(0, dp(12), 0, dp(6))
    })

    val scroll = ScrollView(this).apply {
      isFillViewport = true
      setBackgroundColor(Color.WHITE)
    }
    logView = TextView(this).apply {
      text = "Здесь появятся ходы и результаты."
      textSize = 14f
      typeface = Typeface.MONOSPACE
      setTextColor(Color.rgb(35, 38, 42))
      setPadding(dp(10), dp(10), dp(10), dp(10))
      gravity = Gravity.TOP
    }
    scroll.addView(logView)
    root.addView(scroll, LinearLayout.LayoutParams(
      LinearLayout.LayoutParams.MATCH_PARENT, 0, 1f
    ))

    root.addView(Button(this).apply {
      text = "Лицензия и сведения"
      setOnClickListener { showLicenses() }
    })
    setContentView(root)
  }

  private fun startMatch() {
    if (matchThread?.isAlive == true) return
    stopRequested.set(false)
    selectedOpponent = opponentSpinner.selectedItem?.toString() ?: "Stockfish 19"
    opponentSpinner.isEnabled = false
    startButton.isEnabled = false
    stopButton.isEnabled = true
    logView.text = ""
    status.text = "Запускаю оба шахматных движка…"
    matchThread = Thread { runMatch() }.apply {
      name = "777-chess-battle"
      start()
    }
  }

  private fun stopMatch() {
    stopRequested.set(true)
    status.text = "Останавливаю матч…"
    stopButton.isEnabled = false
  }

  private fun runMatch() {
    var series777 = 0
    var seriesOpponent = 0
    val opponentName = selectedOpponent
    val opponentBinary = engineBinaries[opponentName] ?: "libstockfish.so"
    var seriesDraws = 0
    var completed = 0
    var errorMessage: String? = null

    try {
      for (gameIndex in 0 until 2) {
        if (stopRequested.get()) break
        val whiteIs777 = gameIndex == 0
        val whiteName = if (whiteIs777) "777ChessEngine" else opponentName
        val blackName = if (whiteIs777) opponentName else "777ChessEngine"
        appendLog("\nПАРТИЯ ${gameIndex + 1}/2 — белые: $whiteName; чёрные: $blackName\n")

        val engine777 = UciEngine(this, "lib777engine.so", stopRequested)
        val opponent = UciEngine(this, opponentBinary, stopRequested)
        try {
          engine777.start()
          opponent.start()
          engine777.newGame()
          opponent.newGame()

          val moves = mutableListOf<String>()
          val position = ChessPosition()
          updateBoard(position.snapshot(), null)
          var resultText = "Партия остановлена"
          var result777 = 0

          for (ply in 0 until 200) {
            if (stopRequested.get()) break
            val whiteToMove = position.whiteToMove
            val is777Turn = if (whiteToMove) whiteIs777 else !whiteIs777
            val active = if (is777Turn) engine777 else opponent
            val move = active.bestMove(moves, 5)

            if (move == "0000" || move == "(none)" || move.length < 4) {
              if (position.isInCheck(whiteToMove)) {
                val winnerIs777 = !is777Turn
                result777 = if (winnerIs777) 1 else -1
                resultText = if (winnerIs777) "Мат! Победа 777ChessEngine" else "Мат! Победа ${'
              } else {
                resultText = "Пат — ничья"
              }
              break
            }

            position.applyMove(move)
            moves.add(move)
            updateBoard(position.snapshot(), move)
            if (position.halfmoveClock >= 100 || position.repetitionCount() >= 3) {
              resultText = if (position.halfmoveClock >= 100) "Правило 50 ходов — ничья" else "Троекратное повторение — ничья"
              break
            }
            if (ply == 199) resultText = "Достигнут лимит ходов — ничья"

            val moveNumber = (ply / 2) + 1
            val prefix = if (ply % 2 == 0) "$moveNumber. " else ""
            appendLog(prefix + move + if (ply % 2 == 1) "\n" else " ")
            updateStatus("Партия ${gameIndex + 1}/2 · ход $moveNumber · глубина 5")
          }

          if (stopRequested.get()) break
          completed++
          when {
            result777 > 0 -> { series777++; wins777++ }
            result777 < 0 -> { seriesOpponent++; opponentWins[opponentName] = (opponentWins[opponentName] ?: 0) + 1 }
            else -> { seriesDraws++; draws++ }
          }
          prefs.edit()
            .putInt("wins_777", wins777)
            .putInt("wins_${'
            .putInt("draws", draws)
            .apply()
          appendLog("\n$resultText\n")
          appendLog("Итог партии: 777ChessEngine ${if (result777 > 0) "1" else if (result777 < 0) "0" else "½"} : ${if (result777 < 0) "1" else if (result777 > 0) "0" else "½"} Stockfish\n")
        } finally {
          engine777.close()
          opponent.close()
        }
      }
    } catch (error: Exception) {
      if (!stopRequested.get()) errorMessage = error.message ?: error.javaClass.simpleName
    }

    runOnUiThread {
      startButton.isEnabled = true
      opponentSpinner.isEnabled = true
      stopButton.isEnabled = false
      status.text = when {
        errorMessage != null -> "Ошибка запуска или работы движка: $errorMessage"
        stopRequested.get() -> "Матч остановлен. Завершено партий: $completed."
        else -> "Матч завершён: 777ChessEngine $series777 — $seriesDraws — $seriesOpponent ${'"
      }
      showScore()
    }
  }

  private fun appendLog(line: String) {
    runOnUiThread {
      logView.append(line)
    }
  }

  private fun updateStatus(message: String) {
    runOnUiThread { status.text = message }
  }

  private fun updateBoard(position: CharArray, lastMove: String?) {
    runOnUiThread { boardView.setPosition(position, lastMove) }
  }

  private fun showScore() {
    if (!::scoreView.isInitialized) return
    val otherWins = opponentWins[selectedOpponent] ?: 0
    scoreView.text = "Общий счёт против $selectedOpponent\n777ChessEngine: $wins777 побед · ничьих: $draws · $selectedOpponent: $otherWins побед"
  }

  private fun showLicenses() {
    val license = try {
      assets.open("third_party/stockfish/Copying.txt").bufferedReader().use { it.readText() }
    } catch (_: Exception) {
      "Полный текст GPL-3.0 приложен к исходному архиву сборки."
    }
    AlertDialog.Builder(this)
      .setTitle("Stockfish 19 — GPL-3.0")
      .setMessage("Stockfish — отдельный UCI-движок проекта official-stockfish/Stockfish.\n\n" +
        "Соответствующий исходный код и нейросетевая сеть включены в отдельный архив исходников GitHub Actions.\n\n" +
        license.take(7000))
      .setPositiveButton("Закрыть", null)
      .show()
  }

  override fun onDestroy() {
    stopRequested.set(true)
    super.onDestroy()
  }

  private fun dp(value: Int): Int =
    (value * resources.displayMetrics.density + 0.5f).toInt()
}

private class UciEngine(
  private val activity: Activity,
  private val binaryName: String,
  private val stopRequested: AtomicBoolean
) {
  private var process: Process? = null
  private var writer: BufferedWriter? = null
  private val lines = LinkedBlockingQueue<String>()
  @Volatile private var readerThread: Thread? = null

  fun start() {
    checkRunning()
    val executable = File(activity.applicationInfo.nativeLibraryDir, binaryName)
    if (!executable.exists()) throw IllegalStateException("Не найден файл движка: $binaryName")
    if (!executable.canExecute()) throw IllegalStateException("Android не разрешил запуск $binaryName")
    process = ProcessBuilder(executable.absolutePath)
      .directory(activity.filesDir)
      .redirectErrorStream(true)
      .start()
    writer = BufferedWriter(OutputStreamWriter(process!!.outputStream))
    readerThread = Thread {
      try {
        BufferedReader(InputStreamReader(process!!.inputStream)).use { reader ->
          while (true) {
            val line = reader.readLine() ?: break
            lines.offer(line)
          }
        }
      } catch (_: Exception) { }
    }.apply {
      name = "uci-reader-$binaryName"
      isDaemon = true
      start()
    }
    send("uci")
    awaitLine("uciok", 30)
    send("isready")
    awaitLine("readyok", 30)
  }

  fun newGame() {
    send("ucinewgame")
    send("isready")
    awaitLine("readyok", 30)
  }

  fun bestMove(moves: List<String>, depth: Int): String {
    checkRunning()
    val position = if (moves.isEmpty()) "position startpos" else "position startpos moves ${moves.joinToString(" ")}"
    send(position)
    send("go depth $depth")
    val deadline = System.nanoTime() + TimeUnit.SECONDS.toNanos(90)
    while (System.nanoTime() < deadline) {
      checkRunning()
      val line = lines.poll(150, TimeUnit.MILLISECONDS) ?: continue
      if (line.startsWith("bestmove ")) return line.substringAfter("bestmove ").trim().substringBefore(' ')
    }
    throw IllegalStateException("$binaryName не ответил за 90 секунд")
  }

  private fun awaitLine(prefix: String, timeoutSeconds: Long) {
    val deadline = System.nanoTime() + TimeUnit.SECONDS.toNanos(timeoutSeconds)
    while (System.nanoTime() < deadline) {
      checkRunning()
      val line = lines.poll(150, TimeUnit.MILLISECONDS) ?: continue
      if (line.startsWith(prefix)) return
    }
    throw IllegalStateException("Тайм-аут ожидания $prefix от $binaryName")
  }

  private fun send(command: String) {
    checkRunning()
    writer?.apply {
      write(command)
      newLine()
      flush()
    } ?: throw IllegalStateException("Канал UCI не открыт: $binaryName")
  }

  private fun checkRunning() {
    if (stopRequested.get()) throw InterruptedException("Матч остановлен")
    if (process != null && process?.isAlive == false) {
      throw IllegalStateException("$binaryName неожиданно завершился")
    }
  }

  fun close() {
    try { writer?.write("quit\n"); writer?.flush() } catch (_: Exception) { }
    try { process?.destroy() } catch (_: Exception) { }
    try {
      if (process?.isAlive == true) process?.destroyForcibly()
    } catch (_: Exception) { }
    try { writer?.close() } catch (_: Exception) { }
    process = null
    writer = null
  }
}

private class ChessPosition {
  private val board = CharArray(64) { '.' }
  var whiteToMove = true
    private set
  var halfmoveClock = 0
    private set
  private var castling = "KQkq"
  private var enPassant = -1
  private val repetitions = mutableMapOf<String, Int>()

  init {
    val back = "RNBQKBNR"
    for (file in 0..7) {
      board[file] = back[file]
      board[8 + file] = 'P'
      board[48 + file] = 'p'
      board[56 + file] = back[file].lowercaseChar()
    }
    recordPosition()
  }

  fun applyMove(uci: String) {
    val from = square(uci.substring(0, 2))
    val to = square(uci.substring(2, 4))
    val piece = board[from]
    var captured = board[to]
    val fromFile = from % 8
    val toFile = to % 8
    val isWhite = piece.isUpperCase()

    if (piece.uppercaseChar() == 'P' && to == enPassant && captured == '.') {
      val captureSquare = to + if (isWhite) -8 else 8
      captured = board[captureSquare]
      board[captureSquare] = '.'
    }
    if (piece.uppercaseChar() == 'K' && kotlin.math.abs(toFile - fromFile) == 2) {
      if (toFile == 6) {
        board[from + 1] = board[from + 3]
        board[from + 3] = '.'
      } else {
        board[from - 1] = board[from - 4]
        board[from - 4] = '.'
      }
    }

    board[to] = if (uci.length >= 5 && uci[4].isLetter()) {
      if (isWhite) uci[4].uppercaseChar() else uci[4].lowercaseChar()
    } else piece
    board[from] = '.'

    fun removeRight(right: Char) { castling = castling.replace(right.toString(), "") }
    when (piece) {
      'K' -> { removeRight('K'); removeRight('Q') }
      'k' -> { removeRight('k'); removeRight('q') }
    }
    when (from) {
      0 -> removeRight('Q')
      7 -> removeRight('K')
      56 -> removeRight('q')
      63 -> removeRight('k')
    }
    when (to) {
      0 -> removeRight('Q')
      7 -> removeRight('K')
      56 -> removeRight('q')
      63 -> removeRight('k')
    }

    enPassant = if (piece.uppercaseChar() == 'P' && kotlin.math.abs(to - from) == 16) (from + to) / 2 else -1
    halfmoveClock = if (piece.uppercaseChar() == 'P' || captured != '.') 0 else halfmoveClock + 1
    whiteToMove = !whiteToMove
    recordPosition()
  }

  fun snapshot(): CharArray = board.copyOf()

  fun repetitionCount(): Int = repetitions[positionKey()] ?: 0

  fun isInCheck(white: Boolean): Boolean {
    val king = board.indexOf(if (white) 'K' else 'k')
    return king < 0 || isAttacked(king, !white)
  }

  private fun isAttacked(target: Int, byWhite: Boolean): Boolean {
    val file = target % 8
    val rank = target / 8
    val pawnRank = rank + if (byWhite) -1 else 1
    for (df in intArrayOf(-1, 1)) {
      val f = file + df
      if (f in 0..7 && pawnRank in 0..7 && board[pawnRank * 8 + f] == if (byWhite) 'P' else 'p') return true
    }
    val knightOffsets = arrayOf(
      intArrayOf(1, 2), intArrayOf(2, 1), intArrayOf(2, -1), intArrayOf(1, -2),
      intArrayOf(-1, -2), intArrayOf(-2, -1), intArrayOf(-2, 1), intArrayOf(-1, 2)
    )
    for (d in knightOffsets) {
      val f = file + d[0]
      val r = rank + d[1]
      if (f in 0..7 && r in 0..7 && board[r * 8 + f] == if (byWhite) 'N' else 'n') return true
    }
    val directions = arrayOf(
      intArrayOf(1, 0), intArrayOf(-1, 0), intArrayOf(0, 1), intArrayOf(0, -1),
      intArrayOf(1, 1), intArrayOf(1, -1), intArrayOf(-1, 1), intArrayOf(-1, -1)
    )
    for (i in directions.indices) {
      val d = directions[i]
      var f = file + d[0]
      var r = rank + d[1]
      var distance = 1
      while (f in 0..7 && r in 0..7) {
        val p = board[r * 8 + f]
        if (p != '.') {
          if (p.isUpperCase() == byWhite) {
            val kind = p.uppercaseChar()
            if (kind == 'Q' || (i < 4 && kind == 'R') || (i >= 4 && kind == 'B') ||
              (distance == 1 && kind == 'K')) return true
          }
          break
        }
        f += d[0]
        r += d[1]
        distance++
      }
    }
    return false
  }

  private fun recordPosition() {
    val key = positionKey()
    repetitions[key] = (repetitions[key] ?: 0) + 1
  }

  private fun positionKey(): String =
    board.concatToString() + (if (whiteToMove) " w " else " b ") +
      castling + " " + enPassant

  private fun square(text: String): Int =
    (text[1] - '1') * 8 + (text[0] - 'a')
}


private class ChessBoardView(context: android.content.Context) : View(context) {
  private val squarePaint = Paint(Paint.ANTI_ALIAS_FLAG)
  private val piecePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
    textAlign = Paint.Align.CENTER
    typeface = Typeface.create("serif", Typeface.NORMAL)
  }
  private val borderPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
    color = Color.rgb(65, 53, 42)
    style = Paint.Style.STROKE
    strokeWidth = 3f
  }
  private var position = CharArray(64) { '.' }
  private var lastFrom = -1
  private var lastTo = -1

  fun setPosition(board: CharArray, move: String?) {
    position = board.copyOf()
    lastFrom = if (move != null && move.length >= 4) square(move.substring(0, 2)) else -1
    lastTo = if (move != null && move.length >= 4) square(move.substring(2, 4)) else -1
    contentDescription = "Шахматная доска. Последний ход: ${move ?: "нет"}"
    invalidate()
  }

  override fun onDraw(canvas: Canvas) {
    super.onDraw(canvas)
    val size = minOf(width.toFloat(), height.toFloat())
    val left = (width - size) / 2f
    val top = (height - size) / 2f
    val cell = size / 8f
    val light = Color.rgb(238, 216, 181)
    val dark = Color.rgb(151, 105, 72)
    val highlight = Color.rgb(235, 205, 85)

    for (row in 0..7) {
      for (col in 0..7) {
        val index = (7 - row) * 8 + col
        val x = left + col * cell
        val y = top + row * cell
        squarePaint.color = if ((row + col) % 2 == 0) light else dark
        canvas.drawRect(x, y, x + cell, y + cell, squarePaint)

        if (index == lastFrom || index == lastTo) {
          squarePaint.color = Color.argb(105, Color.red(highlight), Color.green(highlight), Color.blue(highlight))
          canvas.drawRect(x, y, x + cell, y + cell, squarePaint)
        }

        val piece = position[index]
        if (piece != '.') {
          val glyph = when (piece) {
            'K' -> "♔"; 'Q' -> "♕"; 'R' -> "♖"; 'B' -> "♗"; 'N' -> "♘"; 'P' -> "♙"
            'k' -> "♚"; 'q' -> "♛"; 'r' -> "♜"; 'b' -> "♝"; 'n' -> "♞"; 'p' -> "♟"
            else -> ""
          }
          piecePaint.textSize = cell * 0.78f
          piecePaint.color = if (piece.isUpperCase()) Color.rgb(55, 48, 40) else Color.rgb(238, 236, 228)
          piecePaint.style = Paint.Style.STROKE
          piecePaint.strokeWidth = if (piece.isUpperCase()) 1.8f else 0.8f
          val metrics = piecePaint.fontMetrics
          val baseline = y + cell / 2f - (metrics.ascent + metrics.descent) / 2f
          canvas.drawText(glyph, x + cell / 2f, baseline, piecePaint)
          piecePaint.style = Paint.Style.FILL
          piecePaint.color = if (piece.isUpperCase()) Color.rgb(250, 248, 239) else Color.rgb(25, 24, 22)
          canvas.drawText(glyph, x + cell / 2f, baseline, piecePaint)
        }
      }
    }
    canvas.drawRect(left, top, left + size, top + size, borderPaint)
  }

  private fun square(text: String): Int = (text[1] - '1') * 8 + (text[0] - 'a')
}
}{engineIds[name]}", 0)
    draws = prefs.getInt("draws", 0)
    buildUi()
    showScore()
  }

  private fun buildUi() {
    val root = LinearLayout(this).apply {
      orientation = LinearLayout.VERTICAL
      setPadding(dp(16), dp(20), dp(16), dp(14))
      setBackgroundColor(Color.rgb(245, 242, 234))
    }
    root.addView(TextView(this).apply {
      text = "777 Chess Battle"
      textSize = 26f
      typeface = Typeface.DEFAULT_BOLD
      setTextColor(Color.rgb(35, 38, 42))
    })
    root.addView(TextView(this).apply {
      text = "Автоматический матч: 777ChessEngine против Stockfish 19"
      textSize = 15f
      setTextColor(Color.rgb(65, 68, 72))
      setPadding(0, dp(7), 0, dp(12))
    })

    scoreView = TextView(this).apply {
      textSize = 16f
      typeface = Typeface.DEFAULT_BOLD
      setTextColor(Color.rgb(35, 38, 42))
      setPadding(dp(10), dp(10), dp(10), dp(10))
      setBackgroundColor(Color.rgb(232, 225, 211))
    }
    root.addView(scoreView)

    boardView = ChessBoardView(this)
    boardView.setPosition(ChessPosition().snapshot(), null)
    root.addView(boardView, LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, dp(340)))

    status = TextView(this).apply {
      text = "Готов к матчу. Будут сыграны две партии — по одной каждым цветом."
      textSize = 14f
      setTextColor(Color.rgb(45, 48, 52))
      setPadding(0, dp(12), 0, dp(10))
    }
    root.addView(status)

    val buttons = LinearLayout(this).apply { orientation = LinearLayout.HORIZONTAL }
    startButton = Button(this).apply {
      text = "Начать матч"
      layoutParams = LinearLayout.LayoutParams(0, dp(52), 1f)
      setOnClickListener { startMatch() }
    }
    stopButton = Button(this).apply {
      text = "Остановить"
      isEnabled = false
      layoutParams = LinearLayout.LayoutParams(0, dp(52), 1f)
      setOnClickListener { stopMatch() }
    }
    buttons.addView(startButton)
    buttons.addView(stopButton)
    root.addView(buttons)

    root.addView(TextView(this).apply {
      text = "ХОД ПАРТИЙ"
      textSize = 13f
      typeface = Typeface.DEFAULT_BOLD
      setTextColor(Color.rgb(75, 75, 75))
      setPadding(0, dp(12), 0, dp(6))
    })

    val scroll = ScrollView(this).apply {
      isFillViewport = true
      setBackgroundColor(Color.WHITE)
    }
    logView = TextView(this).apply {
      text = "Здесь появятся ходы и результаты."
      textSize = 14f
      typeface = Typeface.MONOSPACE
      setTextColor(Color.rgb(35, 38, 42))
      setPadding(dp(10), dp(10), dp(10), dp(10))
      gravity = Gravity.TOP
    }
    scroll.addView(logView)
    root.addView(scroll, LinearLayout.LayoutParams(
      LinearLayout.LayoutParams.MATCH_PARENT, 0, 1f
    ))

    root.addView(Button(this).apply {
      text = "Лицензия и сведения"
      setOnClickListener { showLicenses() }
    })
    setContentView(root)
  }

  private fun startMatch() {
    if (matchThread?.isAlive == true) return
    stopRequested.set(false)
    startButton.isEnabled = false
    stopButton.isEnabled = true
    logView.text = ""
    status.text = "Запускаю оба шахматных движка…"
    matchThread = Thread { runMatch() }.apply {
      name = "777-chess-battle"
      start()
    }
  }

  private fun stopMatch() {
    stopRequested.set(true)
    status.text = "Останавливаю матч…"
    stopButton.isEnabled = false
  }

  private fun runMatch() {
    var series777 = 0
    var seriesStockfish = 0
    var seriesDraws = 0
    var completed = 0
    var errorMessage: String? = null

    try {
      for (gameIndex in 0 until 2) {
        if (stopRequested.get()) break
        val whiteIs777 = gameIndex == 0
        val whiteName = if (whiteIs777) "777ChessEngine" else "Stockfish 19"
        val blackName = if (whiteIs777) "Stockfish 19" else "777ChessEngine"
        appendLog("\nПАРТИЯ ${gameIndex + 1}/2 — белые: $whiteName; чёрные: $blackName\n")

        val engine777 = UciEngine(this, "lib777engine.so", stopRequested)
        val stockfish = UciEngine(this, "libstockfish.so", stopRequested)
        try {
          engine777.start()
          stockfish.start()
          engine777.newGame()
          stockfish.newGame()

          val moves = mutableListOf<String>()
          val position = ChessPosition()
          updateBoard(position.snapshot(), null)
          var resultText = "Партия остановлена"
          var result777 = 0

          for (ply in 0 until 200) {
            if (stopRequested.get()) break
            val whiteToMove = position.whiteToMove
            val is777Turn = if (whiteToMove) whiteIs777 else !whiteIs777
            val active = if (is777Turn) engine777 else stockfish
            val move = active.bestMove(moves, 5)

            if (move == "0000" || move == "(none)" || move.length < 4) {
              if (position.isInCheck(whiteToMove)) {
                val winnerIs777 = !is777Turn
                result777 = if (winnerIs777) 1 else -1
                resultText = if (winnerIs777) "Мат! Победа 777ChessEngine" else "Мат! Победа Stockfish 19"
              } else {
                resultText = "Пат — ничья"
              }
              break
            }

            position.applyMove(move)
            moves.add(move)
            updateBoard(position.snapshot(), move)
            if (position.halfmoveClock >= 100 || position.repetitionCount() >= 3) {
              resultText = if (position.halfmoveClock >= 100) "Правило 50 ходов — ничья" else "Троекратное повторение — ничья"
              break
            }
            if (ply == 199) resultText = "Достигнут лимит ходов — ничья"

            val moveNumber = (ply / 2) + 1
            val prefix = if (ply % 2 == 0) "$moveNumber. " else ""
            appendLog(prefix + move + if (ply % 2 == 1) "\n" else " ")
            updateStatus("Партия ${gameIndex + 1}/2 · ход $moveNumber · глубина 5")
          }

          if (stopRequested.get()) break
          completed++
          when {
            result777 > 0 -> { series777++; wins777++ }
            result777 < 0 -> { seriesStockfish++; winsStockfish++ }
            else -> { seriesDraws++; draws++ }
          }
          prefs.edit()
            .putInt("wins_777", wins777)
            .putInt("wins_stockfish", winsStockfish)
            .putInt("draws", draws)
            .apply()
          appendLog("\n$resultText\n")
          appendLog("Итог партии: 777ChessEngine ${if (result777 > 0) "1" else if (result777 < 0) "0" else "½"} : ${if (result777 < 0) "1" else if (result777 > 0) "0" else "½"} Stockfish\n")
        } finally {
          engine777.close()
          stockfish.close()
        }
      }
    } catch (error: Exception) {
      if (!stopRequested.get()) errorMessage = error.message ?: error.javaClass.simpleName
    }

    runOnUiThread {
      startButton.isEnabled = true
      stopButton.isEnabled = false
      status.text = when {
        errorMessage != null -> "Ошибка запуска или работы движка: $errorMessage"
        stopRequested.get() -> "Матч остановлен. Завершено партий: $completed."
        else -> "Матч завершён: 777ChessEngine $series777 — $seriesDraws — $seriesStockfish Stockfish."
      }
      showScore()
    }
  }

  private fun appendLog(line: String) {
    runOnUiThread {
      logView.append(line)
    }
  }

  private fun updateStatus(message: String) {
    runOnUiThread { status.text = message }
  }

  private fun updateBoard(position: CharArray, lastMove: String?) {
    runOnUiThread { boardView.setPosition(position, lastMove) }
  }

  private fun showScore() {
    if (!::scoreView.isInitialized) return
    scoreView.text = "Общий счёт\n777ChessEngine: $wins777 побед · ничьих: $draws · Stockfish 19: $winsStockfish побед"
  }

  private fun showLicenses() {
    val license = try {
      assets.open("third_party/stockfish/Copying.txt").bufferedReader().use { it.readText() }
    } catch (_: Exception) {
      "Полный текст GPL-3.0 приложен к исходному архиву сборки."
    }
    AlertDialog.Builder(this)
      .setTitle("Stockfish 19 — GPL-3.0")
      .setMessage("Stockfish — отдельный UCI-движок проекта official-stockfish/Stockfish.\n\n" +
        "Соответствующий исходный код и нейросетевая сеть включены в отдельный архив исходников GitHub Actions.\n\n" +
        license.take(7000))
      .setPositiveButton("Закрыть", null)
      .show()
  }

  override fun onDestroy() {
    stopRequested.set(true)
    super.onDestroy()
  }

  private fun dp(value: Int): Int =
    (value * resources.displayMetrics.density + 0.5f).toInt()
}

private class UciEngine(
  private val activity: Activity,
  private val binaryName: String,
  private val stopRequested: AtomicBoolean
) {
  private var process: Process? = null
  private var writer: BufferedWriter? = null
  private val lines = LinkedBlockingQueue<String>()
  @Volatile private var readerThread: Thread? = null

  fun start() {
    checkRunning()
    val executable = File(activity.applicationInfo.nativeLibraryDir, binaryName)
    if (!executable.exists()) throw IllegalStateException("Не найден файл движка: $binaryName")
    if (!executable.canExecute()) throw IllegalStateException("Android не разрешил запуск $binaryName")
    process = ProcessBuilder(executable.absolutePath)
      .directory(activity.filesDir)
      .redirectErrorStream(true)
      .start()
    writer = BufferedWriter(OutputStreamWriter(process!!.outputStream))
    readerThread = Thread {
      try {
        BufferedReader(InputStreamReader(process!!.inputStream)).use { reader ->
          while (true) {
            val line = reader.readLine() ?: break
            lines.offer(line)
          }
        }
      } catch (_: Exception) { }
    }.apply {
      name = "uci-reader-$binaryName"
      isDaemon = true
      start()
    }
    send("uci")
    awaitLine("uciok", 30)
    send("isready")
    awaitLine("readyok", 30)
  }

  fun newGame() {
    send("ucinewgame")
    send("isready")
    awaitLine("readyok", 30)
  }

  fun bestMove(moves: List<String>, depth: Int): String {
    checkRunning()
    val position = if (moves.isEmpty()) "position startpos" else "position startpos moves ${moves.joinToString(" ")}"
    send(position)
    send("go depth $depth")
    val deadline = System.nanoTime() + TimeUnit.SECONDS.toNanos(90)
    while (System.nanoTime() < deadline) {
      checkRunning()
      val line = lines.poll(150, TimeUnit.MILLISECONDS) ?: continue
      if (line.startsWith("bestmove ")) return line.substringAfter("bestmove ").trim().substringBefore(' ')
    }
    throw IllegalStateException("$binaryName не ответил за 90 секунд")
  }

  private fun awaitLine(prefix: String, timeoutSeconds: Long) {
    val deadline = System.nanoTime() + TimeUnit.SECONDS.toNanos(timeoutSeconds)
    while (System.nanoTime() < deadline) {
      checkRunning()
      val line = lines.poll(150, TimeUnit.MILLISECONDS) ?: continue
      if (line.startsWith(prefix)) return
    }
    throw IllegalStateException("Тайм-аут ожидания $prefix от $binaryName")
  }

  private fun send(command: String) {
    checkRunning()
    writer?.apply {
      write(command)
      newLine()
      flush()
    } ?: throw IllegalStateException("Канал UCI не открыт: $binaryName")
  }

  private fun checkRunning() {
    if (stopRequested.get()) throw InterruptedException("Матч остановлен")
    if (process != null && process?.isAlive == false) {
      throw IllegalStateException("$binaryName неожиданно завершился")
    }
  }

  fun close() {
    try { writer?.write("quit\n"); writer?.flush() } catch (_: Exception) { }
    try { process?.destroy() } catch (_: Exception) { }
    try {
      if (process?.isAlive == true) process?.destroyForcibly()
    } catch (_: Exception) { }
    try { writer?.close() } catch (_: Exception) { }
    process = null
    writer = null
  }
}

private class ChessPosition {
  private val board = CharArray(64) { '.' }
  var whiteToMove = true
    private set
  var halfmoveClock = 0
    private set
  private var castling = "KQkq"
  private var enPassant = -1
  private val repetitions = mutableMapOf<String, Int>()

  init {
    val back = "RNBQKBNR"
    for (file in 0..7) {
      board[file] = back[file]
      board[8 + file] = 'P'
      board[48 + file] = 'p'
      board[56 + file] = back[file].lowercaseChar()
    }
    recordPosition()
  }

  fun applyMove(uci: String) {
    val from = square(uci.substring(0, 2))
    val to = square(uci.substring(2, 4))
    val piece = board[from]
    var captured = board[to]
    val fromFile = from % 8
    val toFile = to % 8
    val isWhite = piece.isUpperCase()

    if (piece.uppercaseChar() == 'P' && to == enPassant && captured == '.') {
      val captureSquare = to + if (isWhite) -8 else 8
      captured = board[captureSquare]
      board[captureSquare] = '.'
    }
    if (piece.uppercaseChar() == 'K' && kotlin.math.abs(toFile - fromFile) == 2) {
      if (toFile == 6) {
        board[from + 1] = board[from + 3]
        board[from + 3] = '.'
      } else {
        board[from - 1] = board[from - 4]
        board[from - 4] = '.'
      }
    }

    board[to] = if (uci.length >= 5 && uci[4].isLetter()) {
      if (isWhite) uci[4].uppercaseChar() else uci[4].lowercaseChar()
    } else piece
    board[from] = '.'

    fun removeRight(right: Char) { castling = castling.replace(right.toString(), "") }
    when (piece) {
      'K' -> { removeRight('K'); removeRight('Q') }
      'k' -> { removeRight('k'); removeRight('q') }
    }
    when (from) {
      0 -> removeRight('Q')
      7 -> removeRight('K')
      56 -> removeRight('q')
      63 -> removeRight('k')
    }
    when (to) {
      0 -> removeRight('Q')
      7 -> removeRight('K')
      56 -> removeRight('q')
      63 -> removeRight('k')
    }

    enPassant = if (piece.uppercaseChar() == 'P' && kotlin.math.abs(to - from) == 16) (from + to) / 2 else -1
    halfmoveClock = if (piece.uppercaseChar() == 'P' || captured != '.') 0 else halfmoveClock + 1
    whiteToMove = !whiteToMove
    recordPosition()
  }

  fun snapshot(): CharArray = board.copyOf()

  fun repetitionCount(): Int = repetitions[positionKey()] ?: 0

  fun isInCheck(white: Boolean): Boolean {
    val king = board.indexOf(if (white) 'K' else 'k')
    return king < 0 || isAttacked(king, !white)
  }

  private fun isAttacked(target: Int, byWhite: Boolean): Boolean {
    val file = target % 8
    val rank = target / 8
    val pawnRank = rank + if (byWhite) -1 else 1
    for (df in intArrayOf(-1, 1)) {
      val f = file + df
      if (f in 0..7 && pawnRank in 0..7 && board[pawnRank * 8 + f] == if (byWhite) 'P' else 'p') return true
    }
    val knightOffsets = arrayOf(
      intArrayOf(1, 2), intArrayOf(2, 1), intArrayOf(2, -1), intArrayOf(1, -2),
      intArrayOf(-1, -2), intArrayOf(-2, -1), intArrayOf(-2, 1), intArrayOf(-1, 2)
    )
    for (d in knightOffsets) {
      val f = file + d[0]
      val r = rank + d[1]
      if (f in 0..7 && r in 0..7 && board[r * 8 + f] == if (byWhite) 'N' else 'n') return true
    }
    val directions = arrayOf(
      intArrayOf(1, 0), intArrayOf(-1, 0), intArrayOf(0, 1), intArrayOf(0, -1),
      intArrayOf(1, 1), intArrayOf(1, -1), intArrayOf(-1, 1), intArrayOf(-1, -1)
    )
    for (i in directions.indices) {
      val d = directions[i]
      var f = file + d[0]
      var r = rank + d[1]
      var distance = 1
      while (f in 0..7 && r in 0..7) {
        val p = board[r * 8 + f]
        if (p != '.') {
          if (p.isUpperCase() == byWhite) {
            val kind = p.uppercaseChar()
            if (kind == 'Q' || (i < 4 && kind == 'R') || (i >= 4 && kind == 'B') ||
              (distance == 1 && kind == 'K')) return true
          }
          break
        }
        f += d[0]
        r += d[1]
        distance++
      }
    }
    return false
  }

  private fun recordPosition() {
    val key = positionKey()
    repetitions[key] = (repetitions[key] ?: 0) + 1
  }

  private fun positionKey(): String =
    board.concatToString() + (if (whiteToMove) " w " else " b ") +
      castling + " " + enPassant

  private fun square(text: String): Int =
    (text[1] - '1') * 8 + (text[0] - 'a')
}


private class ChessBoardView(context: android.content.Context) : View(context) {
  private val squarePaint = Paint(Paint.ANTI_ALIAS_FLAG)
  private val piecePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
    textAlign = Paint.Align.CENTER
    typeface = Typeface.create("serif", Typeface.NORMAL)
  }
  private val borderPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
    color = Color.rgb(65, 53, 42)
    style = Paint.Style.STROKE
    strokeWidth = 3f
  }
  private var position = CharArray(64) { '.' }
  private var lastFrom = -1
  private var lastTo = -1

  fun setPosition(board: CharArray, move: String?) {
    position = board.copyOf()
    lastFrom = if (move != null && move.length >= 4) square(move.substring(0, 2)) else -1
    lastTo = if (move != null && move.length >= 4) square(move.substring(2, 4)) else -1
    contentDescription = "Шахматная доска. Последний ход: ${move ?: "нет"}"
    invalidate()
  }

  override fun onDraw(canvas: Canvas) {
    super.onDraw(canvas)
    val size = minOf(width.toFloat(), height.toFloat())
    val left = (width - size) / 2f
    val top = (height - size) / 2f
    val cell = size / 8f
    val light = Color.rgb(238, 216, 181)
    val dark = Color.rgb(151, 105, 72)
    val highlight = Color.rgb(235, 205, 85)

    for (row in 0..7) {
      for (col in 0..7) {
        val index = (7 - row) * 8 + col
        val x = left + col * cell
        val y = top + row * cell
        squarePaint.color = if ((row + col) % 2 == 0) light else dark
        canvas.drawRect(x, y, x + cell, y + cell, squarePaint)

        if (index == lastFrom || index == lastTo) {
          squarePaint.color = Color.argb(105, Color.red(highlight), Color.green(highlight), Color.blue(highlight))
          canvas.drawRect(x, y, x + cell, y + cell, squarePaint)
        }

        val piece = position[index]
        if (piece != '.') {
          val glyph = when (piece) {
            'K' -> "♔"; 'Q' -> "♕"; 'R' -> "♖"; 'B' -> "♗"; 'N' -> "♘"; 'P' -> "♙"
            'k' -> "♚"; 'q' -> "♛"; 'r' -> "♜"; 'b' -> "♝"; 'n' -> "♞"; 'p' -> "♟"
            else -> ""
          }
          piecePaint.textSize = cell * 0.78f
          piecePaint.color = if (piece.isUpperCase()) Color.rgb(55, 48, 40) else Color.rgb(238, 236, 228)
          piecePaint.style = Paint.Style.STROKE
          piecePaint.strokeWidth = if (piece.isUpperCase()) 1.8f else 0.8f
          val metrics = piecePaint.fontMetrics
          val baseline = y + cell / 2f - (metrics.ascent + metrics.descent) / 2f
          canvas.drawText(glyph, x + cell / 2f, baseline, piecePaint)
          piecePaint.style = Paint.Style.FILL
          piecePaint.color = if (piece.isUpperCase()) Color.rgb(250, 248, 239) else Color.rgb(25, 24, 22)
          canvas.drawText(glyph, x + cell / 2f, baseline, piecePaint)
        }
      }
    }
    canvas.drawRect(left, top, left + size, top + size, borderPaint)
  }

  private fun square(text: String): Int = (text[1] - '1') * 8 + (text[0] - 'a')
}
}opponentName"
              } else {
                resultText = "Пат — ничья"
              }
              break
            }

            position.applyMove(move)
            moves.add(move)
            updateBoard(position.snapshot(), move)
            if (position.halfmoveClock >= 100 || position.repetitionCount() >= 3) {
              resultText = if (position.halfmoveClock >= 100) "Правило 50 ходов — ничья" else "Троекратное повторение — ничья"
              break
            }
            if (ply == 199) resultText = "Достигнут лимит ходов — ничья"

            val moveNumber = (ply / 2) + 1
            val prefix = if (ply % 2 == 0) "$moveNumber. " else ""
            appendLog(prefix + move + if (ply % 2 == 1) "\n" else " ")
            updateStatus("Партия ${gameIndex + 1}/2 · ход $moveNumber · глубина 5")
          }

          if (stopRequested.get()) break
          completed++
          when {
            result777 > 0 -> { series777++; wins777++ }
            result777 < 0 -> { seriesStockfish++; winsStockfish++ }
            else -> { seriesDraws++; draws++ }
          }
          prefs.edit()
            .putInt("wins_777", wins777)
            .putInt("wins_stockfish", winsStockfish)
            .putInt("draws", draws)
            .apply()
          appendLog("\n$resultText\n")
          appendLog("Итог партии: 777ChessEngine ${if (result777 > 0) "1" else if (result777 < 0) "0" else "½"} : ${if (result777 < 0) "1" else if (result777 > 0) "0" else "½"} Stockfish\n")
        } finally {
          engine777.close()
          stockfish.close()
        }
      }
    } catch (error: Exception) {
      if (!stopRequested.get()) errorMessage = error.message ?: error.javaClass.simpleName
    }

    runOnUiThread {
      startButton.isEnabled = true
      stopButton.isEnabled = false
      status.text = when {
        errorMessage != null -> "Ошибка запуска или работы движка: $errorMessage"
        stopRequested.get() -> "Матч остановлен. Завершено партий: $completed."
        else -> "Матч завершён: 777ChessEngine $series777 — $seriesDraws — $seriesStockfish Stockfish."
      }
      showScore()
    }
  }

  private fun appendLog(line: String) {
    runOnUiThread {
      logView.append(line)
    }
  }

  private fun updateStatus(message: String) {
    runOnUiThread { status.text = message }
  }

  private fun updateBoard(position: CharArray, lastMove: String?) {
    runOnUiThread { boardView.setPosition(position, lastMove) }
  }

  private fun showScore() {
    if (!::scoreView.isInitialized) return
    scoreView.text = "Общий счёт\n777ChessEngine: $wins777 побед · ничьих: $draws · Stockfish 19: $winsStockfish побед"
  }

  private fun showLicenses() {
    val license = try {
      assets.open("third_party/stockfish/Copying.txt").bufferedReader().use { it.readText() }
    } catch (_: Exception) {
      "Полный текст GPL-3.0 приложен к исходному архиву сборки."
    }
    AlertDialog.Builder(this)
      .setTitle("Stockfish 19 — GPL-3.0")
      .setMessage("Stockfish — отдельный UCI-движок проекта official-stockfish/Stockfish.\n\n" +
        "Соответствующий исходный код и нейросетевая сеть включены в отдельный архив исходников GitHub Actions.\n\n" +
        license.take(7000))
      .setPositiveButton("Закрыть", null)
      .show()
  }

  override fun onDestroy() {
    stopRequested.set(true)
    super.onDestroy()
  }

  private fun dp(value: Int): Int =
    (value * resources.displayMetrics.density + 0.5f).toInt()
}

private class UciEngine(
  private val activity: Activity,
  private val binaryName: String,
  private val stopRequested: AtomicBoolean
) {
  private var process: Process? = null
  private var writer: BufferedWriter? = null
  private val lines = LinkedBlockingQueue<String>()
  @Volatile private var readerThread: Thread? = null

  fun start() {
    checkRunning()
    val executable = File(activity.applicationInfo.nativeLibraryDir, binaryName)
    if (!executable.exists()) throw IllegalStateException("Не найден файл движка: $binaryName")
    if (!executable.canExecute()) throw IllegalStateException("Android не разрешил запуск $binaryName")
    process = ProcessBuilder(executable.absolutePath)
      .directory(activity.filesDir)
      .redirectErrorStream(true)
      .start()
    writer = BufferedWriter(OutputStreamWriter(process!!.outputStream))
    readerThread = Thread {
      try {
        BufferedReader(InputStreamReader(process!!.inputStream)).use { reader ->
          while (true) {
            val line = reader.readLine() ?: break
            lines.offer(line)
          }
        }
      } catch (_: Exception) { }
    }.apply {
      name = "uci-reader-$binaryName"
      isDaemon = true
      start()
    }
    send("uci")
    awaitLine("uciok", 30)
    send("isready")
    awaitLine("readyok", 30)
  }

  fun newGame() {
    send("ucinewgame")
    send("isready")
    awaitLine("readyok", 30)
  }

  fun bestMove(moves: List<String>, depth: Int): String {
    checkRunning()
    val position = if (moves.isEmpty()) "position startpos" else "position startpos moves ${moves.joinToString(" ")}"
    send(position)
    send("go depth $depth")
    val deadline = System.nanoTime() + TimeUnit.SECONDS.toNanos(90)
    while (System.nanoTime() < deadline) {
      checkRunning()
      val line = lines.poll(150, TimeUnit.MILLISECONDS) ?: continue
      if (line.startsWith("bestmove ")) return line.substringAfter("bestmove ").trim().substringBefore(' ')
    }
    throw IllegalStateException("$binaryName не ответил за 90 секунд")
  }

  private fun awaitLine(prefix: String, timeoutSeconds: Long) {
    val deadline = System.nanoTime() + TimeUnit.SECONDS.toNanos(timeoutSeconds)
    while (System.nanoTime() < deadline) {
      checkRunning()
      val line = lines.poll(150, TimeUnit.MILLISECONDS) ?: continue
      if (line.startsWith(prefix)) return
    }
    throw IllegalStateException("Тайм-аут ожидания $prefix от $binaryName")
  }

  private fun send(command: String) {
    checkRunning()
    writer?.apply {
      write(command)
      newLine()
      flush()
    } ?: throw IllegalStateException("Канал UCI не открыт: $binaryName")
  }

  private fun checkRunning() {
    if (stopRequested.get()) throw InterruptedException("Матч остановлен")
    if (process != null && process?.isAlive == false) {
      throw IllegalStateException("$binaryName неожиданно завершился")
    }
  }

  fun close() {
    try { writer?.write("quit\n"); writer?.flush() } catch (_: Exception) { }
    try { process?.destroy() } catch (_: Exception) { }
    try {
      if (process?.isAlive == true) process?.destroyForcibly()
    } catch (_: Exception) { }
    try { writer?.close() } catch (_: Exception) { }
    process = null
    writer = null
  }
}

private class ChessPosition {
  private val board = CharArray(64) { '.' }
  var whiteToMove = true
    private set
  var halfmoveClock = 0
    private set
  private var castling = "KQkq"
  private var enPassant = -1
  private val repetitions = mutableMapOf<String, Int>()

  init {
    val back = "RNBQKBNR"
    for (file in 0..7) {
      board[file] = back[file]
      board[8 + file] = 'P'
      board[48 + file] = 'p'
      board[56 + file] = back[file].lowercaseChar()
    }
    recordPosition()
  }

  fun applyMove(uci: String) {
    val from = square(uci.substring(0, 2))
    val to = square(uci.substring(2, 4))
    val piece = board[from]
    var captured = board[to]
    val fromFile = from % 8
    val toFile = to % 8
    val isWhite = piece.isUpperCase()

    if (piece.uppercaseChar() == 'P' && to == enPassant && captured == '.') {
      val captureSquare = to + if (isWhite) -8 else 8
      captured = board[captureSquare]
      board[captureSquare] = '.'
    }
    if (piece.uppercaseChar() == 'K' && kotlin.math.abs(toFile - fromFile) == 2) {
      if (toFile == 6) {
        board[from + 1] = board[from + 3]
        board[from + 3] = '.'
      } else {
        board[from - 1] = board[from - 4]
        board[from - 4] = '.'
      }
    }

    board[to] = if (uci.length >= 5 && uci[4].isLetter()) {
      if (isWhite) uci[4].uppercaseChar() else uci[4].lowercaseChar()
    } else piece
    board[from] = '.'

    fun removeRight(right: Char) { castling = castling.replace(right.toString(), "") }
    when (piece) {
      'K' -> { removeRight('K'); removeRight('Q') }
      'k' -> { removeRight('k'); removeRight('q') }
    }
    when (from) {
      0 -> removeRight('Q')
      7 -> removeRight('K')
      56 -> removeRight('q')
      63 -> removeRight('k')
    }
    when (to) {
      0 -> removeRight('Q')
      7 -> removeRight('K')
      56 -> removeRight('q')
      63 -> removeRight('k')
    }

    enPassant = if (piece.uppercaseChar() == 'P' && kotlin.math.abs(to - from) == 16) (from + to) / 2 else -1
    halfmoveClock = if (piece.uppercaseChar() == 'P' || captured != '.') 0 else halfmoveClock + 1
    whiteToMove = !whiteToMove
    recordPosition()
  }

  fun snapshot(): CharArray = board.copyOf()

  fun repetitionCount(): Int = repetitions[positionKey()] ?: 0

  fun isInCheck(white: Boolean): Boolean {
    val king = board.indexOf(if (white) 'K' else 'k')
    return king < 0 || isAttacked(king, !white)
  }

  private fun isAttacked(target: Int, byWhite: Boolean): Boolean {
    val file = target % 8
    val rank = target / 8
    val pawnRank = rank + if (byWhite) -1 else 1
    for (df in intArrayOf(-1, 1)) {
      val f = file + df
      if (f in 0..7 && pawnRank in 0..7 && board[pawnRank * 8 + f] == if (byWhite) 'P' else 'p') return true
    }
    val knightOffsets = arrayOf(
      intArrayOf(1, 2), intArrayOf(2, 1), intArrayOf(2, -1), intArrayOf(1, -2),
      intArrayOf(-1, -2), intArrayOf(-2, -1), intArrayOf(-2, 1), intArrayOf(-1, 2)
    )
    for (d in knightOffsets) {
      val f = file + d[0]
      val r = rank + d[1]
      if (f in 0..7 && r in 0..7 && board[r * 8 + f] == if (byWhite) 'N' else 'n') return true
    }
    val directions = arrayOf(
      intArrayOf(1, 0), intArrayOf(-1, 0), intArrayOf(0, 1), intArrayOf(0, -1),
      intArrayOf(1, 1), intArrayOf(1, -1), intArrayOf(-1, 1), intArrayOf(-1, -1)
    )
    for (i in directions.indices) {
      val d = directions[i]
      var f = file + d[0]
      var r = rank + d[1]
      var distance = 1
      while (f in 0..7 && r in 0..7) {
        val p = board[r * 8 + f]
        if (p != '.') {
          if (p.isUpperCase() == byWhite) {
            val kind = p.uppercaseChar()
            if (kind == 'Q' || (i < 4 && kind == 'R') || (i >= 4 && kind == 'B') ||
              (distance == 1 && kind == 'K')) return true
          }
          break
        }
        f += d[0]
        r += d[1]
        distance++
      }
    }
    return false
  }

  private fun recordPosition() {
    val key = positionKey()
    repetitions[key] = (repetitions[key] ?: 0) + 1
  }

  private fun positionKey(): String =
    board.concatToString() + (if (whiteToMove) " w " else " b ") +
      castling + " " + enPassant

  private fun square(text: String): Int =
    (text[1] - '1') * 8 + (text[0] - 'a')
}


private class ChessBoardView(context: android.content.Context) : View(context) {
  private val squarePaint = Paint(Paint.ANTI_ALIAS_FLAG)
  private val piecePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
    textAlign = Paint.Align.CENTER
    typeface = Typeface.create("serif", Typeface.NORMAL)
  }
  private val borderPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
    color = Color.rgb(65, 53, 42)
    style = Paint.Style.STROKE
    strokeWidth = 3f
  }
  private var position = CharArray(64) { '.' }
  private var lastFrom = -1
  private var lastTo = -1

  fun setPosition(board: CharArray, move: String?) {
    position = board.copyOf()
    lastFrom = if (move != null && move.length >= 4) square(move.substring(0, 2)) else -1
    lastTo = if (move != null && move.length >= 4) square(move.substring(2, 4)) else -1
    contentDescription = "Шахматная доска. Последний ход: ${move ?: "нет"}"
    invalidate()
  }

  override fun onDraw(canvas: Canvas) {
    super.onDraw(canvas)
    val size = minOf(width.toFloat(), height.toFloat())
    val left = (width - size) / 2f
    val top = (height - size) / 2f
    val cell = size / 8f
    val light = Color.rgb(238, 216, 181)
    val dark = Color.rgb(151, 105, 72)
    val highlight = Color.rgb(235, 205, 85)

    for (row in 0..7) {
      for (col in 0..7) {
        val index = (7 - row) * 8 + col
        val x = left + col * cell
        val y = top + row * cell
        squarePaint.color = if ((row + col) % 2 == 0) light else dark
        canvas.drawRect(x, y, x + cell, y + cell, squarePaint)

        if (index == lastFrom || index == lastTo) {
          squarePaint.color = Color.argb(105, Color.red(highlight), Color.green(highlight), Color.blue(highlight))
          canvas.drawRect(x, y, x + cell, y + cell, squarePaint)
        }

        val piece = position[index]
        if (piece != '.') {
          val glyph = when (piece) {
            'K' -> "♔"; 'Q' -> "♕"; 'R' -> "♖"; 'B' -> "♗"; 'N' -> "♘"; 'P' -> "♙"
            'k' -> "♚"; 'q' -> "♛"; 'r' -> "♜"; 'b' -> "♝"; 'n' -> "♞"; 'p' -> "♟"
            else -> ""
          }
          piecePaint.textSize = cell * 0.78f
          piecePaint.color = if (piece.isUpperCase()) Color.rgb(55, 48, 40) else Color.rgb(238, 236, 228)
          piecePaint.style = Paint.Style.STROKE
          piecePaint.strokeWidth = if (piece.isUpperCase()) 1.8f else 0.8f
          val metrics = piecePaint.fontMetrics
          val baseline = y + cell / 2f - (metrics.ascent + metrics.descent) / 2f
          canvas.drawText(glyph, x + cell / 2f, baseline, piecePaint)
          piecePaint.style = Paint.Style.FILL
          piecePaint.color = if (piece.isUpperCase()) Color.rgb(250, 248, 239) else Color.rgb(25, 24, 22)
          canvas.drawText(glyph, x + cell / 2f, baseline, piecePaint)
        }
      }
    }
    canvas.drawRect(left, top, left + size, top + size, borderPaint)
  }

  private fun square(text: String): Int = (text[1] - '1') * 8 + (text[0] - 'a')
}
}{engineIds[name]}", 0)
    draws = prefs.getInt("draws", 0)
    buildUi()
    showScore()
  }

  private fun buildUi() {
    val root = LinearLayout(this).apply {
      orientation = LinearLayout.VERTICAL
      setPadding(dp(16), dp(20), dp(16), dp(14))
      setBackgroundColor(Color.rgb(245, 242, 234))
    }
    root.addView(TextView(this).apply {
      text = "777 Chess Battle"
      textSize = 26f
      typeface = Typeface.DEFAULT_BOLD
      setTextColor(Color.rgb(35, 38, 42))
    })
    root.addView(TextView(this).apply {
      text = "Автоматический матч: 777ChessEngine против Stockfish 19"
      textSize = 15f
      setTextColor(Color.rgb(65, 68, 72))
      setPadding(0, dp(7), 0, dp(12))
    })

    scoreView = TextView(this).apply {
      textSize = 16f
      typeface = Typeface.DEFAULT_BOLD
      setTextColor(Color.rgb(35, 38, 42))
      setPadding(dp(10), dp(10), dp(10), dp(10))
      setBackgroundColor(Color.rgb(232, 225, 211))
    }
    root.addView(scoreView)

    boardView = ChessBoardView(this)
    boardView.setPosition(ChessPosition().snapshot(), null)
    root.addView(boardView, LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, dp(340)))

    status = TextView(this).apply {
      text = "Готов к матчу. Будут сыграны две партии — по одной каждым цветом."
      textSize = 14f
      setTextColor(Color.rgb(45, 48, 52))
      setPadding(0, dp(12), 0, dp(10))
    }
    root.addView(status)

    val buttons = LinearLayout(this).apply { orientation = LinearLayout.HORIZONTAL }
    startButton = Button(this).apply {
      text = "Начать матч"
      layoutParams = LinearLayout.LayoutParams(0, dp(52), 1f)
      setOnClickListener { startMatch() }
    }
    stopButton = Button(this).apply {
      text = "Остановить"
      isEnabled = false
      layoutParams = LinearLayout.LayoutParams(0, dp(52), 1f)
      setOnClickListener { stopMatch() }
    }
    buttons.addView(startButton)
    buttons.addView(stopButton)
    root.addView(buttons)

    root.addView(TextView(this).apply {
      text = "ХОД ПАРТИЙ"
      textSize = 13f
      typeface = Typeface.DEFAULT_BOLD
      setTextColor(Color.rgb(75, 75, 75))
      setPadding(0, dp(12), 0, dp(6))
    })

    val scroll = ScrollView(this).apply {
      isFillViewport = true
      setBackgroundColor(Color.WHITE)
    }
    logView = TextView(this).apply {
      text = "Здесь появятся ходы и результаты."
      textSize = 14f
      typeface = Typeface.MONOSPACE
      setTextColor(Color.rgb(35, 38, 42))
      setPadding(dp(10), dp(10), dp(10), dp(10))
      gravity = Gravity.TOP
    }
    scroll.addView(logView)
    root.addView(scroll, LinearLayout.LayoutParams(
      LinearLayout.LayoutParams.MATCH_PARENT, 0, 1f
    ))

    root.addView(Button(this).apply {
      text = "Лицензия и сведения"
      setOnClickListener { showLicenses() }
    })
    setContentView(root)
  }

  private fun startMatch() {
    if (matchThread?.isAlive == true) return
    stopRequested.set(false)
    startButton.isEnabled = false
    stopButton.isEnabled = true
    logView.text = ""
    status.text = "Запускаю оба шахматных движка…"
    matchThread = Thread { runMatch() }.apply {
      name = "777-chess-battle"
      start()
    }
  }

  private fun stopMatch() {
    stopRequested.set(true)
    status.text = "Останавливаю матч…"
    stopButton.isEnabled = false
  }

  private fun runMatch() {
    var series777 = 0
    var seriesStockfish = 0
    var seriesDraws = 0
    var completed = 0
    var errorMessage: String? = null

    try {
      for (gameIndex in 0 until 2) {
        if (stopRequested.get()) break
        val whiteIs777 = gameIndex == 0
        val whiteName = if (whiteIs777) "777ChessEngine" else "Stockfish 19"
        val blackName = if (whiteIs777) "Stockfish 19" else "777ChessEngine"
        appendLog("\nПАРТИЯ ${gameIndex + 1}/2 — белые: $whiteName; чёрные: $blackName\n")

        val engine777 = UciEngine(this, "lib777engine.so", stopRequested)
        val stockfish = UciEngine(this, "libstockfish.so", stopRequested)
        try {
          engine777.start()
          stockfish.start()
          engine777.newGame()
          stockfish.newGame()

          val moves = mutableListOf<String>()
          val position = ChessPosition()
          updateBoard(position.snapshot(), null)
          var resultText = "Партия остановлена"
          var result777 = 0

          for (ply in 0 until 200) {
            if (stopRequested.get()) break
            val whiteToMove = position.whiteToMove
            val is777Turn = if (whiteToMove) whiteIs777 else !whiteIs777
            val active = if (is777Turn) engine777 else stockfish
            val move = active.bestMove(moves, 5)

            if (move == "0000" || move == "(none)" || move.length < 4) {
              if (position.isInCheck(whiteToMove)) {
                val winnerIs777 = !is777Turn
                result777 = if (winnerIs777) 1 else -1
                resultText = if (winnerIs777) "Мат! Победа 777ChessEngine" else "Мат! Победа Stockfish 19"
              } else {
                resultText = "Пат — ничья"
              }
              break
            }

            position.applyMove(move)
            moves.add(move)
            updateBoard(position.snapshot(), move)
            if (position.halfmoveClock >= 100 || position.repetitionCount() >= 3) {
              resultText = if (position.halfmoveClock >= 100) "Правило 50 ходов — ничья" else "Троекратное повторение — ничья"
              break
            }
            if (ply == 199) resultText = "Достигнут лимит ходов — ничья"

            val moveNumber = (ply / 2) + 1
            val prefix = if (ply % 2 == 0) "$moveNumber. " else ""
            appendLog(prefix + move + if (ply % 2 == 1) "\n" else " ")
            updateStatus("Партия ${gameIndex + 1}/2 · ход $moveNumber · глубина 5")
          }

          if (stopRequested.get()) break
          completed++
          when {
            result777 > 0 -> { series777++; wins777++ }
            result777 < 0 -> { seriesStockfish++; winsStockfish++ }
            else -> { seriesDraws++; draws++ }
          }
          prefs.edit()
            .putInt("wins_777", wins777)
            .putInt("wins_stockfish", winsStockfish)
            .putInt("draws", draws)
            .apply()
          appendLog("\n$resultText\n")
          appendLog("Итог партии: 777ChessEngine ${if (result777 > 0) "1" else if (result777 < 0) "0" else "½"} : ${if (result777 < 0) "1" else if (result777 > 0) "0" else "½"} Stockfish\n")
        } finally {
          engine777.close()
          stockfish.close()
        }
      }
    } catch (error: Exception) {
      if (!stopRequested.get()) errorMessage = error.message ?: error.javaClass.simpleName
    }

    runOnUiThread {
      startButton.isEnabled = true
      stopButton.isEnabled = false
      status.text = when {
        errorMessage != null -> "Ошибка запуска или работы движка: $errorMessage"
        stopRequested.get() -> "Матч остановлен. Завершено партий: $completed."
        else -> "Матч завершён: 777ChessEngine $series777 — $seriesDraws — $seriesStockfish Stockfish."
      }
      showScore()
    }
  }

  private fun appendLog(line: String) {
    runOnUiThread {
      logView.append(line)
    }
  }

  private fun updateStatus(message: String) {
    runOnUiThread { status.text = message }
  }

  private fun updateBoard(position: CharArray, lastMove: String?) {
    runOnUiThread { boardView.setPosition(position, lastMove) }
  }

  private fun showScore() {
    if (!::scoreView.isInitialized) return
    scoreView.text = "Общий счёт\n777ChessEngine: $wins777 побед · ничьих: $draws · Stockfish 19: $winsStockfish побед"
  }

  private fun showLicenses() {
    val license = try {
      assets.open("third_party/stockfish/Copying.txt").bufferedReader().use { it.readText() }
    } catch (_: Exception) {
      "Полный текст GPL-3.0 приложен к исходному архиву сборки."
    }
    AlertDialog.Builder(this)
      .setTitle("Stockfish 19 — GPL-3.0")
      .setMessage("Stockfish — отдельный UCI-движок проекта official-stockfish/Stockfish.\n\n" +
        "Соответствующий исходный код и нейросетевая сеть включены в отдельный архив исходников GitHub Actions.\n\n" +
        license.take(7000))
      .setPositiveButton("Закрыть", null)
      .show()
  }

  override fun onDestroy() {
    stopRequested.set(true)
    super.onDestroy()
  }

  private fun dp(value: Int): Int =
    (value * resources.displayMetrics.density + 0.5f).toInt()
}

private class UciEngine(
  private val activity: Activity,
  private val binaryName: String,
  private val stopRequested: AtomicBoolean
) {
  private var process: Process? = null
  private var writer: BufferedWriter? = null
  private val lines = LinkedBlockingQueue<String>()
  @Volatile private var readerThread: Thread? = null

  fun start() {
    checkRunning()
    val executable = File(activity.applicationInfo.nativeLibraryDir, binaryName)
    if (!executable.exists()) throw IllegalStateException("Не найден файл движка: $binaryName")
    if (!executable.canExecute()) throw IllegalStateException("Android не разрешил запуск $binaryName")
    process = ProcessBuilder(executable.absolutePath)
      .directory(activity.filesDir)
      .redirectErrorStream(true)
      .start()
    writer = BufferedWriter(OutputStreamWriter(process!!.outputStream))
    readerThread = Thread {
      try {
        BufferedReader(InputStreamReader(process!!.inputStream)).use { reader ->
          while (true) {
            val line = reader.readLine() ?: break
            lines.offer(line)
          }
        }
      } catch (_: Exception) { }
    }.apply {
      name = "uci-reader-$binaryName"
      isDaemon = true
      start()
    }
    send("uci")
    awaitLine("uciok", 30)
    send("isready")
    awaitLine("readyok", 30)
  }

  fun newGame() {
    send("ucinewgame")
    send("isready")
    awaitLine("readyok", 30)
  }

  fun bestMove(moves: List<String>, depth: Int): String {
    checkRunning()
    val position = if (moves.isEmpty()) "position startpos" else "position startpos moves ${moves.joinToString(" ")}"
    send(position)
    send("go depth $depth")
    val deadline = System.nanoTime() + TimeUnit.SECONDS.toNanos(90)
    while (System.nanoTime() < deadline) {
      checkRunning()
      val line = lines.poll(150, TimeUnit.MILLISECONDS) ?: continue
      if (line.startsWith("bestmove ")) return line.substringAfter("bestmove ").trim().substringBefore(' ')
    }
    throw IllegalStateException("$binaryName не ответил за 90 секунд")
  }

  private fun awaitLine(prefix: String, timeoutSeconds: Long) {
    val deadline = System.nanoTime() + TimeUnit.SECONDS.toNanos(timeoutSeconds)
    while (System.nanoTime() < deadline) {
      checkRunning()
      val line = lines.poll(150, TimeUnit.MILLISECONDS) ?: continue
      if (line.startsWith(prefix)) return
    }
    throw IllegalStateException("Тайм-аут ожидания $prefix от $binaryName")
  }

  private fun send(command: String) {
    checkRunning()
    writer?.apply {
      write(command)
      newLine()
      flush()
    } ?: throw IllegalStateException("Канал UCI не открыт: $binaryName")
  }

  private fun checkRunning() {
    if (stopRequested.get()) throw InterruptedException("Матч остановлен")
    if (process != null && process?.isAlive == false) {
      throw IllegalStateException("$binaryName неожиданно завершился")
    }
  }

  fun close() {
    try { writer?.write("quit\n"); writer?.flush() } catch (_: Exception) { }
    try { process?.destroy() } catch (_: Exception) { }
    try {
      if (process?.isAlive == true) process?.destroyForcibly()
    } catch (_: Exception) { }
    try { writer?.close() } catch (_: Exception) { }
    process = null
    writer = null
  }
}

private class ChessPosition {
  private val board = CharArray(64) { '.' }
  var whiteToMove = true
    private set
  var halfmoveClock = 0
    private set
  private var castling = "KQkq"
  private var enPassant = -1
  private val repetitions = mutableMapOf<String, Int>()

  init {
    val back = "RNBQKBNR"
    for (file in 0..7) {
      board[file] = back[file]
      board[8 + file] = 'P'
      board[48 + file] = 'p'
      board[56 + file] = back[file].lowercaseChar()
    }
    recordPosition()
  }

  fun applyMove(uci: String) {
    val from = square(uci.substring(0, 2))
    val to = square(uci.substring(2, 4))
    val piece = board[from]
    var captured = board[to]
    val fromFile = from % 8
    val toFile = to % 8
    val isWhite = piece.isUpperCase()

    if (piece.uppercaseChar() == 'P' && to == enPassant && captured == '.') {
      val captureSquare = to + if (isWhite) -8 else 8
      captured = board[captureSquare]
      board[captureSquare] = '.'
    }
    if (piece.uppercaseChar() == 'K' && kotlin.math.abs(toFile - fromFile) == 2) {
      if (toFile == 6) {
        board[from + 1] = board[from + 3]
        board[from + 3] = '.'
      } else {
        board[from - 1] = board[from - 4]
        board[from - 4] = '.'
      }
    }

    board[to] = if (uci.length >= 5 && uci[4].isLetter()) {
      if (isWhite) uci[4].uppercaseChar() else uci[4].lowercaseChar()
    } else piece
    board[from] = '.'

    fun removeRight(right: Char) { castling = castling.replace(right.toString(), "") }
    when (piece) {
      'K' -> { removeRight('K'); removeRight('Q') }
      'k' -> { removeRight('k'); removeRight('q') }
    }
    when (from) {
      0 -> removeRight('Q')
      7 -> removeRight('K')
      56 -> removeRight('q')
      63 -> removeRight('k')
    }
    when (to) {
      0 -> removeRight('Q')
      7 -> removeRight('K')
      56 -> removeRight('q')
      63 -> removeRight('k')
    }

    enPassant = if (piece.uppercaseChar() == 'P' && kotlin.math.abs(to - from) == 16) (from + to) / 2 else -1
    halfmoveClock = if (piece.uppercaseChar() == 'P' || captured != '.') 0 else halfmoveClock + 1
    whiteToMove = !whiteToMove
    recordPosition()
  }

  fun snapshot(): CharArray = board.copyOf()

  fun repetitionCount(): Int = repetitions[positionKey()] ?: 0

  fun isInCheck(white: Boolean): Boolean {
    val king = board.indexOf(if (white) 'K' else 'k')
    return king < 0 || isAttacked(king, !white)
  }

  private fun isAttacked(target: Int, byWhite: Boolean): Boolean {
    val file = target % 8
    val rank = target / 8
    val pawnRank = rank + if (byWhite) -1 else 1
    for (df in intArrayOf(-1, 1)) {
      val f = file + df
      if (f in 0..7 && pawnRank in 0..7 && board[pawnRank * 8 + f] == if (byWhite) 'P' else 'p') return true
    }
    val knightOffsets = arrayOf(
      intArrayOf(1, 2), intArrayOf(2, 1), intArrayOf(2, -1), intArrayOf(1, -2),
      intArrayOf(-1, -2), intArrayOf(-2, -1), intArrayOf(-2, 1), intArrayOf(-1, 2)
    )
    for (d in knightOffsets) {
      val f = file + d[0]
      val r = rank + d[1]
      if (f in 0..7 && r in 0..7 && board[r * 8 + f] == if (byWhite) 'N' else 'n') return true
    }
    val directions = arrayOf(
      intArrayOf(1, 0), intArrayOf(-1, 0), intArrayOf(0, 1), intArrayOf(0, -1),
      intArrayOf(1, 1), intArrayOf(1, -1), intArrayOf(-1, 1), intArrayOf(-1, -1)
    )
    for (i in directions.indices) {
      val d = directions[i]
      var f = file + d[0]
      var r = rank + d[1]
      var distance = 1
      while (f in 0..7 && r in 0..7) {
        val p = board[r * 8 + f]
        if (p != '.') {
          if (p.isUpperCase() == byWhite) {
            val kind = p.uppercaseChar()
            if (kind == 'Q' || (i < 4 && kind == 'R') || (i >= 4 && kind == 'B') ||
              (distance == 1 && kind == 'K')) return true
          }
          break
        }
        f += d[0]
        r += d[1]
        distance++
      }
    }
    return false
  }

  private fun recordPosition() {
    val key = positionKey()
    repetitions[key] = (repetitions[key] ?: 0) + 1
  }

  private fun positionKey(): String =
    board.concatToString() + (if (whiteToMove) " w " else " b ") +
      castling + " " + enPassant

  private fun square(text: String): Int =
    (text[1] - '1') * 8 + (text[0] - 'a')
}


private class ChessBoardView(context: android.content.Context) : View(context) {
  private val squarePaint = Paint(Paint.ANTI_ALIAS_FLAG)
  private val piecePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
    textAlign = Paint.Align.CENTER
    typeface = Typeface.create("serif", Typeface.NORMAL)
  }
  private val borderPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
    color = Color.rgb(65, 53, 42)
    style = Paint.Style.STROKE
    strokeWidth = 3f
  }
  private var position = CharArray(64) { '.' }
  private var lastFrom = -1
  private var lastTo = -1

  fun setPosition(board: CharArray, move: String?) {
    position = board.copyOf()
    lastFrom = if (move != null && move.length >= 4) square(move.substring(0, 2)) else -1
    lastTo = if (move != null && move.length >= 4) square(move.substring(2, 4)) else -1
    contentDescription = "Шахматная доска. Последний ход: ${move ?: "нет"}"
    invalidate()
  }

  override fun onDraw(canvas: Canvas) {
    super.onDraw(canvas)
    val size = minOf(width.toFloat(), height.toFloat())
    val left = (width - size) / 2f
    val top = (height - size) / 2f
    val cell = size / 8f
    val light = Color.rgb(238, 216, 181)
    val dark = Color.rgb(151, 105, 72)
    val highlight = Color.rgb(235, 205, 85)

    for (row in 0..7) {
      for (col in 0..7) {
        val index = (7 - row) * 8 + col
        val x = left + col * cell
        val y = top + row * cell
        squarePaint.color = if ((row + col) % 2 == 0) light else dark
        canvas.drawRect(x, y, x + cell, y + cell, squarePaint)

        if (index == lastFrom || index == lastTo) {
          squarePaint.color = Color.argb(105, Color.red(highlight), Color.green(highlight), Color.blue(highlight))
          canvas.drawRect(x, y, x + cell, y + cell, squarePaint)
        }

        val piece = position[index]
        if (piece != '.') {
          val glyph = when (piece) {
            'K' -> "♔"; 'Q' -> "♕"; 'R' -> "♖"; 'B' -> "♗"; 'N' -> "♘"; 'P' -> "♙"
            'k' -> "♚"; 'q' -> "♛"; 'r' -> "♜"; 'b' -> "♝"; 'n' -> "♞"; 'p' -> "♟"
            else -> ""
          }
          piecePaint.textSize = cell * 0.78f
          piecePaint.color = if (piece.isUpperCase()) Color.rgb(55, 48, 40) else Color.rgb(238, 236, 228)
          piecePaint.style = Paint.Style.STROKE
          piecePaint.strokeWidth = if (piece.isUpperCase()) 1.8f else 0.8f
          val metrics = piecePaint.fontMetrics
          val baseline = y + cell / 2f - (metrics.ascent + metrics.descent) / 2f
          canvas.drawText(glyph, x + cell / 2f, baseline, piecePaint)
          piecePaint.style = Paint.Style.FILL
          piecePaint.color = if (piece.isUpperCase()) Color.rgb(250, 248, 239) else Color.rgb(25, 24, 22)
          canvas.drawText(glyph, x + cell / 2f, baseline, piecePaint)
        }
      }
    }
    canvas.drawRect(left, top, left + size, top + size, borderPaint)
  }

  private fun square(text: String): Int = (text[1] - '1') * 8 + (text[0] - 'a')
}
}{engineIds[opponentName]}", opponentWins[opponentName] ?: 0)
            .putInt("draws", draws)
            .apply()
          appendLog("\n$resultText\n")
          appendLog("Итог партии: 777ChessEngine ${if (result777 > 0) "1" else if (result777 < 0) "0" else "½"} : ${if (result777 < 0) "1" else if (result777 > 0) "0" else "½"} Stockfish\n")
        } finally {
          engine777.close()
          stockfish.close()
        }
      }
    } catch (error: Exception) {
      if (!stopRequested.get()) errorMessage = error.message ?: error.javaClass.simpleName
    }

    runOnUiThread {
      startButton.isEnabled = true
      stopButton.isEnabled = false
      status.text = when {
        errorMessage != null -> "Ошибка запуска или работы движка: $errorMessage"
        stopRequested.get() -> "Матч остановлен. Завершено партий: $completed."
        else -> "Матч завершён: 777ChessEngine $series777 — $seriesDraws — $seriesStockfish Stockfish."
      }
      showScore()
    }
  }

  private fun appendLog(line: String) {
    runOnUiThread {
      logView.append(line)
    }
  }

  private fun updateStatus(message: String) {
    runOnUiThread { status.text = message }
  }

  private fun updateBoard(position: CharArray, lastMove: String?) {
    runOnUiThread { boardView.setPosition(position, lastMove) }
  }

  private fun showScore() {
    if (!::scoreView.isInitialized) return
    scoreView.text = "Общий счёт\n777ChessEngine: $wins777 побед · ничьих: $draws · Stockfish 19: $winsStockfish побед"
  }

  private fun showLicenses() {
    val license = try {
      assets.open("third_party/stockfish/Copying.txt").bufferedReader().use { it.readText() }
    } catch (_: Exception) {
      "Полный текст GPL-3.0 приложен к исходному архиву сборки."
    }
    AlertDialog.Builder(this)
      .setTitle("Stockfish 19 — GPL-3.0")
      .setMessage("Stockfish — отдельный UCI-движок проекта official-stockfish/Stockfish.\n\n" +
        "Соответствующий исходный код и нейросетевая сеть включены в отдельный архив исходников GitHub Actions.\n\n" +
        license.take(7000))
      .setPositiveButton("Закрыть", null)
      .show()
  }

  override fun onDestroy() {
    stopRequested.set(true)
    super.onDestroy()
  }

  private fun dp(value: Int): Int =
    (value * resources.displayMetrics.density + 0.5f).toInt()
}

private class UciEngine(
  private val activity: Activity,
  private val binaryName: String,
  private val stopRequested: AtomicBoolean
) {
  private var process: Process? = null
  private var writer: BufferedWriter? = null
  private val lines = LinkedBlockingQueue<String>()
  @Volatile private var readerThread: Thread? = null

  fun start() {
    checkRunning()
    val executable = File(activity.applicationInfo.nativeLibraryDir, binaryName)
    if (!executable.exists()) throw IllegalStateException("Не найден файл движка: $binaryName")
    if (!executable.canExecute()) throw IllegalStateException("Android не разрешил запуск $binaryName")
    process = ProcessBuilder(executable.absolutePath)
      .directory(activity.filesDir)
      .redirectErrorStream(true)
      .start()
    writer = BufferedWriter(OutputStreamWriter(process!!.outputStream))
    readerThread = Thread {
      try {
        BufferedReader(InputStreamReader(process!!.inputStream)).use { reader ->
          while (true) {
            val line = reader.readLine() ?: break
            lines.offer(line)
          }
        }
      } catch (_: Exception) { }
    }.apply {
      name = "uci-reader-$binaryName"
      isDaemon = true
      start()
    }
    send("uci")
    awaitLine("uciok", 30)
    send("isready")
    awaitLine("readyok", 30)
  }

  fun newGame() {
    send("ucinewgame")
    send("isready")
    awaitLine("readyok", 30)
  }

  fun bestMove(moves: List<String>, depth: Int): String {
    checkRunning()
    val position = if (moves.isEmpty()) "position startpos" else "position startpos moves ${moves.joinToString(" ")}"
    send(position)
    send("go depth $depth")
    val deadline = System.nanoTime() + TimeUnit.SECONDS.toNanos(90)
    while (System.nanoTime() < deadline) {
      checkRunning()
      val line = lines.poll(150, TimeUnit.MILLISECONDS) ?: continue
      if (line.startsWith("bestmove ")) return line.substringAfter("bestmove ").trim().substringBefore(' ')
    }
    throw IllegalStateException("$binaryName не ответил за 90 секунд")
  }

  private fun awaitLine(prefix: String, timeoutSeconds: Long) {
    val deadline = System.nanoTime() + TimeUnit.SECONDS.toNanos(timeoutSeconds)
    while (System.nanoTime() < deadline) {
      checkRunning()
      val line = lines.poll(150, TimeUnit.MILLISECONDS) ?: continue
      if (line.startsWith(prefix)) return
    }
    throw IllegalStateException("Тайм-аут ожидания $prefix от $binaryName")
  }

  private fun send(command: String) {
    checkRunning()
    writer?.apply {
      write(command)
      newLine()
      flush()
    } ?: throw IllegalStateException("Канал UCI не открыт: $binaryName")
  }

  private fun checkRunning() {
    if (stopRequested.get()) throw InterruptedException("Матч остановлен")
    if (process != null && process?.isAlive == false) {
      throw IllegalStateException("$binaryName неожиданно завершился")
    }
  }

  fun close() {
    try { writer?.write("quit\n"); writer?.flush() } catch (_: Exception) { }
    try { process?.destroy() } catch (_: Exception) { }
    try {
      if (process?.isAlive == true) process?.destroyForcibly()
    } catch (_: Exception) { }
    try { writer?.close() } catch (_: Exception) { }
    process = null
    writer = null
  }
}

private class ChessPosition {
  private val board = CharArray(64) { '.' }
  var whiteToMove = true
    private set
  var halfmoveClock = 0
    private set
  private var castling = "KQkq"
  private var enPassant = -1
  private val repetitions = mutableMapOf<String, Int>()

  init {
    val back = "RNBQKBNR"
    for (file in 0..7) {
      board[file] = back[file]
      board[8 + file] = 'P'
      board[48 + file] = 'p'
      board[56 + file] = back[file].lowercaseChar()
    }
    recordPosition()
  }

  fun applyMove(uci: String) {
    val from = square(uci.substring(0, 2))
    val to = square(uci.substring(2, 4))
    val piece = board[from]
    var captured = board[to]
    val fromFile = from % 8
    val toFile = to % 8
    val isWhite = piece.isUpperCase()

    if (piece.uppercaseChar() == 'P' && to == enPassant && captured == '.') {
      val captureSquare = to + if (isWhite) -8 else 8
      captured = board[captureSquare]
      board[captureSquare] = '.'
    }
    if (piece.uppercaseChar() == 'K' && kotlin.math.abs(toFile - fromFile) == 2) {
      if (toFile == 6) {
        board[from + 1] = board[from + 3]
        board[from + 3] = '.'
      } else {
        board[from - 1] = board[from - 4]
        board[from - 4] = '.'
      }
    }

    board[to] = if (uci.length >= 5 && uci[4].isLetter()) {
      if (isWhite) uci[4].uppercaseChar() else uci[4].lowercaseChar()
    } else piece
    board[from] = '.'

    fun removeRight(right: Char) { castling = castling.replace(right.toString(), "") }
    when (piece) {
      'K' -> { removeRight('K'); removeRight('Q') }
      'k' -> { removeRight('k'); removeRight('q') }
    }
    when (from) {
      0 -> removeRight('Q')
      7 -> removeRight('K')
      56 -> removeRight('q')
      63 -> removeRight('k')
    }
    when (to) {
      0 -> removeRight('Q')
      7 -> removeRight('K')
      56 -> removeRight('q')
      63 -> removeRight('k')
    }

    enPassant = if (piece.uppercaseChar() == 'P' && kotlin.math.abs(to - from) == 16) (from + to) / 2 else -1
    halfmoveClock = if (piece.uppercaseChar() == 'P' || captured != '.') 0 else halfmoveClock + 1
    whiteToMove = !whiteToMove
    recordPosition()
  }

  fun snapshot(): CharArray = board.copyOf()

  fun repetitionCount(): Int = repetitions[positionKey()] ?: 0

  fun isInCheck(white: Boolean): Boolean {
    val king = board.indexOf(if (white) 'K' else 'k')
    return king < 0 || isAttacked(king, !white)
  }

  private fun isAttacked(target: Int, byWhite: Boolean): Boolean {
    val file = target % 8
    val rank = target / 8
    val pawnRank = rank + if (byWhite) -1 else 1
    for (df in intArrayOf(-1, 1)) {
      val f = file + df
      if (f in 0..7 && pawnRank in 0..7 && board[pawnRank * 8 + f] == if (byWhite) 'P' else 'p') return true
    }
    val knightOffsets = arrayOf(
      intArrayOf(1, 2), intArrayOf(2, 1), intArrayOf(2, -1), intArrayOf(1, -2),
      intArrayOf(-1, -2), intArrayOf(-2, -1), intArrayOf(-2, 1), intArrayOf(-1, 2)
    )
    for (d in knightOffsets) {
      val f = file + d[0]
      val r = rank + d[1]
      if (f in 0..7 && r in 0..7 && board[r * 8 + f] == if (byWhite) 'N' else 'n') return true
    }
    val directions = arrayOf(
      intArrayOf(1, 0), intArrayOf(-1, 0), intArrayOf(0, 1), intArrayOf(0, -1),
      intArrayOf(1, 1), intArrayOf(1, -1), intArrayOf(-1, 1), intArrayOf(-1, -1)
    )
    for (i in directions.indices) {
      val d = directions[i]
      var f = file + d[0]
      var r = rank + d[1]
      var distance = 1
      while (f in 0..7 && r in 0..7) {
        val p = board[r * 8 + f]
        if (p != '.') {
          if (p.isUpperCase() == byWhite) {
            val kind = p.uppercaseChar()
            if (kind == 'Q' || (i < 4 && kind == 'R') || (i >= 4 && kind == 'B') ||
              (distance == 1 && kind == 'K')) return true
          }
          break
        }
        f += d[0]
        r += d[1]
        distance++
      }
    }
    return false
  }

  private fun recordPosition() {
    val key = positionKey()
    repetitions[key] = (repetitions[key] ?: 0) + 1
  }

  private fun positionKey(): String =
    board.concatToString() + (if (whiteToMove) " w " else " b ") +
      castling + " " + enPassant

  private fun square(text: String): Int =
    (text[1] - '1') * 8 + (text[0] - 'a')
}


private class ChessBoardView(context: android.content.Context) : View(context) {
  private val squarePaint = Paint(Paint.ANTI_ALIAS_FLAG)
  private val piecePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
    textAlign = Paint.Align.CENTER
    typeface = Typeface.create("serif", Typeface.NORMAL)
  }
  private val borderPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
    color = Color.rgb(65, 53, 42)
    style = Paint.Style.STROKE
    strokeWidth = 3f
  }
  private var position = CharArray(64) { '.' }
  private var lastFrom = -1
  private var lastTo = -1

  fun setPosition(board: CharArray, move: String?) {
    position = board.copyOf()
    lastFrom = if (move != null && move.length >= 4) square(move.substring(0, 2)) else -1
    lastTo = if (move != null && move.length >= 4) square(move.substring(2, 4)) else -1
    contentDescription = "Шахматная доска. Последний ход: ${move ?: "нет"}"
    invalidate()
  }

  override fun onDraw(canvas: Canvas) {
    super.onDraw(canvas)
    val size = minOf(width.toFloat(), height.toFloat())
    val left = (width - size) / 2f
    val top = (height - size) / 2f
    val cell = size / 8f
    val light = Color.rgb(238, 216, 181)
    val dark = Color.rgb(151, 105, 72)
    val highlight = Color.rgb(235, 205, 85)

    for (row in 0..7) {
      for (col in 0..7) {
        val index = (7 - row) * 8 + col
        val x = left + col * cell
        val y = top + row * cell
        squarePaint.color = if ((row + col) % 2 == 0) light else dark
        canvas.drawRect(x, y, x + cell, y + cell, squarePaint)

        if (index == lastFrom || index == lastTo) {
          squarePaint.color = Color.argb(105, Color.red(highlight), Color.green(highlight), Color.blue(highlight))
          canvas.drawRect(x, y, x + cell, y + cell, squarePaint)
        }

        val piece = position[index]
        if (piece != '.') {
          val glyph = when (piece) {
            'K' -> "♔"; 'Q' -> "♕"; 'R' -> "♖"; 'B' -> "♗"; 'N' -> "♘"; 'P' -> "♙"
            'k' -> "♚"; 'q' -> "♛"; 'r' -> "♜"; 'b' -> "♝"; 'n' -> "♞"; 'p' -> "♟"
            else -> ""
          }
          piecePaint.textSize = cell * 0.78f
          piecePaint.color = if (piece.isUpperCase()) Color.rgb(55, 48, 40) else Color.rgb(238, 236, 228)
          piecePaint.style = Paint.Style.STROKE
          piecePaint.strokeWidth = if (piece.isUpperCase()) 1.8f else 0.8f
          val metrics = piecePaint.fontMetrics
          val baseline = y + cell / 2f - (metrics.ascent + metrics.descent) / 2f
          canvas.drawText(glyph, x + cell / 2f, baseline, piecePaint)
          piecePaint.style = Paint.Style.FILL
          piecePaint.color = if (piece.isUpperCase()) Color.rgb(250, 248, 239) else Color.rgb(25, 24, 22)
          canvas.drawText(glyph, x + cell / 2f, baseline, piecePaint)
        }
      }
    }
    canvas.drawRect(left, top, left + size, top + size, borderPaint)
  }

  private fun square(text: String): Int = (text[1] - '1') * 8 + (text[0] - 'a')
}
}{engineIds[name]}", 0)
    draws = prefs.getInt("draws", 0)
    buildUi()
    showScore()
  }

  private fun buildUi() {
    val root = LinearLayout(this).apply {
      orientation = LinearLayout.VERTICAL
      setPadding(dp(16), dp(20), dp(16), dp(14))
      setBackgroundColor(Color.rgb(245, 242, 234))
    }
    root.addView(TextView(this).apply {
      text = "777 Chess Battle"
      textSize = 26f
      typeface = Typeface.DEFAULT_BOLD
      setTextColor(Color.rgb(35, 38, 42))
    })
    root.addView(TextView(this).apply {
      text = "Автоматический матч: 777ChessEngine против Stockfish 19"
      textSize = 15f
      setTextColor(Color.rgb(65, 68, 72))
      setPadding(0, dp(7), 0, dp(12))
    })

    scoreView = TextView(this).apply {
      textSize = 16f
      typeface = Typeface.DEFAULT_BOLD
      setTextColor(Color.rgb(35, 38, 42))
      setPadding(dp(10), dp(10), dp(10), dp(10))
      setBackgroundColor(Color.rgb(232, 225, 211))
    }
    root.addView(scoreView)

    boardView = ChessBoardView(this)
    boardView.setPosition(ChessPosition().snapshot(), null)
    root.addView(boardView, LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, dp(340)))

    status = TextView(this).apply {
      text = "Готов к матчу. Будут сыграны две партии — по одной каждым цветом."
      textSize = 14f
      setTextColor(Color.rgb(45, 48, 52))
      setPadding(0, dp(12), 0, dp(10))
    }
    root.addView(status)

    val buttons = LinearLayout(this).apply { orientation = LinearLayout.HORIZONTAL }
    startButton = Button(this).apply {
      text = "Начать матч"
      layoutParams = LinearLayout.LayoutParams(0, dp(52), 1f)
      setOnClickListener { startMatch() }
    }
    stopButton = Button(this).apply {
      text = "Остановить"
      isEnabled = false
      layoutParams = LinearLayout.LayoutParams(0, dp(52), 1f)
      setOnClickListener { stopMatch() }
    }
    buttons.addView(startButton)
    buttons.addView(stopButton)
    root.addView(buttons)

    root.addView(TextView(this).apply {
      text = "ХОД ПАРТИЙ"
      textSize = 13f
      typeface = Typeface.DEFAULT_BOLD
      setTextColor(Color.rgb(75, 75, 75))
      setPadding(0, dp(12), 0, dp(6))
    })

    val scroll = ScrollView(this).apply {
      isFillViewport = true
      setBackgroundColor(Color.WHITE)
    }
    logView = TextView(this).apply {
      text = "Здесь появятся ходы и результаты."
      textSize = 14f
      typeface = Typeface.MONOSPACE
      setTextColor(Color.rgb(35, 38, 42))
      setPadding(dp(10), dp(10), dp(10), dp(10))
      gravity = Gravity.TOP
    }
    scroll.addView(logView)
    root.addView(scroll, LinearLayout.LayoutParams(
      LinearLayout.LayoutParams.MATCH_PARENT, 0, 1f
    ))

    root.addView(Button(this).apply {
      text = "Лицензия и сведения"
      setOnClickListener { showLicenses() }
    })
    setContentView(root)
  }

  private fun startMatch() {
    if (matchThread?.isAlive == true) return
    stopRequested.set(false)
    startButton.isEnabled = false
    stopButton.isEnabled = true
    logView.text = ""
    status.text = "Запускаю оба шахматных движка…"
    matchThread = Thread { runMatch() }.apply {
      name = "777-chess-battle"
      start()
    }
  }

  private fun stopMatch() {
    stopRequested.set(true)
    status.text = "Останавливаю матч…"
    stopButton.isEnabled = false
  }

  private fun runMatch() {
    var series777 = 0
    var seriesStockfish = 0
    var seriesDraws = 0
    var completed = 0
    var errorMessage: String? = null

    try {
      for (gameIndex in 0 until 2) {
        if (stopRequested.get()) break
        val whiteIs777 = gameIndex == 0
        val whiteName = if (whiteIs777) "777ChessEngine" else "Stockfish 19"
        val blackName = if (whiteIs777) "Stockfish 19" else "777ChessEngine"
        appendLog("\nПАРТИЯ ${gameIndex + 1}/2 — белые: $whiteName; чёрные: $blackName\n")

        val engine777 = UciEngine(this, "lib777engine.so", stopRequested)
        val stockfish = UciEngine(this, "libstockfish.so", stopRequested)
        try {
          engine777.start()
          stockfish.start()
          engine777.newGame()
          stockfish.newGame()

          val moves = mutableListOf<String>()
          val position = ChessPosition()
          updateBoard(position.snapshot(), null)
          var resultText = "Партия остановлена"
          var result777 = 0

          for (ply in 0 until 200) {
            if (stopRequested.get()) break
            val whiteToMove = position.whiteToMove
            val is777Turn = if (whiteToMove) whiteIs777 else !whiteIs777
            val active = if (is777Turn) engine777 else stockfish
            val move = active.bestMove(moves, 5)

            if (move == "0000" || move == "(none)" || move.length < 4) {
              if (position.isInCheck(whiteToMove)) {
                val winnerIs777 = !is777Turn
                result777 = if (winnerIs777) 1 else -1
                resultText = if (winnerIs777) "Мат! Победа 777ChessEngine" else "Мат! Победа Stockfish 19"
              } else {
                resultText = "Пат — ничья"
              }
              break
            }

            position.applyMove(move)
            moves.add(move)
            updateBoard(position.snapshot(), move)
            if (position.halfmoveClock >= 100 || position.repetitionCount() >= 3) {
              resultText = if (position.halfmoveClock >= 100) "Правило 50 ходов — ничья" else "Троекратное повторение — ничья"
              break
            }
            if (ply == 199) resultText = "Достигнут лимит ходов — ничья"

            val moveNumber = (ply / 2) + 1
            val prefix = if (ply % 2 == 0) "$moveNumber. " else ""
            appendLog(prefix + move + if (ply % 2 == 1) "\n" else " ")
            updateStatus("Партия ${gameIndex + 1}/2 · ход $moveNumber · глубина 5")
          }

          if (stopRequested.get()) break
          completed++
          when {
            result777 > 0 -> { series777++; wins777++ }
            result777 < 0 -> { seriesStockfish++; winsStockfish++ }
            else -> { seriesDraws++; draws++ }
          }
          prefs.edit()
            .putInt("wins_777", wins777)
            .putInt("wins_stockfish", winsStockfish)
            .putInt("draws", draws)
            .apply()
          appendLog("\n$resultText\n")
          appendLog("Итог партии: 777ChessEngine ${if (result777 > 0) "1" else if (result777 < 0) "0" else "½"} : ${if (result777 < 0) "1" else if (result777 > 0) "0" else "½"} Stockfish\n")
        } finally {
          engine777.close()
          stockfish.close()
        }
      }
    } catch (error: Exception) {
      if (!stopRequested.get()) errorMessage = error.message ?: error.javaClass.simpleName
    }

    runOnUiThread {
      startButton.isEnabled = true
      stopButton.isEnabled = false
      status.text = when {
        errorMessage != null -> "Ошибка запуска или работы движка: $errorMessage"
        stopRequested.get() -> "Матч остановлен. Завершено партий: $completed."
        else -> "Матч завершён: 777ChessEngine $series777 — $seriesDraws — $seriesStockfish Stockfish."
      }
      showScore()
    }
  }

  private fun appendLog(line: String) {
    runOnUiThread {
      logView.append(line)
    }
  }

  private fun updateStatus(message: String) {
    runOnUiThread { status.text = message }
  }

  private fun updateBoard(position: CharArray, lastMove: String?) {
    runOnUiThread { boardView.setPosition(position, lastMove) }
  }

  private fun showScore() {
    if (!::scoreView.isInitialized) return
    scoreView.text = "Общий счёт\n777ChessEngine: $wins777 побед · ничьих: $draws · Stockfish 19: $winsStockfish побед"
  }

  private fun showLicenses() {
    val license = try {
      assets.open("third_party/stockfish/Copying.txt").bufferedReader().use { it.readText() }
    } catch (_: Exception) {
      "Полный текст GPL-3.0 приложен к исходному архиву сборки."
    }
    AlertDialog.Builder(this)
      .setTitle("Stockfish 19 — GPL-3.0")
      .setMessage("Stockfish — отдельный UCI-движок проекта official-stockfish/Stockfish.\n\n" +
        "Соответствующий исходный код и нейросетевая сеть включены в отдельный архив исходников GitHub Actions.\n\n" +
        license.take(7000))
      .setPositiveButton("Закрыть", null)
      .show()
  }

  override fun onDestroy() {
    stopRequested.set(true)
    super.onDestroy()
  }

  private fun dp(value: Int): Int =
    (value * resources.displayMetrics.density + 0.5f).toInt()
}

private class UciEngine(
  private val activity: Activity,
  private val binaryName: String,
  private val stopRequested: AtomicBoolean
) {
  private var process: Process? = null
  private var writer: BufferedWriter? = null
  private val lines = LinkedBlockingQueue<String>()
  @Volatile private var readerThread: Thread? = null

  fun start() {
    checkRunning()
    val executable = File(activity.applicationInfo.nativeLibraryDir, binaryName)
    if (!executable.exists()) throw IllegalStateException("Не найден файл движка: $binaryName")
    if (!executable.canExecute()) throw IllegalStateException("Android не разрешил запуск $binaryName")
    process = ProcessBuilder(executable.absolutePath)
      .directory(activity.filesDir)
      .redirectErrorStream(true)
      .start()
    writer = BufferedWriter(OutputStreamWriter(process!!.outputStream))
    readerThread = Thread {
      try {
        BufferedReader(InputStreamReader(process!!.inputStream)).use { reader ->
          while (true) {
            val line = reader.readLine() ?: break
            lines.offer(line)
          }
        }
      } catch (_: Exception) { }
    }.apply {
      name = "uci-reader-$binaryName"
      isDaemon = true
      start()
    }
    send("uci")
    awaitLine("uciok", 30)
    send("isready")
    awaitLine("readyok", 30)
  }

  fun newGame() {
    send("ucinewgame")
    send("isready")
    awaitLine("readyok", 30)
  }

  fun bestMove(moves: List<String>, depth: Int): String {
    checkRunning()
    val position = if (moves.isEmpty()) "position startpos" else "position startpos moves ${moves.joinToString(" ")}"
    send(position)
    send("go depth $depth")
    val deadline = System.nanoTime() + TimeUnit.SECONDS.toNanos(90)
    while (System.nanoTime() < deadline) {
      checkRunning()
      val line = lines.poll(150, TimeUnit.MILLISECONDS) ?: continue
      if (line.startsWith("bestmove ")) return line.substringAfter("bestmove ").trim().substringBefore(' ')
    }
    throw IllegalStateException("$binaryName не ответил за 90 секунд")
  }

  private fun awaitLine(prefix: String, timeoutSeconds: Long) {
    val deadline = System.nanoTime() + TimeUnit.SECONDS.toNanos(timeoutSeconds)
    while (System.nanoTime() < deadline) {
      checkRunning()
      val line = lines.poll(150, TimeUnit.MILLISECONDS) ?: continue
      if (line.startsWith(prefix)) return
    }
    throw IllegalStateException("Тайм-аут ожидания $prefix от $binaryName")
  }

  private fun send(command: String) {
    checkRunning()
    writer?.apply {
      write(command)
      newLine()
      flush()
    } ?: throw IllegalStateException("Канал UCI не открыт: $binaryName")
  }

  private fun checkRunning() {
    if (stopRequested.get()) throw InterruptedException("Матч остановлен")
    if (process != null && process?.isAlive == false) {
      throw IllegalStateException("$binaryName неожиданно завершился")
    }
  }

  fun close() {
    try { writer?.write("quit\n"); writer?.flush() } catch (_: Exception) { }
    try { process?.destroy() } catch (_: Exception) { }
    try {
      if (process?.isAlive == true) process?.destroyForcibly()
    } catch (_: Exception) { }
    try { writer?.close() } catch (_: Exception) { }
    process = null
    writer = null
  }
}

private class ChessPosition {
  private val board = CharArray(64) { '.' }
  var whiteToMove = true
    private set
  var halfmoveClock = 0
    private set
  private var castling = "KQkq"
  private var enPassant = -1
  private val repetitions = mutableMapOf<String, Int>()

  init {
    val back = "RNBQKBNR"
    for (file in 0..7) {
      board[file] = back[file]
      board[8 + file] = 'P'
      board[48 + file] = 'p'
      board[56 + file] = back[file].lowercaseChar()
    }
    recordPosition()
  }

  fun applyMove(uci: String) {
    val from = square(uci.substring(0, 2))
    val to = square(uci.substring(2, 4))
    val piece = board[from]
    var captured = board[to]
    val fromFile = from % 8
    val toFile = to % 8
    val isWhite = piece.isUpperCase()

    if (piece.uppercaseChar() == 'P' && to == enPassant && captured == '.') {
      val captureSquare = to + if (isWhite) -8 else 8
      captured = board[captureSquare]
      board[captureSquare] = '.'
    }
    if (piece.uppercaseChar() == 'K' && kotlin.math.abs(toFile - fromFile) == 2) {
      if (toFile == 6) {
        board[from + 1] = board[from + 3]
        board[from + 3] = '.'
      } else {
        board[from - 1] = board[from - 4]
        board[from - 4] = '.'
      }
    }

    board[to] = if (uci.length >= 5 && uci[4].isLetter()) {
      if (isWhite) uci[4].uppercaseChar() else uci[4].lowercaseChar()
    } else piece
    board[from] = '.'

    fun removeRight(right: Char) { castling = castling.replace(right.toString(), "") }
    when (piece) {
      'K' -> { removeRight('K'); removeRight('Q') }
      'k' -> { removeRight('k'); removeRight('q') }
    }
    when (from) {
      0 -> removeRight('Q')
      7 -> removeRight('K')
      56 -> removeRight('q')
      63 -> removeRight('k')
    }
    when (to) {
      0 -> removeRight('Q')
      7 -> removeRight('K')
      56 -> removeRight('q')
      63 -> removeRight('k')
    }

    enPassant = if (piece.uppercaseChar() == 'P' && kotlin.math.abs(to - from) == 16) (from + to) / 2 else -1
    halfmoveClock = if (piece.uppercaseChar() == 'P' || captured != '.') 0 else halfmoveClock + 1
    whiteToMove = !whiteToMove
    recordPosition()
  }

  fun snapshot(): CharArray = board.copyOf()

  fun repetitionCount(): Int = repetitions[positionKey()] ?: 0

  fun isInCheck(white: Boolean): Boolean {
    val king = board.indexOf(if (white) 'K' else 'k')
    return king < 0 || isAttacked(king, !white)
  }

  private fun isAttacked(target: Int, byWhite: Boolean): Boolean {
    val file = target % 8
    val rank = target / 8
    val pawnRank = rank + if (byWhite) -1 else 1
    for (df in intArrayOf(-1, 1)) {
      val f = file + df
      if (f in 0..7 && pawnRank in 0..7 && board[pawnRank * 8 + f] == if (byWhite) 'P' else 'p') return true
    }
    val knightOffsets = arrayOf(
      intArrayOf(1, 2), intArrayOf(2, 1), intArrayOf(2, -1), intArrayOf(1, -2),
      intArrayOf(-1, -2), intArrayOf(-2, -1), intArrayOf(-2, 1), intArrayOf(-1, 2)
    )
    for (d in knightOffsets) {
      val f = file + d[0]
      val r = rank + d[1]
      if (f in 0..7 && r in 0..7 && board[r * 8 + f] == if (byWhite) 'N' else 'n') return true
    }
    val directions = arrayOf(
      intArrayOf(1, 0), intArrayOf(-1, 0), intArrayOf(0, 1), intArrayOf(0, -1),
      intArrayOf(1, 1), intArrayOf(1, -1), intArrayOf(-1, 1), intArrayOf(-1, -1)
    )
    for (i in directions.indices) {
      val d = directions[i]
      var f = file + d[0]
      var r = rank + d[1]
      var distance = 1
      while (f in 0..7 && r in 0..7) {
        val p = board[r * 8 + f]
        if (p != '.') {
          if (p.isUpperCase() == byWhite) {
            val kind = p.uppercaseChar()
            if (kind == 'Q' || (i < 4 && kind == 'R') || (i >= 4 && kind == 'B') ||
              (distance == 1 && kind == 'K')) return true
          }
          break
        }
        f += d[0]
        r += d[1]
        distance++
      }
    }
    return false
  }

  private fun recordPosition() {
    val key = positionKey()
    repetitions[key] = (repetitions[key] ?: 0) + 1
  }

  private fun positionKey(): String =
    board.concatToString() + (if (whiteToMove) " w " else " b ") +
      castling + " " + enPassant

  private fun square(text: String): Int =
    (text[1] - '1') * 8 + (text[0] - 'a')
}


private class ChessBoardView(context: android.content.Context) : View(context) {
  private val squarePaint = Paint(Paint.ANTI_ALIAS_FLAG)
  private val piecePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
    textAlign = Paint.Align.CENTER
    typeface = Typeface.create("serif", Typeface.NORMAL)
  }
  private val borderPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
    color = Color.rgb(65, 53, 42)
    style = Paint.Style.STROKE
    strokeWidth = 3f
  }
  private var position = CharArray(64) { '.' }
  private var lastFrom = -1
  private var lastTo = -1

  fun setPosition(board: CharArray, move: String?) {
    position = board.copyOf()
    lastFrom = if (move != null && move.length >= 4) square(move.substring(0, 2)) else -1
    lastTo = if (move != null && move.length >= 4) square(move.substring(2, 4)) else -1
    contentDescription = "Шахматная доска. Последний ход: ${move ?: "нет"}"
    invalidate()
  }

  override fun onDraw(canvas: Canvas) {
    super.onDraw(canvas)
    val size = minOf(width.toFloat(), height.toFloat())
    val left = (width - size) / 2f
    val top = (height - size) / 2f
    val cell = size / 8f
    val light = Color.rgb(238, 216, 181)
    val dark = Color.rgb(151, 105, 72)
    val highlight = Color.rgb(235, 205, 85)

    for (row in 0..7) {
      for (col in 0..7) {
        val index = (7 - row) * 8 + col
        val x = left + col * cell
        val y = top + row * cell
        squarePaint.color = if ((row + col) % 2 == 0) light else dark
        canvas.drawRect(x, y, x + cell, y + cell, squarePaint)

        if (index == lastFrom || index == lastTo) {
          squarePaint.color = Color.argb(105, Color.red(highlight), Color.green(highlight), Color.blue(highlight))
          canvas.drawRect(x, y, x + cell, y + cell, squarePaint)
        }

        val piece = position[index]
        if (piece != '.') {
          val glyph = when (piece) {
            'K' -> "♔"; 'Q' -> "♕"; 'R' -> "♖"; 'B' -> "♗"; 'N' -> "♘"; 'P' -> "♙"
            'k' -> "♚"; 'q' -> "♛"; 'r' -> "♜"; 'b' -> "♝"; 'n' -> "♞"; 'p' -> "♟"
            else -> ""
          }
          piecePaint.textSize = cell * 0.78f
          piecePaint.color = if (piece.isUpperCase()) Color.rgb(55, 48, 40) else Color.rgb(238, 236, 228)
          piecePaint.style = Paint.Style.STROKE
          piecePaint.strokeWidth = if (piece.isUpperCase()) 1.8f else 0.8f
          val metrics = piecePaint.fontMetrics
          val baseline = y + cell / 2f - (metrics.ascent + metrics.descent) / 2f
          canvas.drawText(glyph, x + cell / 2f, baseline, piecePaint)
          piecePaint.style = Paint.Style.FILL
          piecePaint.color = if (piece.isUpperCase()) Color.rgb(250, 248, 239) else Color.rgb(25, 24, 22)
          canvas.drawText(glyph, x + cell / 2f, baseline, piecePaint)
        }
      }
    }
    canvas.drawRect(left, top, left + size, top + size, borderPaint)
  }

  private fun square(text: String): Int = (text[1] - '1') * 8 + (text[0] - 'a')
}
}opponentName"
              } else {
                resultText = "Пат — ничья"
              }
              break
            }

            position.applyMove(move)
            moves.add(move)
            updateBoard(position.snapshot(), move)
            if (position.halfmoveClock >= 100 || position.repetitionCount() >= 3) {
              resultText = if (position.halfmoveClock >= 100) "Правило 50 ходов — ничья" else "Троекратное повторение — ничья"
              break
            }
            if (ply == 199) resultText = "Достигнут лимит ходов — ничья"

            val moveNumber = (ply / 2) + 1
            val prefix = if (ply % 2 == 0) "$moveNumber. " else ""
            appendLog(prefix + move + if (ply % 2 == 1) "\n" else " ")
            updateStatus("Партия ${gameIndex + 1}/2 · ход $moveNumber · глубина 5")
          }

          if (stopRequested.get()) break
          completed++
          when {
            result777 > 0 -> { series777++; wins777++ }
            result777 < 0 -> { seriesStockfish++; winsStockfish++ }
            else -> { seriesDraws++; draws++ }
          }
          prefs.edit()
            .putInt("wins_777", wins777)
            .putInt("wins_stockfish", winsStockfish)
            .putInt("draws", draws)
            .apply()
          appendLog("\n$resultText\n")
          appendLog("Итог партии: 777ChessEngine ${if (result777 > 0) "1" else if (result777 < 0) "0" else "½"} : ${if (result777 < 0) "1" else if (result777 > 0) "0" else "½"} Stockfish\n")
        } finally {
          engine777.close()
          stockfish.close()
        }
      }
    } catch (error: Exception) {
      if (!stopRequested.get()) errorMessage = error.message ?: error.javaClass.simpleName
    }

    runOnUiThread {
      startButton.isEnabled = true
      stopButton.isEnabled = false
      status.text = when {
        errorMessage != null -> "Ошибка запуска или работы движка: $errorMessage"
        stopRequested.get() -> "Матч остановлен. Завершено партий: $completed."
        else -> "Матч завершён: 777ChessEngine $series777 — $seriesDraws — $seriesStockfish Stockfish."
      }
      showScore()
    }
  }

  private fun appendLog(line: String) {
    runOnUiThread {
      logView.append(line)
    }
  }

  private fun updateStatus(message: String) {
    runOnUiThread { status.text = message }
  }

  private fun updateBoard(position: CharArray, lastMove: String?) {
    runOnUiThread { boardView.setPosition(position, lastMove) }
  }

  private fun showScore() {
    if (!::scoreView.isInitialized) return
    scoreView.text = "Общий счёт\n777ChessEngine: $wins777 побед · ничьих: $draws · Stockfish 19: $winsStockfish побед"
  }

  private fun showLicenses() {
    val license = try {
      assets.open("third_party/stockfish/Copying.txt").bufferedReader().use { it.readText() }
    } catch (_: Exception) {
      "Полный текст GPL-3.0 приложен к исходному архиву сборки."
    }
    AlertDialog.Builder(this)
      .setTitle("Stockfish 19 — GPL-3.0")
      .setMessage("Stockfish — отдельный UCI-движок проекта official-stockfish/Stockfish.\n\n" +
        "Соответствующий исходный код и нейросетевая сеть включены в отдельный архив исходников GitHub Actions.\n\n" +
        license.take(7000))
      .setPositiveButton("Закрыть", null)
      .show()
  }

  override fun onDestroy() {
    stopRequested.set(true)
    super.onDestroy()
  }

  private fun dp(value: Int): Int =
    (value * resources.displayMetrics.density + 0.5f).toInt()
}

private class UciEngine(
  private val activity: Activity,
  private val binaryName: String,
  private val stopRequested: AtomicBoolean
) {
  private var process: Process? = null
  private var writer: BufferedWriter? = null
  private val lines = LinkedBlockingQueue<String>()
  @Volatile private var readerThread: Thread? = null

  fun start() {
    checkRunning()
    val executable = File(activity.applicationInfo.nativeLibraryDir, binaryName)
    if (!executable.exists()) throw IllegalStateException("Не найден файл движка: $binaryName")
    if (!executable.canExecute()) throw IllegalStateException("Android не разрешил запуск $binaryName")
    process = ProcessBuilder(executable.absolutePath)
      .directory(activity.filesDir)
      .redirectErrorStream(true)
      .start()
    writer = BufferedWriter(OutputStreamWriter(process!!.outputStream))
    readerThread = Thread {
      try {
        BufferedReader(InputStreamReader(process!!.inputStream)).use { reader ->
          while (true) {
            val line = reader.readLine() ?: break
            lines.offer(line)
          }
        }
      } catch (_: Exception) { }
    }.apply {
      name = "uci-reader-$binaryName"
      isDaemon = true
      start()
    }
    send("uci")
    awaitLine("uciok", 30)
    send("isready")
    awaitLine("readyok", 30)
  }

  fun newGame() {
    send("ucinewgame")
    send("isready")
    awaitLine("readyok", 30)
  }

  fun bestMove(moves: List<String>, depth: Int): String {
    checkRunning()
    val position = if (moves.isEmpty()) "position startpos" else "position startpos moves ${moves.joinToString(" ")}"
    send(position)
    send("go depth $depth")
    val deadline = System.nanoTime() + TimeUnit.SECONDS.toNanos(90)
    while (System.nanoTime() < deadline) {
      checkRunning()
      val line = lines.poll(150, TimeUnit.MILLISECONDS) ?: continue
      if (line.startsWith("bestmove ")) return line.substringAfter("bestmove ").trim().substringBefore(' ')
    }
    throw IllegalStateException("$binaryName не ответил за 90 секунд")
  }

  private fun awaitLine(prefix: String, timeoutSeconds: Long) {
    val deadline = System.nanoTime() + TimeUnit.SECONDS.toNanos(timeoutSeconds)
    while (System.nanoTime() < deadline) {
      checkRunning()
      val line = lines.poll(150, TimeUnit.MILLISECONDS) ?: continue
      if (line.startsWith(prefix)) return
    }
    throw IllegalStateException("Тайм-аут ожидания $prefix от $binaryName")
  }

  private fun send(command: String) {
    checkRunning()
    writer?.apply {
      write(command)
      newLine()
      flush()
    } ?: throw IllegalStateException("Канал UCI не открыт: $binaryName")
  }

  private fun checkRunning() {
    if (stopRequested.get()) throw InterruptedException("Матч остановлен")
    if (process != null && process?.isAlive == false) {
      throw IllegalStateException("$binaryName неожиданно завершился")
    }
  }

  fun close() {
    try { writer?.write("quit\n"); writer?.flush() } catch (_: Exception) { }
    try { process?.destroy() } catch (_: Exception) { }
    try {
      if (process?.isAlive == true) process?.destroyForcibly()
    } catch (_: Exception) { }
    try { writer?.close() } catch (_: Exception) { }
    process = null
    writer = null
  }
}

private class ChessPosition {
  private val board = CharArray(64) { '.' }
  var whiteToMove = true
    private set
  var halfmoveClock = 0
    private set
  private var castling = "KQkq"
  private var enPassant = -1
  private val repetitions = mutableMapOf<String, Int>()

  init {
    val back = "RNBQKBNR"
    for (file in 0..7) {
      board[file] = back[file]
      board[8 + file] = 'P'
      board[48 + file] = 'p'
      board[56 + file] = back[file].lowercaseChar()
    }
    recordPosition()
  }

  fun applyMove(uci: String) {
    val from = square(uci.substring(0, 2))
    val to = square(uci.substring(2, 4))
    val piece = board[from]
    var captured = board[to]
    val fromFile = from % 8
    val toFile = to % 8
    val isWhite = piece.isUpperCase()

    if (piece.uppercaseChar() == 'P' && to == enPassant && captured == '.') {
      val captureSquare = to + if (isWhite) -8 else 8
      captured = board[captureSquare]
      board[captureSquare] = '.'
    }
    if (piece.uppercaseChar() == 'K' && kotlin.math.abs(toFile - fromFile) == 2) {
      if (toFile == 6) {
        board[from + 1] = board[from + 3]
        board[from + 3] = '.'
      } else {
        board[from - 1] = board[from - 4]
        board[from - 4] = '.'
      }
    }

    board[to] = if (uci.length >= 5 && uci[4].isLetter()) {
      if (isWhite) uci[4].uppercaseChar() else uci[4].lowercaseChar()
    } else piece
    board[from] = '.'

    fun removeRight(right: Char) { castling = castling.replace(right.toString(), "") }
    when (piece) {
      'K' -> { removeRight('K'); removeRight('Q') }
      'k' -> { removeRight('k'); removeRight('q') }
    }
    when (from) {
      0 -> removeRight('Q')
      7 -> removeRight('K')
      56 -> removeRight('q')
      63 -> removeRight('k')
    }
    when (to) {
      0 -> removeRight('Q')
      7 -> removeRight('K')
      56 -> removeRight('q')
      63 -> removeRight('k')
    }

    enPassant = if (piece.uppercaseChar() == 'P' && kotlin.math.abs(to - from) == 16) (from + to) / 2 else -1
    halfmoveClock = if (piece.uppercaseChar() == 'P' || captured != '.') 0 else halfmoveClock + 1
    whiteToMove = !whiteToMove
    recordPosition()
  }

  fun snapshot(): CharArray = board.copyOf()

  fun repetitionCount(): Int = repetitions[positionKey()] ?: 0

  fun isInCheck(white: Boolean): Boolean {
    val king = board.indexOf(if (white) 'K' else 'k')
    return king < 0 || isAttacked(king, !white)
  }

  private fun isAttacked(target: Int, byWhite: Boolean): Boolean {
    val file = target % 8
    val rank = target / 8
    val pawnRank = rank + if (byWhite) -1 else 1
    for (df in intArrayOf(-1, 1)) {
      val f = file + df
      if (f in 0..7 && pawnRank in 0..7 && board[pawnRank * 8 + f] == if (byWhite) 'P' else 'p') return true
    }
    val knightOffsets = arrayOf(
      intArrayOf(1, 2), intArrayOf(2, 1), intArrayOf(2, -1), intArrayOf(1, -2),
      intArrayOf(-1, -2), intArrayOf(-2, -1), intArrayOf(-2, 1), intArrayOf(-1, 2)
    )
    for (d in knightOffsets) {
      val f = file + d[0]
      val r = rank + d[1]
      if (f in 0..7 && r in 0..7 && board[r * 8 + f] == if (byWhite) 'N' else 'n') return true
    }
    val directions = arrayOf(
      intArrayOf(1, 0), intArrayOf(-1, 0), intArrayOf(0, 1), intArrayOf(0, -1),
      intArrayOf(1, 1), intArrayOf(1, -1), intArrayOf(-1, 1), intArrayOf(-1, -1)
    )
    for (i in directions.indices) {
      val d = directions[i]
      var f = file + d[0]
      var r = rank + d[1]
      var distance = 1
      while (f in 0..7 && r in 0..7) {
        val p = board[r * 8 + f]
        if (p != '.') {
          if (p.isUpperCase() == byWhite) {
            val kind = p.uppercaseChar()
            if (kind == 'Q' || (i < 4 && kind == 'R') || (i >= 4 && kind == 'B') ||
              (distance == 1 && kind == 'K')) return true
          }
          break
        }
        f += d[0]
        r += d[1]
        distance++
      }
    }
    return false
  }

  private fun recordPosition() {
    val key = positionKey()
    repetitions[key] = (repetitions[key] ?: 0) + 1
  }

  private fun positionKey(): String =
    board.concatToString() + (if (whiteToMove) " w " else " b ") +
      castling + " " + enPassant

  private fun square(text: String): Int =
    (text[1] - '1') * 8 + (text[0] - 'a')
}


private class ChessBoardView(context: android.content.Context) : View(context) {
  private val squarePaint = Paint(Paint.ANTI_ALIAS_FLAG)
  private val piecePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
    textAlign = Paint.Align.CENTER
    typeface = Typeface.create("serif", Typeface.NORMAL)
  }
  private val borderPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
    color = Color.rgb(65, 53, 42)
    style = Paint.Style.STROKE
    strokeWidth = 3f
  }
  private var position = CharArray(64) { '.' }
  private var lastFrom = -1
  private var lastTo = -1

  fun setPosition(board: CharArray, move: String?) {
    position = board.copyOf()
    lastFrom = if (move != null && move.length >= 4) square(move.substring(0, 2)) else -1
    lastTo = if (move != null && move.length >= 4) square(move.substring(2, 4)) else -1
    contentDescription = "Шахматная доска. Последний ход: ${move ?: "нет"}"
    invalidate()
  }

  override fun onDraw(canvas: Canvas) {
    super.onDraw(canvas)
    val size = minOf(width.toFloat(), height.toFloat())
    val left = (width - size) / 2f
    val top = (height - size) / 2f
    val cell = size / 8f
    val light = Color.rgb(238, 216, 181)
    val dark = Color.rgb(151, 105, 72)
    val highlight = Color.rgb(235, 205, 85)

    for (row in 0..7) {
      for (col in 0..7) {
        val index = (7 - row) * 8 + col
        val x = left + col * cell
        val y = top + row * cell
        squarePaint.color = if ((row + col) % 2 == 0) light else dark
        canvas.drawRect(x, y, x + cell, y + cell, squarePaint)

        if (index == lastFrom || index == lastTo) {
          squarePaint.color = Color.argb(105, Color.red(highlight), Color.green(highlight), Color.blue(highlight))
          canvas.drawRect(x, y, x + cell, y + cell, squarePaint)
        }

        val piece = position[index]
        if (piece != '.') {
          val glyph = when (piece) {
            'K' -> "♔"; 'Q' -> "♕"; 'R' -> "♖"; 'B' -> "♗"; 'N' -> "♘"; 'P' -> "♙"
            'k' -> "♚"; 'q' -> "♛"; 'r' -> "♜"; 'b' -> "♝"; 'n' -> "♞"; 'p' -> "♟"
            else -> ""
          }
          piecePaint.textSize = cell * 0.78f
          piecePaint.color = if (piece.isUpperCase()) Color.rgb(55, 48, 40) else Color.rgb(238, 236, 228)
          piecePaint.style = Paint.Style.STROKE
          piecePaint.strokeWidth = if (piece.isUpperCase()) 1.8f else 0.8f
          val metrics = piecePaint.fontMetrics
          val baseline = y + cell / 2f - (metrics.ascent + metrics.descent) / 2f
          canvas.drawText(glyph, x + cell / 2f, baseline, piecePaint)
          piecePaint.style = Paint.Style.FILL
          piecePaint.color = if (piece.isUpperCase()) Color.rgb(250, 248, 239) else Color.rgb(25, 24, 22)
          canvas.drawText(glyph, x + cell / 2f, baseline, piecePaint)
        }
      }
    }
    canvas.drawRect(left, top, left + size, top + size, borderPaint)
  }

  private fun square(text: String): Int = (text[1] - '1') * 8 + (text[0] - 'a')
}
}{engineIds[name]}", 0)
    draws = prefs.getInt("draws", 0)
    buildUi()
    showScore()
  }

  private fun buildUi() {
    val root = LinearLayout(this).apply {
      orientation = LinearLayout.VERTICAL
      setPadding(dp(16), dp(20), dp(16), dp(14))
      setBackgroundColor(Color.rgb(245, 242, 234))
    }
    root.addView(TextView(this).apply {
      text = "777 Chess Battle"
      textSize = 26f
      typeface = Typeface.DEFAULT_BOLD
      setTextColor(Color.rgb(35, 38, 42))
    })
    root.addView(TextView(this).apply {
      text = "Автоматический матч: 777ChessEngine против Stockfish 19"
      textSize = 15f
      setTextColor(Color.rgb(65, 68, 72))
      setPadding(0, dp(7), 0, dp(12))
    })

    scoreView = TextView(this).apply {
      textSize = 16f
      typeface = Typeface.DEFAULT_BOLD
      setTextColor(Color.rgb(35, 38, 42))
      setPadding(dp(10), dp(10), dp(10), dp(10))
      setBackgroundColor(Color.rgb(232, 225, 211))
    }
    root.addView(scoreView)

    boardView = ChessBoardView(this)
    boardView.setPosition(ChessPosition().snapshot(), null)
    root.addView(boardView, LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, dp(340)))

    status = TextView(this).apply {
      text = "Готов к матчу. Будут сыграны две партии — по одной каждым цветом."
      textSize = 14f
      setTextColor(Color.rgb(45, 48, 52))
      setPadding(0, dp(12), 0, dp(10))
    }
    root.addView(status)

    val buttons = LinearLayout(this).apply { orientation = LinearLayout.HORIZONTAL }
    startButton = Button(this).apply {
      text = "Начать матч"
      layoutParams = LinearLayout.LayoutParams(0, dp(52), 1f)
      setOnClickListener { startMatch() }
    }
    stopButton = Button(this).apply {
      text = "Остановить"
      isEnabled = false
      layoutParams = LinearLayout.LayoutParams(0, dp(52), 1f)
      setOnClickListener { stopMatch() }
    }
    buttons.addView(startButton)
    buttons.addView(stopButton)
    root.addView(buttons)

    root.addView(TextView(this).apply {
      text = "ХОД ПАРТИЙ"
      textSize = 13f
      typeface = Typeface.DEFAULT_BOLD
      setTextColor(Color.rgb(75, 75, 75))
      setPadding(0, dp(12), 0, dp(6))
    })

    val scroll = ScrollView(this).apply {
      isFillViewport = true
      setBackgroundColor(Color.WHITE)
    }
    logView = TextView(this).apply {
      text = "Здесь появятся ходы и результаты."
      textSize = 14f
      typeface = Typeface.MONOSPACE
      setTextColor(Color.rgb(35, 38, 42))
      setPadding(dp(10), dp(10), dp(10), dp(10))
      gravity = Gravity.TOP
    }
    scroll.addView(logView)
    root.addView(scroll, LinearLayout.LayoutParams(
      LinearLayout.LayoutParams.MATCH_PARENT, 0, 1f
    ))

    root.addView(Button(this).apply {
      text = "Лицензия и сведения"
      setOnClickListener { showLicenses() }
    })
    setContentView(root)
  }

  private fun startMatch() {
    if (matchThread?.isAlive == true) return
    stopRequested.set(false)
    startButton.isEnabled = false
    stopButton.isEnabled = true
    logView.text = ""
    status.text = "Запускаю оба шахматных движка…"
    matchThread = Thread { runMatch() }.apply {
      name = "777-chess-battle"
      start()
    }
  }

  private fun stopMatch() {
    stopRequested.set(true)
    status.text = "Останавливаю матч…"
    stopButton.isEnabled = false
  }

  private fun runMatch() {
    var series777 = 0
    var seriesStockfish = 0
    var seriesDraws = 0
    var completed = 0
    var errorMessage: String? = null

    try {
      for (gameIndex in 0 until 2) {
        if (stopRequested.get()) break
        val whiteIs777 = gameIndex == 0
        val whiteName = if (whiteIs777) "777ChessEngine" else "Stockfish 19"
        val blackName = if (whiteIs777) "Stockfish 19" else "777ChessEngine"
        appendLog("\nПАРТИЯ ${gameIndex + 1}/2 — белые: $whiteName; чёрные: $blackName\n")

        val engine777 = UciEngine(this, "lib777engine.so", stopRequested)
        val stockfish = UciEngine(this, "libstockfish.so", stopRequested)
        try {
          engine777.start()
          stockfish.start()
          engine777.newGame()
          stockfish.newGame()

          val moves = mutableListOf<String>()
          val position = ChessPosition()
          updateBoard(position.snapshot(), null)
          var resultText = "Партия остановлена"
          var result777 = 0

          for (ply in 0 until 200) {
            if (stopRequested.get()) break
            val whiteToMove = position.whiteToMove
            val is777Turn = if (whiteToMove) whiteIs777 else !whiteIs777
            val active = if (is777Turn) engine777 else stockfish
            val move = active.bestMove(moves, 5)

            if (move == "0000" || move == "(none)" || move.length < 4) {
              if (position.isInCheck(whiteToMove)) {
                val winnerIs777 = !is777Turn
                result777 = if (winnerIs777) 1 else -1
                resultText = if (winnerIs777) "Мат! Победа 777ChessEngine" else "Мат! Победа Stockfish 19"
              } else {
                resultText = "Пат — ничья"
              }
              break
            }

            position.applyMove(move)
            moves.add(move)
            updateBoard(position.snapshot(), move)
            if (position.halfmoveClock >= 100 || position.repetitionCount() >= 3) {
              resultText = if (position.halfmoveClock >= 100) "Правило 50 ходов — ничья" else "Троекратное повторение — ничья"
              break
            }
            if (ply == 199) resultText = "Достигнут лимит ходов — ничья"

            val moveNumber = (ply / 2) + 1
            val prefix = if (ply % 2 == 0) "$moveNumber. " else ""
            appendLog(prefix + move + if (ply % 2 == 1) "\n" else " ")
            updateStatus("Партия ${gameIndex + 1}/2 · ход $moveNumber · глубина 5")
          }

          if (stopRequested.get()) break
          completed++
          when {
            result777 > 0 -> { series777++; wins777++ }
            result777 < 0 -> { seriesStockfish++; winsStockfish++ }
            else -> { seriesDraws++; draws++ }
          }
          prefs.edit()
            .putInt("wins_777", wins777)
            .putInt("wins_stockfish", winsStockfish)
            .putInt("draws", draws)
            .apply()
          appendLog("\n$resultText\n")
          appendLog("Итог партии: 777ChessEngine ${if (result777 > 0) "1" else if (result777 < 0) "0" else "½"} : ${if (result777 < 0) "1" else if (result777 > 0) "0" else "½"} Stockfish\n")
        } finally {
          engine777.close()
          stockfish.close()
        }
      }
    } catch (error: Exception) {
      if (!stopRequested.get()) errorMessage = error.message ?: error.javaClass.simpleName
    }

    runOnUiThread {
      startButton.isEnabled = true
      stopButton.isEnabled = false
      status.text = when {
        errorMessage != null -> "Ошибка запуска или работы движка: $errorMessage"
        stopRequested.get() -> "Матч остановлен. Завершено партий: $completed."
        else -> "Матч завершён: 777ChessEngine $series777 — $seriesDraws — $seriesStockfish Stockfish."
      }
      showScore()
    }
  }

  private fun appendLog(line: String) {
    runOnUiThread {
      logView.append(line)
    }
  }

  private fun updateStatus(message: String) {
    runOnUiThread { status.text = message }
  }

  private fun updateBoard(position: CharArray, lastMove: String?) {
    runOnUiThread { boardView.setPosition(position, lastMove) }
  }

  private fun showScore() {
    if (!::scoreView.isInitialized) return
    scoreView.text = "Общий счёт\n777ChessEngine: $wins777 побед · ничьих: $draws · Stockfish 19: $winsStockfish побед"
  }

  private fun showLicenses() {
    val license = try {
      assets.open("third_party/stockfish/Copying.txt").bufferedReader().use { it.readText() }
    } catch (_: Exception) {
      "Полный текст GPL-3.0 приложен к исходному архиву сборки."
    }
    AlertDialog.Builder(this)
      .setTitle("Stockfish 19 — GPL-3.0")
      .setMessage("Stockfish — отдельный UCI-движок проекта official-stockfish/Stockfish.\n\n" +
        "Соответствующий исходный код и нейросетевая сеть включены в отдельный архив исходников GitHub Actions.\n\n" +
        license.take(7000))
      .setPositiveButton("Закрыть", null)
      .show()
  }

  override fun onDestroy() {
    stopRequested.set(true)
    super.onDestroy()
  }

  private fun dp(value: Int): Int =
    (value * resources.displayMetrics.density + 0.5f).toInt()
}

private class UciEngine(
  private val activity: Activity,
  private val binaryName: String,
  private val stopRequested: AtomicBoolean
) {
  private var process: Process? = null
  private var writer: BufferedWriter? = null
  private val lines = LinkedBlockingQueue<String>()
  @Volatile private var readerThread: Thread? = null

  fun start() {
    checkRunning()
    val executable = File(activity.applicationInfo.nativeLibraryDir, binaryName)
    if (!executable.exists()) throw IllegalStateException("Не найден файл движка: $binaryName")
    if (!executable.canExecute()) throw IllegalStateException("Android не разрешил запуск $binaryName")
    process = ProcessBuilder(executable.absolutePath)
      .directory(activity.filesDir)
      .redirectErrorStream(true)
      .start()
    writer = BufferedWriter(OutputStreamWriter(process!!.outputStream))
    readerThread = Thread {
      try {
        BufferedReader(InputStreamReader(process!!.inputStream)).use { reader ->
          while (true) {
            val line = reader.readLine() ?: break
            lines.offer(line)
          }
        }
      } catch (_: Exception) { }
    }.apply {
      name = "uci-reader-$binaryName"
      isDaemon = true
      start()
    }
    send("uci")
    awaitLine("uciok", 30)
    send("isready")
    awaitLine("readyok", 30)
  }

  fun newGame() {
    send("ucinewgame")
    send("isready")
    awaitLine("readyok", 30)
  }

  fun bestMove(moves: List<String>, depth: Int): String {
    checkRunning()
    val position = if (moves.isEmpty()) "position startpos" else "position startpos moves ${moves.joinToString(" ")}"
    send(position)
    send("go depth $depth")
    val deadline = System.nanoTime() + TimeUnit.SECONDS.toNanos(90)
    while (System.nanoTime() < deadline) {
      checkRunning()
      val line = lines.poll(150, TimeUnit.MILLISECONDS) ?: continue
      if (line.startsWith("bestmove ")) return line.substringAfter("bestmove ").trim().substringBefore(' ')
    }
    throw IllegalStateException("$binaryName не ответил за 90 секунд")
  }

  private fun awaitLine(prefix: String, timeoutSeconds: Long) {
    val deadline = System.nanoTime() + TimeUnit.SECONDS.toNanos(timeoutSeconds)
    while (System.nanoTime() < deadline) {
      checkRunning()
      val line = lines.poll(150, TimeUnit.MILLISECONDS) ?: continue
      if (line.startsWith(prefix)) return
    }
    throw IllegalStateException("Тайм-аут ожидания $prefix от $binaryName")
  }

  private fun send(command: String) {
    checkRunning()
    writer?.apply {
      write(command)
      newLine()
      flush()
    } ?: throw IllegalStateException("Канал UCI не открыт: $binaryName")
  }

  private fun checkRunning() {
    if (stopRequested.get()) throw InterruptedException("Матч остановлен")
    if (process != null && process?.isAlive == false) {
      throw IllegalStateException("$binaryName неожиданно завершился")
    }
  }

  fun close() {
    try { writer?.write("quit\n"); writer?.flush() } catch (_: Exception) { }
    try { process?.destroy() } catch (_: Exception) { }
    try {
      if (process?.isAlive == true) process?.destroyForcibly()
    } catch (_: Exception) { }
    try { writer?.close() } catch (_: Exception) { }
    process = null
    writer = null
  }
}

private class ChessPosition {
  private val board = CharArray(64) { '.' }
  var whiteToMove = true
    private set
  var halfmoveClock = 0
    private set
  private var castling = "KQkq"
  private var enPassant = -1
  private val repetitions = mutableMapOf<String, Int>()

  init {
    val back = "RNBQKBNR"
    for (file in 0..7) {
      board[file] = back[file]
      board[8 + file] = 'P'
      board[48 + file] = 'p'
      board[56 + file] = back[file].lowercaseChar()
    }
    recordPosition()
  }

  fun applyMove(uci: String) {
    val from = square(uci.substring(0, 2))
    val to = square(uci.substring(2, 4))
    val piece = board[from]
    var captured = board[to]
    val fromFile = from % 8
    val toFile = to % 8
    val isWhite = piece.isUpperCase()

    if (piece.uppercaseChar() == 'P' && to == enPassant && captured == '.') {
      val captureSquare = to + if (isWhite) -8 else 8
      captured = board[captureSquare]
      board[captureSquare] = '.'
    }
    if (piece.uppercaseChar() == 'K' && kotlin.math.abs(toFile - fromFile) == 2) {
      if (toFile == 6) {
        board[from + 1] = board[from + 3]
        board[from + 3] = '.'
      } else {
        board[from - 1] = board[from - 4]
        board[from - 4] = '.'
      }
    }

    board[to] = if (uci.length >= 5 && uci[4].isLetter()) {
      if (isWhite) uci[4].uppercaseChar() else uci[4].lowercaseChar()
    } else piece
    board[from] = '.'

    fun removeRight(right: Char) { castling = castling.replace(right.toString(), "") }
    when (piece) {
      'K' -> { removeRight('K'); removeRight('Q') }
      'k' -> { removeRight('k'); removeRight('q') }
    }
    when (from) {
      0 -> removeRight('Q')
      7 -> removeRight('K')
      56 -> removeRight('q')
      63 -> removeRight('k')
    }
    when (to) {
      0 -> removeRight('Q')
      7 -> removeRight('K')
      56 -> removeRight('q')
      63 -> removeRight('k')
    }

    enPassant = if (piece.uppercaseChar() == 'P' && kotlin.math.abs(to - from) == 16) (from + to) / 2 else -1
    halfmoveClock = if (piece.uppercaseChar() == 'P' || captured != '.') 0 else halfmoveClock + 1
    whiteToMove = !whiteToMove
    recordPosition()
  }

  fun snapshot(): CharArray = board.copyOf()

  fun repetitionCount(): Int = repetitions[positionKey()] ?: 0

  fun isInCheck(white: Boolean): Boolean {
    val king = board.indexOf(if (white) 'K' else 'k')
    return king < 0 || isAttacked(king, !white)
  }

  private fun isAttacked(target: Int, byWhite: Boolean): Boolean {
    val file = target % 8
    val rank = target / 8
    val pawnRank = rank + if (byWhite) -1 else 1
    for (df in intArrayOf(-1, 1)) {
      val f = file + df
      if (f in 0..7 && pawnRank in 0..7 && board[pawnRank * 8 + f] == if (byWhite) 'P' else 'p') return true
    }
    val knightOffsets = arrayOf(
      intArrayOf(1, 2), intArrayOf(2, 1), intArrayOf(2, -1), intArrayOf(1, -2),
      intArrayOf(-1, -2), intArrayOf(-2, -1), intArrayOf(-2, 1), intArrayOf(-1, 2)
    )
    for (d in knightOffsets) {
      val f = file + d[0]
      val r = rank + d[1]
      if (f in 0..7 && r in 0..7 && board[r * 8 + f] == if (byWhite) 'N' else 'n') return true
    }
    val directions = arrayOf(
      intArrayOf(1, 0), intArrayOf(-1, 0), intArrayOf(0, 1), intArrayOf(0, -1),
      intArrayOf(1, 1), intArrayOf(1, -1), intArrayOf(-1, 1), intArrayOf(-1, -1)
    )
    for (i in directions.indices) {
      val d = directions[i]
      var f = file + d[0]
      var r = rank + d[1]
      var distance = 1
      while (f in 0..7 && r in 0..7) {
        val p = board[r * 8 + f]
        if (p != '.') {
          if (p.isUpperCase() == byWhite) {
            val kind = p.uppercaseChar()
            if (kind == 'Q' || (i < 4 && kind == 'R') || (i >= 4 && kind == 'B') ||
              (distance == 1 && kind == 'K')) return true
          }
          break
        }
        f += d[0]
        r += d[1]
        distance++
      }
    }
    return false
  }

  private fun recordPosition() {
    val key = positionKey()
    repetitions[key] = (repetitions[key] ?: 0) + 1
  }

  private fun positionKey(): String =
    board.concatToString() + (if (whiteToMove) " w " else " b ") +
      castling + " " + enPassant

  private fun square(text: String): Int =
    (text[1] - '1') * 8 + (text[0] - 'a')
}


private class ChessBoardView(context: android.content.Context) : View(context) {
  private val squarePaint = Paint(Paint.ANTI_ALIAS_FLAG)
  private val piecePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
    textAlign = Paint.Align.CENTER
    typeface = Typeface.create("serif", Typeface.NORMAL)
  }
  private val borderPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
    color = Color.rgb(65, 53, 42)
    style = Paint.Style.STROKE
    strokeWidth = 3f
  }
  private var position = CharArray(64) { '.' }
  private var lastFrom = -1
  private var lastTo = -1

  fun setPosition(board: CharArray, move: String?) {
    position = board.copyOf()
    lastFrom = if (move != null && move.length >= 4) square(move.substring(0, 2)) else -1
    lastTo = if (move != null && move.length >= 4) square(move.substring(2, 4)) else -1
    contentDescription = "Шахматная доска. Последний ход: ${move ?: "нет"}"
    invalidate()
  }

  override fun onDraw(canvas: Canvas) {
    super.onDraw(canvas)
    val size = minOf(width.toFloat(), height.toFloat())
    val left = (width - size) / 2f
    val top = (height - size) / 2f
    val cell = size / 8f
    val light = Color.rgb(238, 216, 181)
    val dark = Color.rgb(151, 105, 72)
    val highlight = Color.rgb(235, 205, 85)

    for (row in 0..7) {
      for (col in 0..7) {
        val index = (7 - row) * 8 + col
        val x = left + col * cell
        val y = top + row * cell
        squarePaint.color = if ((row + col) % 2 == 0) light else dark
        canvas.drawRect(x, y, x + cell, y + cell, squarePaint)

        if (index == lastFrom || index == lastTo) {
          squarePaint.color = Color.argb(105, Color.red(highlight), Color.green(highlight), Color.blue(highlight))
          canvas.drawRect(x, y, x + cell, y + cell, squarePaint)
        }

        val piece = position[index]
        if (piece != '.') {
          val glyph = when (piece) {
            'K' -> "♔"; 'Q' -> "♕"; 'R' -> "♖"; 'B' -> "♗"; 'N' -> "♘"; 'P' -> "♙"
            'k' -> "♚"; 'q' -> "♛"; 'r' -> "♜"; 'b' -> "♝"; 'n' -> "♞"; 'p' -> "♟"
            else -> ""
          }
          piecePaint.textSize = cell * 0.78f
          piecePaint.color = if (piece.isUpperCase()) Color.rgb(55, 48, 40) else Color.rgb(238, 236, 228)
          piecePaint.style = Paint.Style.STROKE
          piecePaint.strokeWidth = if (piece.isUpperCase()) 1.8f else 0.8f
          val metrics = piecePaint.fontMetrics
          val baseline = y + cell / 2f - (metrics.ascent + metrics.descent) / 2f
          canvas.drawText(glyph, x + cell / 2f, baseline, piecePaint)
          piecePaint.style = Paint.Style.FILL
          piecePaint.color = if (piece.isUpperCase()) Color.rgb(250, 248, 239) else Color.rgb(25, 24, 22)
          canvas.drawText(glyph, x + cell / 2f, baseline, piecePaint)
        }
      }
    }
    canvas.drawRect(left, top, left + size, top + size, borderPaint)
  }

  private fun square(text: String): Int = (text[1] - '1') * 8 + (text[0] - 'a')
}
}opponentName."
      }
      showScore()
    }
  }

  private fun appendLog(line: String) {
    runOnUiThread {
      logView.append(line)
    }
  }

  private fun updateStatus(message: String) {
    runOnUiThread { status.text = message }
  }

  private fun updateBoard(position: CharArray, lastMove: String?) {
    runOnUiThread { boardView.setPosition(position, lastMove) }
  }

  private fun showScore() {
    if (!::scoreView.isInitialized) return
    scoreView.text = "Общий счёт\n777ChessEngine: $wins777 побед · ничьих: $draws · Stockfish 19: $winsStockfish побед"
  }

  private fun showLicenses() {
    val license = try {
      assets.open("third_party/stockfish/Copying.txt").bufferedReader().use { it.readText() }
    } catch (_: Exception) {
      "Полный текст GPL-3.0 приложен к исходному архиву сборки."
    }
    AlertDialog.Builder(this)
      .setTitle("Stockfish 19 — GPL-3.0")
      .setMessage("Stockfish — отдельный UCI-движок проекта official-stockfish/Stockfish.\n\n" +
        "Соответствующий исходный код и нейросетевая сеть включены в отдельный архив исходников GitHub Actions.\n\n" +
        license.take(7000))
      .setPositiveButton("Закрыть", null)
      .show()
  }

  override fun onDestroy() {
    stopRequested.set(true)
    super.onDestroy()
  }

  private fun dp(value: Int): Int =
    (value * resources.displayMetrics.density + 0.5f).toInt()
}

private class UciEngine(
  private val activity: Activity,
  private val binaryName: String,
  private val stopRequested: AtomicBoolean
) {
  private var process: Process? = null
  private var writer: BufferedWriter? = null
  private val lines = LinkedBlockingQueue<String>()
  @Volatile private var readerThread: Thread? = null

  fun start() {
    checkRunning()
    val executable = File(activity.applicationInfo.nativeLibraryDir, binaryName)
    if (!executable.exists()) throw IllegalStateException("Не найден файл движка: $binaryName")
    if (!executable.canExecute()) throw IllegalStateException("Android не разрешил запуск $binaryName")
    process = ProcessBuilder(executable.absolutePath)
      .directory(activity.filesDir)
      .redirectErrorStream(true)
      .start()
    writer = BufferedWriter(OutputStreamWriter(process!!.outputStream))
    readerThread = Thread {
      try {
        BufferedReader(InputStreamReader(process!!.inputStream)).use { reader ->
          while (true) {
            val line = reader.readLine() ?: break
            lines.offer(line)
          }
        }
      } catch (_: Exception) { }
    }.apply {
      name = "uci-reader-$binaryName"
      isDaemon = true
      start()
    }
    send("uci")
    awaitLine("uciok", 30)
    send("isready")
    awaitLine("readyok", 30)
  }

  fun newGame() {
    send("ucinewgame")
    send("isready")
    awaitLine("readyok", 30)
  }

  fun bestMove(moves: List<String>, depth: Int): String {
    checkRunning()
    val position = if (moves.isEmpty()) "position startpos" else "position startpos moves ${moves.joinToString(" ")}"
    send(position)
    send("go depth $depth")
    val deadline = System.nanoTime() + TimeUnit.SECONDS.toNanos(90)
    while (System.nanoTime() < deadline) {
      checkRunning()
      val line = lines.poll(150, TimeUnit.MILLISECONDS) ?: continue
      if (line.startsWith("bestmove ")) return line.substringAfter("bestmove ").trim().substringBefore(' ')
    }
    throw IllegalStateException("$binaryName не ответил за 90 секунд")
  }

  private fun awaitLine(prefix: String, timeoutSeconds: Long) {
    val deadline = System.nanoTime() + TimeUnit.SECONDS.toNanos(timeoutSeconds)
    while (System.nanoTime() < deadline) {
      checkRunning()
      val line = lines.poll(150, TimeUnit.MILLISECONDS) ?: continue
      if (line.startsWith(prefix)) return
    }
    throw IllegalStateException("Тайм-аут ожидания $prefix от $binaryName")
  }

  private fun send(command: String) {
    checkRunning()
    writer?.apply {
      write(command)
      newLine()
      flush()
    } ?: throw IllegalStateException("Канал UCI не открыт: $binaryName")
  }

  private fun checkRunning() {
    if (stopRequested.get()) throw InterruptedException("Матч остановлен")
    if (process != null && process?.isAlive == false) {
      throw IllegalStateException("$binaryName неожиданно завершился")
    }
  }

  fun close() {
    try { writer?.write("quit\n"); writer?.flush() } catch (_: Exception) { }
    try { process?.destroy() } catch (_: Exception) { }
    try {
      if (process?.isAlive == true) process?.destroyForcibly()
    } catch (_: Exception) { }
    try { writer?.close() } catch (_: Exception) { }
    process = null
    writer = null
  }
}

private class ChessPosition {
  private val board = CharArray(64) { '.' }
  var whiteToMove = true
    private set
  var halfmoveClock = 0
    private set
  private var castling = "KQkq"
  private var enPassant = -1
  private val repetitions = mutableMapOf<String, Int>()

  init {
    val back = "RNBQKBNR"
    for (file in 0..7) {
      board[file] = back[file]
      board[8 + file] = 'P'
      board[48 + file] = 'p'
      board[56 + file] = back[file].lowercaseChar()
    }
    recordPosition()
  }

  fun applyMove(uci: String) {
    val from = square(uci.substring(0, 2))
    val to = square(uci.substring(2, 4))
    val piece = board[from]
    var captured = board[to]
    val fromFile = from % 8
    val toFile = to % 8
    val isWhite = piece.isUpperCase()

    if (piece.uppercaseChar() == 'P' && to == enPassant && captured == '.') {
      val captureSquare = to + if (isWhite) -8 else 8
      captured = board[captureSquare]
      board[captureSquare] = '.'
    }
    if (piece.uppercaseChar() == 'K' && kotlin.math.abs(toFile - fromFile) == 2) {
      if (toFile == 6) {
        board[from + 1] = board[from + 3]
        board[from + 3] = '.'
      } else {
        board[from - 1] = board[from - 4]
        board[from - 4] = '.'
      }
    }

    board[to] = if (uci.length >= 5 && uci[4].isLetter()) {
      if (isWhite) uci[4].uppercaseChar() else uci[4].lowercaseChar()
    } else piece
    board[from] = '.'

    fun removeRight(right: Char) { castling = castling.replace(right.toString(), "") }
    when (piece) {
      'K' -> { removeRight('K'); removeRight('Q') }
      'k' -> { removeRight('k'); removeRight('q') }
    }
    when (from) {
      0 -> removeRight('Q')
      7 -> removeRight('K')
      56 -> removeRight('q')
      63 -> removeRight('k')
    }
    when (to) {
      0 -> removeRight('Q')
      7 -> removeRight('K')
      56 -> removeRight('q')
      63 -> removeRight('k')
    }

    enPassant = if (piece.uppercaseChar() == 'P' && kotlin.math.abs(to - from) == 16) (from + to) / 2 else -1
    halfmoveClock = if (piece.uppercaseChar() == 'P' || captured != '.') 0 else halfmoveClock + 1
    whiteToMove = !whiteToMove
    recordPosition()
  }

  fun snapshot(): CharArray = board.copyOf()

  fun repetitionCount(): Int = repetitions[positionKey()] ?: 0

  fun isInCheck(white: Boolean): Boolean {
    val king = board.indexOf(if (white) 'K' else 'k')
    return king < 0 || isAttacked(king, !white)
  }

  private fun isAttacked(target: Int, byWhite: Boolean): Boolean {
    val file = target % 8
    val rank = target / 8
    val pawnRank = rank + if (byWhite) -1 else 1
    for (df in intArrayOf(-1, 1)) {
      val f = file + df
      if (f in 0..7 && pawnRank in 0..7 && board[pawnRank * 8 + f] == if (byWhite) 'P' else 'p') return true
    }
    val knightOffsets = arrayOf(
      intArrayOf(1, 2), intArrayOf(2, 1), intArrayOf(2, -1), intArrayOf(1, -2),
      intArrayOf(-1, -2), intArrayOf(-2, -1), intArrayOf(-2, 1), intArrayOf(-1, 2)
    )
    for (d in knightOffsets) {
      val f = file + d[0]
      val r = rank + d[1]
      if (f in 0..7 && r in 0..7 && board[r * 8 + f] == if (byWhite) 'N' else 'n') return true
    }
    val directions = arrayOf(
      intArrayOf(1, 0), intArrayOf(-1, 0), intArrayOf(0, 1), intArrayOf(0, -1),
      intArrayOf(1, 1), intArrayOf(1, -1), intArrayOf(-1, 1), intArrayOf(-1, -1)
    )
    for (i in directions.indices) {
      val d = directions[i]
      var f = file + d[0]
      var r = rank + d[1]
      var distance = 1
      while (f in 0..7 && r in 0..7) {
        val p = board[r * 8 + f]
        if (p != '.') {
          if (p.isUpperCase() == byWhite) {
            val kind = p.uppercaseChar()
            if (kind == 'Q' || (i < 4 && kind == 'R') || (i >= 4 && kind == 'B') ||
              (distance == 1 && kind == 'K')) return true
          }
          break
        }
        f += d[0]
        r += d[1]
        distance++
      }
    }
    return false
  }

  private fun recordPosition() {
    val key = positionKey()
    repetitions[key] = (repetitions[key] ?: 0) + 1
  }

  private fun positionKey(): String =
    board.concatToString() + (if (whiteToMove) " w " else " b ") +
      castling + " " + enPassant

  private fun square(text: String): Int =
    (text[1] - '1') * 8 + (text[0] - 'a')
}


private class ChessBoardView(context: android.content.Context) : View(context) {
  private val squarePaint = Paint(Paint.ANTI_ALIAS_FLAG)
  private val piecePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
    textAlign = Paint.Align.CENTER
    typeface = Typeface.create("serif", Typeface.NORMAL)
  }
  private val borderPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
    color = Color.rgb(65, 53, 42)
    style = Paint.Style.STROKE
    strokeWidth = 3f
  }
  private var position = CharArray(64) { '.' }
  private var lastFrom = -1
  private var lastTo = -1

  fun setPosition(board: CharArray, move: String?) {
    position = board.copyOf()
    lastFrom = if (move != null && move.length >= 4) square(move.substring(0, 2)) else -1
    lastTo = if (move != null && move.length >= 4) square(move.substring(2, 4)) else -1
    contentDescription = "Шахматная доска. Последний ход: ${move ?: "нет"}"
    invalidate()
  }

  override fun onDraw(canvas: Canvas) {
    super.onDraw(canvas)
    val size = minOf(width.toFloat(), height.toFloat())
    val left = (width - size) / 2f
    val top = (height - size) / 2f
    val cell = size / 8f
    val light = Color.rgb(238, 216, 181)
    val dark = Color.rgb(151, 105, 72)
    val highlight = Color.rgb(235, 205, 85)

    for (row in 0..7) {
      for (col in 0..7) {
        val index = (7 - row) * 8 + col
        val x = left + col * cell
        val y = top + row * cell
        squarePaint.color = if ((row + col) % 2 == 0) light else dark
        canvas.drawRect(x, y, x + cell, y + cell, squarePaint)

        if (index == lastFrom || index == lastTo) {
          squarePaint.color = Color.argb(105, Color.red(highlight), Color.green(highlight), Color.blue(highlight))
          canvas.drawRect(x, y, x + cell, y + cell, squarePaint)
        }

        val piece = position[index]
        if (piece != '.') {
          val glyph = when (piece) {
            'K' -> "♔"; 'Q' -> "♕"; 'R' -> "♖"; 'B' -> "♗"; 'N' -> "♘"; 'P' -> "♙"
            'k' -> "♚"; 'q' -> "♛"; 'r' -> "♜"; 'b' -> "♝"; 'n' -> "♞"; 'p' -> "♟"
            else -> ""
          }
          piecePaint.textSize = cell * 0.78f
          piecePaint.color = if (piece.isUpperCase()) Color.rgb(55, 48, 40) else Color.rgb(238, 236, 228)
          piecePaint.style = Paint.Style.STROKE
          piecePaint.strokeWidth = if (piece.isUpperCase()) 1.8f else 0.8f
          val metrics = piecePaint.fontMetrics
          val baseline = y + cell / 2f - (metrics.ascent + metrics.descent) / 2f
          canvas.drawText(glyph, x + cell / 2f, baseline, piecePaint)
          piecePaint.style = Paint.Style.FILL
          piecePaint.color = if (piece.isUpperCase()) Color.rgb(250, 248, 239) else Color.rgb(25, 24, 22)
          canvas.drawText(glyph, x + cell / 2f, baseline, piecePaint)
        }
      }
    }
    canvas.drawRect(left, top, left + size, top + size, borderPaint)
  }

  private fun square(text: String): Int = (text[1] - '1') * 8 + (text[0] - 'a')
}
}{engineIds[name]}", 0)
    draws = prefs.getInt("draws", 0)
    buildUi()
    showScore()
  }

  private fun buildUi() {
    val root = LinearLayout(this).apply {
      orientation = LinearLayout.VERTICAL
      setPadding(dp(16), dp(20), dp(16), dp(14))
      setBackgroundColor(Color.rgb(245, 242, 234))
    }
    root.addView(TextView(this).apply {
      text = "777 Chess Battle"
      textSize = 26f
      typeface = Typeface.DEFAULT_BOLD
      setTextColor(Color.rgb(35, 38, 42))
    })
    root.addView(TextView(this).apply {
      text = "Автоматический матч: 777ChessEngine против Stockfish 19"
      textSize = 15f
      setTextColor(Color.rgb(65, 68, 72))
      setPadding(0, dp(7), 0, dp(12))
    })

    scoreView = TextView(this).apply {
      textSize = 16f
      typeface = Typeface.DEFAULT_BOLD
      setTextColor(Color.rgb(35, 38, 42))
      setPadding(dp(10), dp(10), dp(10), dp(10))
      setBackgroundColor(Color.rgb(232, 225, 211))
    }
    root.addView(scoreView)

    boardView = ChessBoardView(this)
    boardView.setPosition(ChessPosition().snapshot(), null)
    root.addView(boardView, LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, dp(340)))

    status = TextView(this).apply {
      text = "Готов к матчу. Будут сыграны две партии — по одной каждым цветом."
      textSize = 14f
      setTextColor(Color.rgb(45, 48, 52))
      setPadding(0, dp(12), 0, dp(10))
    }
    root.addView(status)

    val buttons = LinearLayout(this).apply { orientation = LinearLayout.HORIZONTAL }
    startButton = Button(this).apply {
      text = "Начать матч"
      layoutParams = LinearLayout.LayoutParams(0, dp(52), 1f)
      setOnClickListener { startMatch() }
    }
    stopButton = Button(this).apply {
      text = "Остановить"
      isEnabled = false
      layoutParams = LinearLayout.LayoutParams(0, dp(52), 1f)
      setOnClickListener { stopMatch() }
    }
    buttons.addView(startButton)
    buttons.addView(stopButton)
    root.addView(buttons)

    root.addView(TextView(this).apply {
      text = "ХОД ПАРТИЙ"
      textSize = 13f
      typeface = Typeface.DEFAULT_BOLD
      setTextColor(Color.rgb(75, 75, 75))
      setPadding(0, dp(12), 0, dp(6))
    })

    val scroll = ScrollView(this).apply {
      isFillViewport = true
      setBackgroundColor(Color.WHITE)
    }
    logView = TextView(this).apply {
      text = "Здесь появятся ходы и результаты."
      textSize = 14f
      typeface = Typeface.MONOSPACE
      setTextColor(Color.rgb(35, 38, 42))
      setPadding(dp(10), dp(10), dp(10), dp(10))
      gravity = Gravity.TOP
    }
    scroll.addView(logView)
    root.addView(scroll, LinearLayout.LayoutParams(
      LinearLayout.LayoutParams.MATCH_PARENT, 0, 1f
    ))

    root.addView(Button(this).apply {
      text = "Лицензия и сведения"
      setOnClickListener { showLicenses() }
    })
    setContentView(root)
  }

  private fun startMatch() {
    if (matchThread?.isAlive == true) return
    stopRequested.set(false)
    startButton.isEnabled = false
    stopButton.isEnabled = true
    logView.text = ""
    status.text = "Запускаю оба шахматных движка…"
    matchThread = Thread { runMatch() }.apply {
      name = "777-chess-battle"
      start()
    }
  }

  private fun stopMatch() {
    stopRequested.set(true)
    status.text = "Останавливаю матч…"
    stopButton.isEnabled = false
  }

  private fun runMatch() {
    var series777 = 0
    var seriesStockfish = 0
    var seriesDraws = 0
    var completed = 0
    var errorMessage: String? = null

    try {
      for (gameIndex in 0 until 2) {
        if (stopRequested.get()) break
        val whiteIs777 = gameIndex == 0
        val whiteName = if (whiteIs777) "777ChessEngine" else "Stockfish 19"
        val blackName = if (whiteIs777) "Stockfish 19" else "777ChessEngine"
        appendLog("\nПАРТИЯ ${gameIndex + 1}/2 — белые: $whiteName; чёрные: $blackName\n")

        val engine777 = UciEngine(this, "lib777engine.so", stopRequested)
        val stockfish = UciEngine(this, "libstockfish.so", stopRequested)
        try {
          engine777.start()
          stockfish.start()
          engine777.newGame()
          stockfish.newGame()

          val moves = mutableListOf<String>()
          val position = ChessPosition()
          updateBoard(position.snapshot(), null)
          var resultText = "Партия остановлена"
          var result777 = 0

          for (ply in 0 until 200) {
            if (stopRequested.get()) break
            val whiteToMove = position.whiteToMove
            val is777Turn = if (whiteToMove) whiteIs777 else !whiteIs777
            val active = if (is777Turn) engine777 else stockfish
            val move = active.bestMove(moves, 5)

            if (move == "0000" || move == "(none)" || move.length < 4) {
              if (position.isInCheck(whiteToMove)) {
                val winnerIs777 = !is777Turn
                result777 = if (winnerIs777) 1 else -1
                resultText = if (winnerIs777) "Мат! Победа 777ChessEngine" else "Мат! Победа Stockfish 19"
              } else {
                resultText = "Пат — ничья"
              }
              break
            }

            position.applyMove(move)
            moves.add(move)
            updateBoard(position.snapshot(), move)
            if (position.halfmoveClock >= 100 || position.repetitionCount() >= 3) {
              resultText = if (position.halfmoveClock >= 100) "Правило 50 ходов — ничья" else "Троекратное повторение — ничья"
              break
            }
            if (ply == 199) resultText = "Достигнут лимит ходов — ничья"

            val moveNumber = (ply / 2) + 1
            val prefix = if (ply % 2 == 0) "$moveNumber. " else ""
            appendLog(prefix + move + if (ply % 2 == 1) "\n" else " ")
            updateStatus("Партия ${gameIndex + 1}/2 · ход $moveNumber · глубина 5")
          }

          if (stopRequested.get()) break
          completed++
          when {
            result777 > 0 -> { series777++; wins777++ }
            result777 < 0 -> { seriesStockfish++; winsStockfish++ }
            else -> { seriesDraws++; draws++ }
          }
          prefs.edit()
            .putInt("wins_777", wins777)
            .putInt("wins_stockfish", winsStockfish)
            .putInt("draws", draws)
            .apply()
          appendLog("\n$resultText\n")
          appendLog("Итог партии: 777ChessEngine ${if (result777 > 0) "1" else if (result777 < 0) "0" else "½"} : ${if (result777 < 0) "1" else if (result777 > 0) "0" else "½"} Stockfish\n")
        } finally {
          engine777.close()
          stockfish.close()
        }
      }
    } catch (error: Exception) {
      if (!stopRequested.get()) errorMessage = error.message ?: error.javaClass.simpleName
    }

    runOnUiThread {
      startButton.isEnabled = true
      stopButton.isEnabled = false
      status.text = when {
        errorMessage != null -> "Ошибка запуска или работы движка: $errorMessage"
        stopRequested.get() -> "Матч остановлен. Завершено партий: $completed."
        else -> "Матч завершён: 777ChessEngine $series777 — $seriesDraws — $seriesStockfish Stockfish."
      }
      showScore()
    }
  }

  private fun appendLog(line: String) {
    runOnUiThread {
      logView.append(line)
    }
  }

  private fun updateStatus(message: String) {
    runOnUiThread { status.text = message }
  }

  private fun updateBoard(position: CharArray, lastMove: String?) {
    runOnUiThread { boardView.setPosition(position, lastMove) }
  }

  private fun showScore() {
    if (!::scoreView.isInitialized) return
    scoreView.text = "Общий счёт\n777ChessEngine: $wins777 побед · ничьих: $draws · Stockfish 19: $winsStockfish побед"
  }

  private fun showLicenses() {
    val license = try {
      assets.open("third_party/stockfish/Copying.txt").bufferedReader().use { it.readText() }
    } catch (_: Exception) {
      "Полный текст GPL-3.0 приложен к исходному архиву сборки."
    }
    AlertDialog.Builder(this)
      .setTitle("Stockfish 19 — GPL-3.0")
      .setMessage("Stockfish — отдельный UCI-движок проекта official-stockfish/Stockfish.\n\n" +
        "Соответствующий исходный код и нейросетевая сеть включены в отдельный архив исходников GitHub Actions.\n\n" +
        license.take(7000))
      .setPositiveButton("Закрыть", null)
      .show()
  }

  override fun onDestroy() {
    stopRequested.set(true)
    super.onDestroy()
  }

  private fun dp(value: Int): Int =
    (value * resources.displayMetrics.density + 0.5f).toInt()
}

private class UciEngine(
  private val activity: Activity,
  private val binaryName: String,
  private val stopRequested: AtomicBoolean
) {
  private var process: Process? = null
  private var writer: BufferedWriter? = null
  private val lines = LinkedBlockingQueue<String>()
  @Volatile private var readerThread: Thread? = null

  fun start() {
    checkRunning()
    val executable = File(activity.applicationInfo.nativeLibraryDir, binaryName)
    if (!executable.exists()) throw IllegalStateException("Не найден файл движка: $binaryName")
    if (!executable.canExecute()) throw IllegalStateException("Android не разрешил запуск $binaryName")
    process = ProcessBuilder(executable.absolutePath)
      .directory(activity.filesDir)
      .redirectErrorStream(true)
      .start()
    writer = BufferedWriter(OutputStreamWriter(process!!.outputStream))
    readerThread = Thread {
      try {
        BufferedReader(InputStreamReader(process!!.inputStream)).use { reader ->
          while (true) {
            val line = reader.readLine() ?: break
            lines.offer(line)
          }
        }
      } catch (_: Exception) { }
    }.apply {
      name = "uci-reader-$binaryName"
      isDaemon = true
      start()
    }
    send("uci")
    awaitLine("uciok", 30)
    send("isready")
    awaitLine("readyok", 30)
  }

  fun newGame() {
    send("ucinewgame")
    send("isready")
    awaitLine("readyok", 30)
  }

  fun bestMove(moves: List<String>, depth: Int): String {
    checkRunning()
    val position = if (moves.isEmpty()) "position startpos" else "position startpos moves ${moves.joinToString(" ")}"
    send(position)
    send("go depth $depth")
    val deadline = System.nanoTime() + TimeUnit.SECONDS.toNanos(90)
    while (System.nanoTime() < deadline) {
      checkRunning()
      val line = lines.poll(150, TimeUnit.MILLISECONDS) ?: continue
      if (line.startsWith("bestmove ")) return line.substringAfter("bestmove ").trim().substringBefore(' ')
    }
    throw IllegalStateException("$binaryName не ответил за 90 секунд")
  }

  private fun awaitLine(prefix: String, timeoutSeconds: Long) {
    val deadline = System.nanoTime() + TimeUnit.SECONDS.toNanos(timeoutSeconds)
    while (System.nanoTime() < deadline) {
      checkRunning()
      val line = lines.poll(150, TimeUnit.MILLISECONDS) ?: continue
      if (line.startsWith(prefix)) return
    }
    throw IllegalStateException("Тайм-аут ожидания $prefix от $binaryName")
  }

  private fun send(command: String) {
    checkRunning()
    writer?.apply {
      write(command)
      newLine()
      flush()
    } ?: throw IllegalStateException("Канал UCI не открыт: $binaryName")
  }

  private fun checkRunning() {
    if (stopRequested.get()) throw InterruptedException("Матч остановлен")
    if (process != null && process?.isAlive == false) {
      throw IllegalStateException("$binaryName неожиданно завершился")
    }
  }

  fun close() {
    try { writer?.write("quit\n"); writer?.flush() } catch (_: Exception) { }
    try { process?.destroy() } catch (_: Exception) { }
    try {
      if (process?.isAlive == true) process?.destroyForcibly()
    } catch (_: Exception) { }
    try { writer?.close() } catch (_: Exception) { }
    process = null
    writer = null
  }
}

private class ChessPosition {
  private val board = CharArray(64) { '.' }
  var whiteToMove = true
    private set
  var halfmoveClock = 0
    private set
  private var castling = "KQkq"
  private var enPassant = -1
  private val repetitions = mutableMapOf<String, Int>()

  init {
    val back = "RNBQKBNR"
    for (file in 0..7) {
      board[file] = back[file]
      board[8 + file] = 'P'
      board[48 + file] = 'p'
      board[56 + file] = back[file].lowercaseChar()
    }
    recordPosition()
  }

  fun applyMove(uci: String) {
    val from = square(uci.substring(0, 2))
    val to = square(uci.substring(2, 4))
    val piece = board[from]
    var captured = board[to]
    val fromFile = from % 8
    val toFile = to % 8
    val isWhite = piece.isUpperCase()

    if (piece.uppercaseChar() == 'P' && to == enPassant && captured == '.') {
      val captureSquare = to + if (isWhite) -8 else 8
      captured = board[captureSquare]
      board[captureSquare] = '.'
    }
    if (piece.uppercaseChar() == 'K' && kotlin.math.abs(toFile - fromFile) == 2) {
      if (toFile == 6) {
        board[from + 1] = board[from + 3]
        board[from + 3] = '.'
      } else {
        board[from - 1] = board[from - 4]
        board[from - 4] = '.'
      }
    }

    board[to] = if (uci.length >= 5 && uci[4].isLetter()) {
      if (isWhite) uci[4].uppercaseChar() else uci[4].lowercaseChar()
    } else piece
    board[from] = '.'

    fun removeRight(right: Char) { castling = castling.replace(right.toString(), "") }
    when (piece) {
      'K' -> { removeRight('K'); removeRight('Q') }
      'k' -> { removeRight('k'); removeRight('q') }
    }
    when (from) {
      0 -> removeRight('Q')
      7 -> removeRight('K')
      56 -> removeRight('q')
      63 -> removeRight('k')
    }
    when (to) {
      0 -> removeRight('Q')
      7 -> removeRight('K')
      56 -> removeRight('q')
      63 -> removeRight('k')
    }

    enPassant = if (piece.uppercaseChar() == 'P' && kotlin.math.abs(to - from) == 16) (from + to) / 2 else -1
    halfmoveClock = if (piece.uppercaseChar() == 'P' || captured != '.') 0 else halfmoveClock + 1
    whiteToMove = !whiteToMove
    recordPosition()
  }

  fun snapshot(): CharArray = board.copyOf()

  fun repetitionCount(): Int = repetitions[positionKey()] ?: 0

  fun isInCheck(white: Boolean): Boolean {
    val king = board.indexOf(if (white) 'K' else 'k')
    return king < 0 || isAttacked(king, !white)
  }

  private fun isAttacked(target: Int, byWhite: Boolean): Boolean {
    val file = target % 8
    val rank = target / 8
    val pawnRank = rank + if (byWhite) -1 else 1
    for (df in intArrayOf(-1, 1)) {
      val f = file + df
      if (f in 0..7 && pawnRank in 0..7 && board[pawnRank * 8 + f] == if (byWhite) 'P' else 'p') return true
    }
    val knightOffsets = arrayOf(
      intArrayOf(1, 2), intArrayOf(2, 1), intArrayOf(2, -1), intArrayOf(1, -2),
      intArrayOf(-1, -2), intArrayOf(-2, -1), intArrayOf(-2, 1), intArrayOf(-1, 2)
    )
    for (d in knightOffsets) {
      val f = file + d[0]
      val r = rank + d[1]
      if (f in 0..7 && r in 0..7 && board[r * 8 + f] == if (byWhite) 'N' else 'n') return true
    }
    val directions = arrayOf(
      intArrayOf(1, 0), intArrayOf(-1, 0), intArrayOf(0, 1), intArrayOf(0, -1),
      intArrayOf(1, 1), intArrayOf(1, -1), intArrayOf(-1, 1), intArrayOf(-1, -1)
    )
    for (i in directions.indices) {
      val d = directions[i]
      var f = file + d[0]
      var r = rank + d[1]
      var distance = 1
      while (f in 0..7 && r in 0..7) {
        val p = board[r * 8 + f]
        if (p != '.') {
          if (p.isUpperCase() == byWhite) {
            val kind = p.uppercaseChar()
            if (kind == 'Q' || (i < 4 && kind == 'R') || (i >= 4 && kind == 'B') ||
              (distance == 1 && kind == 'K')) return true
          }
          break
        }
        f += d[0]
        r += d[1]
        distance++
      }
    }
    return false
  }

  private fun recordPosition() {
    val key = positionKey()
    repetitions[key] = (repetitions[key] ?: 0) + 1
  }

  private fun positionKey(): String =
    board.concatToString() + (if (whiteToMove) " w " else " b ") +
      castling + " " + enPassant

  private fun square(text: String): Int =
    (text[1] - '1') * 8 + (text[0] - 'a')
}


private class ChessBoardView(context: android.content.Context) : View(context) {
  private val squarePaint = Paint(Paint.ANTI_ALIAS_FLAG)
  private val piecePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
    textAlign = Paint.Align.CENTER
    typeface = Typeface.create("serif", Typeface.NORMAL)
  }
  private val borderPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
    color = Color.rgb(65, 53, 42)
    style = Paint.Style.STROKE
    strokeWidth = 3f
  }
  private var position = CharArray(64) { '.' }
  private var lastFrom = -1
  private var lastTo = -1

  fun setPosition(board: CharArray, move: String?) {
    position = board.copyOf()
    lastFrom = if (move != null && move.length >= 4) square(move.substring(0, 2)) else -1
    lastTo = if (move != null && move.length >= 4) square(move.substring(2, 4)) else -1
    contentDescription = "Шахматная доска. Последний ход: ${move ?: "нет"}"
    invalidate()
  }

  override fun onDraw(canvas: Canvas) {
    super.onDraw(canvas)
    val size = minOf(width.toFloat(), height.toFloat())
    val left = (width - size) / 2f
    val top = (height - size) / 2f
    val cell = size / 8f
    val light = Color.rgb(238, 216, 181)
    val dark = Color.rgb(151, 105, 72)
    val highlight = Color.rgb(235, 205, 85)

    for (row in 0..7) {
      for (col in 0..7) {
        val index = (7 - row) * 8 + col
        val x = left + col * cell
        val y = top + row * cell
        squarePaint.color = if ((row + col) % 2 == 0) light else dark
        canvas.drawRect(x, y, x + cell, y + cell, squarePaint)

        if (index == lastFrom || index == lastTo) {
          squarePaint.color = Color.argb(105, Color.red(highlight), Color.green(highlight), Color.blue(highlight))
          canvas.drawRect(x, y, x + cell, y + cell, squarePaint)
        }

        val piece = position[index]
        if (piece != '.') {
          val glyph = when (piece) {
            'K' -> "♔"; 'Q' -> "♕"; 'R' -> "♖"; 'B' -> "♗"; 'N' -> "♘"; 'P' -> "♙"
            'k' -> "♚"; 'q' -> "♛"; 'r' -> "♜"; 'b' -> "♝"; 'n' -> "♞"; 'p' -> "♟"
            else -> ""
          }
          piecePaint.textSize = cell * 0.78f
          piecePaint.color = if (piece.isUpperCase()) Color.rgb(55, 48, 40) else Color.rgb(238, 236, 228)
          piecePaint.style = Paint.Style.STROKE
          piecePaint.strokeWidth = if (piece.isUpperCase()) 1.8f else 0.8f
          val metrics = piecePaint.fontMetrics
          val baseline = y + cell / 2f - (metrics.ascent + metrics.descent) / 2f
          canvas.drawText(glyph, x + cell / 2f, baseline, piecePaint)
          piecePaint.style = Paint.Style.FILL
          piecePaint.color = if (piece.isUpperCase()) Color.rgb(250, 248, 239) else Color.rgb(25, 24, 22)
          canvas.drawText(glyph, x + cell / 2f, baseline, piecePaint)
        }
      }
    }
    canvas.drawRect(left, top, left + size, top + size, borderPaint)
  }

  private fun square(text: String): Int = (text[1] - '1') * 8 + (text[0] - 'a')
}
}opponentName"
              } else {
                resultText = "Пат — ничья"
              }
              break
            }

            position.applyMove(move)
            moves.add(move)
            updateBoard(position.snapshot(), move)
            if (position.halfmoveClock >= 100 || position.repetitionCount() >= 3) {
              resultText = if (position.halfmoveClock >= 100) "Правило 50 ходов — ничья" else "Троекратное повторение — ничья"
              break
            }
            if (ply == 199) resultText = "Достигнут лимит ходов — ничья"

            val moveNumber = (ply / 2) + 1
            val prefix = if (ply % 2 == 0) "$moveNumber. " else ""
            appendLog(prefix + move + if (ply % 2 == 1) "\n" else " ")
            updateStatus("Партия ${gameIndex + 1}/2 · ход $moveNumber · глубина 5")
          }

          if (stopRequested.get()) break
          completed++
          when {
            result777 > 0 -> { series777++; wins777++ }
            result777 < 0 -> { seriesStockfish++; winsStockfish++ }
            else -> { seriesDraws++; draws++ }
          }
          prefs.edit()
            .putInt("wins_777", wins777)
            .putInt("wins_stockfish", winsStockfish)
            .putInt("draws", draws)
            .apply()
          appendLog("\n$resultText\n")
          appendLog("Итог партии: 777ChessEngine ${if (result777 > 0) "1" else if (result777 < 0) "0" else "½"} : ${if (result777 < 0) "1" else if (result777 > 0) "0" else "½"} Stockfish\n")
        } finally {
          engine777.close()
          stockfish.close()
        }
      }
    } catch (error: Exception) {
      if (!stopRequested.get()) errorMessage = error.message ?: error.javaClass.simpleName
    }

    runOnUiThread {
      startButton.isEnabled = true
      stopButton.isEnabled = false
      status.text = when {
        errorMessage != null -> "Ошибка запуска или работы движка: $errorMessage"
        stopRequested.get() -> "Матч остановлен. Завершено партий: $completed."
        else -> "Матч завершён: 777ChessEngine $series777 — $seriesDraws — $seriesStockfish Stockfish."
      }
      showScore()
    }
  }

  private fun appendLog(line: String) {
    runOnUiThread {
      logView.append(line)
    }
  }

  private fun updateStatus(message: String) {
    runOnUiThread { status.text = message }
  }

  private fun updateBoard(position: CharArray, lastMove: String?) {
    runOnUiThread { boardView.setPosition(position, lastMove) }
  }

  private fun showScore() {
    if (!::scoreView.isInitialized) return
    scoreView.text = "Общий счёт\n777ChessEngine: $wins777 побед · ничьих: $draws · Stockfish 19: $winsStockfish побед"
  }

  private fun showLicenses() {
    val license = try {
      assets.open("third_party/stockfish/Copying.txt").bufferedReader().use { it.readText() }
    } catch (_: Exception) {
      "Полный текст GPL-3.0 приложен к исходному архиву сборки."
    }
    AlertDialog.Builder(this)
      .setTitle("Stockfish 19 — GPL-3.0")
      .setMessage("Stockfish — отдельный UCI-движок проекта official-stockfish/Stockfish.\n\n" +
        "Соответствующий исходный код и нейросетевая сеть включены в отдельный архив исходников GitHub Actions.\n\n" +
        license.take(7000))
      .setPositiveButton("Закрыть", null)
      .show()
  }

  override fun onDestroy() {
    stopRequested.set(true)
    super.onDestroy()
  }

  private fun dp(value: Int): Int =
    (value * resources.displayMetrics.density + 0.5f).toInt()
}

private class UciEngine(
  private val activity: Activity,
  private val binaryName: String,
  private val stopRequested: AtomicBoolean
) {
  private var process: Process? = null
  private var writer: BufferedWriter? = null
  private val lines = LinkedBlockingQueue<String>()
  @Volatile private var readerThread: Thread? = null

  fun start() {
    checkRunning()
    val executable = File(activity.applicationInfo.nativeLibraryDir, binaryName)
    if (!executable.exists()) throw IllegalStateException("Не найден файл движка: $binaryName")
    if (!executable.canExecute()) throw IllegalStateException("Android не разрешил запуск $binaryName")
    process = ProcessBuilder(executable.absolutePath)
      .directory(activity.filesDir)
      .redirectErrorStream(true)
      .start()
    writer = BufferedWriter(OutputStreamWriter(process!!.outputStream))
    readerThread = Thread {
      try {
        BufferedReader(InputStreamReader(process!!.inputStream)).use { reader ->
          while (true) {
            val line = reader.readLine() ?: break
            lines.offer(line)
          }
        }
      } catch (_: Exception) { }
    }.apply {
      name = "uci-reader-$binaryName"
      isDaemon = true
      start()
    }
    send("uci")
    awaitLine("uciok", 30)
    send("isready")
    awaitLine("readyok", 30)
  }

  fun newGame() {
    send("ucinewgame")
    send("isready")
    awaitLine("readyok", 30)
  }

  fun bestMove(moves: List<String>, depth: Int): String {
    checkRunning()
    val position = if (moves.isEmpty()) "position startpos" else "position startpos moves ${moves.joinToString(" ")}"
    send(position)
    send("go depth $depth")
    val deadline = System.nanoTime() + TimeUnit.SECONDS.toNanos(90)
    while (System.nanoTime() < deadline) {
      checkRunning()
      val line = lines.poll(150, TimeUnit.MILLISECONDS) ?: continue
      if (line.startsWith("bestmove ")) return line.substringAfter("bestmove ").trim().substringBefore(' ')
    }
    throw IllegalStateException("$binaryName не ответил за 90 секунд")
  }

  private fun awaitLine(prefix: String, timeoutSeconds: Long) {
    val deadline = System.nanoTime() + TimeUnit.SECONDS.toNanos(timeoutSeconds)
    while (System.nanoTime() < deadline) {
      checkRunning()
      val line = lines.poll(150, TimeUnit.MILLISECONDS) ?: continue
      if (line.startsWith(prefix)) return
    }
    throw IllegalStateException("Тайм-аут ожидания $prefix от $binaryName")
  }

  private fun send(command: String) {
    checkRunning()
    writer?.apply {
      write(command)
      newLine()
      flush()
    } ?: throw IllegalStateException("Канал UCI не открыт: $binaryName")
  }

  private fun checkRunning() {
    if (stopRequested.get()) throw InterruptedException("Матч остановлен")
    if (process != null && process?.isAlive == false) {
      throw IllegalStateException("$binaryName неожиданно завершился")
    }
  }

  fun close() {
    try { writer?.write("quit\n"); writer?.flush() } catch (_: Exception) { }
    try { process?.destroy() } catch (_: Exception) { }
    try {
      if (process?.isAlive == true) process?.destroyForcibly()
    } catch (_: Exception) { }
    try { writer?.close() } catch (_: Exception) { }
    process = null
    writer = null
  }
}

private class ChessPosition {
  private val board = CharArray(64) { '.' }
  var whiteToMove = true
    private set
  var halfmoveClock = 0
    private set
  private var castling = "KQkq"
  private var enPassant = -1
  private val repetitions = mutableMapOf<String, Int>()

  init {
    val back = "RNBQKBNR"
    for (file in 0..7) {
      board[file] = back[file]
      board[8 + file] = 'P'
      board[48 + file] = 'p'
      board[56 + file] = back[file].lowercaseChar()
    }
    recordPosition()
  }

  fun applyMove(uci: String) {
    val from = square(uci.substring(0, 2))
    val to = square(uci.substring(2, 4))
    val piece = board[from]
    var captured = board[to]
    val fromFile = from % 8
    val toFile = to % 8
    val isWhite = piece.isUpperCase()

    if (piece.uppercaseChar() == 'P' && to == enPassant && captured == '.') {
      val captureSquare = to + if (isWhite) -8 else 8
      captured = board[captureSquare]
      board[captureSquare] = '.'
    }
    if (piece.uppercaseChar() == 'K' && kotlin.math.abs(toFile - fromFile) == 2) {
      if (toFile == 6) {
        board[from + 1] = board[from + 3]
        board[from + 3] = '.'
      } else {
        board[from - 1] = board[from - 4]
        board[from - 4] = '.'
      }
    }

    board[to] = if (uci.length >= 5 && uci[4].isLetter()) {
      if (isWhite) uci[4].uppercaseChar() else uci[4].lowercaseChar()
    } else piece
    board[from] = '.'

    fun removeRight(right: Char) { castling = castling.replace(right.toString(), "") }
    when (piece) {
      'K' -> { removeRight('K'); removeRight('Q') }
      'k' -> { removeRight('k'); removeRight('q') }
    }
    when (from) {
      0 -> removeRight('Q')
      7 -> removeRight('K')
      56 -> removeRight('q')
      63 -> removeRight('k')
    }
    when (to) {
      0 -> removeRight('Q')
      7 -> removeRight('K')
      56 -> removeRight('q')
      63 -> removeRight('k')
    }

    enPassant = if (piece.uppercaseChar() == 'P' && kotlin.math.abs(to - from) == 16) (from + to) / 2 else -1
    halfmoveClock = if (piece.uppercaseChar() == 'P' || captured != '.') 0 else halfmoveClock + 1
    whiteToMove = !whiteToMove
    recordPosition()
  }

  fun snapshot(): CharArray = board.copyOf()

  fun repetitionCount(): Int = repetitions[positionKey()] ?: 0

  fun isInCheck(white: Boolean): Boolean {
    val king = board.indexOf(if (white) 'K' else 'k')
    return king < 0 || isAttacked(king, !white)
  }

  private fun isAttacked(target: Int, byWhite: Boolean): Boolean {
    val file = target % 8
    val rank = target / 8
    val pawnRank = rank + if (byWhite) -1 else 1
    for (df in intArrayOf(-1, 1)) {
      val f = file + df
      if (f in 0..7 && pawnRank in 0..7 && board[pawnRank * 8 + f] == if (byWhite) 'P' else 'p') return true
    }
    val knightOffsets = arrayOf(
      intArrayOf(1, 2), intArrayOf(2, 1), intArrayOf(2, -1), intArrayOf(1, -2),
      intArrayOf(-1, -2), intArrayOf(-2, -1), intArrayOf(-2, 1), intArrayOf(-1, 2)
    )
    for (d in knightOffsets) {
      val f = file + d[0]
      val r = rank + d[1]
      if (f in 0..7 && r in 0..7 && board[r * 8 + f] == if (byWhite) 'N' else 'n') return true
    }
    val directions = arrayOf(
      intArrayOf(1, 0), intArrayOf(-1, 0), intArrayOf(0, 1), intArrayOf(0, -1),
      intArrayOf(1, 1), intArrayOf(1, -1), intArrayOf(-1, 1), intArrayOf(-1, -1)
    )
    for (i in directions.indices) {
      val d = directions[i]
      var f = file + d[0]
      var r = rank + d[1]
      var distance = 1
      while (f in 0..7 && r in 0..7) {
        val p = board[r * 8 + f]
        if (p != '.') {
          if (p.isUpperCase() == byWhite) {
            val kind = p.uppercaseChar()
            if (kind == 'Q' || (i < 4 && kind == 'R') || (i >= 4 && kind == 'B') ||
              (distance == 1 && kind == 'K')) return true
          }
          break
        }
        f += d[0]
        r += d[1]
        distance++
      }
    }
    return false
  }

  private fun recordPosition() {
    val key = positionKey()
    repetitions[key] = (repetitions[key] ?: 0) + 1
  }

  private fun positionKey(): String =
    board.concatToString() + (if (whiteToMove) " w " else " b ") +
      castling + " " + enPassant

  private fun square(text: String): Int =
    (text[1] - '1') * 8 + (text[0] - 'a')
}


private class ChessBoardView(context: android.content.Context) : View(context) {
  private val squarePaint = Paint(Paint.ANTI_ALIAS_FLAG)
  private val piecePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
    textAlign = Paint.Align.CENTER
    typeface = Typeface.create("serif", Typeface.NORMAL)
  }
  private val borderPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
    color = Color.rgb(65, 53, 42)
    style = Paint.Style.STROKE
    strokeWidth = 3f
  }
  private var position = CharArray(64) { '.' }
  private var lastFrom = -1
  private var lastTo = -1

  fun setPosition(board: CharArray, move: String?) {
    position = board.copyOf()
    lastFrom = if (move != null && move.length >= 4) square(move.substring(0, 2)) else -1
    lastTo = if (move != null && move.length >= 4) square(move.substring(2, 4)) else -1
    contentDescription = "Шахматная доска. Последний ход: ${move ?: "нет"}"
    invalidate()
  }

  override fun onDraw(canvas: Canvas) {
    super.onDraw(canvas)
    val size = minOf(width.toFloat(), height.toFloat())
    val left = (width - size) / 2f
    val top = (height - size) / 2f
    val cell = size / 8f
    val light = Color.rgb(238, 216, 181)
    val dark = Color.rgb(151, 105, 72)
    val highlight = Color.rgb(235, 205, 85)

    for (row in 0..7) {
      for (col in 0..7) {
        val index = (7 - row) * 8 + col
        val x = left + col * cell
        val y = top + row * cell
        squarePaint.color = if ((row + col) % 2 == 0) light else dark
        canvas.drawRect(x, y, x + cell, y + cell, squarePaint)

        if (index == lastFrom || index == lastTo) {
          squarePaint.color = Color.argb(105, Color.red(highlight), Color.green(highlight), Color.blue(highlight))
          canvas.drawRect(x, y, x + cell, y + cell, squarePaint)
        }

        val piece = position[index]
        if (piece != '.') {
          val glyph = when (piece) {
            'K' -> "♔"; 'Q' -> "♕"; 'R' -> "♖"; 'B' -> "♗"; 'N' -> "♘"; 'P' -> "♙"
            'k' -> "♚"; 'q' -> "♛"; 'r' -> "♜"; 'b' -> "♝"; 'n' -> "♞"; 'p' -> "♟"
            else -> ""
          }
          piecePaint.textSize = cell * 0.78f
          piecePaint.color = if (piece.isUpperCase()) Color.rgb(55, 48, 40) else Color.rgb(238, 236, 228)
          piecePaint.style = Paint.Style.STROKE
          piecePaint.strokeWidth = if (piece.isUpperCase()) 1.8f else 0.8f
          val metrics = piecePaint.fontMetrics
          val baseline = y + cell / 2f - (metrics.ascent + metrics.descent) / 2f
          canvas.drawText(glyph, x + cell / 2f, baseline, piecePaint)
          piecePaint.style = Paint.Style.FILL
          piecePaint.color = if (piece.isUpperCase()) Color.rgb(250, 248, 239) else Color.rgb(25, 24, 22)
          canvas.drawText(glyph, x + cell / 2f, baseline, piecePaint)
        }
      }
    }
    canvas.drawRect(left, top, left + size, top + size, borderPaint)
  }

  private fun square(text: String): Int = (text[1] - '1') * 8 + (text[0] - 'a')
}
}{engineIds[name]}", 0)
    draws = prefs.getInt("draws", 0)
    buildUi()
    showScore()
  }

  private fun buildUi() {
    val root = LinearLayout(this).apply {
      orientation = LinearLayout.VERTICAL
      setPadding(dp(16), dp(20), dp(16), dp(14))
      setBackgroundColor(Color.rgb(245, 242, 234))
    }
    root.addView(TextView(this).apply {
      text = "777 Chess Battle"
      textSize = 26f
      typeface = Typeface.DEFAULT_BOLD
      setTextColor(Color.rgb(35, 38, 42))
    })
    root.addView(TextView(this).apply {
      text = "Автоматический матч: 777ChessEngine против Stockfish 19"
      textSize = 15f
      setTextColor(Color.rgb(65, 68, 72))
      setPadding(0, dp(7), 0, dp(12))
    })

    scoreView = TextView(this).apply {
      textSize = 16f
      typeface = Typeface.DEFAULT_BOLD
      setTextColor(Color.rgb(35, 38, 42))
      setPadding(dp(10), dp(10), dp(10), dp(10))
      setBackgroundColor(Color.rgb(232, 225, 211))
    }
    root.addView(scoreView)

    boardView = ChessBoardView(this)
    boardView.setPosition(ChessPosition().snapshot(), null)
    root.addView(boardView, LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, dp(340)))

    status = TextView(this).apply {
      text = "Готов к матчу. Будут сыграны две партии — по одной каждым цветом."
      textSize = 14f
      setTextColor(Color.rgb(45, 48, 52))
      setPadding(0, dp(12), 0, dp(10))
    }
    root.addView(status)

    val buttons = LinearLayout(this).apply { orientation = LinearLayout.HORIZONTAL }
    startButton = Button(this).apply {
      text = "Начать матч"
      layoutParams = LinearLayout.LayoutParams(0, dp(52), 1f)
      setOnClickListener { startMatch() }
    }
    stopButton = Button(this).apply {
      text = "Остановить"
      isEnabled = false
      layoutParams = LinearLayout.LayoutParams(0, dp(52), 1f)
      setOnClickListener { stopMatch() }
    }
    buttons.addView(startButton)
    buttons.addView(stopButton)
    root.addView(buttons)

    root.addView(TextView(this).apply {
      text = "ХОД ПАРТИЙ"
      textSize = 13f
      typeface = Typeface.DEFAULT_BOLD
      setTextColor(Color.rgb(75, 75, 75))
      setPadding(0, dp(12), 0, dp(6))
    })

    val scroll = ScrollView(this).apply {
      isFillViewport = true
      setBackgroundColor(Color.WHITE)
    }
    logView = TextView(this).apply {
      text = "Здесь появятся ходы и результаты."
      textSize = 14f
      typeface = Typeface.MONOSPACE
      setTextColor(Color.rgb(35, 38, 42))
      setPadding(dp(10), dp(10), dp(10), dp(10))
      gravity = Gravity.TOP
    }
    scroll.addView(logView)
    root.addView(scroll, LinearLayout.LayoutParams(
      LinearLayout.LayoutParams.MATCH_PARENT, 0, 1f
    ))

    root.addView(Button(this).apply {
      text = "Лицензия и сведения"
      setOnClickListener { showLicenses() }
    })
    setContentView(root)
  }

  private fun startMatch() {
    if (matchThread?.isAlive == true) return
    stopRequested.set(false)
    startButton.isEnabled = false
    stopButton.isEnabled = true
    logView.text = ""
    status.text = "Запускаю оба шахматных движка…"
    matchThread = Thread { runMatch() }.apply {
      name = "777-chess-battle"
      start()
    }
  }

  private fun stopMatch() {
    stopRequested.set(true)
    status.text = "Останавливаю матч…"
    stopButton.isEnabled = false
  }

  private fun runMatch() {
    var series777 = 0
    var seriesStockfish = 0
    var seriesDraws = 0
    var completed = 0
    var errorMessage: String? = null

    try {
      for (gameIndex in 0 until 2) {
        if (stopRequested.get()) break
        val whiteIs777 = gameIndex == 0
        val whiteName = if (whiteIs777) "777ChessEngine" else "Stockfish 19"
        val blackName = if (whiteIs777) "Stockfish 19" else "777ChessEngine"
        appendLog("\nПАРТИЯ ${gameIndex + 1}/2 — белые: $whiteName; чёрные: $blackName\n")

        val engine777 = UciEngine(this, "lib777engine.so", stopRequested)
        val stockfish = UciEngine(this, "libstockfish.so", stopRequested)
        try {
          engine777.start()
          stockfish.start()
          engine777.newGame()
          stockfish.newGame()

          val moves = mutableListOf<String>()
          val position = ChessPosition()
          updateBoard(position.snapshot(), null)
          var resultText = "Партия остановлена"
          var result777 = 0

          for (ply in 0 until 200) {
            if (stopRequested.get()) break
            val whiteToMove = position.whiteToMove
            val is777Turn = if (whiteToMove) whiteIs777 else !whiteIs777
            val active = if (is777Turn) engine777 else stockfish
            val move = active.bestMove(moves, 5)

            if (move == "0000" || move == "(none)" || move.length < 4) {
              if (position.isInCheck(whiteToMove)) {
                val winnerIs777 = !is777Turn
                result777 = if (winnerIs777) 1 else -1
                resultText = if (winnerIs777) "Мат! Победа 777ChessEngine" else "Мат! Победа Stockfish 19"
              } else {
                resultText = "Пат — ничья"
              }
              break
            }

            position.applyMove(move)
            moves.add(move)
            updateBoard(position.snapshot(), move)
            if (position.halfmoveClock >= 100 || position.repetitionCount() >= 3) {
              resultText = if (position.halfmoveClock >= 100) "Правило 50 ходов — ничья" else "Троекратное повторение — ничья"
              break
            }
            if (ply == 199) resultText = "Достигнут лимит ходов — ничья"

            val moveNumber = (ply / 2) + 1
            val prefix = if (ply % 2 == 0) "$moveNumber. " else ""
            appendLog(prefix + move + if (ply % 2 == 1) "\n" else " ")
            updateStatus("Партия ${gameIndex + 1}/2 · ход $moveNumber · глубина 5")
          }

          if (stopRequested.get()) break
          completed++
          when {
            result777 > 0 -> { series777++; wins777++ }
            result777 < 0 -> { seriesStockfish++; winsStockfish++ }
            else -> { seriesDraws++; draws++ }
          }
          prefs.edit()
            .putInt("wins_777", wins777)
            .putInt("wins_stockfish", winsStockfish)
            .putInt("draws", draws)
            .apply()
          appendLog("\n$resultText\n")
          appendLog("Итог партии: 777ChessEngine ${if (result777 > 0) "1" else if (result777 < 0) "0" else "½"} : ${if (result777 < 0) "1" else if (result777 > 0) "0" else "½"} Stockfish\n")
        } finally {
          engine777.close()
          stockfish.close()
        }
      }
    } catch (error: Exception) {
      if (!stopRequested.get()) errorMessage = error.message ?: error.javaClass.simpleName
    }

    runOnUiThread {
      startButton.isEnabled = true
      stopButton.isEnabled = false
      status.text = when {
        errorMessage != null -> "Ошибка запуска или работы движка: $errorMessage"
        stopRequested.get() -> "Матч остановлен. Завершено партий: $completed."
        else -> "Матч завершён: 777ChessEngine $series777 — $seriesDraws — $seriesStockfish Stockfish."
      }
      showScore()
    }
  }

  private fun appendLog(line: String) {
    runOnUiThread {
      logView.append(line)
    }
  }

  private fun updateStatus(message: String) {
    runOnUiThread { status.text = message }
  }

  private fun updateBoard(position: CharArray, lastMove: String?) {
    runOnUiThread { boardView.setPosition(position, lastMove) }
  }

  private fun showScore() {
    if (!::scoreView.isInitialized) return
    scoreView.text = "Общий счёт\n777ChessEngine: $wins777 побед · ничьих: $draws · Stockfish 19: $winsStockfish побед"
  }

  private fun showLicenses() {
    val license = try {
      assets.open("third_party/stockfish/Copying.txt").bufferedReader().use { it.readText() }
    } catch (_: Exception) {
      "Полный текст GPL-3.0 приложен к исходному архиву сборки."
    }
    AlertDialog.Builder(this)
      .setTitle("Stockfish 19 — GPL-3.0")
      .setMessage("Stockfish — отдельный UCI-движок проекта official-stockfish/Stockfish.\n\n" +
        "Соответствующий исходный код и нейросетевая сеть включены в отдельный архив исходников GitHub Actions.\n\n" +
        license.take(7000))
      .setPositiveButton("Закрыть", null)
      .show()
  }

  override fun onDestroy() {
    stopRequested.set(true)
    super.onDestroy()
  }

  private fun dp(value: Int): Int =
    (value * resources.displayMetrics.density + 0.5f).toInt()
}

private class UciEngine(
  private val activity: Activity,
  private val binaryName: String,
  private val stopRequested: AtomicBoolean
) {
  private var process: Process? = null
  private var writer: BufferedWriter? = null
  private val lines = LinkedBlockingQueue<String>()
  @Volatile private var readerThread: Thread? = null

  fun start() {
    checkRunning()
    val executable = File(activity.applicationInfo.nativeLibraryDir, binaryName)
    if (!executable.exists()) throw IllegalStateException("Не найден файл движка: $binaryName")
    if (!executable.canExecute()) throw IllegalStateException("Android не разрешил запуск $binaryName")
    process = ProcessBuilder(executable.absolutePath)
      .directory(activity.filesDir)
      .redirectErrorStream(true)
      .start()
    writer = BufferedWriter(OutputStreamWriter(process!!.outputStream))
    readerThread = Thread {
      try {
        BufferedReader(InputStreamReader(process!!.inputStream)).use { reader ->
          while (true) {
            val line = reader.readLine() ?: break
            lines.offer(line)
          }
        }
      } catch (_: Exception) { }
    }.apply {
      name = "uci-reader-$binaryName"
      isDaemon = true
      start()
    }
    send("uci")
    awaitLine("uciok", 30)
    send("isready")
    awaitLine("readyok", 30)
  }

  fun newGame() {
    send("ucinewgame")
    send("isready")
    awaitLine("readyok", 30)
  }

  fun bestMove(moves: List<String>, depth: Int): String {
    checkRunning()
    val position = if (moves.isEmpty()) "position startpos" else "position startpos moves ${moves.joinToString(" ")}"
    send(position)
    send("go depth $depth")
    val deadline = System.nanoTime() + TimeUnit.SECONDS.toNanos(90)
    while (System.nanoTime() < deadline) {
      checkRunning()
      val line = lines.poll(150, TimeUnit.MILLISECONDS) ?: continue
      if (line.startsWith("bestmove ")) return line.substringAfter("bestmove ").trim().substringBefore(' ')
    }
    throw IllegalStateException("$binaryName не ответил за 90 секунд")
  }

  private fun awaitLine(prefix: String, timeoutSeconds: Long) {
    val deadline = System.nanoTime() + TimeUnit.SECONDS.toNanos(timeoutSeconds)
    while (System.nanoTime() < deadline) {
      checkRunning()
      val line = lines.poll(150, TimeUnit.MILLISECONDS) ?: continue
      if (line.startsWith(prefix)) return
    }
    throw IllegalStateException("Тайм-аут ожидания $prefix от $binaryName")
  }

  private fun send(command: String) {
    checkRunning()
    writer?.apply {
      write(command)
      newLine()
      flush()
    } ?: throw IllegalStateException("Канал UCI не открыт: $binaryName")
  }

  private fun checkRunning() {
    if (stopRequested.get()) throw InterruptedException("Матч остановлен")
    if (process != null && process?.isAlive == false) {
      throw IllegalStateException("$binaryName неожиданно завершился")
    }
  }

  fun close() {
    try { writer?.write("quit\n"); writer?.flush() } catch (_: Exception) { }
    try { process?.destroy() } catch (_: Exception) { }
    try {
      if (process?.isAlive == true) process?.destroyForcibly()
    } catch (_: Exception) { }
    try { writer?.close() } catch (_: Exception) { }
    process = null
    writer = null
  }
}

private class ChessPosition {
  private val board = CharArray(64) { '.' }
  var whiteToMove = true
    private set
  var halfmoveClock = 0
    private set
  private var castling = "KQkq"
  private var enPassant = -1
  private val repetitions = mutableMapOf<String, Int>()

  init {
    val back = "RNBQKBNR"
    for (file in 0..7) {
      board[file] = back[file]
      board[8 + file] = 'P'
      board[48 + file] = 'p'
      board[56 + file] = back[file].lowercaseChar()
    }
    recordPosition()
  }

  fun applyMove(uci: String) {
    val from = square(uci.substring(0, 2))
    val to = square(uci.substring(2, 4))
    val piece = board[from]
    var captured = board[to]
    val fromFile = from % 8
    val toFile = to % 8
    val isWhite = piece.isUpperCase()

    if (piece.uppercaseChar() == 'P' && to == enPassant && captured == '.') {
      val captureSquare = to + if (isWhite) -8 else 8
      captured = board[captureSquare]
      board[captureSquare] = '.'
    }
    if (piece.uppercaseChar() == 'K' && kotlin.math.abs(toFile - fromFile) == 2) {
      if (toFile == 6) {
        board[from + 1] = board[from + 3]
        board[from + 3] = '.'
      } else {
        board[from - 1] = board[from - 4]
        board[from - 4] = '.'
      }
    }

    board[to] = if (uci.length >= 5 && uci[4].isLetter()) {
      if (isWhite) uci[4].uppercaseChar() else uci[4].lowercaseChar()
    } else piece
    board[from] = '.'

    fun removeRight(right: Char) { castling = castling.replace(right.toString(), "") }
    when (piece) {
      'K' -> { removeRight('K'); removeRight('Q') }
      'k' -> { removeRight('k'); removeRight('q') }
    }
    when (from) {
      0 -> removeRight('Q')
      7 -> removeRight('K')
      56 -> removeRight('q')
      63 -> removeRight('k')
    }
    when (to) {
      0 -> removeRight('Q')
      7 -> removeRight('K')
      56 -> removeRight('q')
      63 -> removeRight('k')
    }

    enPassant = if (piece.uppercaseChar() == 'P' && kotlin.math.abs(to - from) == 16) (from + to) / 2 else -1
    halfmoveClock = if (piece.uppercaseChar() == 'P' || captured != '.') 0 else halfmoveClock + 1
    whiteToMove = !whiteToMove
    recordPosition()
  }

  fun snapshot(): CharArray = board.copyOf()

  fun repetitionCount(): Int = repetitions[positionKey()] ?: 0

  fun isInCheck(white: Boolean): Boolean {
    val king = board.indexOf(if (white) 'K' else 'k')
    return king < 0 || isAttacked(king, !white)
  }

  private fun isAttacked(target: Int, byWhite: Boolean): Boolean {
    val file = target % 8
    val rank = target / 8
    val pawnRank = rank + if (byWhite) -1 else 1
    for (df in intArrayOf(-1, 1)) {
      val f = file + df
      if (f in 0..7 && pawnRank in 0..7 && board[pawnRank * 8 + f] == if (byWhite) 'P' else 'p') return true
    }
    val knightOffsets = arrayOf(
      intArrayOf(1, 2), intArrayOf(2, 1), intArrayOf(2, -1), intArrayOf(1, -2),
      intArrayOf(-1, -2), intArrayOf(-2, -1), intArrayOf(-2, 1), intArrayOf(-1, 2)
    )
    for (d in knightOffsets) {
      val f = file + d[0]
      val r = rank + d[1]
      if (f in 0..7 && r in 0..7 && board[r * 8 + f] == if (byWhite) 'N' else 'n') return true
    }
    val directions = arrayOf(
      intArrayOf(1, 0), intArrayOf(-1, 0), intArrayOf(0, 1), intArrayOf(0, -1),
      intArrayOf(1, 1), intArrayOf(1, -1), intArrayOf(-1, 1), intArrayOf(-1, -1)
    )
    for (i in directions.indices) {
      val d = directions[i]
      var f = file + d[0]
      var r = rank + d[1]
      var distance = 1
      while (f in 0..7 && r in 0..7) {
        val p = board[r * 8 + f]
        if (p != '.') {
          if (p.isUpperCase() == byWhite) {
            val kind = p.uppercaseChar()
            if (kind == 'Q' || (i < 4 && kind == 'R') || (i >= 4 && kind == 'B') ||
              (distance == 1 && kind == 'K')) return true
          }
          break
        }
        f += d[0]
        r += d[1]
        distance++
      }
    }
    return false
  }

  private fun recordPosition() {
    val key = positionKey()
    repetitions[key] = (repetitions[key] ?: 0) + 1
  }

  private fun positionKey(): String =
    board.concatToString() + (if (whiteToMove) " w " else " b ") +
      castling + " " + enPassant

  private fun square(text: String): Int =
    (text[1] - '1') * 8 + (text[0] - 'a')
}


private class ChessBoardView(context: android.content.Context) : View(context) {
  private val squarePaint = Paint(Paint.ANTI_ALIAS_FLAG)
  private val piecePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
    textAlign = Paint.Align.CENTER
    typeface = Typeface.create("serif", Typeface.NORMAL)
  }
  private val borderPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
    color = Color.rgb(65, 53, 42)
    style = Paint.Style.STROKE
    strokeWidth = 3f
  }
  private var position = CharArray(64) { '.' }
  private var lastFrom = -1
  private var lastTo = -1

  fun setPosition(board: CharArray, move: String?) {
    position = board.copyOf()
    lastFrom = if (move != null && move.length >= 4) square(move.substring(0, 2)) else -1
    lastTo = if (move != null && move.length >= 4) square(move.substring(2, 4)) else -1
    contentDescription = "Шахматная доска. Последний ход: ${move ?: "нет"}"
    invalidate()
  }

  override fun onDraw(canvas: Canvas) {
    super.onDraw(canvas)
    val size = minOf(width.toFloat(), height.toFloat())
    val left = (width - size) / 2f
    val top = (height - size) / 2f
    val cell = size / 8f
    val light = Color.rgb(238, 216, 181)
    val dark = Color.rgb(151, 105, 72)
    val highlight = Color.rgb(235, 205, 85)

    for (row in 0..7) {
      for (col in 0..7) {
        val index = (7 - row) * 8 + col
        val x = left + col * cell
        val y = top + row * cell
        squarePaint.color = if ((row + col) % 2 == 0) light else dark
        canvas.drawRect(x, y, x + cell, y + cell, squarePaint)

        if (index == lastFrom || index == lastTo) {
          squarePaint.color = Color.argb(105, Color.red(highlight), Color.green(highlight), Color.blue(highlight))
          canvas.drawRect(x, y, x + cell, y + cell, squarePaint)
        }

        val piece = position[index]
        if (piece != '.') {
          val glyph = when (piece) {
            'K' -> "♔"; 'Q' -> "♕"; 'R' -> "♖"; 'B' -> "♗"; 'N' -> "♘"; 'P' -> "♙"
            'k' -> "♚"; 'q' -> "♛"; 'r' -> "♜"; 'b' -> "♝"; 'n' -> "♞"; 'p' -> "♟"
            else -> ""
          }
          piecePaint.textSize = cell * 0.78f
          piecePaint.color = if (piece.isUpperCase()) Color.rgb(55, 48, 40) else Color.rgb(238, 236, 228)
          piecePaint.style = Paint.Style.STROKE
          piecePaint.strokeWidth = if (piece.isUpperCase()) 1.8f else 0.8f
          val metrics = piecePaint.fontMetrics
          val baseline = y + cell / 2f - (metrics.ascent + metrics.descent) / 2f
          canvas.drawText(glyph, x + cell / 2f, baseline, piecePaint)
          piecePaint.style = Paint.Style.FILL
          piecePaint.color = if (piece.isUpperCase()) Color.rgb(250, 248, 239) else Color.rgb(25, 24, 22)
          canvas.drawText(glyph, x + cell / 2f, baseline, piecePaint)
        }
      }
    }
    canvas.drawRect(left, top, left + size, top + size, borderPaint)
  }

  private fun square(text: String): Int = (text[1] - '1') * 8 + (text[0] - 'a')
}
}{engineIds[opponentName]}", opponentWins[opponentName] ?: 0)
            .putInt("draws", draws)
            .apply()
          appendLog("\n$resultText\n")
          appendLog("Итог партии: 777ChessEngine ${if (result777 > 0) "1" else if (result777 < 0) "0" else "½"} : ${if (result777 < 0) "1" else if (result777 > 0) "0" else "½"} Stockfish\n")
        } finally {
          engine777.close()
          stockfish.close()
        }
      }
    } catch (error: Exception) {
      if (!stopRequested.get()) errorMessage = error.message ?: error.javaClass.simpleName
    }

    runOnUiThread {
      startButton.isEnabled = true
      stopButton.isEnabled = false
      status.text = when {
        errorMessage != null -> "Ошибка запуска или работы движка: $errorMessage"
        stopRequested.get() -> "Матч остановлен. Завершено партий: $completed."
        else -> "Матч завершён: 777ChessEngine $series777 — $seriesDraws — $seriesStockfish Stockfish."
      }
      showScore()
    }
  }

  private fun appendLog(line: String) {
    runOnUiThread {
      logView.append(line)
    }
  }

  private fun updateStatus(message: String) {
    runOnUiThread { status.text = message }
  }

  private fun updateBoard(position: CharArray, lastMove: String?) {
    runOnUiThread { boardView.setPosition(position, lastMove) }
  }

  private fun showScore() {
    if (!::scoreView.isInitialized) return
    scoreView.text = "Общий счёт\n777ChessEngine: $wins777 побед · ничьих: $draws · Stockfish 19: $winsStockfish побед"
  }

  private fun showLicenses() {
    val license = try {
      assets.open("third_party/stockfish/Copying.txt").bufferedReader().use { it.readText() }
    } catch (_: Exception) {
      "Полный текст GPL-3.0 приложен к исходному архиву сборки."
    }
    AlertDialog.Builder(this)
      .setTitle("Stockfish 19 — GPL-3.0")
      .setMessage("Stockfish — отдельный UCI-движок проекта official-stockfish/Stockfish.\n\n" +
        "Соответствующий исходный код и нейросетевая сеть включены в отдельный архив исходников GitHub Actions.\n\n" +
        license.take(7000))
      .setPositiveButton("Закрыть", null)
      .show()
  }

  override fun onDestroy() {
    stopRequested.set(true)
    super.onDestroy()
  }

  private fun dp(value: Int): Int =
    (value * resources.displayMetrics.density + 0.5f).toInt()
}

private class UciEngine(
  private val activity: Activity,
  private val binaryName: String,
  private val stopRequested: AtomicBoolean
) {
  private var process: Process? = null
  private var writer: BufferedWriter? = null
  private val lines = LinkedBlockingQueue<String>()
  @Volatile private var readerThread: Thread? = null

  fun start() {
    checkRunning()
    val executable = File(activity.applicationInfo.nativeLibraryDir, binaryName)
    if (!executable.exists()) throw IllegalStateException("Не найден файл движка: $binaryName")
    if (!executable.canExecute()) throw IllegalStateException("Android не разрешил запуск $binaryName")
    process = ProcessBuilder(executable.absolutePath)
      .directory(activity.filesDir)
      .redirectErrorStream(true)
      .start()
    writer = BufferedWriter(OutputStreamWriter(process!!.outputStream))
    readerThread = Thread {
      try {
        BufferedReader(InputStreamReader(process!!.inputStream)).use { reader ->
          while (true) {
            val line = reader.readLine() ?: break
            lines.offer(line)
          }
        }
      } catch (_: Exception) { }
    }.apply {
      name = "uci-reader-$binaryName"
      isDaemon = true
      start()
    }
    send("uci")
    awaitLine("uciok", 30)
    send("isready")
    awaitLine("readyok", 30)
  }

  fun newGame() {
    send("ucinewgame")
    send("isready")
    awaitLine("readyok", 30)
  }

  fun bestMove(moves: List<String>, depth: Int): String {
    checkRunning()
    val position = if (moves.isEmpty()) "position startpos" else "position startpos moves ${moves.joinToString(" ")}"
    send(position)
    send("go depth $depth")
    val deadline = System.nanoTime() + TimeUnit.SECONDS.toNanos(90)
    while (System.nanoTime() < deadline) {
      checkRunning()
      val line = lines.poll(150, TimeUnit.MILLISECONDS) ?: continue
      if (line.startsWith("bestmove ")) return line.substringAfter("bestmove ").trim().substringBefore(' ')
    }
    throw IllegalStateException("$binaryName не ответил за 90 секунд")
  }

  private fun awaitLine(prefix: String, timeoutSeconds: Long) {
    val deadline = System.nanoTime() + TimeUnit.SECONDS.toNanos(timeoutSeconds)
    while (System.nanoTime() < deadline) {
      checkRunning()
      val line = lines.poll(150, TimeUnit.MILLISECONDS) ?: continue
      if (line.startsWith(prefix)) return
    }
    throw IllegalStateException("Тайм-аут ожидания $prefix от $binaryName")
  }

  private fun send(command: String) {
    checkRunning()
    writer?.apply {
      write(command)
      newLine()
      flush()
    } ?: throw IllegalStateException("Канал UCI не открыт: $binaryName")
  }

  private fun checkRunning() {
    if (stopRequested.get()) throw InterruptedException("Матч остановлен")
    if (process != null && process?.isAlive == false) {
      throw IllegalStateException("$binaryName неожиданно завершился")
    }
  }

  fun close() {
    try { writer?.write("quit\n"); writer?.flush() } catch (_: Exception) { }
    try { process?.destroy() } catch (_: Exception) { }
    try {
      if (process?.isAlive == true) process?.destroyForcibly()
    } catch (_: Exception) { }
    try { writer?.close() } catch (_: Exception) { }
    process = null
    writer = null
  }
}

private class ChessPosition {
  private val board = CharArray(64) { '.' }
  var whiteToMove = true
    private set
  var halfmoveClock = 0
    private set
  private var castling = "KQkq"
  private var enPassant = -1
  private val repetitions = mutableMapOf<String, Int>()

  init {
    val back = "RNBQKBNR"
    for (file in 0..7) {
      board[file] = back[file]
      board[8 + file] = 'P'
      board[48 + file] = 'p'
      board[56 + file] = back[file].lowercaseChar()
    }
    recordPosition()
  }

  fun applyMove(uci: String) {
    val from = square(uci.substring(0, 2))
    val to = square(uci.substring(2, 4))
    val piece = board[from]
    var captured = board[to]
    val fromFile = from % 8
    val toFile = to % 8
    val isWhite = piece.isUpperCase()

    if (piece.uppercaseChar() == 'P' && to == enPassant && captured == '.') {
      val captureSquare = to + if (isWhite) -8 else 8
      captured = board[captureSquare]
      board[captureSquare] = '.'
    }
    if (piece.uppercaseChar() == 'K' && kotlin.math.abs(toFile - fromFile) == 2) {
      if (toFile == 6) {
        board[from + 1] = board[from + 3]
        board[from + 3] = '.'
      } else {
        board[from - 1] = board[from - 4]
        board[from - 4] = '.'
      }
    }

    board[to] = if (uci.length >= 5 && uci[4].isLetter()) {
      if (isWhite) uci[4].uppercaseChar() else uci[4].lowercaseChar()
    } else piece
    board[from] = '.'

    fun removeRight(right: Char) { castling = castling.replace(right.toString(), "") }
    when (piece) {
      'K' -> { removeRight('K'); removeRight('Q') }
      'k' -> { removeRight('k'); removeRight('q') }
    }
    when (from) {
      0 -> removeRight('Q')
      7 -> removeRight('K')
      56 -> removeRight('q')
      63 -> removeRight('k')
    }
    when (to) {
      0 -> removeRight('Q')
      7 -> removeRight('K')
      56 -> removeRight('q')
      63 -> removeRight('k')
    }

    enPassant = if (piece.uppercaseChar() == 'P' && kotlin.math.abs(to - from) == 16) (from + to) / 2 else -1
    halfmoveClock = if (piece.uppercaseChar() == 'P' || captured != '.') 0 else halfmoveClock + 1
    whiteToMove = !whiteToMove
    recordPosition()
  }

  fun snapshot(): CharArray = board.copyOf()

  fun repetitionCount(): Int = repetitions[positionKey()] ?: 0

  fun isInCheck(white: Boolean): Boolean {
    val king = board.indexOf(if (white) 'K' else 'k')
    return king < 0 || isAttacked(king, !white)
  }

  private fun isAttacked(target: Int, byWhite: Boolean): Boolean {
    val file = target % 8
    val rank = target / 8
    val pawnRank = rank + if (byWhite) -1 else 1
    for (df in intArrayOf(-1, 1)) {
      val f = file + df
      if (f in 0..7 && pawnRank in 0..7 && board[pawnRank * 8 + f] == if (byWhite) 'P' else 'p') return true
    }
    val knightOffsets = arrayOf(
      intArrayOf(1, 2), intArrayOf(2, 1), intArrayOf(2, -1), intArrayOf(1, -2),
      intArrayOf(-1, -2), intArrayOf(-2, -1), intArrayOf(-2, 1), intArrayOf(-1, 2)
    )
    for (d in knightOffsets) {
      val f = file + d[0]
      val r = rank + d[1]
      if (f in 0..7 && r in 0..7 && board[r * 8 + f] == if (byWhite) 'N' else 'n') return true
    }
    val directions = arrayOf(
      intArrayOf(1, 0), intArrayOf(-1, 0), intArrayOf(0, 1), intArrayOf(0, -1),
      intArrayOf(1, 1), intArrayOf(1, -1), intArrayOf(-1, 1), intArrayOf(-1, -1)
    )
    for (i in directions.indices) {
      val d = directions[i]
      var f = file + d[0]
      var r = rank + d[1]
      var distance = 1
      while (f in 0..7 && r in 0..7) {
        val p = board[r * 8 + f]
        if (p != '.') {
          if (p.isUpperCase() == byWhite) {
            val kind = p.uppercaseChar()
            if (kind == 'Q' || (i < 4 && kind == 'R') || (i >= 4 && kind == 'B') ||
              (distance == 1 && kind == 'K')) return true
          }
          break
        }
        f += d[0]
        r += d[1]
        distance++
      }
    }
    return false
  }

  private fun recordPosition() {
    val key = positionKey()
    repetitions[key] = (repetitions[key] ?: 0) + 1
  }

  private fun positionKey(): String =
    board.concatToString() + (if (whiteToMove) " w " else " b ") +
      castling + " " + enPassant

  private fun square(text: String): Int =
    (text[1] - '1') * 8 + (text[0] - 'a')
}


private class ChessBoardView(context: android.content.Context) : View(context) {
  private val squarePaint = Paint(Paint.ANTI_ALIAS_FLAG)
  private val piecePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
    textAlign = Paint.Align.CENTER
    typeface = Typeface.create("serif", Typeface.NORMAL)
  }
  private val borderPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
    color = Color.rgb(65, 53, 42)
    style = Paint.Style.STROKE
    strokeWidth = 3f
  }
  private var position = CharArray(64) { '.' }
  private var lastFrom = -1
  private var lastTo = -1

  fun setPosition(board: CharArray, move: String?) {
    position = board.copyOf()
    lastFrom = if (move != null && move.length >= 4) square(move.substring(0, 2)) else -1
    lastTo = if (move != null && move.length >= 4) square(move.substring(2, 4)) else -1
    contentDescription = "Шахматная доска. Последний ход: ${move ?: "нет"}"
    invalidate()
  }

  override fun onDraw(canvas: Canvas) {
    super.onDraw(canvas)
    val size = minOf(width.toFloat(), height.toFloat())
    val left = (width - size) / 2f
    val top = (height - size) / 2f
    val cell = size / 8f
    val light = Color.rgb(238, 216, 181)
    val dark = Color.rgb(151, 105, 72)
    val highlight = Color.rgb(235, 205, 85)

    for (row in 0..7) {
      for (col in 0..7) {
        val index = (7 - row) * 8 + col
        val x = left + col * cell
        val y = top + row * cell
        squarePaint.color = if ((row + col) % 2 == 0) light else dark
        canvas.drawRect(x, y, x + cell, y + cell, squarePaint)

        if (index == lastFrom || index == lastTo) {
          squarePaint.color = Color.argb(105, Color.red(highlight), Color.green(highlight), Color.blue(highlight))
          canvas.drawRect(x, y, x + cell, y + cell, squarePaint)
        }

        val piece = position[index]
        if (piece != '.') {
          val glyph = when (piece) {
            'K' -> "♔"; 'Q' -> "♕"; 'R' -> "♖"; 'B' -> "♗"; 'N' -> "♘"; 'P' -> "♙"
            'k' -> "♚"; 'q' -> "♛"; 'r' -> "♜"; 'b' -> "♝"; 'n' -> "♞"; 'p' -> "♟"
            else -> ""
          }
          piecePaint.textSize = cell * 0.78f
          piecePaint.color = if (piece.isUpperCase()) Color.rgb(55, 48, 40) else Color.rgb(238, 236, 228)
          piecePaint.style = Paint.Style.STROKE
          piecePaint.strokeWidth = if (piece.isUpperCase()) 1.8f else 0.8f
          val metrics = piecePaint.fontMetrics
          val baseline = y + cell / 2f - (metrics.ascent + metrics.descent) / 2f
          canvas.drawText(glyph, x + cell / 2f, baseline, piecePaint)
          piecePaint.style = Paint.Style.FILL
          piecePaint.color = if (piece.isUpperCase()) Color.rgb(250, 248, 239) else Color.rgb(25, 24, 22)
          canvas.drawText(glyph, x + cell / 2f, baseline, piecePaint)
        }
      }
    }
    canvas.drawRect(left, top, left + size, top + size, borderPaint)
  }

  private fun square(text: String): Int = (text[1] - '1') * 8 + (text[0] - 'a')
}
}{engineIds[name]}", 0)
    draws = prefs.getInt("draws", 0)
    buildUi()
    showScore()
  }

  private fun buildUi() {
    val root = LinearLayout(this).apply {
      orientation = LinearLayout.VERTICAL
      setPadding(dp(16), dp(20), dp(16), dp(14))
      setBackgroundColor(Color.rgb(245, 242, 234))
    }
    root.addView(TextView(this).apply {
      text = "777 Chess Battle"
      textSize = 26f
      typeface = Typeface.DEFAULT_BOLD
      setTextColor(Color.rgb(35, 38, 42))
    })
    root.addView(TextView(this).apply {
      text = "Автоматический матч: 777ChessEngine против Stockfish 19"
      textSize = 15f
      setTextColor(Color.rgb(65, 68, 72))
      setPadding(0, dp(7), 0, dp(12))
    })

    scoreView = TextView(this).apply {
      textSize = 16f
      typeface = Typeface.DEFAULT_BOLD
      setTextColor(Color.rgb(35, 38, 42))
      setPadding(dp(10), dp(10), dp(10), dp(10))
      setBackgroundColor(Color.rgb(232, 225, 211))
    }
    root.addView(scoreView)

    boardView = ChessBoardView(this)
    boardView.setPosition(ChessPosition().snapshot(), null)
    root.addView(boardView, LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, dp(340)))

    status = TextView(this).apply {
      text = "Готов к матчу. Будут сыграны две партии — по одной каждым цветом."
      textSize = 14f
      setTextColor(Color.rgb(45, 48, 52))
      setPadding(0, dp(12), 0, dp(10))
    }
    root.addView(status)

    val buttons = LinearLayout(this).apply { orientation = LinearLayout.HORIZONTAL }
    startButton = Button(this).apply {
      text = "Начать матч"
      layoutParams = LinearLayout.LayoutParams(0, dp(52), 1f)
      setOnClickListener { startMatch() }
    }
    stopButton = Button(this).apply {
      text = "Остановить"
      isEnabled = false
      layoutParams = LinearLayout.LayoutParams(0, dp(52), 1f)
      setOnClickListener { stopMatch() }
    }
    buttons.addView(startButton)
    buttons.addView(stopButton)
    root.addView(buttons)

    root.addView(TextView(this).apply {
      text = "ХОД ПАРТИЙ"
      textSize = 13f
      typeface = Typeface.DEFAULT_BOLD
      setTextColor(Color.rgb(75, 75, 75))
      setPadding(0, dp(12), 0, dp(6))
    })

    val scroll = ScrollView(this).apply {
      isFillViewport = true
      setBackgroundColor(Color.WHITE)
    }
    logView = TextView(this).apply {
      text = "Здесь появятся ходы и результаты."
      textSize = 14f
      typeface = Typeface.MONOSPACE
      setTextColor(Color.rgb(35, 38, 42))
      setPadding(dp(10), dp(10), dp(10), dp(10))
      gravity = Gravity.TOP
    }
    scroll.addView(logView)
    root.addView(scroll, LinearLayout.LayoutParams(
      LinearLayout.LayoutParams.MATCH_PARENT, 0, 1f
    ))

    root.addView(Button(this).apply {
      text = "Лицензия и сведения"
      setOnClickListener { showLicenses() }
    })
    setContentView(root)
  }

  private fun startMatch() {
    if (matchThread?.isAlive == true) return
    stopRequested.set(false)
    startButton.isEnabled = false
    stopButton.isEnabled = true
    logView.text = ""
    status.text = "Запускаю оба шахматных движка…"
    matchThread = Thread { runMatch() }.apply {
      name = "777-chess-battle"
      start()
    }
  }

  private fun stopMatch() {
    stopRequested.set(true)
    status.text = "Останавливаю матч…"
    stopButton.isEnabled = false
  }

  private fun runMatch() {
    var series777 = 0
    var seriesStockfish = 0
    var seriesDraws = 0
    var completed = 0
    var errorMessage: String? = null

    try {
      for (gameIndex in 0 until 2) {
        if (stopRequested.get()) break
        val whiteIs777 = gameIndex == 0
        val whiteName = if (whiteIs777) "777ChessEngine" else "Stockfish 19"
        val blackName = if (whiteIs777) "Stockfish 19" else "777ChessEngine"
        appendLog("\nПАРТИЯ ${gameIndex + 1}/2 — белые: $whiteName; чёрные: $blackName\n")

        val engine777 = UciEngine(this, "lib777engine.so", stopRequested)
        val stockfish = UciEngine(this, "libstockfish.so", stopRequested)
        try {
          engine777.start()
          stockfish.start()
          engine777.newGame()
          stockfish.newGame()

          val moves = mutableListOf<String>()
          val position = ChessPosition()
          updateBoard(position.snapshot(), null)
          var resultText = "Партия остановлена"
          var result777 = 0

          for (ply in 0 until 200) {
            if (stopRequested.get()) break
            val whiteToMove = position.whiteToMove
            val is777Turn = if (whiteToMove) whiteIs777 else !whiteIs777
            val active = if (is777Turn) engine777 else stockfish
            val move = active.bestMove(moves, 5)

            if (move == "0000" || move == "(none)" || move.length < 4) {
              if (position.isInCheck(whiteToMove)) {
                val winnerIs777 = !is777Turn
                result777 = if (winnerIs777) 1 else -1
                resultText = if (winnerIs777) "Мат! Победа 777ChessEngine" else "Мат! Победа Stockfish 19"
              } else {
                resultText = "Пат — ничья"
              }
              break
            }

            position.applyMove(move)
            moves.add(move)
            updateBoard(position.snapshot(), move)
            if (position.halfmoveClock >= 100 || position.repetitionCount() >= 3) {
              resultText = if (position.halfmoveClock >= 100) "Правило 50 ходов — ничья" else "Троекратное повторение — ничья"
              break
            }
            if (ply == 199) resultText = "Достигнут лимит ходов — ничья"

            val moveNumber = (ply / 2) + 1
            val prefix = if (ply % 2 == 0) "$moveNumber. " else ""
            appendLog(prefix + move + if (ply % 2 == 1) "\n" else " ")
            updateStatus("Партия ${gameIndex + 1}/2 · ход $moveNumber · глубина 5")
          }

          if (stopRequested.get()) break
          completed++
          when {
            result777 > 0 -> { series777++; wins777++ }
            result777 < 0 -> { seriesStockfish++; winsStockfish++ }
            else -> { seriesDraws++; draws++ }
          }
          prefs.edit()
            .putInt("wins_777", wins777)
            .putInt("wins_stockfish", winsStockfish)
            .putInt("draws", draws)
            .apply()
          appendLog("\n$resultText\n")
          appendLog("Итог партии: 777ChessEngine ${if (result777 > 0) "1" else if (result777 < 0) "0" else "½"} : ${if (result777 < 0) "1" else if (result777 > 0) "0" else "½"} Stockfish\n")
        } finally {
          engine777.close()
          stockfish.close()
        }
      }
    } catch (error: Exception) {
      if (!stopRequested.get()) errorMessage = error.message ?: error.javaClass.simpleName
    }

    runOnUiThread {
      startButton.isEnabled = true
      stopButton.isEnabled = false
      status.text = when {
        errorMessage != null -> "Ошибка запуска или работы движка: $errorMessage"
        stopRequested.get() -> "Матч остановлен. Завершено партий: $completed."
        else -> "Матч завершён: 777ChessEngine $series777 — $seriesDraws — $seriesStockfish Stockfish."
      }
      showScore()
    }
  }

  private fun appendLog(line: String) {
    runOnUiThread {
      logView.append(line)
    }
  }

  private fun updateStatus(message: String) {
    runOnUiThread { status.text = message }
  }

  private fun updateBoard(position: CharArray, lastMove: String?) {
    runOnUiThread { boardView.setPosition(position, lastMove) }
  }

  private fun showScore() {
    if (!::scoreView.isInitialized) return
    scoreView.text = "Общий счёт\n777ChessEngine: $wins777 побед · ничьих: $draws · Stockfish 19: $winsStockfish побед"
  }

  private fun showLicenses() {
    val license = try {
      assets.open("third_party/stockfish/Copying.txt").bufferedReader().use { it.readText() }
    } catch (_: Exception) {
      "Полный текст GPL-3.0 приложен к исходному архиву сборки."
    }
    AlertDialog.Builder(this)
      .setTitle("Stockfish 19 — GPL-3.0")
      .setMessage("Stockfish — отдельный UCI-движок проекта official-stockfish/Stockfish.\n\n" +
        "Соответствующий исходный код и нейросетевая сеть включены в отдельный архив исходников GitHub Actions.\n\n" +
        license.take(7000))
      .setPositiveButton("Закрыть", null)
      .show()
  }

  override fun onDestroy() {
    stopRequested.set(true)
    super.onDestroy()
  }

  private fun dp(value: Int): Int =
    (value * resources.displayMetrics.density + 0.5f).toInt()
}

private class UciEngine(
  private val activity: Activity,
  private val binaryName: String,
  private val stopRequested: AtomicBoolean
) {
  private var process: Process? = null
  private var writer: BufferedWriter? = null
  private val lines = LinkedBlockingQueue<String>()
  @Volatile private var readerThread: Thread? = null

  fun start() {
    checkRunning()
    val executable = File(activity.applicationInfo.nativeLibraryDir, binaryName)
    if (!executable.exists()) throw IllegalStateException("Не найден файл движка: $binaryName")
    if (!executable.canExecute()) throw IllegalStateException("Android не разрешил запуск $binaryName")
    process = ProcessBuilder(executable.absolutePath)
      .directory(activity.filesDir)
      .redirectErrorStream(true)
      .start()
    writer = BufferedWriter(OutputStreamWriter(process!!.outputStream))
    readerThread = Thread {
      try {
        BufferedReader(InputStreamReader(process!!.inputStream)).use { reader ->
          while (true) {
            val line = reader.readLine() ?: break
            lines.offer(line)
          }
        }
      } catch (_: Exception) { }
    }.apply {
      name = "uci-reader-$binaryName"
      isDaemon = true
      start()
    }
    send("uci")
    awaitLine("uciok", 30)
    send("isready")
    awaitLine("readyok", 30)
  }

  fun newGame() {
    send("ucinewgame")
    send("isready")
    awaitLine("readyok", 30)
  }

  fun bestMove(moves: List<String>, depth: Int): String {
    checkRunning()
    val position = if (moves.isEmpty()) "position startpos" else "position startpos moves ${moves.joinToString(" ")}"
    send(position)
    send("go depth $depth")
    val deadline = System.nanoTime() + TimeUnit.SECONDS.toNanos(90)
    while (System.nanoTime() < deadline) {
      checkRunning()
      val line = lines.poll(150, TimeUnit.MILLISECONDS) ?: continue
      if (line.startsWith("bestmove ")) return line.substringAfter("bestmove ").trim().substringBefore(' ')
    }
    throw IllegalStateException("$binaryName не ответил за 90 секунд")
  }

  private fun awaitLine(prefix: String, timeoutSeconds: Long) {
    val deadline = System.nanoTime() + TimeUnit.SECONDS.toNanos(timeoutSeconds)
    while (System.nanoTime() < deadline) {
      checkRunning()
      val line = lines.poll(150, TimeUnit.MILLISECONDS) ?: continue
      if (line.startsWith(prefix)) return
    }
    throw IllegalStateException("Тайм-аут ожидания $prefix от $binaryName")
  }

  private fun send(command: String) {
    checkRunning()
    writer?.apply {
      write(command)
      newLine()
      flush()
    } ?: throw IllegalStateException("Канал UCI не открыт: $binaryName")
  }

  private fun checkRunning() {
    if (stopRequested.get()) throw InterruptedException("Матч остановлен")
    if (process != null && process?.isAlive == false) {
      throw IllegalStateException("$binaryName неожиданно завершился")
    }
  }

  fun close() {
    try { writer?.write("quit\n"); writer?.flush() } catch (_: Exception) { }
    try { process?.destroy() } catch (_: Exception) { }
    try {
      if (process?.isAlive == true) process?.destroyForcibly()
    } catch (_: Exception) { }
    try { writer?.close() } catch (_: Exception) { }
    process = null
    writer = null
  }
}

private class ChessPosition {
  private val board = CharArray(64) { '.' }
  var whiteToMove = true
    private set
  var halfmoveClock = 0
    private set
  private var castling = "KQkq"
  private var enPassant = -1
  private val repetitions = mutableMapOf<String, Int>()

  init {
    val back = "RNBQKBNR"
    for (file in 0..7) {
      board[file] = back[file]
      board[8 + file] = 'P'
      board[48 + file] = 'p'
      board[56 + file] = back[file].lowercaseChar()
    }
    recordPosition()
  }

  fun applyMove(uci: String) {
    val from = square(uci.substring(0, 2))
    val to = square(uci.substring(2, 4))
    val piece = board[from]
    var captured = board[to]
    val fromFile = from % 8
    val toFile = to % 8
    val isWhite = piece.isUpperCase()

    if (piece.uppercaseChar() == 'P' && to == enPassant && captured == '.') {
      val captureSquare = to + if (isWhite) -8 else 8
      captured = board[captureSquare]
      board[captureSquare] = '.'
    }
    if (piece.uppercaseChar() == 'K' && kotlin.math.abs(toFile - fromFile) == 2) {
      if (toFile == 6) {
        board[from + 1] = board[from + 3]
        board[from + 3] = '.'
      } else {
        board[from - 1] = board[from - 4]
        board[from - 4] = '.'
      }
    }

    board[to] = if (uci.length >= 5 && uci[4].isLetter()) {
      if (isWhite) uci[4].uppercaseChar() else uci[4].lowercaseChar()
    } else piece
    board[from] = '.'

    fun removeRight(right: Char) { castling = castling.replace(right.toString(), "") }
    when (piece) {
      'K' -> { removeRight('K'); removeRight('Q') }
      'k' -> { removeRight('k'); removeRight('q') }
    }
    when (from) {
      0 -> removeRight('Q')
      7 -> removeRight('K')
      56 -> removeRight('q')
      63 -> removeRight('k')
    }
    when (to) {
      0 -> removeRight('Q')
      7 -> removeRight('K')
      56 -> removeRight('q')
      63 -> removeRight('k')
    }

    enPassant = if (piece.uppercaseChar() == 'P' && kotlin.math.abs(to - from) == 16) (from + to) / 2 else -1
    halfmoveClock = if (piece.uppercaseChar() == 'P' || captured != '.') 0 else halfmoveClock + 1
    whiteToMove = !whiteToMove
    recordPosition()
  }

  fun snapshot(): CharArray = board.copyOf()

  fun repetitionCount(): Int = repetitions[positionKey()] ?: 0

  fun isInCheck(white: Boolean): Boolean {
    val king = board.indexOf(if (white) 'K' else 'k')
    return king < 0 || isAttacked(king, !white)
  }

  private fun isAttacked(target: Int, byWhite: Boolean): Boolean {
    val file = target % 8
    val rank = target / 8
    val pawnRank = rank + if (byWhite) -1 else 1
    for (df in intArrayOf(-1, 1)) {
      val f = file + df
      if (f in 0..7 && pawnRank in 0..7 && board[pawnRank * 8 + f] == if (byWhite) 'P' else 'p') return true
    }
    val knightOffsets = arrayOf(
      intArrayOf(1, 2), intArrayOf(2, 1), intArrayOf(2, -1), intArrayOf(1, -2),
      intArrayOf(-1, -2), intArrayOf(-2, -1), intArrayOf(-2, 1), intArrayOf(-1, 2)
    )
    for (d in knightOffsets) {
      val f = file + d[0]
      val r = rank + d[1]
      if (f in 0..7 && r in 0..7 && board[r * 8 + f] == if (byWhite) 'N' else 'n') return true
    }
    val directions = arrayOf(
      intArrayOf(1, 0), intArrayOf(-1, 0), intArrayOf(0, 1), intArrayOf(0, -1),
      intArrayOf(1, 1), intArrayOf(1, -1), intArrayOf(-1, 1), intArrayOf(-1, -1)
    )
    for (i in directions.indices) {
      val d = directions[i]
      var f = file + d[0]
      var r = rank + d[1]
      var distance = 1
      while (f in 0..7 && r in 0..7) {
        val p = board[r * 8 + f]
        if (p != '.') {
          if (p.isUpperCase() == byWhite) {
            val kind = p.uppercaseChar()
            if (kind == 'Q' || (i < 4 && kind == 'R') || (i >= 4 && kind == 'B') ||
              (distance == 1 && kind == 'K')) return true
          }
          break
        }
        f += d[0]
        r += d[1]
        distance++
      }
    }
    return false
  }

  private fun recordPosition() {
    val key = positionKey()
    repetitions[key] = (repetitions[key] ?: 0) + 1
  }

  private fun positionKey(): String =
    board.concatToString() + (if (whiteToMove) " w " else " b ") +
      castling + " " + enPassant

  private fun square(text: String): Int =
    (text[1] - '1') * 8 + (text[0] - 'a')
}


private class ChessBoardView(context: android.content.Context) : View(context) {
  private val squarePaint = Paint(Paint.ANTI_ALIAS_FLAG)
  private val piecePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
    textAlign = Paint.Align.CENTER
    typeface = Typeface.create("serif", Typeface.NORMAL)
  }
  private val borderPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
    color = Color.rgb(65, 53, 42)
    style = Paint.Style.STROKE
    strokeWidth = 3f
  }
  private var position = CharArray(64) { '.' }
  private var lastFrom = -1
  private var lastTo = -1

  fun setPosition(board: CharArray, move: String?) {
    position = board.copyOf()
    lastFrom = if (move != null && move.length >= 4) square(move.substring(0, 2)) else -1
    lastTo = if (move != null && move.length >= 4) square(move.substring(2, 4)) else -1
    contentDescription = "Шахматная доска. Последний ход: ${move ?: "нет"}"
    invalidate()
  }

  override fun onDraw(canvas: Canvas) {
    super.onDraw(canvas)
    val size = minOf(width.toFloat(), height.toFloat())
    val left = (width - size) / 2f
    val top = (height - size) / 2f
    val cell = size / 8f
    val light = Color.rgb(238, 216, 181)
    val dark = Color.rgb(151, 105, 72)
    val highlight = Color.rgb(235, 205, 85)

    for (row in 0..7) {
      for (col in 0..7) {
        val index = (7 - row) * 8 + col
        val x = left + col * cell
        val y = top + row * cell
        squarePaint.color = if ((row + col) % 2 == 0) light else dark
        canvas.drawRect(x, y, x + cell, y + cell, squarePaint)

        if (index == lastFrom || index == lastTo) {
          squarePaint.color = Color.argb(105, Color.red(highlight), Color.green(highlight), Color.blue(highlight))
          canvas.drawRect(x, y, x + cell, y + cell, squarePaint)
        }

        val piece = position[index]
        if (piece != '.') {
          val glyph = when (piece) {
            'K' -> "♔"; 'Q' -> "♕"; 'R' -> "♖"; 'B' -> "♗"; 'N' -> "♘"; 'P' -> "♙"
            'k' -> "♚"; 'q' -> "♛"; 'r' -> "♜"; 'b' -> "♝"; 'n' -> "♞"; 'p' -> "♟"
            else -> ""
          }
          piecePaint.textSize = cell * 0.78f
          piecePaint.color = if (piece.isUpperCase()) Color.rgb(55, 48, 40) else Color.rgb(238, 236, 228)
          piecePaint.style = Paint.Style.STROKE
          piecePaint.strokeWidth = if (piece.isUpperCase()) 1.8f else 0.8f
          val metrics = piecePaint.fontMetrics
          val baseline = y + cell / 2f - (metrics.ascent + metrics.descent) / 2f
          canvas.drawText(glyph, x + cell / 2f, baseline, piecePaint)
          piecePaint.style = Paint.Style.FILL
          piecePaint.color = if (piece.isUpperCase()) Color.rgb(250, 248, 239) else Color.rgb(25, 24, 22)
          canvas.drawText(glyph, x + cell / 2f, baseline, piecePaint)
        }
      }
    }
    canvas.drawRect(left, top, left + size, top + size, borderPaint)
  }

  private fun square(text: String): Int = (text[1] - '1') * 8 + (text[0] - 'a')
}
}opponentName"
              } else {
                resultText = "Пат — ничья"
              }
              break
            }

            position.applyMove(move)
            moves.add(move)
            updateBoard(position.snapshot(), move)
            if (position.halfmoveClock >= 100 || position.repetitionCount() >= 3) {
              resultText = if (position.halfmoveClock >= 100) "Правило 50 ходов — ничья" else "Троекратное повторение — ничья"
              break
            }
            if (ply == 199) resultText = "Достигнут лимит ходов — ничья"

            val moveNumber = (ply / 2) + 1
            val prefix = if (ply % 2 == 0) "$moveNumber. " else ""
            appendLog(prefix + move + if (ply % 2 == 1) "\n" else " ")
            updateStatus("Партия ${gameIndex + 1}/2 · ход $moveNumber · глубина 5")
          }

          if (stopRequested.get()) break
          completed++
          when {
            result777 > 0 -> { series777++; wins777++ }
            result777 < 0 -> { seriesStockfish++; winsStockfish++ }
            else -> { seriesDraws++; draws++ }
          }
          prefs.edit()
            .putInt("wins_777", wins777)
            .putInt("wins_stockfish", winsStockfish)
            .putInt("draws", draws)
            .apply()
          appendLog("\n$resultText\n")
          appendLog("Итог партии: 777ChessEngine ${if (result777 > 0) "1" else if (result777 < 0) "0" else "½"} : ${if (result777 < 0) "1" else if (result777 > 0) "0" else "½"} Stockfish\n")
        } finally {
          engine777.close()
          stockfish.close()
        }
      }
    } catch (error: Exception) {
      if (!stopRequested.get()) errorMessage = error.message ?: error.javaClass.simpleName
    }

    runOnUiThread {
      startButton.isEnabled = true
      stopButton.isEnabled = false
      status.text = when {
        errorMessage != null -> "Ошибка запуска или работы движка: $errorMessage"
        stopRequested.get() -> "Матч остановлен. Завершено партий: $completed."
        else -> "Матч завершён: 777ChessEngine $series777 — $seriesDraws — $seriesStockfish Stockfish."
      }
      showScore()
    }
  }

  private fun appendLog(line: String) {
    runOnUiThread {
      logView.append(line)
    }
  }

  private fun updateStatus(message: String) {
    runOnUiThread { status.text = message }
  }

  private fun updateBoard(position: CharArray, lastMove: String?) {
    runOnUiThread { boardView.setPosition(position, lastMove) }
  }

  private fun showScore() {
    if (!::scoreView.isInitialized) return
    scoreView.text = "Общий счёт\n777ChessEngine: $wins777 побед · ничьих: $draws · Stockfish 19: $winsStockfish побед"
  }

  private fun showLicenses() {
    val license = try {
      assets.open("third_party/stockfish/Copying.txt").bufferedReader().use { it.readText() }
    } catch (_: Exception) {
      "Полный текст GPL-3.0 приложен к исходному архиву сборки."
    }
    AlertDialog.Builder(this)
      .setTitle("Stockfish 19 — GPL-3.0")
      .setMessage("Stockfish — отдельный UCI-движок проекта official-stockfish/Stockfish.\n\n" +
        "Соответствующий исходный код и нейросетевая сеть включены в отдельный архив исходников GitHub Actions.\n\n" +
        license.take(7000))
      .setPositiveButton("Закрыть", null)
      .show()
  }

  override fun onDestroy() {
    stopRequested.set(true)
    super.onDestroy()
  }

  private fun dp(value: Int): Int =
    (value * resources.displayMetrics.density + 0.5f).toInt()
}

private class UciEngine(
  private val activity: Activity,
  private val binaryName: String,
  private val stopRequested: AtomicBoolean
) {
  private var process: Process? = null
  private var writer: BufferedWriter? = null
  private val lines = LinkedBlockingQueue<String>()
  @Volatile private var readerThread: Thread? = null

  fun start() {
    checkRunning()
    val executable = File(activity.applicationInfo.nativeLibraryDir, binaryName)
    if (!executable.exists()) throw IllegalStateException("Не найден файл движка: $binaryName")
    if (!executable.canExecute()) throw IllegalStateException("Android не разрешил запуск $binaryName")
    process = ProcessBuilder(executable.absolutePath)
      .directory(activity.filesDir)
      .redirectErrorStream(true)
      .start()
    writer = BufferedWriter(OutputStreamWriter(process!!.outputStream))
    readerThread = Thread {
      try {
        BufferedReader(InputStreamReader(process!!.inputStream)).use { reader ->
          while (true) {
            val line = reader.readLine() ?: break
            lines.offer(line)
          }
        }
      } catch (_: Exception) { }
    }.apply {
      name = "uci-reader-$binaryName"
      isDaemon = true
      start()
    }
    send("uci")
    awaitLine("uciok", 30)
    send("isready")
    awaitLine("readyok", 30)
  }

  fun newGame() {
    send("ucinewgame")
    send("isready")
    awaitLine("readyok", 30)
  }

  fun bestMove(moves: List<String>, depth: Int): String {
    checkRunning()
    val position = if (moves.isEmpty()) "position startpos" else "position startpos moves ${moves.joinToString(" ")}"
    send(position)
    send("go depth $depth")
    val deadline = System.nanoTime() + TimeUnit.SECONDS.toNanos(90)
    while (System.nanoTime() < deadline) {
      checkRunning()
      val line = lines.poll(150, TimeUnit.MILLISECONDS) ?: continue
      if (line.startsWith("bestmove ")) return line.substringAfter("bestmove ").trim().substringBefore(' ')
    }
    throw IllegalStateException("$binaryName не ответил за 90 секунд")
  }

  private fun awaitLine(prefix: String, timeoutSeconds: Long) {
    val deadline = System.nanoTime() + TimeUnit.SECONDS.toNanos(timeoutSeconds)
    while (System.nanoTime() < deadline) {
      checkRunning()
      val line = lines.poll(150, TimeUnit.MILLISECONDS) ?: continue
      if (line.startsWith(prefix)) return
    }
    throw IllegalStateException("Тайм-аут ожидания $prefix от $binaryName")
  }

  private fun send(command: String) {
    checkRunning()
    writer?.apply {
      write(command)
      newLine()
      flush()
    } ?: throw IllegalStateException("Канал UCI не открыт: $binaryName")
  }

  private fun checkRunning() {
    if (stopRequested.get()) throw InterruptedException("Матч остановлен")
    if (process != null && process?.isAlive == false) {
      throw IllegalStateException("$binaryName неожиданно завершился")
    }
  }

  fun close() {
    try { writer?.write("quit\n"); writer?.flush() } catch (_: Exception) { }
    try { process?.destroy() } catch (_: Exception) { }
    try {
      if (process?.isAlive == true) process?.destroyForcibly()
    } catch (_: Exception) { }
    try { writer?.close() } catch (_: Exception) { }
    process = null
    writer = null
  }
}

private class ChessPosition {
  private val board = CharArray(64) { '.' }
  var whiteToMove = true
    private set
  var halfmoveClock = 0
    private set
  private var castling = "KQkq"
  private var enPassant = -1
  private val repetitions = mutableMapOf<String, Int>()

  init {
    val back = "RNBQKBNR"
    for (file in 0..7) {
      board[file] = back[file]
      board[8 + file] = 'P'
      board[48 + file] = 'p'
      board[56 + file] = back[file].lowercaseChar()
    }
    recordPosition()
  }

  fun applyMove(uci: String) {
    val from = square(uci.substring(0, 2))
    val to = square(uci.substring(2, 4))
    val piece = board[from]
    var captured = board[to]
    val fromFile = from % 8
    val toFile = to % 8
    val isWhite = piece.isUpperCase()

    if (piece.uppercaseChar() == 'P' && to == enPassant && captured == '.') {
      val captureSquare = to + if (isWhite) -8 else 8
      captured = board[captureSquare]
      board[captureSquare] = '.'
    }
    if (piece.uppercaseChar() == 'K' && kotlin.math.abs(toFile - fromFile) == 2) {
      if (toFile == 6) {
        board[from + 1] = board[from + 3]
        board[from + 3] = '.'
      } else {
        board[from - 1] = board[from - 4]
        board[from - 4] = '.'
      }
    }

    board[to] = if (uci.length >= 5 && uci[4].isLetter()) {
      if (isWhite) uci[4].uppercaseChar() else uci[4].lowercaseChar()
    } else piece
    board[from] = '.'

    fun removeRight(right: Char) { castling = castling.replace(right.toString(), "") }
    when (piece) {
      'K' -> { removeRight('K'); removeRight('Q') }
      'k' -> { removeRight('k'); removeRight('q') }
    }
    when (from) {
      0 -> removeRight('Q')
      7 -> removeRight('K')
      56 -> removeRight('q')
      63 -> removeRight('k')
    }
    when (to) {
      0 -> removeRight('Q')
      7 -> removeRight('K')
      56 -> removeRight('q')
      63 -> removeRight('k')
    }

    enPassant = if (piece.uppercaseChar() == 'P' && kotlin.math.abs(to - from) == 16) (from + to) / 2 else -1
    halfmoveClock = if (piece.uppercaseChar() == 'P' || captured != '.') 0 else halfmoveClock + 1
    whiteToMove = !whiteToMove
    recordPosition()
  }

  fun snapshot(): CharArray = board.copyOf()

  fun repetitionCount(): Int = repetitions[positionKey()] ?: 0

  fun isInCheck(white: Boolean): Boolean {
    val king = board.indexOf(if (white) 'K' else 'k')
    return king < 0 || isAttacked(king, !white)
  }

  private fun isAttacked(target: Int, byWhite: Boolean): Boolean {
    val file = target % 8
    val rank = target / 8
    val pawnRank = rank + if (byWhite) -1 else 1
    for (df in intArrayOf(-1, 1)) {
      val f = file + df
      if (f in 0..7 && pawnRank in 0..7 && board[pawnRank * 8 + f] == if (byWhite) 'P' else 'p') return true
    }
    val knightOffsets = arrayOf(
      intArrayOf(1, 2), intArrayOf(2, 1), intArrayOf(2, -1), intArrayOf(1, -2),
      intArrayOf(-1, -2), intArrayOf(-2, -1), intArrayOf(-2, 1), intArrayOf(-1, 2)
    )
    for (d in knightOffsets) {
      val f = file + d[0]
      val r = rank + d[1]
      if (f in 0..7 && r in 0..7 && board[r * 8 + f] == if (byWhite) 'N' else 'n') return true
    }
    val directions = arrayOf(
      intArrayOf(1, 0), intArrayOf(-1, 0), intArrayOf(0, 1), intArrayOf(0, -1),
      intArrayOf(1, 1), intArrayOf(1, -1), intArrayOf(-1, 1), intArrayOf(-1, -1)
    )
    for (i in directions.indices) {
      val d = directions[i]
      var f = file + d[0]
      var r = rank + d[1]
      var distance = 1
      while (f in 0..7 && r in 0..7) {
        val p = board[r * 8 + f]
        if (p != '.') {
          if (p.isUpperCase() == byWhite) {
            val kind = p.uppercaseChar()
            if (kind == 'Q' || (i < 4 && kind == 'R') || (i >= 4 && kind == 'B') ||
              (distance == 1 && kind == 'K')) return true
          }
          break
        }
        f += d[0]
        r += d[1]
        distance++
      }
    }
    return false
  }

  private fun recordPosition() {
    val key = positionKey()
    repetitions[key] = (repetitions[key] ?: 0) + 1
  }

  private fun positionKey(): String =
    board.concatToString() + (if (whiteToMove) " w " else " b ") +
      castling + " " + enPassant

  private fun square(text: String): Int =
    (text[1] - '1') * 8 + (text[0] - 'a')
}


private class ChessBoardView(context: android.content.Context) : View(context) {
  private val squarePaint = Paint(Paint.ANTI_ALIAS_FLAG)
  private val piecePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
    textAlign = Paint.Align.CENTER
    typeface = Typeface.create("serif", Typeface.NORMAL)
  }
  private val borderPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
    color = Color.rgb(65, 53, 42)
    style = Paint.Style.STROKE
    strokeWidth = 3f
  }
  private var position = CharArray(64) { '.' }
  private var lastFrom = -1
  private var lastTo = -1

  fun setPosition(board: CharArray, move: String?) {
    position = board.copyOf()
    lastFrom = if (move != null && move.length >= 4) square(move.substring(0, 2)) else -1
    lastTo = if (move != null && move.length >= 4) square(move.substring(2, 4)) else -1
    contentDescription = "Шахматная доска. Последний ход: ${move ?: "нет"}"
    invalidate()
  }

  override fun onDraw(canvas: Canvas) {
    super.onDraw(canvas)
    val size = minOf(width.toFloat(), height.toFloat())
    val left = (width - size) / 2f
    val top = (height - size) / 2f
    val cell = size / 8f
    val light = Color.rgb(238, 216, 181)
    val dark = Color.rgb(151, 105, 72)
    val highlight = Color.rgb(235, 205, 85)

    for (row in 0..7) {
      for (col in 0..7) {
        val index = (7 - row) * 8 + col
        val x = left + col * cell
        val y = top + row * cell
        squarePaint.color = if ((row + col) % 2 == 0) light else dark
        canvas.drawRect(x, y, x + cell, y + cell, squarePaint)

        if (index == lastFrom || index == lastTo) {
          squarePaint.color = Color.argb(105, Color.red(highlight), Color.green(highlight), Color.blue(highlight))
          canvas.drawRect(x, y, x + cell, y + cell, squarePaint)
        }

        val piece = position[index]
        if (piece != '.') {
          val glyph = when (piece) {
            'K' -> "♔"; 'Q' -> "♕"; 'R' -> "♖"; 'B' -> "♗"; 'N' -> "♘"; 'P' -> "♙"
            'k' -> "♚"; 'q' -> "♛"; 'r' -> "♜"; 'b' -> "♝"; 'n' -> "♞"; 'p' -> "♟"
            else -> ""
          }
          piecePaint.textSize = cell * 0.78f
          piecePaint.color = if (piece.isUpperCase()) Color.rgb(55, 48, 40) else Color.rgb(238, 236, 228)
          piecePaint.style = Paint.Style.STROKE
          piecePaint.strokeWidth = if (piece.isUpperCase()) 1.8f else 0.8f
          val metrics = piecePaint.fontMetrics
          val baseline = y + cell / 2f - (metrics.ascent + metrics.descent) / 2f
          canvas.drawText(glyph, x + cell / 2f, baseline, piecePaint)
          piecePaint.style = Paint.Style.FILL
          piecePaint.color = if (piece.isUpperCase()) Color.rgb(250, 248, 239) else Color.rgb(25, 24, 22)
          canvas.drawText(glyph, x + cell / 2f, baseline, piecePaint)
        }
      }
    }
    canvas.drawRect(left, top, left + size, top + size, borderPaint)
  }

  private fun square(text: String): Int = (text[1] - '1') * 8 + (text[0] - 'a')
}
}{engineIds[name]}", 0)
    draws = prefs.getInt("draws", 0)
    buildUi()
    showScore()
  }

  private fun buildUi() {
    val root = LinearLayout(this).apply {
      orientation = LinearLayout.VERTICAL
      setPadding(dp(16), dp(20), dp(16), dp(14))
      setBackgroundColor(Color.rgb(245, 242, 234))
    }
    root.addView(TextView(this).apply {
      text = "777 Chess Battle"
      textSize = 26f
      typeface = Typeface.DEFAULT_BOLD
      setTextColor(Color.rgb(35, 38, 42))
    })
    root.addView(TextView(this).apply {
      text = "Автоматический матч: 777ChessEngine против Stockfish 19"
      textSize = 15f
      setTextColor(Color.rgb(65, 68, 72))
      setPadding(0, dp(7), 0, dp(12))
    })

    scoreView = TextView(this).apply {
      textSize = 16f
      typeface = Typeface.DEFAULT_BOLD
      setTextColor(Color.rgb(35, 38, 42))
      setPadding(dp(10), dp(10), dp(10), dp(10))
      setBackgroundColor(Color.rgb(232, 225, 211))
    }
    root.addView(scoreView)

    boardView = ChessBoardView(this)
    boardView.setPosition(ChessPosition().snapshot(), null)
    root.addView(boardView, LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, dp(340)))

    status = TextView(this).apply {
      text = "Готов к матчу. Будут сыграны две партии — по одной каждым цветом."
      textSize = 14f
      setTextColor(Color.rgb(45, 48, 52))
      setPadding(0, dp(12), 0, dp(10))
    }
    root.addView(status)

    val buttons = LinearLayout(this).apply { orientation = LinearLayout.HORIZONTAL }
    startButton = Button(this).apply {
      text = "Начать матч"
      layoutParams = LinearLayout.LayoutParams(0, dp(52), 1f)
      setOnClickListener { startMatch() }
    }
    stopButton = Button(this).apply {
      text = "Остановить"
      isEnabled = false
      layoutParams = LinearLayout.LayoutParams(0, dp(52), 1f)
      setOnClickListener { stopMatch() }
    }
    buttons.addView(startButton)
    buttons.addView(stopButton)
    root.addView(buttons)

    root.addView(TextView(this).apply {
      text = "ХОД ПАРТИЙ"
      textSize = 13f
      typeface = Typeface.DEFAULT_BOLD
      setTextColor(Color.rgb(75, 75, 75))
      setPadding(0, dp(12), 0, dp(6))
    })

    val scroll = ScrollView(this).apply {
      isFillViewport = true
      setBackgroundColor(Color.WHITE)
    }
    logView = TextView(this).apply {
      text = "Здесь появятся ходы и результаты."
      textSize = 14f
      typeface = Typeface.MONOSPACE
      setTextColor(Color.rgb(35, 38, 42))
      setPadding(dp(10), dp(10), dp(10), dp(10))
      gravity = Gravity.TOP
    }
    scroll.addView(logView)
    root.addView(scroll, LinearLayout.LayoutParams(
      LinearLayout.LayoutParams.MATCH_PARENT, 0, 1f
    ))

    root.addView(Button(this).apply {
      text = "Лицензия и сведения"
      setOnClickListener { showLicenses() }
    })
    setContentView(root)
  }

  private fun startMatch() {
    if (matchThread?.isAlive == true) return
    stopRequested.set(false)
    startButton.isEnabled = false
    stopButton.isEnabled = true
    logView.text = ""
    status.text = "Запускаю оба шахматных движка…"
    matchThread = Thread { runMatch() }.apply {
      name = "777-chess-battle"
      start()
    }
  }

  private fun stopMatch() {
    stopRequested.set(true)
    status.text = "Останавливаю матч…"
    stopButton.isEnabled = false
  }

  private fun runMatch() {
    var series777 = 0
    var seriesStockfish = 0
    var seriesDraws = 0
    var completed = 0
    var errorMessage: String? = null

    try {
      for (gameIndex in 0 until 2) {
        if (stopRequested.get()) break
        val whiteIs777 = gameIndex == 0
        val whiteName = if (whiteIs777) "777ChessEngine" else "Stockfish 19"
        val blackName = if (whiteIs777) "Stockfish 19" else "777ChessEngine"
        appendLog("\nПАРТИЯ ${gameIndex + 1}/2 — белые: $whiteName; чёрные: $blackName\n")

        val engine777 = UciEngine(this, "lib777engine.so", stopRequested)
        val stockfish = UciEngine(this, "libstockfish.so", stopRequested)
        try {
          engine777.start()
          stockfish.start()
          engine777.newGame()
          stockfish.newGame()

          val moves = mutableListOf<String>()
          val position = ChessPosition()
          updateBoard(position.snapshot(), null)
          var resultText = "Партия остановлена"
          var result777 = 0

          for (ply in 0 until 200) {
            if (stopRequested.get()) break
            val whiteToMove = position.whiteToMove
            val is777Turn = if (whiteToMove) whiteIs777 else !whiteIs777
            val active = if (is777Turn) engine777 else stockfish
            val move = active.bestMove(moves, 5)

            if (move == "0000" || move == "(none)" || move.length < 4) {
              if (position.isInCheck(whiteToMove)) {
                val winnerIs777 = !is777Turn
                result777 = if (winnerIs777) 1 else -1
                resultText = if (winnerIs777) "Мат! Победа 777ChessEngine" else "Мат! Победа Stockfish 19"
              } else {
                resultText = "Пат — ничья"
              }
              break
            }

            position.applyMove(move)
            moves.add(move)
            updateBoard(position.snapshot(), move)
            if (position.halfmoveClock >= 100 || position.repetitionCount() >= 3) {
              resultText = if (position.halfmoveClock >= 100) "Правило 50 ходов — ничья" else "Троекратное повторение — ничья"
              break
            }
            if (ply == 199) resultText = "Достигнут лимит ходов — ничья"

            val moveNumber = (ply / 2) + 1
            val prefix = if (ply % 2 == 0) "$moveNumber. " else ""
            appendLog(prefix + move + if (ply % 2 == 1) "\n" else " ")
            updateStatus("Партия ${gameIndex + 1}/2 · ход $moveNumber · глубина 5")
          }

          if (stopRequested.get()) break
          completed++
          when {
            result777 > 0 -> { series777++; wins777++ }
            result777 < 0 -> { seriesStockfish++; winsStockfish++ }
            else -> { seriesDraws++; draws++ }
          }
          prefs.edit()
            .putInt("wins_777", wins777)
            .putInt("wins_stockfish", winsStockfish)
            .putInt("draws", draws)
            .apply()
          appendLog("\n$resultText\n")
          appendLog("Итог партии: 777ChessEngine ${if (result777 > 0) "1" else if (result777 < 0) "0" else "½"} : ${if (result777 < 0) "1" else if (result777 > 0) "0" else "½"} Stockfish\n")
        } finally {
          engine777.close()
          stockfish.close()
        }
      }
    } catch (error: Exception) {
      if (!stopRequested.get()) errorMessage = error.message ?: error.javaClass.simpleName
    }

    runOnUiThread {
      startButton.isEnabled = true
      stopButton.isEnabled = false
      status.text = when {
        errorMessage != null -> "Ошибка запуска или работы движка: $errorMessage"
        stopRequested.get() -> "Матч остановлен. Завершено партий: $completed."
        else -> "Матч завершён: 777ChessEngine $series777 — $seriesDraws — $seriesStockfish Stockfish."
      }
      showScore()
    }
  }

  private fun appendLog(line: String) {
    runOnUiThread {
      logView.append(line)
    }
  }

  private fun updateStatus(message: String) {
    runOnUiThread { status.text = message }
  }

  private fun updateBoard(position: CharArray, lastMove: String?) {
    runOnUiThread { boardView.setPosition(position, lastMove) }
  }

  private fun showScore() {
    if (!::scoreView.isInitialized) return
    scoreView.text = "Общий счёт\n777ChessEngine: $wins777 побед · ничьих: $draws · Stockfish 19: $winsStockfish побед"
  }

  private fun showLicenses() {
    val license = try {
      assets.open("third_party/stockfish/Copying.txt").bufferedReader().use { it.readText() }
    } catch (_: Exception) {
      "Полный текст GPL-3.0 приложен к исходному архиву сборки."
    }
    AlertDialog.Builder(this)
      .setTitle("Stockfish 19 — GPL-3.0")
      .setMessage("Stockfish — отдельный UCI-движок проекта official-stockfish/Stockfish.\n\n" +
        "Соответствующий исходный код и нейросетевая сеть включены в отдельный архив исходников GitHub Actions.\n\n" +
        license.take(7000))
      .setPositiveButton("Закрыть", null)
      .show()
  }

  override fun onDestroy() {
    stopRequested.set(true)
    super.onDestroy()
  }

  private fun dp(value: Int): Int =
    (value * resources.displayMetrics.density + 0.5f).toInt()
}

private class UciEngine(
  private val activity: Activity,
  private val binaryName: String,
  private val stopRequested: AtomicBoolean
) {
  private var process: Process? = null
  private var writer: BufferedWriter? = null
  private val lines = LinkedBlockingQueue<String>()
  @Volatile private var readerThread: Thread? = null

  fun start() {
    checkRunning()
    val executable = File(activity.applicationInfo.nativeLibraryDir, binaryName)
    if (!executable.exists()) throw IllegalStateException("Не найден файл движка: $binaryName")
    if (!executable.canExecute()) throw IllegalStateException("Android не разрешил запуск $binaryName")
    process = ProcessBuilder(executable.absolutePath)
      .directory(activity.filesDir)
      .redirectErrorStream(true)
      .start()
    writer = BufferedWriter(OutputStreamWriter(process!!.outputStream))
    readerThread = Thread {
      try {
        BufferedReader(InputStreamReader(process!!.inputStream)).use { reader ->
          while (true) {
            val line = reader.readLine() ?: break
            lines.offer(line)
          }
        }
      } catch (_: Exception) { }
    }.apply {
      name = "uci-reader-$binaryName"
      isDaemon = true
      start()
    }
    send("uci")
    awaitLine("uciok", 30)
    send("isready")
    awaitLine("readyok", 30)
  }

  fun newGame() {
    send("ucinewgame")
    send("isready")
    awaitLine("readyok", 30)
  }

  fun bestMove(moves: List<String>, depth: Int): String {
    checkRunning()
    val position = if (moves.isEmpty()) "position startpos" else "position startpos moves ${moves.joinToString(" ")}"
    send(position)
    send("go depth $depth")
    val deadline = System.nanoTime() + TimeUnit.SECONDS.toNanos(90)
    while (System.nanoTime() < deadline) {
      checkRunning()
      val line = lines.poll(150, TimeUnit.MILLISECONDS) ?: continue
      if (line.startsWith("bestmove ")) return line.substringAfter("bestmove ").trim().substringBefore(' ')
    }
    throw IllegalStateException("$binaryName не ответил за 90 секунд")
  }

  private fun awaitLine(prefix: String, timeoutSeconds: Long) {
    val deadline = System.nanoTime() + TimeUnit.SECONDS.toNanos(timeoutSeconds)
    while (System.nanoTime() < deadline) {
      checkRunning()
      val line = lines.poll(150, TimeUnit.MILLISECONDS) ?: continue
      if (line.startsWith(prefix)) return
    }
    throw IllegalStateException("Тайм-аут ожидания $prefix от $binaryName")
  }

  private fun send(command: String) {
    checkRunning()
    writer?.apply {
      write(command)
      newLine()
      flush()
    } ?: throw IllegalStateException("Канал UCI не открыт: $binaryName")
  }

  private fun checkRunning() {
    if (stopRequested.get()) throw InterruptedException("Матч остановлен")
    if (process != null && process?.isAlive == false) {
      throw IllegalStateException("$binaryName неожиданно завершился")
    }
  }

  fun close() {
    try { writer?.write("quit\n"); writer?.flush() } catch (_: Exception) { }
    try { process?.destroy() } catch (_: Exception) { }
    try {
      if (process?.isAlive == true) process?.destroyForcibly()
    } catch (_: Exception) { }
    try { writer?.close() } catch (_: Exception) { }
    process = null
    writer = null
  }
}

private class ChessPosition {
  private val board = CharArray(64) { '.' }
  var whiteToMove = true
    private set
  var halfmoveClock = 0
    private set
  private var castling = "KQkq"
  private var enPassant = -1
  private val repetitions = mutableMapOf<String, Int>()

  init {
    val back = "RNBQKBNR"
    for (file in 0..7) {
      board[file] = back[file]
      board[8 + file] = 'P'
      board[48 + file] = 'p'
      board[56 + file] = back[file].lowercaseChar()
    }
    recordPosition()
  }

  fun applyMove(uci: String) {
    val from = square(uci.substring(0, 2))
    val to = square(uci.substring(2, 4))
    val piece = board[from]
    var captured = board[to]
    val fromFile = from % 8
    val toFile = to % 8
    val isWhite = piece.isUpperCase()

    if (piece.uppercaseChar() == 'P' && to == enPassant && captured == '.') {
      val captureSquare = to + if (isWhite) -8 else 8
      captured = board[captureSquare]
      board[captureSquare] = '.'
    }
    if (piece.uppercaseChar() == 'K' && kotlin.math.abs(toFile - fromFile) == 2) {
      if (toFile == 6) {
        board[from + 1] = board[from + 3]
        board[from + 3] = '.'
      } else {
        board[from - 1] = board[from - 4]
        board[from - 4] = '.'
      }
    }

    board[to] = if (uci.length >= 5 && uci[4].isLetter()) {
      if (isWhite) uci[4].uppercaseChar() else uci[4].lowercaseChar()
    } else piece
    board[from] = '.'

    fun removeRight(right: Char) { castling = castling.replace(right.toString(), "") }
    when (piece) {
      'K' -> { removeRight('K'); removeRight('Q') }
      'k' -> { removeRight('k'); removeRight('q') }
    }
    when (from) {
      0 -> removeRight('Q')
      7 -> removeRight('K')
      56 -> removeRight('q')
      63 -> removeRight('k')
    }
    when (to) {
      0 -> removeRight('Q')
      7 -> removeRight('K')
      56 -> removeRight('q')
      63 -> removeRight('k')
    }

    enPassant = if (piece.uppercaseChar() == 'P' && kotlin.math.abs(to - from) == 16) (from + to) / 2 else -1
    halfmoveClock = if (piece.uppercaseChar() == 'P' || captured != '.') 0 else halfmoveClock + 1
    whiteToMove = !whiteToMove
    recordPosition()
  }

  fun snapshot(): CharArray = board.copyOf()

  fun repetitionCount(): Int = repetitions[positionKey()] ?: 0

  fun isInCheck(white: Boolean): Boolean {
    val king = board.indexOf(if (white) 'K' else 'k')
    return king < 0 || isAttacked(king, !white)
  }

  private fun isAttacked(target: Int, byWhite: Boolean): Boolean {
    val file = target % 8
    val rank = target / 8
    val pawnRank = rank + if (byWhite) -1 else 1
    for (df in intArrayOf(-1, 1)) {
      val f = file + df
      if (f in 0..7 && pawnRank in 0..7 && board[pawnRank * 8 + f] == if (byWhite) 'P' else 'p') return true
    }
    val knightOffsets = arrayOf(
      intArrayOf(1, 2), intArrayOf(2, 1), intArrayOf(2, -1), intArrayOf(1, -2),
      intArrayOf(-1, -2), intArrayOf(-2, -1), intArrayOf(-2, 1), intArrayOf(-1, 2)
    )
    for (d in knightOffsets) {
      val f = file + d[0]
      val r = rank + d[1]
      if (f in 0..7 && r in 0..7 && board[r * 8 + f] == if (byWhite) 'N' else 'n') return true
    }
    val directions = arrayOf(
      intArrayOf(1, 0), intArrayOf(-1, 0), intArrayOf(0, 1), intArrayOf(0, -1),
      intArrayOf(1, 1), intArrayOf(1, -1), intArrayOf(-1, 1), intArrayOf(-1, -1)
    )
    for (i in directions.indices) {
      val d = directions[i]
      var f = file + d[0]
      var r = rank + d[1]
      var distance = 1
      while (f in 0..7 && r in 0..7) {
        val p = board[r * 8 + f]
        if (p != '.') {
          if (p.isUpperCase() == byWhite) {
            val kind = p.uppercaseChar()
            if (kind == 'Q' || (i < 4 && kind == 'R') || (i >= 4 && kind == 'B') ||
              (distance == 1 && kind == 'K')) return true
          }
          break
        }
        f += d[0]
        r += d[1]
        distance++
      }
    }
    return false
  }

  private fun recordPosition() {
    val key = positionKey()
    repetitions[key] = (repetitions[key] ?: 0) + 1
  }

  private fun positionKey(): String =
    board.concatToString() + (if (whiteToMove) " w " else " b ") +
      castling + " " + enPassant

  private fun square(text: String): Int =
    (text[1] - '1') * 8 + (text[0] - 'a')
}


private class ChessBoardView(context: android.content.Context) : View(context) {
  private val squarePaint = Paint(Paint.ANTI_ALIAS_FLAG)
  private val piecePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
    textAlign = Paint.Align.CENTER
    typeface = Typeface.create("serif", Typeface.NORMAL)
  }
  private val borderPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
    color = Color.rgb(65, 53, 42)
    style = Paint.Style.STROKE
    strokeWidth = 3f
  }
  private var position = CharArray(64) { '.' }
  private var lastFrom = -1
  private var lastTo = -1

  fun setPosition(board: CharArray, move: String?) {
    position = board.copyOf()
    lastFrom = if (move != null && move.length >= 4) square(move.substring(0, 2)) else -1
    lastTo = if (move != null && move.length >= 4) square(move.substring(2, 4)) else -1
    contentDescription = "Шахматная доска. Последний ход: ${move ?: "нет"}"
    invalidate()
  }

  override fun onDraw(canvas: Canvas) {
    super.onDraw(canvas)
    val size = minOf(width.toFloat(), height.toFloat())
    val left = (width - size) / 2f
    val top = (height - size) / 2f
    val cell = size / 8f
    val light = Color.rgb(238, 216, 181)
    val dark = Color.rgb(151, 105, 72)
    val highlight = Color.rgb(235, 205, 85)

    for (row in 0..7) {
      for (col in 0..7) {
        val index = (7 - row) * 8 + col
        val x = left + col * cell
        val y = top + row * cell
        squarePaint.color = if ((row + col) % 2 == 0) light else dark
        canvas.drawRect(x, y, x + cell, y + cell, squarePaint)

        if (index == lastFrom || index == lastTo) {
          squarePaint.color = Color.argb(105, Color.red(highlight), Color.green(highlight), Color.blue(highlight))
          canvas.drawRect(x, y, x + cell, y + cell, squarePaint)
        }

        val piece = position[index]
        if (piece != '.') {
          val glyph = when (piece) {
            'K' -> "♔"; 'Q' -> "♕"; 'R' -> "♖"; 'B' -> "♗"; 'N' -> "♘"; 'P' -> "♙"
            'k' -> "♚"; 'q' -> "♛"; 'r' -> "♜"; 'b' -> "♝"; 'n' -> "♞"; 'p' -> "♟"
            else -> ""
          }
          piecePaint.textSize = cell * 0.78f
          piecePaint.color = if (piece.isUpperCase()) Color.rgb(55, 48, 40) else Color.rgb(238, 236, 228)
          piecePaint.style = Paint.Style.STROKE
          piecePaint.strokeWidth = if (piece.isUpperCase()) 1.8f else 0.8f
          val metrics = piecePaint.fontMetrics
          val baseline = y + cell / 2f - (metrics.ascent + metrics.descent) / 2f
          canvas.drawText(glyph, x + cell / 2f, baseline, piecePaint)
          piecePaint.style = Paint.Style.FILL
          piecePaint.color = if (piece.isUpperCase()) Color.rgb(250, 248, 239) else Color.rgb(25, 24, 22)
          canvas.drawText(glyph, x + cell / 2f, baseline, piecePaint)
        }
      }
    }
    canvas.drawRect(left, top, left + size, top + size, borderPaint)
  }

  private fun square(text: String): Int = (text[1] - '1') * 8 + (text[0] - 'a')
}
