# Third-party notices — 777 Chess Battle

## Stockfish 19

777 Chess Battle is an experimental Android application that bundles Stockfish 19 as a separate UCI engine process for local engine-vs-engine testing.

- Project: https://github.com/official-stockfish/Stockfish
- Version: Stockfish 19
- Release tag: `sf_19`
- License: GNU General Public License, version 3 (GPL-3.0)
- License text and author notices: included with the Stockfish source distribution.

The Stockfish source corresponding to the bundled binary must be supplied with every APK distribution. The build workflow will archive the exact `sf_19` source tree, including the NNUE network used for the build, and publish it alongside the APK. Any local changes to Stockfish, if introduced, must be included in that source archive and identified here.

Stockfish is a separate engine process communicating with 777ChessEngine through UCI. The 777ChessEngine source remains separately identified; distribution of this combined experimental application must comply with GPL-3.0 requirements for the combined work.

This notice is not a substitute for the full GPL-3.0 text or the corresponding source archive.
