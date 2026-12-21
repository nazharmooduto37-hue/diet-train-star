package com.diettrainstar.app.camera;

import android.Manifest;
import android.content.Context;
import android.content.pm.PackageManager;
import android.graphics.ImageFormat;
import android.graphics.SurfaceTexture;
import android.hardware.camera2.CameraAccessException;
import android.hardware.camera2.CameraCaptureSession;
import android.hardware.camera2.CameraCharacteristics;
import android.hardware.camera2.CameraDevice;
import android.hardware.camera2.CameraManager;
import android.hardware.camera2.CaptureRequest;
import android.hardware.camera2.CaptureResult;
import android.hardware.camera2.TotalCaptureResult;
import android.hardware.camera2.params.StreamConfigurationMap;
import android.media.Image;
import android.media.ImageReader;
import android.os.Handler;
import android.os.HandlerThread;
import android.os.Looper;
import android.util.Size;
import android.view.Surface;
import android.view.TextureView;
import android.view.WindowManager;

import java.io.File;
import java.io.FileOutputStream;
import java.nio.ByteBuffer;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.Comparator;
import java.util.List;

/**
 * Camera2 实时取景 + 单张 JPEG 拍照。
 * 进入饮食页立即启动后置摄像头；照片按传感器方向设置 JPEG_ORIENTATION，直接保存为文件。
 */
public final class CameraController {
    public interface Callback {
        void onCameraReady();
        void onCameraError(String message);
        void onPhotoSaved(String path);
        void onCaptureError(String message);
    }

    private final Context context;
    private final TextureView textureView;
    private final Callback callback;
    private final Handler mainHandler = new Handler(Looper.getMainLooper());

    private HandlerThread cameraThread;
    private Handler cameraHandler;
    private CameraManager cameraManager;
    private CameraDevice cameraDevice;
    private CameraCaptureSession captureSession;
    private ImageReader imageReader;
    private CaptureRequest.Builder previewBuilder;
    private String cameraId;
    private Size previewSize;
    private Size jpegSize;
    private int sensorOrientation = 90;
    private boolean backFacing = true;

    private boolean started = false;
    private boolean opening = false;
    private boolean sessionReady = false;
    private boolean capturing = false;
    private boolean surfaceAvailable = false;
    private int generation = 0;

    private final TextureView.SurfaceTextureListener surfaceListener = new TextureView.SurfaceTextureListener() {
        @Override public void onSurfaceTextureAvailable(SurfaceTexture surface, int width, int height) {
            surfaceAvailable = true;
            if (started && !opening && cameraDevice == null) openCamera();
        }

        @Override public void onSurfaceTextureSizeChanged(SurfaceTexture surface, int width, int height) { }

        @Override public boolean onSurfaceTextureDestroyed(SurfaceTexture surface) {
            surfaceAvailable = false;
            return true;
        }

        @Override public void onSurfaceTextureUpdated(SurfaceTexture surface) { }
    };

    public CameraController(Context context, TextureView textureView, Callback callback) {
        this.context = context.getApplicationContext();
        this.textureView = textureView;
        this.callback = callback;
        this.cameraManager = (CameraManager) this.context.getSystemService(Context.CAMERA_SERVICE);
        this.textureView.setSurfaceTextureListener(surfaceListener);
    }

    public boolean isCapturing() { return capturing; }
    public boolean isReady() { return started && sessionReady && cameraDevice != null; }

    /** 竖屏预览的宽高比（短边/长边）：16:9 预览约 0.5625，4:3 预览为 0.75；未知时返回 0。 */
    public float previewAspectPortrait() {
        if (previewSize == null) return 0f;
        int w = previewSize.getWidth(), h = previewSize.getHeight();
        int longSide = Math.max(w, h), shortSide = Math.min(w, h);
        if (longSide <= 0) return 0f;
        return shortSide / (float) longSide;
    }

    /** 在已获得相机权限且页面可见时调用。 */
    public void start() {
        if (started) return;
        if (context.checkSelfPermission(Manifest.permission.CAMERA) != PackageManager.PERMISSION_GRANTED) {
            return;
        }
        started = true;
        surfaceAvailable = textureView.isAvailable();
        if (surfaceAvailable) openCamera();
    }

