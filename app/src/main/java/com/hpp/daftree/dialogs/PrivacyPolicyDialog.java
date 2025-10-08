package com.hpp.daftree.dialogs; // يمكنك وضعه في مجلد dialogs للتنظيم

import android.app.Dialog;
import android.content.Context;
import android.content.SharedPreferences;
import android.graphics.Bitmap;
import android.graphics.BitmapFactory;
import android.os.Build;
import android.os.Bundle;
import android.text.Html;
import android.util.Base64;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.webkit.WebChromeClient;
import android.webkit.WebSettings;
import android.webkit.WebView;
import android.webkit.WebViewClient;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.fragment.app.DialogFragment;
import androidx.multidex.BuildConfig;

import com.hpp.daftree.R;

import java.io.ByteArrayOutputStream;

public class PrivacyPolicyDialog extends Dialog {

    private static final String PREFS_NAME = "UpdatePrefs";
    private static final String KEY_LAST_VERSION = "last_version";

    public PrivacyPolicyDialog(@NonNull Context context) {
        super(context, R.style.FullScreenDialog);
    }

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);

        // تعيين محتوى الديالوج
        setContentView(R.layout.dialog_update);

        // جلب النص من strings.xml وعرضه
//        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.N) {
//            binding.tvPrivacyPolicy.setText(Html.fromHtml(getString(R.string.privacy_policy_text), Html.FROM_HTML_MODE_COMPACT));
//        } else {
//            binding.tvPrivacyPolicy.setText(Html.fromHtml(getString(R.string.privacy_policy_text)));
//        }

        // مستمع لزر الإغلاق
//        binding.toolbarPrivacy.setNavigationOnClickListener(v -> dismiss());
        WebView webView = findViewById(R.id.update_webview);

        setupWebView(webView);
        WebSettings webSettings = webView.getSettings();
        webSettings.setJavaScriptEnabled(true);
        webSettings.setBuiltInZoomControls(true);
        webSettings.setDisplayZoomControls(false);
        webSettings.setSupportZoom(true);
        webSettings.setUseWideViewPort(true);
        webSettings.setLoadWithOverviewMode(true);
        // تحميل صفحة التحديثات
        webView.loadUrl("file:///android_asset/privacy.html");
    }
    private void setupWebView(WebView webView) {
        webView.getSettings().setJavaScriptEnabled(true);
        webView.getSettings().setDomStorageEnabled(true);

        // تحميل صفحة التحديثات من الـ assets
        webView.setWebViewClient(new WebViewClient() {
            @Override
            public void onPageStarted(WebView view, String url, Bitmap favicon) {
                super.onPageStarted(view, url, favicon);
            }

            @Override
            public void onPageFinished(WebView view, String url) {
                super.onPageFinished(view, url);
            }
        });
        try {
            Bitmap icon = BitmapFactory.decodeResource(getContext().getResources(), R.mipmap.ic_launcher);
            ByteArrayOutputStream byteArrayOutputStream = new ByteArrayOutputStream();
            icon.compress(Bitmap.CompressFormat.PNG, 100, byteArrayOutputStream);
            byte[] byteArray = byteArrayOutputStream.toByteArray();
            String iconBase64 = Base64.encodeToString(byteArray, Base64.DEFAULT);

            webView.loadUrl("javascript:setAppIcon('data:image/png;base64," + iconBase64 + "')");
        } catch (Exception e) {
            e.printStackTrace();
        }
        // تمكين JavaScript للتواصل مع التطبيق
        webView.addJavascriptInterface(new PrivacyPolicyDialog.WebAppInterface(), "android");

        webView.setWebChromeClient(new WebChromeClient());
    }

    private void setupWebView1(WebView webView) {
        webView.getSettings().setJavaScriptEnabled(true);
        webView.getSettings().setDomStorageEnabled(true);

        // تحميل صفحة التحديثات من الـ assets
        webView.setWebViewClient(new WebViewClient() {
            @Override
            public void onPageStarted(WebView view, String url, Bitmap favicon) {
                super.onPageStarted(view, url, favicon);
            }

            @Override
            public void onPageFinished(WebView view, String url) {
                super.onPageFinished(view, url);
            }
        });

        // تمكين JavaScript للتواصل مع التطبيق
        webView.addJavascriptInterface(new PrivacyPolicyDialog.WebAppInterface(), "android");

        webView.setWebChromeClient(new WebChromeClient());
    }

    // للتحقق إذا كان يجب عرض الديالوج
    public static boolean shouldShowUpdate(Context context) {
        SharedPreferences prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE);
        int lastVersion = prefs.getInt(KEY_LAST_VERSION, 0);
        int currentVersion = BuildConfig.VERSION_CODE;

        return currentVersion > lastVersion;
    }

    // لتسجيل أن التحديث قد تم عرضه
    public void markUpdateAsShown() {
        SharedPreferences prefs = getContext().getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE);
        prefs.edit().putInt(KEY_LAST_VERSION, BuildConfig.VERSION_CODE).apply();
    }

    // واجهة للتواصل بين JavaScript والتطبيق

    public class WebAppInterface {
        @android.webkit.JavascriptInterface
        public void closePrivacyDialog() {
            dismiss();
            markUpdateAsShown();
        }
    }
    @Override
    public void dismiss() {
        markUpdateAsShown();
        super.dismiss();
    }
}