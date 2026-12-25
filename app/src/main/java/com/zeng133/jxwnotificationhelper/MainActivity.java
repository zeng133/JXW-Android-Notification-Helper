package com.zeng133.jxwnotificationhelper;

import android.Manifest;
import android.app.Activity;
import android.app.AlertDialog;
import android.app.Notification;
import android.app.NotificationChannel;
import android.app.NotificationManager;
import android.app.PendingIntent;
import android.content.ClipData;
import android.content.ClipboardManager;
import android.content.ComponentName;
import android.content.Context;
import android.content.Intent;
import android.content.pm.PackageManager;
import android.graphics.Color;
import android.os.Build;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.provider.Settings;
import android.view.View;
import android.view.ViewGroup;
import android.widget.Button;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;
import android.widget.Toast;

import java.text.SimpleDateFormat;
import java.util.Date;
import java.util.Locale;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

public class MainActivity extends Activity {

    private static final String PREFS = "notification_diagnostics";
    private static final String CHANNEL_NORMAL = "jxw_test_normal";
    private static final String CHANNEL_HIGH = "jxw_test_high";
    private static final String CHANNEL_QUOTA = "jxw_test_quota";
    private static final int QUOTA_TEST_FIRST_ID = 51000;
    private static final int QUOTA_TEST_COUNT = 51;

