package com.hpp.daftree.syncmanagers;

import static com.hpp.daftree.models.AppSession.isGuest;

import android.content.Context;
import android.database.Cursor;
import android.database.sqlite.SQLiteDatabase;
import android.net.Uri;
import android.os.Handler;
import android.os.Looper;
import android.util.Log;

import com.google.firebase.auth.FirebaseAuth;
import com.hpp.daftree.MyApplication;
import com.hpp.daftree.R;
import com.hpp.daftree.UUIDGenerator;
import com.hpp.daftree.database.AppDatabase;
import com.hpp.daftree.database.Account;
import com.hpp.daftree.database.AccountType;
import com.hpp.daftree.database.Currency;
import com.hpp.daftree.database.Transaction;
import com.hpp.daftree.models.AppSession;
import com.hpp.daftree.utils.SecureLicenseManager;

import java.io.File;
import java.io.FileOutputStream;
import java.io.InputStream;
import java.text.ParseException;
import java.text.SimpleDateFormat;
import java.util.Date;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.stream.Collectors;

public class RestoreHelper {
    private static final String TAG = "RestoreHelper";

    private enum SourceType {SOURCE_ONE, SOURCE_TWO, SOURCE_THREE, SOURCE_FOUR, SOURCE_FIVE, UNKNOWN}

    public interface RestoreListener {
        void onRestoreSuccess(int accountsImported, int transactionsImported);

        void onRestoreError(String error);
    }

    private final Context context;
    private final AppDatabase appDb;
    private final ExecutorService executor = Executors.newSingleThreadExecutor();
    private final Handler handler = new Handler(Looper.getMainLooper());
    private String currentUserId;

    private  boolean isGuest = false;
    private final String guestUID ;
    public RestoreHelper(Context context) {
        this.context = context;
        this.appDb = AppDatabase.getDatabase(context);
        this.currentUserId = FirebaseAuth.getInstance().getCurrentUser() != null
                ? FirebaseAuth.getInstance().getCurrentUser().getUid() : null;
//        isGuest = SecureLicenseManager.getInstance(context).isGuest();
        isGuest= AppSession.isGuest;
        guestUID = SecureLicenseManager.getInstance(context).guestUID();
    }

    public void importDatabase(Uri sourceUri, RestoreListener listener) {
        executor.execute(() -> {
            SQLiteDatabase oldDb = null;
            File tempDbFile = null;
            try {
                tempDbFile = copyUriToTempFile(sourceUri);
                oldDb = SQLiteDatabase.openDatabase(tempDbFile.getPath(), null, SQLiteDatabase.OPEN_READONLY);
                SourceType type = detectSourceType(oldDb);
                if (type == SourceType.UNKNOWN) {
                    throw new Exception("مصدر البيانات غير معروف أو غير مدعوم.");
                }

                final int[] counts = performImport(oldDb, type);
//                handler.post(() -> listener.onRestoreSuccess(counts[0], counts[1]));
                // **توجيه عملية الاستيراد بناءً على النوع**
//                final int[] counts;
//                if (type == SourceType.SOURCE_FOUR) {
//                    counts = performImportForSourceFour(oldDb);
//                } else {
//                    counts = performImport(oldDb, type);
//                }

                handler.post(() -> listener.onRestoreSuccess(counts[0], counts[1]));

            } catch (Exception e) {
                Log.e(TAG, "Import failed", e);
                handler.post(() -> listener.onRestoreError("فشل الاستيراد: " + e.getMessage()));
            } finally {
                if (oldDb != null) oldDb.close();
                if (tempDbFile != null) tempDbFile.delete();
            }
        });
    }

    /**
     * دالة جديدة ومخصصة لاستيراد النسخة الاحتياطية من التطبيق (المصدر الرابع).
     */
    private int[] performImport(SQLiteDatabase oldDb, SourceType type) {
        final int[] counts = {0, 0}; // [accounts, transactions]
        final int[] accountsImported = {0};
        final int[] transactionsImported = {0};
        appDb.runInTransaction(() -> {
            Map<Integer, String> currencyMap = loadAndMapCurrencies(oldDb, type);
            // **التعديل الأول**: استدعاء الدالة الجديدة التي تربط اسم النوع بالـ firestoreId الجديد
            Map<String, String> accountTypeNameToFirestoreIdMap = loadAndMapAccountTypes(oldDb, type);
            Map<Integer, String> accountTypeNameMap= appDb.accountTypeDao().getAllAccountTypesBlockingRestore()
                    .stream()
                    .collect(Collectors.toMap(accountType -> accountType.id, accountType -> accountType.getName()));
            // **التعديل الثاني**: تمرير الخريطة الجديدة إلى دالة استيراد الحسابات
            Map<Integer, Integer> accountIdMap = importAndMapAccounts(oldDb, type, accountTypeNameToFirestoreIdMap, accountsImported,accountTypeNameMap);
            Map<String, Integer> currencyNameToIdMap = appDb.currencyDao().getAllCurrenciesBlocking()
                    .stream()
                    .collect(Collectors.toMap(c -> c.name, c -> c.id));
            importTransactions(oldDb, type, accountIdMap, currencyMap, transactionsImported, currencyNameToIdMap);

//            Map<String, Integer> currencyNameToIdMap = appDb.currencyDao().getAllCurrenciesBlocking()
//                    .stream()
//                    .collect(Collectors.toMap(c -> c.name, c -> c.id, (v1, v2) -> v1)); // Handle duplicates

        });
        return new int[]{accountsImported[0], transactionsImported[0]};

    }

    private Map<Integer, String> loadAndMapAccountTypesName(SQLiteDatabase oldDb, SourceType type) {
        Map<Integer, String> accountTypeNameMap = new HashMap<>();
        if (type == SourceType.SOURCE_TWO) return accountTypeNameMap;

        String query;
        if (type == SourceType.SOURCE_FOUR) {
            query = "SELECT id, name FROM `account_types` ORDER By id ASC";

        } else if (type == SourceType.SOURCE_THREE) {
            query = "SELECT ctgry_no, ctgry_name FROM `gategory_tbl` ORDER By ctgry_no ASC";
        } else { // SOURCE_ONE
            query = "SELECT ID, name FROM `groups` ORDER By ID ASC";
        }

        List<String> existingTypeNames = appDb.accountTypeDao().getAllAccountTypeNames();
        Set<String> existingNamesSet = new HashSet<>(existingTypeNames);

        try (Cursor c = oldDb.rawQuery(query, null)) {
            while (c.moveToNext()) {
                int id = c.getInt(0);
                String originalName = c.getString(1).replaceAll("\\s+", " ").trim();
                if (type == SourceType.SOURCE_FOUR) {
                    String accountTypeName = c.getString(c.getColumnIndexOrThrow("name"));
                    // String firestoreId = c.getString(c.getColumnIndexOrThrow("firestoreId"));
//                    String ownerUID = c.getString(c.getColumnIndexOrThrow("ownerUID"));
                    if (appDb.accountTypeDao().getAccountTypeByNameRestore(accountTypeName))
                        continue;
                }
                // **منطق الدمج الذكي للتعامل مع "ال" التعريف**
                String nameToCheck = originalName;
                if (originalName.startsWith("ال")) {
                    nameToCheck = originalName.substring(2);
                }

                String matchedExistingName = null;
                for (String existingName : existingNamesSet) {
                    if (existingName.equalsIgnoreCase(nameToCheck) || existingName.equalsIgnoreCase(originalName)) {
                        matchedExistingName = existingName;
                        break;
                    }
                }

                if (matchedExistingName != null) {
                    // تم العثور على تطابق، استخدم الاسم الموجود
                    accountTypeNameMap.put(id, matchedExistingName);
                } else {
                    // لم يتم العثور على تطابق، أضف التصنيف الجديد باسمه الكامل
                    Log.d(TAG, "New account type found, adding: " + originalName);
                    AccountType newType = new AccountType(originalName.replaceAll("\\s+", " ").trim());
                    newType.setOwnerUID(currentUserId);
                    newType.setFirestoreId(UUIDGenerator.generateSequentialUUID());
                    newType.setSyncStatus("NEW");
                    newType.setLastModified(System.currentTimeMillis());
                    newType.setDefault(false);
                    appDb.accountTypeDao().insert(newType);
                    existingNamesSet.add(originalName);
                    accountTypeNameMap.put(id, originalName);
                }
            }
        }
        return accountTypeNameMap;
    }

