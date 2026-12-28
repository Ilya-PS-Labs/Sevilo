/* Copyright © 2026 Ilya-PS Labs. All rights reserved. */
package com.ilyapslabs.nexoweb.nexo;

import android.content.Context;
import android.speech.tts.TextToSpeech;
import android.widget.Toast;

import com.ilyapslabs.nexoweb.R;

import java.util.Locale;

/** Reads page text aloud. */
public final class Speaker {
    private volatile TextToSpeech engine;
    private final android.os.Handler mainHandler = new android.os.Handler(android.os.Looper.getMainLooper());

    public boolean isSpeaking() {
        TextToSpeech tts = engine;
        return tts != null && tts.isSpeaking();
    }

    public void speak(Context context, String text) {
        if (text == null || text.trim().isEmpty()) return;
        stop();
        final Context app = context.getApplicationContext();
        final TextToSpeech[] holder = new TextToSpeech[1];
        holder[0] = new TextToSpeech(app, status -> {
            TextToSpeech tts = holder[0];
            if (tts == null || engine != tts) return;
            if (status != TextToSpeech.SUCCESS) {
                mainHandler.post(() -> Toast.makeText(app, R.string.nx_tts_unavailable, Toast.LENGTH_LONG).show());
                return;
            }
            // Pick the voice by the script of the text, not only by the phone language.
            boolean arabic = text.codePoints().limit(400).anyMatch(c -> c >= 0x0600 && c <= 0x06FF);
            int result = tts.setLanguage(arabic ? Locale.forLanguageTag("ar") : Locale.getDefault());
            if (result == TextToSpeech.LANG_MISSING_DATA || result == TextToSpeech.LANG_NOT_SUPPORTED) {
                mainHandler.post(() -> Toast.makeText(app, R.string.nx_tts_unavailable, Toast.LENGTH_LONG).show());
                return;
            }
            int index = 0;
            for (String part : PageScripts.chunks(text, TextToSpeech.getMaxSpeechInputLength() - 1)) {
                tts.speak(part, TextToSpeech.QUEUE_ADD, null, "nexo" + index++);
            }
        });
        engine = holder[0];
    }

    public synchronized void stop() {
        TextToSpeech tts = engine;
        engine = null;
        if (tts != null) {
            tts.stop();
            tts.shutdown();
        }
    }
}
