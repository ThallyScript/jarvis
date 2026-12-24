package com.jarvis.app;
import android.app.*;
import android.content.Intent;
import android.content.SharedPreferences;
import android.content.res.Configuration;
import android.graphics.*;
import android.graphics.drawable.GradientDrawable;
import android.hardware.display.VirtualDisplay;
import android.media.*;
import android.media.projection.*;
import android.os.*;
import android.speech.tts.TextToSpeech;
import android.util.*;
import android.util.Base64;
import android.view.*;
import android.widget.*;
import java.io.*;
import java.net.*;
import java.util.*;
import org.json.*;

public class BubbleService extends Service {
  WindowManager wm; TextView bubble; View panel; MediaProjection mp; VirtualDisplay vd; ImageReader reader;
  Image last; TextToSpeech tts; boolean busy, config; SharedPreferences p; WindowManager.LayoutParams lp;
  String answer = "Toque em uma opção para eu olhar a tela.", question = "";
  Handler ui = new Handler(Looper.getMainLooper());
  static final int[] SIZES = {36, 48, 64}, COLORS = {0xFF22D3EE, 0xFF4ADE80, 0xFFF472B6, 0xFFFBBF24};
  static final int[] ALPHAS = {100, 70, 40};
  public IBinder onBind(Intent i) { return null; }

  public int onStartCommand(Intent i, int f, int id) {
    if (mp != null || i == null) return START_NOT_STICKY;
    getSystemService(NotificationManager.class).createNotificationChannel(new NotificationChannel("j", "Jarvis", 2));
    startForeground(1, new Notification.Builder(this, "j").setContentTitle("Jarvis ativo")
      .setSmallIcon(android.R.drawable.ic_menu_view).build(), 32);
    p = getSharedPreferences("j", 0);
    wm = getSystemService(WindowManager.class);
    mp = getSystemService(MediaProjectionManager.class).getMediaProjection(i.getIntExtra("res", 0), i.getParcelableExtra("data"));
    mp.registerCallback(new MediaProjection.Callback() { public void onStop() { stopSelf(); } }, ui);
    capture();
    tts = new TextToSpeech(this, st -> { if (st == 0) tts.setLanguage(new Locale("pt", "BR")); });
    addBubble();
    return START_NOT_STICKY;
  }

  DisplayMetrics screen() {
    DisplayMetrics m = new DisplayMetrics(); wm.getDefaultDisplay().getRealMetrics(m); return m;
  }

  void capture() {
    DisplayMetrics m = screen();
    ImageReader old = reader;
    if (last != null) { last.close(); last = null; }
    reader = ImageReader.newInstance(m.widthPixels, m.heightPixels, PixelFormat.RGBA_8888, 3);
    reader.setOnImageAvailableListener(r -> {
      if (r != reader) return;
      Image n = r.acquireLatestImage();
      if (n != null) { if (last != null) last.close(); last = n; }
    }, ui);
    if (vd == null)
      vd = mp.createVirtualDisplay("j", m.widthPixels, m.heightPixels, m.densityDpi, 16, reader.getSurface(), null, null);
    else { vd.resize(m.widthPixels, m.heightPixels, m.densityDpi); vd.setSurface(reader.getSurface()); }
    if (old != null) old.close();
  }

  public void onConfigurationChanged(Configuration c) {
    super.onConfigurationChanged(c);
    if (mp == null) return;
    closePanel(); capture();
  }

  int dp(int v) { return (int) (v * getResources().getDisplayMetrics().density); }

  WindowManager.LayoutParams window(int w, int h) {
    return new WindowManager.LayoutParams(w, h, WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY,
      WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE, PixelFormat.TRANSLUCENT);
  }