    private SourceType detectSourceType(SQLiteDatabase db) {

        boolean isSourceFive = tableExists(db, "accounts") &&
                tableExists(db, "tableNotifications");
        if (isSourceFive) {
            Log.d(TAG, "Detected Source Type 5 (App Backup)");
            return SourceType.SOURCE_FIVE;
        }
        boolean isSourceFour = tableExists(db, "accounts") &&
                tableExists(db, "transactions") &&
                tableExists(db, "currencies") &&
                tableExists(db, "account_types") &&
                tableExists(db, "user_profile");
        if (isSourceFour) {
            Log.d(TAG, "Detected Source Type 4 (App Backup)");
            return SourceType.SOURCE_FOUR;
        }


        if (tableExists(db, "accounts_tbl") && tableExists(db, "details_tbl")) {
            Log.d(TAG, "Detected Source Type 3");
            return SourceType.SOURCE_THREE;
        }

        if (tableExists(db, "transactions")) {
            try (Cursor c = db.rawQuery("SELECT * FROM transactions LIMIT 1", null)) {
                boolean hasParam2 = c.getColumnIndex("param2") != -1;
                boolean hasCurrId = c.getColumnIndex("curr_id") != -1;

                // القاعدة الأولى تتميز بوجود كلا العمودين
                if (hasParam2 && hasCurrId) {
                    Log.d(TAG, "Detected Source Type 1");
                    return SourceType.SOURCE_ONE;
                }
                // القاعدة الثانية لا تحتوي على curr_id
                if (!hasCurrId) {
                    Log.d(TAG, "Detected Source Type 2");
                    return SourceType.SOURCE_TWO;
                }
            }
        }
        return SourceType.UNKNOWN;
    }

    private int[] performImport1(SQLiteDatabase oldDb, SourceType type) {
        final int[] accountsImported = {0};
        final int[] transactionsImported = {0};
//        appDb.runInTransaction(() -> {
//            Map<Integer, String> currencyMap = loadAndMapCurrencies(oldDb, type);
//            Map<Integer, String> accountTypeMap = loadAndMapAccountTypes(oldDb, type);
//            Map<Integer, Integer> accountIdMap = importAndMapAccounts(oldDb, type, accountTypeMap, accountsImported);
//            Map<String, Integer> currencyNameToIdMap = appDb.currencyDao().getAllCurrenciesBlocking()
//                    .stream()
//                    .collect(Collectors.toMap(c -> c.name, c -> c.id));
//            importTransactions(oldDb, type, accountIdMap, currencyMap, transactionsImported,currencyNameToIdMap);
//        });

        return new int[]{accountsImported[0], transactionsImported[0]};
    }

    // --- **هنا التعديلات الجوهرية** ---


  private Map<Integer, String> loadAndMapCurrencies(SQLiteDatabase oldDb, SourceType type) {
        Map<Integer, String> currencyMap = new HashMap<>();
        String query;

        // تحديد الجدول الصحيح لكل نوع قاعدة بيانات
        switch (type) {
            case SOURCE_FIVE:
                query = "SELECT _id, name FROM `currency` ORDER By _id  ASC";
                break;
            case SOURCE_FOUR:
                query = "SELECT id, name FROM `currencies` ORDER By id  ASC";
                break;
            case SOURCE_THREE:
                query = "SELECT c_id, c_name FROM `Currency_tbl` ORDER By c_id  ASC";
                break;
            case SOURCE_ONE:
                query = "SELECT ID, name FROM `currency` ORDER By ID  ASC";
                break;
            case SOURCE_TWO:
                query = "SELECT ID, name FROM `groups` ORDER By ID  ASC";
                break;
            default:
                return currencyMap;
        }

        // جلب جميع العملات الموجودة محلياً
        List<Currency> existingCurrencies = appDb.currencyDao().getAllCurrency();

        Map<String, Currency> existingCurrencyMap = new HashMap<>();
        Set<String> existingNamesSet = new HashSet<>();

        for (Currency currency : existingCurrencies) {
            existingCurrencyMap.put(currency.getName().toLowerCase(), currency);
            existingNamesSet.add(currency.getName());
        }

        // قائمة الكلمات الرئيسية للعملات المتشابهة
        Map<String, String[]> currencyKeywords = new HashMap<>();
        currencyKeywords.put("دولار", new String[]{"دولار", "دولار أمريكي", "دولار امريكي", "أمريكي", "امريكي"});
        currencyKeywords.put("ريال", new String[]{"ريال", "ريال سعودي", "سعودي", "ريال سعودي", "ريال عماني", "عماني"});
        currencyKeywords.put("يورو", new String[]{"يورو", "يورو أوروبي",  "يورو اوروبي", "أوروبي", "اوروبي"});
        currencyKeywords.put("درهم", new String[]{"درهم", "درهم إماراتي", "إماراتي","درهم اماراتي", "اماراتي"});
        currencyKeywords.put("دينار", new String[]{"دينار", "دينار كويتي", "دينار بحريني", "كويتي", "بحريني"});
        currencyKeywords.put("جنيه", new String[]{"جنيه", "جنيه مصري", "جنية مصري", "جنيه استرليني", "جنية استرليني"});
        currencyKeywords.put("جنية", new String[]{"جنية", "جنيه مصري", "جنية مصري", "جنيه استرليني", "جنية استرليني"});

        try (Cursor c = oldDb.rawQuery(query, null)) {
            while (c.moveToNext()) {
                int id = c.getInt(0);
                String name = c.getString(1).replaceAll("\\s+", " ").trim();

                // معالجة الأسماء الخاصة
                if (name.equals(context.getString(R.string.account_type_general))) {
                    name = context.getString(R.string.local_currency);
                }
                if (name.equals(context.getString(R.string.local_currency))) {
                    String localCurrencyName = appDb.currencyDao().getFirstCurrencyById();
                    if (localCurrencyName != null && !localCurrencyName.isEmpty()) {
                        name = localCurrencyName;
                    } else {
                        name = MyApplication.defaultCurrencyName;
                    }
                }
                if (name == null) {
                    name = MyApplication.defaultCurrencyName;
                }

                // البحث عن عملة مطابقة جزئياً
                Currency matchedCurrency = findMatchingCurrency(name, existingCurrencyMap, currencyKeywords);
                if(isGuest) {
                    currentUserId = guestUID;
                }
                if (matchedCurrency != null) {
                    // تم العثور على عملة مطابقة
                    String matchedName = matchedCurrency.getName();

                    // التحقق إذا كان اسم العملة المستوردة أكثر دقة وتفصيلاً
                    if (isMoreDetailedName(name, matchedName)) {
                        // تحديث اسم العملة المخزنة إلى الاسم الأكثر تفصيلاً
                        Log.d(TAG, "Updating currency name from '" + matchedName + "' to '" + name + "'");
                        matchedCurrency.setName(name);
                        matchedCurrency.setLastModified(System.currentTimeMillis());
                        matchedCurrency.setSyncStatus("EDITED");
                        appDb.currencyDao().update(matchedCurrency);

                        // تحديث الخريطة والمجموعة
                        existingCurrencyMap.remove(matchedName.toLowerCase());
                        existingCurrencyMap.put(name.toLowerCase(), matchedCurrency);
                        existingNamesSet.remove(matchedName);
                        existingNamesSet.add(name);

                        currencyMap.put(id, name);
                    } else {
                        // استخدام الاسم الموجود (قد يكون أكثر دقة أو متساوياً)
                        currencyMap.put(id, matchedName);
                    }
                } else {
                    // لا توجد عملة مطابقة، إضافة العملة الجديدة
                    currencyMap.put(id, name);

                    if (!existingNamesSet.contains(name)) {
                        Log.d(TAG, "New currency found, adding to local DB: " + name);
                        Currency newCurrency = new Currency(name);
                        newCurrency.setOwnerUID(currentUserId);
                        newCurrency.setFirestoreId(UUIDGenerator.generateSequentialUUID());
                        newCurrency.setSyncStatus("NEW");
                        newCurrency.setLastModified(System.currentTimeMillis());
                        newCurrency.setDefault(false);

                        try {
                            appDb.currencyDao().insert(newCurrency);
                            existingCurrencyMap.put(name.toLowerCase(), newCurrency);
                            existingNamesSet.add(name);
                            Log.d(TAG, "Currency added successfully: " + name);
                        } catch (Exception e) {
                            Log.e(TAG, "Failed to add currency: " + name, e);
                        }
                    }
                }
            }
        } catch (Exception e) {
            Log.e(TAG, "Error loading currencies from backup", e);
        }

        return currencyMap;
    }

