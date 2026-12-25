package com.chargeme.overlay;

import android.animation.Animator;
import android.animation.AnimatorListenerAdapter;
import android.animation.ObjectAnimator;
import android.app.Notification;
import android.app.NotificationChannel;
import android.app.NotificationManager;
import android.app.Service;
import android.content.Intent;
import android.graphics.PixelFormat;
import android.os.Build;
import android.os.Handler;
import android.os.IBinder;
import android.os.Looper;
import android.util.DisplayMetrics;
import android.view.Gravity;
import android.view.WindowManager;
import android.view.animation.DecelerateInterpolator;
import android.widget.ImageView;

public class OverlayService extends Service {

    private static final String CHANNEL_ID = "chargeme_overlay_channel";
    private static final int NOTIF_ID = 1001;

    private WindowManager windowManager;
    private ImageView stickerView;
    private final Handler handler = new Handler(Looper.getMainLooper());
    private Runnable autoHideTask;

    @Override
    public void onCreate() {
        super.onCreate();
        windowManager = (WindowManager) getSystemService(WINDOW_SERVICE);
        startMinimalForeground();
    }

    private void startMinimalForeground() {
        NotificationManager nm = (NotificationManager) getSystemService(NOTIFICATION_SERVICE);
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O && nm != null) {
            NotificationChannel ch = new NotificationChannel(
                    CHANNEL_ID,
                    "悬浮贴纸渲染服务",
                    NotificationManager.IMPORTANCE_MIN
            );
            ch.setShowBadge(false);
            ch.setSound(null, null);
            nm.createNotificationChannel(ch);
        }
        Notification.Builder builder = Build.VERSION.SDK_INT >= Build.VERSION_CODES.O
                ? new Notification.Builder(this, CHANNEL_ID)
                : new Notification.Builder(this);

        Notification notif = builder
                .setContentTitle("该充电啦")
                .setContentText("低电量贴纸显示中，插电后自动隐藏")
                .setSmallIcon(R.drawable.ic_avatar)
                .setOngoing(true)
                .build();

        startForeground(NOTIF_ID, notif);
    }

    @Override
    public int onStartCommand(Intent intent, int flags, int startId) {
        String cmd = intent != null ? intent.getStringExtra("cmd") : "show";
        if (cmd == null) cmd = "show";

        int widthDp = intent != null ? intent.getIntExtra("size_dp", 185) : 185;
        float alpha = intent != null ? intent.getFloatExtra("alpha", 0.95f) : 0.95f;
        int gravityMode = intent != null ? intent.getIntExtra("gravity", 0) : 0; // 0=右下, 1=左下, 2=底部居中
        int testSec = intent != null ? intent.getIntExtra("test_sec", 6) : 6;

        cancelAutoHide();

        switch (cmd) {
            case "hide":
                hideSticker(true);
                break;
            case "test":
                showSticker(widthDp, alpha, gravityMode);
                autoHideTask = () -> hideSticker(true);
                handler.postDelayed(autoHideTask, Math.max(2, testSec) * 1000L);
                break;
            case "show":
            default:
                showSticker(widthDp, alpha, gravityMode);
                break;
        }

        return START_NOT_STICKY;
    }

    private void cancelAutoHide() {
        if (autoHideTask != null) {
            handler.removeCallbacks(autoHideTask);
            autoHideTask = null;
        }
    }

    private void showSticker(int widthDp, float alpha, int gravityMode) {
        if (windowManager == null) return;

        DisplayMetrics dm = getResources().getDisplayMetrics();
        int widthPx = Math.round(widthDp * dm.density);
        // Preserve original sticker aspect ratio (824 x 945 => ~1.147)
        int heightPx = Math.round(widthPx * 1.147f);

        int gravity = Gravity.BOTTOM | Gravity.END;
        if (gravityMode == 1) {
            gravity = Gravity.BOTTOM | Gravity.START;
        } else if (gravityMode == 2) {
            gravity = Gravity.BOTTOM | Gravity.CENTER_HORIZONTAL;
        }

        WindowManager.LayoutParams params = new WindowManager.LayoutParams(
                widthPx,
                heightPx,
                WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY,
                WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE
                        | WindowManager.LayoutParams.FLAG_NOT_TOUCHABLE
                        | WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN
                        | WindowManager.LayoutParams.FLAG_LAYOUT_NO_LIMITS,
                PixelFormat.TRANSLUCENT
        );
        params.gravity = gravity;
        params.x = 0;
        params.y = 0;

        if (stickerView == null) {
            stickerView = new ImageView(this);
            stickerView.setImageResource(R.drawable.charge_me_sticker);
            stickerView.setScaleType(ImageView.ScaleType.FIT_END);
            stickerView.setAlpha(Math.max(0.15f, Math.min(1.0f, alpha)));
            stickerView.setTranslationY(heightPx);

            try {
                windowManager.addView(stickerView, params);
                ObjectAnimator anim = ObjectAnimator.ofFloat(stickerView, "translationY", heightPx, 0f);
                anim.setDuration(420);
                anim.setInterpolator(new DecelerateInterpolator());
                anim.start();
            } catch (Exception e) {
                stickerView = null;
            }
        } else {
            stickerView.setAlpha(Math.max(0.15f, Math.min(1.0f, alpha)));
            try {
                windowManager.updateViewLayout(stickerView, params);
            } catch (Exception ignored) {
            }
        }
    }

    private void hideSticker(boolean stopAfter) {
        if (stickerView == null || windowManager == null) {
            if (stopAfter) stopSelf();
            return;
        }
        final ImageView viewToRemove = stickerView;
        stickerView = null;

        float targetY = viewToRemove.getHeight() > 0 ? viewToRemove.getHeight() : 600f;
        ObjectAnimator anim = ObjectAnimator.ofFloat(viewToRemove, "translationY", 0f, targetY);
        anim.setDuration(320);
        anim.addListener(new AnimatorListenerAdapter() {
            @Override
            public void onAnimationEnd(Animator animation) {
                try {
                    windowManager.removeViewImmediate(viewToRemove);
                } catch (Exception ignored) {
                }
                if (stopAfter) {
                    stopSelf();
                }
            }
        });
        anim.start();
    }

    @Override
    public void onDestroy() {
        cancelAutoHide();
        if (stickerView != null && windowManager != null) {
            try {
                windowManager.removeViewImmediate(stickerView);
            } catch (Exception ignored) {
            }
            stickerView = null;
        }
        super.onDestroy();
    }

    @Override
    public IBinder onBind(Intent intent) {
        return null;
    }
}
