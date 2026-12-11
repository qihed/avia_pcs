package ru.mirea.avia.android.util;

import android.content.ContentResolver;
import android.database.Cursor;
import android.net.Uri;
import android.provider.OpenableColumns;

import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.nio.charset.StandardCharsets;

/** Работа с документами через ContentResolver (SAF) без прямого доступа к ФС. */
public final class FileUtil {
    private static final int MAX_CSV_BYTES = 5 * 1024 * 1024;

    private FileUtil() {}

    public static byte[] readBytes(ContentResolver resolver, Uri uri) throws IOException {
        try (InputStream in = resolver.openInputStream(uri)) {
            if (in == null) throw new IOException("Не удалось открыть выбранный файл");
            ByteArrayOutputStream out = new ByteArrayOutputStream();
            byte[] buf = new byte[8192];
            int total = 0;
            int read;
            while ((read = in.read(buf)) != -1) {
                total += read;
                if (total > MAX_CSV_BYTES) throw new IOException("Файл превышает 5 МБ");
                out.write(buf, 0, read);
            }
            return out.toByteArray();
        }
    }

    public static void writeText(ContentResolver resolver, Uri uri, String text) throws IOException {
        try (OutputStream out = resolver.openOutputStream(uri, "wt")) {
            if (out == null) throw new IOException("Не удалось открыть файл для записи");
            out.write((text == null ? "" : text).getBytes(StandardCharsets.UTF_8));
            out.flush();
        }
    }

    public static String displayName(ContentResolver resolver, Uri uri, String fallback) {
        try (Cursor c = resolver.query(uri, new String[]{OpenableColumns.DISPLAY_NAME}, null, null, null)) {
            if (c != null && c.moveToFirst()) {
                int idx = c.getColumnIndex(OpenableColumns.DISPLAY_NAME);
                if (idx >= 0) {
                    String name = c.getString(idx);
                    if (name != null && !name.isBlank()) return name;
                }
            }
        } catch (Exception ignored) {
        }
        return fallback;
    }
}