    /**
     * البحث عن عملة مطابقة جزئياً بناءً على الكلمات الرئيسية
     */
    private Currency findMatchingCurrency(String importedName, Map<String, Currency> existingCurrencyMap, Map<String, String[]> currencyKeywords) {
        String importedNameLower = importedName.toLowerCase();

        // البحث المباشر أولاً
        if (existingCurrencyMap.containsKey(importedNameLower)) {
            return existingCurrencyMap.get(importedNameLower);
        }

        // البحث باستخدام الكلمات الرئيسية
        for (Map.Entry<String, String[]> entry : currencyKeywords.entrySet()) {
            String mainKeyword = entry.getKey();
            String[] relatedKeywords = entry.getValue();

            // التحقق إذا كان اسم العملة المستوردة يحتوي على أي من الكلمات الرئيسية
            boolean importedContainsKeyword = false;
            for (String keyword : relatedKeywords) {
                if (importedNameLower.contains(keyword.toLowerCase())) {
                    importedContainsKeyword = true;
                    break;
                }
            }

            if (importedContainsKeyword) {
                // البحث في العملات الموجودة عن عملة تحتوي على أي من الكلمات الرئيسية
                for (Currency existingCurrency : existingCurrencyMap.values()) {
                    String existingNameLower = existingCurrency.getName().toLowerCase();

                    for (String keyword : relatedKeywords) {
                        if (existingNameLower.contains(keyword.toLowerCase())) {
                            return existingCurrency; // وجدنا عملة مطابقة
                        }
                    }
                }
            }
        }

        return null; // لم يتم العثور على عملة مطابقة
    }

    /**
     * التحقق إذا كان الاسم الأول أكثر تفصيلاً من الثاني
     */
    private boolean isMoreDetailedName(String name1, String name2) {
        String name1Lower = name1.toLowerCase();
        String name2Lower = name2.toLowerCase();

        // إذا كان الاسم الأول أطول ويحتوي على الاسم الثاني، فهو أكثر تفصيلاً
        if (name1Lower.contains(name2Lower) && name1.length() > name2.length()) {
            return true;
        }

        // إذا كان الاسم الثاني أطول ويحتوي على الاسم الأول، فهو الأكثر تفصيلاً
        if (name2Lower.contains(name1Lower) && name2.length() > name1.length()) {
            return false;
        }

        // حساب عدد الكلمات (افتراض أن الأسماء ذات الكلمات الأكثر تكون أكثر تفصيلاً)
        int wordCount1 = name1.split("\\s+").length;
        int wordCount2 = name2.split("\\s+").length;

        return wordCount1 > wordCount2;
    }
    private Map<String, String> loadAndMapAccountTypesForSourceFour(SQLiteDatabase oldDb) {
        Map<String, String> nameToFirestoreIdMap = new HashMap<>();
        String query = "SELECT name FROM `account_types` ORDER BY id ASC";

        try (Cursor c = oldDb.rawQuery(query, null)) {
            while (c.moveToNext()) {
                String name = c.getString(0).replaceAll("\\s+", " ").trim();
                // التحقق مما إذا كان نوع الحساب موجودًا بالفعل في قاعدة البيانات الجديدة
                AccountType existingType = appDb.accountTypeDao().getAccountTypeByName(name);
                if (existingType != null) {
                    // إذا كان موجودًا، استخدم الـ firestoreId الحالي الخاص به
                    nameToFirestoreIdMap.put(name, existingType.getFirestoreId());
                } else {
                    // إذا لم يكن موجودًا، قم بإنشاء نوع جديد واحصل على الـ firestoreId الذي تم إنشاؤه
                    Log.d(TAG, "New account type for Source Four, adding: " + name);
                    AccountType newType = new AccountType(name);
                    String newFirestoreId = UUIDGenerator.generateSequentialUUID(); // إنشاء ID فريد
                    newType.setOwnerUID(currentUserId);
                    newType.setFirestoreId(newFirestoreId);
                    newType.setSyncStatus("NEW");
                    newType.setLastModified(System.currentTimeMillis());
                    newType.setDefault(false);
                    appDb.accountTypeDao().insert(newType);
                    // إضافة الربط الجديد إلى الخريطة
                    nameToFirestoreIdMap.put(name, newFirestoreId);
                }
            }
        }
        return nameToFirestoreIdMap;
    }

