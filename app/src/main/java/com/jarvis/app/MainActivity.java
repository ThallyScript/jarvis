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
    LinearLayout l = Ui.column(this);
    Ui.label(l, "J.A.R.V.I.S", 34, Ui.ACCENT);
    Ui.label(l, "Seu assistente de jogos", 15, Ui.MUTED);
    Ui.label(l, "Chave gratuita do Gemini", 14, Ui.TEXT);
    key = Ui.field(l, "Cole a chave aqui");
    key.setInputType(129); key.setText(p.getString("gemini", ""));
    Ui.button(l, "Criar chave grátis", false, () ->
      startActivity(new Intent(Intent.ACTION_VIEW, Uri.parse("https://aistudio.google.com/apikey"))));
    Ui.label(l, "Pergunta sobre o jogo", 14, Ui.TEXT);
    ask = Ui.field(l, "Ex.: como passo desta fase?");
    ask.setText(p.getString("ask", ""));
    Ui.button(l, "🎤 Falar pergunta", false, () -> {
      try { startActivityForResult(new Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH)
        .putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL, "free_form")
        .putExtra(RecognizerIntent.EXTRA_LANGUAGE, "pt-BR"), 1); }
      catch (Exception e) { Toast.makeText(this, "Sem reconhecimento de voz", Toast.LENGTH_LONG).show(); }
    });
    Ui.button(l, "Ligar Jarvis", true, this::start);
    Ui.button(l, "♞ Treinar xadrez (sem chave)", false, () -> startActivity(new Intent(this, ChessActivity.class)));
    ScrollView s = new ScrollView(this); s.setBackgroundColor(Ui.BG); s.addView(l);
    setContentView(s);
  }
  void start() {
    save();
    if (key.getText().toString().trim().isEmpty())
      Toast.makeText(this, "Cole a chave do Gemini primeiro", Toast.LENGTH_LONG).show();
    else if (!Settings.canDrawOverlays(this))
      startActivity(new Intent(Settings.ACTION_MANAGE_OVERLAY_PERMISSION, Uri.parse("package:" + getPackageName())));
    else startActivityForResult(getSystemService(MediaProjectionManager.class).createScreenCaptureIntent(), 2);
  }
  void save() {
    p.edit().putString("gemini", key.getText().toString().trim()).putString("ask", ask.getText().toString()).apply();
  }
  protected void onPause() { super.onPause(); save(); }
  protected void onActivityResult(int req, int res, Intent d) {
    if (res != RESULT_OK || d == null) return;
    if (req == 1) { ask.setText(d.getStringArrayListExtra(RecognizerIntent.EXTRA_RESULTS).get(0)); save(); }
    else { startForegroundService(new Intent(this, BubbleService.class).putExtra("data", d).putExtra("res", res)); moveTaskToBack(true); }
  }
}