  void addBubble() {
    bubble = new TextView(this); bubble.setText("J"); bubble.setGravity(Gravity.CENTER);
    lp = window(1, 1); lp.gravity = Gravity.TOP | Gravity.START;
    lp.x = p.getInt("x", 0); lp.y = p.getInt("y", 200);
    style();
    bubble.setOnTouchListener(new View.OnTouchListener() {
      float downX, downY; int startX, startY; boolean moved;
      public boolean onTouch(View v, MotionEvent e) {
        float dx = e.getRawX() - downX, dy = e.getRawY() - downY;
        if (e.getAction() == MotionEvent.ACTION_DOWN) {
          downX = e.getRawX(); downY = e.getRawY(); startX = lp.x; startY = lp.y; moved = false;
        } else if (e.getAction() == MotionEvent.ACTION_MOVE) {
          if (Math.abs(dx) > dp(8) || Math.abs(dy) > dp(8)) moved = true;
          if (moved) {
            DisplayMetrics m = screen();
            lp.x = Math.max(0, Math.min(m.widthPixels - lp.width, startX + (int) dx));
            lp.y = Math.max(0, Math.min(m.heightPixels - lp.height, startY + (int) dy));
            wm.updateViewLayout(bubble, lp);
          }
        } else if (e.getAction() == MotionEvent.ACTION_UP) {
          if (moved) p.edit().putInt("x", lp.x).putInt("y", lp.y).apply();
          else if (panel == null) openPanel();
          else closePanel();
        }
        return true;
      }
    });
    wm.addView(bubble, lp);
  }

  void style() {
    int size = SIZES[p.getInt("size", 0)];
    lp.width = lp.height = dp(size);
    bubble.setTextSize(size / 2.5f);
    bubble.setTextColor(COLORS[p.getInt("color", 0)]);
    GradientDrawable g = Ui.round(0xFF10233A); g.setCornerRadius(dp(10)); g.setStroke(dp(2), COLORS[p.getInt("color", 0)]);
    bubble.setBackground(g);
    bubble.setAlpha(ALPHAS[p.getInt("alpha", 0)] / 100f);
  }

  void cycle(String key, int n) {
    p.edit().putInt(key, (p.getInt(key, 0) + 1) % n).apply();
    style(); wm.updateViewLayout(bubble, lp); closePanel(); openPanel();
  }

  void openPanel() {
    closePanel();
    LinearLayout l = Ui.column(this); l.setPadding(32, 24, 32, 32);
    Ui.label(l, config ? "Aparência" : "J.A.R.V.I.S", 20, COLORS[p.getInt("color", 0)]);
    if (config) {
      Ui.button(l, "Tamanho: " + SIZES[p.getInt("size", 0)], false, () -> cycle("size", SIZES.length));
      Ui.button(l, "Trocar cor", false, () -> cycle("color", COLORS.length));
      Ui.button(l, "Opacidade: " + ALPHAS[p.getInt("alpha", 0)] + "%", false, () -> cycle("alpha", ALPHAS.length));
      Ui.button(l, p.getBoolean("mute", false) ? "Voz: desligada" : "Voz: ligada", false, () -> {
        p.edit().putBoolean("mute", !p.getBoolean("mute", false)).apply(); tts.stop(); openPanel();
      });
      Ui.button(l, "Voltar", true, () -> { config = false; openPanel(); });
    } else {
      Ui.label(l, answer, 16, Ui.TEXT);
      Ui.button(l, "O que faço agora?", true, () -> analyze("O que faço agora?"));
      Ui.button(l, "Explique esta tela", false, () -> analyze("Explique o que aparece nesta tela."));
      String mine = p.getString("ask", "");
      if (!mine.isEmpty()) Ui.button(l, "Minha pergunta", false, () -> analyze(mine));
      Ui.button(l, "Aparência", false, () -> { config = true; openPanel(); });
      Ui.button(l, "Fechar", false, this::closePanel);
      Ui.button(l, "Desligar Jarvis", false, this::stopSelf);
    }
    ScrollView sv = new ScrollView(this); sv.setBackground(Ui.round(Ui.BG)); sv.setClipToOutline(true); sv.addView(l);
    DisplayMetrics m = screen();
    WindowManager.LayoutParams w = window(Math.min(dp(300), m.widthPixels * 9 / 10), m.heightPixels * 3 / 4);
    panel = sv; wm.addView(panel, w);
  }

