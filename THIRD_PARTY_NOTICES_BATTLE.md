# Third-party notices — 777 Chess Battle

This Android build bundles five independent chess-engine executables. The app's own 777ChessEngine source remains separately identified and licensed under the MIT license in this repository.

## Stockfish 19

- Project: https://github.com/official-stockfish/Stockfish
- Source tag: `sf_19`
- License: GNU General Public License version 3 (GPL-3.0).
- The corresponding source, upstream license, AUTHORS file, README, and Stockfish NNUE network used for the build are included in the source artifact.

## GNU Chess 6.3.0

- Project: https://www.gnu.org/software/chess/
- Source release: `gnuchess-6.3.0` from GNU FTP.
- License: GNU General Public License version 3 or later (GPL-3.0-or-later).
- The corresponding source and COPYING file are included in the source artifact.

## Fruit 2.1

- Original author: Fabien Letouzey.
- Source mirror: https://github.com/Warpten/Fruit-2.1
- Version: 2.1 (Peach).
- License: GNU General Public License version 2 or later (GPL-2.0-or-later).
- The corresponding source and COPYING file are included in the source artifact.

## Arasan 26.1

- Project: https://github.com/jdart1/arasan-chess
- Version: 26.1.
- License: MIT.
- The corresponding source, LICENSE file, and the Arasan NNUE network used by the build are included in the source artifact.

## Protocol and packaging

All four opponent engines communicate with the app through the Universal Chess Interface (UCI) protocol. GNU Chess is explicitly launched in UCI mode. Arasan is supplied with its matching NNUE network at runtime.

The corresponding-source ZIP is published alongside the APK in the GitHub Actions artifacts. It contains the app project and the source distributions used to build the bundled engines. Preserve the individual upstream notices when redistributing.
