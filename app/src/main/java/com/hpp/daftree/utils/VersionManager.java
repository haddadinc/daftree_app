package com.hpp.daftree.utils;

import android.content.Context;
import android.content.SharedPreferences;
import android.content.pm.PackageInfo;
import android.content.pm.PackageManager;
import android.os.Handler;
import android.os.Looper;
import android.util.Log;
import org.json.JSONObject;
import java.io.BufferedReader;
import java.io.InputStreamReader;
import java.net.HttpURLConnection;
import java.net.URL;
import java.util.Date;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import org.jsoup.Jsoup;
import org.jsoup.nodes.Document;
import org.jsoup.select.Elements;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

public class VersionManager {
    private static final String TAG = "VersionManager";
    private static final String PREFS_NAME = "app_version_prefs";
    private static final String KEY_LAST_VERSION_NAME = "last_version_name";
    private static final String KEY_LAST_VERSION_CODE = "last_version_code";
    private static final String KEY_FIRST_LAUNCH = "first_launch";
    private static final String KEY_UPDATE_SHOWN = "update_shown_";
    private static final String KEY_FirestoreUser_isAdded = "false";
    private static final String KEY_First_upgrade = "true";
    private static final String KEY_IGNORE_UPDATE_VERSION = "ignore_update_version";
    private static final String KEY_LAST_UPDATE_CHECK = "last_update_check";

    // ثوابت فحص التحديثات
    private static final String UPDATE_URL = "https://api.uptodown.com/api/v2/apps/com-hpp-daftree/versions";
    private static final long ONE_WEEK_MS = 7 * 24 * 60 * 60 * 1000; // أسبوع بالميلي ثانية

    private final Context context;
    private final SharedPreferences prefs;
    private final ExecutorService executorService;
    private final Handler mainHandler;

    public VersionManager(Context context) {
        this.context = context;
        this.prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE);
        this.executorService = Executors.newSingleThreadExecutor();
        this.mainHandler = new Handler(Looper.getMainLooper());