  void closePanel() { if (panel != null) { wm.removeView(panel); panel = null; } }

  void analyze(String q) {
    if (busy) return;
    busy = true; question = q;
    closePanel(); bubble.setVisibility(View.INVISIBLE);
    ui.postDelayed(this::send, 500);
  }

  void send() {
    if (mp == null) return;
    bubble.setVisibility(View.VISIBLE);
    if (last == null) { finish("Não consegui capturar a tela. Tente de novo."); return; }
    Image.Plane pl = last.getPlanes()[0];
    Bitmap bm = Bitmap.createBitmap(pl.getRowStride() / pl.getPixelStride(), last.getHeight(), Bitmap.Config.ARGB_8888);
    pl.getBuffer().rewind();
    bm.copyPixelsFromBuffer(pl.getBuffer());
    bubble.setText("...");
    new Thread(() -> {
      String out;
      try { out = call(bm); } catch (Exception e) { out = "Erro: " + e.getMessage(); }
      String text = out;
      ui.post(() -> { if (mp != null) finish(text); });
    }).start();
  }

  void finish(String text) {
    busy = false; answer = text; config = false; bubble.setText("J");
    openPanel();
    if (!p.getBoolean("mute", false)) tts.speak(text, 0, null, "j");
  }

  String call(Bitmap bm) throws Exception {
    ByteArrayOutputStream o = new ByteArrayOutputStream();
    bm.compress(Bitmap.CompressFormat.JPEG, 70, o);
    JSONObject img = new JSONObject().put("inline_data", new JSONObject()
      .put("mime_type", "image/jpeg").put("data", Base64.encodeToString(o.toByteArray(), Base64.NO_WRAP)));
    JSONObject txt = new JSONObject().put("text", question);
    JSONObject sys = new JSONObject().put("parts", new JSONArray().put(new JSONObject().put("text",
      "Você é Jarvis, assistente de jogos. Responda em português, em até 2 frases. Não sugira lances de xadrez a partir da tela; indique o modo treino do app.")));
    JSONObject body = new JSONObject().put("system_instruction", sys).put("contents",
      new JSONArray().put(new JSONObject().put("parts", new JSONArray().put(img).put(txt))));
    HttpURLConnection c = (HttpURLConnection) new URL(
      "https://generativelanguage.googleapis.com/v1beta/models/gemini-3.8-flash:generateContent").openConnection();
    c.setRequestProperty("x-goog-api-key", p.getString("gemini", ""));
    c.setRequestProperty("content-type", "application/json");
    c.setDoOutput(true); c.setConnectTimeout(20000); c.setReadTimeout(60000);
    try (OutputStream s = c.getOutputStream()) { s.write(body.toString().getBytes("UTF-8")); }
    int code = c.getResponseCode();
    if (code == 429) return "Limite gratuito atingido. Espere um pouco e tente de novo.";
    if (code == 503) return "O Gemini está ocupado. Tente de novo.";
    if (code != 200) return "Erro do Gemini " + code + ". Confira sua chave.";
    JSONArray a = new JSONObject(new Scanner(c.getInputStream(), "UTF-8").useDelimiter("\\A").next())
      .getJSONArray("candidates").getJSONObject(0).getJSONObject("content").getJSONArray("parts");
    for (int k = 0; k < a.length(); k++) {
      JSONObject part = a.getJSONObject(k);
      if (part.has("text") && !part.optBoolean("thought")) return part.getString("text");
    }
    return "Sem resposta";
  }

  public void onDestroy() {
    ui.removeCallbacksAndMessages(null); closePanel();
    if (bubble != null) wm.removeView(bubble);
    if (vd != null) vd.release();
    MediaProjection m = mp; mp = null;
    if (m != null) m.stop();
    if (tts != null) tts.shutdown();
  }
}
