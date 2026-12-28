/* Copyright © 2026 Ilya-PS Labs. All rights reserved. */
package com.ilyapslabs.nexoweb.nexo;

import java.util.ArrayList;
import java.util.List;

/** JavaScript injected by the tools. Pure string building, so it can be tested off device. */
public final class PageScripts {
    private PageScripts() {}

    /** Returns [[type, url], ...] for everything the page loaded or references. */
    public static final String RESOURCES = "(function(){var out=[],seen={};"
            + "function add(t,u){if(!u||seen[u]||!/^https?:/.test(u))return;seen[u]=1;out.push([t,u]);}"
            + "function all(q,f){Array.prototype.forEach.call(document.querySelectorAll(q),f);}"
            + "all('img',function(e){add('image',e.currentSrc||e.src);});"
            + "all('video,video source',function(e){add('video',e.currentSrc||e.src);});"
            + "all('audio,audio source',function(e){add('audio',e.currentSrc||e.src);});"
            + "all('link[rel~=stylesheet]',function(e){add('css',e.href);});"
            + "all('script[src]',function(e){add('js',e.src);});"
            + "performance.getEntriesByType('resource').forEach(function(r){var u=r.name,p=u.split(/[?#]/)[0].toLowerCase();"
            + "if(/\\.(png|jpe?g|gif|webp|svg|avif|ico)$/.test(p))add('image',u);"
            + "else if(/\\.(mp4|webm|m3u8|mpd|mov|ts)$/.test(p))add('video',u);"
            + "else if(/\\.(mp3|m4a|ogg|wav|aac|flac)$/.test(p))add('audio',u);"
            + "else if(/\\.css$/.test(p))add('css',u);else if(/\\.m?js$/.test(p))add('js',u);});"
            + "return out;})();";

    /** Splits text for speech engines, preferring sentence ends, then spaces. */
    public static List<String> chunks(String text, int max) {
        List<String> parts = new ArrayList<>();
        int start = 0;
        while (start < text.length()) {
            int end = Math.min(text.length(), start + max);
            if (end < text.length()) {
                int cut = -1;
                for (int i = end - 1; i > start && cut < 0; i--) {
                    if (".!?؟۔\n".indexOf(text.charAt(i)) >= 0) cut = i + 1;
                }
                if (cut < 0) cut = text.lastIndexOf(' ', end - 1) + 1;
                if (cut > start) end = cut;
            }
            String part = text.substring(start, end).trim();
            if (!part.isEmpty()) parts.add(part);
            start = end;
        }
        return parts;
    }
}
