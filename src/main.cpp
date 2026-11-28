#include <algorithm>
#include <array>
#include <cctype>
#include <cstdlib>
#include <cstdint>
#include <iostream>
#include <limits>
#include <map>
#include <sstream>
#include <string>
#include <vector>

namespace {
constexpr int INF = 32000;
constexpr int MATE = 30000;
constexpr std::array<int, 6> VALUES{100, 320, 330, 500, 900, 0};

struct Move {
    int from = -1, to = -1;
    char promotion = 0;
};

struct Board {
    std::array<char, 64> sq{};
    bool whiteToMove = true;
    std::string castling = "KQkq";
    int ep = -1;
    int halfmove = 0;
    int fullmove = 1;

    Board() { setStart(); }

    void setStart() {
        sq.fill('.');
        const std::string back = "RNBQKBNR";
        for (int f = 0; f < 8; ++f) {
            sq[f] = back[f];
            sq[8 + f] = 'P';
            sq[48 + f] = 'p';
            sq[56 + f] = static_cast<char>(std::tolower(back[f]));
        }
        whiteToMove = true;
        castling = "KQkq";
        ep = -1;
        halfmove = 0;
        fullmove = 1;
    }

    bool loadFen(const std::string& fen) {
        std::istringstream in(fen);
        std::string placement, side, rights, epSquare;
        if (!(in >> placement >> side >> rights >> epSquare)) return false;

        Board next;
        next.sq.fill('.');
        int rank = 7, file = 0;
        for (char c : placement) {
            if (c == '/') { if (file != 8 || rank == 0) return false; --rank; file = 0; }
            else if (c >= '1' && c <= '8') file += c - '0';
            else if (std::string("PNBRQKpnbrqk").find(c) != std::string::npos) {
                if (file >= 8) return false;
                next.sq[rank * 8 + file++] = c;
            } else return false;
            if (file > 8) return false;
        }
        if (rank != 0 || file != 8) return false;
        if (side != "w" && side != "b") return false;
        next.whiteToMove = side == "w";
        next.castling = rights == "-" ? "" : rights;
        next.ep = -1;
        if (epSquare != "-") {
            if (epSquare.size() != 2 || epSquare[0] < 'a' || epSquare[0] > 'h' ||
                epSquare[1] < '1' || epSquare[1] > '8') return false;
            next.ep = (epSquare[1] - '1') * 8 + epSquare[0] - 'a';
        }
        in >> next.halfmove;
        if (!(in >> next.fullmove)) next.fullmove = 1;
        *this = next;
        return true;
    }

    int kingSquare(bool white) const {
        const char king = white ? 'K' : 'k';
        for (int i = 0; i < 64; ++i) if (sq[i] == king) return i;
        return -1;
    }

    static bool isWhite(char p) { return p >= 'A' && p <= 'Z'; }
    static bool isPiece(char p) { return p != '.'; }

    bool attacked(int target, bool byWhite) const {
        const int tf = target % 8, tr = target / 8;
        const int pawnSourceRank = tr + (byWhite ? -1 : 1);
        for (int df : {-1, 1}) {
            int f = tf + df, r = pawnSourceRank;
            if (f >= 0 && f < 8 && r >= 0 && r < 8) {
                char p = sq[r * 8 + f];
                if (p == (byWhite ? 'P' : 'p')) return true;
            }
        }
        constexpr int knightD[8][2] = {{1,2},{2,1},{2,-1},{1,-2},{-1,-2},{-2,-1},{-2,1},{-1,2}};
        for (auto& d : knightD) {
            int f = tf + d[0], r = tr + d[1];
            if (f >= 0 && f < 8 && r >= 0 && r < 8 && sq[r*8+f] == (byWhite ? 'N' : 'n')) return true;
        }
        constexpr int kingD[8][2] = {{1,0},{-1,0},{0,1},{0,-1},{1,1},{1,-1},{-1,1},{-1,-1}};
        for (auto& d : kingD) {
            int f = tf + d[0], r = tr + d[1];
            if (f >= 0 && f < 8 && r >= 0 && r < 8 && sq[r*8+f] == (byWhite ? 'K' : 'k')) return true;
        }
        constexpr int dirs[8][2] = {{1,0},{-1,0},{0,1},{0,-1},{1,1},{1,-1},{-1,1},{-1,-1}};
        for (int k = 0; k < 8; ++k) {
            int f = tf + dirs[k][0], r = tr + dirs[k][1], distance = 1;
            while (f >= 0 && f < 8 && r >= 0 && r < 8) {
                char p = sq[r*8+f];
                if (p != '.') {
                    if (isWhite(p) == byWhite) {
                        char q = static_cast<char>(std::toupper(p));
                        if (q == 'Q' || (k < 4 && q == 'R') || (k >= 4 && q == 'B') ||
                            (distance == 1 && q == 'K')) return true;
                    }
                    break;
                }
                f += dirs[k][0]; r += dirs[k][1]; ++distance;
            }
        }
        return false;
    }

