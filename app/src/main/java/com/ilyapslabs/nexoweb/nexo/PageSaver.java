/* Copyright © 2026 Ilya-PS Labs. All rights reserved. */
package com.ilyapslabs.nexoweb.nexo;

import android.app.Activity;
import android.content.ContentResolver;
import android.content.ContentValues;
import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.graphics.Rect;
import android.net.Uri;
import android.os.Build;
import android.os.Environment;
import android.os.Handler;
import android.os.Looper;
import android.provider.MediaStore;
import android.view.PixelCopy;
import android.view.Window;
import android.webkit.WebView;
import android.widget.Toast;

import com.ilyapslabs.nexoweb.R;

import java.io.File;
import java.io.FileOutputStream;
import java.io.IOException;
import java.io.OutputStream;
import java.util.Arrays;

/** Offline copies (MHT) and hardware-safe screenshots (PixelCopy + fallback). */
public final class PageSaver {
    private static final int MAX_HEIGHT = 8000;

    private PageSaver() {}

    public static File folder(Activity activity) {
        File folder = new File(activity.getFilesDir(), "saved_pages");
        if (!folder.isDirectory() && !folder.mkdirs()) return activity.getFilesDir();
        return folder;
    }

    /** Newest first. */
    public static File[] saved(Activity activity) {
        File[] files = folder(activity).listFiles((dir, name) -> name.endsWith(".mht"));
        if (files == null) return new File[0];
        Arrays.sort(files, (a, b) -> Long.compare(b.lastModified(), a.lastModified()));
        return files;
    }

    static String fileName(String title, long time) {
        String clean = title == null ? "" : title.replaceAll("[^\\p{L}\\p{N} _-]", " ").replaceAll("\\s+", " ").trim();
        if (clean.length() > 60) clean = clean.substring(0, 60).trim();
        return (clean.isEmpty() ? "page" : clean) + " " + time;
    }

    public static void archive(Activity activity, WebView view, String title) {
        File file = new File(folder(activity), fileName(title, System.currentTimeMillis()) + ".mht");
        view.saveWebArchive(file.getAbsolutePath(), false,
                path -> toast(activity, path != null ? R.string.nx_saved : R.string.nx_failed));
    }

    /**
     * Hardware-safe screenshot:
     * Uses PixelCopy on API 26+ so WebGL/Video/YouTube hardware layers render crisply
     * instead of failing or returning black/blank frames, with a safe Canvas fallback.
     */
    public static void screenshot(Activity activity, WebView view, String title) {
        int width = view.getWidth();
        int height = view.getHeight();
        if (width <= 0 || height <= 0) {
            toast(activity, R.string.nx_failed);
            return;
        }
        String name = fileName(title, System.currentTimeMillis()) + ".png";
        Window window = activity.getWindow();
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O && window != null) {
            try {
                int[] loc = new int[2];
                view.getLocationInWindow(loc);
                Rect rect = new Rect(loc[0], loc[1], loc[0] + width, loc[1] + height);
                Bitmap bitmap = Bitmap.createBitmap(width, height, Bitmap.Config.ARGB_8888);
                PixelCopy.request(window, rect, bitmap, copyResult -> {
                    if (copyResult == PixelCopy.SUCCESS) {
                        saveBitmapAsync(activity, bitmap, name);
                    } else {
                        bitmap.recycle();
                        fallbackCanvasScreenshot(activity, view, width, height, name);
                    }
                }, new Handler(Looper.getMainLooper()));
                return;
            } catch (Throwable ignored) {
                // Fall through to safe canvas capture
            }
        }
        fallbackCanvasScreenshot(activity, view, width, height, name);
    }

    private static void fallbackCanvasScreenshot(Activity activity, WebView view, int width, int viewHeight, String name) {
        try {
            int safeH = Math.min(viewHeight, MAX_HEIGHT);
            Bitmap bitmap = Bitmap.createBitmap(width, safeH, Bitmap.Config.RGB_565);
            Canvas canvas = new Canvas(bitmap);
            view.draw(canvas);
            saveBitmapAsync(activity, bitmap, name);
        } catch (OutOfMemoryError | RuntimeException e) {
            toast(activity, R.string.nx_failed);
        }
    }

    private static void saveBitmapAsync(Activity activity, Bitmap bitmap, String name) {
        final java.lang.ref.WeakReference<Activity> ref = new java.lang.ref.WeakReference<>(activity);
        final android.content.Context app = activity.getApplicationContext();
        new Thread(() -> {
            Activity a = ref.get();
            boolean ok = a != null && write(a, bitmap, name);
            bitmap.recycle();
            Activity ui = ref.get();
            if (ui != null && !ui.isFinishing() && !ui.isDestroyed()) {
                ui.runOnUiThread(() -> Toast.makeText(app, ok ? R.string.nx_saved_downloads : R.string.nx_failed, Toast.LENGTH_LONG).show());
            }
        }).start();
    }

    private static boolean write(Activity activity, Bitmap bitmap, String name) {
        try {
            if (Build.VERSION.SDK_INT >= 29) {
                ContentResolver resolver = activity.getContentResolver();
                ContentValues values = new ContentValues();
                values.put(MediaStore.MediaColumns.DISPLAY_NAME, name);
                values.put(MediaStore.MediaColumns.MIME_TYPE, "image/png");
                values.put(MediaStore.MediaColumns.RELATIVE_PATH, Environment.DIRECTORY_PICTURES + "/NexoWeb");
                Uri uri = resolver.insert(MediaStore.Images.Media.EXTERNAL_CONTENT_URI, values);
                if (uri == null) return false;
                try (OutputStream out = resolver.openOutputStream(uri)) {
                    if (out == null || !bitmap.compress(Bitmap.CompressFormat.PNG, 95, out)) {
                        resolver.delete(uri, null, null);
                        return false;
                    }
                    return true;
                } catch (IOException | RuntimeException e) {
                    resolver.delete(uri, null, null);
                    return false;
                }
            }
            File folder = activity.getExternalFilesDir(Environment.DIRECTORY_PICTURES);
            if (folder == null) return false;
            try (OutputStream out = new FileOutputStream(new File(folder, name))) {
                return bitmap.compress(Bitmap.CompressFormat.PNG, 95, out);
            }
        } catch (IOException | RuntimeException e) {
            return false;
        }
    }

    private static void toast(Activity activity, int message) {
        activity.runOnUiThread(() -> Toast.makeText(activity.getApplicationContext(), message, Toast.LENGTH_LONG).show());
    }
}
