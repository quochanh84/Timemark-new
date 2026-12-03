package dev.timemark.tools;

import android.content.ContentResolver;
import android.content.ContentValues;
import android.graphics.Bitmap;
import android.graphics.ImageDecoder;
import android.graphics.Matrix;
import android.net.Uri;
import android.provider.MediaStore;

import java.io.IOException;
import java.io.OutputStream;
import java.text.SimpleDateFormat;
import java.util.Date;
import java.util.Locale;

final class Photos {
    static final int PREVIEW_EDGE = 960;
    static final int EXPORT_EDGE = 3072;

    record Decoded(Bitmap bitmap, int automaticTurns) {}

    private Photos() {}

    static Decoded decode(ContentResolver resolver, Uri input, int maxEdge) throws IOException {
        int[] turns = new int[1];
        Bitmap bitmap = ImageDecoder.decodeBitmap(
                ImageDecoder.createSource(resolver, input), (decoder, info, source) -> {
                    int width = info.getSize().getWidth();
                    int height = info.getSize().getHeight();
                    turns[0] = PhotoGeometry.automaticQuarterTurns(width, height);
                    int[] size = PhotoGeometry.fitWithin(width, height, maxEdge);
                    decoder.setAllocator(ImageDecoder.ALLOCATOR_SOFTWARE);
                    decoder.setTargetSize(size[0], size[1]);
                });
        return new Decoded(bitmap, turns[0]);
    }

    static Bitmap rotate(Bitmap source, int turns) {
        if (turns == 0) {
            return source;
        }
        Matrix rotation = new Matrix();
        rotation.setRotate(90f * turns);
        return Bitmap.createBitmap(source, 0, 0, source.getWidth(), source.getHeight(),
                rotation, true);
    }

    static Uri saveCopy(ContentResolver resolver, Uri input, int turns) throws IOException {
        Bitmap decoded = decode(resolver, input, EXPORT_EDGE).bitmap();
        try {
            Bitmap output = rotate(decoded, turns);
            try {
                return writeJpeg(resolver, output);
            } finally {
                if (output != decoded) {
                    output.recycle();
                }
            }
        } finally {
            decoded.recycle();
        }
    }

    private static Uri writeJpeg(ContentResolver resolver, Bitmap bitmap) throws IOException {
        String date = new SimpleDateFormat("yyyyMMdd-HHmmss-SSS", Locale.ROOT).format(new Date());
        ContentValues values = new ContentValues();
        values.put(MediaStore.Images.Media.DISPLAY_NAME, "Anh-da-chuan-bi-" + date + ".jpg");
        values.put(MediaStore.Images.Media.MIME_TYPE, "image/jpeg");
        values.put(MediaStore.Images.Media.RELATIVE_PATH, "Pictures/AnhDaChuanBi");
        values.put(MediaStore.Images.Media.IS_PENDING, 1);
        Uri destination = resolver.insert(MediaStore.Images.Media.EXTERNAL_CONTENT_URI, values);
        if (destination == null) {
            throw new IOException("MediaStore did not create a destination");
        }

        try {
            try (OutputStream stream = resolver.openOutputStream(destination)) {
                if (stream == null || !bitmap.compress(Bitmap.CompressFormat.JPEG, 94, stream)) {
                    throw new IOException("JPEG encoding failed");
                }
            }
            values.clear();
            values.put(MediaStore.Images.Media.IS_PENDING, 0);
            if (resolver.update(destination, values, null, null) != 1) {
                throw new IOException("MediaStore did not publish the copy");
            }
            return destination;
        } catch (IOException | RuntimeException error) {
            try {
                resolver.delete(destination, null, null);
            } catch (RuntimeException cleanupError) {
                error.addSuppressed(cleanupError);
            }
            throw error;
        }
    }
}
