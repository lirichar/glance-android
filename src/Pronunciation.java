package ink.glance.study;

import android.content.res.AssetFileDescriptor;
import android.media.AudioAttributes;
import android.media.MediaPlayer;
import android.speech.tts.TextToSpeech;
import java.util.Locale;

final class Pronunciation {
  private final Main host;
  private MediaPlayer active;
  private TextToSpeech engine;
  private boolean ready, closed;
  private String pending;

  Pronunciation(Main host) {
    this.host = host;
  }

  void stop() {
    pending = null;
    if (active != null) {
      MediaPlayer old = active;
      active = null;
      old.release();
    }
    if (engine != null && ready) engine.stop();
  }

  void dispose() {
    closed = true;
    stop();
    if (engine != null) engine.shutdown();
  }

  void play(int index, int column) {
    stop();
    String[] word = host.b.word(index);
    if (host.b.vocab()) {
      custom(column == 7 ? word[7] : word[3]);
      return;
    }
    if (column == 7 && !word[7].equals(host.b.words.get(index)[7])) {
      custom(word[7]);
      return;
    }
    String file = "ja/" + (column == 0 ? "k" : column == 4 ? "w" : "s") + index + ".wav";
    try (AssetFileDescriptor fd = host.getAssets().openFd(file)) {
      MediaPlayer p = new MediaPlayer();
      active = p;
      p.setAudioAttributes(
          new AudioAttributes.Builder()
              .setContentType(AudioAttributes.CONTENT_TYPE_SPEECH)
              .setUsage(AudioAttributes.USAGE_MEDIA)
              .build());
      p.setOnErrorListener(
          (player, what, extra) -> {
            if (player == active) fail();
            return true;
          });
      p.setOnCompletionListener(
          player -> {
            if (player == active) stop();
          });
      p.setOnPreparedListener(
          player -> {
            if (player == active) player.start();
          });
      p.setDataSource(fd.getFileDescriptor(), fd.getStartOffset(), fd.getLength());
      p.prepareAsync();
    } catch (Exception ex) {
      fail();
    }
  }

  private void fail() {
    stop();
    host.toast("内置音频播放失败，请检查媒体输出");
  }

  private void custom(String text) {
    pending = text;
    if (engine == null) {
      try {
        engine =
            new TextToSpeech(
                host,
                status ->
                    host.runOnUiThread(
                        () -> {
                          if (closed) return;
                          ready =
                              status == TextToSpeech.SUCCESS
                                  && engine != null
                                  && engine.setLanguage(Locale.forLanguageTag(host.b.language()))
                                      >= 0;
                          if (pending != null) readCustom();
                        }));
      } catch (Exception e) {
        readCustom();
      }
    } else readCustom();
  }

  private void readCustom() {
    if (!ready
        || engine.speak(pending, TextToSpeech.QUEUE_FLUSH, null, "custom") == TextToSpeech.ERROR)
      host.toast("当前内容需要对应语言的系统语音包。");
    pending = null;
  }
}