    private final ExecutorService executor = Executors.newSingleThreadExecutor();
    private TextView sendStatus;
    private TextView listenerStatus;
    private TextView callbackStatus;
    private TextView rootOutput;
    private int notificationId = 1000;
    private boolean quotaBatchRunning = false;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        createNotificationChannels();
        buildScreen();
        updateListenerStatus();
        requestNotificationPermissionIfNeeded();
    }

    @Override
    protected void onResume() {
        super.onResume();
        updateListenerStatus();
    }

    @Override
    protected void onDestroy() {
        super.onDestroy();
        executor.shutdownNow();
    }

    private void buildScreen() {
        ScrollView scroll = new ScrollView(this);
        scroll.setFillViewport(true);

        LinearLayout content = new LinearLayout(this);
        content.setOrientation(LinearLayout.VERTICAL);
        content.setPadding(dp(18), dp(20), dp(18), dp(28));
        content.setBackgroundColor(Color.rgb(244, 246, 249));

        TextView title = text("通知诊断助手", 25, Color.rgb(28, 38, 52), true);
        content.addView(title);
        content.addView(text("用于定位通知发送、系统接收、监听回调及 Root 状态。", 14,
                Color.rgb(90, 101, 116), false));

        content.addView(section("一、通知发送测试"));
        addButton(content, "发送普通通知", v -> postTestNotification(false));
        addButton(content, "发送高重要性通知", v -> postTestNotification(true));
        addButton(content, "一次性发送 51 条通知（配额测试）", v -> confirmQuotaBatchTest());
        sendStatus = text("尚未执行发送测试。", 13, Color.rgb(42, 52, 66), false);
        sendStatus.setTextIsSelectable(true);
        content.addView(panel(sendStatus));

        content.addView(section("二、通知监听"));
        listenerStatus = text("", 14, Color.rgb(42, 52, 66), false);
        content.addView(panel(listenerStatus));
        addButton(content, "打开通知使用权设置", v -> openListenerSettings());
        addButton(content, "刷新监听状态", v -> updateListenerStatus());

        callbackStatus = text("", 13, Color.rgb(42, 52, 66), false);
        content.addView(panel(callbackStatus));
        addButton(content, "刷新回调记录", v -> updateListenerStatus());

        content.addView(section("三、Root 只读诊断"));
        content.addView(text("不会在启动时索取 Root。点击下方按钮后才调用 su，首次可能出现 Magisk 授权窗口。", 13,
                Color.rgb(90, 101, 116), false));
        addButton(content, "运行 Root 诊断", v -> runRootDiagnostics());

        rootOutput = text("尚未执行 Root 诊断。", 12, Color.rgb(35, 45, 58), false);
        rootOutput.setTextIsSelectable(true);
        content.addView(panel(rootOutput));
        addButton(content, "复制诊断报告", v -> copyReport());

        content.addView(section("测试说明"));
        content.addView(text(
                "1. 先开启本应用的通知使用权。\n" +
                "2. 发送测试通知，观察系统通知栏是否显示。\n" +
                "3. 返回本应用刷新回调记录。\n" +
                "4. 若通知栏不显示但监听器收到 POSTED，说明通知已到达本监听器，问题还需要继续定位 SystemUI 显示环节。\n\n" +
                "本应用只记录包名、渠道、通知 ID 和时间，不读取通知正文；Root 检查只读，不修改系统设置。",
                13, Color.rgb(75, 86, 101), false));

        scroll.addView(content);
        setContentView(scroll);
    }

    private TextView section(String value) {
        TextView view = text(value, 17, Color.rgb(31, 49, 70), true);
        LinearLayout.LayoutParams params = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        params.topMargin = dp(20);
        params.bottomMargin = dp(8);
        view.setLayoutParams(params);
        return view;
    }

    private TextView text(String value, int size, int color, boolean bold) {
        TextView view = new TextView(this);
        view.setText(value);
        view.setTextSize(size);
        view.setTextColor(color);
        if (bold) view.setTypeface(null, android.graphics.Typeface.BOLD);
        view.setPadding(0, dp(5), 0, dp(5));
        return view;
    }

    private View panel(TextView child) {
        LinearLayout box = new LinearLayout(this);
        box.setOrientation(LinearLayout.VERTICAL);
        box.setPadding(dp(12), dp(9), dp(12), dp(9));
        box.setBackgroundColor(Color.WHITE);
        box.addView(child);
        LinearLayout.LayoutParams params = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        params.topMargin = dp(5);
        params.bottomMargin = dp(6);
        box.setLayoutParams(params);
        return box;
    }

    private void addButton(LinearLayout parent, String label, View.OnClickListener listener) {
        Button button = new Button(this);
        button.setText(label);
        button.setAllCaps(false);
        button.setOnClickListener(listener);
        LinearLayout.LayoutParams params = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        params.topMargin = dp(3);
        params.bottomMargin = dp(3);
        parent.addView(button, params);
    }

    private int dp(float value) {
        return (int) (value * getResources().getDisplayMetrics().density + 0.5f);
    }

    private void createNotificationChannels() {
        if (Build.VERSION.SDK_INT < 26) return;
        NotificationManager manager = (NotificationManager) getSystemService(NOTIFICATION_SERVICE);
        if (manager == null) return;

        NotificationChannel normal = new NotificationChannel(
                CHANNEL_NORMAL, "通知诊断：普通", NotificationManager.IMPORTANCE_DEFAULT);
        normal.setDescription("用于测试普通通知是否能够显示。");

        NotificationChannel high = new NotificationChannel(
                CHANNEL_HIGH, "通知诊断：高重要性", NotificationManager.IMPORTANCE_HIGH);
        high.setDescription("用于测试高重要性通知及横幅显示能力。");

        NotificationChannel quota = new NotificationChannel(
                CHANNEL_QUOTA, "通知诊断：51 条配额测试", NotificationManager.IMPORTANCE_DEFAULT);
        quota.setDescription("一次性发送 51 条独立通知，用于验证系统通知数量配额处理。");

        manager.createNotificationChannel(normal);
        manager.createNotificationChannel(high);
        manager.createNotificationChannel(quota);
    }

    private void requestNotificationPermissionIfNeeded() {
        if (Build.VERSION.SDK_INT >= 33
                && checkSelfPermission(Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED) {
            requestPermissions(new String[]{Manifest.permission.POST_NOTIFICATIONS}, 201);
        }
    }

    private void postTestNotification(boolean high) {
        if (Build.VERSION.SDK_INT >= 33
                && checkSelfPermission(Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED) {
            requestNotificationPermissionIfNeeded();
            Toast.makeText(this, "请先允许发送通知，然后重新点击测试。", Toast.LENGTH_LONG).show();
            return;
        }

        NotificationManager manager = (NotificationManager) getSystemService(NOTIFICATION_SERVICE);
        if (manager == null) {
            Toast.makeText(this, "NotificationManager 不可用", Toast.LENGTH_LONG).show();
            return;
        }

        int id = notificationId++;
        String channelId = high ? CHANNEL_HIGH : CHANNEL_NORMAL;
        String label = high ? "高重要性通知测试" : "普通通知测试";

        Intent intent = new Intent(this, MainActivity.class);
        int pendingFlags = PendingIntent.FLAG_UPDATE_CURRENT;
        if (Build.VERSION.SDK_INT >= 23) pendingFlags |= PendingIntent.FLAG_IMMUTABLE;
        PendingIntent pendingIntent = PendingIntent.getActivity(this, id, intent, pendingFlags);

        Notification.Builder builder;
        if (Build.VERSION.SDK_INT >= 26) {
            builder = new Notification.Builder(this, channelId);
        } else {
            builder = new Notification.Builder(this);
            builder.setPriority(high ? Notification.PRIORITY_MAX : Notification.PRIORITY_DEFAULT);
        }

        try {
            builder.setSmallIcon(android.R.drawable.ic_dialog_info)
                    .setContentTitle("通知诊断测试")
                    .setContentText(label + " · ID " + id)
                    .setStyle(new Notification.BigTextStyle().bigText(
                            "这是一条由通知诊断助手发送的测试通知。类型：" + label + "，通知 ID：" + id))
                    .setContentIntent(pendingIntent)
                    .setAutoCancel(true)
                    .setWhen(System.currentTimeMillis());

            Notification notification = builder.build();
            int channelImportance = Build.VERSION.SDK_INT >= 26
                    && manager.getNotificationChannel(channelId) != null
                    ? manager.getNotificationChannel(channelId).getImportance() : -1;
            boolean appNotificationsEnabled = manager.areNotificationsEnabled();
            manager.notify(id, notification);

            String report = "notify() 调用：已正常返回（未抛异常）"
                    + "\n测试类型：" + label
                    + "\n通知 ID：" + id
                    + "\n渠道：" + channelId
                    + "\n渠道 importance：" + channelImportance
                    + "\n应用通知开关：" + appNotificationsEnabled
                    + "\nsmallIcon：" + notification.getSmallIcon();
            sendStatus.setText(report);
            Toast.makeText(this, "notify() 已正常返回：" + label, Toast.LENGTH_SHORT).show();
        } catch (RuntimeException e) {
            String report = "notify() 发送异常"
                    + "\n异常类型：" + e.getClass().getName()
                    + "\n异常信息：" + String.valueOf(e.getMessage());
            sendStatus.setText(report);
            Toast.makeText(this, "通知发送异常：" + e.getClass().getSimpleName(), Toast.LENGTH_LONG).show();
        }
    }

    private void confirmQuotaBatchTest() {
        new AlertDialog.Builder(this)
                .setTitle("一次性发送 51 条通知")
                .setMessage("将先清除本应用此前发出的通知，然后连续发送 51 条不同 ID 的测试通知。不会清除其他应用的通知。\n\n请确认通知栏可见，并已开启本应用通知权限。")
                .setNegativeButton("取消", null)
                .setPositiveButton("开始发送", (dialog, which) -> sendQuotaBatchTest())
                .show();
    }

    private void sendQuotaBatchTest() {
        if (quotaBatchRunning) {
            Toast.makeText(this, "51 条测试正在执行，请稍候。", Toast.LENGTH_SHORT).show();
            return;
        }
        if (Build.VERSION.SDK_INT >= 33
                && checkSelfPermission(Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED) {
            requestNotificationPermissionIfNeeded();
            Toast.makeText(this, "请先允许通知权限，再重新执行测试。", Toast.LENGTH_LONG).show();
            return;
        }

        NotificationManager manager = (NotificationManager) getSystemService(NOTIFICATION_SERVICE);
        if (manager == null) {
            sendStatus.setText("51 条测试失败：NotificationManager 不可用。");
            return;
        }

        quotaBatchRunning = true;
        final android.content.SharedPreferences prefs = getSharedPreferences(PREFS, MODE_PRIVATE);
        prefs.edit().putInt("quota_test_callback_count", 0).apply();
        sendStatus.setText("正在准备 51 条通知测试……");
        executor.execute(() -> {
            int callsReturned = 0;
            String failure = null;
            try {
                // Only this application's previously posted notifications are removed.
                manager.cancelAll();
                // Give the system worker time to process cancellation before measuring the quota boundary.
                try {
                    Thread.sleep(1000L);
                } catch (InterruptedException interrupted) {
                    Thread.currentThread().interrupt();
                    throw new IllegalStateException("测试线程被中断", interrupted);
                }
                for (int i = 0; i < QUOTA_TEST_COUNT; i++) {
                    int id = QUOTA_TEST_FIRST_ID + i;
                    Notification.Builder builder;
                    if (Build.VERSION.SDK_INT >= 26) {
                        builder = new Notification.Builder(this, CHANNEL_QUOTA);
                    } else {
                        builder = new Notification.Builder(this);
                        builder.setPriority(Notification.PRIORITY_DEFAULT);
                    }

                    builder.setSmallIcon(android.R.drawable.ic_dialog_info)
                            .setContentTitle("51 条配额验证 · " + (i + 1) + "/51")
                            .setContentText("独立通知 ID：" + id)
                            .setStyle(new Notification.BigTextStyle().bigText(
                                    "一次性通知配额测试。序号：" + (i + 1) + "/51；通知 ID：" + id))
                            .setAutoCancel(false)
                            .setOnlyAlertOnce(false)
                            .setWhen(System.currentTimeMillis() + i);
                    manager.notify(id, builder.build());
                    callsReturned++;
                }
            } catch (RuntimeException e) {
                failure = e.getClass().getSimpleName() + ": " + String.valueOf(e.getMessage());
            }

            final int returned = callsReturned;
            final String error = failure;
            new Handler(Looper.getMainLooper()).postDelayed(() -> {
                int callbacks = prefs.getInt("quota_test_callback_count", 0);
                String report = "51 条配额测试已执行"
                        + "\n计划发送：51 条"
                        + "\nnotify() 正常返回： " + returned + " 条"
                        + "\n通知监听器收到本批 POSTED： " + callbacks + " 条"
                        + "\n通知 ID 范围：51000–51050"
                        + "\n通知渠道： " + CHANNEL_QUOTA
                        + "\n说明：notify() 正常返回不等于系统已显示；以监听器 POSTED 数量及通知栏实际结果共同判断。";
                if (error != null) report += "\n发送中断：" + error;
                quotaBatchRunning = false;
                sendStatus.setText(report);
                updateListenerStatus();
                Toast.makeText(this, "51 条测试执行完毕，收到回调 " + callbacks + " 条", Toast.LENGTH_LONG).show();
            }, 2500);
        });
    }

    private void openListenerSettings() {
        try {
            startActivity(new Intent(Settings.ACTION_NOTIFICATION_LISTENER_SETTINGS));
        } catch (Exception e) {
            Toast.makeText(this, "无法打开通知使用权设置：" + e.getMessage(), Toast.LENGTH_LONG).show();
        }
    }

    private void updateListenerStatus() {
        if (listenerStatus == null || callbackStatus == null) return;

        String enabled = Settings.Secure.getString(
                getContentResolver(), "enabled_notification_listeners");
        boolean granted = enabled != null && enabled.contains(getPackageName());

        listenerStatus.setText("通知监听使用权：" + (granted ? "已开启" : "未开启")
                + "\n组件：" + new ComponentName(this, DiagnosticNotificationListener.class).flattenToShortString());

        android.content.SharedPreferences prefs = getSharedPreferences(PREFS, MODE_PRIVATE);
        int count = prefs.getInt("callback_count", 0);
        String pkg = prefs.getString("last_package", "暂无");
        String channel = prefs.getString("last_channel", "暂无");
        int id = prefs.getInt("last_notification_id", -1);
        long time = prefs.getLong("last_callback_at", 0L);
        String event = prefs.getString("last_event", "暂无");
        boolean connected = prefs.getBoolean("listener_connected", false);

        String timeText = time == 0L ? "暂无" : new SimpleDateFormat("yyyy-MM-dd HH:mm:ss", Locale.getDefault())
                .format(new Date(time));
        callbackStatus.setText("监听服务已连接记录：" + (connected ? "是" : "暂无连接记录")
                + "\nPOSTED 回调累计：" + count
                + "\n最近事件：" + event
                + "\n最近包名：" + pkg
                + "\n最近渠道：" + channel
                + "\n通知 ID：" + id
                + "\n回调时间：" + timeText);
    }

    private void runRootDiagnostics() {
        rootOutput.setText("正在调用 su。请留意 Magisk 是否出现授权提示……");
        executor.execute(() -> {
            RootShell.Result result = RootShell.runReadOnlyDiagnostics();
            runOnUiThread(() -> {
                String heading = result.success ? "Root 诊断完成（只读）" : "Root 诊断未成功";
                rootOutput.setText(heading + "\n退出码：" + result.exitCode + "\n\n"
                        + (result.output == null || result.output.length() == 0 ? "(无输出)" : result.output));
            });
        });
    }

    private void copyReport() {
        if (rootOutput == null) return;
        ClipboardManager clipboard = (ClipboardManager) getSystemService(Context.CLIPBOARD_SERVICE);
        if (clipboard == null) return;
        clipboard.setPrimaryClip(ClipData.newPlainText("通知诊断报告", rootOutput.getText()));
        Toast.makeText(this, "已复制诊断报告", Toast.LENGTH_SHORT).show();
    }
}
