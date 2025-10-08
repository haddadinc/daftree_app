package com.hpp.daftree.ui;

import android.content.Context;
import android.content.res.Configuration;
import android.content.res.Resources;
import android.os.Build;
import android.os.Bundle;

import androidx.annotation.Nullable;
import androidx.appcompat.app.AppCompatActivity;

import java.util.Locale;

import android.text.TextUtils;
import android.view.View;

import com.hpp.daftree.helpers.PreferenceHelper;

public abstract class BaseActivity extends AppCompatActivity {

    // متغير ثابت يمكن استدعاؤه في التقارير
    public static boolean isRtl = true;

    @Override
    protected void attachBaseContext(Context newBase) {
        String lang = PreferenceHelper.getLanguage(newBase); // تأكد من وجود PreferenceHelper
        Locale locale = new Locale(lang);
        Locale.setDefault(locale);

        // بناء نسخة من التهيئة مع اللغة والاتجاه
        Configuration config = new Configuration(newBase.getResources().getConfiguration());
        config.setLocale(locale);
        config.setLayoutDirection(locale);

        Context localizedContext = newBase;
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.JELLY_BEAN_MR1) {
            // الطريقة الصحيحة: createConfigurationContext موجود على Context (API 17+)
            localizedContext = newBase.createConfigurationContext(config);
        } else {
            // fallback للأجهزة القديمة (ملاحظة: updateConfiguration مُلغاة ولكنها لازمة للأجهزة القديمة)
            Resources res = newBase.getResources();
            res.updateConfiguration(config, res.getDisplayMetrics());
            localizedContext = newBase;
        }

        super.attachBaseContext(localizedContext);
    }

    @Override
    protected void onCreate(@Nullable Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        applyLayoutDirection();
    }

    private void applyLayoutDirection() {
        String lang = PreferenceHelper.getLanguage(this);
        Locale locale = new Locale(lang);
        int layoutDir = TextUtils.getLayoutDirectionFromLocale(locale);
        isRtl = (layoutDir == View.LAYOUT_DIRECTION_RTL);

        // تطبيق اتجاه الواجهة
        getWindow().getDecorView().setLayoutDirection(
                isRtl ? View.LAYOUT_DIRECTION_RTL : View.LAYOUT_DIRECTION_LTR
        );
    }
}