    private final Map<Integer, String> accountTypeNameMap = new HashMap<>();

    /**
     * !! دالة جديدة مخصصة للمصدر الرابع لإنشاء خريطة من اسم نوع الحساب إلى firestoreId الجديد !!
     *
     * @param oldDb قاعدة البيانات القديمة
     * @return خريطة تربط اسم نوع الحساب بالـ firestoreId الجديد الخاص به في قاعدة البيانات الحالية
     */
    private Map<String, String> loadAndMapAccountTypes(SQLiteDatabase oldDb, SourceType type) {
        Map<String, String> nameToFirestoreIdMap = new HashMap<>();
        accountTypeNameMap.clear();
        if (type == SourceType.SOURCE_TWO) return nameToFirestoreIdMap;

        String query;
        if (type == SourceType.SOURCE_FOUR) {
            query = "SELECT id , name FROM `account_types` ORDER By id ASC";
        } else if (type == SourceType.SOURCE_FIVE) {
            query = "SELECT _id AS id , title AS name FROM `category` ORDER By _id ASC";

        } else if (type == SourceType.SOURCE_THREE) {
            query = "SELECT ctgry_no, ctgry_name FROM `gategory_tbl` ORDER By ctgry_no ASC";
        } else { // SOURCE_ONE
            query = "SELECT ID, name FROM `groups` ORDER By ID ASC";
        }

        List<String> existingTypeNames = appDb.accountTypeDao().getAllAccountTypeNames();
        Set<String> existingNamesSet = new HashSet<>(existingTypeNames);

        try (Cursor c = oldDb.rawQuery(query, null)) {
            while (c.moveToNext()) {
                int id = c.getInt(0);
                String originalName = c.getString(1).replaceAll("\\s+", " ").trim();
                AccountType existingType;
                if (type == SourceType.SOURCE_FOUR) {
                    originalName = c.getString(c.getColumnIndexOrThrow("name"));

                }
                String nameToCheck = originalName;
                if (originalName.startsWith("ال")) {
                    nameToCheck = originalName.substring(2);
                }

                String matchedExistingName = null;
                for (String existingName : existingNamesSet) {
                    if (existingName.equalsIgnoreCase(nameToCheck) || existingName.equalsIgnoreCase(originalName)) {
                        matchedExistingName = existingName;
                        break;
                    }
                }
                existingType = appDb.accountTypeDao().getAccountTypeByName(matchedExistingName);
                if (existingType != null) {
                    // إذا كان موجودًا، استخدم الـ firestoreId الحالي الخاص به
                    nameToFirestoreIdMap.put(originalName, existingType.getFirestoreId());
                    accountTypeNameMap.put(id, matchedExistingName);
                } else {
                    if(isGuest) {
                        Log.d(TAG, "guestUID: " + guestUID);
                        currentUserId = guestUID;
                    }
                    // لم يتم العثور على تطابق، أضف التصنيف الجديد باسمه الكامل
                    Log.d(TAG, "New account type found, adding: " + originalName);
                    AccountType newType = new AccountType(originalName.replaceAll("\\s+", " ").trim());
                    String newFirestoreId = UUIDGenerator.generateSequentialUUID();
                    newType.setOwnerUID(currentUserId);
                    newType.setFirestoreId(newFirestoreId);
                    newType.setSyncStatus("NEW");
                    newType.setLastModified(System.currentTimeMillis());
                    newType.setDefault(false);
                    appDb.accountTypeDao().insert(newType);
                    existingNamesSet.add(originalName);
                    nameToFirestoreIdMap.put(originalName, newFirestoreId);
                    accountTypeNameMap.put(id, originalName);
                }
            }
        }
        return nameToFirestoreIdMap;
    }

