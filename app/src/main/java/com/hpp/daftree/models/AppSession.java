package com.hpp.daftree.models;

import android.content.Context;

import com.hpp.daftree.utils.SecureLicenseManager;

public class AppSession {

    public static boolean isGuest = false;
    private static boolean initialized = false;

    private AppSession() {
        // منع إنشاء كائن من الكلاس
    }

    // ✅ دالة تهيئة تستدعى مرة واحدة فقط (مثلاً في MainActivity أو Application)
    public static void init(Context context) {
        if (!initialized) {
            isGuest = SecureLicenseManager.getInstance(context).isGuest();
            initialized = true;
        }
    }

    // ✅ دالة للحصول على الحالة
    public static boolean isGuest() {
        return isGuest;
    }

    // ✅ دالة لتحديث القيمة (في حال تغيّرت أثناء التشغيل)
    public static void setGuest(boolean guest) {
        isGuest = guest;
    }
}
