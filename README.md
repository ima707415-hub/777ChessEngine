# 777ChessEngine

**Author:** 777GDONLINE  
**Version:** 0.1.0  
**Language:** C++20 + Kotlin Android app  
**License:** MIT

777ChessEngine is an experimental UCI-compatible chess engine with a basic Android app.

## Current features
- UCI protocol and FEN position loading
- Legal move generation, including castling, en passant, and promotions
- Material and piece-square evaluation
- Negamax search with alpha-beta pruning
- Android app with a touch-controlled chessboard, animated piece movement, move/capture sounds, and persistent settings
- Engine replies are calculated off the UI thread
- Sound, animation toggle, and animation duration preferences are saved on the device
- Android NDK shared library (`lib777chess.so`) for `arm64-v8a`, `armeabi-v7a`, and `x86_64`

## Desktop build
Requires a C++20 compiler and CMake 3.22.1 or newer.
```bash
cmake -S . -B build
cmake --build build --config Release
```

## Android build
The Android project uses Gradle, Android Gradle Plugin, CMake, and Android NDK.
```bash
gradle :app:assembleDebug
```
The APK is created at `app/build/outputs/apk/debug/app-debug.apk`.

## Automatic builds
Every push to `main` and every pull request runs GitHub Actions for Linux, Windows, macOS, and Android.
Open the repository's Actions tab and download the `777ChessEngine-android` artifact to get the debug APK and native `.so` libraries. Artifacts are retained for 14 days.

## UCI quick check
```text
uci
isready
position startpos
go depth 4
quit
```

## Roadmap
- [ ] Perft test suite and move-generation validation
- [ ] Perft test suite and move-generation validation
- [ ] Stronger tactical search and benchmarked playing strength
- [ ] Expanded opening book and endgame evaluation