    // ... (باقي دوال الكلاس `importAndMapAccounts`, `importTransactions` تبقى كما هي لأنها تعتمد على الخرائط التي أصبحت الآن صحيحة)
    private Map<Integer, Integer> importAndMapAccounts1(SQLiteDatabase oldDb,
                                                        SourceType type,
                                                        Map<Integer, String> accountTypeMap,
                                                        int[] accountsImported) {
        Map<Integer, Integer> accountIdMap = new HashMap<>();
        String query;
        if (type == SourceType.SOURCE_FOUR) {
            query = "SELECT *  FROM accounts ORDER BY id ASC";
        } else if (type == SourceType.SOURCE_THREE) {
            query = "SELECT account_no, account_name, mobile, ctgry_no FROM accounts_tbl ORDER BY account_no ASC";
        } else {
            query = "SELECT ID, name, gsm, g_id FROM customers ORDER BY ID ASC";
        }

        try (Cursor c = oldDb.rawQuery(query, null)) {

            while (c.moveToNext()) {
                String name = null;
                int oldId = 0;
                if (type == SourceType.SOURCE_FOUR) {
                    name = c.getString(c.getColumnIndexOrThrow("accountName"));
                    oldId = c.getInt(c.getColumnIndexOrThrow("id"));
                } else {
                    name = c.getString(type == SourceType.SOURCE_THREE ? c.getColumnIndexOrThrow("account_name")
                            : c.getColumnIndexOrThrow("name")).replaceAll("\\s+", " ").trim();
                    oldId = c.getInt(type == SourceType.SOURCE_THREE ? c.getColumnIndexOrThrow("account_no")
                            : c.getColumnIndexOrThrow("ID"));
                }
                Account existingAccount = appDb.accountDao().getAccountByNameBlocking(name);
                if (existingAccount == null) {
                    Account newAccount = new Account();
                    newAccount.setOwnerUID(currentUserId);
                    newAccount.setAccountName(name);

                    if (type == SourceType.SOURCE_FOUR) {
                        newAccount.setPhoneNumber(c.getString(c.getColumnIndexOrThrow("phoneNumber")));
                        newAccount.setAccountType(c.getString(c.getColumnIndexOrThrow("accountType")));
                    } else {
                        newAccount.setPhoneNumber(c.getString(type == SourceType.SOURCE_THREE ?
                                c.getColumnIndexOrThrow("mobile") : c.getColumnIndexOrThrow("gsm")));
                        int typeId = c.getInt(type == SourceType.SOURCE_THREE ? c.getColumnIndexOrThrow("ctgry_no") : c.getColumnIndexOrThrow("g_id"));
                        newAccount.setAccountType(accountTypeMap.getOrDefault(typeId, "عام"));
                    }
                    newAccount.setFirestoreId(UUIDGenerator.generateSequentialUUID());
                    newAccount.setSyncStatus("NEW");
                    newAccount.setLastModified(System.currentTimeMillis());
                    long newId = appDb.accountDao().insert(newAccount);
                    accountIdMap.put(oldId, (int) newId);
                    accountsImported[0]++; // يتم زيادة العداد هنا فقط عند إضافة حساب جديد
                } else {
                    accountIdMap.put(oldId, existingAccount.getId());
                }
            }

        }
        return accountIdMap;
    }
    private Map<Integer, Integer> importAndMapAccounts(SQLiteDatabase oldDb,
                                                       SourceType type,
                                                       Map<String, String> accountTypeNameToFirestoreIdMap,
                                                       int[] accountsImported,
                                                       Map<Integer, String> accountTypeNameMap) {
        Map<Integer, Integer> accountIdMap = new HashMap<>();
        String query;

        if (type == SourceType.SOURCE_FOUR) {
            query = "SELECT * FROM accounts ORDER BY id ASC";
        } else if (type == SourceType.SOURCE_FIVE) {
            query = "SELECT _id AS account_no, name AS account_name, phone AS mobile, category_id AS ctgry_no FROM accounts ORDER BY account_no ASC";
        } else if (type == SourceType.SOURCE_THREE) {
            query = "SELECT account_no, account_name, mobile, ctgry_no FROM accounts_tbl ORDER BY account_no ASC";
        } else {
            query = "SELECT ID, name, gsm, g_id FROM customers ORDER BY ID ASC";
        }

        try (Cursor c = oldDb.rawQuery(query, null)) {
            while (c.moveToNext()) {
                String name = null;
                int oldId = 0;

                if (type == SourceType.SOURCE_FOUR) {
                    name = c.getString(c.getColumnIndexOrThrow("accountName"));
                    oldId = c.getInt(c.getColumnIndexOrThrow("id"));
                } else {
                    name = c.getString(type == SourceType.SOURCE_THREE || type == SourceType.SOURCE_FIVE ?
                                    c.getColumnIndexOrThrow("account_name") : c.getColumnIndexOrThrow("name"))
                            .replaceAll("\\s+", " ").trim();
                    oldId = c.getInt(type == SourceType.SOURCE_THREE || type == SourceType.SOURCE_FIVE ?
                            c.getColumnIndexOrThrow("account_no") : c.getColumnIndexOrThrow("ID"));
                }

                Account existingAccount = appDb.accountDao().getAccountByNameBlocking(name);
                if (existingAccount == null) {
                    Account newAccount = new Account();
                    newAccount.setOwnerUID(currentUserId);
                    newAccount.setAccountName(name);

                    String accountTypeName = null;
                    String accountTypeFirestoreId = null;

                    if (type == SourceType.SOURCE_FOUR) {
                        // معالجة SOURCE_FOUR
                        accountTypeName = c.getString(c.getColumnIndexOrThrow("accountType"));
                        newAccount.setPhoneNumber(c.getString(c.getColumnIndexOrThrow("phoneNumber")));
                        accountTypeFirestoreId = accountTypeNameToFirestoreIdMap.get(accountTypeName);
                    } else {
                        // معالجة المصادر الأخرى
                        newAccount.setPhoneNumber(c.getString(type == SourceType.SOURCE_THREE  || type == SourceType.SOURCE_FIVE ?
                                c.getColumnIndexOrThrow("mobile") : c.getColumnIndexOrThrow("gsm")));

                        int typeId = c.getInt(type == SourceType.SOURCE_THREE || type == SourceType.SOURCE_FIVE ?
                                c.getColumnIndexOrThrow("ctgry_no") : c.getColumnIndexOrThrow("g_id"));

                        // الحصول على اسم نوع الحساب من الخريطة
                        accountTypeName = accountTypeNameMap.get(typeId);
                        if (accountTypeName == null) {
                            accountTypeName = "عام"; // قيمة افتراضية
                        }

                        // الحصول على firestoreId من الخريطة
                        accountTypeFirestoreId = accountTypeNameToFirestoreIdMap.get(accountTypeName);
                    }

                    // تعيين نوع الحساب و firestoreId
                    newAccount.setAccountType(accountTypeName);
                    if (accountTypeFirestoreId != null) {
                        newAccount.setAcTypeFirestoreId(accountTypeFirestoreId);
                    } else {
                        Log.w(TAG, "Could not find firestoreId for account type: " + accountTypeName);
                        // البحث عن firestoreId للنوع الافتراضي "عام"
                        String defaultFirestoreId = accountTypeNameToFirestoreIdMap.get("عام");
                        if (defaultFirestoreId != null) {
                            newAccount.setAcTypeFirestoreId(defaultFirestoreId);
                        }
                    }

                    if(isGuest) {
                        currentUserId = guestUID;
                    }

                    newAccount.setFirestoreId(UUIDGenerator.generateSequentialUUID());
                    newAccount.setSyncStatus("NEW");
                    newAccount.setOwnerUID(currentUserId);
                    newAccount.setLastModified(System.currentTimeMillis());

                    long newId = appDb.accountDao().insert(newAccount);
                    accountIdMap.put(oldId, (int) newId);
                    accountsImported[0]++;

                    Log.d(TAG, "Imported account: " + name + " with type: " + accountTypeName);
                } else {
                    accountIdMap.put(oldId, existingAccount.getId());
                }
            }
        } catch (Exception e) {
            Log.e(TAG, "Error importing accounts", e);
        }

        return accountIdMap;
    }
    private Map<Integer, Integer> importAndMapAccounts11(SQLiteDatabase oldDb,
                                                       SourceType type,
                                                       Map<String, String> accountTypeNameToFirestoreIdMap, // **تعديل نوع الخريطة هنا**
                                                       int[] accountsImported,
                                                       Map<Integer,String> accountTypeNameMap) {
        Map<Integer, Integer> accountIdMap = new HashMap<>();
        String query;
        if (type == SourceType.SOURCE_FOUR) {
            query = "SELECT *  FROM accounts ORDER BY id ASC";
        } else if (type == SourceType.SOURCE_FIVE) {
            query = "SELECT _id AS ID, name, phone AS gsm, category_id AS g_id   FROM accounts ORDER BY ID ASC";
        } else if (type == SourceType.SOURCE_THREE) {
            query = "SELECT account_no, account_name, mobile, ctgry_no FROM accounts_tbl ORDER BY account_no ASC";
        } else {
            query = "SELECT ID, name, gsm, g_id FROM customers ORDER BY ID ASC";
        }

        try (Cursor c = oldDb.rawQuery(query, null)) {
            while (c.moveToNext()) {
//                String name = c.getString(c.getColumnIndexOrThrow("accountName")).replaceAll("\\s+", " ").trim();
//                int oldId = c.getInt(c.getColumnIndexOrThrow("id"));
                String name = null;
                int oldId = 0;
                if (type == SourceType.SOURCE_FOUR) {
                    name = c.getString(c.getColumnIndexOrThrow("accountName"));
                    oldId = c.getInt(c.getColumnIndexOrThrow("id"));
                } else {
                    name = c.getString(type == SourceType.SOURCE_THREE ? c.getColumnIndexOrThrow("account_name")
                            : c.getColumnIndexOrThrow("name")).replaceAll("\\s+", " ").trim();
                    oldId = c.getInt(type == SourceType.SOURCE_THREE ? c.getColumnIndexOrThrow("account_no")
                            : c.getColumnIndexOrThrow("ID"));
                }
                Account existingAccount = appDb.accountDao().getAccountByNameBlocking(name);
                if (existingAccount == null) {
                    Account newAccount = new Account();
                    newAccount.setOwnerUID(currentUserId);
                    newAccount.setAccountName(name);

                    // --- !! هنا التعديل الجوهري !! ---
                    String oldAccountTypeName = null;
                    String newAcTypeFirestoreId = null;

                    if (type == SourceType.SOURCE_FOUR) {
                        oldAccountTypeName = c.getString(c.getColumnIndexOrThrow("accountType"));
                        newAccount.setPhoneNumber(c.getString(c.getColumnIndexOrThrow("phoneNumber")));
                        newAccount.setAccountType(c.getString(c.getColumnIndexOrThrow("accountType")));
                        newAcTypeFirestoreId = accountTypeNameToFirestoreIdMap.get(oldAccountTypeName);
                    } else {
                        newAccount.setPhoneNumber(c.getString(type == SourceType.SOURCE_THREE ?
                                c.getColumnIndexOrThrow("mobile") : c.getColumnIndexOrThrow("gsm")));
                        int typeId = c.getInt(type == SourceType.SOURCE_THREE ? c.getColumnIndexOrThrow("ctgry_no") : c.getColumnIndexOrThrow("g_id"));
                        newAccount.setAccountType(accountTypeNameMap.getOrDefault(typeId, "عام"));
                        newAcTypeFirestoreId = accountTypeNameToFirestoreIdMap.get(newAccount.getAccountType());
                        if (Objects.equals(newAccount.getAccountType(), "عام")) {
                            newAcTypeFirestoreId = accountTypeNameToFirestoreIdMap.get("عام");
                        }
                    }
                    newAccount.setAccountType(oldAccountTypeName); // نحتفظ بالاسم أيضاً
                    if (newAcTypeFirestoreId != null) {
                        newAccount.setAcTypeFirestoreId(newAcTypeFirestoreId); // **تعيين الـ firestoreId الجديد**
                    } else {
                        Log.w(TAG, "Could not find mapping for account type: " + oldAccountTypeName);
                        // يمكنك هنا تعيين قيمة افتراضية إذا لزم الأمر
                    }
                    // ------------------------------------
                    if(isGuest) {
                        currentUserId = guestUID;
                    }
                    newAccount.setFirestoreId(UUIDGenerator.generateSequentialUUID());
                    newAccount.setSyncStatus("NEW");
                    newAccount.setOwnerUID(currentUserId);
                    newAccount.setLastModified(System.currentTimeMillis());
                    long newId = appDb.accountDao().insert(newAccount);
                    accountIdMap.put(oldId, (int) newId);
                    accountsImported[0]++;
                } else {
                    accountIdMap.put(oldId, existingAccount.getId());
                }
            }
        }
        return accountIdMap;
    }


