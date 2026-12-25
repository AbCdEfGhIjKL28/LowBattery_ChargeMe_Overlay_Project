package com.chargeme.overlay;

import android.animation.Animator;
import android.animation.AnimatorListenerAdapter;
import android.animation.ObjectAnimator;
import android.app.Notification;
import android.app.NotificationChannel;
import android.app.NotificationManager;
import android.app.Service;
import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;
import android.content.IntentFilter;
import android.graphics.Color;
import android.graphics.PixelFormat;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.os.BatteryManager;
import android.os.Build;
import android.os.Handler;
import android.os.IBinder;
import android.os.Looper;
import android.util.DisplayMetrics;
import android.util.TypedValue;
import android.view.Gravity;
import android.view.WindowManager;
import android.view.animation.DecelerateInterpolator;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.TextView;

public class OverlayService extends Service {

    private static final String CHANNEL_ID = "chargeme_overlay_channel";
    private static final int NOTIF_ID = 1001;

    private WindowManager windowManager;
    private LinearLayout rootLayout;
    private TextView bubbleView;
    private ImageView stickerView;
    private final Handler handler = new Handler(Looper.getMainLooper());
    private Runnable autoHideTask;
    private boolean receiverRegistered = false;

    private final BroadcastReceiver batteryReceiver = new BroadcastReceiver() {
        @Override
        public void onReceive(Context context, Intent intent) {
            int level = intent.getIntExtra(BatteryManager.EXTRA_LEVEL, -1);
            int scale = intent.getIntExtra(BatteryManager.EXTRA_SCALE, 100);
            if (level >= 0 && scale > 0) {
                int pct = Math.round(level * 100f / scale);
                updateBubbleText(pct, false);
            }
        }
    };

