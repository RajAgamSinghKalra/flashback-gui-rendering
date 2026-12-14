package com.moulberry.flashback.visuals;

import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.util.zip.DeflaterOutputStream;
import java.util.zip.InflaterInputStream;

/** Compressed byte payloads in the existing exact 24-bit visual sample representation. */
public final class EnvironmentBytes {
    private static final int MAX_COMPRESSED_SIZE = (16384 - 1) * 3;

    private EnvironmentBytes() {}

    public static float[] encode(byte[] raw) throws IOException {
        return encode(raw, MAX_COMPRESSED_SIZE);
    }

    static float[] encode(byte[] raw, int maxCompressedSize) throws IOException {
        var bytes = new ByteArrayOutputStream();
        try (var compressed = new DeflaterOutputStream(bytes)) {
            compressed.write(raw);
        }
        byte[] content = bytes.toByteArray();
        if (content.length > maxCompressedSize) return null;
        float[] encoded = new float[1 + (content.length + 2) / 3];
        encoded[0] = content.length;
        for (int i = 0; i < content.length;) {
            int word = content[i++] & 255;
            int target = (i - 1) / 3 + 1;
            if (i < content.length) word |= (content[i++] & 255) << 8;
            if (i < content.length) word |= (content[i++] & 255) << 16;
            encoded[target] = word;
        }
        return encoded;
    }

    public static byte[] decode(float[] encoded, int maxSize) throws IOException {
        return decode(encoded, maxSize, MAX_COMPRESSED_SIZE);
    }

    static byte[] decode(float[] encoded, int maxSize, int maxCompressedSize) throws IOException {
        if (encoded.length == 0) throw new IOException("Missing environment payload");
        int length = (int)encoded[0];
        if (length != encoded[0] || length <= 0 || length > maxCompressedSize || encoded.length != 1 + (length + 2) / 3) {
            throw new IOException("Invalid environment payload length");
        }
        byte[] content = new byte[length];
        for (int i = 0; i < length; i++) {
            float source = encoded[i / 3 + 1];
            int word = (int)source;
            if (word != source || word < 0 || word > 0xFFFFFF) throw new IOException("Invalid environment payload word");
            content[i] = (byte)(word >>> ((i % 3) * 8));
        }
        try (var expanded = new InflaterInputStream(new ByteArrayInputStream(content))) {
            byte[] data = expanded.readNBytes(maxSize + 1);
            if (data.length > maxSize) throw new IOException("Environment payload exceeds its decoding limit");
            return data;
        }
    }
}
