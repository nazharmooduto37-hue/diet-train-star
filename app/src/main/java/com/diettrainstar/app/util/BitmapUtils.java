package com.diettrainstar.app.util;

import android.graphics.Bitmap;
import android.graphics.BitmapFactory;
import android.graphics.Matrix;
import android.media.ExifInterface;
import android.util.Base64;

import java.io.ByteArrayOutputStream;
import java.io.File;

/** 图片压缩与缩略图工具。所有处理仅使用 Android 框架，离线可用。 */
public final class BitmapUtils {
    private BitmapUtils() {}

    public static Bitmap decodeScaled(String path, int reqSize) {
        if (path == null || path.isEmpty()) return null;
        File f = new File(path);
        if (!f.exists()) return null;
        try {
            BitmapFactory.Options bounds = new BitmapFactory.Options();
            bounds.inJustDecodeBounds = true;
            BitmapFactory.decodeFile(path, bounds);
            int w = bounds.outWidth, h = bounds.outHeight;
            if (w <= 0 || h <= 0) return null;
            int sample = 1;
            while (Math.max(w / sample, h / sample) > Math.max(reqSize * 2, 1)) sample *= 2;
            BitmapFactory.Options opts = new BitmapFactory.Options();
            opts.inSampleSize = sample;
            opts.inPreferredConfig = Bitmap.Config.ARGB_8888;
            Bitmap bmp = BitmapFactory.decodeFile(path, opts);
            if (bmp == null) return null;
            int maxSide = Math.max(bmp.getWidth(), bmp.getHeight());
            if (maxSide > reqSize) {
                float scale = reqSize / (float) maxSide;
                int nw = Math.max(1, Math.round(bmp.getWidth() * scale));
                int nh = Math.max(1, Math.round(bmp.getHeight() * scale));
                Bitmap scaled = Bitmap.createScaledBitmap(bmp, nw, nh, true);
                if (scaled != bmp) bmp.recycle();
                bmp = scaled;
            }
            bmp = applyExifOrientation(path, bmp);
            return bmp;
        } catch (Throwable t) {
            return null;
        }
    }

    /**
     * Camera2 输出的 JPEG 通过 EXIF Orientation 标记旋转（如竖拍 Orientation=6）。
     * BitmapFactory 不会自动应用该标记，这里显式旋转，保证缩略图与发送给视觉模型的图片方向正确。
     */
    private static Bitmap applyExifOrientation(String path, Bitmap src) {
        if (src == null) return null;
        int orientation = ExifInterface.ORIENTATION_NORMAL;
        try {
            ExifInterface exif = new ExifInterface(path);
            orientation = exif.getAttributeInt(ExifInterface.TAG_ORIENTATION, ExifInterface.ORIENTATION_NORMAL);
        } catch (Throwable ignored) { return src; }
        Matrix m = new Matrix();
        switch (orientation) {
            case ExifInterface.ORIENTATION_ROTATE_90:
                m.postRotate(90);
                break;
            case ExifInterface.ORIENTATION_ROTATE_180:
                m.postRotate(180);
                break;
            case ExifInterface.ORIENTATION_ROTATE_270:
                m.postRotate(270);
                break;
            case ExifInterface.ORIENTATION_FLIP_HORIZONTAL:
                m.postScale(-1f, 1f);
                break;
            case ExifInterface.ORIENTATION_FLIP_VERTICAL:
                m.postScale(1f, -1f);
                break;
            case ExifInterface.ORIENTATION_TRANSPOSE:
                m.postRotate(90);
                m.postScale(-1f, 1f);
                break;
            case ExifInterface.ORIENTATION_TRANSVERSE:
                m.postRotate(270);
                m.postScale(-1f, 1f);
                break;
            default:
                return src;
        }
        try {
            Bitmap out = Bitmap.createBitmap(src, 0, 0, src.getWidth(), src.getHeight(), m, true);
            if (out != src) src.recycle();
            return out;
        } catch (Throwable t) {
            return src;
        }
    }

    /** 压缩成适合发送给 DeepSeek 视觉接口的 JPEG Base64（最长边 1024px，约 100–250KB）。 */
    public static String toBase64Jpeg(String path) {
        Bitmap bmp = decodeScaled(path, 1024);
        if (bmp == null) return "";
        ByteArrayOutputStream bos = new ByteArrayOutputStream();
        try {
            bmp.compress(Bitmap.CompressFormat.JPEG, 84, bos);
        } finally {
            bmp.recycle();
        }
        return Base64.encodeToString(bos.toByteArray(), Base64.NO_WRAP);
    }
}