    /** 在页面不可见/应用退到后台时释放相机。 */
    public void stop() {
        if (!started && cameraDevice == null && cameraThread == null) return;
        started = false;
        opening = false;
        sessionReady = false;
        capturing = false;
        generation++;
        closeSessionAndCamera();
        if (cameraThread != null) {
            try { cameraThread.quitSafely(); } catch (Exception ignored) { }
            cameraThread = null;
            cameraHandler = null;
        }
        surfaceAvailable = false;
    }

    private void closeSessionAndCamera() {
        if (captureSession != null) {
            try { captureSession.close(); } catch (Exception ignored) { }
            captureSession = null;
        }
        if (cameraDevice != null) {
            try { cameraDevice.close(); } catch (Exception ignored) { }
            cameraDevice = null;
        }
        if (imageReader != null) {
            try { imageReader.close(); } catch (Exception ignored) { }
            imageReader = null;
        }
        previewBuilder = null;
    }

    private void openCamera() {
        if (!started || opening || cameraDevice != null) return;
        if (cameraManager == null) {
            postError("相机服务不可用");
            return;
        }
        try {
            cameraId = chooseCameraId();
            if (cameraId == null) {
                postError("未找到可用摄像头");
                return;
            }
            CameraCharacteristics chars = cameraManager.getCameraCharacteristics(cameraId);
            Integer facing = chars.get(CameraCharacteristics.LENS_FACING);
            backFacing = facing != null && facing == CameraCharacteristics.LENS_FACING_BACK;
            Integer so = chars.get(CameraCharacteristics.SENSOR_ORIENTATION);
            sensorOrientation = so == null ? 90 : so;
            StreamConfigurationMap map = chars.get(CameraCharacteristics.SCALER_STREAM_CONFIGURATION_MAP);
            if (map == null) {
                postError("相机不支持预览");
                return;
            }
            previewSize = choosePreviewSize(map.getOutputSizes(SurfaceTexture.class));
            jpegSize = chooseJpegSize(map.getOutputSizes(ImageFormat.JPEG));
            if (previewSize == null || jpegSize == null) {
                postError("相机不支持所需输出格式");
                return;
            }

            if (cameraThread == null) {
                cameraThread = new HandlerThread("DietCamera");
                cameraThread.start();
                cameraHandler = new Handler(cameraThread.getLooper());
            }
            if (imageReader != null) {
                try { imageReader.close(); } catch (Exception ignored) { }
            }
            imageReader = ImageReader.newInstance(jpegSize.getWidth(), jpegSize.getHeight(), ImageFormat.JPEG, 2);
            imageReader.setOnImageAvailableListener(new ImageReader.OnImageAvailableListener() {
                @Override public void onImageAvailable(ImageReader reader) {
                    handleJpeg(reader);
                }
            }, cameraHandler);

            opening = true;
            final int gen = ++generation;
            cameraManager.openCamera(cameraId, new CameraDevice.StateCallback() {
                @Override public void onOpened(CameraDevice camera) {
                    if (gen != generation || !started) {
                        try { camera.close(); } catch (Exception ignored) { }
                        return;
                    }
                    cameraDevice = camera;
                    opening = false;
                    createPreviewSession(gen);
                }

                @Override public void onDisconnected(CameraDevice camera) {
                    try { camera.close(); } catch (Exception ignored) { }
                    if (gen != generation) return;
                    cameraDevice = null;
                    opening = false;
                    sessionReady = false;
                    if (started) postError("相机连接中断，请重试");
                }

                @Override public void onError(CameraDevice camera, int error) {
                    try { camera.close(); } catch (Exception ignored) { }
                    if (gen != generation) return;
                    cameraDevice = null;
                    opening = false;
                    sessionReady = false;
                    if (started) postError("相机暂不可用，请重试");
                }
            }, cameraHandler);
        } catch (SecurityException e) {
            opening = false;
            postError("没有相机权限");
        } catch (CameraAccessException | IllegalArgumentException e) {
            opening = false;
            postError("相机启动失败，请重试");
        } catch (Exception e) {
            opening = false;
            postError("相机暂不可用，请重试");
        }
    }

