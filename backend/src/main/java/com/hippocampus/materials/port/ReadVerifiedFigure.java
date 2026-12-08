package com.hippocampus.materials.port;

import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.util.HexFormat;
import java.util.Iterator;
import java.util.Locale;

import javax.imageio.ImageIO;
import javax.imageio.ImageReader;
import javax.imageio.stream.MemoryCacheImageInputStream;


/** Reads an already-authorized original figure with bounded size, dimensions and digest checks. */
public final class ReadVerifiedFigure {
    private static final int MAX_BYTES = 5_000_000;
    private static final int MAX_DIMENSION = 4096;

    private ReadVerifiedFigure() {}

    public record Binary(String mediaType, byte[] bytes) {}

    public static Binary read(BinaryObjectStore storage, BinaryObjectKey key, String hash) {
        BoundedImageOutput output = new BoundedImageOutput();
        try {
            storage.get(key, output);
        } catch (BinaryObjectStoreException failure) {
            throw unavailable();
        }
        byte[] bytes = output.toByteArray();
        if (!hash.equals(sha256(bytes))) {
            throw unavailable();
        }
        return new Binary(requireFormat(bytes), bytes);
    }

    private static String sha256(byte[] bytes) {
        try {
            return HexFormat.of().formatHex(MessageDigest.getInstance("SHA-256").digest(bytes));
        } catch (NoSuchAlgorithmException failure) {
            throw new IllegalStateException("SHA-256 is required by the Java platform", failure);
        }
    }

    private static String requireFormat(byte[] bytes) {
        try (MemoryCacheImageInputStream input =
                     new MemoryCacheImageInputStream(new ByteArrayInputStream(bytes))) {
            Iterator<ImageReader> readers = ImageIO.getImageReaders(input);
            if (!readers.hasNext()) {
                throw unavailable();
            }
            ImageReader reader = readers.next();
            try {
                String format = switch (reader.getFormatName().toLowerCase(Locale.ROOT)) {
                    case "png" -> "image/png";
                    case "jpeg" -> "image/jpeg";
                    default -> throw unavailable();
                };
                reader.setInput(input, true, true);
                int width = reader.getWidth(0);
                int height = reader.getHeight(0);
                if (width < 1 || height < 1 || width > MAX_DIMENSION || height > MAX_DIMENSION) {
                    throw unavailable();
                }
                return format;
            } finally {
                reader.dispose();
            }
        } catch (IOException failure) {
            throw unavailable();
        }
    }

    private static IllegalArgumentException unavailable() {
        return new IllegalArgumentException("Source image is unavailable or outside authorized limits");
    }

    private static final class BoundedImageOutput extends ByteArrayOutputStream {
        @Override
        public synchronized void write(int value) {
            requireCapacity(1);
            super.write(value);
        }

        @Override
        public synchronized void write(byte[] bytes, int offset, int length) {
            requireCapacity(length);
            super.write(bytes, offset, length);
        }

        private void requireCapacity(int additional) {
            if (additional > MAX_BYTES - count) {
                throw unavailable();
            }
        }
    }
}
