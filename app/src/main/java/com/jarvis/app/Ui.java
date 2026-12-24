package com.jarvis.app;
import android.content.Context;
import android.graphics.drawable.GradientDrawable;
import android.widget.*;

class Ui {
  static final int BG = 0xFF07111F, CARD = 0xFF10233A, ACCENT = 0xFF22D3EE, TEXT = 0xFFE6F1FF, MUTED = 0xFF8AA4C2;
  static GradientDrawable round(int color) {
    GradientDrawable g = new GradientDrawable(); g.setColor(color); g.setCornerRadius(36); return g;
  }
  static LinearLayout column(Context c) {
    LinearLayout l = new LinearLayout(c); l.setOrientation(LinearLayout.VERTICAL);
    l.setPadding(40, 80, 40, 40); l.setBackgroundColor(BG); return l;
  }
  static TextView label(LinearLayout l, String t, int size, int color) {
    TextView v = new TextView(l.getContext()); v.setText(t); v.setTextSize(size); v.setTextColor(color);
    v.setPadding(8, 16, 8, 8); l.addView(v); return v;
  }
  static void add(LinearLayout l, android.view.View v) {
    LinearLayout.LayoutParams p = new LinearLayout.LayoutParams(-1, -2); p.topMargin = 20; l.addView(v, p);
  }
  static EditText field(LinearLayout l, String hint) {
    EditText e = new EditText(l.getContext()); e.setHint(hint); e.setTextColor(TEXT); e.setHintTextColor(MUTED);
    e.setBackground(round(CARD)); e.setPadding(36, 32, 36, 32); add(l, e); return e;
  }
  static Button button(LinearLayout l, String t, boolean main, Runnable r) {
    Button b = new Button(l.getContext()); b.setText(t); b.setAllCaps(false); b.setTextSize(16);
    b.setTextColor(main ? BG : TEXT); b.setBackground(round(main ? ACCENT : CARD));
    b.setOnClickListener(v -> r.run()); add(l, b); return b;
  }
}
