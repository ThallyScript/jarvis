package com.jarvis.app;
import android.app.*;
import android.content.Intent;
import android.graphics.*;
import android.hardware.display.VirtualDisplay;
import android.media.*;
import android.media.projection.*;
import android.os.*;
import android.speech.tts.TextToSpeech;
import android.util.*;
import android.view.*;
import android.widget.*;
import java.io.*;
import java.net.*;
import java.util.*;
import android.util.Base64;
import org.json.*;

public class BubbleService extends Service {
  WindowManager wm; TextView bubble; MediaProjection mp; VirtualDisplay vd; ImageReader reader;
  Image last; TextToSpeech tts; boolean busy;
  Handler ui = new Handler(Looper.getMainLooper());
  public IBinder onBind(Intent i) { return null; }

  public int onStartCommand(Intent i, int f, int id) {
    if (mp != null || i == null) return START_NOT_STICKY;
    getSystemService(NotificationManager.class).createNotificationChannel(new NotificationChannel("j", "Jarvis", 2));
    startForeground(1, new Notification.Builder(this, "j").setContentTitle("Jarvis ativo")
      .setSmallIcon(android.R.drawable.ic_menu_view).build(), 32);
    mp = getSystemService(MediaProjectionManager.class).getMediaProjection(i.getIntExtra("res", 0), i.getParcelableExtra("data"));
    mp.registerCallback(new MediaProjection.Callback() { public void onStop() { stopSelf(); } }, ui);
    DisplayMetrics m = getResources().getDisplayMetrics();
    reader = ImageReader.newInstance(m.widthPixels, m.heightPixels, PixelFormat.RGBA_8888, 3);
    reader.setOnImageAvailableListener(r -> {
      Image n = r.acquireLatestImage();
      if (n != null) { if (last != null) last.close(); last = n; }
    }, ui);
    vd = mp.createVirtualDisplay("j", m.widthPixels, m.heightPixels, m.densityDpi, 16, reader.getSurface(), null, null);
    tts = new TextToSpeech(this, s -> { if (s == 0) tts.setLanguage(new Locale("pt", "BR")); });
    addBubble();
    return START_NOT_STICKY;
  }

  void addBubble() {
    wm = getSystemService(WindowManager.class);
    bubble = new TextView(this); bubble.setText("J"); bubble.setTextSize(22); bubble.setGravity(17);
    bubble.setTextColor(Color.CYAN); bubble.setBackgroundColor(0xCC001522);
    WindowManager.LayoutParams lp = new WindowManager.LayoutParams(130, 130,
      WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY, WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE, -3);
    bubble.setOnClickListener(v -> analyze());
    bubble.setOnLongClickListener(v -> { stopSelf(); return true; });
    wm.addView(bubble, lp);
  }

  void analyze() {
    if (busy || last == null) return;
    Image.Plane pl = last.getPlanes()[0];
    Bitmap bm = Bitmap.createBitmap(pl.getRowStride() / pl.getPixelStride(), last.getHeight(), Bitmap.Config.ARGB_8888);
    bm.copyPixelsFromBuffer(pl.getBuffer().rewind());
    busy = true; bubble.setText("...");
    new Thread(() -> {
      String out;
      try { out = call(bm); } catch (Exception e) { out = "Erro: " + e.getMessage(); }
      String text = out;
      ui.post(() -> {
        if (mp == null) return;
        busy = false; bubble.setText("J");
        Toast.makeText(this, text, 1).show();
        tts.speak(text, 0, null, "j");
      });
    }).start();
  }

  String call(Bitmap bm) throws Exception {
    ByteArrayOutputStream o = new ByteArrayOutputStream();
    bm.compress(Bitmap.CompressFormat.JPEG, 70, o);
    android.content.SharedPreferences p = getSharedPreferences("j", 0);
    JSONObject img = new JSONObject().put("type", "image").put("source", new JSONObject()
      .put("type", "base64").put("media_type", "image/jpeg").put("data", Base64.encodeToString(o.toByteArray(), 2)));
    JSONObject txt = new JSONObject().put("type", "text").put("text", "Pergunta: " + p.getString("ask", "O que faço agora?"));
    JSONObject body = new JSONObject().put("model", "claude-sonnet-5-6").put("max_tokens", 1000)
      .put("system", "Você é Jarvis, assistente de jogos. Responda em português, em até 2 frases. Faça o melhor lance do jogo.")
      .put("messages", new JSONArray().put(new JSONObject().put("role", "user").put("content", new JSONArray().put(img).put(txt))));
    HttpURLConnection c = (HttpURLConnection) new URL("https://api.anthropic.com/v1/messages").openConnection();
    c.setRequestProperty("x-api-key", p.getString("key", ""));
    c.setRequestProperty("anthropic-version", "2023-06-01");
    c.setRequestProperty("content-type", "application/json");
    c.setDoOutput(true); c.setConnectTimeout(20000); c.setReadTimeout(60000);
    try (OutputStream s = c.getOutputStream()) { s.write(body.toString().getBytes("UTF-8")); }
    if (c.getResponseCode() != 200) return "Erro da API: " + c.getResponseCode();
    JSONArray a = new JSONObject(new Scanner(c.getInputStream(), "UTF-8").useDelimiter("\\A").next()).getJSONArray("content");
    for (int k = 0; k < a.length(); k++)
      if (a.getJSONObject(k).getString("type").equals("text")) return a.getJSONObject(k).getString("text");
    return "Sem resposta";
  }

  public void onDestroy() {
    if (bubble != null) wm.removeView(bubble);
    if (vd != null) vd.release();
    MediaProjection m = mp; mp = null;
    if (m != null) m.stop();
    if (tts != null) tts.shutdown();
  }
}
