package com.jarvis.app;
import android.app.Activity;
import android.content.*;
import android.media.projection.MediaProjectionManager;
import android.net.Uri;
import android.os.Bundle;
import android.provider.Settings;
import android.speech.RecognizerIntent;
import android.widget.*;

public class MainActivity extends Activity {
  EditText key, ask; SharedPreferences p;
  protected void onCreate(Bundle b) {
    super.onCreate(b);
    p = getSharedPreferences("j", 0);
    LinearLayout l = new LinearLayout(this); l.setOrientation(1); l.setPadding(40,80,40,40);
    key = field(l, "Chave da API Anthropic", "key");
    key.setInputType(129);
    ask = field(l, "O que você quer saber sobre o jogo?", "ask");
    button(l, "Falar pergunta", () -> {
      try { startActivityForResult(new Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH)
        .putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL, "free_form")
        .putExtra(RecognizerIntent.EXTRA_LANGUAGE, "pt-BR"), 1); }
      catch (Exception e) { Toast.makeText(this, "Sem reconhecimento de voz", 1).show(); }
    });
    button(l, "Ligar Jarvis (outros jogos)", () -> {
      save();
      if (!Settings.canDrawOverlays(this))
        startActivity(new Intent(Settings.ACTION_MANAGE_OVERLAY_PERMISSION, Uri.parse("package:" + getPackageName())));
      else startActivityForResult(getSystemService(MediaProjectionManager.class).createScreenCaptureIntent(), 2);
    });
    button(l, "Xadrez: treinar com Stockfish", () -> startActivity(new Intent(this, ChessActivity.class)));
    setContentView(l);
  }
  EditText field(LinearLayout l, String hint, String k) {
    EditText e = new EditText(this); e.setHint(hint); e.setText(p.getString(k, "")); l.addView(e); return e;
  }
  void button(LinearLayout l, String t, Runnable r) {
    Button x = new Button(this); x.setText(t); x.setOnClickListener(v -> r.run()); l.addView(x);
  }
  void save() { p.edit().putString("key", key.getText().toString().trim()).putString("ask", ask.getText().toString()).apply(); }
  protected void onPause() { super.onPause(); save(); }
  protected void onActivityResult(int req, int res, Intent d) {
    if (res != RESULT_OK || d == null) return;
    if (req == 1) { ask.setText(d.getStringArrayListExtra(RecognizerIntent.EXTRA_RESULTS).get(0)); save(); }
    else { startForegroundService(new Intent(this, BubbleService.class).putExtra("data", d).putExtra("res", res)); moveTaskToBack(true); }
  }
}
