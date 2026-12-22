
package com.feenhaqqi.app;

import android.Manifest;
import android.app.Activity;
import android.content.Intent;
import android.content.pm.PackageManager;
import android.net.Uri;
import android.os.Build;
import android.os.Bundle;
import android.webkit.JavascriptInterface;
import android.webkit.WebSettings;
import android.webkit.WebView;
import android.webkit.WebChromeClient;
import android.webkit.ValueCallback;
import android.webkit.WebChromeClient.FileChooserParams;
import android.content.Context;

public class MainActivity extends Activity {

    private WebView web;
    private ValueCallback<Uri[]> fileCallback;
    private static final int FILE_REQUEST = 2001;

    @Override
    public void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);

        NotificationHelper.createChannel(this);

        if (Build.VERSION.SDK_INT >= 33 &&
            checkSelfPermission(Manifest.permission.POST_NOTIFICATIONS)
            != PackageManager.PERMISSION_GRANTED) {

            requestPermissions(
                new String[]{Manifest.permission.POST_NOTIFICATIONS}, 101);
        }

        web = new WebView(this);

        WebSettings settings = web.getSettings();
        settings.setJavaScriptEnabled(true);
        settings.setDomStorageEnabled(true);

        web.addJavascriptInterface(new AppBridge(this), "AndroidApp");

        web.setWebChromeClient(new WebChromeClient() {

            @Override
            public boolean onShowFileChooser(
                WebView view,
                ValueCallback<Uri[]> callback,
                FileChooserParams params) {

                if (fileCallback != null) {
                    fileCallback.onReceiveValue(null);
                }

                fileCallback = callback;

                Intent intent = new Intent(Intent.ACTION_GET_CONTENT);
                intent.addCategory(Intent.CATEGORY_OPENABLE);
                intent.setType("image/*");

                try {
                    startActivityForResult(
                        Intent.createChooser(intent, "اختر صورة الفاتورة"),
                        FILE_REQUEST
                    );
                    return true;

                } catch (Exception e) {
                    fileCallback = null;
                    return false;
                }
            }
        });

        setContentView(web);
        web.loadUrl("file:///android_asset/index.html");
    }

    @Override
    protected void onActivityResult(
        int requestCode, int resultCode, Intent data) {

        super.onActivityResult(requestCode, resultCode, data);

        if (requestCode == FILE_REQUEST) {

            if (fileCallback == null) return;

            Uri[] results = null;

            if (resultCode == Activity.RESULT_OK && data != null) {
                Uri uri = data.getData();

                if (uri != null) {
                    results = new Uri[]{uri};
                }
            }

            fileCallback.onReceiveValue(results);
            fileCallback = null;
        }
    }

    @Override
    protected void onDestroy() {
        if (fileCallback != null) {
            fileCallback.onReceiveValue(null);
            fileCallback = null;
        }

        super.onDestroy();
    }

    public class AppBridge {

        private final Context context;

        AppBridge(Context c) {
            context = c.getApplicationContext();
        }

        @JavascriptInterface
        public void testNotification() {
            ReminderReceiver.showTestNotification(context);
        }

        @JavascriptInterface
        public void scheduleReminder(
            String id, String name, long expiryMillis) {

            schedule(id, name,
                expiryMillis - 30L * 24 * 60 * 60 * 1000, 30);

            schedule(id, name,
                expiryMillis - 7L * 24 * 60 * 60 * 1000, 7);
        }

        @JavascriptInterface
        public void cancelReminder(String id) {
            cancel(id, 30);
            cancel(id, 7);
        }

        private void schedule(
            String id, String name, long when, int days) {

            if (when <= System.currentTimeMillis()) return;

            Intent intent = new Intent(context, ReminderReceiver.class);
            intent.putExtra("name", name);
            intent.putExtra("days", days);
            intent.putExtra("id", id);

            int code = (id + "-" + days).hashCode() & 0x7fffffff;

            android.app.PendingIntent pi =
                android.app.PendingIntent.getBroadcast(
                    context,
                    code,
                    intent,
                    android.app.PendingIntent.FLAG_UPDATE_CURRENT |
                    (Build.VERSION.SDK_INT >= 23 ?
                    android.app.PendingIntent.FLAG_IMMUTABLE : 0)
                );

            android.app.AlarmManager am =
                (android.app.AlarmManager)
                context.getSystemService(Context.ALARM_SERVICE);

            if (am != null) {
                am.setAndAllowWhileIdle(
                    android.app.AlarmManager.RTC_WAKEUP,
                    when,
                    pi
                );
            }
        }

        private void cancel(String id, int days) {

            Intent intent = new Intent(context, ReminderReceiver.class);

            int code = (id + "-" + days).hashCode() & 0x7fffffff;

            android.app.PendingIntent pi =
                android.app.PendingIntent.getBroadcast(
                    context,
                    code,
                    intent,
                    android.app.PendingIntent.FLAG_NO_CREATE |
                    (Build.VERSION.SDK_INT >= 23 ?
                    android.app.PendingIntent.FLAG_IMMUTABLE : 0)
                );

            if (pi != null) {

                android.app.AlarmManager am =
                    (android.app.AlarmManager)
                    context.getSystemService(Context.ALARM_SERVICE);

                if (am != null) am.cancel(pi);

                pi.cancel();
            }
        }
    }
}
