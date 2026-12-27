package com.example.clandestinely.data.local;

import android.content.Context;

import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.InputStream;

/** Reads a text file packed inside the app (app/src/main/assets or data/). */
public final class AssetText {

    private AssetText() {}

    public static String read(Context context, String fileName) throws IOException {
        try (InputStream in = context.getAssets().open(fileName)) {
            ByteArrayOutputStream out = new ByteArrayOutputStream();
            byte[] buffer = new byte[8192];
            int n;
            while ((n = in.read(buffer)) != -1) out.write(buffer, 0, n);
            return out.toString("UTF-8");
        }
    }
}
