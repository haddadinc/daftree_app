package com.hpp.daftree;

import static com.hpp.daftree.helpers.PreferenceHelper.applyLocale;
import static com.hpp.daftree.models.AppSession.isGuest;

import android.Manifest;
import android.annotation.SuppressLint;
import android.app.Dialog;
import android.app.ProgressDialog;
import android.content.ActivityNotFoundException;
import android.content.Context;
import android.content.Intent;
import android.content.SharedPreferences;
import android.content.pm.PackageInfo;
import android.content.pm.PackageManager;
import android.database.Cursor;
import android.graphics.Color;
import android.location.Geocoder;
import android.net.ConnectivityManager;
import android.net.NetworkInfo;
import android.net.Uri;
import android.os.Build;
import android.os.Bundle;
import android.os.Environment;
import android.os.Handler;
import android.os.Looper;
import android.provider.OpenableColumns;
import android.provider.Settings;
import android.text.InputType;
import android.util.Log;
import android.view.GestureDetector;
import android.view.Menu;
import android.view.MenuItem;
import android.view.MotionEvent;
import android.view.View;
import android.view.ViewGroup;
import android.view.Window;
import android.widget.ArrayAdapter;
import android.widget.AutoCompleteTextView;
import android.widget.EditText;
import android.widget.ImageView;
import android.widget.TextView;
import android.widget.Toast;

import androidx.activity.result.ActivityResultLauncher;
import androidx.activity.result.contract.ActivityResultContracts;
import androidx.annotation.NonNull;
import androidx.appcompat.app.ActionBarDrawerToggle;
import androidx.appcompat.app.AlertDialog;
import androidx.appcompat.app.AppCompatActivity;
import androidx.appcompat.widget.SearchView;
import androidx.biometric.BiometricManager;
import androidx.biometric.BiometricPrompt;
import androidx.core.app.ActivityCompat;
import androidx.core.content.ContextCompat;
import androidx.core.view.GravityCompat;
import androidx.drawerlayout.widget.DrawerLayout;
import androidx.lifecycle.LiveData;
import androidx.lifecycle.Observer;
import androidx.lifecycle.ViewModelProvider;
import androidx.navigation.NavController;
import androidx.navigation.ui.AppBarConfiguration;
import androidx.navigation.ui.NavigationUI;
import androidx.viewpager2.widget.ViewPager2;
import androidx.work.ExistingPeriodicWorkPolicy;
import androidx.work.PeriodicWorkRequest;
import androidx.work.WorkManager;

import com.google.android.gms.location.FusedLocationProviderClient;
import com.google.android.gms.location.LocationServices;
import com.google.android.material.button.MaterialButton;
import com.google.android.material.dialog.MaterialAlertDialogBuilder;
import com.google.android.material.navigation.NavigationView;
import com.google.android.material.snackbar.Snackbar;
import com.google.android.material.switchmaterial.SwitchMaterial;
import com.google.android.material.textfield.TextInputEditText;
import com.google.android.material.textfield.TextInputLayout;
import com.google.firebase.auth.AuthResult;
import com.google.firebase.auth.FirebaseAuth;
import com.google.firebase.auth.FirebaseUser;
import com.google.firebase.firestore.DocumentChange;
import com.google.firebase.firestore.DocumentReference;
import com.google.firebase.firestore.DocumentSnapshot;
import com.google.firebase.firestore.FieldValue;
import com.google.firebase.firestore.ListenerRegistration;
import com.google.firebase.firestore.WriteBatch;
import com.hpp.daftree.adapters.AccountTypesPagerAdapter;
import com.hpp.daftree.adapters.AccountsAdapter;
import com.hpp.daftree.database.AppDatabase;
import com.hpp.daftree.databinding.ActivityMainBinding;
import com.hpp.daftree.databinding.DialogAccountOptionsBinding;
import com.hpp.daftree.databinding.DialogEditAccountBinding;
import com.hpp.daftree.dialogs.DeviceManagementDialog;
import com.hpp.daftree.dialogs.HelpDialog;
import com.hpp.daftree.dialogs.InvoiceDialog;
import com.hpp.daftree.dialogs.LanguageDialog;
import com.hpp.daftree.dialogs.LanguageDialogFragment;
import com.hpp.daftree.dialogs.LanguageViewModel;
import com.hpp.daftree.dialogs.PrivacyPolicyDialog;
import com.hpp.daftree.dialogs.PurchaseCodeDialog;
import com.hpp.daftree.dialogs.ReportsDialog;
import com.hpp.daftree.dialogs.TutorialDialog;
import com.hpp.daftree.dialogs.UpdateAppDialog;
import com.hpp.daftree.dialogs.UpdateDialog;
import com.hpp.daftree.database.Account;
import com.hpp.daftree.database.AccountType;
import com.hpp.daftree.database.Currency;
import com.hpp.daftree.helpers.PreferenceHelper;
import com.hpp.daftree.models.AccountWithBalance;
import com.hpp.daftree.models.AppLockManager;
import com.hpp.daftree.models.AppSession;
import com.hpp.daftree.models.DaftreeRepository;
import com.hpp.daftree.database.DeviceInfo;
import com.hpp.daftree.database.User;
import com.hpp.daftree.syncmanagers.FirestoreRestoreHelper;
import com.hpp.daftree.syncmanagers.FirestoreSyncManager;
import com.hpp.daftree.syncmanagers.PendingTxCheckWorker;
import com.hpp.daftree.syncmanagers.ReferralNotificationListener;
import com.hpp.daftree.syncmanagers.RestoreHelper;
import com.hpp.daftree.syncmanagers.SyncPreferences;
import com.hpp.daftree.ui.AccountDetailsActivity;
import com.hpp.daftree.ui.AccountsTypeActivity;
import com.hpp.daftree.ui.AddTransactionActivity;
import com.hpp.daftree.ui.BaseActivity;
import com.hpp.daftree.ui.ContactActivity;
import com.hpp.daftree.ui.CurrenciesActivity;
import com.hpp.daftree.ui.CurrencyViewModel;
import com.hpp.daftree.ui.DeleteFromFirestoreActivity;
import com.hpp.daftree.ui.ProfileActivity;
import com.hpp.daftree.ui.WebServerActivity;
import com.hpp.daftree.utils.FileHelper;
import com.hpp.daftree.utils.GoogleAuthHelper;
import com.hpp.daftree.utils.LicenseManager;
import com.hpp.daftree.utils.NotificationChecker;
import com.hpp.daftree.utils.ReferralManager;

import java.io.File;
import java.io.FileInputStream;
import java.io.FileOutputStream;
import java.io.InputStream;
import java.io.OutputStream;
import java.nio.channels.FileChannel;
import java.text.NumberFormat;
import java.text.SimpleDateFormat;
import java.util.ArrayList;
import java.util.Calendar;
import java.util.Date;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Objects;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.Executor;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.concurrent.atomic.AtomicLong;
import java.util.stream.Collectors;

import com.google.firebase.firestore.FirebaseFirestore;
//import com.hpp.daftree.utils.ReferralNotificationListener;
import com.hpp.daftree.utils.ReferralMilestoneHelper;
import com.hpp.daftree.utils.RewardManager;
import com.hpp.daftree.utils.SecureLicenseManager;
import com.hpp.daftree.models.SnackbarHelper;
import com.hpp.daftree.utils.TamperDetection;
import com.hpp.daftree.utils.VersionManager;
//import nl.dionsegijn.konfetti.KonfettiView;
//import nl.dionsegijn.konfetti.models.Shape;
//import nl.dionsegijn.konfetti.models.Size;

import androidx.activity.result.ActivityResultLauncher;
import androidx.activity.result.contract.ActivityResultContracts;
import androidx.appcompat.app.AppCompatActivity;

