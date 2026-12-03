package dev.timemark.tools;

import android.app.Activity;
import android.app.Instrumentation;
import android.content.ContentResolver;
import android.content.ContentValues;
import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.Paint;
import android.net.Uri;
import android.os.Bundle;
import android.provider.MediaStore;

import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.security.MessageDigest;
import java.util.Arrays;

public final class PhotoPipelineTest extends Instrumentation {
    private static final Uri IMAGES = MediaStore.Images.Media.EXTERNAL_CONTENT_URI;

    @Override
    public void onCreate(Bundle arguments) {
        super.onCreate(arguments);
        start();
    }

    @Override
    public void onStart() {
        Bundle result = new Bundle();
        try {
            checkPhotoPipeline();
            result.putString("stream", "\nPHOTO_PIPELINE_OK\n");
            finish(Activity.RESULT_OK, result);
        } catch (Exception | AssertionError failure) {
            result.putString("stream", "\n" + android.util.Log.getStackTraceString(failure));
            finish(Activity.RESULT_CANCELED, result);
        }
    }

    private void checkPhotoPipeline() throws Exception {
        ContentResolver resolver = getTargetContext().getContentResolver();
        Uri source = insertFixture(resolver);
        Uri export = null;
        try {
            byte[] original = digest(resolver, source);
            Photos.Decoded decoded = Photos.decode(resolver, source, Photos.PREVIEW_EDGE);
            require(decoded.bitmap().getWidth() == 400 && decoded.bitmap().getHeight() == 300,
                    "4:3 fixture dimensions");
            require(decoded.automaticTurns() == 1, "a landscape 4:3 image should turn clockwise");
            decoded.bitmap().recycle();

            export = Photos.saveCopy(resolver, source, decoded.automaticTurns());
            verifyPublished(resolver, export);
            Bitmap copy = Photos.decode(resolver, export, Photos.PREVIEW_EDGE).bitmap();
            try {
                require(copy.getWidth() == 300 && copy.getHeight() == 400, "portrait export");
                int topRight = copy.getPixel(260, 40);
                require(Color.red(topRight) > 210 && Color.green(topRight) < 45
                        && Color.blue(topRight) < 45, "red top-left marker rotates into top-right");
                require(Arrays.equals(original, digest(resolver, source)), "source bytes preserved");
            } finally {
                copy.recycle();
            }
        } finally {
            if (export != null) {
                resolver.delete(export, null, null);
            }
            resolver.delete(source, null, null);
        }
    }

    private static Uri insertFixture(ContentResolver resolver) throws IOException {
        ContentValues values = new ContentValues();
        values.put(MediaStore.Images.Media.DISPLAY_NAME, "PhotoPrepTest.jpg");
        values.put(MediaStore.Images.Media.MIME_TYPE, "image/jpeg");
        values.put(MediaStore.Images.Media.RELATIVE_PATH, "Pictures/PhotoPrepTests");
        Uri uri = resolver.insert(IMAGES, values);
        require(uri != null, "created fixture");
        Bitmap image = Bitmap.createBitmap(400, 300, Bitmap.Config.ARGB_8888);
        image.eraseColor(Color.BLUE);
        Paint paint = new Paint();
        paint.setColor(Color.RED);
        new Canvas(image).drawRect(0, 0, 160, 110, paint);
        try (OutputStream out = resolver.openOutputStream(uri)) {
            require(out != null && image.compress(Bitmap.CompressFormat.JPEG, 96, out),
                    "wrote fixture");
        } finally {
            image.recycle();
        }
        return uri;
    }

    private static void verifyPublished(ContentResolver resolver, Uri uri) {
        String[] columns = {MediaStore.Images.Media.RELATIVE_PATH, MediaStore.Images.Media.IS_PENDING};
        try (android.database.Cursor rows = resolver.query(uri, columns, null, null, null)) {
            require(rows != null && rows.moveToFirst(), "located export");
            require("Pictures/AnhDaChuanBi/".equals(rows.getString(0)), "exported to correct album");
            require(rows.getInt(1) == 0, "export visible in MediaStore");
        }
    }

    private static byte[] digest(ContentResolver resolver, Uri uri) throws Exception {
        MessageDigest hash = MessageDigest.getInstance("SHA-256");
        byte[] buffer = new byte[8192];
        try (InputStream in = resolver.openInputStream(uri)) {
            require(in != null, "opened source");
            int count;
            while ((count = in.read(buffer)) != -1) {
                hash.update(buffer, 0, count);
            }
        }
        return hash.digest();
    }

    private static void require(boolean condition, String description) {
        if (!condition) throw new AssertionError(description);
    }
}