        // إذا كان أول تشغيل، احفظ الإصدار الحالي كإصدار سابق
        if (isFirstLaunch()) {
            saveCurrentVersion();
            markFirstLaunchComplete();
        }
    }

    // ========== واجهة فحص التحديثات ==========

    public interface UpdateListener {
        void onUpdateAvailable(String latestVersion, String changelog, String downloadUrl);
        void onNoUpdateAvailable();
        void onError(String error);
    }

    /**
     * فحص التحديثات من الإنترنت
     */
    public void checkForUpdate(UpdateListener listener, boolean manualCheck) {
        executorService.execute(() -> {
            try {
                UpdateInfo updateInfo = null;

                // 1) حاول أولاً استخدام الـ API (UPDATE_URL) لأنّه أفضل استقراراً
                try {
                    URL url = new URL(UPDATE_URL);
                    HttpURLConnection connection = (HttpURLConnection) url.openConnection();
                    connection.setRequestMethod("GET");
                    connection.setConnectTimeout(10000);
                    connection.setReadTimeout(10000);

                    int responseCode = connection.getResponseCode();
                    if (responseCode == HttpURLConnection.HTTP_OK) {
                        BufferedReader reader = new BufferedReader(new InputStreamReader(connection.getInputStream()));
                        StringBuilder sb = new StringBuilder();
                        String line;
                        while ((line = reader.readLine()) != null) sb.append(line);
                        reader.close();

                        // حاول تحويل رد الـ API إلى UpdateInfo
                        try {
                            UpdateInfo infoFromApi = parseUpdateInfo(sb.toString());
                            if (infoFromApi != null) {
                                updateInfo = infoFromApi;
                                Log.i(TAG, "Update info from API: " + updateInfo.getVersion());
                            } else {
                                Log.w(TAG, "API returned no usable update info.");
                            }
                        } catch (Exception ex) {
                            Log.w(TAG, "Failed parse API response, will fallback to scraping. " + ex.getMessage());
                        }
                    } else {
                        Log.w(TAG, "API HTTP code: " + responseCode);
                    }
                    connection.disconnect();
                } catch (Exception apiEx) {
                    Log.w(TAG, "API check failed, will fallback to scraping: " + apiEx.getMessage());
                }

                // 2) إذا لم نحصل على نتيجة من الـ API -> اعتمد على scraping لصفحة Uptodown
                if (updateInfo == null) {
                    try {
                        String appUrl = "https://com-hpp-daftree.ar.uptodown.com/android";
                        Document doc = Jsoup.connect(appUrl)
                                .userAgent("Mozilla/5.0 (Android) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/91.0")
                                .referrer("https://www.google.com")
                                .timeout(10000)
                                .get();

                        String latestVersion = null;
                        String changelog = "";
                        String pageText = doc.body() != null ? doc.body().text() : doc.text();

                        // محاولة أولى: عناصر لها نص مطابق لنمط الإصدارات (مثل "1.0.1")
                        Pattern exactVersionPattern = Pattern.compile("^\\d+(?:\\.\\d+){1,}$");
                        Elements all = doc.getAllElements();
                        for (org.jsoup.nodes.Element el : all) {
                            String own = el.ownText().trim();
                            if (!own.isEmpty()) {
                                Matcher m = exactVersionPattern.matcher(own);
                                if (m.matches()) {
                                    // اختيار أول عنصر نصي يطابق "رقم.رقم(.رقم...)"
                                    latestVersion = own;
                                    break;
                                }
                            }
                        }

                        // محاولة ثانية: البحث بالقرب من عنوان الصفحة (غالبًا يظهر الإصدار بعد العنوان)
                        if (latestVersion == null) {
                            String title = doc.select("h1").text();
                            int titleIdx = pageText.indexOf(title);
                            int endIdx = Math.min(pageText.length(), Math.max(1000, (titleIdx >= 0 ? titleIdx + 1000 : 1000)));
                            String area = titleIdx >= 0 ? pageText.substring(titleIdx, endIdx) : pageText.substring(0, endIdx);

                            Matcher m2 = Pattern.compile("\\b(\\d+\\.\\d+(?:\\.\\d+)*)\\b").matcher(area);
                            if (m2.find()) latestVersion = m2.group(1);
                        }

                        // محاولة ثالثة: بحث صريح عن جملة "أحدث نسخة" أو ما يماثلها
                        if (latestVersion == null) {
                            Matcher m3 = Pattern.compile("(?:أحدث نسخة|أحدث إصدار|Latest version|latest version|Version)\\D*(\\d+(?:\\.\\d+)+)", Pattern.CASE_INSENSITIVE)
                                    .matcher(pageText);
                            if (m3.find()) latestVersion = m3.group(1);
                        }

                        // استخراج changelog (إن وُجد بعناصر مألوفة)
                        org.jsoup.nodes.Element changelogEl = doc.selectFirst("div.changelog, .changelog, #whatsnew, .whats-new");
                        if (changelogEl != null) changelog = changelogEl.text();

                        if (latestVersion != null) {
                            updateInfo = new UpdateInfo(latestVersion, changelog, appUrl);
                            Log.i(TAG, "Scraped latestVersion=" + latestVersion);
                        } else {
                            Log.e(TAG, "Failed to extract latest version from Uptodown page; pageText snippet: " +
                                    (pageText.length() > 800 ? pageText.substring(0, 800) + "..." : pageText));
                        }
                    } catch (Exception scrapeEx) {
                        Log.e(TAG, "Scraping error: " + scrapeEx.getMessage(), scrapeEx);
                    }
                }

                // 3) إذا لا زلنا بلا نتيجة → أخبر المستمع أن هناك خطأ
                if (updateInfo == null) {
                    mainHandler.post(() -> listener.onError("Could not determine latest version (network or page structure)"));
                    return;
                }

                // 4) قارن الإصدارات وأعد النتائج عبر الـ listener على الـ UI thread
                String currentVersion = getCurrentVersionName();
                boolean newer = isNewVersionAvailable(currentVersion, updateInfo.getVersion());
                if (newer) {


                    if (manualCheck || shouldShowUpdate(updateInfo.getVersion())) {
                        UpdateInfo finalUpdateInfo = updateInfo;
                        mainHandler.post(() -> listener.onUpdateAvailable(finalUpdateInfo.getVersion(), finalUpdateInfo.getChangelog(), finalUpdateInfo.getDownloadUrl()));
                    } else {
                        mainHandler.post(listener::onNoUpdateAvailable);
                    }
                } else {
                    mainHandler.post(listener::onNoUpdateAvailable);
                }

            } catch (Exception e) {
                Log.e(TAG, "checkForUpdate error", e);
                mainHandler.post(() -> listener.onError("Network error or page structure changed"));
            }
        });
    }

    public void checkForUpdate2(UpdateListener listener) {
        executorService.execute(() -> {
            try {
                // رابط Uptodown الرسمي لتطبيقك
                String appUrl = "https://com-hpp-daftree.uptodown.com/android";

                // تحميل الصفحة باستخدام Jsoup
                org.jsoup.nodes.Document doc = org.jsoup.Jsoup.connect(appUrl)
                        .timeout(10000)
                        .get();

                // استخراج رقم الإصدار
                String latestVersion = doc.select("span.version").first().text().trim();

                String changelog;
                if (doc.select("div.changelog").first() != null) {
                    changelog = doc.select("div.changelog").first().text().trim();
                } else {
                    changelog = "";
                }

                String downloadUrl = appUrl; // رابط التحميل المباشر

                String currentVersion = getCurrentVersionName();

                // تحقق من وجود إصدار أحدث
                boolean isNewer = isNewVersionAvailable(currentVersion, latestVersion);

                if (isNewer) {
                    // تحقق مما إذا كان يجب عرض التحديث الآن
                    if (shouldShowUpdate(latestVersion)) {
                        mainHandler.post(() -> listener.onUpdateAvailable(latestVersion, changelog, downloadUrl));
                    } else {
                        mainHandler.post(listener::onNoUpdateAvailable);
                    }
                } else {
                    mainHandler.post(listener::onNoUpdateAvailable);
                }

            } catch (Exception e) {
                Log.e(TAG, "Error fetching version: " + e.getMessage());
                mainHandler.post(() -> listener.onError("Network error or page structure changed"));
            }
        });
    }

    public void checkForUpdate1(UpdateListener listener) {
        executorService.execute(() -> {
            try {
                URL url = new URL(UPDATE_URL);
                HttpURLConnection connection = (HttpURLConnection) url.openConnection();
                connection.setRequestMethod("GET");
                connection.setConnectTimeout(10000);
                connection.setReadTimeout(10000);

                int responseCode = connection.getResponseCode();
                if (responseCode == HttpURLConnection.HTTP_OK) {
                    BufferedReader reader = new BufferedReader(
                            new InputStreamReader(connection.getInputStream()));
                    StringBuilder response = new StringBuilder();
                    String line;
                    while ((line = reader.readLine()) != null) {
                        response.append(line);
                    }
                    reader.close();

                    UpdateInfo updateInfo = parseUpdateInfo(response.toString());
                    if (updateInfo != null) {
                        String currentVersion = getCurrentVersionName();
                        if (isNewVersionAvailable(currentVersion, updateInfo.getVersion())) {
                            if (shouldShowUpdate(updateInfo.getVersion())) {
                                mainHandler.post(() ->
                                        listener.onUpdateAvailable(
                                                updateInfo.getVersion(),
                                                updateInfo.getChangelog(),
                                                updateInfo.getDownloadUrl()
                                        )
                                );
                            } else {
                                mainHandler.post(listener::onNoUpdateAvailable);
                            }
                        } else {
                            mainHandler.post(listener::onNoUpdateAvailable);
                        }
                    } else {
                        mainHandler.post(() -> listener.onError("Failed to parse update info"));
                    }
                } else {
                    mainHandler.post(() -> listener.onError("HTTP error: " + responseCode));
                }
            } catch (Exception e) {
                Log.e(TAG, "Error checking update: " + e.getMessage());
                mainHandler.post(() -> listener.onError("Network error"));
            }
        });
    }

    /**
     * التحقق مما إذا كان يجب عرض التحديث
     */
    public boolean shouldShowUpdate(String latestVersion) {
        String ignoredVersion = prefs.getString(KEY_IGNORE_UPDATE_VERSION, "");
        if (ignoredVersion.equals(latestVersion)) {
            long lastCheck = prefs.getLong(KEY_LAST_UPDATE_CHECK, 0);
            long currentTime = new Date().getTime();

            // إذا مر أسبوع منذ آخر تجاهل، اعرض التحديث مرة أخرى
            return (currentTime - lastCheck) >= ONE_WEEK_MS;
        }

        return true;
    }

    /**
     * تعيين أن المستخدم تجاهل هذا الإصدار
     */
    public void setUpdateIgnored(String version) {
        SharedPreferences.Editor editor = prefs.edit();
        editor.putString(KEY_IGNORE_UPDATE_VERSION, version);
        editor.putLong(KEY_LAST_UPDATE_CHECK, new Date().getTime());
        editor.apply();
    }

    // ========== الدوال المساعدة لفحص التحديثات ==========

    private UpdateInfo parseUpdateInfo(String jsonResponse) {
        try {
            JSONObject jsonObject = new JSONObject(jsonResponse);
            JSONObject latestVersion = jsonObject.getJSONArray("data").getJSONObject(0);

            String version = latestVersion.getString("version");
            String changelog = latestVersion.optString("changelog", "");
            String downloadUrl = latestVersion.optString("download_url",
                    "https://com-hpp-daftree.ar.uptodown.com/android");

            return new UpdateInfo(version, changelog, downloadUrl);
        } catch (Exception e) {
            Log.e(TAG, "Error parsing update info: " + e.getMessage());
            return null;
        }
    }

    private boolean isNewVersionAvailable(String currentVersion, String latestVersion) {
        try {
            String[] currentParts = currentVersion.split("\\.");
            String[] latestParts = latestVersion.split("\\.");

            for (int i = 0; i < Math.max(currentParts.length, latestParts.length); i++) {
                int current = i < currentParts.length ? Integer.parseInt(currentParts[i]) : 0;
                int latest = i < latestParts.length ? Integer.parseInt(latestParts[i]) : 0;

                if (latest > current) return true;
                if (latest < current) return false;
            }
            return false;
        } catch (Exception e) {
            return !currentVersion.equals(latestVersion);
        }
    }

    // ========== الدوال الأصلية لـ VersionManager ==========

    public void saveCurrentVersion11() {
        int currentVersionCode = getCurrentVersionCode();
        String currentVersionName = getCurrentVersionName();

        prefs.edit()
                .putInt(KEY_LAST_VERSION_CODE, currentVersionCode)
                .putString(KEY_LAST_VERSION_NAME, currentVersionName)
                .apply();
    }

    public int getCurrentVersionCode() {
        try {
            PackageInfo pInfo = context.getPackageManager().getPackageInfo(context.getPackageName(), 0);
            return pInfo.versionCode;
        } catch (PackageManager.NameNotFoundException e) {
            e.printStackTrace();
            return 0;
        }
    }

    public String getVersionInfo() {
        return "الإصدار الحالي: " + getCurrentVersionName() +
                " (Build: " + getCurrentVersionCode() + ")" +
                "\nالإصدار السابق: " + getLastKnownVersionName()  +
                " (Build: " + getLastKnownVersionCode() + ")";
    }

    public String getCurrentVersionName() {
        try {
            PackageInfo pInfo = context.getPackageManager().getPackageInfo(context.getPackageName(), 0);
            return pInfo.versionName;
        } catch (PackageManager.NameNotFoundException e) {
            e.printStackTrace();
            return "1.0.1";
        }
    }

    public boolean isFirstLaunch() {
        return prefs.getBoolean(KEY_FIRST_LAUNCH, true);
    }

    public boolean isNewVersion() {
        int lastVersionCode = prefs.getInt(KEY_LAST_VERSION_CODE, -1);
        int currentVersionCode = getCurrentVersionCode();
        return ( currentVersionCode- lastVersionCode) > 0;
    }

    public boolean isNewVersion1() {
        int lastVersionCode = prefs.getInt(KEY_LAST_VERSION_CODE, -1);
        int currentVersionCode = getCurrentVersionCode();
        return currentVersionCode > lastVersionCode;
    }

    public boolean isUpdateShownForCurrentVersion() {
        String currentVersionCode = String.valueOf(getCurrentVersionCode());
        return prefs.getBoolean(KEY_UPDATE_SHOWN + currentVersionCode, false);
    }

    public boolean getFirestoreUser_isAdded() {
        return  (((getLastKnownVersionCode()) ==1) && prefs.getBoolean(KEY_First_upgrade, true));
    }

    public void setFirestoreUser_isAdded(boolean isAdded) {
        prefs.edit().putBoolean(KEY_FirestoreUser_isAdded, isAdded).apply();
    }

    public void setFirst_upgrade(boolean isUpgrade) {
        prefs.edit().putBoolean(KEY_First_upgrade, isUpgrade).apply();
    }

    public boolean first_upgrade() {
        return prefs.getBoolean(KEY_First_upgrade, true);
    }

    public void saveCurrentVersion() {
        String currentVersionCode = String.valueOf(getCurrentVersionCode());
        prefs.edit().putString(KEY_LAST_VERSION_NAME, currentVersionCode).apply();
    }

    public void markUpdateAsShown() {
        String currentVersionCode = String.valueOf(getCurrentVersionCode());
        prefs.edit().putBoolean(KEY_UPDATE_SHOWN + currentVersionCode, true).apply();
    }

    public void markFirstLaunchComplete() {
        prefs.edit().putBoolean(KEY_FIRST_LAUNCH, false).apply();
    }

    public String getLastKnownVersionName() {
        return prefs.getString(KEY_LAST_VERSION_NAME, "1.0.1");
    }

    public int getLastKnownVersionCode() {
        return prefs.getInt(KEY_LAST_VERSION_CODE, -1);
    }

    private int compareVersions(String version1, String version2) {
        String[] parts1 = version1.split("\\.");
        String[] parts2 = version2.split("\\.");

        int length = Math.max(parts1.length, parts2.length);
        for (int i = 0; i < length; i++) {
            int part1 = (i < parts1.length) ? Integer.parseInt(parts1[i]) : 0;
            int part2 = (i < parts2.length) ? Integer.parseInt(parts2[i]) : 0;

            if (part1 != part2) {
                return part1 - part2;
            }
        }
        return 0;
    }

    public int splitVersions(String version1) {
        String parts = version1.replace(".","");
        Log.e("VersionManager","parts : " + parts );
        return parts.isEmpty() ? 0 : Integer.parseInt(parts);
    }

    public boolean isMajorUpdate() {
        String lastVersionName = getLastKnownVersionName();
        String currentVersionName = getCurrentVersionName();

        String[] lastParts = lastVersionName.split("\\.");
        String[] currentParts = currentVersionName.split("\\.");

        if (lastParts.length > 0 && currentParts.length > 0) {
            int lastMajor = Integer.parseInt(lastParts[0]);
            int currentMajor = Integer.parseInt(currentParts[0]);
            return currentMajor > lastMajor;
        }
        return false;
    }

    public boolean isMinorUpdate() {
        String lastVersionName = String.valueOf(getLastKnownVersionCode());
        String currentVersionName = String.valueOf(getCurrentVersionCode());
        return compareVersions(currentVersionName, lastVersionName) > 0 && !isMajorUpdate();
    }

    public void clearVersionData() {
        prefs.edit().clear().apply();
    }

    /**
     * إغلاق الـ ExecutorService عند عدم الحاجة
     */
    public void shutdown() {
        if (executorService != null && !executorService.isShutdown()) {
            executorService.shutdown();
        }
    }

    // ========== الصنف الداخلي لتخزين معلومات التحديث ==========

    private static class UpdateInfo {
        private String version;
        private String changelog;
        private String downloadUrl;

        public UpdateInfo(String version, String changelog, String downloadUrl) {
            this.version = version;
            this.changelog = changelog;
            this.downloadUrl = downloadUrl;
        }

        public String getVersion() { return version; }
        public String getChangelog() { return changelog; }
        public String getDownloadUrl() { return downloadUrl; }
    }
}