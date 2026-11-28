#include <jni.h>
#include <string>
#define main engine_cli_main
#include "../src/main.cpp"
#undef main
namespace {
Board androidBoard;
std::string boardFen(const Board& board) {
  std::string out;
  for (int rank = 7; rank >= 0; --rank) {
    int empty = 0;
    for (int file = 0; file < 8; ++file) {
      char piece = board.sq[rank * 8 + file];
      if (piece == '.') ++empty;
      else { if (empty) { out += static_cast<char>('0' + empty); empty = 0; } out += piece; }
    }
    if (empty) out += static_cast<char>('0' + empty);
    if (rank) out += '/';
  }
  out += board.whiteToMove ? " w " : " b ";
  out += board.castling.empty() ? "-" : board.castling;
  out += ' ';
  out += board.ep < 0 ? "-" : Board::squareName(board.ep);
  out += ' ';
  out += std::to_string(board.halfmove) + " " + std::to_string(board.fullmove);
  return out;
}
std::string fromJava(JNIEnv* env, jstring value) {
  if (!value) return {};
  const char* chars = env->GetStringUTFChars(value, nullptr);
  if (!chars) return {};
  std::string result(chars); env->ReleaseStringUTFChars(value, chars); return result;
}
jstring toJava(JNIEnv* env, const std::string& value) { return env->NewStringUTF(value.c_str()); }
}
extern "C" JNIEXPORT void JNICALL Java_com_ggon_chess777_MainActivity_nativeNewGame(JNIEnv*, jobject) { androidBoard.setStart(); clearSearchState(); }
extern "C" JNIEXPORT jboolean JNICALL Java_com_ggon_chess777_MainActivity_nativePlayMove(JNIEnv* env, jobject, jstring text) {
  Move move; if (!parseMove(androidBoard, fromJava(env, text), move)) return JNI_FALSE;
  androidBoard.makeMove(move); return JNI_TRUE;
}
extern "C" JNIEXPORT jstring JNICALL Java_com_ggon_chess777_MainActivity_nativeBestMove(JNIEnv* env, jobject, jint depth) {
  Move move = searchBestMove(androidBoard, std::clamp(static_cast<int>(depth), 1, 8));
  if (move.from < 0) return toJava(env, "0000");
  std::string text = androidBoard.moveName(move); androidBoard.makeMove(move); return toJava(env, text);
}
extern "C" JNIEXPORT jstring JNICALL Java_com_ggon_chess777_MainActivity_nativeGetFen(JNIEnv* env, jobject) { return toJava(env, boardFen(androidBoard)); }