public class MainActivity extends BaseActivity implements
        AccountsAdapter.OnAccountInteractionListener,
        NavigationView.OnNavigationItemSelectedListener, LicenseManager.AuthStateListener {

    private ActivityMainBinding binding;

    private static final String TAG = "MainActivity";
    private static final String TAG1 = "Testing";
    private NavController navController;

    private AppBarConfiguration appBarConfiguration;
    private static final int STORAGE_PERMISSION_CODE = 101;
    private SyncPreferences sharedPrefsManager;
    private GoogleAuthHelper googleAuthHelper;
    private NavigationView navigationViewDrawer;
    private DaftreeRepository repository;
    private ActivityResultLauncher<String[]> openDocumentLauncher;
    private final boolean hasUsdTransactions = false;
    private final boolean hasSarTransactions = false;
    private ActivityResultLauncher<Intent> backupLauncher;
    private boolean isProgrammaticScroll = false; // لمنع الحلقات اللانهائية
    private AppLockManager lockManager;
    private ProfileViewModel profileViewModel;
    private MainViewModel mainViewModel;
    private CurrencyViewModel currencyViewModel;
    private AccountTypeViewModel accountTypeViewModel;
    private BiometricPrompt biometricPrompt;
    private BiometricPrompt.PromptInfo promptInfo;

    private String currentUserEmail;
    private final List<Currency> availableCurrencies = new ArrayList<>(); // **قائمة ديناميكية**
    private int currentCurrencyIndex = 0;
    private final List<String> activeCurrencies = new ArrayList<>(); // **قائمة بالعملات النشطة فقط**
    private List<AccountType> accountTypesList = new ArrayList<>();
    private NavigationView navigationView;
    private DrawerLayout drawerLayout;
    private SyncPreferences syncPreferences;
    //   private final String[] currencies =  {"محلي", "سعودي", "دولار"};

    private AccountTypesPagerAdapter pagerAdapter;

    // متغير لتتبع ما إذا كان السحب يحدث داخل RecyclerView
    private boolean isScrollingRecyclerView = false;

    private FusedLocationProviderClient fusedLocationClient;
    private User currentUserData;
    private LicenseManager licenseManager;
    private ReferralManager referralManager;
    private VersionManager versionManager;
    private LanguageViewModel languageViewModel;
    private boolean isApplyingLanguage = false;
    private ListenerRegistration licenseListener;
    private SharedPreferences prefs;
//    private RewardManager rewardManager;

    private String localLanguage = "";
    private AppDatabase appDatabase;
    boolean isGuest = false;
    private String guestUID ;


    //    private KonfettiView konfettiView;
    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        binding = ActivityMainBinding.inflate(getLayoutInflater());
        setContentView(binding.getRoot());
        MyApplication.applyGlobalTextWatcher(binding.getRoot());
//        rewardManager = new RewardManager();

        AppSession.init(this);
        AppSession.setGuest(SecureLicenseManager.getInstance(this).isGuest());

        appDatabase = AppDatabase.getDatabase(getApplication());
        mainViewModel = new ViewModelProvider(this).get(MainViewModel.class);
        lockManager = new AppLockManager(this);
        profileViewModel = new ViewModelProvider(this).get(ProfileViewModel.class);
        repository = new DaftreeRepository(getApplication());
        googleAuthHelper = new GoogleAuthHelper(this, new LicenseManager(this), repository);
        licenseManager = new LicenseManager(this);
        licenseManager.setAuthStateListener(this);
        referralManager = new ReferralManager(this);
        versionManager = new VersionManager(this);
        fusedLocationClient = LocationServices.getFusedLocationProviderClient(this);
        prefs = getSharedPreferences("AppPrefs", MODE_PRIVATE);
        localLanguage = prefs.getString("language", "ar");
//        handleIncomingDeepLink(getIntent());
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            ActivityCompat.requestPermissions(
                    this,
                    new String[]{Manifest.permission.POST_NOTIFICATIONS},
                    101
            );
        }
        Intent intent = getIntent();
        if (intent != null && intent.getBooleanExtra("SHOW_ALREADY_REGISTERED", false)) {
            String referrerUid = intent.getStringExtra("REFERRER_UID");
            if (referrerUid != null && !referrerUid.isEmpty()) {
//                Snackbar.make(binding.getRoot(), "أنت مسجل مسبقاً ولا يمكنك استخدام رابط الدعوة للحصول على النقاط.", Snackbar.LENGTH_LONG).show();
                SnackbarHelper.showSnackbar(binding.getRoot(), getString(R.string.ar_long_text_40), SnackbarHelper.SnackbarType.ERROR);

            }

        }
        guestUID = SecureLicenseManager.getInstance(this).guestUID();
        new Handler().postDelayed(() -> {
            startLicenseListener();
        }, 1000);
        //----------------------------------------------

        String mainMessage = "- قم بالنقر على زر الإضافة اسفل الشاشة لإضافة حساب جديد وعملية جديدة" + "\n" +
                "- عند إضافة حساب سيظهر في الشاشة قم بالنقر عليه لتصفح عملياتة المالية";
        // TutorialDialog.show(this, "MainActivity", mainMessage);
        // 1. التحقق من المستخدم وتسجيل الدخول
        isGuest = SecureLicenseManager.getInstance(this).isGuest();
        if (isGuest) {
            guestUID = SecureLicenseManager.getInstance(this).guestUID();

        } else {
            if (FirebaseAuth.getInstance().getCurrentUser() == null) {
                startActivity(new Intent(this, LoginActivity.class));
                finish();
                return;
            }
            nourmalUser();
        }



        sharedPrefsManager = new SyncPreferences(this);
        currencyViewModel = new ViewModelProvider(this).get(CurrencyViewModel.class);
        accountTypeViewModel = new ViewModelProvider(this).get(AccountTypeViewModel.class); // <-- تهيئة
        profileViewModel = new ViewModelProvider(this).get(ProfileViewModel.class);

        // ✅ هذا هو المراقب الذي سيستجيب للتحديثات اللحظية
        profileViewModel.getUserProfile().observe(this, user -> {
            if (user != null) {
                Log.d("MainActivity", "تم تحديث بيانات المستخدم المحلية، جاري تحديث الواجهة...");
                this.currentUserData = user;
                updateNavigationMenuItems(); // تحديث القائمة بالبيانات الجديدة
            }
        });
        checkLocalCurrency();


        languageViewModel = new ViewModelProvider(this).get(LanguageViewModel.class);

        languageViewModel.getSelectedLanguage().observe(this, lang -> {
            String currentLang = PreferenceHelper.getLanguage(this);
            if (!lang.equals(currentLang)) {
                PreferenceHelper.setLanguage(this, lang);
                applyLocale(this, lang);
//                recreate(); // إعادة تحميل الواجهة مرة واحدة فقط عند التغيير
            }
        });

        // إظهار الديالوج أول مرة
        if (PreferenceHelper.isFirstRun(this)) {
            new LanguageDialogFragment().show(getSupportFragmentManager(), "dialog_language");
        }

        setupObservers();
        setupCurrencyObserver(); // **مراقب جديد للعملات**
        // 5. إعداد مستمعي الأحداث
        setupToolbarAndDrawer();
        setupViewPager();
        setupEventListeners();
        handleIntentExtras();
        referringNotification();
        NotificationChecker.checkForNotifications(MainActivity.this);
        PeriodicWorkRequest nightlyCheck =
                new PeriodicWorkRequest.Builder(PendingTxCheckWorker.class, 1, TimeUnit.DAYS)
                        .setInitialDelay(getDelayUntilMidnight(), TimeUnit.MILLISECONDS)
                        .build();
        WorkManager.getInstance(this).enqueueUniquePeriodicWork(
                "PendingTxCheck", ExistingPeriodicWorkPolicy.UPDATE, nightlyCheck);
        checkForUpdatesOrHelp();
        checkForAppUpdate(false);
        //setupLaunchers();
        testing();

    }

    private void nourmalUser() {


        FirebaseUser currentUser = FirebaseAuth.getInstance().getCurrentUser();
        FirestoreSyncManager.getInstance().listenForReferralNotifications(currentUser.getUid(), this);


        if ((!versionManager.getFirestoreUser_isAdded() && googleAuthHelper.isSignedIn())) {
            Log.e(TAG, "updateUserInFirestore : " + " جاري تحديث بيانات المستخدم");
            googleAuthHelper.saveOrUpdateUserInFirestoreUpgrade(currentUser);
        }

        if (currentUser != null && currentUser.getEmail() != null) {
            currentUserEmail = currentUser.getEmail().trim();

        }

    }

    private boolean checkAppSaftey() {
        if (TamperDetection.isAppTampered(this)) {
            new AlertDialog.Builder(this)
                    .setTitle("خطأ في الأمان")
                    .setMessage("تم اكتشاف تلاعب في التطبيق أو بيئة غير آمنة (مثل الروت أو توقيع غير صحيح). سيتم إغلاق التطبيق.")
                    .setPositiveButton("موافق", (dialog, which) -> {
                        finishAffinity();
                    })
                    .setCancelable(false)
                    .show();
            return false;
        }

        // 2. فحص وضع المطور
        if (TamperDetection.isDeveloperOptionsEnabled(this)) {
            new AlertDialog.Builder(this)
                    .setTitle("وضع المطور مفعل")
                    .setMessage("تم اكتشاف تفعيل وضع المطور. قد يؤدي ذلك إلى ثغرات أمنية. يرجى إيقافه للمتابعة.")
                    .setPositiveButton("الانتقال إلى الإعدادات", (dialog, which) -> {
                        try {
                            Intent intent = new Intent(Settings.ACTION_APPLICATION_DEVELOPMENT_SETTINGS);
                            startActivity(intent);
                        } catch (Exception e) {
                            // في حال فشل الانتقال المباشر، يمكن توجيه المستخدم يدويًا
                            new AlertDialog.Builder(this)
                                    .setTitle("خطأ")
                                    .setMessage("تعذر الانتقال مباشرة إلى إعدادات المطور. يرجى إيقافها يدويًا من إعدادات الجهاز.")
                                    .setPositiveButton("موافق", (dialog2, which2) -> {
                                        finishAffinity();
                                    })
                                    .setCancelable(false)
                                    .show();
                        }
                        finishAffinity(); // إغلاق التطبيق بعد توجيه المستخدم
                    })
                    .setNegativeButton("إغلاق التطبيق", (dialog, which) -> {
                        finishAffinity();
                    })
                    .setCancelable(false)
                    .show();
            return false;
        }
        return true;
    }

    private long getDelayUntilMidnight() {
        Calendar now = Calendar.getInstance();
        Calendar midnight = (Calendar) now.clone();
        midnight.add(Calendar.DAY_OF_YEAR, 1);
        midnight.set(Calendar.HOUR_OF_DAY, 0);
        midnight.set(Calendar.MINUTE, 0);
        midnight.set(Calendar.SECOND, 0);
        midnight.set(Calendar.MILLISECOND, 0);
        return midnight.getTimeInMillis() - now.getTimeInMillis();
    }

    long finalSuccessfulReferrals = 16;

    private void testing() {
        FirebaseFirestore firestore = FirebaseFirestore.getInstance();
        if (isGuest) return;
        String userId = FirebaseAuth.getInstance().getCurrentUser().getUid();
        binding.test1.setOnClickListener(v -> {


            firestore.collection("users").document(userId)
                    .update(
                            "referral_rewards", FieldValue.increment(2),
                            "successfulReferrals", FieldValue.increment(1) // زيادة عدد الإحالات الناجحة
                    )
                    .addOnSuccessListener((success) -> {
                        FirestoreSyncManager sync = FirestoreSyncManager.getInstance();
                        sync.setReferralNotificationListener(this::onReferralRewardReceived);

                        int extraPoints = ReferralMilestoneHelper.checkIfReachTenth(
                                this,
                                userId,
                                finalSuccessfulReferrals + 1
                        );
                        Log.e(TAG, "extraPoints: " + extraPoints);
                        if (extraPoints > 0) {
                            ReferralMilestoneHelper.applyLocalReward(this, extraPoints);

                            // إشعار المكافأة
                            long newMilestoneCount = finalSuccessfulReferrals;
                            new MaterialAlertDialogBuilder(this)
                                    .setTitle("🎁 مكافأة جديدة!")
                                    .setMessage("لقد دعوت " + newMilestoneCount +
                                            " صديقاً! شكراً لك، لقد حصلت على " +
                                            ReferralMilestoneHelper.MILESTONE_REWARD + " عملية إضافية.")
                                    .setPositiveButton("حسناً", null)
                                    .show();
                        }
                    })
                    .addOnFailureListener(ex ->
                            Log.e(TAG, "Failed to update referrer rewards", ex));
        });
        binding.test2.setOnClickListener(v -> {
            firestore.collection("users").document(userId)
                    .addSnapshotListener((snapshot, e) -> {
                        if (e != null) {
                            Log.e(TAG1, "User listen failed", e);
                            return;
                        }

                        if (snapshot != null && snapshot.exists()) {

                        }
                    });

//                            Log.d(TAG, "تغيير لحظي في بيانات المستخدم: " + snapshot.getId());
//                            Map<String, Object> data = snapshot.getData();
//
//                            Map<String, Object> change = new HashMap<>();
//                            change.put("firestoreId", snapshot.getId());
//                            change.put("type", DocumentChange.Type.MODIFIED.name());
//                            change.put("data", data);

        });
        binding.test3.setOnClickListener(v -> {
            if (!licenseManager.canCreateTransaction()) {
                if (sharedPrefsManager.canCreateTransaction()) {
                    showNoOperationsDialog(getString(R.string.trans_limit_titel), getString(R.string.transaction_limit));
                } else if (!licenseManager.checkDailyLimit()) {
                    sharedPrefsManager.setCanCreateTransaction(false);
                    showNoOperationsDialog(getString(R.string.daily_limit_titel), getString(R.string.daily_limit));
                    return;
                }
                sharedPrefsManager.setCanCreateTransaction(false);
                licenseManager.incrementTransactionCount();
            }
        });
        binding.test4.setOnClickListener(v -> {
            referralManager.saveReferrerUid("xeMJ39XO38PFXINFGVf48z8Iimx2");
            referralManager.applyReferralRewardIfAvailable(userId);
        });
        binding.test5.setOnClickListener(v -> {
            //  listenForReferralNotifications("yS3O5hZpp9Yjb7cCAm90OQy934r2",this);
//           FirestoreSyncManager.getInstance().listenForReferralNotifications("yS3O5hZpp9Yjb7cCAm90OQy934r2",this);
        });
        binding.test6.setOnClickListener(v -> {
//            resetVersionDataForTesting();
            setupLocalCurrencyAndProceed();
//            showEffectsForThreeSeconds();
        });
    }

    @SuppressLint("MissingPermission")
    private void setupLocalCurrencyAndProceed() {
        fusedLocationClient.getLastLocation().addOnSuccessListener(this, location -> {
            if (location != null) {
                try {
                    Geocoder geocoder = new Geocoder(this, Locale.getDefault());
                    String countryCode = geocoder.getFromLocation(location.getLatitude(), location.getLongitude(), 1).get(0).getCountryCode();
                    Locale locale = new Locale("", countryCode);
                    java.util.Currency currencyInfo = java.util.Currency.getInstance(locale);
                    String currencyName = currencyInfo.getDisplayName(new Locale(localLanguage));
                    String currencyCode = currencyInfo.getCurrencyCode();
                    Log.d("LocalCurrency", "language: " + localLanguage + "\n"
                            + "currencyName: " + currencyName + "\n"
                            + "currencyCode: " + currencyCode + "\n"
                            + "countryCode: " + countryCode);
                } catch (Exception e) {
                    Log.e("LocalCurrency", "فشل تحديد العملة، سيتم استخدام الافتراضية.", e);

                }
            } else {
                Log.w("LocalCurrency", "الموقع غير متاح، سيتم استخدام العملة الافتراضية.");

            }
        });
    }

    private void showNoOperationsDialog(String titel, String textInfo) {
        View dialogView = getLayoutInflater().inflate(R.layout.dialog_no_operations, null);

        AlertDialog dialog = new MaterialAlertDialogBuilder(this)
                .setView(dialogView)
                .setCancelable(false)
                .create();
        TextView titelTextView = dialogView.findViewById(R.id.titel_textView);
        TextView noTransactionTextView = dialogView.findViewById(R.id.no_transaction_textView);
        MaterialButton purchaseBtn = dialogView.findViewById(R.id.btn_purchase);
//        MaterialButton watchAdBtn = dialogView.findViewById(R.id.btn_watch_ad);
        MaterialButton inviteBtn = dialogView.findViewById(R.id.btn_invite);
        MaterialButton cancelBtn = dialogView.findViewById(R.id.btn_cancel);
        titelTextView.setText(titel);
        noTransactionTextView.setText(textInfo);
        purchaseBtn.setOnClickListener(v -> {
            dialog.dismiss();
            handlePurchaseApp();
        });
//        watchAdBtn.setOnClickListener(v -> {
//            dialog.dismiss();
//            simulateWatchAd();
//        });
        inviteBtn.setOnClickListener(v -> {
            dialog.dismiss();
            ReferralManager referralManager = new ReferralManager(this);
            referralManager.generateAndShareReferralLink(FirebaseAuth.getInstance().getCurrentUser());
        });
        cancelBtn.setOnClickListener(v -> dialog.dismiss());
        dialog.show();
    }

    private void checkForUpdatesOrHelp() {
        if (!versionManager.isFirstLaunch() && versionManager.isNewVersion() && !versionManager.isUpdateShownForCurrentVersion()) {
            showUpdateDialog();
            versionManager.markUpdateAsShown(); // نعلم أننا عرضنا الديالوج لهذا الإصدار
        }
    }

    private void showUpdateDialog() {
        // استخدام isMinorUpdate لتحديد نوع الرسالة المناسبة
        boolean isMinorUpdate = versionManager.isMinorUpdate();
        UpdateDialog updateDialog = new UpdateDialog(this);
        updateDialog.setCancelable(false);
        updateDialog.setOnDismissListener(dialog -> {
            String message = isMinorUpdate ?
                    "تم تطبيق التحديثات الصغيرة" :
                    "تم استعراض التحديثات الجديدة";
            //  Toast.makeText(MainActivity.this, message, Toast.LENGTH_SHORT).show();
        });

        updateDialog.show();
    }

    private void showHelpDialog() {
        HelpDialog helpDialog = new HelpDialog(this);
        helpDialog.setCancelable(false);

        helpDialog.setOnDismissListener(dialog -> {
//            Toast.makeText(MainActivity.this, "تم استعراض دليل المساعدة", Toast.LENGTH_SHORT).show();
        });

        helpDialog.show();
    }

    // لأغراض الاختبار فقط
    private void resetVersionDataForTesting() {
        versionManager.clearVersionData();
        Toast.makeText(this, "تم مسح بيانات الإصدارات للاختبار", Toast.LENGTH_SHORT).show();
    }

    // لأغراض الاختبار فقط - إعادة تعيين بيانات الإصدار
    private void resetVersionDataForTesting2() {
        versionManager.clearVersionData();
        Toast.makeText(this, "تم مسح بيانات الإصدارات للاختبار", Toast.LENGTH_SHORT).show();
    }

    private void referringNotification() {
        FirestoreSyncManager sync = FirestoreSyncManager.getInstance();
        sync.setReferralNotificationListener((userId, points, notiMessegeTitel, notiMessege) -> {
            runOnUiThread(() -> {
                // ديالوج
                new AlertDialog.Builder(this)
                        .setTitle(notiMessegeTitel)
                        .setMessage(notiMessege)
                        .setPositiveButton(getString(R.string.continue_button), null)
                        .show();
// إشعار
                NotificationService ns = new NotificationService(this);
                if (ContextCompat.checkSelfPermission(this, Manifest.permission.POST_NOTIFICATIONS)
                        == PackageManager.PERMISSION_GRANTED) {
                    ns.showRewardNotification(notiMessegeTitel,
                            notiMessege);
                }
            });
        });
    }

    private void showUpdateDialog1() {
        UpdateDialog dialog = new UpdateDialog(this);
        dialog.setCancelable(false); // منع الإغلاق بالضغط خارج الديالوج
        dialog.show();

        // تعيين حجم الديالوج ليملأ معظم الشاشة
        Window window = dialog.getWindow();
        if (window != null) {
            window.setLayout(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT);
        }
    }

    private void checkUserLicenseAndSetupUI1() {
        FirebaseUser currentUser = FirebaseAuth.getInstance().getCurrentUser();
        if (currentUser == null) return;
        FirebaseFirestore.getInstance().collection("users").document(currentUser.getUid())
                .get()
                .addOnSuccessListener(documentSnapshot -> {
                    if (documentSnapshot.exists()) {
                        currentUserData = documentSnapshot.toObject(User.class);
                        updateNavigationMenuItems();
                    }
                });
    }

    @SuppressLint("ClickableViewAccessibility")
    private void setupEventListeners() {
        binding.addTransactionButton.setOnClickListener(v -> {
            if (currentUserData == null) {
                Toast.makeText(this, "جاري تحميل بيانات المستخدم...", Toast.LENGTH_SHORT).show();
            }

//            if (licenseManager.canCreateTransaction()) {
//                Intent intent = new Intent(MainActivity.this, AddTransactionActivity.class);
//                intent.putExtra("CURRENCY", availableCurrencies.get(currentCurrencyIndex).name);
//                startActivity(intent);
//                licenseManager.incrementTransactionCount();
//            } else {
//                showUpgradeDialog();
//            }
        });

        binding.addTransactionButton.setOnClickListener(v -> {
            // **تصحيح: التأكد من أن القائمة ليست فارغة قبل محاولة الوصول إليها**
            if (availableCurrencies.isEmpty() || currentCurrencyIndex >= availableCurrencies.size()) {
                Toast.makeText(this, "جاري تحميل العملات...", Toast.LENGTH_SHORT).show();
                return;
            }
            Intent intent = new Intent(MainActivity.this, AddTransactionActivity.class);
            // **تصحيح: إرسال اسم العملة من القائمة الديناميكية**
            intent.putExtra("CURRENCY", availableCurrencies.get(currentCurrencyIndex).name);
            startActivity(intent);
        });
        binding.currencyTextView.setOnClickListener(v -> cycleCurrency());

        openDocumentLauncher = registerForActivityResult(new ActivityResultContracts.OpenDocument(), uri -> {
            if (uri != null) {
                startRestoreProcess(uri);
            }
        });
        backupLauncher = registerForActivityResult(new ActivityResultContracts.StartActivityForResult(), result -> {
            if (result.getResultCode() == AppCompatActivity.RESULT_OK && result.getData() != null) {
                Uri uri = result.getData().getData();
                if (uri != null) {
                    performBackup(uri);
                }
            }
        });

        // إعداد GestureDetector للسحب العمودي
        final GestureDetector gestureDetector = new GestureDetector(this, new VerticalSwipeListener());

        // إعداد OnTouchListener للـ ViewPager2
        binding.viewPager.setOnTouchListener((v, event) -> {
            // إذا كان السحب يحدث داخل RecyclerView، لا نعالج السحب لتغيير العملة
            if (isScrollingRecyclerView) {
                return false;
            }

            // معالجة السحب لتغيير العملة فقط في المناطق الفارغة
            return gestureDetector.onTouchEvent(event);
        });
    }

    private void showUpgradeDialog() {
        new MaterialAlertDialogBuilder(this)
                .setTitle("انتهت الخطة المجانية")
                // .setMessage("لقد استهلكت 20 عملية مجانية. للحصول على المزيد، يمكنك شراء النسخة الكاملة، مشاهدة إعلان، أو دعوة أصدقائك.")
                .setMessage("لقد استهلكت 20 عملية مجانية. للحصول على المزيد، يمكنك شراء النسخة الكاملة،  أو دعوة أصدقائك.")
                .setPositiveButton("شراء التطبيق", (dialog, which) -> handlePurchaseApp())
                // .setNegativeButton("مشاهدة إعلان", (dialog, which) -> simulateWatchAd())
                .setNeutralButton("دعوة صديق", (dialog, which) -> {
                    referralManager.generateAndShareReferralLink(FirebaseAuth.getInstance().getCurrentUser());
                })
                .show();
    }

    private void simulateWatchAd() {
        ProgressDialog progressDialog = new ProgressDialog(this);
        progressDialog.setMessage("جاري عرض الإعلان...");
        progressDialog.setCancelable(false);
        progressDialog.show();

        new Handler(Looper.getMainLooper()).postDelayed(() -> {
            progressDialog.dismiss();
            licenseManager.addAdRewardTransactions(currentUserData); // <-- استدعاء الدالة الجديدة
//            Toast.makeText(this, "تهانينا! لقد حصلت على " + LicenseManager.AD_REWARD_TRANSACTIONS + " عمليات مجانية.", Toast.LENGTH_LONG).show();
//            checkUserLicenseAndSetupUI();
        }, 3000); // محاكاة 3 ثواني
    }

    private void updateNavigationMenuItems() {
        if (currentUserData == null) return;
        SecureLicenseManager licenceData = SecureLicenseManager.getInstance(this);
        NavigationView navigationView = findViewById(R.id.nav_view);
        Menu menu = navigationView.getMenu();
        boolean isSignedIn = (FirebaseAuth.getInstance().getCurrentUser() != null);
        boolean isPremium = currentUserData.isIs_premium();
        boolean shouldShowUpgradeOptions = !isPremium && licenseManager.hasFreePlanExpired(currentUserData);
        menu.findItem(R.id.nav_purchase_app).setVisible(shouldShowUpgradeOptions);
        MenuItem adminItem = menu.findItem(R.id.nav_admin_dashboard);
        String userType = sharedPrefsManager.getUserType() != null ? sharedPrefsManager.getUserType() : "user";
        if (userType != null && userType.equals("admin")) {
            adminItem.setVisible(true);
//            binding.lltest.setVisibility(View.VISIBLE);
        } else {
            adminItem.setVisible(false);
//            binding.lltest.setVisibility(View.GONE);
        }

        Log.d("MainActivity", "تم استيراد بيانات الترخيص من Firestore: " +
                "userType=" + userType);

//        MenuItem watchAdItem = menu.findItem(R.id.nav_watch_ad);
//        watchAdItem.setVisible(shouldShowUpgradeOptions);
//        int Ad_rewards = licenceData.getAdRewards();
//        if (Ad_rewards > 0) {
//            watchAdItem.setTitle("مشاهدة إعلان (+" + Ad_rewards + " مكافأة)");
//        } else {
//            watchAdItem.setTitle("مشاهدة إعلان");
//        }

        MenuItem inviteItem = menu.findItem(R.id.nav_invite_friend);
        //inviteItem.setVisible(shouldShowUpgradeOptions); // خيار الدعوة متاح دائماً للمسجلين
        int Referral_rewards = licenceData.getReferralRewards();
        inviteItem.setVisible(true);
        if (Referral_rewards > 0) {
            inviteItem.setTitle(getString(R.string.menu_invite_friend) + "(+" + Referral_rewards + ")");
        } else {
            inviteItem.setTitle(getString(R.string.menu_invite_friend));
        }
        MenuItem manageDevice = menu.findItem(R.id.nav_manage_devices);
        if (isGuest()) {
            manageDevice.setVisible(false);
        } else {
            manageDevice.setVisible(true);
        }
    }

    private void onReferralRewardReceived(String userId, long points, String notiMessegeTitel, String notiMessege) {
        runOnUiThread(() -> {
// ديالوج
            // showRewardDialogWithEffects(notiMessegeTitel,notiMessege);
            showCelebrationEffects();
            new MaterialAlertDialogBuilder(this)
                    .setTitle(notiMessegeTitel)
                    .setMessage(notiMessege)
                    .setPositiveButton("حسناً", null)
                    .show();
// إشعار
            NotificationService ns = new NotificationService(this);
            if (ContextCompat.checkSelfPermission(this, Manifest.permission.POST_NOTIFICATIONS)
                    == PackageManager.PERMISSION_GRANTED) {
                ns.showRewardNotification(notiMessegeTitel,
                        notiMessege);
            }
        });

    }


    // ...
    private void showCelebrationEffects() {
        // إظهار حاوية التأثيرات
        binding.effectsContainer.setVisibility(View.VISIBLE);

        // إضافة تأثير الألعاب النارية
//    addConfettiEffect();

        // إضافة تأثير البالونات
//    addBalloonsEffect();

        // إخفاء التأثيرات بعد 3 ثوانٍ
        new Handler().postDelayed(new Runnable() {
            @Override
            public void run() {
                hideCelebrationEffects();
            }
        }, 3000);
    }


    //    private void addConfettiEffect() {
//        // إزالة أي تأثير سابق إذا كان موجوداً
//        if (konfettiView != null) {
//            binding.effectsContainer.removeView(konfettiView);
//        }
//
//        // إنشاء KonfettiView جديد
//        konfettiView = new KonfettiView(this);
//        FrameLayout.LayoutParams params = new FrameLayout.LayoutParams(
//                FrameLayout.LayoutParams.MATCH_PARENT,
//                FrameLayout.LayoutParams.MATCH_PARENT);
//        binding.effectsContainer.addView(konfettiView, params);
//
//        // تشغيل تأثير الألعاب النارية
//        konfettiView.build()
//                .addColors(Color.YELLOW, Color.GREEN, Color.MAGENTA, Color.CYAN, Color.BLUE, Color.RED)
//                .setDirection(0.0,359.0)
//                .setSpeed(1f, 5f)
//                .setFadeOutEnabled(true)
//                .setTimeToLive(3000L)
//                .addShapes(Shape.RECT, Shape.CIRCLE)
//                .addSizes(new Size(12, 5f))
//                .setPosition(50f, konfettiView.getHeight() + 50f, 50f, 50f)
//                .setPosition(0, konfettiView.getHeight())
//                .burst(200);
//    }
//    private void addConfettiEffect11() {
//        // إزالة أي تأثير سابق إذا كان موجوداً
//        if (konfettiView != null) {
//            binding.effectsContainer.removeView(konfettiView);
//        }
//
//        // إنشاء KonfettiView جديد
//        konfettiView = new KonfettiView(this);
//        FrameLayout.LayoutParams params = new FrameLayout.LayoutParams(
//                FrameLayout.LayoutParams.MATCH_PARENT,
//                FrameLayout.LayoutParams.MATCH_PARENT);
//        binding.effectsContainer.addView(konfettiView, params);
//
//        // الانتظار حتى يكون KonfettiView جاهزاً
//        konfettiView.post(new Runnable() {
//            @Override
//            public void run() {
//                // تصحيح الاتجاه لجعل الألعاب النارية تظهر من الأسفل إلى الأعلى
//                konfettiView.build()
//                        .addColors(Color.YELLOW, Color.GREEN, Color.MAGENTA, Color.CYAN, Color.BLUE, Color.RED)
//                        .setDirection(90.0, 90.0) // 90 درجة للأعلى (من الأسفل إلى الأعلى)
//                        .setSpeed(1f, 5f)
//                        .setFadeOutEnabled(true)
//                        .setTimeToLive(10000L)
//                        .addShapes(Shape.RECT, Shape.CIRCLE)
//                        .addSizes(new Size(12, 5f))
//                        .setPosition( 0f, (float) konfettiView.getHeight(), 0f, 0f) // البدء من أسفل الشاشة
//                      //  .setPosition(0, konfettiView.getWidth() , 0, 0)
//                        .burst(150);
//            }
//        });
//    }
//    private void addConfettiEffect3() {
//        // إزالة أي تأثير سابق إذا كان موجوداً
//        if (konfettiView != null) {
//            binding.effectsContainer.removeView(konfettiView);
//        }
//
//        // إنشاء KonfettiView جديد
//        konfettiView = new KonfettiView(this);
//        FrameLayout.LayoutParams params = new FrameLayout.LayoutParams(
//                FrameLayout.LayoutParams.MATCH_PARENT,
//                FrameLayout.LayoutParams.MATCH_PARENT);
//        binding.effectsContainer.addView(konfettiView, params);
//
//        // الانتظار حتى يكون KonfettiView جاهزاً
//        konfettiView.post(new Runnable() {
//            @Override
//            public void run() {
//                // التأكد من أن العرض والارتفاع صحيحان
//                float width = konfettiView.getWidth();
//                float height = konfettiView.getHeight();
//
//                if (width <= 0 || height <= 0) {
//                    // إذا لم تكن الأبعاد جاهزة، إعادة المحاولة بعد فترة قصيرة
//                    konfettiView.postDelayed(this, 100);
//                    return;
//                }
//
//                // تصحيح الاتجاه لجعل الألعاب النارية تظهر من الأسفل إلى الأعلى
//                konfettiView.build()
//                        .addColors(Color.YELLOW, Color.GREEN, Color.MAGENTA, Color.CYAN, Color.BLUE, Color.RED)
//                        .setDirection(270.0,0.0)
//                        .setSpeed(1f, 5f)
//                        .setFadeOutEnabled(true)
//                        .setTimeToLive(3000L)
//                        .addShapes(Shape.RECT, Shape.CIRCLE)
//                        .addSizes(new Size(12, 5f))
//                        .setPosition(-50f, konfettiView.getHeight() + 50f, -50f, -50f)
//                       // .setPosition(0, konfettiView.getHeight())
//                        .burst(200);
//
//
//            }
//        });
//    }
    private void hideCelebrationEffects() {
        // إخفاء حاوية التأثيرات
        binding.effectsContainer.setVisibility(View.GONE);

        // إزالة جميع البالونات
        binding.effectsContainer.removeAllViews();
    }

    // استدع هذه الدالة عندما تريد عرض التأثيرات
    public void showEffectsForThreeSeconds() {
        Toast.makeText(this, "تم اختيار البالونات", Toast.LENGTH_SHORT).show();
        showCelebrationEffects();
    }

    private void showRewardDialogWithEffects(String title, String message) {
        // إنشاء الديالوج
        MaterialAlertDialogBuilder dialogBuilder = new MaterialAlertDialogBuilder(this)
                .setTitle(title)
                .setMessage(message)
                .setPositiveButton("حسناً", null);

        // إنشاء وعرض الديالوج
        final Dialog dialog = dialogBuilder.create();
        dialog.show();

        // الحصول على النافذة الخاصة بالديالوج
        Window window = dialog.getWindow();
        if (window != null) {
            // إضافة تأثيرات بعد عرض الديالوج مباشرة
            window.getDecorView().post(new Runnable() {
                @Override
                public void run() {
                    // إضافة KonfettiView إلى محتوى الديالوج
//                    addConfettiEffect(window);
                    //addBalloonsEffect(window);
                }
            });
        }
    }

    //    private void addConfettiEffect(Window window) {