    private String chooseCameraId() throws CameraAccessException {
        String[] ids = cameraManager.getCameraIdList();
        if (ids == null || ids.length == 0) return null;
        String fallback = null;
        for (String id : ids) {
            CameraCharacteristics ch = cameraManager.getCameraCharacteristics(id);
            Integer facing = ch.get(CameraCharacteristics.LENS_FACING);
            if (fallback == null) fallback = id;
            if (facing != null && facing == CameraCharacteristics.LENS_FACING_BACK) return id;
        }
        return fallback;
    }

    private Size choosePreviewSize(Size[] sizes) {
        if (sizes == null || sizes.length == 0) return null;
        // 取景卡片是 16:9 竖版，优先选择 16:9 预览尺寸避免拉伸；不支持时退回 4:3。
        Size best = pickBestSize(sizes, 1920L * 1080L, 16f / 9f);
        if (best == null) best = pickBestSize(sizes, 1280L * 960L, 4f / 3f);
        if (best == null) {
            for (Size s : sizes) {
                if (Math.max(s.getWidth(), s.getHeight()) <= 1280) { best = s; break; }
            }
        }
        return best == null ? sizes[0] : best;
    }

    private Size chooseJpegSize(Size[] sizes) {
        if (sizes == null || sizes.length == 0) return null;
        Size best = pickBestSize(sizes, 1600L * 1200L, 4f / 3f);
        if (best == null) {
            for (Size s : sizes) {
                if (Math.max(s.getWidth(), s.getHeight()) <= 1920) { best = s; break; }
            }
        }
        return best == null ? sizes[0] : best;
    }

    /** 在所有支持尺寸中优先选择目标宽高比且不超过面积上限的最大尺寸（兼容横/竖两种上报方式）。 */
    private Size pickBestSize(Size[] sizes, long maxArea, float targetRatio) {
        Size best = null;
        for (Size s : sizes) {
            int w = s.getWidth(), h = s.getHeight();
            int longSide = Math.max(w, h), shortSide = Math.min(w, h);
            if (shortSide <= 0) continue;
            float ratio = (float) longSide / shortSide;
            if (Math.abs(ratio - targetRatio) > 0.06f) continue;
            long area = (long) w * h;
            if (area > maxArea) continue;
            if (best == null || area > (long) best.getWidth() * best.getHeight()) best = s;
        }
        return best;
    }

    private void createPreviewSession(final int gen) {
        if (gen != generation || !started || cameraDevice == null || imageReader == null) return;
        SurfaceTexture texture = textureView.getSurfaceTexture();
        if (texture == null) {
            opening = false;
            postError("相机预览尚未就绪，请重试");
            return;
        }
        texture.setDefaultBufferSize(previewSize.getWidth(), previewSize.getHeight());
        final Surface previewSurface = new Surface(texture);
        try {
            previewBuilder = cameraDevice.createCaptureRequest(CameraDevice.TEMPLATE_PREVIEW);
            previewBuilder.addTarget(previewSurface);
            previewBuilder.set(CaptureRequest.CONTROL_MODE, CaptureRequest.CONTROL_MODE_AUTO);
            setupAf(previewBuilder);
            cameraDevice.createCaptureSession(Arrays.asList(previewSurface, imageReader.getSurface()),
                    new CameraCaptureSession.StateCallback() {
                        @Override public void onConfigured(CameraCaptureSession session) {
                            if (gen != generation || !started || cameraDevice == null) {
                                try { session.close(); } catch (Exception ignored) { }
                                return;
                            }
                            captureSession = session;
                            try {
                                session.setRepeatingRequest(previewBuilder.build(), null, cameraHandler);
                                sessionReady = true;
                                opening = false;
                                postReady();
                            } catch (Exception e) {
                                sessionReady = false;
                                opening = false;
                                postError("相机预览启动失败，请重试");
                            }
                        }

                        @Override public void onConfigureFailed(CameraCaptureSession session) {
                            if (gen != generation) return;
                            opening = false;
                            sessionReady = false;
                            postError("相机预览配置失败，请重试");
                        }
                    }, cameraHandler);
        } catch (Exception e) {
            opening = false;
            sessionReady = false;
            postError("相机预览启动失败，请重试");
        }
    }

