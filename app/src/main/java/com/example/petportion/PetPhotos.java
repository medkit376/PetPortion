package com.example.petportion;

import android.content.ContentResolver;
import android.graphics.Bitmap;
import android.graphics.BitmapFactory;
import android.graphics.Matrix;
import android.media.ExifInterface;
import android.net.Uri;

import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.InputStream;

final class PetPhotos {
    private static final int SIZE = 320;

    private PetPhotos() {}

    static byte[] read(ContentResolver resolver, Uri source) throws IOException {
        BitmapFactory.Options options = new BitmapFactory.Options();
        options.inJustDecodeBounds = true;
        try (InputStream stream = resolver.openInputStream(source)) {
            BitmapFactory.decodeStream(stream, null, options);
        }
        if (options.outWidth < 1 || options.outHeight < 1) {
            throw new IOException("Image has no dimensions");
        }

        int orientation;
        try (InputStream stream = resolver.openInputStream(source)) {
            if (stream == null) {
                throw new IOException("Unable to open image");
            }
            orientation = new ExifInterface(stream).getAttributeInt(
                    ExifInterface.TAG_ORIENTATION, ExifInterface.ORIENTATION_NORMAL);
        } catch (IOException ignored) {
            orientation = ExifInterface.ORIENTATION_NORMAL;
        }

        options.inJustDecodeBounds = false;
        int dimension = Math.max(options.outWidth, options.outHeight);
        options.inSampleSize = 1;
        while (dimension / options.inSampleSize > SIZE * 2) {
            options.inSampleSize *= 2;
        }
        try (InputStream stream = resolver.openInputStream(source)) {
            Bitmap bitmap = BitmapFactory.decodeStream(stream, null, options);
            if (bitmap == null) {
                throw new IOException("Unable to decode image");
            }
            return thumbnail(bitmap, orientation);
        }
    }

    private static byte[] thumbnail(Bitmap bitmap, int orientation) {
        float scale = Math.min(1f, (float) SIZE / Math.max(bitmap.getWidth(), bitmap.getHeight()));
        Matrix matrix = new Matrix();
        if (orientation == ExifInterface.ORIENTATION_FLIP_HORIZONTAL
                || orientation == ExifInterface.ORIENTATION_TRANSPOSE
                || orientation == ExifInterface.ORIENTATION_TRANSVERSE) {
            matrix.postScale(-1f, 1f);
        }
        if (orientation == ExifInterface.ORIENTATION_ROTATE_180
                || orientation == ExifInterface.ORIENTATION_FLIP_VERTICAL) {
            if (orientation == ExifInterface.ORIENTATION_FLIP_VERTICAL) {
                matrix.postScale(1f, -1f);
            } else {
                matrix.postRotate(180f);
            }
        }
        if (orientation == ExifInterface.ORIENTATION_ROTATE_90
                || orientation == ExifInterface.ORIENTATION_TRANSPOSE) {
            matrix.postRotate(90f);
        }
        if (orientation == ExifInterface.ORIENTATION_ROTATE_270
                || orientation == ExifInterface.ORIENTATION_TRANSVERSE) {
            matrix.postRotate(270f);
        }
        matrix.postScale(scale, scale);
        Bitmap scaled = Bitmap.createBitmap(bitmap, 0, 0, bitmap.getWidth(), bitmap.getHeight(),
                matrix, true);
        ByteArrayOutputStream result = new ByteArrayOutputStream();
        scaled.compress(Bitmap.CompressFormat.JPEG, 85, result);
        if (scaled != bitmap) {
            scaled.recycle();
        }
        bitmap.recycle();
        return result.toByteArray();
    }
}