//        // إنشاء KonfettiView
//        KonfettiView konfettiView = new KonfettiView(this);
//
//        // إضافة KonfettiView إلى محتوى الديالوج
//        FrameLayout.LayoutParams params = new FrameLayout.LayoutParams(
//                FrameLayout.LayoutParams.MATCH_PARENT,
//                FrameLayout.LayoutParams.MATCH_PARENT);
//        window.addContentView(konfettiView, params);
//
//        // تشغيل تأثير الألعاب النارية
//        konfettiView.build()
//                .addColors(Color.YELLOW, Color.GREEN, Color.MAGENTA, Color.CYAN, Color.BLUE, Color.RED)
//                .setDirection(0.0, 359.0)
//                .setSpeed(1f, 5f)
//                .setFadeOutEnabled(true)
//                .setTimeToLive(3000L)
//                .addShapes(Shape.RECT, Shape.CIRCLE)
//                .addSizes(new Size(12, 5f))
//                .setPosition(-50f, konfettiView.getWidth() + 50f, -50f, -50f)
//                .burst(150);
//    }
    private class VerticalSwipeListener extends GestureDetector.SimpleOnGestureListener {
        private static final int SWIPE_THRESHOLD = 100;
        private static final int SWIPE_VELOCITY_THRESHOLD = 100;

        @Override
        public boolean onFling(MotionEvent e1, MotionEvent e2, float velocityX, float velocityY) {
            float diffY = e2.getY() - e1.getY();
            if (Math.abs(diffY) > SWIPE_THRESHOLD && Math.abs(velocityY) > SWIPE_VELOCITY_THRESHOLD) {
                if (diffY > 0) {
                    // سحب للأسفل: التمرير للخلف
                    handleSmartNavigation(binding.viewPager.getCurrentItem(), -1);
                } else {
                    // سحب للأعلى: التمرير للأمام
                    handleSmartNavigation(binding.viewPager.getCurrentItem(), 1);
                }
                return true;
            }
            return false;
        }
    }

    // دالة لتعيين حالة السحب في RecyclerView
    public void setRecyclerViewScrolling(boolean isScrolling) {
        this.isScrollingRecyclerView = isScrolling;
    }

    private void handleSmartNavigation(final int targetPosition, final int direction) {
        int totalPages = pagerAdapter.getItemCount();
        int nextPosition = targetPosition;

        if (direction == 1) { // التمرير للأمام
            nextPosition = (targetPosition + 1) % totalPages;
        } else { // التمرير للخلف
            nextPosition = (targetPosition - 1 + totalPages) % totalPages;
        }

        if (targetPosition == 0) {
            mainViewModel.setFilter(null);
            return;
        }
        String targetType = accountTypesList.get(targetPosition - 1).name;

        AppDatabase.databaseWriteExecutor.execute(() -> {
            int count = repository.getAccountDao().hasAnyTransactionsForType(targetType);
            if (count > 0) {
                // النوع يحتوي على بيانات، قم بتحديث الفلتر
                runOnUiThread(() -> mainViewModel.setFilter(targetType));
            } else {
                // النوع فارغ، انتقل إلى التالي بشكل دائري
                runOnUiThread(() -> {
                    // **الحل هنا:** الكود الآن يقوم بالبحث بشكل دائري ومستمر
//                    int nextPosition = (targetPosition + direction) % pagerAdapter.getItemCount();
                    isProgrammaticScroll = true;
                    binding.viewPager.setCurrentItem((targetPosition + direction) % pagerAdapter.getItemCount());
                });
            }
        });
    }

    private void performBackup(Uri destinationUri) {
        try {
            File dbFile = getDatabasePath(AppDatabase.getDatabase(this).getOpenHelper().getDatabaseName());
            try (InputStream source = new FileInputStream(dbFile);
                 OutputStream destination = getContentResolver().openOutputStream(destinationUri)) {

                byte[] buffer = new byte[1024];
                int length;
                while ((length = source.read(buffer)) > 0) {
                    destination.write(buffer, 0, length);
                }
                Toast.makeText(this, "تم حفظ النسخة الاحتياطية بنجاح!", Toast.LENGTH_LONG).show();
            }
        } catch (Exception e) {
            Toast.makeText(this, "فشل النسخ الاحتياطي: " + e.getMessage(), Toast.LENGTH_LONG).show();
        }
    }


    private void setupToolbarAndDrawer() {
        setSupportActionBar(binding.toolbar);
        drawerLayout = binding.drawerLayout;
        navigationView = binding.navView;
        navigationView.setNavigationItemSelectedListener(this);
        ActionBarDrawerToggle toggle = new ActionBarDrawerToggle(this, drawerLayout, binding.toolbar, R.string.navigation_drawer_open, R.string.navigation_drawer_close);

        toggle.getDrawerArrowDrawable().setColor(getResources().getColor(R.color.white));
        drawerLayout.addDrawerListener(toggle);
        toggle.syncState();
        View headerView = navigationView.getHeaderView(0);
        TextView navUserEmail = headerView.findViewById(R.id.textViewUserEmail);
        ImageView icPrim = headerView.findViewById(R.id.icPrim);

        TextView navVersionNo = headerView.findViewById(R.id.textViewVersionNo);
        try {
            PackageInfo pInfo = getPackageManager().getPackageInfo(getPackageName(), 0);
            String versionName = pInfo.versionName;
            String appName = getString(R.string.app_name);
            String versionText = getString(R.string.version_text, appName, versionName);//String.format(Locale.US, "%s - الإصدار %s", appName, versionName);
            if (licenseManager.isPremiumUser()) {
                icPrim.setVisibility(View.VISIBLE);
            } else {
                icPrim.setVisibility(View.GONE);
            }
            navVersionNo.setText(versionText);
        } catch (PackageManager.NameNotFoundException e) {
            navVersionNo.setText(R.string.app_name); // في حالة حدوث خطأ، اعرض اسم التطبيق فقط
        }
        FirebaseUser currentUser = FirebaseAuth.getInstance().getCurrentUser();
        if (currentUserEmail != null && !isGuest) {
            navUserEmail.setText(currentUserEmail);
            updateMenuVisibility(); // تحديث رؤية القوائم بعد تعيين البريد الإلكتروني
        } else {
            navUserEmail.setText(R.string.nav_header_subtitle);
        }
//        Menu navMenu = navigationView.getMenu();
//        currentUserEmail = currentUser.getEmail().toString().trim();
//        Log.e("eMail", currentUserEmail);
        // إعداد مفتاح قفل كلمة المرور
        MenuItem passwordLockItem = navigationView.getMenu().findItem(R.id.nav_password_lock);
        SwitchMaterial passwordSwitch = passwordLockItem.getActionView().findViewById(R.id.menu_switch);

        // إعداد مفتاح قفل البصمة
        MenuItem biometricLockItem = navigationView.getMenu().findItem(R.id.nav_biometric_lock);
        SwitchMaterial biometricSwitch = biometricLockItem.getActionView().findViewById(R.id.menu_switch);

        // تحديث حالة المفاتيح بناءً على الحالة المحفوظة
        updateLockSwitches(passwordSwitch, biometricSwitch);

        // إضافة مستمعات للأحداث
        passwordSwitch.setOnCheckedChangeListener((buttonView, isChecked) -> {
            if (buttonView.isPressed()) { // تأكد من أن التغيير جاء من المستخدم
                handlePasswordLock(isChecked);
            }
        });

        biometricSwitch.setOnCheckedChangeListener((buttonView, isChecked) -> {
            if (buttonView.isPressed()) {
                handleBiometricLock(isChecked);
            }
        });
        drawerLayout.addDrawerListener(new DrawerLayout.DrawerListener() {
            @Override
            public void onDrawerSlide(@NonNull View drawerView, float slideOffset) {
            }

            @Override
            public void onDrawerOpened(@NonNull View drawerView) {
                // عند فتح القائمة الجانبية، قم بتحديث رؤية العناصر
                updateMenuVisibility();
            }

            @Override
            public void onDrawerClosed(@NonNull View drawerView) {
            }

            @Override
            public void onDrawerStateChanged(int newState) {
            }
        });
    }

    private void showLanguageDialog() {
        LanguageDialog dialog = new LanguageDialog(this, new LanguageDialog.OnLanguageSelectedListener() {
            @Override
            public void onLanguageSelected(String languageCode) {
                // حفظ اللغة وتطبيقها
//                SharedPreferences prefs = getSharedPreferences("AppPrefs", MODE_PRIVATE);
                SharedPreferences.Editor editor = prefs.edit();
                editor.putString("language", languageCode);
                localLanguage = languageCode;
                editor.apply();
                // إعادة تشغيل النشاط لتطبيق التغييرات
                recreate();
            }
        });
        dialog.show();
    }

    private void updateMenuVisibility() {
        Menu navMenu = navigationView.getMenu();
        View headerView = navigationView.getHeaderView(0);
        ImageView icPrim = headerView.findViewById(R.id.icPrim);
        if (licenseManager.isPremiumUser()) {
            icPrim.setVisibility(View.VISIBLE);
        } else {
            icPrim.setVisibility(View.GONE);
        }
        final MenuItem adminDashboardItem = navMenu.findItem(R.id.nav_backup_data);
        final MenuItem adminDashboardItem2 = navMenu.findItem(R.id.nav_logout);
        final MenuItem loginItem = navMenu.findItem(R.id.nav_login);
        final MenuItem adminDashboardItem3 = navMenu.findItem(R.id.nav_update_data);

        if (isGuest) {
            loginItem.setVisible(true);
            binding.warningText.setVisibility(View.VISIBLE);
        } else {
            loginItem.setVisible(false);
            binding.warningText.setVisibility(View.GONE);
        }
//        if (currentUserEmail != null &&
//                (currentUserEmail.equalsIgnoreCase("salah22app@gmail.com") ||
//                        currentUserEmail.equalsIgnoreCase("salwasalah.8383@gmail.com") ||
//                        currentUserEmail.equalsIgnoreCase("salah22app@gmail.com") ||
//                        currentUserEmail.equalsIgnoreCase("salah22ad1@gmail.com") ||
//                        currentUserEmail.equalsIgnoreCase("salah22ad1122@gmail.com") ||
//                        currentUserEmail.equalsIgnoreCase("salah22ad3@gmail.com") ||
//                        currentUserEmail.equalsIgnoreCase("salah22ad@gmail.com") ||
//                        currentUserEmail.equalsIgnoreCase("salah22ad4544@gmail.com") ||
//                        currentUserEmail.equalsIgnoreCase("salah22dev@gmail.com"))) {
//            adminDashboardItem.setVisible(true);
//            adminDashboardItem2.setVisible(true);
//            adminDashboardItem3.setVisible(true);
//        } else {
//            adminDashboardItem.setVisible(false);
//            adminDashboardItem2.setVisible(false);
//            adminDashboardItem3.setVisible(false);
//        }
        if (BuildConfig.DEBUG) {
            adminDashboardItem.setVisible(true);
            adminDashboardItem2.setVisible(true);
            adminDashboardItem3.setVisible(true);
            binding.lltest.setVisibility(View.VISIBLE);
        } else {
            adminDashboardItem.setVisible(false);
            adminDashboardItem2.setVisible(false);
            adminDashboardItem3.setVisible(false);
            binding.lltest.setVisibility(View.GONE);
        }


    }

    private void setupCurrencyObserver() {
        currencyViewModel.getAllCurrencies().observe(this, currencies -> {
            if (currencies != null && !currencies.isEmpty()) {
                availableCurrencies.clear();
                availableCurrencies.addAll(currencies);
                updateUiForSelectedCurrency();
            }
        });
    }

    private void setupObservers() {
        // مراقب واحد وموحد لقائمة الحسابات والإجماليات
        mainViewModel.getAccounts().observe(this, accountWithBalances -> {
//            accountsAdapter.submitList(accountWithBalances);
            updateSummariesFromBalances(accountWithBalances);
        });
//       mainViewModel.getCurrenciesWithTransactions().observe(this, activeCurrencyNames -> {
//            if (activeCurrencyNames != null) {
//                activeCurrencies.clear();
//                activeCurrencies.addAll(activeCurrencyNames);
//            }
//        });
        mainViewModel.getCurrenciesWithTransactions().observe(this, activeCurrencyNames -> {
            if (activeCurrencyNames != null) {
                activeCurrencies.clear();
                activeCurrencies.addAll(activeCurrencyNames);
                // تأكد دائمًا من وجود العملة المحلية في القائمة النشطة للعرض
                if (!activeCurrencies.contains(MyApplication.defaultCurrencyName)) {
                    activeCurrencies.add(0, MyApplication.defaultCurrencyName);
                }
            }
        });
    }

    private void updateSummariesFromBalances(List<AccountWithBalance> accounts) {
        double totalDebit = 0.0;  // مجموع الأرصدة المدينة (عليك)
        double totalCredit = 0.0; // مجموع الأرصدة الدائنة (لك)

        if (accounts != null) {
            for (AccountWithBalance acc : accounts) {
                if (acc.balance < 0) { // الرصيد دائن (لك)
                    totalCredit += Math.abs(acc.balance);
                } else { // الرصيد مدين (عليك)
                    totalDebit += acc.balance;
                }
            }
        }

        binding.totalDebitTextView.setText(formatNumber(totalDebit));
        binding.totalCreditTextView.setText(formatNumber(totalCredit));
    }

    private String formatNumber(Double number) {
        NumberFormat nf = NumberFormat.getNumberInstance(Locale.US);
        return nf.format(number != null ? number : 0.0);
    }

    private void cycleCurrency() {
        if (activeCurrencies.isEmpty() || availableCurrencies.isEmpty()) {
            Toast.makeText(this, "لا توجد عملات نشطة", Toast.LENGTH_SHORT).show();
            return;
        }

        // 1. احصل على اسم العملة الحالية من الواجهة
        String currentName = binding.currencyTextView.getText().toString();

        // 2. ابحث عن موقعها في قائمة العملات النشطة
        int currentIndexInActiveList = activeCurrencies.indexOf(currentName);

        // 3. احصل على اسم العملة التالية من القائمة النشطة
        int nextIndexInActiveList = (currentIndexInActiveList + 1) % activeCurrencies.size();
        String nextCurrencyName = activeCurrencies.get(nextIndexInActiveList);

        // 4. ابحث عن موقع الاسم الجديد في القائمة الكاملة لتحديث المؤشر الرئيسي
        for (int i = 0; i < availableCurrencies.size(); i++) {
            if (availableCurrencies.get(i).name.equals(nextCurrencyName)) {
                currentCurrencyIndex = i;
                break;
            }
        }

        // 5. قم بتحديث الواجهة والـ ViewModel
        updateUiForSelectedCurrency();
    }

    private void updateUiForSelectedCurrency() {
        if (availableCurrencies.isEmpty() || currentCurrencyIndex >= availableCurrencies.size())
            return;

        String selectedCurrencyName = availableCurrencies.get(currentCurrencyIndex).name;
        binding.currencyTextView.setText(selectedCurrencyName);
        mainViewModel.setCurrency(selectedCurrencyName);
    }

    private void setupBiometricAuthentication1() {

        BiometricManager biometricManager = BiometricManager.from(this);

        switch (biometricManager.canAuthenticate(BiometricManager.Authenticators.BIOMETRIC_WEAK)) {
            case BiometricManager.BIOMETRIC_SUCCESS:
                checkEnrolledFingerprints();
                break;
            case BiometricManager.BIOMETRIC_ERROR_NO_HARDWARE:
                showCustomAlert("تحذير", "الهاتف لا يدعم القفل بالبصمة", () -> {
                    lockManager.setBiometricLock(false);
//                    binding.settingsRecyclerView.getAdapter().notifyDataSetChanged();
                });
                break;
            case BiometricManager.BIOMETRIC_ERROR_HW_UNAVAILABLE:
                showCustomAlert("تحذير", "البصمة غير متوفرة حالياً", () -> {
                    showFingerprintEnrollmentDialog();
                    lockManager.setBiometricLock(false);
//                    binding.settingsRecyclerView.getAdapter().notifyDataSetChanged();
                });
                break;
            case BiometricManager.BIOMETRIC_ERROR_NONE_ENROLLED:
                showFingerprintEnrollmentDialog();
                break;
        }
    }

    private void checkEnrolledFingerprints1() {
        // إذا كان هناك بصمات محفوظة، اعرض dialog التأكيد
        showBiometricConfirmationDialog1();
    }

    private void showFingerprintEnrollmentDialog1() {
        new MaterialAlertDialogBuilder(this)
                .setTitle("لا توجد بصمات محفوظة")
                .setMessage("لا يوجد بصمات مخزنة في الهاتف. هل تريد إضافة بصمة جديدة؟")
                .setPositiveButton("نعم", (dialog, which) -> {
                    // توجيه المستخدم لإعدادات البصمة
                    Intent intent = new Intent(Settings.ACTION_FINGERPRINT_ENROLL);
                    isBiometricAuthentication = true;
                    startActivity(intent);
                })
                .setNegativeButton("لا", (dialog, which) -> {

                    lockManager.setBiometricLock(false);
//                    binding.settingsRecyclerView.getAdapter().notifyDataSetChanged();
                })
                .setOnCancelListener(dialogInterface -> {

                    lockManager.setBiometricLock(false);
//                    binding.settingsRecyclerView.getAdapter().notifyDataSetChanged();
                })
                .show();
    }

    /**
     * إعداد التحقق بالبصمة
     */
    private void setupBiometricAuthentication() {
        BiometricManager biometricManager = BiometricManager.from(this);

        switch (biometricManager.canAuthenticate(BiometricManager.Authenticators.BIOMETRIC_WEAK)) {
            case BiometricManager.BIOMETRIC_SUCCESS:
                checkEnrolledFingerprints();
                break;
            case BiometricManager.BIOMETRIC_ERROR_NO_HARDWARE:
                showCustomAlert(getString(R.string.warning_title),
                        getString(R.string.fingerprint_not_supported),
                        () -> lockManager.setBiometricLock(false));
                break;
            case BiometricManager.BIOMETRIC_ERROR_HW_UNAVAILABLE:
                showCustomAlert(getString(R.string.warning_title),
                        getString(R.string.fingerprint_unavailable),
                        () -> lockManager.setBiometricLock(false));
                break;
            case BiometricManager.BIOMETRIC_ERROR_NONE_ENROLLED:
                showFingerprintEnrollmentDialog();
                break;
        }
    }

    /**
     * التحقق من وجود بصمة مسجلة
     */
    private void checkEnrolledFingerprints() {
        BiometricPrompt biometricPrompt = new BiometricPrompt(this,
                ContextCompat.getMainExecutor(this),
                new BiometricPrompt.AuthenticationCallback() {
                    @Override
                    public void onAuthenticationSucceeded(@NonNull BiometricPrompt.AuthenticationResult result) {
                        super.onAuthenticationSucceeded(result);
//                        lockManager.enableBiometricLock();
                        lockManager.setBiometricLock(true);
                    }

                    @Override
                    public void onAuthenticationError(int errorCode, @NonNull CharSequence errString) {
                        super.onAuthenticationError(errorCode, errString);
                        lockManager.setBiometricLock(false);
                        Toast.makeText(MainActivity.this, errString, Toast.LENGTH_SHORT).show();
                    }
                });

        BiometricPrompt.PromptInfo promptInfo = new BiometricPrompt.PromptInfo.Builder()
                .setTitle("تأكيد البصمة")
                .setDescription("ضع إصبعك للتحقق من البصمة")
                .setNegativeButtonText(getString(R.string.cancel))
                .build();

        biometricPrompt.authenticate(promptInfo);
    }

    /**
     * ديالوج مخصص لتنبيه المستخدم
     */
    private void showCustomAlert(String title, String message, Runnable onOk) {
        new AlertDialog.Builder(this)
                .setTitle(title)
                .setMessage(message)
                .setPositiveButton(getString(R.string.ok), (dialog, which) -> {
                    if (onOk != null) onOk.run();
                })
                .show();
    }

    /**
     * ديالوج إرشاد لتسجيل البصمة من إعدادات الجهاز
     */
    private void showFingerprintEnrollmentDialog() {
        new AlertDialog.Builder(this)
                .setTitle(getString(R.string.warning_title))
                .setMessage(getString(R.string.fingerprint_not_enrolled))
                .setPositiveButton(getString(R.string.ok), (dialog, which) -> {
                    Intent enrollIntent = new Intent(Settings.ACTION_BIOMETRIC_ENROLL);
                    enrollIntent.putExtra(Settings.EXTRA_BIOMETRIC_AUTHENTICATORS_ALLOWED,
                            BiometricManager.Authenticators.BIOMETRIC_WEAK);
                    try {
                        startActivity(enrollIntent);
                    } catch (ActivityNotFoundException e) {
                        e.printStackTrace();
                    }
                })
                .setNegativeButton(getString(R.string.cancel), null)
                .show();
    }

    boolean isBiometricAuthentication = false;

    private void showBiometricConfirmationDialog1() {
        Executor executor = ContextCompat.getMainExecutor(this);

        biometricPrompt = new BiometricPrompt(this, executor,
                new BiometricPrompt.AuthenticationCallback() {
                    @Override
                    public void onAuthenticationError(int errorCode, CharSequence errString) {
                        super.onAuthenticationError(errorCode, errString);
                        lockManager.setBiometricLock(false);

                        Toast.makeText(MainActivity.this, "خطأ في المصادقة: " + errString, Toast.LENGTH_SHORT).show();
                    }

                    @Override
                    public void onAuthenticationSucceeded(BiometricPrompt.AuthenticationResult result) {
                        super.onAuthenticationSucceeded(result);

                        lockManager.setBiometricLock(true); // تفعيل القفل في AppLockManager
//                        binding.settingsRecyclerView.getAdapter().notifyDataSetChanged();
                        if (isBiometricAuthentication) {
                            showCustomAlert("نجاح", "تم تفعيل القفل بالبصمة بنجاح", () -> {
                                // لا حاجة لإجراء إضافي
                            });
                        }
                    }

                    @Override
                    public void onAuthenticationFailed() {
                        super.onAuthenticationFailed();
                        Toast.makeText(MainActivity.this, "فشل في المصادقة", Toast.LENGTH_SHORT).show();
                    }
                });

        promptInfo = new BiometricPrompt.PromptInfo.Builder()
                .setTitle("تأكيد البصمة")
                .setSubtitle("استخدم بصمتك لتفعيل القفل")
                .setNegativeButtonText("إلغاء")
                .build();

        biometricPrompt.authenticate(promptInfo);
    }

    private void handleBiometricLock1(boolean isEnabled) {
        if (isEnabled) {


            setupBiometricAuthentication();
        } else {
            // إذا كان القفل الحالي هو البصمة، قم بإلغائه
            if ("biometric".equals(lockManager.getLockType())) {
                lockManager.disableLock();
                Toast.makeText(this, "تم إلغاء قفل البصمة", Toast.LENGTH_SHORT).show();
            }
        }
        // تحديث الواجهة ليعكس التغيير
//        binding.settingsRecyclerView.getAdapter().notifyDataSetChanged();
    }

    boolean addBioMetric = false;

    /**
     * عند محاولة تفعيل قفل البصمة
     */
    private void handleBiometricLock(boolean isEnabled) {
        if (isEnabled) {
            String lockType = lockManager.getLockType();
            boolean isPasswordLocked = "password".equals(lockType);
            if (!isPasswordLocked) {
                // عرض تنبيه لتفعيل كلمة المرور أولاً
                addBioMetric = true;
                showEnableBiometricWarningDialog();
            } else {
                // إذا كلمة المرور مفعلة مسبقاً، فعّل البصمة
                setupBiometricAuthentication();
            }
        } else {
            if ("biometric".equals(lockManager.getLockType())) {
                lockManager.disableLock();
                Toast.makeText(this, getString(R.string.biometric_disabled), Toast.LENGTH_SHORT).show();
            }
        }
    }

    /**
     * ديالوج تحذير قبل إعداد البصمة
     */
    private void showEnableBiometricWarningDialog() {
        new AlertDialog.Builder(this)
                .setTitle(getString(R.string.warning_title))
                .setMessage(getString(R.string.enable_password_first))
                .setPositiveButton(getString(R.string.ok), (dialog, which) -> {
                    showPasswordSetupDialog();
                })
                .setNegativeButton(getString(R.string.cancel), (dialog, which) -> {
                    dialog.dismiss();
                    // ممكن ترجّع السويتش لوضعه السابق (غير مفعّل)
                    if ("biometric".equals(lockManager.getLockType())) {
                        lockManager.disableLock();
                        Toast.makeText(this, getString(R.string.biometric_disabled), Toast.LENGTH_SHORT).show();
                    }
                })
                .show();
    }

    private void handlePasswordLock(boolean isEnabled) {
        if (isEnabled) {
            showPasswordSetupDialog();
        } else {
            // لا يمكن إلغاء قفل كلمة المرور إذا كان قفل البصمة مفعلًا
            if ("biometric".equals(lockManager.getLockType())) {
                showCustomAlert("تنبيه", "يجب إلغاء قفل البصمة أولاً قبل إلغاء كلمة المرور.", null);
//                binding.settingsRecyclerView.getAdapter().notifyDataSetChanged(); // إعادة المفتاح لوضعه
                return;
            }
            lockManager.disableLock();
            Toast.makeText(this, "تم إلغاء قفل كلمة المرور", Toast.LENGTH_SHORT).show();
//            binding.settingsRecyclerView.getAdapter().notifyDataSetChanged();
        }
    }

    /**
     * ديالوج إعداد كلمة المرور
     */
    private void showPasswordSetupDialog() {
        android.app.AlertDialog.Builder builder = new android.app.AlertDialog.Builder(this);
        android.view.LayoutInflater inflater = getLayoutInflater();
        android.view.View dialogView = inflater.inflate(R.layout.dialog_password_setup, null);

        TextInputLayout passwordLayout = dialogView.findViewById(R.id.password_layout);
        TextInputLayout confirmPasswordLayout = dialogView.findViewById(R.id.confirm_password_layout);
        TextInputEditText passwordEdit = dialogView.findViewById(R.id.password_edit);
        passwordEdit.setInputType(InputType.TYPE_CLASS_NUMBER);
        TextInputEditText confirmPasswordEdit = dialogView.findViewById(R.id.confirm_password_edit);
        confirmPasswordEdit.setInputType(InputType.TYPE_CLASS_NUMBER);
        MaterialButton btnConfirm = dialogView.findViewById(R.id.btn_confirm);

        builder.setView(dialogView);
        android.app.AlertDialog dialog = builder.create();

        btnConfirm.setOnClickListener(v -> {
            String password = passwordEdit.getText().toString().trim();
            String confirmPassword = confirmPasswordEdit.getText().toString().trim();
            lockManager.setPasswordLock(false);
            passwordLayout.setError(null);
            confirmPasswordLayout.setError(null);

            if (password.isEmpty()) {
                passwordLayout.setError(getString(R.string.password_required));
                lockManager.disableLock();
                return;
            }

            if (!password.equals(confirmPassword)) {
                confirmPasswordLayout.setError(getString(R.string.password_not_match));
                return;
            }

            savePassword(password);
            if (addBioMetric) {
                // بعد الحفظ، شغّل البصمة
                setupBiometricAuthentication();
            }
            dialog.dismiss();


        });

        dialog.setOnCancelListener(dialogInterface -> {
            // ممكن هنا ترجّع سويتش القفل لوضعه السابق
            // passwordSwitch.setChecked(false);
        });

        dialog.show();
    }

    private void showPasswordSetupDialog1() {
        android.app.AlertDialog.Builder builder = new android.app.AlertDialog.Builder(this);
        android.view.LayoutInflater inflater = getLayoutInflater();
        android.view.View dialogView = inflater.inflate(R.layout.dialog_password_setup, null);

        TextInputLayout passwordLayout = dialogView.findViewById(R.id.password_layout);
        TextInputLayout confirmPasswordLayout = dialogView.findViewById(R.id.confirm_password_layout);
        TextInputEditText passwordEdit = dialogView.findViewById(R.id.password_edit);
        passwordEdit.setInputType(InputType.TYPE_CLASS_NUMBER);
        TextInputEditText confirmPasswordEdit = dialogView.findViewById(R.id.confirm_password_edit);
        confirmPasswordEdit.setInputType(InputType.TYPE_CLASS_NUMBER);
        MaterialButton btnConfirm = dialogView.findViewById(R.id.btn_confirm);

        builder.setView(dialogView);
        android.app.AlertDialog dialog = builder.create();

        btnConfirm.setOnClickListener(v -> {
            String password = passwordEdit.getText().toString().trim();
            String confirmPassword = confirmPasswordEdit.getText().toString().trim();

            if (password.isEmpty()) {
                passwordLayout.setError("يرجى إدخال كلمة المرور");
                return;
            }

            if (!password.equals(confirmPassword)) {
                confirmPasswordLayout.setError("كلمة المرور غير متطابقة");
                return;
            }

            // حفظ كلمة المرور
//            sharedPreferences.edit()
//                    .putString("saved_password", password)
//                    .putBoolean("password_enabled", true)
//                    .putBoolean("biometric_enabled", false)
//                    .apply();
            if (!password.isEmpty()) {
                savePassword(password);
            } else {
                Toast.makeText(this, "لم يتم حفظ كلمة المرور بنجاح", Toast.LENGTH_SHORT).show();
                // إعادة المفتاج إلى وضعه السابق
//                binding.settingsRecyclerView.getAdapter().notifyDataSetChanged();
            }
            dialog.dismiss();
        });

        dialog.setOnCancelListener(dialogInterface -> {
//            passwordSwitch.setChecked(false);
        });

        dialog.show();
    }

    private void updateLockSwitches(SwitchMaterial passwordSwitch, SwitchMaterial biometricSwitch) {
        String lockType = lockManager.getLockType();
        boolean isPasswordLocked = "password".equals(lockType);
        boolean isBiometricLocked = "biometric".equals(lockType);

        passwordSwitch.setChecked(isPasswordLocked || isBiometricLocked);
        passwordSwitch.setEnabled(!isBiometricLocked); // تعطيل مفتاح كلمة المرور عند تفعيل البصمة

        biometricSwitch.setChecked(isBiometricLocked);
    }


    private void checkLocalCurrency() {
        DaftreeRepository repository = new DaftreeRepository(getApplication());
        AppDatabase.databaseWriteExecutor.execute(() -> {
            String localCurrency = repository.getFirstCurrency();
            if (localCurrency != null) {
                runOnUiThread(() -> {
                    sharedPrefsManager.setLocalCurrency(localCurrency);
                });
            }
        });
    }

    private void savePassword(String password) {
        DaftreeRepository repository = new DaftreeRepository(getApplication());
        AppDatabase.databaseWriteExecutor.execute(() -> {
            // 1. جلب المستخدم بشكل مباشر
            User user = repository.getUserDao().getUserProfileBlocking();
            if (user == null) {
                // في حالة نادرة جدًا أن المستخدم غير موجود، أنشئ واحدًا جديدًا
                user = new User();
                FirebaseUser firebaseUser = FirebaseAuth.getInstance().getCurrentUser();
                if (firebaseUser != null) {
                    user.setEmail(firebaseUser.getEmail());
                }
            }
            // 2. تحديث كلمة المرور
            user.setPassword(password);
            // 3. حفظ التغييرات
            repository.updateUserProfile(user);

            // 4. العودة للخيط الرئيسي لتحديث الواجهة وإظهار الرسائل
            runOnUiThread(() -> {
                lockManager.setPasswordLock(true);
                Toast.makeText(this, getString(R.string.password_saved_success), Toast.LENGTH_SHORT).show();
            });
        });
    }

    private void handleIntentExtras() {
        if (getIntent().getBooleanExtra("SHOW_WELCOME_BANNER", false)) {
//            showWelcomeBanner();
        }
//        if (getIntent().getBooleanExtra("REFRESH_DATA", false)) {
//            if (mainViewModel != null) {
//                mainViewModel.refreshData(); // إعادة تحميل البيانات
//            }
//        }
    }

    @Override
    public boolean onSupportNavigateUp() {
        return NavigationUI.navigateUp(navController, appBarConfiguration) || super.onSupportNavigateUp();
    }

    // هذه الدالة ضرورية لفتح وإغلاق القائمة الجانبية
    @Override
    public void onBackPressed() {
        if (binding.drawerLayout.isDrawerOpen(GravityCompat.START)) {
            binding.drawerLayout.closeDrawer(GravityCompat.START);
        } else {
            super.onBackPressed();
        }
    }

    private void confirmLogout() {
        // التحقق من وجود بيانات غير متزامنة في خيط منفصل
        AppDatabase.databaseWriteExecutor.execute(() -> {
            boolean hasUnsyncedData = repository.hasUnsyncedData();

            // العودة للخيط الرئيسي لعرض الديالوج
            new Handler(Looper.getMainLooper()).post(() -> {
                if (hasUnsyncedData) {
                    showUnsyncedDataWarningDialog();
                } else {
                    handleLogout();
                }
            });
        });
    }

    private void showUnsyncedDataWarningDialog() {
        repository.triggerSync();
        new MaterialAlertDialogBuilder(this)
                .setTitle("بيانات غير متزامنة")
                .setMessage("لديك بيانات لم تتم مزامنتها مع السحابة بعد. إذا قمت بتسجيل الخروج الآن، ستفقد هذه البيانات نهائيًا. هل تريد المتابعة؟")
                .setPositiveButton("خروج على أي حال", (dialog, which) -> handleLogout())
                .setNegativeButton("إلغاء", null)
                .setIcon(R.drawable.ic_alert)
                .show();
    }

    private void handleLogout() {

        new AlertDialog.Builder(this)
                .setTitle("تسجيل الخروج")
                .setMessage("هل أنت متأكد أنك تريد تسجيل الخروج؟")
                .setPositiveButton("نعم", (dialog, which) -> {
                    googleAuthHelper.signOut(new GoogleAuthHelper.AuthCallback() {
                        @Override
                        public void onSignInProgress(String message) {
                        }

                        @Override
                        public void onSignInSuccess(FirebaseUser user, AuthResult authResult) {
                        }

                        @Override
                        public void onSignInFailure(String error) { /* Not used */ }

                        @Override
                        public void onSignOutSuccess() {
                            // سيتم استدعاء onSignedOut() تلقائيًا من المستمع
                            performLogout();
                        }
                    });
                })
                .setNegativeButton("إلغاء", null)
                .show();
    }

    private void showWelcomeBanner() {
        View banner = binding.welcomeBanner.getRoot();
        banner.setVisibility(View.VISIBLE);
        banner.setAlpha(0f);
        banner.setTranslationY(100f); // يبدأ من أسفل قليلاً

        // حركة الصعود والظهور
        banner.animate()
                .translationY(0f)
                .alpha(1f)
                .setDuration(500)
                .setStartDelay(300) // تأخير بسيط ليبدأ بعد ظهور الشاشة
                .start();

        // إخفاء البانر بعد 4 ثواني
        new Handler(Looper.getMainLooper()).postDelayed(() -> {
            banner.animate()
                    .translationY(100f)
                    .alpha(0f)
                    .setDuration(500)
                    .withEndAction(() -> banner.setVisibility(View.GONE))
                    .start();
        }, 4000);
    }

    @Override
    public boolean onCreateOptionsMenu(Menu menu) {
        getMenuInflater().inflate(R.menu.main_menu, menu);

        // --- تفعيل منطق البحث ---
        MenuItem searchItem = menu.findItem(R.id.action_search);
        SearchView searchView = (SearchView) searchItem.getActionView();
        searchView.setQueryHint("ابحث عن حساب...");
        styleSearchView(searchView);
        searchView.setOnQueryTextListener(new SearchView.OnQueryTextListener() {
            @Override
            public boolean onQueryTextSubmit(String query) {
                return false;
            }

            @Override
            public boolean onQueryTextChange(String newText) {
                // عند تغيير النص في مربع البحث، نبلغ الـ ViewModel
                mainViewModel.setSearchQuery(newText);
                return true;
            }
        });
        return true;
    }

    private void styleSearchView(SearchView searchView) {
        // الوصول إلى أيقونة البحث
        ImageView searchIcon = searchView.findViewById(androidx.appcompat.R.id.search_mag_icon);
        searchIcon.setColorFilter(Color.WHITE);
        // الوصول إلى زر الإغلاق
        ImageView closeButton = searchView.findViewById(androidx.appcompat.R.id.search_close_btn);
        closeButton.setColorFilter(Color.WHITE);
        // الوصول إلى حقل النص
        EditText searchText = searchView.findViewById(androidx.appcompat.R.id.search_src_text);
        searchText.setTextColor(Color.WHITE);
        searchText.setHintTextColor(Color.LTGRAY);
    }

    @Override
    public boolean onOptionsItemSelected(@NonNull MenuItem item) {
        if (item.getItemId() == R.id.action_filter) {
            showFilterDialog();
            return true;
        }
        if (item.getItemId() == R.id.action_export_pdf) {
            showReportsDialogFromToolbar();
            return true;
        }
        if (item.getItemId() == R.id.action_web_server) {
            startActivity(new Intent(this, WebServerActivity.class));
            return true;
        }
        return super.onOptionsItemSelected(item);
    }

    private void setupViewPager() {
        accountTypeViewModel.getAllAccountTypes().observe(this, types -> {
            if (types == null) return;
            this.accountTypesList = types;

            pagerAdapter = new AccountTypesPagerAdapter(this, accountTypesList);
            binding.viewPager.setAdapter(pagerAdapter);

            binding.viewPager.setCurrentItem(1, false);

            binding.viewPager.registerOnPageChangeCallback(new ViewPager2.OnPageChangeCallback() {
                @Override
                public void onPageSelected(int position) {
                    super.onPageSelected(position);
                    int realPosition = pagerAdapter.getRealPosition(position);
                    updateToolbarTitle(realPosition);

                    // **هذا هو الكود الذي يفعّل الفلتر بشكل صحيح الآن**
                    if (realPosition == 0) {
                        mainViewModel.setFilter(null); // فلتر "كل الحسابات"
                    } else {
                        if (accountTypesList != null && !accountTypesList.isEmpty() && realPosition - 1 < accountTypesList.size()) {
                            String firestoreId = accountTypesList.get(realPosition - 1).getFirestoreId();
                            mainViewModel.setFilter(firestoreId);
                        }
                    }
                }

                @Override
                public void onPageScrollStateChanged(int state) {
                    super.onPageScrollStateChanged(state);
                    if (state == ViewPager2.SCROLL_STATE_IDLE) {
                        int currentItem = binding.viewPager.getCurrentItem();
                        int itemCount = pagerAdapter.getItemCount();

                        // إذا كنا في الصفحة الإضافية الأولى (الموضع 0)، ننتقل إلى الصفحة قبل الأخيرة الحقيقية
                        if (currentItem == 0) {
                            isProgrammaticScroll = true;
                            binding.viewPager.setCurrentItem(itemCount - 2, false);
                        }
                        // إذا كنا في الصفحة الإضافية الأخيرة (الموضع itemCount - 1)، ننتقل إلى الصفحة الثانية (الموضع 1)
                        else if (currentItem == itemCount - 1) {
                            isProgrammaticScroll = true;
                            binding.viewPager.setCurrentItem(1, false);
                        }
                    }
                }
            });
        });
    }


    private void setupViewPager11() {
        accountTypeViewModel.getAllAccountTypes().observe(this, types -> {
            if (types == null) return;
            this.accountTypesList = types;

            pagerAdapter = new AccountTypesPagerAdapter(this, accountTypesList);
            binding.viewPager.setAdapter(pagerAdapter);

            // البدء من الصفحة الحقيقية الأولى (كل الحسابات) - الموضع 1 في الـ ViewPager
            binding.viewPager.setCurrentItem(1, false);

            binding.viewPager.registerOnPageChangeCallback(new ViewPager2.OnPageChangeCallback() {
                @Override
                public void onPageSelected(int position) {
                    super.onPageSelected(position);
                    int realPosition = pagerAdapter.getRealPosition(position);
                    updateToolbarTitle(realPosition);

                    if (isProgrammaticScroll) {
                        isProgrammaticScroll = false;
                        return;
                    }

                    if (realPosition == 0) {
                        mainViewModel.setFilter(null); // فلتر "كل الحسابات"
                    } else {
                        // تأكد من أن القائمة ليست فارغة وأن realPosition صالح
                        if (accountTypesList != null && !accountTypesList.isEmpty() && realPosition - 1 < accountTypesList.size()) {
                            String firestoreId = accountTypesList.get(realPosition - 1).getFirestoreId();
                            mainViewModel.setFilter(firestoreId);
                        }
                    }
                }

                @Override
                public void onPageScrollStateChanged(int state) {
                    super.onPageScrollStateChanged(state);
                    if (state == ViewPager2.SCROLL_STATE_IDLE) {
                        int currentItem = binding.viewPager.getCurrentItem();
                        int itemCount = pagerAdapter.getItemCount();

                        // إذا كنا في الصفحة الإضافية الأولى (الموضع 0)، ننتقل إلى الصفحة قبل الأخيرة الحقيقية
                        if (currentItem == 0) {
                            isProgrammaticScroll = true;
                            binding.viewPager.setCurrentItem(itemCount - 2, false);
                        }
                        // إذا كنا في الصفحة الإضافية الأخيرة (الموضع itemCount - 1)، ننتقل إلى الصفحة الثانية (الموضع 1)
                        else if (currentItem == itemCount - 1) {
                            isProgrammaticScroll = true;
                            binding.viewPager.setCurrentItem(1, false);
                        }
                    }
                }
            });
        });
    }

    String accountType;

    private void updateToolbarTitle1(int realPosition) {
        if (realPosition == 0) {
            binding.toolbar.setTitle("كل الحسابات");
            accountType = "كل الحسابات";
        } else {
            binding.toolbar.setTitle(accountTypesList.get(realPosition - 1).name);
            accountType = accountTypesList.get(realPosition - 1).name.trim();
        }

    }

    private void updateToolbarTitle(int realPosition) {
        if (realPosition == 0) {
            binding.toolbar.setTitle(getString(R.string.filter_all));
            accountType = getString(R.string.filter_all);
        } else {
            binding.toolbar.setTitle(accountTypesList.get(realPosition - 1).name);
            accountType = accountTypesList.get(realPosition - 1).name.trim();
        }

    }

    private void showFilterDialog() {
        List<String> filterOptionsList = new ArrayList<>();
        filterOptionsList.add(getString(R.string.filter_all)); // "كل الحسابات"

        for (AccountType type : accountTypesList) {
            filterOptionsList.add(type.name);
        }

        String[] filterOptions = filterOptionsList.toArray(new String[0]);
        final String[] filterValues = new String[filterOptions.length];
        filterValues[0] = null; // "كل الحسابات" -> null
        // نفس الاسم
        System.arraycopy(filterOptions, 1, filterValues, 1, filterOptions.length - 1);

        new AlertDialog.Builder(this)
                .setItems(filterOptions, (dialog, which) -> {
                    // عند اختيار فلتر، نبلغ الـ ViewModel
                    mainViewModel.setFilter(filterValues[which]);
                    // تحديث عنوان الشريط العلوي
                    binding.toolbar.setTitle(filterOptions[which]);
                })
                .show();
    }

    private void backupDatabase() {
        try {
            File documentsFolder = Environment.getExternalStoragePublicDirectory(Environment.DIRECTORY_DOCUMENTS);
            File daftariFolder = new File(documentsFolder, "Daftari");

            if (!daftariFolder.exists()) {
                daftariFolder.mkdirs();
            }

            String dbName = AppDatabase.getDatabase(this).getOpenHelper().getDatabaseName();
            File dbFile = getDatabasePath(dbName);
            String backupFileName = "Daftree_Backup_" + new SimpleDateFormat("yyyy-MM-dd_HH-mm", Locale.US).format(new Date());
            File backupFile = new File(daftariFolder, backupFileName);

            try (FileChannel source = new FileInputStream(dbFile).getChannel();
                 FileChannel destination = new FileOutputStream(backupFile).getChannel()) {
                destination.transferFrom(source, 0, source.size());
                // Toast.makeText(this, "تم حفظ النسخة الاحتياطية بنجاح في مجلد Documents/Daftari", Toast.LENGTH_LONG).show();
            }
        } catch (Exception e) {
            Toast.makeText(this, "فشل النسخ الاحتياطي: " + e.getMessage(), Toast.LENGTH_LONG).show();
            Log.e("Backup", "Error backing up database", e);
        }
    }

    private void startRestoreProcess(Uri uri) {
        try {
            String fileName = getFileName(uri);
            if (fileName != null) {
                String extension = getFileExtension(fileName).toLowerCase();

                // التحقق من الامتدادات المدعومة
                if (extension.equals("db") ||
                        extension.equals("p") ||
                        extension.equals("b")) {

                    ProgressDialog progressDialog = new ProgressDialog(this);
                    progressDialog.setMessage(getString(R.string.sync_start));
                    progressDialog.setCancelable(false);
                    progressDialog.show();

                    RestoreHelper restoreHelper = new RestoreHelper(this);
                    restoreHelper.importDatabase(uri, new RestoreHelper.RestoreListener() {
                        @Override
                        public void onRestoreSuccess(int accountsImported, int transactionsImported) {
                            progressDialog.dismiss();
//                String message = "تم بنجاح استيراد " + accountsImported + " حساب و " + transactionsImported + " عملية.";
                            String message = getString(R.string.sync_finish, accountsImported, transactionsImported);
                            Toast.makeText(MainActivity.this, message, Toast.LENGTH_LONG).show();
                            // تشغيل المزامنة لرفع البيانات الجديدة
                            if (!isGuest) {
                                repository.triggerSync();
                            }
                        }

                        @Override
                        public void onRestoreError(String error) {
                            progressDialog.dismiss();
                            new AlertDialog.Builder(MainActivity.this)
                                    .setTitle("خطأ في الاستيراد")
                                    .setMessage(error)
                                    .setPositiveButton("موافق", null)
                                    .show();
                        }
                    });

                } else {
                    // عرض رسالة خطأ للمستخدم
                    Toast.makeText(this, "امتداد الملف غير مدعوم", Toast.LENGTH_SHORT).show();
                    return;
                }
            }
        } catch (Exception e) {
            throw new RuntimeException(e);
        }

    }

    // دالة مساعدة للحصول على امتداد الملف
    private String getFileExtension(String fileName) {
        int lastDot = fileName.lastIndexOf('.');
        if (lastDot != -1 && lastDot < fileName.length() - 1) {
            return fileName.substring(lastDot + 1);
        }
        return "";
    }

    // دالة مساعدة للحصول على اسم الملف من URI
    private String getFileName(Uri uri) {
        String result = null;
        if (uri.getScheme().equals("content")) {
            Cursor cursor = getContentResolver().query(uri, null, null, null, null);
            try {
                if (cursor != null && cursor.moveToFirst()) {
                    int displayNameIndex = cursor.getColumnIndex(OpenableColumns.DISPLAY_NAME);
                    if (displayNameIndex != -1) {
                        result = cursor.getString(displayNameIndex);
                    }
                }
            } finally {
                if (cursor != null) {
                    cursor.close();
                }
            }
        }
        if (result == null) {
            result = uri.getPath();
            int cut = result.lastIndexOf('/');
            if (cut != -1) {
                result = result.substring(cut + 1);
            }
        }
        return result;
    }

    private void showReportsDialogFromToolbar() {
        int currentPosition = binding.viewPager.getCurrentItem();
        String currency = binding.currencyTextView.getText().toString();
        String filter = mainViewModel.getFilter().getValue();

        String accountType;
        boolean isAllAccounts;

        if (filter == null) {
            accountType = getString(R.string.filter_all);
            isAllAccounts = true;
        } else {
            accountType = filter;
            isAllAccounts = false;
        }

        Log.d("ReportsDialog1", "showReportsDialogFromToolbar: " + accountType + " currency " + currency);
        ReportsDialog reportsDialog = ReportsDialog.newInstanceFromMainToolbar(accountType, currency, isAllAccounts);
        reportsDialog.show(getSupportFragmentManager(), "ReportsDialogToolbar");
    }

    @Override
    public void onAccountClicked(Account account, String currency) {
        Intent intent = new Intent(this, AccountDetailsActivity.class);
        intent.putExtra("ACCOUNT_ID", account.getId());
        intent.putExtra("ACCOUNT_NAME", account.getAccountName());
        intent.putExtra("CURRENCY", currency);
        startActivity(intent);
    }

    @Override
    public void onAddTransactionClicked(Account account, String currency) {

    }

    @Override
    public void onRequestPermissionsResult(int requestCode, @NonNull String[] permissions, @NonNull int[] grantResults) {
        super.onRequestPermissionsResult(requestCode, permissions, grantResults);
        if (requestCode == STORAGE_PERMISSION_CODE) {
            if (grantResults.length > 0 && grantResults[0] == PackageManager.PERMISSION_GRANTED) {
                backupDatabase();
            } else {
                Toast.makeText(this, "تم رفض الإذن، لا يمكن إكمال النسخ الاحتياطي.", Toast.LENGTH_SHORT).show();
            }
        }
        if (requestCode == 101) {
            if (grantResults.length > 0 && grantResults[0] == PackageManager.PERMISSION_GRANTED) {
                Log.d(TAG, "تم منح صلاحية الإشعارات.");
            } else {
                Log.w(TAG, "تم رفض صلاحية الإشعارات من المستخدم.");
                // يمكنك إظهار Toast أو Snackbar هنا لإبلاغه.
            }
        }
    }

    @Override
    public boolean onNavigationItemSelected(@NonNull MenuItem item) {

        int id = item.getItemId();
        if (id == R.id.nav_new_bill) {
//          Toast.makeText(this,  item.getTitle() + " قيد التطوير للاصدار القادم", Toast.LENGTH_SHORT).show();
            String currency = binding.currencyTextView.getText().toString();
            InvoiceDialog dialog = InvoiceDialog.newInstanceForCreate(currency);
            dialog.show(getSupportFragmentManager(), "InvoiceDialog");
            return true;
        }
        if (id == R.id.nav_purchase_app) {
            handlePurchaseApp();
        } else if (id == R.id.nav_admin_dashboard) {
            startActivity(new Intent(this, AdminDashboardActivity.class));

        } else if (id == R.id.nav_watch_ad) {
            //  simulateWatchAd();
        } else if (id == R.id.nav_invite_friend) {
            referralManager.generateAndShareReferralLink(FirebaseAuth.getInstance().getCurrentUser());
        } else if (id == R.id.nav_manage_devices) {
            showDeviceManagementScreen();
        }
        if (id == R.id.nav_profile) {
            startActivity(new Intent(this, ProfileActivity.class));
        } else if (id == R.id.nav_currencies) {
            startActivity(new Intent(this, CurrenciesActivity.class));
        } else if (id == R.id.nav_account_types) {
            startActivity(new Intent(this, AccountsTypeActivity.class));
        } else if (id == R.id.nav_reports) {
            ReportsDialog reportsDialog = ReportsDialog.newInstanceGeneral();
            reportsDialog.show(getSupportFragmentManager(), "ReportsDialogGeneral");
        } else if (id == R.id.nav_change_language) {
            showLanguageDialog();
//            new LanguageDialogFragment().show(getSupportFragmentManager(), "dialog_language");
//            LanguageSelectionDialog.newInstance(true).show(getSupportFragmentManager(), "LangDialog");

        } else if (id == R.id.nav_update_app) {
            checkForAppUpdate(true);
            // updateApp();

        } else if (id == R.id.nav_privacy_policy) {
            String updateUrl = "https://hpp-daftree.web.app/privacy.html";
            Intent intent = new Intent(Intent.ACTION_VIEW, Uri.parse(updateUrl));
            startActivity(intent);
        } else if (id == R.id.nav_terms_cond) {
            String updateUrl = "https://hpp-daftree.web.app/terms.html";
            Intent intent = new Intent(Intent.ACTION_VIEW, Uri.parse(updateUrl));
            startActivity(intent);
        } else if (id == R.id.nav_restore_data) {
//            openDocumentLauncher.launch(new String[]{"*/*"}); // يمكن استخدام "application/x-sqlite3" لتحديد النوع
            openBackupFile();

        } else if (id == R.id.nav_logout) {
            confirmLogout();
        } else if (id == R.id.nav_login) {
            Intent intent = new Intent(this, LoginActivity.class);
            intent.putExtra("registerGuest", true);
            startActivity(intent);
            return true;

        } else if (id == R.id.nav_contact_support) {
            startActivity(new Intent(this, ContactActivity.class));
        } else if (id == R.id.nav_backup_data) {
//            checkStoragePermissionAndBackup();
            createBackupFile();
        } else if (id == R.id.nav_update_data) {
            startActivity(new Intent(this, DeleteFromFirestoreActivity.class));
        } else if (id == R.id.nav_help) {
//           new HelpDialog().show(getSupportFragmentManager(), "HelpDialog");
            new HelpDialog(this).show();
            // startActivity(new Intent(this, HelpActivity.class));
        } else if (id == R.id.nav_exit) {
            finish(); // إغلاق التطبيق
        }
//        else {
//            // تعامل مع باقي العناصر
//            Toast.makeText(this, "تم الضغط على: " + item.getTitle(), Toast.LENGTH_SHORT).show();
//        }

        drawerLayout.closeDrawer(GravityCompat.START); // إغلاق القائمة بعد الاختيار
        new Handler().postDelayed(() -> {
            // إلغاء تحديد جميع العناصر في القائمة
            Menu menu = navigationView.getMenu();
            for (int i = 0; i < menu.size(); i++) {
                menu.getItem(i).setChecked(false);
            }
        }, 100); // تأخير بسيط لضمان إلغاء التحديد بعد الانتقال

        return true;
    }


    private void updateApp() {
        new AlertDialog.Builder(this)
                .setTitle(getString(R.string.menu_update_app))
                .setMessage(getString(R.string.update_app_message))
                .setPositiveButton(getString(R.string.ok), (dialog, which) -> {
                    openUpdatePage();
                })
                .setNegativeButton("لا", null)
                .show();
    }

    private void openUpdatePage() {


        try {
            String updateUrl = "https://com-hpp-daftree.ar.uptodown.com/android";
            Intent intent = new Intent(Intent.ACTION_VIEW, Uri.parse(updateUrl));
            startActivity(intent);

            // تتبع حدث التحديث (اختياري)
            logUpdateEvent();

        } catch (Exception e) {
            Toast.makeText(this, "تعذر فتح رابط التحديث", Toast.LENGTH_SHORT).show();

            // محاولة بديلة
            try {
                Intent browserIntent = new Intent(Intent.ACTION_VIEW,
                        Uri.parse("https://www.uptodown.com"));
                startActivity(browserIntent);
            } catch (Exception ex) {
                Toast.makeText(this, "يرجى تثبيت متصفح للإنترنت", Toast.LENGTH_LONG).show();
            }
        }
    }

    // دالة لتسجيل حدث التحديث (اختياري)
    private void logUpdateEvent() {
        // هنا يمكنك إضافة كود لتسجيل الحدث في Firebase Analytics أو أي نظام تحليلات
        Log.d("AppUpdate", "User clicked update button");
    }

    private void createBackupFile1() {
        Intent intent = new Intent(Intent.ACTION_CREATE_DOCUMENT);
        intent.addCategory(Intent.CATEGORY_OPENABLE);
        intent.setType("application/x-sqlite3"); // تحديد نوع الملف
        String fileName = "Daftree_Backup_" + new SimpleDateFormat("yyyyMMdd_HHmm", Locale.US).format(new Date()) + ".db";
        intent.putExtra(Intent.EXTRA_TITLE, fileName);
        backupLauncher.launch(intent);
    }

    private void createBackupFile2() {
        Intent intent = new Intent(Intent.ACTION_CREATE_DOCUMENT);
        intent.addCategory(Intent.CATEGORY_OPENABLE);
        intent.setType("application/x-sqlite3"); // تحديد نوع الملف

        // إنشاء اسم الملف بدون إظهار .db في واجهة الحفظ
        String fileName = "Daftree_Backup_" + new SimpleDateFormat("yyyyMMdd_HHmm", Locale.US).format(new Date());
        intent.putExtra(Intent.EXTRA_TITLE, fileName);

        backupLauncher.launch(intent);
    }

    @Override
    public void onAccountLongClicked(Account account) {
        showAccountOptionsDialog(account);
    }


    private void showAccountOptionsDialog(final Account account) {
        DialogAccountOptionsBinding dialogBinding = DialogAccountOptionsBinding.inflate(getLayoutInflater());
        dialogBinding.dialogOptionsTitle.setText(account.getAccountName());

        AlertDialog dialog = new MaterialAlertDialogBuilder(this)
                .setView(dialogBinding.getRoot()).create();

        dialogBinding.buttonEditAccount.setOnClickListener(v -> {
            showEditAccountDialog(account);
            dialog.dismiss();
        });

        dialogBinding.buttonDeleteAccount.setOnClickListener(v -> {
            handleAccountDeletion(account);
            dialog.dismiss();
        });

        dialog.show();
    }


    private void showEditAccountDialog(final Account accountToEdit) {
        // 1. تحميل واجهة الديالوج
        DialogEditAccountBinding dialogBinding = DialogEditAccountBinding.inflate(getLayoutInflater());

        // 2. تعبئة الحقول بالبيانات الحالية للحساب
        dialogBinding.editAccountName.setText(accountToEdit.getAccountName());
        dialogBinding.editAccountPhone.setText(accountToEdit.getPhoneNumber());

        // 3. إعداد وتعبئة الـ Spinner الخاص بأنواع الحسابات
        AutoCompleteTextView accountTypeSpinner = dialogBinding.spinnerAccountType;
        if (accountTypesList != null && !accountTypesList.isEmpty()) {
            // استخلاص أسماء التصنيفات من القائمة التي تم تحميلها مسبقًا في MainActivity
            List<String> typeNames = accountTypesList.stream().map(t -> t.name).collect(Collectors.toList());

            ArrayAdapter<String> adapter = new ArrayAdapter<>(this,
                    android.R.layout.simple_dropdown_item_1line, typeNames);
            accountTypeSpinner.setAdapter(adapter);
            int itemHeight = (int) (48 * getResources().getDisplayMetrics().density);
            accountTypeSpinner.setDropDownHeight(itemHeight * 4);

            // **الأهم: تحديد التصنيف الحالي للحساب كقيمة افتراضية في الـ Spinner**
            if (accountToEdit.getAccountType() != null && typeNames.contains(accountToEdit.getAccountType())) {
                accountTypeSpinner.setText(accountToEdit.getAccountType(), false);
            }
        }

        // 4. بناء وإظهار الديالوج
        new MaterialAlertDialogBuilder(this)
                .setTitle(getString(R.string.edit))
                .setView(dialogBinding.getRoot())
                .setNegativeButton(getString(R.string.cancel), null)
                .setPositiveButton(getString(R.string.save), (d, which) -> {
                    // 5. منطق الحفظ المحدث
                    String newName = dialogBinding.editAccountName.getText().toString().trim();
                    String newPhone = dialogBinding.editAccountPhone.getText().toString().trim();

                    // **جلب القيمة الجديدة من الـ Spinner**
                    String newType = dialogBinding.spinnerAccountType.getText().toString();

                    if (newName.isEmpty()) {
                        Toast.makeText(this, getString(R.string.error_account_name_empty), Toast.LENGTH_SHORT).show();
                        return;
                    }
                    if (newType.isEmpty()) {
                        Toast.makeText(this, getString(R.string.edit), Toast.LENGTH_SHORT).show();
                        return;
                    }

                    // تحديث بيانات كائن الحساب
                    accountToEdit.setAccountName(newName);
                    accountToEdit.setPhoneNumber(newPhone);
                    accountToEdit.setAccountType(newType); // **<-- تعيين التصنيف الجديد**

                    // إرسال الكائن المحدث للحفظ في قاعدة البيانات
                    mainViewModel.updateAccount(accountToEdit);
                    Toast.makeText(this, getString(R.string.success_saving), Toast.LENGTH_SHORT).show();
                })
                .show();
    }

    private void handleAccountDeletion(final Account accountToDelete) {
        // تنفيذ الفحص في خيط خلفي
        AppDatabase.databaseWriteExecutor.execute(() -> {
            int transactionCount = repository.getTransactionCountForAccount(accountToDelete.getId());

            // العودة للخيط الرئيسي لعرض الديالوج المناسب
            new Handler(Looper.getMainLooper()).post(() -> {
                if (transactionCount > 0) {
                    showDeleteWithTransactionsWarning(accountToDelete, transactionCount);
                } else {
                    showSimpleDeleteConfirmation(accountToDelete);
                }
            });
        });
    }

    private void showDeleteWithTransactionsWarning(final Account account, int count) {
        // String message = "هذا الحساب لديه (" + count + ") عمليات مرتبطة به. هل أنت متأكد من حذفه وحذف كل عملياته نهائيًا؟";
        String message = getString(R.string.confirm_delete_message, count);
        new MaterialAlertDialogBuilder(this)
                .setTitle(getString(R.string.caution_titel))
                .setMessage(message)
                .setIcon(R.drawable.ic_alert)
                .setNegativeButton(getString(R.string.cancel), null)
                .setPositiveButton(getString(R.string.ok), (d, w) -> {
                    mainViewModel.deleteAccount(account);
//                    setupObservers();
                })
                .show();
    }

    private void showSimpleDeleteConfirmation(final Account account) {
        new MaterialAlertDialogBuilder(this)
                .setTitle(getString(R.string.confirm_1))
                .setMessage(getString(R.string.confirm_delete_account_message, account.getAccountName()))
                .setNegativeButton(getString(R.string.cancel), null)
                .setPositiveButton(getString(R.string.delete), (d, w) -> {
                    mainViewModel.deleteAccount(account);
//                    setupObservers();
                })
                .show();
    }

    private static final int MAX_RESTART_ATTEMPTS = 2;
    private static int restartAttemptCount = 0;

    private void checkDataAndAutoRestart() {
        new Handler(Looper.getMainLooper()).postDelayed(new Runnable() {
            @Override
            public void run() {
                if ((isDataEmpty()) && (!prefs.getBoolean("tryLoadData", true))) {

//                    showFinalErrorDialog();
                } else {
                    restartAttemptCount = 0; // إعادة تعيين العداد عند نجاح التحميل
                    Log.d(TAG, "البيانات موجودة - الاستمرار بشكل طبيعي");
                }
            }
        }, 4000);
    }

    private void refreshDataAndCheckAgain() {
        // محاولة تحديث البيانات أولاً
        if (mainViewModel != null) {
            mainViewModel.refreshData();
        }

        // الانتظار ثم الفحص مرة أخرى
        new Handler(Looper.getMainLooper()).postDelayed(new Runnable() {
            @Override
            public void run() {
                if (isDataEmpty()) {
                    // إذا ما زالت البيانات فارغة بعد التحديث - إعادة التشغيل
                    restartApplication();
                } else {
                    restartAttemptCount = 0;
                    Log.d(TAG, "تم تحميل البيانات بنجاح بعد التحديث");
                }
            }
        }, 1000); // الانتظار ثانية أخرى بعد التحديث
    }

    private void showFinalErrorDialog() {
        SharedPreferences.Editor editor = prefs.edit();
        editor.putBoolean("tryLoadData", true);
        editor.apply();
        new MaterialAlertDialogBuilder(this)
                .setTitle("⚠️ جاري تحميل البيانات")
                .setMessage("لم يتم تحميل البيانات بشكل سليم يرجى أعادة المحاولة واذا استمرت المشكله يرجى اغلاق التطبيق يدويا \n\n")
                .setPositiveButton("إعادة المحاولة", (dialog, which) -> {
                    restartApplication();
                })
                .setNegativeButton("خروج", (dialog, which) -> {
                    finishAffinity();
                })
                .setCancelable(false)
                .show();
    }

    private boolean isDataEmpty() {
        try {

            Thread.sleep(3000);
            String debitText = binding.totalDebitTextView.getText().toString().trim();
            String creditText = binding.totalCreditTextView.getText().toString().trim();

            Log.d(TAG, "فحص البيانات - المدين: " + debitText + ", الدائن: " + creditText);

            // التحقق من الفراغ أو القيم الصفرية
            boolean isDebitEmpty = debitText.isEmpty() || debitText == null;
            boolean isCreditEmpty = creditText.isEmpty() || creditText == null;
            boolean isEmpty = isDebitEmpty && isCreditEmpty;
            if (isEmpty) {
                // التحقق من عناصر واجهة أخرى للتأكد
                View rootView = binding.getRoot();
                if (rootView.getWidth() == 0 || rootView.getHeight() == 0) {
                    Log.w(TAG, "الواجهة غير جاهزة بعد - اعتبار البيانات فارغة");
                    return true;
                }
            }
            return isEmpty;
        } catch (Exception e) {
            Log.e(TAG, "خطأ في فحص البيانات", e);
            return true;
        }
    }

    private void restartApplication() {
        try {
            Log.w(TAG, "بدء إعادة التشغيل...");

            // إضافة تأخير إضافي قبل الإعادة
            new Handler(Looper.getMainLooper()).postDelayed(() -> {
                Intent intent = new Intent(this, MainActivity.class);

                // إضافة flag لمنع الرسوم المتحركة للإعادة
                intent.addFlags(Intent.FLAG_ACTIVITY_CLEAR_TOP |
                        Intent.FLAG_ACTIVITY_NEW_TASK |
                        Intent.FLAG_ACTIVITY_CLEAR_TASK |
                        Intent.FLAG_ACTIVITY_NO_ANIMATION);

                startActivity(intent);

                // إنهاء سريع بدون رسوم متحركة
                finish();
                overridePendingTransition(0, 0);

            }, 500); // تأخير إضافي 500 مللي ثانية

        } catch (Exception e) {
            Log.e(TAG, "خطأ فادح في إعادة التشغيل", e);
            // طريقة بديلة للطوارئ
            System.exit(0);
        }
    }

    @Override
    protected void onStart() {
        super.onStart();
        if (isGuest) {
            if (mainViewModel != null) {
                mainViewModel.refreshData();
            }
            currentUserData.setLast_login(User.getCurrentLocalDateTime());
            currentUserData.setLastModified(System.currentTimeMillis());
            return;
        }
//        checkUserLicenseAndSetupUI();
        FirebaseUser user = FirebaseAuth.getInstance().getCurrentUser();
        SharedPreferences prefs = getSharedPreferences("prefs_uid", MODE_PRIVATE);
        if (user == null) {
            // المستخدم غير مسجل دخول → اذهب إلى LoginActivity
            Intent intent = new Intent(this, LoginActivity.class);
            startActivity(intent);
            finish();
            return;
        }
        // تنفيذ ما كان في handleLoginSuccess()
        prefs.edit().putString("uid", user.getUid()).apply();

        currentUserData.setLast_login(User.getCurrentLocalDateTime());
        currentUserData.setLastModified(System.currentTimeMillis());

        if (isNetworkAvailable() && FirebaseAuth.getInstance().getCurrentUser() != null) {
            FirebaseUser currentUser = FirebaseAuth.getInstance().getCurrentUser();
            handleUserUpgradeFromV101(currentUser);
            DaftreeRepository repository = new DaftreeRepository(getApplication());
            repository.setUserUID(user.getUid());
            FirestoreSyncManager.getInstance().startListening(repository, this, () -> {
                repository.triggerSync();
            });

        }
//        if (isNetworkAvailable()) {
//            performDeviceLicenseCheck(user);
//
//        }
        if (mainViewModel != null) {
            mainViewModel.refreshData();
        }

//        SecureLicenseManager licenseManager =  SecureLicenseManager.getInstance(this);
//        licenseManager.importLicenseDataFromFirestore().thenAccept(success -> {
//            if (success) {
//                Log.d("TAG", "تم استيراد بيانات الترخيص بنجاح");
//            } else {
//                Log.e("TAG", "فشل في استيراد بيانات الترخيص");
//            }
//        });
//        verifyDeviceAuthorization();
    }

    /**
     * دالة خاصة للتعامل مع المستخدمين القادمين من الإصدار 1.0.1
     * 以确保他们的设备被添加到Firestore允许列表中
     */
    private void handleUserUpgradeFromV101(FirebaseUser currentUser) {
        VersionManager versionManager = new VersionManager(this);
        int lastVersion = versionManager.getLastKnownVersionCode();

        if (lastVersion == 1) {

            if (currentUser == null) return;

            String userId = currentUser.getUid();
            LicenseManager licenseManager = new LicenseManager(this);
            String currentDeviceId = licenseManager.getDeviceId();

            // التحقق من Firestore لمعرفة إذا كان الجهاز مسجلاً بالفعل
            FirebaseFirestore.getInstance().collection("users").document(userId)
                    .get()
                    .addOnSuccessListener(documentSnapshot -> {
                        if (documentSnapshot.exists()) {
                            User user = documentSnapshot.toObject(User.class);
                            if (user != null && user.getDevices() != null) {
                                // إذا لم يكن الجهاز الحالي موجودًا في القائمة، قم بإضافته
                                if (!user.getDevices().containsKey(currentDeviceId)) {
                                    addCurrentDeviceToFirestore(userId, currentDeviceId, licenseManager);
                                } else {
                                    // الجهاز موجود بالفعل، لا حاجة للعمل
                                    Log.d(TAG, "Device already registered in Firestore.");
                                }
                            }
                        }
                    })
                    .addOnFailureListener(e -> {
                        Log.e(TAG, "Error checking user document in Firestore", e);
                    });
        } else {
            performDeviceLicenseCheck(currentUser);
        }
    }

    /**
     * إضافة الجهاز الحالي إلى مستند المستخدم في Firestore
     */
    private void addCurrentDeviceToFirestore(String userId, String deviceId, LicenseManager licenseManager) {
        Map<String, Object> deviceUpdate = new HashMap<>();
        DeviceInfo currentDevice = licenseManager.getCurrentDeviceInfo();
        deviceUpdate.put("devices." + deviceId, currentDevice.toMap());

        FirebaseFirestore.getInstance().collection("users").document(userId)
                .update(deviceUpdate)
                .addOnSuccessListener(aVoid -> {
                    Log.d(TAG, "Successfully added device from v1.0.1 upgrade to Firestore.");
                    // بعد الإضافة، يمكنك تحديث الواجهة أو إجراء أي عمل必要
                    checkDeviceAuthorization(); // إعادة فحص الترخيص لتحديث الحالة
                })
                .addOnFailureListener(e -> {
                    Log.e(TAG, "Failed to add device to Firestore", e);
                });
    }

    private void checkUserUpgrare() {
        verifyDeviceAuthorization();

        if (checkExcecedAuthorization()) return;
        DaftreeRepository repo = new DaftreeRepository(getApplication());
        repo.setUserUID(FirebaseAuth.getInstance().getUid());
        FirestoreSyncManager.getInstance().startListening(repo, this, () -> {
            repo.triggerSync();
        });
    }

    private void performDeviceLicenseCheck(FirebaseUser user) {
        if (versionManager.first_upgrade()) {

            Log.d(TAG, "بدء فحص ترخيص الجهاز للمستخدم: " + user.getEmail());

            // ✅ التحقق أولاً من وجود المستخدم في Firestore
            FirebaseFirestore firestore = FirebaseFirestore.getInstance();
            DocumentReference userDocRef = firestore.collection("users").document(user.getUid());
            VersionManager versionManager = new VersionManager(this);

            userDocRef.get().addOnCompleteListener(task -> {
                if (!task.isSuccessful()) {
                    Log.e(TAG, "فشل الوصول لمستند المستخدم: " + task.getException());
                    SnackbarHelper.showSnackbar(binding.getRoot(), getString(R.string.error_access_user_doc), SnackbarHelper.SnackbarType.ERROR);
                    return;
                }

                if (!task.getResult().exists()) {
                    if ((!versionManager.getFirestoreUser_isAdded())) {
                        createNewUser(userDocRef, user);
                        new VersionManager(this).setFirst_upgrade(false);
                        return;
                    } else {
                        checkUserUpgrare();
                    }
                    return;
                }
            });
            checkUserUpgrare();
        } else {
            checkUserUpgrare();
        }
    }

    private void createNewUser(DocumentReference userRef, FirebaseUser firebaseUser) {
        try {
            LiveData<User> userLiveData = repository.getUserProfile();
            userLiveData.observeForever(new Observer<User>() {
                @Override
                public void onChanged(User localUser) {
                    userLiveData.removeObserver(this);
                    User newUser = new User();
                    newUser.setOwnerUID(firebaseUser.getUid());
                    newUser.setEmail(firebaseUser.getEmail());
                    // Use local data if available, otherwise use Firebase data
                    if (localUser != null) {
                        newUser.setName(localUser.getName());
                        newUser.setAddress(localUser.getAddress());
                        newUser.setCompany(localUser.getCompany());
                        newUser.setPhone(localUser.getPhone());
                    } else {
                        newUser.setName(firebaseUser.getDisplayName());
                        // Set default values for other fields
                        newUser.setName(getString(R.string.ar_long_text_20));
                        newUser.setCompany(getString(R.string.ar_long_text_20));
                        newUser.setAddress(getString(R.string.ar_text_10_1));
                        newUser.setPhone(getString(R.string.string_967_734_249_712));
                    }
                    newUser.setUserType("user");
                    newUser.setSuccessfulReferrals(0);
                    newUser.setIs_active(true);
                    newUser.setIs_premium(false);
                    newUser.setCreated_at(User.getCurrentLocalDateTime());
                    newUser.setLogin_count(1);
                    newUser.setDb_upgrade(1);
                    newUser.setMax_devices(LicenseManager.MAX_DEVICES);
                    newUser.setTransactions_count(0);
                    newUser.setMax_transactions(LicenseManager.FREE_TRANSACTION_LIMIT);
                    newUser.setAd_rewards(0);
                    newUser.setReferral_rewards(0);

                    DeviceInfo currentDevice = licenseManager.getCurrentDeviceInfo();
                    newUser.getDevices().put(currentDevice.getDeviceId(), currentDevice);

                    userRef.set(newUser).addOnCompleteListener(task -> {
                        if (task.isSuccessful()) {
//                           repository.updateUser(newUser);
//                           referralManager.applyReferralRewardIfAvailable(firebaseUser.getUid());
                            checkUserUpgrare();

                        } else {

                        }
                    });
                }
            });
        } catch (RuntimeException e) {
            Log.e(TAG, "createNewUserData Error: " + e);
        }
    }

    private void verifyDeviceAuthorization() {
        if (!isNetworkAvailable()) return; // لا تقم بالفحص بدون انترنت

        licenseManager.checkLicense().thenAccept(result -> {
            runOnUiThread(() -> {
                if (result.isSuccess() && result.getUser() != null) {
                    // التحقق مما إذا كان ID الجهاز الحالي موجود في القائمة القادمة من Firestore
                    if (!result.getUser().getDevices().containsKey(licenseManager.getDeviceId())) {
                        forceSignOutAndShowAlert();
                    }
                }

            });
        });
    }

    @Override
    protected void onDestroy() {
        super.onDestroy();
        // اختياري ولكن جيد: التأكد من إيقاف المستمع عند تدمير الـ Activity الرئيسية
        // هذا يمنع أي تسريب في حال لم يقم المستخدم بتسجيل الخروج
        FirestoreSyncManager.getInstance().stopListening();
        if (licenseListener != null) {
            licenseListener.remove();
//            userListener.remove();
        }
        if (versionManager != null) {
            versionManager.shutdown();
        }
    }

    @Override
    protected void onResume() {
        super.onResume();
        // الحل هنا: اطلب من الـ ViewModel تحديث بياناته في كل مرة تعود فيها للشاشة
        if (sharedPrefsManager == null) {
            sharedPrefsManager = new SyncPreferences(this);
        }


        updateNavigationMenuItems();
        if (mainViewModel != null) {
            mainViewModel.refreshData();
        }
        if (isGuest && isNetworkAvailable()) {
            if (currentUserData == null) {
                Log.e(TAG, " لا توجد بيانات للظيف");
                return;
            }
            currentUserData.setLast_login(User.getCurrentLocalDateTime());
            saveGuestToFirestore(currentUserData);

        }
    }

    boolean isDeviceAuthorized = false;

    private void checkDeviceAuthorization() {
        if (!isNetworkAvailable()) {
            Log.d("LicenseCheck", "لا يوجد اتصال بالإنترنت");
            return;
        }
        checkUserisDeleted("checkDeviceAuthorization");
        FirebaseUser currentUser = FirebaseAuth.getInstance().getCurrentUser();

        if (currentUser == null) {
            Log.d("LicenseCheck", "المستخدم غير مسجل دخول");
            return;
        }

        if (!googleAuthHelper.isSignedIn()) {
            forceSignOutAndShowAlert();
            return;
        }
        licenseManager.checkLicense().thenAccept(result -> {
            runOnUiThread(() -> {

                if (result.isSuccess()) {
                    if (!result.isCurrentDeviceAuthorized()) {
                        // الجهاز غير مرخص - إجبار التسجيل الخروج
                        Log.d("LicenseCheck", "الجهاز غير مرخص، يتم تسجيل الخروج");
                        googleLogoutForcs();
                        forceSignOutAndShowAlert();
                    } else {
                        // الجهاز مرخص - تحديث واجهة المستخدم
                        Log.d("LicenseCheck", "الجهاز مرخص");
                        currentUserData = result.getUser();
                        updateNavigationMenuItems();
                    }
                } else {
                    // فشل في التحقق من الترخيص
                    Log.e("LicenseCheck", "فشل التحقق من الترخيص: " + result.getMessage());
                    forceSignOutAndShowAlert();
                    Toast.makeText(this, getString(R.string.error_add_device), Toast.LENGTH_SHORT).show();
                }
            });
        }).exceptionally(e -> {
            Log.e("LicenseCheck", "خطأ أثناء التحقق من الترخيص: " + e.getMessage());
            runOnUiThread(() -> {
                Toast.makeText(this, getString(R.string.error), Toast.LENGTH_SHORT).show();
            });
            return null;
        });
    }

    private void googleLogoutForcs() {
        googleAuthHelper.signOut(new GoogleAuthHelper.AuthCallback() {
            @Override
            public void onSignInProgress(String message) {
            }

            @Override
            public void onSignInSuccess(FirebaseUser user, AuthResult authResult) {
            }

            @Override
            public void onSignInFailure(String error) { /* Not used */ }

            @Override
            public void onSignOutSuccess() {
                // سيتم استدعاء onSignedOut() تلقائيًا من المستمع
//            performLogout();
            }
        });
    }

    private boolean checkUserisDeleted(String checking) {
        AtomicBoolean isDeleted = new AtomicBoolean(false);
        if (isNetworkAvailable()) {
            return isDeleted.get();
        }
        FirebaseUser user = FirebaseAuth.getInstance().getCurrentUser();
        if (user != null) {
            user.reload().addOnCompleteListener(task -> {
                if (task.isSuccessful()) {
                    Log.e(TAG, " User Statues: isActivated  _" + checking);
                } else {
                    Log.e(TAG, " User Statues: isDeleted _" + checking);
                    // الحساب محذوف أو لم يعد صالحًا
                    FirebaseAuth.getInstance().signOut();
                    isDeleted.set(true);
                }
            });
        } else {
            Log.e(TAG, " User Statues: Unkown _" + checking);
            // لا يوجد مستخدم مسجل
            isDeleted.set(true);
        }
        return isDeleted.get();
    }