    bool inCheck(bool white) const {
        int k = kingSquare(white);
        return k < 0 || attacked(k, !white);
    }

    void makeMove(const Move& m) {
        char piece = sq[m.from];
        char captured = sq[m.to];
        const int fromFile = m.from % 8, toFile = m.to % 8;
        if (std::toupper(piece) == 'K' && std::abs(toFile - fromFile) == 2) {
            if (toFile == 6) { sq[m.from + 1] = sq[m.from + 3]; sq[m.from + 3] = '.'; }
            else { sq[m.from - 1] = sq[m.from - 4]; sq[m.from - 4] = '.'; }
        }
        if (std::toupper(piece) == 'P' && m.to == ep && captured == '.') {
            int capSq = m.to + (isWhite(piece) ? -8 : 8);
            captured = sq[capSq];
            sq[capSq] = '.';
        }
        sq[m.to] = m.promotion ? (whiteToMove ? m.promotion : static_cast<char>(std::tolower(m.promotion))) : piece;
        sq[m.from] = '.';

        auto erase = [&](char c) {
            auto pos = castling.find(c);
            if (pos != std::string::npos) castling.erase(pos, 1);
        };
        if (piece == 'K') { erase('K'); erase('Q'); }
        if (piece == 'k') { erase('k'); erase('q'); }
        if (m.from == 0 || m.to == 0) erase('Q');
        if (m.from == 7 || m.to == 7) erase('K');
        if (m.from == 56 || m.to == 56) erase('q');
        if (m.from == 63 || m.to == 63) erase('k');

        ep = -1;
        if (std::toupper(piece) == 'P' && std::abs(m.to - m.from) == 16)
            ep = (m.from + m.to) / 2;
        halfmove = (std::toupper(piece) == 'P' || captured != '.') ? 0 : halfmove + 1;
        if (!whiteToMove) ++fullmove;
        whiteToMove = !whiteToMove;
    }