    private void setupAf(CaptureRequest.Builder b) {
        try {
            CameraCharacteristics chars = cameraManager.getCameraCharacteristics(cameraId);
            int[] modes = chars.get(CameraCharacteristics.CONTROL_AF_AVAILABLE_MODES);
            if (modes == null) return;
            boolean hasContinuous = false;
            for (int m : modes) if (m == CaptureRequest.CONTROL_AF_MODE_CONTINUOUS_PICTURE) hasContinuous = true;
            if (hasContinuous) b.set(CaptureRequest.CONTROL_AF_MODE, CaptureRequest.CONTROL_AF_MODE_CONTINUOUS_PICTURE);
        } catch (Exception ignored) { }
    }

    /** 点击快门：由 FoodPage 负责防止连点，这里再做一次布尔保护。 */
    public boolean capture() {
        if (!started || !sessionReady || captureSession == null || cameraDevice == null || imageReader == null) return false;
        if (capturing) return false;
        capturing = true;
        try {
            final CaptureRequest.Builder still = cameraDevice.createCaptureRequest(CameraDevice.TEMPLATE_STILL_CAPTURE);
            still.addTarget(imageReader.getSurface());
            still.set(CaptureRequest.CONTROL_MODE, CaptureRequest.CONTROL_MODE_AUTO);
            setupAf(still);
            int deviceRotation = 0;
            WindowManager wm = (WindowManager) context.getSystemService(Context.WINDOW_SERVICE);
            if (wm != null) {
                int r = wm.getDefaultDisplay().getRotation();
                if (r == Surface.ROTATION_90) deviceRotation = 90;
                else if (r == Surface.ROTATION_180) deviceRotation = 180;
                else if (r == Surface.ROTATION_270) deviceRotation = 270;
            }
            int rotation = backFacing ? (sensorOrientation - deviceRotation + 360) % 360
                    : (sensorOrientation + deviceRotation) % 360;
            still.set(CaptureRequest.JPEG_ORIENTATION, rotation);
            still.set(CaptureRequest.JPEG_QUALITY, (byte) 90);
            captureSession.capture(still.build(), new CameraCaptureSession.CaptureCallback() {
                @Override public void onCaptureFailed(CameraCaptureSession session, CaptureRequest request, android.hardware.camera2.CaptureFailure failure) {
                    capturing = false;
                    mainHandler.post(new Runnable() {
                        @Override public void run() { if (started) callback.onCaptureError("拍照失败，请重试"); }
                    });
                }

                @Override public void onCaptureCompleted(CameraCaptureSession session, CaptureRequest request, TotalCaptureResult result) { }
            }, cameraHandler);
            return true;
        } catch (Exception e) {
            capturing = false;
            return false;
        }
    }

    private void handleJpeg(ImageReader reader) {
        Image image = null;
        byte[] bytes;
        try {
            image = reader.acquireLatestImage();
            if (image == null) return;
            ByteBuffer buffer = image.getPlanes()[0].getBuffer();
            bytes = new byte[buffer.remaining()];
            buffer.get(bytes);
        } catch (Exception e) {
            if (image != null) try { image.close(); } catch (Exception ignored) { }
            capturing = false;
            mainHandler.post(new Runnable() {
                @Override public void run() { if (started) callback.onCaptureError("拍照失败，请重试"); }
            });
            return;
        }
        if (image != null) try { image.close(); } catch (Exception ignored) { }

        boolean ok = false;
        String path = null;
        try {
            File dir = new File(context.getFilesDir(), "food_photos");
            if (!dir.exists()) dir.mkdirs();
            File f = new File(dir, "food_" + System.currentTimeMillis() + ".jpg");
            FileOutputStream fos = new FileOutputStream(f);
            try {
                fos.write(bytes);
                fos.flush();
            } finally {
                fos.close();
            }
            if (f.length() > 0) {
                ok = true;
                path = f.getAbsolutePath();
            }
        } catch (Exception ignored) { }
        final boolean success = ok;
        final String savedPath = path;
        capturing = false;
        mainHandler.post(new Runnable() {
            @Override public void run() {
                if (!started) return;
                if (success) callback.onPhotoSaved(savedPath);
                else callback.onCaptureError("照片保存失败，请重试");
            }
        });
    }

    private void postReady() {
        mainHandler.post(new Runnable() {
            @Override public void run() { if (started) callback.onCameraReady(); }
        });
    }

    private void postError(final String msg) {
        mainHandler.post(new Runnable() {
            @Override public void run() { if (started) callback.onCameraError(msg); }
        });
    }
}