    private void importTransactions(SQLiteDatabase oldDb, SourceType type, Map<Integer, Integer> accountIdMap, Map<Integer, String> currencyMap, int[] transactionsImported, Map<String, Integer> newCurrencyMap) {
        String query;
        switch (type) {
            case SOURCE_FIVE:
                // **تم التعديل: إضافة ID العملية الأصلية**
                query = "SELECT _id AS trans_id, account_id AS account_no, money AS amount,date AS trans_date,note AS details,currency_id AS c_id FROM `transactions` ORDER BY trans_id";
                break;
            case SOURCE_FOUR:
                query = "SELECT * FROM `transactions` ORDER BY id ASC";
                break;
            case SOURCE_ONE:
                // **تم التعديل: إضافة ID العملية الأصلية**
                query = "SELECT ID, cus_id, `in`, `out`, date_, remarks, param2, curr_id FROM `transactions`";
                break;
            case SOURCE_TWO:
                // **تم التعديل: إضافة ID العملية الأصلية**
                query = "SELECT ID, cus_id, `in`, `out`, date_, remarks FROM `transactions`";
                break;
            case SOURCE_THREE:
                // **تم التعديل: إضافة trans_id العملية الأصلية**
                query = "SELECT trans_id, account_no, amount, trans_date, details, c_id FROM `details_tbl`";
                break;
            default:
                return;
        }

        try (Cursor c = oldDb.rawQuery(query, null)) {
            while (c.moveToNext()) {
                // **تم التعديل: جلب رقم العملية الأصلي**
                int oldTransactionId = c.getInt(0); // ID دائمًا هو العمود الأول في استعلاماتنا

                Log.d(TAG, "oldTransactionId: " + oldTransactionId);
                int oldAccountId = 0;
                Integer newAccountId = null;
                if (type == SourceType.SOURCE_FOUR) {
                    oldAccountId = c.getInt(c.getColumnIndexOrThrow("accountId"));
                    Log.d(TAG, "oldAccountId: " + oldAccountId);
                    newAccountId = accountIdMap.get(oldAccountId);
                } else {
                    oldAccountId = c.getInt( (type ==SourceType.SOURCE_THREE  || type ==SourceType.SOURCE_FIVE)
                            ? c.getColumnIndexOrThrow("account_no")
                            : c.getColumnIndexOrThrow("cus_id"));
                    newAccountId = accountIdMap.get(oldAccountId);
                }

                Log.d(TAG, "newAccountId: " + newAccountId);
                if (newAccountId == null) continue;

                double amount;
                int txType;
                int txImportID = 0;
                String txBillType = null;
                Date timestamp;
                String details;
                String currencyFirestoreId;
                String currency = null;
                Integer newCurrencyId = null;
                Integer finalCurrencyId = null;
                if (type == SourceType.SOURCE_FOUR) {
                    amount = c.getDouble(c.getColumnIndexOrThrow("amount"));
                    txType = amount >= 0 ? 1 : -1;
                    amount = Math.abs(amount);
                    txImportID = c.getInt(c.getColumnIndexOrThrow("importID"));
                    txBillType = c.getString(c.getColumnIndexOrThrow("billType"));
                    details = c.getString(c.getColumnIndexOrThrow("details"));
                    timestamp = new Date(c.getLong(c.getColumnIndexOrThrow("timestamp")));

                    boolean hasCurrencyColumn = columnExists(oldDb, "transactions", "currency");
                    if (hasCurrencyColumn) {
                        currency = mapCurrencyFromCustomersTable(oldDb, oldAccountId, currencyMap);
                        if (currency.equals("عام")) {
                            currency = "محلي";
                        }
                        finalCurrencyId = newCurrencyMap.get(currency);
                    } else {
                        finalCurrencyId = c.getInt(c.getColumnIndexOrThrow("currencyId"));
                    }

                    Log.d(TAG, "details: " + (details));
                }
                else if (type == SourceType.SOURCE_THREE || type == SourceType.SOURCE_FIVE) {
                    amount = c.getDouble(c.getColumnIndexOrThrow("amount"));
                    txType = amount >= 0 ? 1 : -1;
                    amount = Math.abs(amount);
//                    timestamp = parseDateTime(c.getString(c.getColumnIndexOrThrow("trans_date")), null);
                    timestamp = convertToDate(c.getString(c.getColumnIndexOrThrow("trans_date")));
                    Log.e("date", "date " + c.getString(c.getColumnIndexOrThrow("trans_date")) + "\n" +
                            " timestamp " + timestamp);
                    details = c.getString(c.getColumnIndexOrThrow("details"));
                    int currencyId = c.getInt(c.getColumnIndexOrThrow("c_id"));
                    currency = currencyMap.getOrDefault(currencyId, MyApplication.defaultCurrencyName);
                    finalCurrencyId = newCurrencyMap.get(currency);
                } else { // SOURCE_ONE or SOURCE_TWO
                    amount = c.getDouble(c.getColumnIndexOrThrow("out"));
                    txType = c.getString(c.getColumnIndexOrThrow("in")).equals("1") ? 1 : -1;
                    details = c.getString(c.getColumnIndexOrThrow("remarks"));
                    // **منطق منفصل لكل نوع**

                    if (type == SourceType.SOURCE_ONE) {
                        String timeStr = c.getString(c.getColumnIndexOrThrow("param2"));
                        timestamp = parseDateTime(c.getString(c.getColumnIndexOrThrow("date_")), timeStr);
                        int currencyId = c.getInt(c.getColumnIndexOrThrow("curr_id"));
                        currency = currencyMap.getOrDefault(currencyId, MyApplication.defaultCurrencyName);
                        finalCurrencyId = newCurrencyMap.get(currency);
                    } else { // SOURCE_TWO
                        timestamp = parseDateTime(c.getString(c.getColumnIndexOrThrow("date_")), null); // لا يوجد وقت
//                        currency = mapCurrencyFromCustomersTable(oldDb, oldAccountId); // جلب العملة من جدول الحسابات
                        currency = mapCurrencyFromCustomersTable(oldDb, oldAccountId, currencyMap);
                        if (currency.equals("عام")) {
                            currency = "محلي";
                        }
                        finalCurrencyId = newCurrencyMap.get(currency);
                    }
                }

                if (finalCurrencyId == null) {
                    Log.w(TAG, "Skipping transaction because currency name '" + currency + "' not found in new DB map.");
                    continue; // تخطي العملية إذا لم يتم العثور على العملة
                }
                currencyFirestoreId = appDb.currencyDao().getCurrencyFirestoreId(finalCurrencyId);
                if (!transactionExists(newAccountId, timestamp, amount, txType, details, oldTransactionId, txBillType)) {
                    insertNewTransaction(newAccountId, amount, txType, details, finalCurrencyId, timestamp, oldTransactionId, txBillType, currencyFirestoreId);
                    transactionsImported[0]++;
                }

            }
        }
    }

