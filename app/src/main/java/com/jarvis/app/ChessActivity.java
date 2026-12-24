package com.jarvis.app;
import android.app.Activity;
import android.content.Context;
import android.graphics.*;
import android.os.Bundle;
import android.view.*;
import android.widget.*;
import java.io.*;
import java.util.*;
import java.util.concurrent.*;

public class ChessActivity extends Activity {
  Process sf; BufferedReader in; PrintWriter out;
  ExecutorService ex = Executors.newSingleThreadExecutor();
  ArrayList<String> moves = new ArrayList<>(), legal = new ArrayList<>();
  String fen = "rnbqkbnr/pppppppp/8/8/8/8/PPPPPPPP/RNBQKBNR", sel, hint;
  boolean busy = true; int level = 20; android.speech.tts.TextToSpeech tts; TextView status; Board board;

  protected void onCreate(Bundle b) {
    super.onCreate(b);
    tts = new android.speech.tts.TextToSpeech(this, st -> { if (st == 0) tts.setLanguage(new Locale("pt", "BR")); });
    LinearLayout l = new LinearLayout(this); l.setOrientation(1); l.setPadding(0,60,0,0);
    status = new TextView(this); status.setTextSize(18); l.addView(status);
    board = new Board(this); l.addView(board);
    button(l, "Voltar lance", () -> run(() -> { for (int k = 0; k < 2 && !moves.isEmpty(); k++) moves.remove(moves.size()-1); refresh(); suggest(); }));
    button(l, "Nível do bot +", () -> { level = (level + 5) % 25; // 0..20 status.setText("Nível " + level); });
    setContentView(l);
    ex.execute(() -> {
      try {
        sf = new ProcessBuilder(getApplicationInfo().nativeLibraryDir + "/libstockfish.so").redirectErrorStream(true).start();
        in = new BufferedReader(new InputStreamReader(sf.getInputStream()));
        out = new PrintWriter(sf.getOutputStream(), true);
        refresh(); suggest(); done();
      } catch (Exception e) { show("Stockfish falhou: " + e.getMessage()); }
    });
  }
  void button(LinearLayout l, String t, Runnable r) {
    Button x = new Button(this); x.setText(t); x.setOnClickListener(v -> r.run()); l.addView(x);
  }
  interface Job { void go() throws Exception; }
  void run(Job j) {
    if (busy) return;
    busy = true; hint = sel = null;
    ex.execute(() -> { try { j.go(); } catch (Exception e) { show("Erro: " + e.getMessage()); } done(); });
  }
  void done() { runOnUiThread(() -> { busy = false; board.invalidate(); }); }
  void show(String s) { runOnUiThread(() -> status.setText(s)); }
  String read(String start) throws IOException {
    String s;
    while ((s = in.readLine()) != null) if (s.startsWith(start)) return s;
    throw new IOException("motor fechou");
  }
  void suggest() throws IOException {
    String m = best(20);
    if (m.startsWith("(")) return;
    runOnUiThread(() -> {
      hint = m; board.invalidate();
      tts.speak("Jogue " + m.substring(0, 2) + " para " + m.substring(2, 4), 0, null, "x");
    });
  }
  void position() { out.println("position startpos" + (moves.isEmpty() ? "" : " moves " + String.join(" ", moves))); }
  String best(int skill) throws IOException {
    out.println("setoption name Skill Level value " + skill); position();
    out.println("go movetime 800");
    return read("bestmove").split(" ")[1];
  }
  void refresh() throws IOException {
    position(); out.println("d");
    String f = read("Fen:").substring(5).split(" ")[0]; read("Checkers");
    out.println("go perft 1");
    ArrayList<String> list = new ArrayList<>(); String s;
    while (!(s = in.readLine()).startsWith("Nodes searched")) if (s.matches("[a-h][1-8].*: \\d+")) list.add(s.split(":")[0]);
    runOnUiThread(() -> { fen = f; legal = list; status.setText(list.isEmpty() ? "Fim de jogo" : "Sua vez (brancas)"); board.invalidate(); });
  }
  void tap(String sq) {
    if (busy) return;
    if (sel != null) for (String m : legal) if (m.startsWith(sel + sq)) {
      run(() -> {
        moves.add(m); refresh();
        String r = best(level);
        if (!r.equals("(none)")) { moves.add(r); refresh(); suggest(); }
      });
      return;
    }
    sel = sq; board.invalidate();
  }
  protected void onDestroy() { super.onDestroy(); if (sf != null) sf.destroy(); ex.shutdownNow(); tts.shutdown(); }

  class Board extends View {
    Paint p = new Paint(1); float s;
    Board(Context c) { super(c); }
    protected void onMeasure(int w, int h) { int x = MeasureSpec.getSize(w); setMeasuredDimension(x, x); }
    float x(String q) { return (q.charAt(0) - 'a' + .5f) * s; }
    float y(String q) { return ('8' - q.charAt(1) + .5f) * s; }
    protected void onDraw(Canvas c) {
      s = getWidth() / 8f;
      for (int r = 0; r < 8; r++) for (int f = 0; f < 8; f++) {
        p.setColor((r + f) % 2 == 0 ? 0xFFEEDDBB : 0xFF778855);
        if (("" + (char)('a' + f) + (8 - r)).equals(sel)) p.setColor(0xFFDDCC44);
        c.drawRect(f*s, r*s, (f+1)*s, (r+1)*s, p);
      }
      p.setTextSize(s * .8f); p.setTextAlign(Paint.Align.CENTER);
      String[] rows = fen.split("/");
      for (int r = 0; r < 8; r++) {
        int f = 0;
        for (char ch : rows[r].toCharArray()) {
          if (Character.isDigit(ch)) { f += ch - '0'; continue; }
          p.setColor(Character.isUpperCase(ch) ? Color.WHITE : Color.BLACK);
          p.setShadowLayer(4, 0, 0, Character.isUpperCase(ch) ? Color.BLACK : Color.WHITE);
          c.drawText("♚♛♜♝♞♟".charAt("kqrbnp".indexOf(Character.toLowerCase(ch))) + "\uFE0E", (f+.5f)*s, (r+.8f)*s, p);
          f++;
        }
      }
      p.clearShadowLayer();
      if (hint != null && !hint.startsWith("(")) {
        float a = x(hint), b = y(hint), d = x(hint.substring(2)), e = y(hint.substring(2));
        p.setColor(0xCC0099FF); p.setStrokeWidth(s * .15f);
        c.drawLine(a, b, d, e, p); c.drawCircle(d, e, s * .22f, p);
      }
    }
    public boolean onTouchEvent(MotionEvent e) {
      if (e.getAction() == 0 && e.getY() < 8*s)
        tap("" + (char)('a' + (int)(e.getX()/s)) + (8 - (int)(e.getY()/s)));
      return true;
    }
  }
}