    std::vector<Move> legalMoves() const {
        std::vector<Move> moves;
        auto add = [&](int from, int to, char promo = 0) {
            char target = sq[to];
            if (target != '.' && isWhite(target) == whiteToMove) return;
            if (target != '.' && std::toupper(target) == 'K') return;
            moves.push_back({from, to, promo});
        };
        constexpr int knightD[8][2] = {{1,2},{2,1},{2,-1},{1,-2},{-1,-2},{-2,-1},{-2,1},{-1,2}};
        constexpr int kingD[8][2] = {{1,0},{-1,0},{0,1},{0,-1},{1,1},{1,-1},{-1,1},{-1,-1}};
        constexpr int bishopD[4][2] = {{1,1},{1,-1},{-1,1},{-1,-1}};
        constexpr int rookD[4][2] = {{1,0},{-1,0},{0,1},{0,-1}};

        for (int from = 0; from < 64; ++from) {
            char p = sq[from];
            if (p == '.' || isWhite(p) != whiteToMove) continue;
            int f = from % 8, r = from / 8;
            char type = static_cast<char>(std::toupper(p));
            if (type == 'P') {
                int step = whiteToMove ? 1 : -1;
                int startRank = whiteToMove ? 1 : 6;
                int promoRank = whiteToMove ? 7 : 0;
                int nr = r + step;
                if (nr >= 0 && nr < 8 && sq[nr*8+f] == '.') {
                    if (nr == promoRank) for (char q : std::string("QRBN")) add(from, nr*8+f, q);
                    else {
                        add(from, nr*8+f);
                        int nnr = r + 2*step;
                        if (r == startRank && sq[nnr*8+f] == '.') add(from, nnr*8+f);
                    }
                }
                for (int df : {-1, 1}) {
                    int nf = f + df, cr = r + step;
                    if (nf < 0 || nf > 7 || cr < 0 || cr > 7) continue;
                    int to = cr*8+nf;
                    if ((sq[to] != '.' && isWhite(sq[to]) != whiteToMove) || to == ep) {
                        if (cr == promoRank) for (char q : std::string("QRBN")) add(from, to, q);
                        else add(from, to);
                    }
                }
            } else if (type == 'N' || type == 'K') {
                const int (*ds)[2] = type == 'N' ? knightD : kingD;
                int count = 8;
                for (int i = 0; i < count; ++i) {
                    int nf = f + ds[i][0], nr = r + ds[i][1];
                    if (nf >= 0 && nf < 8 && nr >= 0 && nr < 8) add(from, nr*8+nf);
                }
                if (type == 'K' && !inCheck(whiteToMove)) {
                    if (whiteToMove && from == 4) {
                        if (castling.find('K') != std::string::npos && sq[5]=='.' && sq[6]=='.' &&
                            sq[7]=='R' && !attacked(5,false) && !attacked(6,false)) add(4,6);
                        if (castling.find('Q') != std::string::npos && sq[1]=='.' && sq[2]=='.' && sq[3]=='.' &&
                            sq[0]=='R' && !attacked(3,false) && !attacked(2,false)) add(4,2);
                    } else if (!whiteToMove && from == 60) {
                        if (castling.find('k') != std::string::npos && sq[61]=='.' && sq[62]=='.' &&
                            sq[63]=='r' && !attacked(61,true) && !attacked(62,true)) add(60,62);
                        if (castling.find('q') != std::string::npos && sq[57]=='.' && sq[58]=='.' && sq[59]=='.' &&
                            sq[56]=='r' && !attacked(59,true) && !attacked(58,true)) add(60,58);
                    }
                }
            } else {
                auto slide = [&](const int ds[][2], int count) {
                    for (int i = 0; i < count; ++i) {
                        int nf=f+ds[i][0], nr=r+ds[i][1];
                        while (nf>=0 && nf<8 && nr>=0 && nr<8) {
                            int to=nr*8+nf;
                            if (sq[to]=='.') add(from,to);
                            else { if (isWhite(sq[to]) != whiteToMove) add(from,to); break; }
                            nf+=ds[i][0]; nr+=ds[i][1];
                        }
                    }
                };
                if (type == 'B' || type == 'Q') slide(bishopD,4);
                if (type == 'R' || type == 'Q') slide(rookD,4);
            }
        }

        std::vector<Move> legal;
        for (const Move& m : moves) {
            Board next = *this;
            next.makeMove(m);
            if (!next.inCheck(whiteToMove)) legal.push_back(m);
        }
        return legal;
    }

