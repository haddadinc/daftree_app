package com.hpp.daftree.utils;

import android.Manifest;
import android.app.Activity;
import android.app.AlertDialog;
import android.app.Application;
import android.app.NotificationChannel;
import android.app.NotificationManager;
import android.app.PendingIntent;
import android.content.Context;
import android.content.Intent;
import android.os.Build;
import android.util.Log;

import androidx.annotation.RequiresPermission;
import androidx.core.app.NotificationCompat;
import androidx.core.app.NotificationManagerCompat;
import androidx.lifecycle.ViewModelProvider;
import androidx.lifecycle.ViewModelStoreOwner;

import com.google.firebase.auth.FirebaseAuth;
import com.hpp.daftree.MainActivity;
import com.hpp.daftree.MainViewModel;
import com.hpp.daftree.R;

/**
 * NotificationHelper:
 * - يعرض ديالوج إذا كان التطبيق في المقدمة.
 * - يعرض إشعار إذا كان في الخلفية.
 * - يحدث القائمة الجانبية وواجهة المستخدم عبر MainViewModel LiveData.
 */
public class NotificationHelper {

    private static final String CHANNEL_GENERAL = "daftree_general";
    private static final String CHANNEL_IMPORTANT = "daftree_important";
    private static NotificationHelper instance;
    private final Application application;

    private NotificationHelper(Application app) {
        this.application = app;
        createChannels();
    }

    public static synchronized void init(Application app) {
        if (instance == null) {
            instance = new NotificationHelper(app);
        }
    }

    public static NotificationHelper get() {
        if (instance == null) {
            throw new IllegalStateException("NotificationHelper not initialized");
        }
        return instance;
    }

    private void createChannels() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            NotificationManager nm =
                    (NotificationManager) application.getSystemService(Context.NOTIFICATION_SERVICE);

            NotificationChannel general = new NotificationChannel(
                    CHANNEL_GENERAL,
                    application.getString(R.string.channel_general_name),
                    NotificationManager.IMPORTANCE_DEFAULT);
            general.setDescription(application.getString(R.string.channel_general_desc));

            NotificationChannel important = new NotificationChannel(
                    CHANNEL_IMPORTANT,
                    application.getString(R.string.channel_important_name),
                    NotificationManager.IMPORTANCE_HIGH);
            important.setDescription(application.getString(R.string.channel_important_desc));

            nm.createNotificationChannel(general);
            nm.createNotificationChannel(important);
        }
    }

    private PendingIntent getMainPendingIntent(String extraKey, String extraValue) {
        Intent intent = new Intent(application, MainActivity.class);
        intent.addFlags(Intent.FLAG_ACTIVITY_CLEAR_TOP | Intent.FLAG_ACTIVITY_SINGLE_TOP);
        if (extraKey != null) intent.putExtra(extraKey, extraValue);
        int flags = PendingIntent.FLAG_UPDATE_CURRENT |
                (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S ? PendingIntent.FLAG_MUTABLE : 0);
        return PendingIntent.getActivity(application, (int) System.currentTimeMillis(), intent, flags);
    }

    /**
     * عرض إشعار محلي بسيط.
     */
    @RequiresPermission(Manifest.permission.POST_NOTIFICATIONS)
    public void showLocalNotification(String title, String message, int id, boolean important) {
        String channel = important ? CHANNEL_IMPORTANT : CHANNEL_GENERAL;
        NotificationCompat.Builder builder = new NotificationCompat.Builder(application, channel)
                .setSmallIcon(R.drawable.ic_notification)
                .setContentTitle(title)
                .setContentText(message)
                .setAutoCancel(true)
                .setContentIntent(getMainPendingIntent("notif_click", message))
                .setPriority(important ?
                        NotificationCompat.PRIORITY_HIGH : NotificationCompat.PRIORITY_DEFAULT);
        NotificationManagerCompat.from(application).notify(id, builder.build());

        // تحديث القائمة الجانبية والواجهة
        refreshMainViewModel();
    }

    /**
     * عرض ديالوج أو إشعار حسب حالة التطبيق.
     */
    @RequiresPermission(Manifest.permission.POST_NOTIFICATIONS)
    public void showDialogOrNotification(Activity currentActivity,
                                         String title,
                                         String message,
                                         boolean important) {
        if (currentActivity != null && !currentActivity.isFinishing()) {
            currentActivity.runOnUiThread(() -> {
                try {
                    new AlertDialog.Builder(currentActivity)
                            .setTitle(title)
                            .setMessage(message)
                            .setPositiveButton(R.string.ok, (d, w) -> d.dismiss())
                            .show();
                } catch (Exception e) {
                    Log.e("NotificationHelper", "Dialog failed, fallback to notification", e);
                    showLocalNotification(title, message, (int) System.currentTimeMillis(), important);
                }
            });
        } else {
            showLocalNotification(title, message, (int) System.currentTimeMillis(), important);
        }
    }

    /**
     * تحديث بيانات الواجهة عبر MainViewModel LiveData.
     */
    private void refreshMainViewModel() {
        try {
            if (application instanceof ViewModelStoreOwner) {
                MainViewModel vm = new ViewModelProvider(
                        (ViewModelStoreOwner) application).get(MainViewModel.class);
                vm.refreshData();
            } else {
                // إذا لم يكن التطبيق ViewModelStoreOwner، أرسل Intent إلى MainActivity
                Intent intent = new Intent(application, MainActivity.class);
                intent.setAction("REFRESH_UI");
                PendingIntent.getActivity(application, 0, intent,
                        PendingIntent.FLAG_UPDATE_CURRENT |
                                (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S ?
                                        PendingIntent.FLAG_MUTABLE : 0));
            }
        } catch (Exception e) {
            Log.e("NotificationHelper", "Failed to refresh UI", e);
        }
    }
}
