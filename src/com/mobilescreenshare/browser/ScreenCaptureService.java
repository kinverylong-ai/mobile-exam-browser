package com.mobilescreenshare.browser;

import android.app.Notification;
import android.app.NotificationChannel;
import android.app.NotificationManager;
import android.app.PendingIntent;
import android.app.Service;
import android.content.Context;
import android.content.Intent;
import android.content.pm.ServiceInfo;
import android.graphics.Bitmap;
import android.graphics.PixelFormat;
import android.hardware.display.DisplayManager;
import android.hardware.display.VirtualDisplay;
import android.media.Image;
import android.media.ImageReader;
import android.media.projection.MediaProjection;
import android.media.projection.MediaProjectionManager;
import android.os.Build;
import android.os.Handler;
import android.os.HandlerThread;
import android.os.IBinder;
import android.os.PowerManager;
import android.util.Base64;
import android.util.Log;

import java.io.ByteArrayOutputStream;
import java.nio.ByteBuffer;

public class ScreenCaptureService extends Service {
    private static final String TAG = "ScreenCaptureService";
    public static final String CHANNEL_ID = "screen_share_channel";
    public static final int NOTIFICATION_ID = 2001;

    public static final String ACTION_START = "com.mobilescreenshare.browser.START";
    public static final String ACTION_STOP = "com.mobilescreenshare.browser.STOP";
    public static final String EXTRA_RESULT_CODE = "extra_result_code";
    public static final String EXTRA_DATA = "extra_data";
    public static final String EXTRA_WIDTH = "extra_width";
    public static final String EXTRA_HEIGHT = "extra_height";
    public static final String EXTRA_DENSITY = "extra_density";

    private static volatile byte[] sLatestFrameBytes = null;
    private static volatile String sLatestFrameBase64 = null;
    private static volatile boolean sIsCapturing = false;
    private static FrameListener sFrameListener = null;

    private MediaProjectionManager mProjectionManager;
    private MediaProjection mMediaProjection;
    private VirtualDisplay mVirtualDisplay;
    private ImageReader mImageReader;
    private HandlerThread mHandlerThread;
    private Handler mHandler;
    private PowerManager.WakeLock mWakeLock;

    private int mWidth = 720;
    private int mHeight = 1280;
    private int mDensity = 320;

    public interface FrameListener {
        void onFrameCaptured(byte[] jpegBytes);
        void onCaptureStopped();
    }

    public static void setFrameListener(FrameListener listener) {
        sFrameListener = listener;
    }

    public static byte[] getLatestFrameBytes() {
        return sLatestFrameBytes;
    }

    public static String getLatestFrameBase64() {
        return sLatestFrameBase64;
    }

    public static boolean isCapturing() {
        return sIsCapturing;
    }

    public static byte[] getPlaceholderBytes() {
        // Return 1x1 black JPEG byte representation
        return new byte[]{
                (byte) 0xFF, (byte) 0xD8, (byte) 0xFF, (byte) 0xDB, 0x00, 0x43, 0x00, 0x08,
                0x06, 0x06, 0x07, 0x06, 0x05, 0x08, 0x07, 0x07, 0x07, 0x09, 0x09, 0x08,
                0x0A, 0x0C, 0x14, 0x0D, 0x0C, 0x0B, 0x0B, 0x0C, 0x19, 0x12, 0x13, 0x0F,
                0x14, 0x1D, 0x1A, 0x1F, 0x1E, 0x1D, 0x1A, 0x1C, 0x1C, 0x20, 0x24, 0x2E,
                0x27, 0x20, 0x22, 0x2C, 0x23, 0x1C, 0x1C, 0x28, 0x37, 0x29, 0x2C, 0x30,
                0x31, 0x34, 0x34, 0x34, 0x1F, 0x27, 0x39, 0x3D, 0x38, 0x32, 0x3C, 0x2E,
                0x33, 0x34, 0x32, (byte) 0xFF, (byte) 0xC0, 0x00, 0x0B, 0x08, 0x00, 0x01,
                0x00, 0x01, 0x01, 0x01, 0x11, 0x00, (byte) 0xFF, (byte) 0xC4, 0x00, 0x1F,
                0x00, 0x00, 0x01, 0x05, 0x01, 0x01, 0x01, 0x01, 0x01, 0x01, 0x00, 0x00,
                0x00, 0x00, 0x00, 0x00, 0x00, 0x00, 0x01, 0x02, 0x03, 0x04, 0x05, 0x06,
                0x07, 0x08, 0x09, 0x0A, 0x0B, (byte) 0xFF, (byte) 0xDA, 0x00, 0x08, 0x01,
                0x01, 0x00, 0x00, 0x3F, 0x00, (byte) 0xBF, 0x00, (byte) 0xFF, (byte) 0xD9
        };
    }

