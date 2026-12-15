package com.example.remotebot;

import org.json.JSONArray;
import org.json.JSONObject;

import java.io.*;
import java.net.HttpURLConnection;
import java.net.URL;
import java.net.URLEncoder;
import java.nio.charset.StandardCharsets;

public class TelegramApi {

    private final String token;
    private static final String BASE = "https://api.telegram.org/bot";

    public TelegramApi(String token) { this.token = token; }

    public JSONArray getUpdates(long offset, int timeoutSec) throws Exception {
        String url = BASE + token + "/getUpdates?timeout=" + timeoutSec
                + (offset > 0 ? "&offset=" + offset : "");
        String body = httpGet(url);
        JSONObject obj = new JSONObject(body);
        if (!obj.optBoolean("ok", false)) throw new IOException("Telegram error: " + body);
        return obj.optJSONArray("result");
    }

    public void sendMessage(long chatId, String text) {
        try {
            if (text == null) return;
            if (text.length() > 4000) text = text.substring(0, 4000) + "\n...[truncated]";
            String url = BASE + token + "/sendMessage?chat_id=" + chatId
                    + "&text=" + URLEncoder.encode(text, "UTF-8");
            httpGet(url);
        } catch (Exception ignored) {}
    }

    public void sendMessageWithKeyboard(long chatId, String text, String replyMarkupJson) {
        try {
            if (text == null) text = ".";
            if (text.length() > 4000) text = text.substring(0, 4000) + "\n...[truncated]";
            JSONObject payload = new JSONObject();
            payload.put("chat_id", chatId);
            payload.put("text", text);
            payload.put("reply_markup", new JSONObject(replyMarkupJson));
            httpPostJson(BASE + token + "/sendMessage", payload.toString());
        } catch (Exception ignored) {}
    }

    public void sendDocument(long chatId, File file, String caption) {
        try { multipartUpload(BASE + token + "/sendDocument", chatId, "document", file, caption); }
        catch (Exception ignored) {}
    }

    public void sendPhoto(long chatId, File file, String caption) {
        try {
            multipartUpload(BASE + token + "/sendPhoto", chatId, "photo", file, caption);
        } catch (Exception e) {
            sendMessage(chatId, "photo send err: " + e.getMessage());
        }
    }

    public void sendVideo(long chatId, File file, String caption) {
        try { multipartUpload(BASE + token + "/sendVideo", chatId, "video", file, caption); }
        catch (Exception ignored) {}
    }

    public void sendAudio(long chatId, File file, String caption) {
        try { multipartUpload(BASE + token + "/sendAudio", chatId, "audio", file, caption); }
        catch (Exception ignored) {}
    }

    public File downloadFile(String fileId, File destDir) throws Exception {
        String infoUrl = BASE + token + "/getFile?file_id=" + URLEncoder.encode(fileId, "UTF-8");
        JSONObject info = new JSONObject(httpGet(infoUrl));
        String filePath = info.getJSONObject("result").getString("file_path");
        String downloadUrl = "https://api.telegram.org/file/bot" + token + "/" + filePath;

        HttpURLConnection conn = (HttpURLConnection) new URL(downloadUrl).openConnection();
        conn.setConnectTimeout(15000);
        conn.setReadTimeout(120000);
        File out = new File(destDir, new File(filePath).getName());
        try (InputStream in = conn.getInputStream();
             FileOutputStream fos = new FileOutputStream(out)) {
            byte[] buf = new byte[8192];
            int n;
            while ((n = in.read(buf)) > 0) fos.write(buf, 0, n);
        } finally { conn.disconnect(); }
        return out;
    }

    private String httpGet(String urlStr) throws Exception {
        HttpURLConnection conn = (HttpURLConnection) new URL(urlStr).openConnection();
        conn.setConnectTimeout(15000);
        conn.setReadTimeout(35000);
        conn.setRequestMethod("GET");
        int code = conn.getResponseCode();
        InputStream stream = (code >= 200 && code < 300) ? conn.getInputStream() : conn.getErrorStream();
        StringBuilder sb = new StringBuilder();
        if (stream != null) {
            try (BufferedReader br = new BufferedReader(
                    new InputStreamReader(stream, StandardCharsets.UTF_8))) {
                String line;
                while ((line = br.readLine()) != null) sb.append(line);
            }
        }
        conn.disconnect();
        return sb.toString();
    }

    private String httpPostJson(String urlStr, String jsonBody) throws Exception {
        HttpURLConnection conn = (HttpURLConnection) new URL(urlStr).openConnection();
        conn.setDoOutput(true);
        conn.setRequestMethod("POST");
        conn.setRequestProperty("Content-Type", "application/json; charset=utf-8");
        conn.setConnectTimeout(15000);
        conn.setReadTimeout(35000);
        try (OutputStream os = conn.getOutputStream()) {
            os.write(jsonBody.getBytes(StandardCharsets.UTF_8));
        }
        int code = conn.getResponseCode();
        InputStream stream = (code >= 200 && code < 300) ? conn.getInputStream() : conn.getErrorStream();
        StringBuilder sb = new StringBuilder();
        if (stream != null) {
            try (BufferedReader br = new BufferedReader(
                    new InputStreamReader(stream, StandardCharsets.UTF_8))) {
                String line;
                while ((line = br.readLine()) != null) sb.append(line);
            }
        }
        conn.disconnect();
        return sb.toString();
    }

    private void multipartUpload(String urlStr, long chatId, String field,
                                 File file, String caption) throws Exception {
        String boundary = "----BotBoundary" + System.currentTimeMillis();
        HttpURLConnection conn = (HttpURLConnection) new URL(urlStr).openConnection();
        conn.setDoOutput(true);
        conn.setRequestMethod("POST");
        conn.setRequestProperty("Content-Type", "multipart/form-data; boundary=" + boundary);
        conn.setConnectTimeout(15000);
        conn.setReadTimeout(300000);

        try (OutputStream out = conn.getOutputStream()) {
            writeField(out, boundary, "chat_id", String.valueOf(chatId));
            if (caption != null && !caption.isEmpty())
                writeField(out, boundary, "caption", caption);

            out.write(("--" + boundary + "\r\n").getBytes());
            out.write(("Content-Disposition: form-data; name=\"" + field
                    + "\"; filename=\"" + file.getName() + "\"\r\n").getBytes());
            out.write("Content-Type: application/octet-stream\r\n\r\n".getBytes());
            try (FileInputStream fis = new FileInputStream(file)) {
                byte[] buf = new byte[8192];
                int n;
                while ((n = fis.read(buf)) > 0) out.write(buf, 0, n);
            }
            out.write("\r\n".getBytes());
            out.write(("--" + boundary + "--\r\n").getBytes());
            out.flush();
        }
        conn.getResponseCode();
        conn.disconnect();
    }

    private void writeField(OutputStream out, String boundary, String name, String value)
            throws IOException {
        out.write(("--" + boundary + "\r\n").getBytes());
        out.write(("Content-Disposition: form-data; name=\"" + name + "\"\r\n\r\n").getBytes());
        out.write(value.getBytes(StandardCharsets.UTF_8));
        out.write("\r\n".getBytes());
    }
}