    // **تم التعديل: دالة الإضافة الآن تقبل importId**
    private void insertNewTransaction(int accountId, double amount, int type, String details, int currency,
                                      Date timestamp, int importId, String billType, String currencyFirestoreId) {

        if(isGuest) {
            currentUserId = guestUID;
        }
        Account getAccountFirestoreId = appDb.accountDao().getAccountByIdBlocking(accountId);
        Transaction newTransaction = new Transaction();
        newTransaction.setOwnerUID(currentUserId);
        newTransaction.setAccountId(accountId);
        newTransaction.setAmount(amount);
        newTransaction.setType(type);
        newTransaction.setDetails(details);
        newTransaction.setCurrencyFirestoreId(currencyFirestoreId);
        newTransaction.setCurrencyId(currency);
        newTransaction.setTimestamp(timestamp);
        newTransaction.setBillType(billType);
        newTransaction.setImportID(importId); // **<-- حفظ الرقم الأصلي هنا**
        newTransaction.setFirestoreId(UUIDGenerator.generateSequentialUUID());
        newTransaction.setSyncStatus("NEW");
        newTransaction.setAccountFirestoreId(getAccountFirestoreId.getFirestoreId());
        newTransaction.setLastModified(System.currentTimeMillis());
        appDb.transactionDao().insert(newTransaction);
    }

    private void importTransactions2(SQLiteDatabase oldDb, SourceType type, Map<Integer, Integer> accountIdMap, Map<Integer, String> currencyMap, int[] transactionsImported) {
        String query;
        // **الحل: تحديد الاستعلام الصحيح لكل نوع قاعدة بيانات**
        switch (type) {
            case SOURCE_ONE:
                query = "SELECT ID, cus_id, `in`, `out`, date_, remarks, param2, curr_id FROM `transactions`";
                break;
            case SOURCE_TWO:
                query = "SELECT ID, cus_id, `in`, `out`, date_, remarks FROM `transactions`"; // **استعلام خاص بالقاعدة الثانية بدون الأعمدة الإضافية**
                break;
            case SOURCE_THREE:
                query = "SELECT trans_id,account_no, amount, trans_date, details, c_id FROM `details_tbl`";
                break;
            default:
                return; // لا تفعل شيئًا إذا كان النوع غير معروف
        }

        try (Cursor c = oldDb.rawQuery(query, null)) {
            while (c.moveToNext()) {
                int oldAccountId = c.getInt(type == SourceType.SOURCE_THREE ? c.getColumnIndexOrThrow("account_no") : c.getColumnIndexOrThrow("cus_id"));
                Integer newAccountId = accountIdMap.get(oldAccountId);
                if (newAccountId == null) continue;

                // استخلاص البيانات حسب نوع المصدر
                double amount;
                int txType;
                Date timestamp;
                String details;
                String currency;

                if (type == SourceType.SOURCE_THREE) {
                    amount = c.getDouble(c.getColumnIndexOrThrow("amount"));
                    txType = amount >= 0 ? 1 : -1;
                    amount = Math.abs(amount);
                    timestamp = parseDateTime(c.getString(c.getColumnIndexOrThrow("trans_date")), null);
                    details = c.getString(c.getColumnIndexOrThrow("details"));
                    int currencyId = c.getInt(c.getColumnIndexOrThrow("c_id"));
                    currency = currencyMap.getOrDefault(currencyId, "محلي");
                } else { // SOURCE_ONE or SOURCE_TWO
                    amount = c.getDouble(c.getColumnIndexOrThrow("out"));
                    txType = c.getString(c.getColumnIndexOrThrow("in")).equals("1") ? 1 : -1;
                    details = c.getString(c.getColumnIndexOrThrow("remarks"));

                    // **منطق منفصل لكل نوع**
                    if (type == SourceType.SOURCE_ONE) {
                        String timeStr = c.getString(c.getColumnIndexOrThrow("param2"));
                        timestamp = parseDateTime(c.getString(c.getColumnIndexOrThrow("date_")), timeStr);
                        int currencyId = c.getInt(c.getColumnIndexOrThrow("curr_id"));
                        currency = currencyMap.getOrDefault(currencyId, "محلي");
                    } else { // SOURCE_TWO
                        timestamp = parseDateTime(c.getString(c.getColumnIndexOrThrow("date_")), null); // لا يوجد وقت
//                        currency = mapCurrencyFromCustomersTable(oldDb, oldAccountId); // جلب العملة من جدول الحسابات
                        currency = mapCurrencyFromCustomersTable(oldDb, oldAccountId, currencyMap);
                        if (currency.equals("عام")) {
                            currency = "محلي";
                        }
                    }
                }

//                if (!transactionExists(newAccountId, timestamp, amount, txType, details)) {
//                    insertNewTransaction(newAccountId, amount, txType, details, currency, timestamp);
//                    transactionsImported[0]++;
//                }
            }
        }
    }

