package ink.glance.study;

import android.graphics.Bitmap;
import android.security.keystore.*;
import android.util.Base64;
import java.io.*;
import java.net.*;
import java.security.KeyStore;
import javax.crypto.*;
import javax.crypto.spec.GCMParameterSpec;
import javax.net.ssl.HttpsURLConnection;
import org.json.*;

class Provider {
  final Book b;

  Provider(Book book) {
    b = book;
  }

  static synchronized java.security.Key key() throws Exception {
    KeyStore ks = KeyStore.getInstance("AndroidKeyStore");
    ks.load(null);
    if (ks.containsAlias("providers")) return ks.getKey("providers", null);
    KeyGenerator gen = KeyGenerator.getInstance("AES", "AndroidKeyStore");
    gen.init(
        new KeyGenParameterSpec.Builder(
                "providers", KeyProperties.PURPOSE_ENCRYPT | KeyProperties.PURPOSE_DECRYPT)
            .setBlockModes("GCM")
            .setEncryptionPaddings("NoPadding")
            .build());
    return gen.generateKey();
  }

  void save(String type, String token) throws Exception {
    Cipher c = Cipher.getInstance("AES/GCM/NoPadding");
    c.init(Cipher.ENCRYPT_MODE, key());
    b.set(
        type + "secret",
        Base64.encodeToString(c.getIV(), 2)
            + "."
            + Base64.encodeToString(c.doFinal(token.getBytes("UTF-8")), 2));
  }

  String token(String type) throws Exception {
    String[] s = b.get(type + "secret", "").split("[.]");
    if (s.length != 2) return "";
    Cipher c = Cipher.getInstance("AES/GCM/NoPadding");
    c.init(Cipher.DECRYPT_MODE, key(), new GCMParameterSpec(128, Base64.decode(s[0], 2)));
    return new String(c.doFinal(Base64.decode(s[1], 2)), "UTF-8");
  }

  static void copy(InputStream in, OutputStream out, int limit) throws IOException {
    byte[] buf = new byte[16384];
    int n;
    while ((n = in.read(buf)) != -1) {
      if ((limit -= n) < 0) throw new IOException("文件过大");
      out.write(buf, 0, n);
    }
  }

  static HttpsURLConnection connect(String url) throws Exception {
    URL u = new URL(url);
    if (!u.getProtocol().equals("https") || u.getUserInfo() != null)
      throw new IOException("请填写 HTTPS 地址");
    HttpsURLConnection h = (HttpsURLConnection) u.openConnection();
    h.setInstanceFollowRedirects(false);
    h.setConnectTimeout(15000);
    h.setReadTimeout(150000);
    return h;
  }

  static void part(OutputStream out, String name, String value) throws Exception {
    out.write(
        ("--GlanceBoundary\r\nContent-Disposition: form-data; name=\""
                + name
                + "\"\r\n\r\n"
                + value
                + "\r\n")
            .getBytes("UTF-8"));
  }

  JSONObject call(String type, JSONObject body, File ref) throws Exception {
    HttpsURLConnection h = connect(b.get(type + "url", ""));
    try {
      String secret = token(type);
      if (!secret.isEmpty()) h.setRequestProperty("Authorization", "Bearer " + secret);
      h.setRequestMethod("POST");
      h.setDoOutput(true);
      h.setRequestProperty(
          "Content-Type",
          ref == null ? "application/json" : "multipart/form-data; boundary=GlanceBoundary");
      try (OutputStream out = h.getOutputStream()) {
        if (ref == null) out.write(body.toString().getBytes("UTF-8"));
        else {
          part(out, "model", body.getString("model"));
          part(out, "prompt", body.getString("prompt"));
          part(out, "size", body.getString("size"));
          out.write(
              "--GlanceBoundary\r\nContent-Disposition: form-data; name=\"image\"; filename=\"ref.png\"\r\nContent-Type: image/png\r\n\r\n"
                  .getBytes("UTF-8"));
          Bitmap bmp = Book.decode(ref);
          bmp.compress(Bitmap.CompressFormat.PNG, 100, out);
          bmp.recycle();
          out.write("\r\n--GlanceBoundary--\r\n".getBytes("UTF-8"));
        }
      }
      int status = h.getResponseCode();
      if (status / 100 != 2) throw new IOException("接口返回 HTTP " + status);
      ByteArrayOutputStream bytes = new ByteArrayOutputStream();
      try (InputStream in = h.getInputStream()) {
        copy(in, bytes, 24000000);
      }
      return new JSONObject(bytes.toString("UTF-8"));
    } finally {
      h.disconnect();
    }
  }

  JSONObject sentence(int i) throws Exception {
    String[] a = b.word(i);
    String text =
        "给"
            + b.language()
            + " 初学者写一句包含「"
            + a[3]
            + "」的简单例句（"
            + b.language()
            + "）及中文翻译，适合画成插图。只返回 JSON 对象，字段 jp 和 cn，分别不超过 16 个字。";
    JSONObject res =
        call(
            "chat",
            new JSONObject()
                .put("model", b.get("chatmodel", ""))
                .put(
                    "messages",
                    new JSONArray().put(new JSONObject().put("role", "user").put("content", text))),
            null);
    String data =
        res.getJSONArray("choices").getJSONObject(0).getJSONObject("message").getString("content");
    return new JSONObject(data.substring(data.indexOf('{'), data.lastIndexOf('}') + 1));
  }

  String draw(int i, String type, String role, String scene, File ref) throws Exception {
    String prompt =
        role
            + "\nScene: "
            + scene
            + "\n"
            + "Portrait illustration. Keep face and action in upper middle. No text, clocks,"
            + " letters or UI.";
    JSONObject item =
        call(
                type,
                new JSONObject()
                    .put("model", b.get(type + "model", ""))
                    .put("prompt", prompt)
                    .put("size", b.get("size", "1024x1536")),
                ref)
            .getJSONArray("data")
            .getJSONObject(0);
    File tmp = File.createTempFile("img", "tmp", b.c.getCacheDir());
    try {
      try (OutputStream out = new FileOutputStream(tmp)) {
        if (item.has("b64_json")) out.write(Base64.decode(item.getString("b64_json"), 0));
        else {
          HttpsURLConnection h = connect(item.getString("url"));
          try (InputStream in = h.getInputStream()) {
            copy(in, out, 18000000);
          } finally {
            h.disconnect();
          }
        }
      }
      return store(tmp);
    } finally {
      tmp.delete();
    }
  }

  String store(File tmp) throws IOException {
    Bitmap bmp = Book.decode(tmp);
    String name = "art-" + java.util.UUID.randomUUID() + ".jpg";
    try (FileOutputStream out = new FileOutputStream(b.file(name))) {
      if (!bmp.compress(Bitmap.CompressFormat.JPEG, 94, out)) throw new IOException("图片保存失败");
    } finally {
      bmp.recycle();
    }
    return name;
  }
}
