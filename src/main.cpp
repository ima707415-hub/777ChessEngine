#include <algorithm>
#include <array>
#include <cctype>
#include <cstdlib>
#include <iostream>
#include <limits>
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

int negamax(Board& board, int depth, int alpha, int beta, int ply) {
    auto moves=board.legalMoves();
    if (moves.empty()) return board.inCheck(board.whiteToMove) ? -MATE+ply : 0;
    if (depth<=0) return board.evaluate();

    auto captureValue = [&](const Move& m) {
        if (board.sq[m.to] == '.') return 0;
        auto index = std::string("PNBRQ").find(std::toupper(board.sq[m.to]));
        return index == std::string::npos ? 0 : VALUES[index];
    };
    std::stable_sort(moves.begin(),moves.end(),[&](const Move& a,const Move& b) {
        return captureValue(a) > captureValue(b);
    });
    int best=-INF;
    for (const Move& m:moves) {
        Board next=board;
        next.makeMove(m);
        int score=-negamax(next,depth-1,-beta,-alpha,ply+1);
        best=std::max(best,score);
        alpha=std::max(alpha,score);
        if(alpha>=beta) break;
    }
    return best;
}

Move searchBestMove(Board& board,int depth) {
    auto moves=board.legalMoves();
    if(moves.empty()) return {};
    Move best=moves.front();
    int alpha=-INF;
    for(const Move& m:moves) {
        Board next=board;
        next.makeMove(m);
        int score=-negamax(next,depth-1,-INF,-alpha,1);
        if(score>alpha) { alpha=score; best=m; }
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
