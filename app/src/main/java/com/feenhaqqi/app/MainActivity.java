package com.feenhaqqi.app;

import android.Manifest;
import android.app.Activity;
import android.content.Intent;
import android.content.pm.PackageManager;
import android.os.Build;
import android.os.Bundle;
import android.webkit.JavascriptInterface;
import android.webkit.WebSettings;
import android.webkit.WebView;
import android.widget.LinearLayout;
import android.app.AlarmManager;
import android.app.PendingIntent;
import android.content.Context;

import com.google.android.libraries.ads.mobile.sdk.MobileAds;
import com.google.android.libraries.ads.mobile.sdk.initialization.InitializationConfig;
import com.google.android.libraries.ads.mobile.sdk.banner.AdView;
import com.google.android.libraries.ads.mobile.sdk.banner.AdSize;
import com.google.android.libraries.ads.mobile.sdk.banner.BannerAd;
import com.google.android.libraries.ads.mobile.sdk.banner.BannerAdRequest;
import com.google.android.libraries.ads.mobile.sdk.common.AdLoadCallback;
import com.google.android.libraries.ads.mobile.sdk.common.LoadAdError;

import org.json.JSONArray;
import org.json.JSONObject;

public class MainActivity extends Activity {

    private WebView web;
    private AdView adView;
    private LinearLayout mainLayout;

    private static final String APP_ID =
        "ca-app-pub-3798949649222954~9741676801";

    // معرف إعلان تجريبي من Google للاختبار فقط
    private static final String TEST_BANNER_ID =
        "ca-app-pub-3940256099942544/9214589741";

    @Override
    public void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);

        NotificationHelper.createChannel(this);

        if (Build.VERSION.SDK_INT >= 33 &&
            checkSelfPermission(Manifest.permission.POST_NOTIFICATIONS)
            != PackageManager.PERMISSION_GRANTED) {

            requestPermissions(
                new String[]{Manifest.permission.POST_NOTIFICATIONS},
                101
            );
        }

        mainLayout = new LinearLayout(this);
        mainLayout.setOrientation(LinearLayout.VERTICAL);

        web = new WebView(this);

        WebSettings settings = web.getSettings();
        settings.setJavaScriptEnabled(true);
        settings.setDomStorageEnabled(true);

        web.addJavascriptInterface(
            new AppBridge(this),
            "AndroidApp"
        );

        mainLayout.addView(
            web,
            new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT,
                0,
                1
            )
        );

        setContentView(mainLayout);

        web.loadUrl("file:///android_asset/index.html");

        // تهيئة مكتبة الإعلانات في خيط خلفي
        new Thread(() -> {
            MobileAds.initialize(
                this,
                new InitializationConfig.Builder(APP_ID).build(),
                initializationStatus ->
                    runOnUiThread(this::loadBanner)
            );
        }).start();
    }

    private void loadBanner() {
        if (isFinishing()) return;

        adView = new AdView(this);

        int width = (int) (
            getResources().getDisplayMetrics().widthPixels /
            getResources().getDisplayMetrics().density
        );

        AdSize adSize =
            AdSize.getLargeAnchoredAdaptiveBannerAdSize(this, width);

        BannerAdRequest request =
            new BannerAdRequest.Builder(TEST_BANNER_ID, adSize).build();

        mainLayout.addView(
            adView,
            new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT,
                LinearLayout.LayoutParams.WRAP_CONTENT
            )
        );

        adView.loadAd(
            request,
            new AdLoadCallback<BannerAd>() {
                @Override
                public void onAdLoaded(BannerAd bannerAd) {
                    // تم تحميل الإعلان
                }

                @Override
                public void onAdFailedToLoad(LoadAdError error) {
                    // فشل تحميل الإعلان
                }
            }
        );
    }

    @Override
    protected void onDestroy() {
        if (adView != null) {
            adView.destroy();
            adView = null;
        }

        if (web != null) {
            web.destroy();
            web = null;
        }

        super.onDestroy();
    }

    public class AppBridge {
        private final Context context;

        AppBridge(Context c) {
            context = c.getApplicationContext();
        }

        @JavascriptInterface
        public void scheduleReminder(
            String id,
            String name,
            long expiryMillis
        ) {
            schedule(
                id,
                name,
                expiryMillis - 30L * 24 * 60 * 60 * 1000,
                30
            );

            schedule(
                id,
                name,
                expiryMillis - 7L * 24 * 60 * 60 * 1000,
                7
            );
        }

        @JavascriptInterface
        public void cancelReminder(String id) {
            cancel(id, 30);
            cancel(id, 7);
        }

        private void schedule(
            String id,
            String name,
            long when,
            int daysBefore
        ) {
            if (when <= System.currentTimeMillis()) return;

            Intent intent =
                new Intent(context, ReminderReceiver.class);

            intent.putExtra("name", name);
            intent.putExtra("days", daysBefore);
            intent.putExtra("id", id);

            int requestCode =
                (id + "-" + daysBefore).hashCode() & 0x7fffffff;

            PendingIntent pi = PendingIntent.getBroadcast(
                context,
                requestCode,
                intent,
                PendingIntent.FLAG_UPDATE_CURRENT |
                (Build.VERSION.SDK_INT >= 23
                    ? PendingIntent.FLAG_IMMUTABLE : 0)
            );

            AlarmManager am =
                (AlarmManager) context.getSystemService(
                    Context.ALARM_SERVICE
                );

            if (am != null) {
                am.setAndAllowWhileIdle(
                    AlarmManager.RTC_WAKEUP,
                    when,
                    pi
                );
            }
        }

        private void cancel(String id, int daysBefore) {
            Intent intent =
                new Intent(context, ReminderReceiver.class);

            int requestCode =
                (id + "-" + daysBefore).hashCode() & 0x7fffffff;

            PendingIntent pi = PendingIntent.getBroadcast(
                context,
                requestCode,
                intent,
                PendingIntent.FLAG_NO_CREATE |
                (Build.VERSION.SDK_INT >= 23
                    ? PendingIntent.FLAG_IMMUTABLE : 0)
            );

            if (pi != null) {
                AlarmManager am =
                    (AlarmManager) context.getSystemService(
                        Context.ALARM_SERVICE
                    );

                if (am != null) am.cancel(pi);
                pi.cancel();
            }
        }
    }
}