    /**
     * دالة مساعدة خاصة بالقاعدة الثانية، حيث يتم تخزين رقم العملة في جدول الحسابات.
     *
     * @param db           قاعدة البيانات القديمة
     * @param oldAccountId رقم الحساب في قاعدة البيانات القديمة
     * @param currencyMap  خريطة لترجمة رقم العملة إلى اسمها
     * @return اسم العملة
     */
    private String mapCurrencyFromCustomersTable(SQLiteDatabase db, int oldAccountId, Map<Integer, String> currencyMap) {
        // نستخدم try-with-resources لضمان إغلاق الـ Cursor تلقائيًا
        try (Cursor c = db.rawQuery("SELECT g_id FROM `customers` WHERE ID = " + oldAccountId, null)) {
            if (c.moveToFirst()) {
                // g_id هنا يمثل رقم العملة
                int currencyId = c.getInt(c.getColumnIndexOrThrow("g_id"));
                // نستخدم الخريطة لترجمة الرقم إلى اسم، مع قيمة افتراضية "محلي"
                return currencyMap.getOrDefault(currencyId, "محلي");
            }
        }
        // إذا لم يتم العثور على الحساب لسبب ما، نرجع القيمة الافتراضية
        return "محلي";
    }

    private void importTransactions1(SQLiteDatabase oldDb, SourceType type, Map<Integer, Integer> accountIdMap, Map<Integer, String> currencyMap, int[] transactionsImported) {
        String query;
        if (type == SourceType.SOURCE_THREE) {
            query = "SELECT account_no, amount, trans_date, details, c_id FROM details_tbl";
        } else {

            query = "SELECT cus_id, `in`, out, date_, remarks, param2, curr_id FROM transactions";
        }

        try (Cursor c = oldDb.rawQuery(query, null)) {
            while (c.moveToNext()) {
                int oldAccountId = c.getInt(type == SourceType.SOURCE_THREE ? c.getColumnIndexOrThrow("account_no") : c.getColumnIndexOrThrow("cus_id"));
                Integer newAccountId = accountIdMap.get(oldAccountId);
                if (newAccountId == null) continue;

                // استخلاص البيانات حسب نوع المصدر
                double amount;
                int txType;
                Date timestamp;
                String details;
                String currency;

                if (type == SourceType.SOURCE_THREE) {
                    amount = c.getDouble(c.getColumnIndexOrThrow("amount"));
                    txType = amount >= 0 ? 1 : -1; // افتراض: الموجب مدين، السالب دائن
                    amount = Math.abs(amount);
                    timestamp = parseDateTime(c.getString(c.getColumnIndexOrThrow("trans_date")), null);
                    details = c.getString(c.getColumnIndexOrThrow("details"));
                    int currencyId = c.getInt(c.getColumnIndexOrThrow("c_id"));
                    currency = currencyMap.getOrDefault(currencyId, "محلي");
                } else { // SOURCE_ONE or SOURCE_TWO
                    amount = c.getDouble(c.getColumnIndexOrThrow("out"));
                    txType = c.getString(c.getColumnIndexOrThrow("in")).equals("1") ? 1 : -1;
                    String timeStr = columnExists(c, "param2") ? c.getString(c.getColumnIndexOrThrow("param2")) : null;
                    timestamp = parseDateTime(c.getString(c.getColumnIndexOrThrow("date_")), timeStr);
                    details = c.getString(c.getColumnIndexOrThrow("remarks"));
                    int currencyId = columnExists(c, "curr_id") ? c.getInt(c.getColumnIndexOrThrow("curr_id")) : 0;
                    currency = currencyMap.getOrDefault(currencyId, "محلي");
                }

//                if (!transactionExists(newAccountId, timestamp, amount, txType, details)) {
//                    insertNewTransaction(newAccountId, amount, txType, details, currency, timestamp);
//                    transactionsImported[0]++;
//                }
            }
        }
    }

    private boolean transactionExists(int accountId, Date timestamp, double amount, int type, String details, int id, String billType) {
        List<Transaction> existing = appDb.transactionDao().getImportTransactionsForAccountBlocking(accountId);
        for (Transaction tx : existing) {
            // مقارنة أكثر دقة لتجنب التكرار
            try {
                if (tx.getAmount() == amount && tx.getType() == type &&
                        tx.getTimestamp().getTime() == timestamp.getTime() && tx.getDetails().equals(details) && tx.getImportID() == id && tx.getBillType().equals(billType)) {
                    return true;
                }
            } catch (Exception e) {
                return true;
            }
        }
        return false;
    }

    private File copyUriToTempFile(Uri uri) throws Exception {
        InputStream inputStream = context.getContentResolver().openInputStream(uri);
        File tempFile = new File(context.getCacheDir(), "temp_restore.db");
        try (FileOutputStream outputStream = new FileOutputStream(tempFile)) {
            byte[] buffer = new byte[1024];
            int read;
            while ((read = inputStream.read(buffer)) != -1) {
                outputStream.write(buffer, 0, read);
            }
        } finally {
            if (inputStream != null) {
                inputStream.close();
            }
        }
        return tempFile;
    }

    private Date parseDateTime(String dateStr, String timeStr) {
        if (dateStr == null || dateStr.trim().isEmpty()) {
            return new Date();
        }
        String combinedDateTime = (timeStr != null && !timeStr.trim().isEmpty())
                ? dateStr.trim() + " " + timeStr.trim()
                : dateStr.trim();

        String[] formats = {"dd-MM-yyyy HH:mm", "yyyy-MM-dd HH:mm", "yyyy-MM-dd HH:mm:ss", "dd-MM-yyyy HH:mm:ss", "dd-MM-yyyy", "yyyy-MM-dd"};

        for (String format : formats) {
            try {
                return new SimpleDateFormat(format, Locale.US).parse(combinedDateTime);
            } catch (ParseException e) {
                // تجاهل الخطأ وتجربة التنسيق التالي
            }
        }
        Log.e(TAG, "Could not parse date: '" + combinedDateTime + "'. It did not match any supported format.");
        return new Date();
    }

    private Date convertToDate(String dateString) {
        if (dateString == null || dateString.trim().isEmpty()) {
            return new Date();
        }
        SimpleDateFormat sdf = new SimpleDateFormat("yyyy-MM-dd HH:mm:ss", Locale.US);
        try {
            return sdf.parse(dateString);
        } catch (ParseException e) {
            // أو يمكنك رمي استثناء حسب الحاجة
        }
        return new Date();
    }


    private boolean tableExists(SQLiteDatabase db, String tableName) {
        try (Cursor c = db.rawQuery("SELECT name FROM sqlite_master WHERE type='table' AND name=?", new String[]{tableName})) {
            return c.getCount() > 0;
        }
    }

    private boolean columnExists(SQLiteDatabase db, String tableName, String columnName) {
        try (Cursor c = db.query(tableName, null, null, null, null, null, null)) {
            return c.getColumnIndex(columnName) != -1;
        }
    }

    private boolean columnExists(Cursor c, String columnName) {
        return c.getColumnIndex(columnName) != -1;
    }

}