    @Override
    public void onCreate() {
        super.onCreate();
        mProjectionManager = (MediaProjectionManager) getSystemService(Context.MEDIA_PROJECTION_SERVICE);
        PowerManager pm = (PowerManager) getSystemService(Context.POWER_SERVICE);
        if (pm != null) {
            mWakeLock = pm.newWakeLock(PowerManager.PARTIAL_WAKE_LOCK, "GBrowser:ScreenCaptureWakeLock");
        }
        mHandlerThread = new HandlerThread("ScreenCaptureThread");
        mHandlerThread.start();
        mHandler = new Handler(mHandlerThread.getLooper());
        createNotificationChannel();
    }

    @Override
    public int onStartCommand(Intent intent, int flags, int startId) {
        if (intent == null) {
            return START_NOT_STICKY;
        }

        String action = intent.getAction();
        if (ACTION_STOP.equals(action)) {
            stopCapture();
            stopSelf();
            return START_NOT_STICKY;
        }

        if (ACTION_START.equals(action)) {
            int resultCode = intent.getIntExtra(EXTRA_RESULT_CODE, 0);
            Intent data = intent.getParcelableExtra(EXTRA_DATA);
            mWidth = intent.getIntExtra(EXTRA_WIDTH, 720);
            mHeight = intent.getIntExtra(EXTRA_HEIGHT, 1280);
            mDensity = intent.getIntExtra(EXTRA_DENSITY, 320);

            startInForeground();
            initCapture(resultCode, data);
            return START_STICKY;
        }

        return START_NOT_STICKY;
    }

    @Override
    public void onTaskRemoved(Intent rootIntent) {
        if (sIsCapturing) {
            Log.d(TAG, "Task removed from recents, keeping foreground screen capture alive");
        } else {
            super.onTaskRemoved(rootIntent);
        }
    }

