# 777ChessEngine

**Author:** 777GDONLINE  
**Version:** 0.1.0  
**Language:** C++20  
**License:** MIT

777ChessEngine is an experimental UCI-compatible chess engine.

## Current features

- UCI commands: \`uci\`, \`isready\`, \`ucinewgame\`, \`position\`, \`go depth N\`, and \`quit\`
- FEN position loading
- Legal move generation, including castling, en passant, and promotions
- Material and piece-square evaluation
- Negamax search with alpha-beta pruning

## Build

Requires a C++20 compiler and CMake 3.16 or newer.

\`\`\`bash
cmake -S . -B build
cmake --build build --config Release
\`\`\`

The executable is named \`777ChessEngine\` (or \`777ChessEngine.exe\` on Windows).

## Run with a UCI chess GUI

Add the executable as a UCI engine in a chess GUI such as Arena or Cute Chess.

For a quick terminal check:

\`\`\`
uci
isready
position startpos
go depth 4
quit
\`\`\`

## Roadmap

- [ ] Perft test suite and move-generation validation
- [ ] Iterative deepening and time controls
- [ ] Transposition table and Zobrist hashing
- [ ] Improved move ordering and evaluation
- [ ] Search performance optimizations