    @Override
    public void onCreate() {
        super.onCreate();
        windowManager = (WindowManager) getSystemService(WINDOW_SERVICE);
        startMinimalForeground();
        try {
            registerReceiver(batteryReceiver, new IntentFilter(Intent.ACTION_BATTERY_CHANGED));
            receiverRegistered = true;
        } catch (Exception ignored) {
        }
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

    private int getCurrentBatteryPct() {
        try {
            BatteryManager bm = (BatteryManager) getSystemService(BATTERY_SERVICE);
            if (bm != null) {
                int pct = bm.getIntProperty(BatteryManager.BATTERY_PROPERTY_CAPACITY);
                if (pct >= 0 && pct <= 100) return pct;
            }
        } catch (Exception ignored) {
        }
        return 29;
    }

    private int dp(int value) {
        DisplayMetrics dm = getResources().getDisplayMetrics();
        return Math.round(value * dm.density);
    }

    private void updateBubbleText(int pct, boolean isTest) {
        if (bubbleView == null) return;
        String text;
        int strokeColor;
        int textColor;

        if (isTest) {
            text = "⚡ 要充电啦~ (" + pct + "%)";
            strokeColor = Color.parseColor("#7C5CFF");
            textColor = Color.parseColor("#3B2878");
        } else if (pct <= 10) {
            text = "🚨 仅剩 " + pct + "%！快要关机啦！";
            strokeColor = Color.parseColor("#FF4D6D");
            textColor = Color.parseColor("#B91C1C");
        } else if (pct <= 20) {
            text = "🪫 只剩 " + pct + "% 了，快充电呜呜~";
            strokeColor = Color.parseColor("#F59E0B");
            textColor = Color.parseColor("#92400E");
        } else {
            text = "⚡ 电量 " + pct + "% · 要充电啦~";
            strokeColor = Color.parseColor("#7C5CFF");
            textColor = Color.parseColor("#3B2878");
        }

        bubbleView.setText(text);
        bubbleView.setTextColor(textColor);

        GradientDrawable bg = new GradientDrawable();
        bg.setColor(Color.parseColor("#F7F4FF"));
        bg.setCornerRadius(dp(16));
        bg.setStroke(dp(2), strokeColor);
        bubbleView.setBackground(bg);
    }

    @Override
    public int onStartCommand(Intent intent, int flags, int startId) {
        String cmd = intent != null ? intent.getStringExtra("cmd") : "show";
        if (cmd == null) cmd = "show";

        int widthDp = intent != null ? intent.getIntExtra("size_dp", 185) : 185;
        float alpha = intent != null ? intent.getFloatExtra("alpha", 0.95f) : 0.95f;
        int gravityMode = intent != null ? intent.getIntExtra("gravity", 0) : 0;
        int testSec = intent != null ? intent.getIntExtra("test_sec", 6) : 6;

        cancelAutoHide();

        switch (cmd) {
            case "hide":
                hideSticker(true);
                break;
            case "test":
                showSticker(widthDp, alpha, gravityMode, true);
                autoHideTask = () -> hideSticker(true);
                handler.postDelayed(autoHideTask, Math.max(2, testSec) * 1000L);
                break;
            case "show":
            default:
                showSticker(widthDp, alpha, gravityMode, false);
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

    private void showSticker(int widthDp, float alpha, int gravityMode, boolean isTest) {
        if (windowManager == null) return;

        int widthPx = dp(widthDp);
        int heightPx = Math.round(widthPx * 1.147f);
        int pct = getCurrentBatteryPct();

        int gravity = Gravity.BOTTOM | Gravity.END;
        if (gravityMode == 1) {
            gravity = Gravity.BOTTOM | Gravity.START;
        } else if (gravityMode == 2) {
            gravity = Gravity.BOTTOM | Gravity.CENTER_HORIZONTAL;
        }

        WindowManager.LayoutParams params = new WindowManager.LayoutParams(
                WindowManager.LayoutParams.WRAP_CONTENT,
                WindowManager.LayoutParams.WRAP_CONTENT,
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

        float clampedAlpha = Math.max(0.15f, Math.min(1.0f, alpha));

        if (rootLayout == null) {
            rootLayout = new LinearLayout(this);
            rootLayout.setOrientation(LinearLayout.VERTICAL);
            rootLayout.setGravity(Gravity.CENTER_HORIZONTAL | Gravity.BOTTOM);
            rootLayout.setAlpha(clampedAlpha);

            bubbleView = new TextView(this);
            bubbleView.setTextSize(TypedValue.COMPLEX_UNIT_SP, 13);
            bubbleView.setTypeface(Typeface.DEFAULT_BOLD);
            bubbleView.setPadding(dp(12), dp(6), dp(12), dp(6));
            bubbleView.setElevation(dp(4));
            LinearLayout.LayoutParams bubbleLp = new LinearLayout.LayoutParams(
                    LinearLayout.LayoutParams.WRAP_CONTENT,
                    LinearLayout.LayoutParams.WRAP_CONTENT
            );
            bubbleLp.bottomMargin = dp(6);
            bubbleLp.rightMargin = dp(8);
            bubbleLp.leftMargin = dp(8);
            updateBubbleText(pct, isTest);

            stickerView = new ImageView(this);
            stickerView.setImageResource(R.drawable.charge_me_sticker);
            stickerView.setScaleType(ImageView.ScaleType.FIT_END);
            LinearLayout.LayoutParams imgLp = new LinearLayout.LayoutParams(widthPx, heightPx);

            rootLayout.addView(bubbleView, bubbleLp);
            rootLayout.addView(stickerView, imgLp);

            float startY = heightPx + dp(60);
            rootLayout.setTranslationY(startY);

            try {
                windowManager.addView(rootLayout, params);
                ObjectAnimator anim = ObjectAnimator.ofFloat(rootLayout, "translationY", startY, 0f);
                anim.setDuration(420);
                anim.setInterpolator(new DecelerateInterpolator());
                anim.start();
            } catch (Exception e) {
                rootLayout = null;
                bubbleView = null;
                stickerView = null;
            }
        } else {
            rootLayout.setAlpha(clampedAlpha);
            updateBubbleText(pct, isTest);
            try {
                windowManager.updateViewLayout(rootLayout, params);
            } catch (Exception ignored) {
            }
        }
    }

    private void hideSticker(boolean stopAfter) {
        if (rootLayout == null || windowManager == null) {
            if (stopAfter) stopSelf();
            return;
        }
        final LinearLayout viewToRemove = rootLayout;
        rootLayout = null;
        bubbleView = null;
        stickerView = null;

        float targetY = viewToRemove.getHeight() > 0 ? viewToRemove.getHeight() : 700f;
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
        if (receiverRegistered) {
            try {
                unregisterReceiver(batteryReceiver);
            } catch (Exception ignored) {
            }
            receiverRegistered = false;
        }
        if (rootLayout != null && windowManager != null) {
            try {
                windowManager.removeViewImmediate(rootLayout);
            } catch (Exception ignored) {
            }
            rootLayout = null;
        }
        super.onDestroy();
    }

    @Override
    public IBinder onBind(Intent intent) {
        return null;
    }
}