    private void createNotificationChannel() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            NotificationChannel channel = new NotificationChannel(
                    CHANNEL_ID,
                    "Screen Share Service",
                    NotificationManager.IMPORTANCE_HIGH
            );
            channel.setDescription("Visible while proctored test is capturing phone screen");
            channel.enableLights(true);
            channel.setLightColor(0xFFEB5757);
            NotificationManager manager = (NotificationManager) getSystemService(Context.NOTIFICATION_SERVICE);
            if (manager != null) {
                manager.createNotificationChannel(channel);
            }
        }
    }

    private void startInForeground() {
        Intent stopIntent = new Intent(this, ScreenCaptureService.class);
        stopIntent.setAction(ACTION_STOP);
        PendingIntent stopPendingIntent = PendingIntent.getService(
                this, 0, stopIntent, PendingIntent.FLAG_UPDATE_CURRENT | PendingIntent.FLAG_IMMUTABLE
        );

        Intent openAppIntent = new Intent(this, MainActivity.class);
        openAppIntent.setFlags(Intent.FLAG_ACTIVITY_SINGLE_TOP | Intent.FLAG_ACTIVITY_CLEAR_TOP);
        PendingIntent openPendingIntent = PendingIntent.getActivity(
                this, 0, openAppIntent, PendingIntent.FLAG_UPDATE_CURRENT | PendingIntent.FLAG_IMMUTABLE
        );

        Notification.Builder builder;
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            builder = new Notification.Builder(this, CHANNEL_ID);
        } else {
            builder = new Notification.Builder(this);
        }

        Notification notification = builder
                .setContentTitle("Screen Share Active")
                .setContentText("Your phone screen is being shared with the proctor website.")
                .setSmallIcon(android.R.drawable.presence_video_online)
                .setContentIntent(openPendingIntent)
                .addAction(android.R.drawable.ic_menu_close_clear_cancel, "Stop Sharing", stopPendingIntent)
                .setOngoing(true)
                .build();

        if (Build.VERSION.SDK_INT >= 34) { // Android 14+
            int type = ServiceInfo.FOREGROUND_SERVICE_TYPE_MEDIA_PROJECTION;
            try {
                type |= ServiceInfo.FOREGROUND_SERVICE_TYPE_CAMERA;
                type |= ServiceInfo.FOREGROUND_SERVICE_TYPE_MICROPHONE;
            } catch (Throwable ignored) {}
            startForeground(NOTIFICATION_ID, notification, type);
        } else if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) { // Android 10-13
            startForeground(NOTIFICATION_ID, notification, ServiceInfo.FOREGROUND_SERVICE_TYPE_MEDIA_PROJECTION);
        } else {
            startForeground(NOTIFICATION_ID, notification);
        }
    }

    private void initCapture(int resultCode, Intent data) {
        if (data == null || mProjectionManager == null) {
            Log.e(TAG, "Missing MediaProjection data or manager");
            stopSelf();
            return;
        }

        if (mWakeLock != null && !mWakeLock.isHeld()) {
            try {
                mWakeLock.acquire(4 * 60 * 60 * 1000L); // 4 hours for test session
            } catch (Exception ignored) {}
        }

        mMediaProjection = mProjectionManager.getMediaProjection(resultCode, data);
        if (mMediaProjection == null) {
            Log.e(TAG, "MediaProjection token creation failed");
            stopSelf();
            return;
        }

        mMediaProjection.registerCallback(new MediaProjection.Callback() {
            @Override
            public void onStop() {
                super.onStop();
                Log.d(TAG, "MediaProjection stopped by system");
                stopCapture();
                stopSelf();
            }
        }, mHandler);

        // Optimize dimensions for 25-30fps smooth streaming (max width 720p maintains text readability)
        int targetWidth = mWidth;
        int targetHeight = mHeight;
        if (targetWidth > 720) {
            float ratio = (float) mHeight / (float) mWidth;
            targetWidth = 720;
            targetHeight = (int) (720 * ratio);
        }
        // ImageReader dimensions must be even
        targetWidth = (targetWidth / 2) * 2;
        targetHeight = (targetHeight / 2) * 2;

        final int captureW = targetWidth;
        final int captureH = targetHeight;

        mImageReader = ImageReader.newInstance(captureW, captureH, PixelFormat.RGBA_8888, 2);
        mVirtualDisplay = mMediaProjection.createVirtualDisplay(
                "MobileExamDisplay",
                captureW,
                captureH,
                mDensity,
                DisplayManager.VIRTUAL_DISPLAY_FLAG_AUTO_MIRROR,
                mImageReader.getSurface(),
                null,
                mHandler
        );

        mImageReader.setOnImageAvailableListener(new ImageReader.OnImageAvailableListener() {
            private long lastTimestamp = 0;
            private static final long MIN_FRAME_INTERVAL_MS = 33; // ~30 fps cap

            @Override
            public void onImageAvailable(ImageReader reader) {
                Image image = null;
                try {
                    image = reader.acquireLatestImage();
                    if (image == null) return;

                    long now = System.currentTimeMillis();
                    if (now - lastTimestamp < MIN_FRAME_INTERVAL_MS) {
                        return;
                    }
                    lastTimestamp = now;

                    Image.Plane[] planes = image.getPlanes();
                    if (planes == null || planes.length == 0) return;

                    ByteBuffer buffer = planes[0].getBuffer();
                    int pixelStride = planes[0].getPixelStride();
                    int rowStride = planes[0].getRowStride();
                    int rowPadding = rowStride - pixelStride * captureW;

                    int bitmapW = captureW + (pixelStride > 0 ? rowPadding / pixelStride : 0);
                    Bitmap bitmap = Bitmap.createBitmap(bitmapW, captureH, Bitmap.Config.ARGB_8888);
                    bitmap.copyPixelsFromBuffer(buffer);

                    Bitmap finalBitmap = bitmap;
                    if (bitmapW != captureW) {
                        finalBitmap = Bitmap.createBitmap(bitmap, 0, 0, captureW, captureH);
                        bitmap.recycle();
                    }

                    ByteArrayOutputStream baos = new ByteArrayOutputStream();
                    finalBitmap.compress(Bitmap.CompressFormat.JPEG, 75, baos);
                    finalBitmap.recycle();

                    byte[] jpegBytes = baos.toByteArray();
                    sLatestFrameBytes = jpegBytes;
                    sLatestFrameBase64 = "data:image/jpeg;base64," + Base64.encodeToString(jpegBytes, Base64.NO_WRAP);
                    sIsCapturing = true;

                    if (sFrameListener != null) {
                        sFrameListener.onFrameCaptured(jpegBytes);
                    }
                } catch (Exception e) {
                    Log.e(TAG, "Error processing screen frame", e);
                } finally {
                    if (image != null) {
                        try {
                            image.close();
                        } catch (Exception ignored) {}
                    }
                }
            }
        }, mHandler);

        sIsCapturing = true;
        Log.i(TAG, "Screen capture service initialized: " + captureW + "x" + captureH);
    }

    private void stopCapture() {
        sIsCapturing = false;
        if (sFrameListener != null) {
            sFrameListener.onCaptureStopped();
        }

        if (mWakeLock != null && mWakeLock.isHeld()) {
            try {
                mWakeLock.release();
            } catch (Exception ignored) {}
        }

        try {
            if (mVirtualDisplay != null) {
                mVirtualDisplay.release();
                mVirtualDisplay = null;
            }
            if (mImageReader != null) {
                mImageReader.close();
                mImageReader = null;
            }
            if (mMediaProjection != null) {
                mMediaProjection.stop();
                mMediaProjection = null;
            }
        } catch (Exception e) {
            Log.e(TAG, "Error cleaning up projection resources", e);
        }

        sLatestFrameBytes = null;
        sLatestFrameBase64 = null;
        stopForeground(true);
    }

    @Override
    public void onDestroy() {
        stopCapture();
        if (mHandlerThread != null) {
            mHandlerThread.quitSafely();
            mHandlerThread = null;
        }
        super.onDestroy();
    }

    @Override
    public IBinder onBind(Intent intent) {
        return null;
    }
}