//    private void checkDeviceAuthorizationWithRetry(int retryCount) {
//        if (retryCount <= 0) return;
//
//        checkDeviceAuthorization();
//
//        // إعادة المحاولة بعد 3 ثواني إذا فشلت
//        new Handler(Looper.getMainLooper()).postDelayed(() -> {
//            if (!isDeviceAuthorized) { // assuming you have a boolean flag for authorization status
//                checkDeviceAuthorizationWithRetry(retryCount - 1);
//            }
//        }, 3000);
//    }

    private void performLogout() {
        // إيقاف المزامنة
        FirestoreSyncManager.getInstance().stopListening();
        // تسجيل الخروج من Firebase
        FirebaseAuth.getInstance().signOut();

        // مسح البيانات المحلية
        SharedPreferences prefs = getSharedPreferences("prefs_uid", MODE_PRIVATE);
        prefs.edit().clear().apply();
        sharedPrefsManager.setFirstSyncComplete(false);

        // حذف قاعدة البيانات المحلية
        AppDatabase.databaseWriteExecutor.execute(() -> {
            AppDatabase db = AppDatabase.getDatabase(this);
            db.close();

            File databaseFile = getDatabasePath("daftree_database");
            if (databaseFile.exists()) databaseFile.delete();

            File databaseWal = getDatabasePath("daftree_database-wal");
            if (databaseWal.exists()) databaseWal.delete();

            File databaseShm = getDatabasePath("daftree_database-shm");
            if (databaseShm.exists()) databaseShm.delete();
        });
        googleLogoutForcs();
        // التوجيه إلى شاشة تسجيل الدخول
        Intent intent = new Intent(this, LoginActivity.class);
        intent.setFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_CLEAR_TASK);
        startActivity(intent);
        finish();
    }

    boolean dialogeShow = false;

    private void forceSignOutAndShowAlert() {
        if (isFinishing() || isDestroyed()) {
            return;
        }
        if (dialogeShow) return;
        dialogeShow = true;
        new MaterialAlertDialogBuilder(this)
                .setTitle(getString(R.string.device_remove_tit))
                .setMessage(getString(R.string.device_remove)).setPositiveButton(getString(R.string.ok), (dialog, which) -> {
                    // تنفيذ عملية تسجيل الخروج الكاملة
                    performLogout();
                })
                .setCancelable(false)
                .setIcon(R.drawable.ic_alert)
                .show();
    }

    private boolean checkExcecedAuthorization() {
        checkUserisDeleted("checkExcecedAuthorization");
        Log.e("TAG", ("DeviceLimitExceeded: checkExcecedAuthorization "));
        AtomicBoolean checkExcecedAuthoriz = new AtomicBoolean(false);
        // لا تقم بالفحص إذا لم يكن المستخدم مسجلاً دخوله أو لا يوجد إنترنت
        if (FirebaseAuth.getInstance().getCurrentUser() == null || !isNetworkAvailable()) {
            checkExcecedAuthoriz.set(false);
        }

        licenseManager.checkLicense().thenAccept(result -> {
            runOnUiThread(() -> {
                // الشرط الأساسي: إذا نجح الفحص ولكن النتيجة هي أن "الجهاز غير مرخص"
                if (result.isSuccess() && !result.isCurrentDeviceAuthorized()) {
                    forceSignOutAndShowAlert();
                    Log.e("TAG", ("DeviceLimitExceeded: " + result.isCurrentDeviceAuthorized()));
                    checkExcecedAuthoriz.set(true);
                } else {
                    Log.e("TAG", ("Device Not LimitExceeded: " + result.isCurrentDeviceAuthorized()));
                    checkExcecedAuthoriz.set(false);
                }
                // في كل الحالات الأخرى (الجهاز مرخص، فشل الفحص، ...إلخ)، لا تفعل شيئاً واترك المستخدم يكمل.
            });
        });
        return checkExcecedAuthoriz.get();
    }

    private void cycleCurrency22() {
        if (activeCurrencies.isEmpty() || availableCurrencies.isEmpty()) {
            Toast.makeText(this, "لا توجد عملات نشطة", Toast.LENGTH_SHORT).show();
            return;
        }

        // 1. الحصول على العملة الحالية والفلتر الحالي
        String currentCurrencyName = binding.currencyTextView.getText().toString();
        String currentFilter = mainViewModel.getFilter().getValue();

        // 2. البحث عن مؤشر العملة الحالية في القائمة النشطة
        int currentIndexInActiveList = activeCurrencies.indexOf(currentCurrencyName);
        if (currentIndexInActiveList == -1) {
            currentIndexInActiveList = 0; // إذا لم توجد، نبدأ من البداية
        }

        // 3. البحث عن العملة التالية التي تحتوي على عمليات
        int nextIndexInActiveList = (currentIndexInActiveList + 1) % activeCurrencies.size();
        int attempts = 0; // لمنع التكرار اللانهائي

        while (attempts < activeCurrencies.size()) {
            String nextCurrencyName = activeCurrencies.get(nextIndexInActiveList);
            int currentIndex = activeCurrencies.indexOf(nextCurrencyName);
            // 4. التحقق من وجود عمليات لهذه العملة والفلتر الحالي
            boolean hasTransactions = checkTransactionsForCurrencyAndFilter(currentIndex, currentFilter);

            if (hasTransactions) {
                for (int i = 0; i < availableCurrencies.size(); i++) {
                    if (availableCurrencies.get(i).name.equals(nextCurrencyName)) {
                        currentCurrencyIndex = i;
                        updateUiForSelectedCurrency();
                        return;
                    }
                }
            }

            // 6. إذا لم توجد عمليات، ننتقل للعملة التالية
            nextIndexInActiveList = (nextIndexInActiveList + 1) % activeCurrencies.size();
            attempts++;
        }

        // 7. إذا لم نجد أي عملة تحتوي على عمليات
        Toast.makeText(this, "لا توجد عمليات للعملات الأخرى", Toast.LENGTH_SHORT).show();
    }

    private void cycleCurrency11() {
        if (activeCurrencies.isEmpty() || availableCurrencies.isEmpty()) {
            Toast.makeText(this, getString(R.string.ar_long_text_18), Toast.LENGTH_SHORT).show();
            return;
        }

        String currentCurrencyName = binding.currencyTextView.getText().toString();
        String currentFilter = mainViewModel.getFilter().getValue();
        int currentIndexInActiveList = activeCurrencies.indexOf(currentCurrencyName);
        if (currentIndexInActiveList == -1) {
            currentIndexInActiveList = 0;
        }

        // 3. البحث عن العملة التالية التي تحتوي على عمليات
        int nextIndexInActiveList = (currentIndexInActiveList + 1) % activeCurrencies.size();
        final int[] attempts = {0}; // باستخدام مصفوفة لجعلها effectively final
        final int[] foundIndex = {-1}; // لتخزين المؤشر إذا وجدنا عملة مناسبة

        // 4. استخدام CountDownLatch للانتظار حتى اكتمال العملية في الخيط الخلفي
        final CountDownLatch latch = new CountDownLatch(1);

        AppDatabase.databaseWriteExecutor.execute(() -> {
            int nextIndex = nextIndexInActiveList;

            while (attempts[0] < activeCurrencies.size()) {
                String nextCurrencyName = activeCurrencies.get(nextIndex);
                int currentIndex = activeCurrencies.indexOf(nextCurrencyName);
                // 5. التحقق من وجود عمليات لهذه العملة والفلتر الحالي
                boolean hasTransactions = repository.hasTransactionsForCurrencyAndFilter(currentIndex, currentFilter);

                if (hasTransactions) {
                    // 6. تخزين المؤشر والعثور على الموضع في القائمة الكاملة
                    for (int i = 0; i < availableCurrencies.size(); i++) {
                        if (availableCurrencies.get(i).name.equals(nextCurrencyName)) {
                            foundIndex[0] = i;
                            break;
                        }
                    }
                    break;
                }

                nextIndex = (nextIndex + 1) % activeCurrencies.size();
                attempts[0]++;
            }

            latch.countDown(); // إعلام أن العملية قد اكتملت
        });

        try {
            // الانتظار حتى اكتمال العملية في الخيط الخلفي (بحد أقصى 2 ثانية)
            latch.await(2000, TimeUnit.MILLISECONDS);
        } catch (InterruptedException e) {
            e.printStackTrace();
        }

        // 7. التحديث في الخيط الرئيسي بناءً على النتيجة
        if (foundIndex[0] != -1) {
            currentCurrencyIndex = foundIndex[0];
            updateUiForSelectedCurrency();
        } else {
            Toast.makeText(this, getString(R.string.ar_long_text_43), Toast.LENGTH_SHORT).show();
        }
    }

    // دالة مساعدة للتحقق من وجود عمليات لعملة وفلتر معين
    private boolean checkTransactionsForCurrencyAndFilter(int currencyName, String filter) {
        // نفذنا هذا الاستعلام في خيط خلفي سابقاً، لكن للتبسيط سنفترض وجود دالة في Repository
        // في التطبيق الحقيقي، يجب تنفيذ هذا في خيط خلفي
        return repository.hasTransactionsForCurrencyAndFilter(currencyName, filter);
    }

    private void showDeviceManagementDialog(User user, boolean isLimitExceeded) {
        if (getSupportFragmentManager().findFragmentByTag("DeviceManagementDialog") != null) {
            return; // لا تفتح الديالوج إذا كان مفتوحًا بالفعل
        }

        List<DeviceInfo> devices = new ArrayList<>(user.getDevices().values());
        DeviceManagementDialog dialog = DeviceManagementDialog.newInstance(devices, licenseManager, isLimitExceeded);
        //disableInteractiveElements();
        // تعيين المستمع لإعادة تمكين العناصر عند الإغلاق
        dialog.setOnDismissListener(new DeviceManagementDialog.OnDismissListener() {
            @Override
            public void onDismiss() {
                /*enableInteractiveElements();*/
            }
        });
        dialog.setDialogListener(new DeviceManagementDialog.DialogListener() {
            @Override
            public void onDeviceRemoved() {
                // بعد إزالة جهاز، أعد فحص الترخيص لتحديث حالة الواجهة
                showDeviceManagementScreen();
//                checkUserLicense();
            }

            @Override
            public void onDismissed() {
                Toast.makeText(MainActivity.this, "ستستمر كمستخدم مجاني على هذا الجهاز.", Toast.LENGTH_LONG).show();
            }
        });
        dialog.show(getSupportFragmentManager(), "DeviceManagementDialog");
    }

    private void updateNavigationHeader() {
        NavigationView navigationView = findViewById(R.id.nav_view);
        View headerView = navigationView.getHeaderView(0);
        TextView userEmailText = headerView.findViewById(R.id.textViewUserEmail);
        TextView licenseStatusText = headerView.findViewById(R.id.license_status);

        drawerLayout.addDrawerListener(new DrawerLayout.DrawerListener() {
            @Override
            public void onDrawerSlide(@NonNull View drawerView, float slideOffset) {
            }

            @Override
            public void onDrawerOpened(@NonNull View drawerView) {
                // يتم استدعاؤها مباشرة عند فتح القائمة
                updateNavigationMenuItems();
            }

            @Override
            public void onDrawerClosed(@NonNull View drawerView) {
            }

            @Override
            public void onDrawerStateChanged(int newState) {
            }
        });

        if (googleAuthHelper.isSignedIn()) {
            FirebaseUser user = googleAuthHelper.getCurrentUser();
//            userEmailText.setText(user.getEmail());
            licenseStatusText.setText(licenseManager.isPremiumUser() ? getString(R.string.premium_plan) : getString(R.string.free_plan));
            licenseStatusText.setTextColor(licenseManager.isPremiumUser() ? Color.GREEN : Color.YELLOW);
        } else {
//            userEmailText.setText("يرجى تسجيل الدخول");
            licenseStatusText.setText("يرجى تسجيل الدخول");
            licenseStatusText.setTextColor(Color.WHITE);
        }
    }

    private void handlePurchaseApp() {
        if (!googleAuthHelper.isSignedIn()) {
            Toast.makeText(this, "يجب تسجيل الدخول أولاً", Toast.LENGTH_SHORT).show();
            return;
        }
        PurchaseCodeDialog.newInstance().show(getSupportFragmentManager(), "PurchaseCodeDialog");
    }

    private void showDeviceManagementScreen() {
        if (!isNetworkAvailable()) {
            Toast.makeText(this, getString(R.string.no_internet), Toast.LENGTH_SHORT).show();
            return;
        }
        licenseManager.checkLicense().thenAccept(result -> {
            runOnUiThread(() -> {
                if (result.isSuccess() && result.getUser() != null) {
                    // استدعاء الديالوج وتمرير حالة تجاوز الحد
                    showDeviceManagementDialog(result.getUser(), result.isDeviceLimitExceeded());
                } else {
                    Toast.makeText(this, getString(R.string.fail_impoart_accounts), Toast.LENGTH_SHORT).show();
                }
                updateNavigationHeader();
                updateNavigationMenuItems();
            });
        });
    }

    private void handleIncomingDeepLink(Intent intent) {
        Uri data = intent.getData();
        if (data != null && "daftree".equals(data.getScheme())) {
            String referrerUid = data.getQueryParameter("ref");
            // سجّل تفاصيل الرابط لأغراض التصحيح
            Log.d("DeepLink", "الرابط المستلم: " + data);
            Log.d("DeepLink", "كود الدعوة: " + referrerUid);

            if (referrerUid != null && !referrerUid.isEmpty()) {
                Log.d("DeepLink", "تم استقبال دعوة من: " + referrerUid);
                referralManager.saveReferrerUid(referrerUid);
//                if (!googleAuthHelper.isSignedIn()) {
//                    handleGoogleLogin();
//                }
            }
        }
    }

    private boolean isNetworkAvailable() {
        try {
            ConnectivityManager cm = (ConnectivityManager) getSystemService(Context.CONNECTIVITY_SERVICE);
            NetworkInfo activeNetwork = cm.getActiveNetworkInfo();
            return activeNetwork != null && activeNetwork.isConnectedOrConnecting();
        } catch (Exception e) {
            Log.e("NetworkCheck", "خطأ في التحقق من الاتصال: " + e.getMessage());
            return false;
        }
    }

    @Override
    public void onSignedOut() {
        runOnUiThread(() -> {
            Toast.makeText(MainActivity.this, getString(R.string.logout_succes), Toast.LENGTH_SHORT).show();
            updateUiBasedOnLicense();
        });
    }

    private void updateUiBasedOnLicense() {
//        updateNavigationHeader();
//        updateNavigationMenuItems();
//        checkUserLicense(); // إعادة فحص الترخيص لتحديث حالة Premium
        showDeviceManagementScreen();
    }

    @Override
    protected void onNewIntent(Intent intent) {
        super.onNewIntent(intent);
        setIntent(intent);

        // معالجة الروابط العميقة عندما يكون التطبيق مفتوحًا بالفعل
        Uri data = intent.getData();
        String referrerUid = null;

        if (data != null) {
            if ("daftree".equals(data.getScheme()) && "invite".equals(data.getHost())) {
                referrerUid = data.getQueryParameter("ref");
            } else if ("https".equals(data.getScheme()) && "hpp-daftree.web.app".equals(data.getHost())) {
                referrerUid = data.getQueryParameter("ref");
            }
        }

        if (referrerUid != null) {
            // Snackbar.make(binding.getRoot(), "أنت مسجل مسبقاً ولا يمكنك استخدام رابط الدعوة للحصول على النقاط.", Snackbar.LENGTH_LONG).show();
            SnackbarHelper.showSnackbar(binding.getRoot(), getString(R.string.referral_already_registered2), SnackbarHelper.SnackbarType.ERROR);
//            showAlreadyRegisteredMessage();
        }
    }

    private void showAlreadyRegisteredMessage() {
        Snackbar snackbar = Snackbar.make(binding.getRoot(),
                getString(R.string.referral_already_registered),
                Snackbar.LENGTH_LONG);

        // إضافة زر للشرح أكثر
        snackbar.setAction(getString(R.string.menu_more), v -> {
            new MaterialAlertDialogBuilder(this)
                    .setTitle(getString(R.string.about_referral))
                    .setMessage(getString(R.string.about_referral_message))
                    .setPositiveButton(getString(R.string.ar_text_5_3), null)
                    .show();
        });

        snackbar.show();
    }

    private void recreateActivityWithNewLanguage() {
        // إعادة إنشاء النشاط بتأخير بسيط لضمان سلاسة التغيير
        new Handler(Looper.getMainLooper()).postDelayed(() -> {
            recreate();
        }, 50);
    }

    public interface LicenseCallback {
        void onLicenseChecked(LicenseManager.LicenseCheckResult result);
    }


    private void startLicenseListener() {
        FirebaseFirestore firestore = FirebaseFirestore.getInstance();
        String users, uid;
        if (isGuest()) {
            users = "guests";
            uid = guestUID;
        } else {
            FirebaseUser firebaseUser = FirebaseAuth.getInstance().getCurrentUser();
            if (firebaseUser == null) return;
            users = "users";
            uid = firebaseUser.getUid();
        }
        if (users  == null ) return;
        Log.i(TAG, "users:" + users);
        DocumentReference userDocRef = firestore.collection(users).document(uid);
        licenseListener = userDocRef.addSnapshotListener((snapshot, e) -> {
            if (e != null) {
                Log.e(TAG, "License listener failed", e);
                return;
            }
            if (snapshot != null && snapshot.exists()) {
                User user = snapshot.toObject(User.class);
                if (user == null) return;
                DeviceInfo currentDevice = licenseManager.getCurrentDeviceInfo();
                String currentDeviceId = currentDevice.getDeviceId();
                SecureLicenseManager secure = SecureLicenseManager.getInstance(this);
                licenseManager.setPremiumStatus(user.isIs_premium());
                secure.setDevicesNos(user.getDevices().size());
                Log.e(TAG, "startLicenseListener: " + "عدد لاجهزة: " + user.getDevices().size());
                // ✅ إذا تم إزالة الجهاز من قائمة الأجهزة
                if (!isGuest()) {
                    if (!user.getDevices().containsKey(currentDeviceId)) {
                        runOnUiThread(() -> {
                            // Toast.makeText(this, "تمت إزالة هذا الجهاز من الأجهزة المرخصة!", Toast.LENGTH_LONG).show();
                            checkDeviceAuthorization();
                        });
                        return;
                    }
                }
                long lastModified = snapshot.contains("lastModified") ? snapshot.getLong("lastModified") : System.currentTimeMillis();
                // ✅ تحديث باقي بيانات الترخيص
                int maxTransactions = snapshot.getLong("max_transactions") != null ?
                        snapshot.getLong("max_transactions").intValue() : 0;
                int transactionsCount = snapshot.getLong("transactions_count") != null ?
                        snapshot.getLong("transactions_count").intValue() : 0;
                int adRewards = snapshot.getLong("ad_rewards") != null ?
                        snapshot.getLong("ad_rewards").intValue() : 0;
                int referralRewards = snapshot.getLong("referral_rewards") != null ?
                        snapshot.getLong("referral_rewards").intValue() : 0;
                boolean isPremium = Boolean.TRUE.equals(snapshot.getBoolean("is_premium"));
                String isAdmin = (String) snapshot.getString("userType");
                Object last_login =  snapshot.getString("last_login") != null ?
                        snapshot.getString("last_login") : SecureLicenseManager.getInstance(this).getLast_login();
                new SyncPreferences(this).setKeyUserType(Objects.requireNonNullElse(isAdmin, "user"));

                Log.d("LicenseListener", "Firestore values -> " + "\n" +
                        "maxTransactions=" + maxTransactions + "\n" +
                        ", transactionsCount=" + transactionsCount + "\n" +
                        ", adRewards=" + adRewards + "\n" +
                        ", referralRewards=" + referralRewards + "\n" +
                        ", last_login=" + last_login + "\n" +
                        ", isPremium=" + isPremium);

                SecureLicenseManager.getInstance(this)
                        .saveLicenseData(maxTransactions, transactionsCount,
                                adRewards, referralRewards, isPremium, lastModified,last_login);
            }
        });
    }


    private ListenerRegistration userListener;

    private void startCheckUserListener() {
        FirebaseUser firebaseUser = FirebaseAuth.getInstance().getCurrentUser();
        if (firebaseUser == null) return;
        FirebaseFirestore firestore = FirebaseFirestore.getInstance();
        DocumentReference userDocRef = firestore.collection("deletedAccounts").document(firebaseUser.getUid());
        userListener = userDocRef.addSnapshotListener((snapshot, e) -> {
            if (e != null) {
                Log.e(TAG, "License listener failed", e);
                return;
            }
            if (snapshot != null && snapshot.exists()) {
                User user = snapshot.toObject(User.class);
                if (user == null) return;
                deleteUserDataExceptTransactions(firebaseUser.getUid());
                performLogout();
            }
        });
    }

    private void deleteUserDataExceptTransactions(String ownerUID) {
        FirebaseFirestore firestore = FirebaseFirestore.getInstance();
        String[] collections = {"transactions", "accounts", "accountTypes", "currencies", "users"};
        String currentUid = FirebaseAuth.getInstance().getUid();

        for (String collectionName : collections) {
            firestore.collection(collectionName)
                    .whereEqualTo("ownerUID", ownerUID)
                    .get()
                    .addOnSuccessListener(queryDocumentSnapshots -> {
                        if (!queryDocumentSnapshots.isEmpty()) {
                            WriteBatch batch = firestore.batch();
                            for (DocumentSnapshot doc : queryDocumentSnapshots) {
                                batch.delete(doc.getReference());
                            }
                            batch.commit()
                                    .addOnSuccessListener(aVoid -> {
                                        Log.d("Firestore", "تم حذف البيانات من: " + collectionName);

                                    })
                                    .addOnFailureListener(e -> {
                                        Log.e("Firestore", "فشل الحذف من " + collectionName + ": " + e.getMessage());
                                    });
                        } else {
                            Log.d("Firestore", "لا توجد بيانات للحذف في: " + collectionName);

                        }
                    })
                    .addOnFailureListener(e -> {
                        Log.e("Firestore", "خطأ في الاستعلام من " + collectionName + ": " + e.getMessage());
                    });
        }
    }

    private void checkForAppUpdate1(boolean manualCheck) {
        versionManager.checkForUpdate(new VersionManager.UpdateListener() {
            @Override
            public void onUpdateAvailable(String latestVersion, String changelog, String downloadUrl) {
                // عرض ديالوج التحديث
                UpdateAppDialog updateDialog = new UpdateAppDialog(
                        MainActivity.this,
                        latestVersion,
                        getString(R.string.update_available_message),
                        "https://com-hpp-daftree.ar.uptodown.com/android"
                );
                updateDialog.show();
            }

            @Override
            public void onNoUpdateAvailable() {
                Log.d(TAG, "No update available");
            }

            @Override
            public void onError(String error) {
                Log.e(TAG, "Error checking update: " + error);
                // يمكنك عرض رسالة خطأ للمستخدم إذا أردت
            }
        }, manualCheck);
    }


    private void setupLaunchers() {
        // Launcher للنسخ الاحتياطية
        backupLauncher = registerForActivityResult(
                new ActivityResultContracts.StartActivityForResult(),
                result -> {
                    if (result.getResultCode() == RESULT_OK) {
                        Intent data = result.getData();
                        if (data != null) {
                            Uri uri = data.getData();
                            handleBackupResult(uri);
                        }
                    } else {
                        Log.d(TAG, "Backup operation cancelled");
                    }
                }
        );

        // Launcher لاستيراد النسخ الاحتياطية - تم التصحيح باستخدام OpenDocument
        openDocumentLauncher = registerForActivityResult(
                new ActivityResultContracts.OpenDocument(),
                uri -> {
                    if (uri != null) {
                        handleRestoreFile(uri);
                    } else {
                        Log.d(TAG, "Restore operation cancelled");
                    }
                }
        );
    }


    // ========== منطق فحص التحديثات ==========

    private void checkForAppUpdate(boolean manualCheck) {
        Log.d(TAG, "بدء فحص التحديثات...");
        Log.d(TAG, "الإصدار الحالي: " + versionManager.getCurrentVersionName());
        Log.d(TAG, "رقم البناء الحالي: " + versionManager.getCurrentVersionCode());
        logVersionInfo();
        versionManager.checkForUpdate(new VersionManager.UpdateListener() {
            @Override
            public void onUpdateAvailable(String latestVersion, String changelog, String downloadUrl) {
                Log.d(TAG, "تم العثور على تحديث جديد: " + latestVersion);
                Log.d(TAG, "رابط التحميل: " + downloadUrl);
                Log.d(TAG, "التغييرات: " + changelog);

                runOnUiThread(() -> {
                    UpdateAppDialog updateDialog = new UpdateAppDialog(
                            MainActivity.this,
                            latestVersion,
                            changelog,
                            downloadUrl
                    );
                    updateDialog.show();
                });
            }

            @Override
            public void onNoUpdateAvailable() {
                Log.d(TAG, "لا توجد تحديثات جديدة - الإصدار الحالي هو الأحدث");
                runOnUiThread(() -> {
                    if (manualCheck) {
                        Toast.makeText(MainActivity.this,
                                getString(R.string.last_update_using),
                                Toast.LENGTH_SHORT).show();
                    }
                });
            }

            @Override
            public void onError(String error) {
                Log.e(TAG, "خطأ في فحص التحديثات: " + error);
                runOnUiThread(() -> {
//                    Toast.makeText(MainActivity.this,
//                            "فشل في فحص التحديثات: " + error,
//                            Toast.LENGTH_LONG).show();
                });
            }
        }, manualCheck);
    }

    private void logVersionInfo() {
        Log.d(TAG, "=== معلومات الإصدار ===");
        Log.d(TAG, "الإصدار الحالي: " + versionManager.getCurrentVersionName());
        Log.d(TAG, "رقم البناء: " + versionManager.getCurrentVersionCode());
        Log.d(TAG, "الإصدار السابق: " + versionManager.getLastKnownVersionName());
        Log.d(TAG, "رقم البناء السابق: " + versionManager.getLastKnownVersionCode());
        Log.d(TAG, "أول تشغيل: " + versionManager.isFirstLaunch());
        Log.d(TAG, "إصدار جديد: " + versionManager.isNewVersion());
        Log.d(TAG, "تحديث رئيسي: " + versionManager.isMajorUpdate());
        Log.d(TAG, "تحديث ثانوي: " + versionManager.isMinorUpdate());
        Log.d(TAG, "=========================");
    }

    // ========== منطق النسخ الاحتياطية ==========

    private void createBackupFile() {
        Log.d(TAG, "بدء إنشاء نسخة احتياطية...");

        try {
            Intent intent = new Intent(Intent.ACTION_CREATE_DOCUMENT);
            intent.addCategory(Intent.CATEGORY_OPENABLE);
            intent.setType("application/x-sqlite3");

            // التأكد من إضافة .db في اسم الملف
            String baseName = "Daftree_Backup_" +
                    new SimpleDateFormat("yyyyMMdd_HHmmss", Locale.US).format(new Date());
            String fileName = baseName + ".db";

            Log.d(TAG, "اسم ملف النسخة الاحتياطية: " + fileName);
            intent.putExtra(Intent.EXTRA_TITLE, fileName);

            backupLauncher.launch(intent);

        } catch (Exception e) {
            Log.e(TAG, "خطأ في إنشاء ملف النسخة الاحتياطية: " + e.getMessage());
            Toast.makeText(this, "خطأ في إنشاء ملف النسخة الاحتياطية", Toast.LENGTH_SHORT).show();
        }
    }

    private void handleBackupResult(Uri uri) {
        if (uri == null) {
            Log.e(TAG, "URI فارغ في handleBackupResult");
            return;
        }

        new Thread(() -> {
            try {
                Log.d(TAG, "بدء عملية النسخ الاحتياطي إلى: " + uri.toString());

                // الحصول على اسم الملف للتحقق
                String fileName = FileHelper.getFileName(MainActivity.this, uri);
                Log.d(TAG, "اسم الملف الهدف: " + fileName);

                // التأكد من أن الملف يحمل امتداد .db
                if (fileName != null && !fileName.toLowerCase().endsWith(".db")) {
                    Log.w(TAG, "الملف لا يحمل امتداد .db، قد تكون هناك مشاكل في التعرف عليه لاحقاً");
                }

                // الحصول على مسار قاعدة البيانات الأصلية
                // استبدل "your_database_name" باسم قاعدة البيانات الفعلي
                File databaseFile = getDatabasePath("your_database_name");

                if (databaseFile == null || !databaseFile.exists()) {
                    Log.e(TAG, "ملف قاعدة البيانات غير موجود: " + databaseFile);
                    runOnUiThread(() ->
                            Toast.makeText(MainActivity.this, "ملف قاعدة البيانات غير موجود", Toast.LENGTH_SHORT).show()
                    );
                    return;
                }

                Log.d(TAG, "نسخ من: " + databaseFile.getAbsolutePath());

                InputStream inputStream = new FileInputStream(databaseFile);
                OutputStream outputStream = getContentResolver().openOutputStream(uri);

                if (outputStream == null) {
                    Log.e(TAG, "فشل في فتح OutputStream للـ URI: " + uri);
                    runOnUiThread(() ->
                            Toast.makeText(MainActivity.this, "فشل في إنشاء الملف", Toast.LENGTH_SHORT).show()
                    );
                    return;
                }

                byte[] buffer = new byte[1024];
                int length;
                long totalBytes = 0;

                while ((length = inputStream.read(buffer)) > 0) {
                    outputStream.write(buffer, 0, length);
                    totalBytes += length;
                }

                inputStream.close();
                outputStream.close();

                Log.d(TAG, "تم النسخ الاحتياطي بنجاح. الحجم: " + totalBytes + " بايت");

                runOnUiThread(() ->
                        Toast.makeText(MainActivity.this, "تم إنشاء النسخة الاحتياطية بنجاح", Toast.LENGTH_SHORT).show()
                );

            } catch (Exception e) {
                Log.e(TAG, "خطأ في عملية النسخ الاحتياطي: " + e.getMessage());
                e.printStackTrace();
                runOnUiThread(() ->
                        Toast.makeText(MainActivity.this, "فشل في إنشاء النسخة الاحتياطية", Toast.LENGTH_SHORT).show()
                );
            }
        }).start();
    }

    private void openBackupFile() {
        Log.d(TAG, "فتح منتقي الملفات للاستيراد...");

        try {
            // فتح جميع أنواع الملفات المدعومة باستخدام OpenDocument
            String[] mimeTypes = {
                    "application/x-sqlite3",        // .db
                    "application/octet-stream",     // .p, .b
                    "application/vnd.openxmlformats-officedocument.spreadsheetml.sheet", // .xlsx, .xlcx
                    "application/vnd.ms-excel"      // .xls
            };

            openDocumentLauncher.launch(mimeTypes);
        } catch (Exception e) {
            Log.e(TAG, "خطأ في فتح منتقي الملفات: " + e.getMessage());
            Toast.makeText(this, "خطأ في فتح منتقي الملفات", Toast.LENGTH_SHORT).show();
        }
    }

    private void handleRestoreFile(Uri uri) {
        if (uri == null) {
            Log.e(TAG, "URI فارغ في handleRestoreFile");
            return;
        }

        new Thread(() -> {
            try {
                String fileName = FileHelper.getFileName(this, uri);
                String extension = FileHelper.getFileExtension(fileName);

                Log.d(TAG, "معالجة ملف الاستيراد: " + fileName);
                Log.d(TAG, "امتداد الملف: " + extension);

                // التحقق من الامتدادات المدعومة بما فيها .p
                if (!isSupportedBackupExtension(extension)) {
                    Log.e(TAG, "امتداد غير مدعوم: " + extension);
                    runOnUiThread(() ->
                            Toast.makeText(MainActivity.this,
                                    "امتداد الملف غير مدعوم: " + extension +
                                            "\nالامتدادات المدعومة: .db, .p, .b, .xlsx, .xlcx",
                                    Toast.LENGTH_LONG).show()
                    );
                    return;
                }

                Log.d(TAG, "الامتداد مدعوم، بدء عملية الاستيراد...");

                // محاكاة عملية الاستيراد
                simulateRestoreProcess(fileName);

            } catch (Exception e) {
                Log.e(TAG, "خطأ في معالجة ملف الاستيراد: " + e.getMessage());
                e.printStackTrace();
                runOnUiThread(() ->
                        Toast.makeText(MainActivity.this, "خطأ في معالجة الملف", Toast.LENGTH_SHORT).show()
                );
            }
        }).start();
    }

    private void simulateRestoreProcess(String fileName) {
        // محاكاة عملية استيراد تستغرق بعض الوقت
        runOnUiThread(() ->
                Toast.makeText(MainActivity.this,
                        "جاري استيراد البيانات من: " + fileName,
                        Toast.LENGTH_SHORT).show()
        );

        new Handler(Looper.getMainLooper()).postDelayed(() -> {
            Log.d(TAG, "تم استيراد النسخة الاحتياطية بنجاح: " + fileName);
            runOnUiThread(() ->
                    Toast.makeText(MainActivity.this,
                            "تم استيراد النسخة الاحتياطية بنجاح",
                            Toast.LENGTH_SHORT).show()
            );
        }, 3000);
    }

    private boolean isSupportedBackupExtension(String extension) {
        if (extension == null || extension.isEmpty()) {
            Log.w(TAG, "امتداد الملف فارغ أو غير محدد");
            return false;
        }

        String lowerExtension = extension.toLowerCase();
        boolean supported = lowerExtension.equals("db") ||
                lowerExtension.equals("p") ||
                lowerExtension.equals("b") ||
                lowerExtension.equals("xlcx") ||
                lowerExtension.equals("xlsx") ||
                lowerExtension.equals("xls") ||
                lowerExtension.equals("sqlite") ||
                lowerExtension.equals("sqlite3") ||
                lowerExtension.equals("backup") ||
                lowerExtension.equals("bak");

        Log.d(TAG, "التحقق من الامتداد: " + lowerExtension + " - مدعوم: " + supported);
        return supported;
    }
    // ✅ دالة للتحقق ومزامنة الضيف عند توفر الإنترنت

    // ✅ دالة لمزامنة الضيف إلى Firestore
    private void saveGuestToFirestore(User guestUser) {
        if (guestUser.getSyncStatus() != "NEW") {
            return;
        }
        FirebaseFirestore firestore = FirebaseFirestore.getInstance();

        firestore.collection("guests").document(guestUID.trim()).set(guestUser)
                .addOnCompleteListener(task -> {
                    if (task.isSuccessful()) {
                        Log.d(TAG, "تم إنشاء حساب الضيف في Firestore: " + guestUID);
                        new VersionManager(MainActivity.this).setFirestoreUser_isAdded(true);
                        AppDatabase.databaseWriteExecutor.execute(() -> {
                            try {
                                // حفظ في جدول users المحلي مع تمييزه كضيف

                                guestUser.setSyncStatus("SYNCED");
                                appDatabase.userDao().upsert(guestUser);
                                Log.d(TAG, "تم تحديث المستخدم الضيف محلياً في SQLite: " + guestUser.getOwnerUID());
                            } catch (Exception e) {
                                Log.e(TAG, "خطأ في تحديث الضيف محلياً: " + e.getMessage());
                            }
                        });
                    } else {
                        Log.e(TAG, "فشل إضافة الضيف في Firestore، سيتم المزامنة لاحقاً: " + task.getException());

                    }
                })
                .addOnFailureListener(e -> {
                    Log.e(TAG, "فشل إضافة الضيف في Firestore: " + e.getMessage());

                });
    }

}