    int evaluate() const {
        int score = 0;
        for (int i=0;i<64;++i) {
            char p=sq[i];
            if (p=='.') continue;
            char t=static_cast<char>(std::toupper(p));
            int value=0;
            switch(t) {
                case 'P': value=VALUES[0]; break; case 'N': value=VALUES[1]; break;
                case 'B': value=VALUES[2]; break; case 'R': value=VALUES[3]; break;
                case 'Q': value=VALUES[4]; break; default: break;
            }
            int rank=i/8, file=i%8;
            int center=6-(std::abs(3-file)+std::abs(3-rank));
            if (t=='P') value += (isWhite(p) ? rank : 7-rank) * 7;
            if (t=='N' || t=='B') value += center * 4;
            score += isWhite(p) ? value : -value;
        }
        return whiteToMove ? score : -score;
    }

    static std::string squareName(int sqr) {
        std::string s="a1";
        s[0]=static_cast<char>('a'+sqr%8);
        s[1]=static_cast<char>('1'+sqr/8);
        return s;
    }

    std::string moveName(const Move& m) const {
        std::string s=squareName(m.from)+squareName(m.to);
        if (m.promotion) s+=static_cast<char>(std::tolower(m.promotion));
        return s;
    }
};

// Search core: iterative deepening, transposition table, quiescence,
// killer moves and history-based ordering. Scores are side-to-move relative.
constexpr int MAX_PLY = 96;
constexpr int TT_BITS = 18;
constexpr int TT_SIZE = 1 << TT_BITS;
constexpr int MATE_BOUND = MATE - MAX_PLY;

enum Bound : unsigned char { TT_EXACT, TT_LOWER, TT_UPPER };
struct TTEntry {
    std::uint64_t key = 0;
    Move move{};
    int score = 0;
    int depth = -1;
    Bound bound = TT_UPPER;
};
std::array<TTEntry, TT_SIZE> transpositionTable{};
Move killers[MAX_PLY][2]{};
int historyHeuristic[2][64][64]{};

std::uint64_t mix64(std::uint64_t x) {
    x += 0x9e3779b97f4a7c15ULL;
    x = (x ^ (x >> 30)) * 0xbf58476d1ce4e5b9ULL;
    x = (x ^ (x >> 27)) * 0x94d049bb133111ebULL;
    return x ^ (x >> 31);
}
std::uint64_t positionKey(const Board& b) {
    std::uint64_t key = b.whiteToMove ? 0x6a09e667f3bcc909ULL : 0xbb67ae8584caa73bULL;
    for (int sq = 0; sq < 64; ++sq) {
        if (b.sq[sq] != '.') {
            const unsigned piece = static_cast<unsigned>(std::string("PNBRQKpnbrqk").find(b.sq[sq]) + 1);
            key ^= mix64(0x1000ULL + piece * 67ULL + static_cast<unsigned>(sq));
        }
    }
    for (char c : b.castling) key ^= mix64(0x2000ULL + static_cast<unsigned char>(c));
    if (b.ep >= 0) key ^= mix64(0x3000ULL + static_cast<unsigned>(b.ep % 8));
    key ^= mix64(0x4000ULL + static_cast<unsigned>(std::min(b.halfmove, 100)));
    return key;
}
bool sameMove(const Move& a, const Move& b) {
    return a.from == b.from && a.to == b.to && a.promotion == b.promotion && a.from >= 0;
}

Move openingBookMove(const Board& position) {
    // A compact, varied starter repertoire: Caro-Kann as Black and Italian
    // structures as White. The engine leaves the book as soon as the opponent
    // chooses a move outside these prepared lines.
    static const std::map<std::uint64_t, std::vector<Move>> book = [] {
        const std::vector<std::vector<std::string>> lines = {
            {"e2e4","c7c6","d2d4","d7d5","b1c3","d5e4","c3e4","c8f5"},
            {"e2e4","c7c6","d2d4","d7d5","e4e5","c8f5","b1c3","e7e6"},
            {"e2e4","c7c6","d2d4","d7d5","e4d5","c6d5","b1c3","b8c6"},
            {"e2e4","c7c6","d2d4","d7d5","b1d2","d5e4","d2e4","c8f5"},
            {"e2e4","e7e5","g1f3","b8c6","f1c4","f8c5","d2d3","g8f6"},
            {"e2e4","e7e5","g1f3","b8c6","f1c4","g8f6","d2d3","f8c5"},
            {"e2e4","e7e5","g1f3","b8c6","f1c4","f8c5","c2c3","g8f6","d2d3"},
            {"e2e4","e7e5","g1f3","b8c6","f1c4","f8c5","b2b4","c5b4","c2c3"}
        };
        std::map<std::uint64_t, std::vector<Move>> result;
        for (const auto& line : lines) {
            Board board;
            for (std::size_t ply = 0; ply < line.size(); ++ply) {
                const std::string& uci = line[ply];
                if (uci.size() < 4) break;
                Move wanted{(uci[1]-'1')*8 + uci[0]-'a',
                            (uci[3]-'1')*8 + uci[2]-'a',
                            uci.size() == 5 ? static_cast<char>(std::toupper(static_cast<unsigned char>(uci[4]))) : static_cast<char>(0)};
                auto legal = board.legalMoves();
                auto found = std::find_if(legal.begin(), legal.end(), [&](const Move& m) {
                    return sameMove(m, wanted);
                });
                if (found == legal.end()) break;
                // Keep the Caro-Kann as the engine's preferred Black response
                // to 1.e4; still retain Italian continuations after ...e5.
                if (!(ply == 1 && uci == "e7e5")) {
                    auto& choices = result[positionKey(board)];
                    if (std::none_of(choices.begin(), choices.end(), [&](const Move& m) {
                        return sameMove(m, *found);
                    })) choices.push_back(*found);
                }
                board.makeMove(*found);
            }
        }
        return result;
    }();
    const auto found = book.find(positionKey(position));
    if (found == book.end() || found->second.empty()) return {};
    return found->second[positionKey(position) % found->second.size()];
}
int scoreToTable(int score, int ply) {
    if (score > MATE_BOUND) return score + ply;
    if (score < -MATE_BOUND) return score - ply;
    return score;
}
int scoreFromTable(int score, int ply) {
    if (score > MATE_BOUND) return score - ply;
    if (score < -MATE_BOUND) return score + ply;
    return score;
}
int pieceValue(char p) {
    switch (std::toupper(static_cast<unsigned char>(p))) {
        case 'P': return 100; case 'N': return 320; case 'B': return 335;
        case 'R': return 500; case 'Q': return 950; default: return 0;
    }
}
bool isCapture(const Board& b, const Move& m) {
    return b.sq[m.to] != '.' ||
        (std::toupper(static_cast<unsigned char>(b.sq[m.from])) == 'P' && m.to == b.ep);
}
int moveOrderingScore(const Board& b, const Move& m, const Move& ttMove, int ply) {
    if (sameMove(m, ttMove)) return 2000000;
    const char moving = b.sq[m.from];
    if (isCapture(b, m)) {
        char victim = b.sq[m.to];
        if (victim == '.') victim = b.whiteToMove ? 'p' : 'P';
        return 1000000 + 16 * pieceValue(victim) - pieceValue(moving);
    }
    if (m.promotion) return 900000 + pieceValue(m.promotion);
    if (ply < MAX_PLY && sameMove(m, killers[ply][0])) return 800000;
    if (ply < MAX_PLY && sameMove(m, killers[ply][1])) return 700000;
    return historyHeuristic[b.whiteToMove ? 1 : 0][m.from][m.to];
}
void orderMoves(const Board& b, std::vector<Move>& moves, const Move& ttMove, int ply) {
    std::stable_sort(moves.begin(), moves.end(), [&](const Move& a, const Move& c) {
        return moveOrderingScore(b, a, ttMove, ply) > moveOrderingScore(b, c, ttMove, ply);
    });
}
int evaluatePosition(const Board& b) {
    int score = 0;
    int phase = 0;
    int pawns[2][8]{};
    int bishops[2]{};
    
    for (char p : b.sq) {
        switch (std::toupper(static_cast<unsigned char>(p))) {
            case 'N': case 'B': phase += 1; break;
            case 'R': phase += 2; break;
            case 'Q': phase += 4; break;
            default: break;
        }
    }
    phase = std::min(phase, 24);
    for (int sq = 0; sq < 64; ++sq) {
        char p = b.sq[sq];
        if (p == '.') continue;
        const bool white = Board::isWhite(p);
        const int side = white ? 1 : 0;
        const int file = sq % 8, rank = sq / 8;
        const int relativeRank = white ? rank : 7 - rank;
        const char type = static_cast<char>(std::toupper(static_cast<unsigned char>(p)));
        int value = pieceValue(p);
        int center = 7 - (std::abs(3 - file) + std::abs(3 - rank));
        if (type == 'P') {
            ++pawns[side][file];
            value += relativeRank * relativeRank * 3;
            if (file >= 2 && file <= 5) value += 5;
        } else if (type == 'N') {
            value += center * 9;
        } else if (type == 'B') {
            value += center * 5;
            ++bishops[side];
        } else if (type == 'R') {
            if (relativeRank == 6) value += 18;
        } else if (type == 'Q') {
        } else if (type == 'K') {
            // Keep the king sheltered in the opening, centralize it in endings.
            value += phase < 8 ? -center * 5 : center * 8;
        }
        score += white ? value : -value;
    }
    for (int side = 0; side < 2; ++side) {
        const int sign = side ? 1 : -1;
        if (bishops[side] >= 2) score += sign * 28;
        for (int file = 0; file < 8; ++file) {
            if (pawns[side][file] > 1) score -= sign * 14 * (pawns[side][file] - 1);
            if (pawns[side][file] && (file == 0 || pawns[side][file - 1] == 0) &&
                (file == 7 || pawns[side][file + 1] == 0)) score -= sign * 12;
        }
        for (int sq = 0; sq < 64; ++sq) {
            char p = b.sq[sq];
            if (p == '.' || std::toupper(static_cast<unsigned char>(p)) != 'P' ||
                Board::isWhite(p) != (side == 1)) continue;
            int file = sq % 8, rank = sq / 8;
            bool passed = true;
            for (int other = 0; other < 64; ++other) {
                char enemy = b.sq[other];
                if (enemy == '.' || std::toupper(static_cast<unsigned char>(enemy)) != 'P' ||
                    Board::isWhite(enemy) == (side == 1)) continue;
                int ef = other % 8, er = other / 8;
                if (std::abs(ef - file) <= 1 &&
                    (side == 1 ? er > rank : er < rank)) { passed = false; break; }
            }
            if (passed) {
                int advance = side == 1 ? rank : 7 - rank;
                score += sign * (12 + advance * advance * 5);
            }
        }
    }
    return b.whiteToMove ? score : -score;
}
int quiescence(Board& board, int alpha, int beta, int ply, std::uint64_t& nodes) {
    ++nodes;
    if (ply >= MAX_PLY - 1) return evaluatePosition(board);
    const bool checked = board.inCheck(board.whiteToMove);
    int standPat = -INF;
    if (!checked) {
        standPat = evaluatePosition(board);
        if (standPat >= beta) return beta;
        if (standPat > alpha) alpha = standPat;
    }
    auto moves = board.legalMoves();
    if (moves.empty()) return checked ? -MATE + ply : 0;
    if (!checked) {
        moves.erase(std::remove_if(moves.begin(), moves.end(), [&](const Move& m) {
            return !isCapture(board, m) && !m.promotion;
        }), moves.end());
    }
    orderMoves(board, moves, Move{}, ply);
    for (const Move& m : moves) {
        Board next = board;
        next.makeMove(m);
        int score = -quiescence(next, -beta, -alpha, ply + 1, nodes);
        if (score >= beta) return beta;
        if (score > alpha) alpha = score;
    }
    return alpha;
}
int negamax(Board& board, int depth, int alpha, int beta, int ply, std::uint64_t& nodes) {
    ++nodes;
    if (ply >= MAX_PLY - 1) return evaluatePosition(board);
    if (board.halfmove >= 100) return 0;
    if (depth <= 0) return quiescence(board, alpha, beta, ply, nodes);

    const int originalAlpha = alpha;
    const std::uint64_t key = positionKey(board);
    TTEntry& entry = transpositionTable[key & (TT_SIZE - 1)];
    Move ttMove{};
    if (entry.key == key) {
        ttMove = entry.move;
        if (entry.depth >= depth) {
            int ttScore = scoreFromTable(entry.score, ply);
            if (entry.bound == TT_EXACT) return ttScore;
            if (entry.bound == TT_LOWER && ttScore >= beta) return ttScore;
            if (entry.bound == TT_UPPER && ttScore <= alpha) return ttScore;
        }
    }

    auto moves = board.legalMoves();
    if (moves.empty()) return board.inCheck(board.whiteToMove) ? -MATE + ply : 0;
    orderMoves(board, moves, ttMove, ply);
    int bestScore = -INF;
    Move bestMove = moves.front();
    int searchedMoves = 0;
    const bool improvingContext = !board.inCheck(board.whiteToMove);
    for (const Move& m : moves) {
        Board next = board;
        next.makeMove(m);
        int score;
        if (searchedMoves == 0) {
            score = -negamax(next, depth - 1, -beta, -alpha, ply + 1, nodes);
        } else {
            const bool quiet = !isCapture(board, m) && !m.promotion;
            const int reduction = (depth >= 3 && searchedMoves >= 3 && quiet && improvingContext) ? 1 : 0;
            score = -negamax(next, depth - 1 - reduction, -alpha - 1, -alpha, ply + 1, nodes);
            if (reduction && score > alpha) {
                score = -negamax(next, depth - 1, -alpha - 1, -alpha, ply + 1, nodes);
            }
            if (score > alpha && score < beta) {
                score = -negamax(next, depth - 1, -beta, -alpha, ply + 1, nodes);
            }
        }
        ++searchedMoves;
        if (score > bestScore) { bestScore = score; bestMove = m; }
        if (score > alpha) alpha = score;
        if (alpha >= beta) {
            if (!isCapture(board, m) && ply < MAX_PLY) {
                if (!sameMove(m, killers[ply][0])) {
                    killers[ply][1] = killers[ply][0];
                    killers[ply][0] = m;
                }
                int& h = historyHeuristic[board.whiteToMove ? 1 : 0][m.from][m.to];
                h = std::min(100000, h + depth * depth);
            }
            break;
        }
    }
    entry.key = key;
    entry.move = bestMove;
    entry.score = scoreToTable(bestScore, ply);
    entry.depth = depth;
    entry.bound = bestScore <= originalAlpha ? TT_UPPER : (bestScore >= beta ? TT_LOWER : TT_EXACT);
    return bestScore;
}
void clearSearchState() {
    transpositionTable.fill(TTEntry{});
    for (int ply = 0; ply < MAX_PLY; ++ply) {
        killers[ply][0] = Move{};
        killers[ply][1] = Move{};
    }
    for (int side = 0; side < 2; ++side)
        for (int from = 0; from < 64; ++from)
            for (int to = 0; to < 64; ++to)
                historyHeuristic[side][from][to] = 0;
}

Move searchBestMove(Board& board, int maxDepth) {
    auto rootMoves = board.legalMoves();
    if (rootMoves.empty()) return {};
    Move bookMove = openingBookMove(board);
    if (bookMove.from >= 0 && std::any_of(rootMoves.begin(), rootMoves.end(), [&](const Move& m) {
        return sameMove(m, bookMove);
    })) return bookMove;
    Move best = rootMoves.front();
    std::uint64_t nodes = 0;
    for (int ply = 0; ply < MAX_PLY; ++ply) {
        killers[ply][0] = Move{};
        killers[ply][1] = Move{};
    }
    for (int depth = 1; depth <= std::clamp(maxDepth, 1, 16); ++depth) {
        const std::uint64_t key = positionKey(board);
        const TTEntry& cached = transpositionTable[key & (TT_SIZE - 1)];
        Move ttMove = cached.key == key ? cached.move : Move{};
        orderMoves(board, rootMoves, ttMove, 0);
        int alpha = -INF;
        Move iterationBest = best;
        int searchedMoves = 0;
        for (const Move& m : rootMoves) {
            Board next = board;
            next.makeMove(m);
            int score;
            if (searchedMoves == 0) {
                score = -negamax(next, depth - 1, -INF, -alpha, 1, nodes);
            } else {
                score = -negamax(next, depth - 1, -alpha - 1, -alpha, 1, nodes);
                if (score > alpha) {
                    score = -negamax(next, depth - 1, -INF, -alpha, 1, nodes);
                }
            }
            ++searchedMoves;
            if (score > alpha) {
                alpha = score;
                iterationBest = m;
            }
        }
        best = iterationBest;
        rootMoves.erase(std::remove_if(rootMoves.begin(), rootMoves.end(), [&](const Move& m) {
            return sameMove(m, best);
        }), rootMoves.end());
        rootMoves.insert(rootMoves.begin(), best);
    }
    return best;
}

bool parseMove(const Board& board,const std::string& text,Move& result) {
    if(text.size()!=4 && text.size()!=5) return false;
    if(text[0]<'a'||text[0]>'h'||text[2]<'a'||text[2]>'h'||
       text[1]<'1'||text[1]>'8'||text[3]<'1'||text[3]>'8') return false;
    Move wanted{(text[1]-'1')*8+text[0]-'a',(text[3]-'1')*8+text[2]-'a',0};
    if(text.size()==5) wanted.promotion=static_cast<char>(std::toupper(text[4]));
    for(const Move& m:board.legalMoves())
        if(m.from==wanted.from && m.to==wanted.to && m.promotion==wanted.promotion) { result=m; return true; }
    return false;
}

void setPosition(Board& board,std::istringstream& in) {
    std::string token;
    in>>token;
    if(token=="startpos") board.setStart();
    else if(token=="fen") {
        std::string fen,part;
        for(int i=0;i<6 && in>>part;++i) { if(i) fen+=' '; fen+=part; }
        if(!board.loadFen(fen)) { std::cerr<<"info string invalid FEN\n"; return; }
    } else return;
    if(in>>token && token=="moves") {
        while(in>>token) {
            Move m;
            if(!parseMove(board,token,m)) { std::cerr<<"info string ignored invalid move "<<token<<"\n"; break; }
            board.makeMove(m);
        }
    }
}

void uciLoop() {
    Board board;
    std::string line;
    while(std::getline(std::cin,line)) {
        std::istringstream in(line);
        std::string command;
        in>>command;
        if(command=="uci") {
            std::cout<<"id name 777ChessEngine 0.1.0\n";
            std::cout<<"id author 777GDONLINE\n";
            std::cout<<"uciok\n";
        } else if(command=="isready") std::cout<<"readyok\n";
        else if(command=="ucinewgame") board.setStart();
        else if(command=="position") setPosition(board,in);
        else if(command=="go") {
            int depth=5;
            std::string option;
            while(in>>option) if(option=="depth") { if(in>>depth) depth=std::clamp(depth,1,12); }
            Move best=searchBestMove(board,depth);
            std::cout<<"bestmove "<<(best.from<0 ? "0000" : board.moveName(best))<<"\n";
        } else if(command=="d") {
            for(int r=7;r>=0;--r) {
                for(int f=0;f<8;++f) std::cout<<board.sq[r*8+f]<<' ';
                std::cout<<'\n';
            }
            std::cout<<"Fen side: "<<(board.whiteToMove?"white":"black")<<"\n";
        } else if(command=="quit") break;
    }
}
}

int main() {
    uciLoop();
    return 0;
}
