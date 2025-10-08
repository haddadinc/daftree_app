package com.hpp.daftree;

import static com.hpp.daftree.helpers.PreferenceHelper.applyLocale;

import android.Manifest;
import android.animation.ObjectAnimator;
import android.annotation.SuppressLint;
import android.app.ProgressDialog;
import android.content.Context;
import android.content.Intent;
import android.content.SharedPreferences;
import android.content.pm.PackageManager;
import android.content.res.Resources;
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
import android.provider.Settings;
import android.text.Editable;
import android.text.SpannableString;
import android.text.Spanned;
import android.text.TextUtils;
import android.text.TextWatcher;
import android.text.method.LinkMovementMethod;
import android.text.style.ClickableSpan;
import android.util.Log;
import android.util.Patterns;
import android.view.LayoutInflater;
import android.view.View;
import android.widget.EditText;
import android.widget.Toast;

import androidx.activity.result.ActivityResultLauncher;
import androidx.activity.result.contract.ActivityResultContracts;
import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.appcompat.app.AlertDialog;
import androidx.biometric.BiometricPrompt;
import androidx.core.app.ActivityCompat;
import androidx.core.content.ContextCompat;
//import androidx.databinding.DataBindingUtil;
import androidx.lifecycle.ViewModelProvider;

//import com.facebook.CallbackManager;
import com.google.android.gms.auth.api.signin.GoogleSignInClient;
import com.google.android.gms.location.FusedLocationProviderClient;
import com.google.android.gms.location.LocationServices;
import com.google.android.gms.tasks.Task;
import com.google.android.gms.tasks.Tasks;
import com.google.android.material.dialog.MaterialAlertDialogBuilder;
import com.google.android.material.snackbar.Snackbar;
import com.google.firebase.auth.AuthResult;
import com.google.firebase.auth.FirebaseAuth;
import com.google.firebase.auth.FirebaseUser;
import com.google.firebase.auth.UserProfileChangeRequest;
import com.google.firebase.firestore.DocumentReference;
import com.google.firebase.firestore.DocumentSnapshot;
import com.google.firebase.firestore.FirebaseFirestore;
import com.google.firebase.firestore.Query;
import com.google.firebase.firestore.QuerySnapshot;
import com.google.firebase.firestore.WriteBatch;
import com.hpp.daftree.database.AppDatabase;
import com.hpp.daftree.database.Currency;
import com.hpp.daftree.database.User;
import com.hpp.daftree.databinding.ActivityLoginBinding;
import com.hpp.daftree.databinding.DialogChangePasswordBinding;
import com.hpp.daftree.databinding.DialogForgotPasswordBinding;
import com.hpp.daftree.databinding.DialogSyncBinding;
import com.hpp.daftree.dialogs.DeviceManagementDialog;
import com.hpp.daftree.dialogs.LanguageDialog;
import com.hpp.daftree.dialogs.LanguageViewModel;
import com.hpp.daftree.helpers.LanguageHelper;
import com.hpp.daftree.helpers.PreferenceHelper;
import com.hpp.daftree.models.AppLockManager;
import com.hpp.daftree.models.DaftreeRepository;
import com.hpp.daftree.database.DeviceInfo;
import com.hpp.daftree.models.SnackbarHelper;
import com.hpp.daftree.syncmanagers.FirestoreRestoreHelper;
import com.hpp.daftree.syncmanagers.SyncPreferences;
import com.hpp.daftree.ui.BaseActivity;
import com.hpp.daftree.utils.GoogleAuthHelper;
import com.hpp.daftree.utils.GoogleDriveHelper;
import com.hpp.daftree.utils.LicenseManager;
import com.hpp.daftree.utils.ReferralManager;
import com.hpp.daftree.utils.SecureLicenseManager;
import com.hpp.daftree.utils.SyncPreferencesLicence;
import com.hpp.daftree.utils.VersionManager;

import java.io.File;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.concurrent.Executor;

import androidx.lifecycle.LiveData;
import androidx.lifecycle.Observer;
import androidx.security.crypto.EncryptedSharedPreferences;
import androidx.security.crypto.MasterKeys;

import com.google.android.gms.tasks.OnCompleteListener;
import com.hpp.daftree.database.AccountType;
import com.hpp.daftree.syncmanagers.FirestoreSyncManager;
//import com.hpp.daftree.ui.RewardWelcomeActivity;

import java.util.HashMap;
import java.util.Map;
import java.util.concurrent.atomic.AtomicBoolean;

public class LoginActivity extends BaseActivity implements LanguageDialog.OnLanguageSelectedListener {
    private ActivityLoginBinding binding;
    //    private LoginViewModel viewModel;
    private ActivityResultLauncher<Intent> googleSignInLauncher;
    //    private CallbackManager facebookCallbackManager;
    private static final String TAG = "LoginActivity";
    private GoogleDriveHelper googleDriveHelper;
    private Executor executor;
    private BiometricPrompt biometricPrompt;
    private BiometricPrompt.PromptInfo promptInfo;
    private FirebaseAuth firebaseAuth;
    private GoogleSignInClient mGoogleSignInClient;
    private FirebaseFirestore firestore;
    private DaftreeRepository repository;
    private static final int STORAGE_PERMISSION_CODE = 1001;
    private static final int STORAGE_PERMISSION_REQUEST_CODE = 201;
    private AppDatabase db;
    private SyncPreferences sharedPreferences;
    private GoogleAuthHelper googleAuthHelper;
    private LicenseManager licenseManager;
    private ReferralManager referralManager;
    private boolean isNewUser = false;
    private boolean isSyncDialogShowing = false;
    private int count = 0;
    private int count2 = 0;
    private View rootView;
    private String referrerUid;
    private static final int LOGIN_TIMEOUT = 60000 * 3; // 30 ثانية
    private Handler loginTimeoutHandler;
    private AppLockManager lockManager;
    private LanguageViewModel languageViewModel;
    private ProfileViewModel viewModelUserProfile; // لاستدعاء بيانات المستخدم
    private ProgressDialog progressDialog;
    private boolean isRegistrationInProgress = false;

    public interface UserCheckCallback {
        void onCheckComplete(boolean isDeleted);
    }

    // مشغل لطلب صلاحية الموقع

    private FusedLocationProviderClient fusedLocationClient;
    private final ActivityResultLauncher<String> requestPermissionLauncher =
            registerForActivityResult(new ActivityResultContracts.RequestPermission(), isGranted -> {

                if (isGranted) {
                    setupLocalCurrencyAndProceed();
                } else {
//                    Toast.makeText(this, "لم يتم منح الإذن، سيتم إضافة العملة الافتراضية.", Toast.LENGTH_LONG).show();
                    SnackbarHelper.showSnackbar(binding.getRoot(), getString(R.string.location_permission_denied), SnackbarHelper.SnackbarType.ERROR);

                    addDefaultCurrencyAndProceed();
                }
            });
    private SharedPreferences prefs, referral_prefs;
    private boolean isFirstRun;

    private boolean isApplyingLanguage = false;
    private String lockType = "";
    FirebaseUser currentUser;
    private boolean isGuest = false;
    private String guestUID = "";
    private boolean isRegisterGuestMode = false;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
//        binding = DataBindingUtil.setContentView(this, R.layout.activity_login);
        applyLocale(this, PreferenceHelper.getLanguage(this));

        binding = ActivityLoginBinding.inflate(getLayoutInflater());
        setContentView(binding.getRoot());
        //   binding.getRoot().setBackgroundColor(R.color.primary);  //Color.parseColor("#2196F3"));
        MyApplication.applyGlobalTextWatcher(binding.getRoot());
        rootView = binding.getRoot();
        // تسجيل الضيف
        isRegisterGuestMode = getIntent().getBooleanExtra("registerGuest", false);
        if (isRegisterGuestMode) {
            // إخفاء topContainer و tvGuest
            binding.topContainer.setVisibility(View.GONE);
            binding.tvGuest.setVisibility(View.GONE);
        }
        setupFacebookLogin();
        prefs = getSharedPreferences("AppPrefs", MODE_PRIVATE);
        referral_prefs = getSharedPreferences("referral_prefs", MODE_PRIVATE);
        isFirstRun = prefs.getBoolean("first_run", true);
        isNewUser = prefs.getBoolean("isNewUser", false);
        referrerUid = referral_prefs.getString("referrer_uid", "");
        firebaseAuth = FirebaseAuth.getInstance();
        db = AppDatabase.getDatabase(getApplicationContext());
        repository = new DaftreeRepository(getApplication());
        fusedLocationClient = LocationServices.getFusedLocationProviderClient(this);
        firestore = FirebaseFirestore.getInstance();
        referralManager = new ReferralManager(this);
        // استخدام GoogleAuthHelper
        licenseManager = new LicenseManager(this);
//        applySavedLanguage();
        firebaseAuth = FirebaseAuth.getInstance();
        currentUser = FirebaseAuth.getInstance().getCurrentUser();
        sharedPreferences = new SyncPreferences(this);
        lockManager = new AppLockManager(this);
        viewModelUserProfile = new ViewModelProvider(this).get(ProfileViewModel.class);
        languageViewModel = new ViewModelProvider(this).get(LanguageViewModel.class);


        executor = ContextCompat.getMainExecutor(this);
        lockType = lockManager.getLockType();
        // Initialize components
//        facebookCallbackManager = CallbackManager.Factory.create();
//        googleDriveHelper = new GoogleDriveHelper(this);
        executor = ContextCompat.getMainExecutor(this);
        googleAuthHelper = new GoogleAuthHelper(this, licenseManager, repository);

//        new Handler(Looper.getMainLooper()).postDelayed(() -> checkUserSession(), 500);

        setupDisclaimer();

//        binding.tvGuest.setOnClickListener(v -> {
//            guestUID = UUIDGenerator.generateSequentialUUID().toString();
//            SecureLicenseManager.getInstance(this).setGuest(true);
//            SecureLicenseManager.getInstance(this).setGuestUID(guestUID);
//        });
//        isGuest = SecureLicenseManager.getInstance(this).isGuest();

        binding.tvGuest.setOnClickListener(v -> {
            SecureLicenseManager.getInstance(this).setGuest(true);
            isGuest = true;
//            startGuestSession();
            updateProgressDialog(getString(R.string.preper_guest_account));
            createNewUserGuest();
        });

        binding.googleSignInButton.setOnClickListener(v -> {
            if (!isNetworkAvailable()) {
                Toast.makeText(this, getString(R.string.no_internet), Toast.LENGTH_SHORT).show();
                return;
            }
//            //showLoading(true);
            loginGoogle();
        });
        binding.btnEmail1.setOnClickListener(v -> toggleFormVisibility("emailEnter"));
        binding.registerTextView.setOnClickListener(v -> {
            toggleFormVisibility("register");
        });
        binding.registerButton.setOnClickListener(v -> validateAndRegisterUser());
        binding.loginTextView.setOnClickListener(v -> toggleFormVisibility("emailEnter"));
        handleIncomingDeepLink(getIntent());

        // Trigger initial app open logic
        binding.loginButton.setOnClickListener(v -> validateAndLoginUser());

        // عند الضغط على نص "أنشئ حساباً"

        binding.forgotPasswordTextView.setOnClickListener(v -> {
            String currentEmail = binding.emailEditText.getText().toString().trim();
            showForgotPasswordDialog(currentEmail);
        });

        handleAppOpen();
    }

    /**
     * بدء جلسة المستخدم الضيف
     */
    private void startGuestSession() {
        isGuest = true;
        Log.d(TAG, "بدء جلسة الضيف" + " isGuest: " + isGuest);
        // عرض ProgressDialog
        showProgressDialog(getString(R.string.preparing_guest_account));
        // توليد guestUID
        SecureLicenseManager.getInstance(this).setGuest(true);
        isGuest = true;

        // تعيين first_run إلى false بعد اختيار اللغة
        SharedPreferences.Editor editor = prefs.edit();
        editor.putBoolean("first_run", false);
        editor.apply();
        // بدء عملية إنشاء حساب الضيف
        initializeGuestSession();
    }

    /**
     * تهيئة جلسة الضيف
     */
    private void initializeGuestSession() {
        updateProgressDialog(getString(R.string.preparing_basic_data));

        new Handler(Looper.getMainLooper()).postDelayed(() -> {
            // التحقق مما إذا كان هذا أول تشغيل للضيف
            if (isFirstRun) {
                createNewUserGuest();
                Log.d(TAG, "اول تشغيل للضيف");
            } else {
                // إذا لم يكن أول تشغيل، انتقل مباشرة
                guestUID = SecureLicenseManager.getInstance(this).guestUID();
                Log.d(TAG, "ضيف قديم " + " guestUID: " + guestUID);
                proceedToGuestMain();
            }
        }, 1000);
    }

    private void createNewUserGuest() {
        try {
            Log.d(TAG, "start انشاء حساب للضيف");
            updateProgressDialog(getString(R.string.preper_guest_account));
            String guestUid = UUIDGenerator.generateSequentialUUID().toString();
            SecureLicenseManager.getInstance(this).setGuestUID(guestUid);
            guestUID = guestUid;
            FirebaseFirestore firestore = FirebaseFirestore.getInstance();
            // ✅ التأكد من أن guestUID غير فارغ
            if (TextUtils.isEmpty(guestUID)) {
                guestUID = UUIDGenerator.generateSequentialUUID().toString();
                SecureLicenseManager.getInstance(this).setGuestUID(guestUID);
            }
            Log.d(TAG, "انشاء حساب للضيف" + " guestUID: " + guestUID + " isGuest: " + isGuest);
            User newUser = new User();
            newUser.setOwnerUID(guestUID);
            newUser.setEmail("");
            newUser.setName(getString(R.string.ar_long_text_20));
            newUser.setCompany(getString(R.string.ar_long_text_20));
            newUser.setAddress(getString(R.string.ar_text_10_1));
            newUser.setPhone("+967 734 249 712");
            newUser.setUserType("guest");
            newUser.setSyncStatus("NEW");
            newUser.setIs_active(true);
            newUser.setLast_login(User.getCurrentLocalDateTime());
            newUser.setIs_premium(false);
            newUser.setCreated_at(User.getCurrentLocalDateTime());
            newUser.setLogin_count(1);
            newUser.setMax_devices(1);
            newUser.setTransactions_count(0);
            newUser.setMax_transactions(LicenseManager.FREE_TRANSACTION_LIMIT);

            DeviceInfo currentDevice = licenseManager.getCurrentDeviceInfo();
            newUser.getDevices().put(currentDevice.getDeviceId(), currentDevice);

            // ✅ حفظ المستخدم محلياً أولاً في SQLite
            saveGuestUserLocally(newUser);

            // ✅ محاولة الحفظ في Firestore إذا كان هناك اتصال
            if (isNetworkAvailable()) {
                saveGuestToFirestore(newUser);
            } else {
                // ✅ إذا لم يكن هناك اتصال، وضع علامة للمزامنة لاحقاً
                Log.d(TAG, "لا يوجد اتصال بالإنترنت، تم حفظ الضيف محلياً وسيتم المزامنة لاحقاً");
//                setupGuestData();
                showProgressDialog(getString(R.string.preper_guest_account));
                checkLocationPermission();
            }

        } catch (Exception e) {
            Log.e(TAG, "createNewUserGuest Error: " + e);
            // ✅ الاستمرار حتى مع وجود خطأ
//            setupGuestData();
            showProgressDialog(getString(R.string.preper_guest_account));
            checkLocationPermission();
        }
    }

    // ✅ دالة جديدة لحفظ الضيف محلياً في SQLite
    private void saveGuestUserLocally(User guestUser) {
        AppDatabase.databaseWriteExecutor.execute(() -> {
            try {
                // حفظ في جدول users المحلي مع تمييزه كضيف
                db.userDao().upsert(guestUser);
                Log.d(TAG, "تم حفظ المستخدم الضيف محلياً في SQLite: " + guestUser.getOwnerUID());
            } catch (Exception e) {
                Log.e(TAG, "خطأ في حفظ الضيف محلياً: " + e.getMessage());
            }
        });
    }

    // ✅ دالة جديدة للحفظ في Firestore مع معالجة الأخطاء
    private void saveGuestToFirestore(User guestUser) {
        FirebaseFirestore firestore = FirebaseFirestore.getInstance();

        firestore.collection("guests").document(guestUID.trim()).set(guestUser)
                .addOnCompleteListener(task -> {
                    if (task.isSuccessful()) {
                        Log.d(TAG, "تم إنشاء حساب الضيف في Firestore: " + guestUID);
                        new VersionManager(LoginActivity.this).setFirestoreUser_isAdded(true);
                        AppDatabase.databaseWriteExecutor.execute(() -> {
                            try {
                                // حفظ في جدول users المحلي مع تمييزه كضيف

                                guestUser.setSyncStatus("SYNCED");
                                db.userDao().upsert(guestUser);
                                Log.d(TAG, "تم تحديث المستخدم الضيف محلياً في SQLite: " + guestUser.getOwnerUID());
                            } catch (Exception e) {
                                Log.e(TAG, "خطأ في تحديث الضيف محلياً: " + e.getMessage());
                            }
                        });
                    } else {
                        Log.e(TAG, "فشل إضافة الضيف في Firestore، سيتم المزامنة لاحقاً: " + task.getException());

                    }
//                    .
//                    setupGuestData();
                    showProgressDialog(getString(R.string.preper_guest_account));
                    checkLocationPermission();
                })
                .addOnFailureListener(e -> {
                    Log.e(TAG, "فشل إضافة الضيف في Firestore: " + e.getMessage());

//                    setupGuestData();
                    showProgressDialog(getString(R.string.preper_guest_account));
                    checkLocationPermission();
                });
    }


    /**
     * إعداد بيانات الضيف
     */
    private void setupGuestData() {
        updateProgressDialog(getString(R.string.setting_up_guest_data));

        new Handler(Looper.getMainLooper()).postDelayed(() -> {
            // التحقق من إذن الموقع وإعداد العملة
            checkLocationPermissionForGuest();
        }, 500);
    }

    /**
     * التحقق من إذن الموقع للضيف
     */
    private void checkLocationPermissionForGuest() {
        updateProgressDialog(getString(R.string.checking_location_permission));

        if (ContextCompat.checkSelfPermission(this, Manifest.permission.ACCESS_COARSE_LOCATION) == PackageManager.PERMISSION_GRANTED) {
            Log.d(TAG, "الإذن ممنوح - جاري تحديد العملة المحلية");
            setupLocalCurrencyForGuest();
        } else {
            Log.d(TAG, "طلب إذن الموقع");
            showLocationPermissionDialogForGuest();
        }
    }

    /**
     * عرض ديالوج إذن الموقع للضيف
     */
    private void showLocationPermissionDialogForGuest() {
        hideProgressDialog(); // إخفاء ProgressDialog مؤقتاً لعرض الديالوج


        new MaterialAlertDialogBuilder(this)
                .setTitle(getString(R.string.currency_setup_title))
                .setMessage(getString(R.string.currency_setup_message))
                .setPositiveButton(getString(R.string.use_location), (dialog, which) -> {
                    showProgressDialog(getString(R.string.adding_default_currency));
                    requestPermissionLauncher.launch(Manifest.permission.ACCESS_COARSE_LOCATION);
                })
                .setNegativeButton(getString(R.string.skip_location), (dialog, which) -> {
                    showProgressDialog(getString(R.string.adding_default_currency));
                    addDefaultCurrencyForGuest();
                })
                .setCancelable(false)
                .show();

    }

    /**
     * إعداد العملة المحلية للضيف
     */
    @SuppressLint("MissingPermission")
    private void setupLocalCurrencyForGuest() {
        updateProgressDialog(getString(R.string.detecting_local_currency));

        fusedLocationClient.getLastLocation().addOnSuccessListener(this, location -> {
            if (location != null) {
                try {
                    Geocoder geocoder = new Geocoder(this, Locale.getDefault());
                    String countryCode = geocoder.getFromLocation(location.getLatitude(), location.getLongitude(), 1).get(0).getCountryCode();
                    Locale locale = new Locale("", countryCode);
                    java.util.Currency currencyInfo = java.util.Currency.getInstance(locale);
                    String currencyName = currencyInfo.getDisplayName(new Locale(savedLanguage));
                    Log.d("GuestCurrency", "العملة المكتشفة: " + currencyName);
                    addCurrencyToDatabaseForGuest(currencyName);
                } catch (Exception e) {
                    Log.e("GuestCurrency", "فشل تحديد العملة", e);
                    addDefaultCurrencyForGuest();
                }
            } else {
                Log.w("GuestCurrency", "الموقع غير متاح");
                addDefaultCurrencyForGuest();
            }
        });
    }

    /**
     * إضافة العملة الافتراضية للضيف
     */
    private void addDefaultCurrencyForGuest() {
        addCurrencyToDatabaseForGuest(getString(R.string.local_currency));
    }

    private void addCurrencyToDatabaseForGuest(String name) {
        Log.d(TAG, "إضافة العملة للضيف: " + name);

        AppDatabase.databaseWriteExecutor.execute(() -> {
            try {
                // التحقق من عدم وجود عملات مسبقاً
                int currencyCount = db.currencyDao().getCurrencyCount();
                if (currencyCount == 0) {
                    Currency existing = repository.getCurrencyByName(name);
                    if (existing == null) {
                        Currency newCurrency = new Currency();
                        newCurrency.setName(name);
                        newCurrency.setOwnerUID(guestUID);
                        newCurrency.setSyncStatus("NEW");
                        newCurrency.setDefault(true);
                        newCurrency.setFirestoreId(UUIDGenerator.generateSequentialUUID().toString());
                        newCurrency.setLastModified(System.currentTimeMillis());
                        sharedPreferences.setLocalCurrency(name.trim());
                        MyApplication.defaultCurrencyName = name.trim();
                        db.currencyDao().insert(newCurrency);
                        Log.d(TAG, "تم إضافة العملة: " + name);
                    }
                }

                // التحقق من أنواع الحسابات
                int accountTypeCount = db.accountTypeDao().getAccountTypeCount();
                if (accountTypeCount == 0) {
                    Resources localizedResources = LanguageHelper.getLocalizedResources(this);
                    String[] accountTypes = {
                            localizedResources.getString(R.string.account_type_customer),
                            localizedResources.getString(R.string.account_type_supplier),
                            localizedResources.getString(R.string.account_type_general)
                    };

                    for (String type : accountTypes) {
                        AccountType account_Type = repository.getAccountTypeByName(type);
                        if (account_Type == null) {
                            AccountType accountType = new AccountType();
                            accountType.setName(type);
                            accountType.setOwnerUID(guestUID);
                            accountType.setFirestoreId(UUIDGenerator.generateSequentialUUID().toString());
                            accountType.setSyncStatus("NEW");
                            accountType.setDefault(true);
                            accountType.setLastModified(System.currentTimeMillis());
                            db.accountTypeDao().insert(accountType);
                            Log.d(TAG, "تم إضافة نوع الحساب: " + type);
                        }
                    }
                }

                // تهيئة المستخدم الافتراضي
                MyApplication.initializeDefaultUser(getApplicationContext(), db);

                runOnUiThread(() -> {
                    hideProgressDialog();
                    Log.d(TAG, "تم إعداد بيانات الضيف بنجاح");
                    proceedToGuestMain();
                });

            } catch (Exception e) {
                Log.e(TAG, "خطأ في إعداد بيانات الضيف", e);
                runOnUiThread(() -> {
                    hideProgressDialog();
                    SnackbarHelper.showSnackbar(binding.getRoot(),
                            "خطأ في إعداد البيانات",
                            SnackbarHelper.SnackbarType.ERROR);
                });
            }
        });
    }

    /**
     * الانتقال إلى الشاشة الرئيسية كضيف
     */
    private void proceedToGuestMain() {
        Log.d(TAG, "الانتقال إلى الشاشة الرئيسية كضيف");

        // تحديث حالة first_run
        SharedPreferences.Editor editor = prefs.edit();
        editor.putBoolean("first_run", false);
        editor.apply();

        hideProgressDialog();

        Intent intent = new Intent(this, MainActivity.class);
        intent.setFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_CLEAR_TASK);
        startActivity(intent);
        finish();
    }

    private void guestUserData() {
        Log.d(TAG, " الضيف");
        if (isFirstRun) {
            Log.d(TAG, "1 الضيف");
            // إذا كان أول تشغيل، ابدأ جلسة الضيف
            startGuestSession();

        } else {

            Log.d(TAG, "2 الضيف");
            // إذا لم يكن أول تشغيل، انتقل مباشرة
            String lockType = lockManager.getLockType();
            if (lockType != null && !lockType.isEmpty()) {
                isAppLocked = true;
                new Handler(Looper.getMainLooper()).postDelayed(() -> {
                    startActivity(new Intent(this, LockScreenActivity.class));
                    finish();
                }, 300);
            } else {
                proceedToGuestMain();
            }

        }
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

    @Override
    protected void onNewIntent(Intent intent) {
        super.onNewIntent(intent);
        handleDeepLink(intent);

    }

    private void handleDeepLink(Intent intent) {
        Uri data = intent.getData();
        if (data != null) {
            // معالجة الروابط من scheme daftree

            if ("daftree".equals(data.getScheme()) && "invite".equals(data.getHost())) {
                referrerUid = data.getQueryParameter("ref");
            }
            // معالجة الروابط من HTTPS
            else if ("https".equals(data.getScheme()) && "hpp-daftree.web.app".equals(data.getHost())) {
                referrerUid = data.getQueryParameter("ref");
            }
            // سجّل تفاصيل الرابط لأغراض التصحيح
            Log.d("DeepLink", "الرابط المستلم1: " + data.toString());
            Log.d("DeepLink", "كود الدعوة1: " + referrerUid);

            if (referrerUid != null && !referrerUid.isEmpty()) {
                // حفظ كود الدعوة في SharedPreferences للاستخدام لاحقًا
                SharedPreferences prefs = getSharedPreferences("referral_prefs", MODE_PRIVATE);
                prefs.edit().putString("referrer_uid", referrerUid).apply();

            }
        }
    }

    String savedLanguage = "";

    public void handleAppOpen() {


        if (isFirstRun) {
            showLanguageDialog();
        } else {
            isGuest = SecureLicenseManager.getInstance(this).isGuest();
            savedLanguage = prefs.getString("language", "ar");
            LanguageHelper.setLocale(this, savedLanguage);
            if (isRegisterGuestMode) {
                toggleFormVisibility("loginOptions");
            } else if (isGuest) {
                guestUserData();
            } else {

                handleAfterLanguageSelection();
            }
        }
    }

    private void showLanguageDialog() {
        LanguageDialog dialog = new LanguageDialog(this, this);
        dialog.show();
    }

    @Override
    public void onLanguageSelected(String languageCode) {
        SharedPreferences.Editor editor = prefs.edit();
        editor.putString("language", languageCode);
        editor.putBoolean("first_run", false);
        editor.apply();
        LanguageHelper.setLocale(this, languageCode);
        recreate();
        toggleFormVisibility("loginOptions");
    }


    //    @Override
//    public void onLanguageConfirmed() {
//        toggleFormVisibility("loginOptions");
//    }

    boolean isDelete = false;

    private void dialogeDelete() {
        new MaterialAlertDialogBuilder(this)
                .setTitle(getString(R.string.user_remove_tit))
                .setMessage(getString(R.string.user_remove)).setPositiveButton(getString(R.string.ok), (dialog, which) -> {
                    // تنفيذ عملية تسجيل الخروج الكاملة
                    performLogout();
                })
                .setCancelable(false)
                .setIcon(R.drawable.ic_alert)
                .show();
    }

    boolean isAppLocked = false;

    public void handleAfterLanguageSelection_last() {
        binding.getRoot().setBackgroundColor(Color.WHITE);
        FirebaseUser currentUser = FirebaseAuth.getInstance().getCurrentUser();
        if (currentUser != null) {
            if ((isUserDeleted(currentUser.getEmail()))) {
                dialogeDelete();
                toggleFormVisibility("loginOptions");

                isDelete = true;
                return;
            }
        }
        // 1. تحقق مما إذا كان المستخدم مسجلاً دخوله
        if (currentUser == null) {

            // إذا لم يكن مسجلاً، أظهر خيارات الدخول
            toggleFormVisibility("loginOptions");
            // تحقق من وجود رابط دعوة
            if (referrerUid != null) {
                referralManager.saveReferrerUid(referrerUid);
                //  handleIncomingDeepLink(getIntent());
            }
            return;
        }
        if (isNewUser) {
            if (referrerUid != null) {
                referralManager.saveReferrerUid(referrerUid);
                referralManager.applyReferralRewardIfAvailable(currentUser.getUid());
                SharedPreferences prefs = getSharedPreferences("referral_prefs", MODE_PRIVATE);
                prefs.edit().remove("referrer_uid").apply();

            }
            checkLocationPermission();
            return;
        }
        String lockType = lockManager.getLockType();
        if (lockType != null && !lockType.isEmpty()) {


            isAppLocked = true;

            new Handler(Looper.getMainLooper()).postDelayed(() -> {
                startActivity(new Intent(this, LockScreenActivity.class));
                finish();
            }, 300);
            // إذا كان هناك قفل، أظهر شاشة القفل المناسبة
//            checkLockScreen();
        } else {
            // 3. إذا لم يكن هناك قفل، انتقل مباشرة إلى الشاشة الرئيسية
            Intent mainIntent = new Intent(this, MainActivity.class);
            if (referrerUid != null) {
                // إذا كان هناك كود دعوة، نعرض رسالة أن المستخدم مسجل مسبقًا
                mainIntent.putExtra("REFERRER_UID", referrerUid);
                mainIntent.putExtra("SHOW_ALREADY_REGISTERED", true);
            }
            startActivity(mainIntent);
            finish();
        }
    }


    public void onEmailLoginClick() {
        toggleFormVisibility("emailEnter");
    }

    public void onSignupClick() {
        toggleFormVisibility("register");
    }

    public void onBackToLoginOptions() {
        toggleFormVisibility("loginOptions");
    }

    private boolean isLoginOptionsVisible = true;
    private long backPressedTime = 0;

    @Override
    public void onBackPressed() {
        if (!isAppLocked) {
            onBackToLoginOptions();
        }
        // إذا كانت مخفية، التحقق إذا كان الضغط مزدوج للخروج
        if (backPressedTime + 2000 > System.currentTimeMillis()) {
            super.onBackPressed();
            finish();
        } else {
            Toast.makeText(this, "اضغط مرة أخرى للخروج", Toast.LENGTH_SHORT).show();
        }
        backPressedTime = System.currentTimeMillis();

    }

    private void toggleFormVisibility(String form) {
        binding.topContainer.setVisibility(View.VISIBLE); // Always show top unless in specific modes
        binding.loginOptions.setVisibility(View.GONE);
        binding.emailEnterForm.setVisibility(View.GONE);
        binding.registerForm.setVisibility(View.GONE);
        binding.lockScreenForm.setVisibility(View.GONE);
        binding.getRoot().setBackgroundColor(Color.WHITE); // Default natural background

        switch (form) {
            case "initial":
                binding.getRoot().setBackgroundColor(Color.parseColor("#2196F3"));
                hideAllExceptTopContainer();
                break;
            case "loginOptions":
                showLoginOptions();
                break;
            case "emailEnter":
                binding.emailEnterForm.setVisibility(View.VISIBLE);
                // binding.topContainer.setVisibility(View.GONE);
                break;
            case "register":
                binding.registerForm.setVisibility(View.VISIBLE);
                // binding.topContainer.setVisibility(View.GONE);
                break;
            case "lock":
                binding.lockScreenForm.setVisibility(View.VISIBLE);
                // binding.topContainer.setVisibility(View.GONE);
                break;
        }
    }

    private void hideAllExceptTopContainer() {
        binding.topContainer.setVisibility(View.VISIBLE);
        binding.loginOptions.setVisibility(View.GONE);
        binding.emailEnterForm.setVisibility(View.GONE);
        binding.registerForm.setVisibility(View.GONE);
        binding.lockScreenForm.setVisibility(View.GONE);
        fadeIn(binding.icLogo);
        fadeIn(binding.tvWelcome);
        fadeIn(binding.tvAppName);
    }

    private void showLoginOptions() {
        binding.getRoot().setBackgroundColor(Color.WHITE);
        binding.loginOptions.setVisibility(View.VISIBLE);
    }

    public void requestSignIn(Intent signInIntent, ActivityResultLauncher<Intent> launcher) {
        launcher.launch(signInIntent);
    }


    private void fadeIn(View view) {
        ObjectAnimator animator = ObjectAnimator.ofFloat(view, "alpha", 0f, 1f);
        animator.setDuration(800);
        animator.start();
    }

    private void setupDisclaimer() {
        String text = getString(R.string.agreement_text);
        SpannableString spannable = new SpannableString(text);

        ClickableSpan termsSpan = new ClickableSpan() {
            @Override
            public void onClick(View widget) {
                startActivity(new Intent(Intent.ACTION_VIEW, Uri.parse("https://hpp-daftree.web.app/terms.html")));
            }
        };
        ClickableSpan privacySpan = new ClickableSpan() {
            @Override
            public void onClick(View widget) {
                startActivity(new Intent(Intent.ACTION_VIEW, Uri.parse("https://hpp-daftree.web.app/privacy.html")));
            }
        };

        int termsStart = text.indexOf(getString(R.string.terms_cond));
        int termsEnd = termsStart + (getString(R.string.terms_cond)).length();
        spannable.setSpan(termsSpan, termsStart, termsEnd, Spanned.SPAN_EXCLUSIVE_EXCLUSIVE);// يشير الخطا الى هنا

        int privacyStart = text.indexOf(getString(R.string.privacy_cond));
        int privacyEnd = privacyStart + (getString(R.string.privacy_cond)).length();
        spannable.setSpan(privacySpan, privacyStart, privacyEnd, Spanned.SPAN_EXCLUSIVE_EXCLUSIVE);

        binding.tvAgreement.setText(spannable);
        binding.tvAgreement.setMovementMethod(LinkMovementMethod.getInstance());
    }


    private void checkLocationPermission() {

        Log.d(TAG, getString(R.string.checking_location_permission));
        updateProgressDialog(getString(R.string.checking_location_permission));
        if (ContextCompat.checkSelfPermission(this, Manifest.permission.ACCESS_COARSE_LOCATION) == PackageManager.PERMISSION_GRANTED) {
            Log.d(TAG, getString(R.string.detecting_local_currency));

            updateProgressDialog(getString(R.string.detecting_local_currency));
            setupLocalCurrencyAndProceed();
        } else {
            Log.d(TAG, getString(R.string.requesting_location_permission));
            updateProgressDialog(getString(R.string.requesting_location_permission));
            showLocationPermissionExplanation();

        }
    }

    private void showLocationPermissionExplanation() {
        hideProgressDialog();
        new MaterialAlertDialogBuilder(this)
                .setTitle(getString(R.string.currency_setup_title))
                .setMessage(getString(R.string.currency_setup_message))
                .setPositiveButton(getString(R.string.use_location), (dialog, which) -> requestPermissionLauncher.launch(Manifest.permission.ACCESS_COARSE_LOCATION))
                .setNegativeButton(getString(R.string.skip_location), (dialog, which) -> addDefaultCurrencyAndProceed())
                .setCancelable(false)
                .show();
    }

    @SuppressLint("MissingPermission")
    private void setupLocalCurrencyAndProceed() {
        Log.d(TAG, getString(R.string.detecting_local_currency));
        updateProgressDialog(getString(R.string.detecting_local_currency));
        fusedLocationClient.getLastLocation().addOnSuccessListener(this, location -> {
            if (location != null) {
                try {
                    Geocoder geocoder = new Geocoder(this, Locale.getDefault());
                    String countryCode = geocoder.getFromLocation(location.getLatitude(), location.getLongitude(), 1).get(0).getCountryCode();
                    Locale locale = new Locale("", countryCode);
                    java.util.Currency currencyInfo = java.util.Currency.getInstance(locale);
                    String currencyName = currencyInfo.getDisplayName(new Locale(savedLanguage));
                    String currencyCode = currencyInfo.getCurrencyCode();
                    Log.d("LocalCurrency", "العملة المكتشفة: " + "language: " + savedLanguage + "currencyName: " + currencyName + "countryCode: " + countryCode);
                    addCurrencyToDatabase(currencyName);
                } catch (Exception e) {
                    Log.e("LocalCurrency", "فشل تحديد العملة، سيتم استخدام الافتراضية.", e);
                    addDefaultCurrencyAndProceed();
                }
            } else {
                Log.w("LocalCurrency", "الموقع غير متاح، سيتم استخدام العملة الافتراضية.");
                addDefaultCurrencyAndProceed();
            }
        });
    }

    private void addDefaultCurrencyAndProceed() {
        addCurrencyToDatabase(getString(R.string.local_currency));
    }

    private void addCurrencyToDatabase(String name) {
        String uid;
        if (isGuest) {
            uid = guestUID;
        } else {
            uid = FirebaseAuth.getInstance().getUid();
        }
        Log.d(TAG, "إضافة العمله");
        AppDatabase.databaseWriteExecutor.execute(() -> {
            int currencyCount = db.currencyDao().getCurrencyCount();
            int accTypeCount = db.accountTypeDao().getAccountTypeCount();
//            if (currencyCount > 0) {
//                Log.d(TAG, "تم إضافة العملة مسبقاً، تخطي الإضافة");
//                runOnUiThread(() -> {
//                    //showLoading(false);
//                    navigateToMainActivity(true);
//                });
//                return;
//            }

            if (db.currencyDao().getCurrencyCount() < 1) {
                Currency existing = repository.getCurrencyByName(name);
                Log.e(TAG, "defaultCurrencyName: " + name);
                if (existing == null) {
                    Currency newCurrency = new Currency();
                    newCurrency.setName(name);
                    newCurrency.setOwnerUID(uid);
                    newCurrency.setSyncStatus("NEW");
                    newCurrency.setDefault(true);
                    newCurrency.setFirestoreId(UUIDGenerator.generateSequentialUUID().toString());
                    newCurrency.setLastModified(System.currentTimeMillis());
                    sharedPreferences.setLocalCurrency(name.trim());
                    MyApplication.defaultCurrencyName = (name.trim());
                    db.currencyDao().insert(newCurrency);
                }
                Resources localizedResources = LanguageHelper.getLocalizedResources(this);
                String[] accountTypes = {
                        localizedResources.getString(R.string.account_type_customer),
                        localizedResources.getString(R.string.account_type_supplier),
                        localizedResources.getString(R.string.account_type_general)
                };
                if (accTypeCount > 0) {
                    runOnUiThread(() -> {
                        //showLoading(false);
                        navigateToMainActivity(true);
                    });
                    return;
                }
                for (String type : accountTypes) {
                    AccountType account_Type = repository.getAccountTypeByName(type);
                    if (account_Type == null) {
                        Log.d(TAG, "إضافة انواع الحسابات: " + type);
                        AccountType accountType = new AccountType();
                        accountType.setName(type);
                        accountType.setOwnerUID(uid);
                        accountType.setFirestoreId(UUIDGenerator.generateSequentialUUID().toString());
                        accountType.setSyncStatus("NEW");
                        accountType.setDefault(true);
                        accountType.setLastModified(System.currentTimeMillis());
                        db.accountTypeDao().insert(accountType);
                    }
                }
            }
            runOnUiThread(() -> {
                MyApplication.initializeDefaultUser(getApplicationContext(), db);
                //showLoading(false);
                Log.d(TAG, "تمت إضافة العملة بنجاح، جاري الانتقال إلى الشاشة الرئيسية...");
                navigateToMainActivity(true);
            });
        });
    }

    private void addCurrencyToDatabaseforGuest(String name) {

        Log.d(TAG, "إضافة العمله");
        String uid = guestUID;
        AppDatabase.databaseWriteExecutor.execute(() -> {
            if (db.currencyDao().getCurrencyCount() < 1) {
                Currency existing = repository.getCurrencyByName(name);
                Log.e(TAG, "defaultCurrencyName: " + name);
                if (existing == null) {
                    Currency newCurrency = new Currency();
                    newCurrency.setName(name);
                    newCurrency.setOwnerUID(uid);
                    newCurrency.setSyncStatus("NEW");
                    newCurrency.setDefault(true);
                    newCurrency.setFirestoreId(UUIDGenerator.generateSequentialUUID().toString());
                    newCurrency.setLastModified(System.currentTimeMillis());
                    sharedPreferences.setLocalCurrency(name.trim());
                    MyApplication.defaultCurrencyName = (name.trim());
                    db.currencyDao().insert(newCurrency);
                }
                Resources localizedResources = LanguageHelper.getLocalizedResources(this);
                String[] accountTypes = {
                        localizedResources.getString(R.string.account_type_customer),
                        localizedResources.getString(R.string.account_type_supplier),
                        localizedResources.getString(R.string.account_type_general)
                };

                for (String type : accountTypes) {
                    AccountType account_Type = repository.getAccountTypeByName(type);
                    if (account_Type == null) {
                        Log.d(TAG, "إضافة انواع الحسابات: " + type);
                        AccountType accountType = new AccountType();
                        accountType.setName(type);
                        accountType.setOwnerUID(uid);
                        accountType.setFirestoreId(UUIDGenerator.generateSequentialUUID().toString());
                        accountType.setSyncStatus("NEW");
                        accountType.setDefault(true);
                        accountType.setLastModified(System.currentTimeMillis());
                        db.accountTypeDao().insert(accountType);
                    }
                }
            }
            runOnUiThread(() -> {
                MyApplication.initializeDefaultUser(getApplicationContext(), db);
                //showLoading(false);
                Log.d(TAG, "تمت إضافة العملة بنجاح، جاري الانتقال إلى الشاشة الرئيسية...");
                navigateToMainActivity(true);
            });
        });
    }

    private void showForgotPasswordDialog(String prefilledEmail) {
        DialogForgotPasswordBinding dialogBinding = DialogForgotPasswordBinding.inflate(LayoutInflater.from(this));

        dialogBinding.emailEditText.setText(prefilledEmail);

        AlertDialog dialog = new AlertDialog.Builder(this)
                .setTitle(getString(R.string.forgot_password_title))
                .setView(dialogBinding.getRoot())
                .setPositiveButton(getString(R.string.forgot_password_send_button), null)
                .setNegativeButton(getString(R.string.forgot_password_cancel_button), (d, w) -> d.dismiss())
                .create();

        dialog.setOnShowListener(dialogInterface -> {
            dialog.getButton(AlertDialog.BUTTON_POSITIVE).setOnClickListener(v -> {
                EditText emailEditText = dialogBinding.emailEditText;
                String email = emailEditText.getText().toString().trim();

                if (TextUtils.isEmpty(email) || !Patterns.EMAIL_ADDRESS.matcher(email).matches()) {
                    Toast.makeText(this, getString(R.string.error_invalid_email), Toast.LENGTH_SHORT).show();
                    return;
                }

                sendPasswordResetEmail(email, dialog);
            });
        });

        dialog.show();
    }

    private void sendPasswordResetEmail(String email, AlertDialog dialog) {
        firebaseAuth.sendPasswordResetEmail(email)
                .addOnCompleteListener(task -> {
                    if (task.isSuccessful()) {
                        Toast.makeText(this, getString(R.string.forgot_password_sent), Toast.LENGTH_LONG).show();
                        dialog.dismiss();
                    } else {
                        Toast.makeText(this, getString(R.string.error_generic), Toast.LENGTH_SHORT).show();
                    }
                });
    }

    private void navigateToSyncData() {
        String uid = FirebaseAuth.getInstance().getUid() != null ?
                FirebaseAuth.getInstance().getUid() : "";
        SyncPreferencesLicence prefs = new SyncPreferencesLicence(this);
        if (uid == null) {
            Log.e(TAG, "المستخدم غير مسجل دخوله، إلغاء المزامنة");
            return;
        }

        SharedPreferences prefs2 = getSharedPreferences("prefs_uid", MODE_PRIVATE);
        prefs2.edit().putString("uid", FirebaseAuth.getInstance().getUid()).apply();

        repository.setUserUID(FirebaseAuth.getInstance().getUid());

        if (!prefs.isFirstSyncComplete()) {
            //showLoading(true);
            AppDatabase.databaseWriteExecutor.execute(() -> {

                runOnUiThread(() -> {
                    if (isNewUser) {
                        addDefaultData(db, this);
                        insertDefaultUser();
                        navigateToMainActivity(true);
                    } else {
                        runOnUiThread(() -> {
                            //showLoading(false);
                            showSyncDialog();
                        });
                    }
                });
            });
        } else {
            //showLoading(false);
//            FirestoreSyncManager syncManager = FirestoreSyncManager.getInstance();
//            syncManager.startListening(new DaftreeRepository(getApplication()),this);
            navigateToMainActivity(false);
        }
    }

    private void insertDefaultUser() {
        db.databaseWriteExecutor.execute(() -> {
            runOnUiThread(() -> {
                MyApplication.initializeDefaultUser(getApplicationContext(), db);
            });
        });
    }

    private void handleIncomingDeepLink(Intent intent) {
        Uri data = intent.getData();
        if (data != null && "daftree".equals(data.getScheme())) {
            referrerUid = data.getQueryParameter("ref");
            // سجّل تفاصيل الرابط لأغراض التصحيح
            Log.d("DeepLink", "الرابط المستلم: " + data.toString());
            Log.d("DeepLink", "كود الدعوة: " + referrerUid);

            if (referrerUid != null && !referrerUid.isEmpty()) {
                Log.d("DeepLink", "تم استقبال دعوة من: " + referrerUid);
                referralManager.saveReferrerUid(referrerUid);
//                if (!googleAuthHelper.isSignedIn()) {
////                    loginGoogle();
//                }
            }
        }
    }

    void addDefaultData(AppDatabase db, Context context) {
        String uid = FirebaseAuth.getInstance().getUid();
        if (uid == null) uid = "";

        try {
            String finalUid = uid;
            db.runInTransaction(() -> {

                insertAccountType(db, getString(R.string.clients_account_type), finalUid);
                insertAccountType(db, getString(R.string.account_type_supplier), finalUid);
                insertAccountType(db, getString(R.string.account_type_general), finalUid);
            });
        } catch (Exception e) {
            Log.e("AppDatabase", "Error in addDefaultData: " + e.toString());
        }
    }

    private static void insertAccountType(AppDatabase db, String name, String uid) {
        AccountType accountType = new AccountType();
        accountType.name = name;
        accountType.setOwnerUID(uid);
        accountType.setFirestoreId(UUIDGenerator.generateSequentialUUID().toString());
        accountType.setSyncStatus("NEW");
        accountType.setDefault(true);
        accountType.setLastModified(System.currentTimeMillis());
        db.accountTypeDao().insert(accountType);
    }

    private void showSyncDialog() {
        count2 += 1;
        Log.e(TAG, "showSyncDialog Start Counting: " + count2);
        // ⭐ إصلاح: التحقق من اتصال الإنترنت قبل البدء
//        if (!isNetworkAvailable()) {
//            SnackbarHelper.showSnackbar(binding.getRoot(),
//                    getString(R.string.no_internet),
//                    SnackbarHelper.SnackbarType.ERROR);
//            navigateToMainActivity(false);
//            return;
//        }
        DialogSyncBinding dialogBinding = DialogSyncBinding.inflate(getLayoutInflater());
        AlertDialog dialog = new MaterialAlertDialogBuilder(this)
                .setView(dialogBinding.getRoot())
                .setCancelable(false)
                .create();
        dialog.show();

        FirestoreRestoreHelper restoreHelper = new FirestoreRestoreHelper(this);

        restoreHelper.startRestore(new FirestoreRestoreHelper.RestoreListener() {
            @Override
            public void onProgressUpdate(String message, int progress, int total) {
                runOnUiThread(() -> {
                    dialogBinding.syncMessageTextview.setText(message);
                    dialogBinding.syncProgressbar.setMax(total);
                    dialogBinding.syncProgressbar.setProgress(progress);
                    dialogBinding.syncProgressTextview.setText(progress + "/" + total);
                });
            }

            @Override
            public void onComplete() {
                runOnUiThread(() -> {
                    dialog.dismiss();
                    recreate();
                    new SyncPreferencesLicence(LoginActivity.this).setFirstSyncComplete(true);
                    navigateToMainActivity(false);
                });
            }

            @Override
            public void onError(String error) {
                runOnUiThread(() -> {
                    Log.e("FirestoreRestoreHelper", "Error during restore: " + error);
                    dialog.dismiss();
                    isSyncDialogShowing = false;
                    new AlertDialog.Builder(LoginActivity.this)
                            .setTitle(getString(R.string.sync_title))
                            .setMessage(getString(R.string.error_sync_message, error))
                            .setPositiveButton(getString(R.string.ok), (d, w) -> navigateToMainActivity(false))
                            .show();
                });
            }
        });
    }

    private void showSyncDialog2() {
        count2 += 1;
        Log.e(TAG, "showSyncDialog Start Counting: " + count2);

        // ⭐ إصلاح: التحقق من اتصال الإنترنت قبل البدء
        if (!isNetworkAvailable()) {
            SnackbarHelper.showSnackbar(binding.getRoot(),
                    getString(R.string.no_internet),
                    SnackbarHelper.SnackbarType.ERROR);
            navigateToMainActivity(false);
            return;
        }

        DialogSyncBinding dialogBinding = DialogSyncBinding.inflate(getLayoutInflater());
        AlertDialog dialog = new MaterialAlertDialogBuilder(this)
                .setView(dialogBinding.getRoot())
                .setCancelable(false)
                .create();
        dialog.show();

        FirestoreRestoreHelper restoreHelper = new FirestoreRestoreHelper(this);

        restoreHelper.startRestore(new FirestoreRestoreHelper.RestoreListener() {
            @Override
            public void onProgressUpdate(String message, int progress, int total) {
                runOnUiThread(() -> {
                    dialogBinding.syncMessageTextview.setText(message);
                    dialogBinding.syncProgressbar.setMax(total);
                    dialogBinding.syncProgressbar.setProgress(progress);
                    dialogBinding.syncProgressTextview.setText(progress + "/" + total);
                });
            }

            @Override
            public void onComplete() {
                runOnUiThread(() -> {
                    dialog.dismiss();
                    recreate();
                    new SyncPreferencesLicence(LoginActivity.this).setFirstSyncComplete(true);
                    navigateToMainActivity(false);
                });
            }

            @Override
            public void onError(String error) {
                runOnUiThread(() -> {
                    Log.e("FirestoreRestoreHelper", "Error during restore: " + error);
                    dialog.dismiss();
                    isSyncDialogShowing = false;

                    // ⭐ إصلاح: تحسين التعامل مع الأخطاء
                    if (error.contains("فشل في جلب") || error.contains("اتصال")) {
                        new AlertDialog.Builder(LoginActivity.this)
                                .setTitle(getString(R.string.connection_issue))
                                .setMessage(getString(R.string.sync_connection_error))
                                .setPositiveButton(getText(R.string.continue_button), (d, w) -> navigateToMainActivity(false))
                                .show();
                    } else {
                        new AlertDialog.Builder(LoginActivity.this)
                                .setTitle(getString(R.string.sync_title))
                                .setMessage("حدث خطأ أثناء المزامنة: " + error + "\nسيتم استخدام البيانات المحلية.")
                                .setPositiveButton(getString(R.string.ok), (d, w) -> navigateToMainActivity(false))
                                .show();
                    }
                });
            }
        });
    }

    private void navigateToMainActivity(boolean showWelcomeBanner) {
        // إلغاء أي عمليات معلقة أولاً
        cancelLoginTimeout();
        hideProgressDialog();

        // التأكد من إزالة جميع المراقبين
        if (viewModelUserProfile.getUserProfile().hasObservers()) {
            viewModelUserProfile.getUserProfile().removeObservers(this);
        }

        Intent intent = new Intent(this, MainActivity.class);
        intent.setFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_CLEAR_TASK);

        if (showWelcomeBanner) {
            intent.putExtra("SHOW_WELCOME_BANNER", true);
        }
        if (isGuest) {
            startActivity(intent);
            finish();
            return;
        }
        // تأخير بسيط لضمان استقرار الانتقال
        new Handler(Looper.getMainLooper()).postDelayed(() -> {
            SharedPreferences.Editor editor = prefs.edit();
            editor.putBoolean("isNewUser", false);
            editor.apply();
            startActivity(intent);
            finish();
        }, 200);
    }

    private void proceedToMainActivity(boolean showWelcomeBanner) {
        Intent intent = new Intent(this, MainActivity.class);
        intent.setFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_CLEAR_TASK);

        if (showWelcomeBanner) {
            intent.putExtra("SHOW_WELCOME_BANNER", true);
        }

        SharedPreferences.Editor editor = prefs.edit();
        editor.putBoolean("isNewUser", false);
        editor.apply();

        startActivity(intent);
        finish();
    }

    @Override
    protected void onPause() {
        super.onPause();
        // إلغاء البصمة عند مغادرة الشاشة
        if (biometricPrompt != null) {
            try {
                biometricPrompt.cancelAuthentication();
            } catch (Exception e) {
                Log.e(TAG, "Error canceling biometric authentication", e);
            }
        }
    }


    private void showLoading1(boolean isLoading) {
        if (isLoading) {
            binding.progressBar.setVisibility(View.VISIBLE);
            binding.loginButton.setEnabled(false);
            binding.googleSignInButton.setEnabled(false);
        } else {
            binding.progressBar.setVisibility(View.GONE);
            binding.loginButton.setEnabled(true);
            binding.googleSignInButton.setEnabled(true);
        }
    }

    // باقي الدوال المساعدة...
    private void checkAndRequestStoragePermission() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
            if (!Environment.isExternalStorageManager()) {
                try {
                    Intent intent = new Intent(Settings.ACTION_MANAGE_APP_ALL_FILES_ACCESS_PERMISSION);
                    intent.addCategory("android.intent.category.DEFAULT");
                    intent.setData(Uri.parse(String.format("package:%s", getApplicationContext().getPackageName())));
                    startActivityForResult(intent, STORAGE_PERMISSION_REQUEST_CODE);
                } catch (Exception e) {
                    Intent intent = new Intent();
                    intent.setAction(Settings.ACTION_MANAGE_ALL_FILES_ACCESS_PERMISSION);
                    startActivityForResult(intent, STORAGE_PERMISSION_REQUEST_CODE);
                }
            }
        } else {
            if (ContextCompat.checkSelfPermission(this, Manifest.permission.WRITE_EXTERNAL_STORAGE) != PackageManager.PERMISSION_GRANTED) {
                ActivityCompat.requestPermissions(this, new String[]{Manifest.permission.WRITE_EXTERNAL_STORAGE}, STORAGE_PERMISSION_REQUEST_CODE);
            }
        }
    }

    @Override
    public void onRequestPermissionsResult(int requestCode, @NonNull String[] permissions, @NonNull int[] grantResults) {
        super.onRequestPermissionsResult(requestCode, permissions, grantResults);

        if (requestCode == STORAGE_PERMISSION_CODE) {
            if (grantResults.length > 0 && grantResults[0] == PackageManager.PERMISSION_GRANTED) {
                initializeDatabase();
            } else {
                if (ActivityCompat.shouldShowRequestPermissionRationale(this, Manifest.permission.WRITE_EXTERNAL_STORAGE)) {
                    new AlertDialog.Builder(this)
                            .setTitle("الإذن مطلوب")
                            .setMessage("يجب منح إذن التخزين لحفظ البيانات")
                            .setPositiveButton("موافق", (dialog, which) -> requestStoragePermission())
                            .setNegativeButton("إلغاء", null)
                            .show();
                } else {
                    Toast.makeText(this, "تم رفض الإذن بشكل دائم. الرجاء تمكينه من إعدادات التطبيق", Toast.LENGTH_LONG).show();

                    Intent intent = new Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS);
                    Uri uri = Uri.fromParts("package", getPackageName(), null);
                    intent.setData(uri);
                    startActivity(intent);
                }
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

    private void requestStoragePermission() {
        if (ContextCompat.checkSelfPermission(this, Manifest.permission.WRITE_EXTERNAL_STORAGE) == PackageManager.PERMISSION_GRANTED) {
            initializeDatabase();
        } else {
            ActivityCompat.requestPermissions(this, new String[]{Manifest.permission.WRITE_EXTERNAL_STORAGE}, STORAGE_PERMISSION_CODE);
        }
    }

    private void performDeviceLicenseCheck(FirebaseUser user) {
        Log.d(TAG, "بدء فحص ترخيص الجهاز للمستخدم: " + user.getEmail());

        updateProgressDialog(getString(R.string.checking_device_license));

        FirebaseFirestore firestore = FirebaseFirestore.getInstance();
        DocumentReference userDocRef = firestore.collection("users").document(user.getUid());
        VersionManager versionManager = new VersionManager(this);

        if (isNewUser) {
            startLicenseCheck(user);
            return;
        }

        userDocRef.get().addOnCompleteListener(task -> {
            if (!task.isSuccessful()) {
                Log.e(TAG, "فشل الوصول لمستند المستخدم: " + task.getException());
                hideProgressDialog();
                SnackbarHelper.showSnackbar(binding.getRoot(), getString(R.string.error_access_user_doc), SnackbarHelper.SnackbarType.ERROR);
                return;
            }

            if (!task.getResult().exists()) {
                if ((!versionManager.getFirestoreUser_isAdded()) && !isNewUser) {
                    createNewUser(userDocRef, user);
                    new VersionManager(this).setFirst_upgrade(false);
                    return;
                } else {
                    startLicenseCheck(user);
                }
                return;
            }
            startLicenseCheck(user);
        });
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
                            startLicenseCheck(firebaseUser);
                            new VersionManager(LoginActivity.this).setFirestoreUser_isAdded(true);
                        } else {

                        }
                    });
                }
            });
        } catch (RuntimeException e) {
            Log.e(TAG, "createNewUserData Error: " + e);
        }
    }

    // 🛠️ تابع منفصل لبدء فحص الترخيص بعد التأكد من وجود المستخدم
    private void startLicenseCheck(FirebaseUser user) {
        licenseManager.checkLicense().thenAccept(result -> {
            runOnUiThread(() -> {
                Log.d(TAG, "نتيجة فحص الترخيص: " + result.getMessage());
                Log.d(TAG, "تم تجاوز الحد: " + result.isDeviceLimitExceeded());
                Log.d(TAG, "الجهاز مرخص: " + result.isCurrentDeviceAuthorized());

                if (result.isSuccess()) {
                    if (result.isCurrentDeviceAuthorized()) {
                        Log.d(TAG, "الجهاز مرخص، المتابعة إلى الشاشة الرئيسية");
                        if (isNewUser) {
                            if (referrerUid != null && !referrerUid.isEmpty()) {
                                referralManager.applyReferralRewardIfAvailable(user.getUid());
                                SharedPreferences prefs = getSharedPreferences("referral_prefs", MODE_PRIVATE);
                                prefs.edit().remove("referrer_uid").apply();
                                checkLocationPermission();
                                SnackbarHelper.showSnackbar(binding.getRoot(), getString(R.string.reward_message), SnackbarHelper.SnackbarType.SUCCESS);

                            }
                        } else {
                            navigateToSyncData();
                        }
                    } else if (result.isDeviceLimitExceeded()) {
                        Log.e(TAG, "DeviceLimitExceeded: " + result.isDeviceLimitExceeded());
                        //showLoading(false);
                        SnackbarHelper.showSnackbar(binding.getRoot(), getString(R.string.device_limit_exceeded), SnackbarHelper.SnackbarType.ERROR);
                        showDeviceManagementDialog(result.getUser());
                    } else {
                        Log.d(TAG, "هناك مساحة لإضافة الجهاز - جاري إضافة الجهاز");
                        addCurrentDeviceToUser(user.getUid(), result.getUser());
                    }
                } else {
                    //showLoading(false);
                    SnackbarHelper.showSnackbar(binding.getRoot(), getString(R.string.error_add_device, result.getMessage()), SnackbarHelper.SnackbarType.ERROR);
                }
            });
        });
    }

    private void addCurrentDeviceToUser(String userId, User user) {
        DocumentReference userRef = firestore.collection("users").document(userId);
        DeviceInfo currentDevice = licenseManager.getCurrentDeviceInfo();

        Map<String, Object> deviceData = new HashMap<>();
        deviceData.put("deviceId", currentDevice.getDeviceId());
        deviceData.put("deviceName", currentDevice.getDeviceName());
        deviceData.put("deviceModel", currentDevice.getDeviceModel());
        deviceData.put("androidVersion", currentDevice.getAndroidVersion());
        deviceData.put("registeredAt", DeviceInfo.getCurrentLocalDateTime());
        deviceData.put("lastActiveAt", DeviceInfo.getCurrentLocalDateTime());
        deviceData.put("active", true);

        // إضافة الجهاز إلى قائمة الأجهزة
        Map<String, Object> updates = new HashMap<>();
        updates.put("devices." + currentDevice.getDeviceId(), deviceData);

        userRef.update(updates).addOnCompleteListener(task -> {
            if (task.isSuccessful()) {
                Log.d(TAG, "تم إضافة الجهاز بنجاح");

                // عرض رسالة نجاح باستخدام الكلاس المساعد
                SnackbarHelper.showSnackbar(
                        binding.getRoot(),
                        "تم إضافة الجهاز بنجاح",
                        SnackbarHelper.SnackbarType.SUCCESS
                );

                if (isNewUser) {
                    checkLocationPermission();
                } else {
                    navigateToSyncData();
                }
            } else {
                //showLoading(false);
                Log.e(TAG, "فشل في إضافة الجهاز: " + task.getException().getMessage());

                // استخدام Snackbar من الكلاس المساعد لرسالة الخطأ
                SnackbarHelper.showSnackbar(binding.getRoot(), "فشل في إضافة الجهاز", SnackbarHelper.SnackbarType.ERROR,
                        "إعادة المحاولة", v -> addCurrentDeviceToUser(userId, user)
                );
            }
        });
    }

    private void showDeviceManagementDialog(User user) {
        List<DeviceInfo> devices = new ArrayList<>(user.getDevices().values());
        DeviceManagementDialog dialog = DeviceManagementDialog.newInstance(devices, licenseManager, true);

        dialog.setDialogListener(new DeviceManagementDialog.DialogListener() {
            @Override
            public void onDeviceRemoved() {
                // بعد إزالة جهاز، أعد محاولة إضافة الجهاز الحالي
                Log.d(TAG, "تم إزالة جهاز، جاري إضافة الجهاز الحالي");
                dialog.dismiss();
                addCurrentDeviceToUser(user.getOwnerUID(), user);
            }

            @Override
            public void onDismissed() {
                // إذا قرر المستخدم عدم إزالة أي جهاز، قم بتسجيل الخروج
                Log.d(TAG, "المستخدم قرر عدم إزالة أي جهاز، جاري تسجيل الخروج");
                //showLoading(false);
                //  Toast.makeText(LoginActivity.this, "تم إلغاء تسجيل الدخول.", Toast.LENGTH_SHORT).show();
                Snackbar.make(rootView, "تم إلغاء تسجيل الدخول.", Snackbar.LENGTH_SHORT).show();
                //  Snackbar.make(btnSave, "تم إلغاء عملية الحفظ", Snackbar.LENGTH_SHORT).show();
                performLogout();

            }
        });

        dialog.show(getSupportFragmentManager(), "DeviceManagementDialog");
    }

    private void performLogout() {
        // إيقاف المزامنة
        FirestoreSyncManager.getInstance().stopListening();

        // تسجيل الخروج من Firebase
        FirebaseAuth.getInstance().signOut();

        // مسح SharedPreferences
        SharedPreferences prefs = getSharedPreferences("prefs_uid", MODE_PRIVATE);
        prefs.edit().clear().apply();

        // مسح بيانات الترخيص المحلية
        SharedPreferences licensePrefs = getSharedPreferences("secure_license_prefs", MODE_PRIVATE);
        licensePrefs.edit().clear().apply();

        // مسح معرف الجهاز من التخزين المشفر
        SharedPreferences securePrefs = getSharedPreferences("secure_license_prefs", MODE_PRIVATE);
        securePrefs.edit().remove(LicenseManager.KEY_DEVICE_ID).apply();

        // مسح تفضيلات المزامنة
        sharedPreferences.setFirstSyncComplete(false);

        // مسح بيانات الترخيص المشفرة
        try {
            String masterKeyAlias = MasterKeys.getOrCreate(MasterKeys.AES256_GCM_SPEC);
            SharedPreferences encryptedPrefs = EncryptedSharedPreferences.create(
                    "secure_license_prefs",
                    masterKeyAlias,
                    this,
                    EncryptedSharedPreferences.PrefKeyEncryptionScheme.AES256_SIV,
                    EncryptedSharedPreferences.PrefValueEncryptionScheme.AES256_GCM
            );
            encryptedPrefs.edit().clear().apply();
        } catch (Exception e) {
            Log.e(TAG, "خطأ في مسح التخزين المشفر", e);
        }
        licenseManager.clearDeviceData();
        // حذف قاعدة البيانات المحلية تمامًا
        AppDatabase.databaseWriteExecutor.execute(() -> {
            AppDatabase db = AppDatabase.getDatabase(this);
            db.close();

            File databaseFile = getDatabasePath("daftree_database");
            if (databaseFile.exists()) {
                databaseFile.delete();
            }

            File databaseWal = getDatabasePath("daftree_database-wal");
            if (databaseWal.exists()) {
                databaseWal.delete();
            }

            File databaseShm = getDatabasePath("daftree_database-shm");
            if (databaseShm.exists()) {
                databaseShm.delete();
            }
            googleLogoutForcs();
        });

        // الانتقال لشاشة الدخول
        Intent intent = new Intent(this, LoginActivity.class);
        intent.setFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_CLEAR_TASK);
        startActivity(intent);
        finish();
    }


    private void initializeDatabase() {
        AppDatabase.getDatabase(this);
    }

    private void startLoginTimeout() {
        loginTimeoutHandler = new Handler(Looper.getMainLooper());
        loginTimeoutHandler.postDelayed(() -> {
            if (isLoadingShown()) {
                handleLoginTimeout();
            }
        }, LOGIN_TIMEOUT);
    }

    private boolean isLoadingShown() {
        return binding.progressBar.getVisibility() == View.VISIBLE;
    }

    private void handleLoginTimeout() {
        //showLoading(false);
        SnackbarHelper.showSnackbar(binding.getRoot(), "انتهت مهلة تسجيل الدخول. يرجى المحاولة مرة أخرى.", SnackbarHelper.SnackbarType.ERROR);

        // إذا كان المستخدم جديدًا، قم بحذف حسابه
//        if (isNewUser && firebaseAuth.getCurrentUser() != null) {
////            deleteNewUserAccount();
//            performLogout();
//        } else {
//            performLogout();
//        }
    }

    private void cancelLoginTimeout() {
        if (loginTimeoutHandler != null) {
            loginTimeoutHandler.removeCallbacksAndMessages(null);
        }
    }

    @Override
    protected void onDestroy() {
        super.onDestroy();
        cancelLoginTimeout();
        hideProgressDialog();

        // تنظيف جميع المراقبين وال handlers
        if (viewModelUserProfile.getUserProfile().hasObservers()) {
            viewModelUserProfile.getUserProfile().removeObservers(this);
        }

        if (loginTimeoutHandler != null) {
            loginTimeoutHandler.removeCallbacksAndMessages(null);
        }
    }

    private void loginGoogle() {
        if (isRegistrationInProgress) {
            return;
        }

        startLoginTimeout();
        showProgressDialog(getString(R.string.connecting_google));

        new Handler(Looper.getMainLooper()).postDelayed(() -> {
            googleAuthHelper.signIn(this, new GoogleAuthHelper.AuthCallback() {
                @Override
                public void onSignInProgress(String message) {
                    updateProgressDialog(message);
                }

                @Override
                public void onSignInSuccess(FirebaseUser user, AuthResult authResult) {
                    cancelLoginTimeout();
                    isRegistrationInProgress = false;
                    Log.d(TAG, "تم تسجيل الدخول بنجاح - Google");

                    // التحقق مما إذا كان الحساب محذوفًا
                    checkIfUserDeleted(user.getEmail(), new UserCheckCallback() {
                        @Override
                        public void onCheckComplete(boolean isDeleted) {
                            if (isDeleted) {
                                hideProgressDialog();
                                dialogeDelete();
                                performLogout();
                                return;
                            }

                            // إذا لم يكن محذوفًا، تابع العملية الطبيعية
                            isNewUser = authResult.getAdditionalUserInfo().isNewUser();
                            if (isNewUser) {
                                Log.d(TAG, "تم تسجيل الحساب الجديد بنجاح - Google");
                                SharedPreferences.Editor editor = prefs.edit();
                                editor.putBoolean("isNewUser", true);
                                editor.apply();

                                handleNewUserRegistration(user);
                            } else {
                                performDeviceLicenseCheck(user);
                            }
                        }
                    });
                }

                @Override
                public void onSignInFailure(String error) {
                    cancelLoginTimeout();
                    isRegistrationInProgress = false;
                    hideProgressDialog();
                    SnackbarHelper.showSnackbar(binding.getRoot(), error, SnackbarHelper.SnackbarType.ERROR);
                }

                @Override
                public void onSignOutSuccess() { /* لا يتم استخدامه هنا */ }
            });
        }, 300);
    }

    /**
     * تحويل المستخدم الضيف إلى مستخدم رسمي
     */
    private void convertGuestToOfficialUser(FirebaseUser user, String name, String email) {
        showProgressDialog(getString(R.string.converting_guest_account));

        FirebaseFirestore firestore = FirebaseFirestore.getInstance();
        String uid = user.getUid();
        guestUID = SecureLicenseManager.getInstance(this).guestUID();
        // إنشاء بيانات المستخدم الرسمي
        User officialUser = new User();
        officialUser.setOwnerUID(uid);
        officialUser.setEmail(email);
        officialUser.setName(name);
        officialUser.setGuestUID(guestUID);
        officialUser.setUserType("user");
        officialUser.setSuccessfulReferrals(0);
        officialUser.setIs_active(true);
        officialUser.setIs_premium(false);
        officialUser.setCreated_at(User.getCurrentLocalDateTime());
        officialUser.setLogin_count(1);
        officialUser.setDb_upgrade(1);
        officialUser.setMax_devices(LicenseManager.MAX_DEVICES);
        officialUser.setTransactions_count(0);
        officialUser.setMax_transactions(LicenseManager.FREE_TRANSACTION_LIMIT);
        officialUser.setAd_rewards(0);
        officialUser.setReferral_rewards(0);
        DeviceInfo currentDevice = licenseManager.getCurrentDeviceInfo();
        officialUser.getDevices().put(currentDevice.getDeviceId(), currentDevice);

        // حفظ المستخدم في Firestore
        firestore.collection("users").document(uid)
                .set(officialUser)
                .addOnCompleteListener(task -> {
                    if (task.isSuccessful()) {
                        // حذف بيانات الضيف من مجموعة guests
                        AppDatabase.databaseWriteExecutor.execute(() -> {
                            db.deletionLogDao().upgradeToOfficialUser();
                            db.accountDao().upgradeToOfficialUser(uid,"NEW");
                            db.accountTypeDao().upgradeToOfficialUser(uid,"NEW");
                            db.currencyDao().upgradeToOfficialUser(uid,"NEW");
                            db.transactionDao().upgradeToOfficialUser(uid,"NEW");
                        });
                        if (!guestUID.isEmpty()) {
                            firestore.collection("guests").document(guestUID).delete();
                        }

                        // تحديث حالة الضيف محلياً
                        SecureLicenseManager.getInstance(this).setGuest(false);
                        isGuest = false;

                        hideProgressDialog();
                        Toast.makeText(this, getString(R.string.conversion_success), Toast.LENGTH_SHORT).show();
                        repository.setUserUID(user.getUid());
                        repository.triggerSync();
                        // الانتقال إلى الشاشة الرئيسية
                        navigateToMainActivity(true);
                    } else {
                        hideProgressDialog();
                        SnackbarHelper.showSnackbar(binding.getRoot(),
                                getString(R.string.conversion_failed),
                                SnackbarHelper.SnackbarType.ERROR);
                    }
                });
    }

    private void validateAndLoginUser() {
        String email = binding.emailEditText.getText().toString().trim();
        String password = binding.etPassword.getText().toString().trim();

        if (TextUtils.isEmpty(email) || !Patterns.EMAIL_ADDRESS.matcher(email).matches()) {
            binding.emailLayout.setError(getString(R.string.error_invalid_email));
            return;
        } else {
            binding.emailLayout.setError(null);
        }
        if (TextUtils.isEmpty(password)) {
            binding.etPasswordlayout.setError(getString(R.string.error_password_required));
            return;
        } else {
            binding.etPasswordlayout.setError(null);
        }

        // التحقق أولاً مما إذا كان الحساب محذوفًا
        showProgressDialog(getString(R.string.check_regestiration_account));
        checkIfUserDeleted(email, new UserCheckCallback() {
            @Override
            public void onCheckComplete(boolean isDeleted) {
                if (isDeleted) {
                    hideProgressDialog();
                    dialogeDelete();
                    return;
                }

                // إذا لم يكن محذوفًا، تابع تسجيل الدخول
                Log.e(TAG, "validateAndLoginUser: Start sign in firestore");
                //showLoading(true);
                firebaseAuth.signInWithEmailAndPassword(email, password)
                        .addOnCompleteListener(LoginActivity.this, new OnCompleteListener<AuthResult>() {
                            @Override
                            public void onComplete(@NonNull Task<AuthResult> task) {
                                Log.d(TAG, "تم تسجيل الدخول بنجاح");
                                if (task.isSuccessful()) {
                                    FirebaseUser user = task.getResult().getUser();
                                    AuthResult authResult = task.getResult();
                                    Log.e(TAG, "validateAndLoginUser: success firestore user: " + user);
                                    if (user != null) {
                                        isNewUser = authResult.getAdditionalUserInfo().isNewUser();
                                        if (isNewUser) {
                                            SharedPreferences.Editor editor = prefs.edit();
                                            editor.putBoolean("isNewUser", true);
                                            editor.apply();
                                        }
                                        performDeviceLicenseCheck(user);
                                    }
                                } else {
                                    //showLoading(false);
                                    hideProgressDialog();
                                    SnackbarHelper.showSnackbar(binding.getRoot(), getString(R.string.error_auth_failed), SnackbarHelper.SnackbarType.ERROR);
                                }
                            }
                        });
            }
        });
    }

    public void handleAfterLanguageSelection() {
        binding.getRoot().setBackgroundColor(Color.WHITE);

        FirebaseUser currentUser = FirebaseAuth.getInstance().getCurrentUser();

        if (currentUser != null && !isGuest) {
            // التحقق بشكل غير متزامن مما إذا كان الحساب محذوفًا
            checkIfUserDeleted(currentUser.getEmail(), new UserCheckCallback() {
                @Override
                public void onCheckComplete(boolean isDeleted) {
                    if (isDeleted) {
                        dialogeDelete();
                        toggleFormVisibility("loginOptions");
                        isDelete = true;
                        return;
                    }

                    // إذا لم يكن محذوفًا، تابع العملية الطبيعية
                    continueAfterLanguageSelection(currentUser);
                }
            });
        } else {

            if (isGuest) {
                guestUserData();
            } else {
                continueAfterLanguageSelection(null);
            }
        }
    }

    private void guestUserData1() {
        if (isGuest && isFirstRun) {
            createNewUserGuest();
            checkLocationPermission();
            return;
        } else if (isRegisterGuestMode) {
            toggleFormVisibility("loginOptions");
        } else {

            String lockType = lockManager.getLockType();
            if (lockType != null && !lockType.isEmpty()) {
                isAppLocked = true;
                new Handler(Looper.getMainLooper()).postDelayed(() -> {
                    startActivity(new Intent(this, LockScreenActivity.class));
                    finish();
                }, 300);
            } else {
                Intent mainIntent = new Intent(this, MainActivity.class);
                if (referrerUid != null && referrerUid.isEmpty()) {
                    mainIntent.putExtra("REFERRER_UID", referrerUid);
                    mainIntent.putExtra("SHOW_ALREADY_REGISTERED", true);
                }
                startActivity(mainIntent);
                finish();
            }
        }
    }

    private void createNewUserGuest1() {
        try {
            FirebaseFirestore firestore = FirebaseFirestore.getInstance();
            LiveData<User> userLiveData = repository.getUserProfile();
            userLiveData.observeForever(new Observer<User>() {
                @Override
                public void onChanged(User localUser) {
                    userLiveData.removeObserver(this);
                    User newUser = new User();
                    newUser.setOwnerUID(guestUID);
                    newUser.setEmail("");
                    // Use local data if available, otherwise use Firebase data
                    newUser.setName(getString(R.string.ar_long_text_20));
                    newUser.setCompany(getString(R.string.ar_long_text_20));
                    newUser.setAddress(getString(R.string.ar_text_10_1));
                    newUser.setPhone(getString(R.string.string_967_734_249_712));
                    newUser.setUserType("user");
                    newUser.setIs_active(true);
                    newUser.setIs_premium(false);
                    newUser.setCreated_at(User.getCurrentLocalDateTime());
                    newUser.setLogin_count(1);
                    newUser.setMax_devices(LicenseManager.MAX_DEVICES);
                    newUser.setTransactions_count(0);
                    newUser.setMax_transactions(LicenseManager.FREE_TRANSACTION_LIMIT);
                    DeviceInfo currentDevice = licenseManager.getCurrentDeviceInfo();
                    newUser.getDevices().put(currentDevice.getDeviceId(), currentDevice);
                    // استخدام set() بدلاً من add() مع تحديد المعرف مسبقاً
                    try {
                        Tasks.await(firestore.collection("guests").document(guestUID.trim()).set(newUser));
                        new VersionManager(LoginActivity.this).setFirestoreUser_isAdded(true);
                    } catch (Exception e) {
                        Log.e(TAG, "فشل إضافة الزائر : " + guestUID, e);
                    }
                }
            });
        } catch (RuntimeException e) {
            Log.e(TAG, "createNewUserData Error: " + e);
        }
    }

    private void continueAfterLanguageSelection(FirebaseUser currentUser) {
        if (currentUser == null) {
            toggleFormVisibility("loginOptions");
            if (referrerUid != null) {
                referralManager.saveReferrerUid(referrerUid);
            }
            return;
        }

        if (isNewUser) {
            if (referrerUid != null) {
                referralManager.saveReferrerUid(referrerUid);
                referralManager.applyReferralRewardIfAvailable(currentUser.getUid());
                SharedPreferences prefs = getSharedPreferences("referral_prefs", MODE_PRIVATE);
                prefs.edit().remove("referrer_uid").apply();
            }
            checkLocationPermission();
            return;
        }

        String lockType = lockManager.getLockType();
        if (lockType != null && !lockType.isEmpty()) {
            isAppLocked = true;
            new Handler(Looper.getMainLooper()).postDelayed(() -> {
                startActivity(new Intent(this, LockScreenActivity.class));
                finish();
            }, 300);
        } else {
            Intent mainIntent = new Intent(this, MainActivity.class);
            if (referrerUid != null && referrerUid.isEmpty()) {
                mainIntent.putExtra("REFERRER_UID", referrerUid);
                mainIntent.putExtra("SHOW_ALREADY_REGISTERED", true);
            }
            startActivity(mainIntent);
            finish();
        }
    }

    private void deleteUserDataExceptTransactions(String ownerUID) {
        String[] collections = {"transactions", "accounts", "accountTypes", "currencies", "users"};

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
                        }
                    })
                    .addOnFailureListener(e -> {
                        Log.e("Firestore", "خطأ في الاستعلام من " + collectionName + ": " + e.getMessage());
                    });
        }
    }


    private boolean isUserDeleted(String email) {
        FirebaseUser firebaseUser = FirebaseAuth.getInstance().getCurrentUser();
        AtomicBoolean isDeleted = new AtomicBoolean(false);

        if (firebaseUser == null) {
            return isDeleted.get();
        } else {
            email = firebaseUser.getEmail();
        }
        if (email == null) {
            return isDeleted.get();
        }
        FirebaseFirestore firestore = FirebaseFirestore.getInstance();
        String finalEmail = email;
        firestore.collection("deletedAccounts")
                .whereEqualTo("email", email)
                .get()
                .addOnCompleteListener(task -> {
                    if (task.isSuccessful()) {
                        Log.e(TAG, "تم ايجاد الحساب: " + finalEmail);
                        QuerySnapshot userSnapshot = task.getResult();
                        if (!userSnapshot.isEmpty()) {
                            deleteUserDataExceptTransactions(firebaseUser.getUid());
                            performLogout();
                            isDeleted.set(true);
                        }
                    } else {
                        Log.e(TAG, "لم يتم ايجاد الحساب: " + finalEmail);
                    }
                });

        return isDeleted.get();
    }

    //--------------------------------------------register------------------------------
    private void validateAndRegisterUser() {
        String name = binding.nameRegEditText.getText().toString().trim();
        String email = binding.emailRegisterEditText.getText().toString().trim();
        String password = binding.passwordEditText.getText().toString().trim();
        String password2 = binding.passwordRenterEditText.getText().toString().trim();
        // (كود التحقق من المدخلات يبقى كما هو)
        if (TextUtils.isEmpty(name)) {
            binding.nameRegLayout.setError(getString(R.string.error_name_required));
            return;
        } else {
            binding.nameRegLayout.setError(null);
        }
        if (TextUtils.isEmpty(email) || !Patterns.EMAIL_ADDRESS.matcher(email).matches()) {
            binding.emailRegisterLayout.setError(getString(R.string.error_invalid_email));
            return;
        } else {
            binding.emailRegisterLayout.setError(null);
        }
        if (password.length() < 6) {
            binding.passwordLayout.setError(getString(R.string.error_password_short));
            return;
        } else {
            binding.passwordLayout.setError(null);
        }
        if (!password.equals(password2)) {
            binding.passwordLayout.setError(getString(R.string.error_password_mismatch));
            binding.passwordRenterLayout.setError(getString(R.string.error_password_mismatch));
            return;
        } else {
            binding.passwordLayout.setError(null);
            binding.passwordRenterLayout.setError(null);
        }

        // إظهار البروجروس وبدء عملية التسجيل
//        //showLoading(true);
        isRegistrationInProgress = true;
        showProgressDialog(getString(R.string.creating_system_account));

        createUserInAuth(name, email, password);
    }

    private void createUserInAuth(String name, String email, String password) {
        updateProgressDialog("جاري إنشاء الحساب في النظام...");
        String uid = FirebaseAuth.getInstance().getUid();
        firebaseAuth.createUserWithEmailAndPassword(email, password)
                .addOnCompleteListener(this, task -> {
                    if (task.isSuccessful()) {
                        FirebaseUser firebaseUser = firebaseAuth.getCurrentUser();
                        if (firebaseUser != null) {
                            // ✅ إرسال رسالة التحقق
                            updateProgressDialog(getString(R.string.sending_verification));
                            firebaseUser.sendEmailVerification()
                                    .addOnCompleteListener(verifyTask -> {
                                        if (verifyTask.isSuccessful()) {
                                            Log.d(TAG, "رسالة التحقق أُرسلت.");
                                        }
                                    });

                            SharedPreferences.Editor editor = prefs.edit();
                            editor.putBoolean("isNewUser", true);
                            editor.apply();
                            handleNewUserRegistration(firebaseUser);
                        }

                    } else {
//                        //showLoading(false);
                        isRegistrationInProgress = false;
                        hideProgressDialog();
                        String errorMessage = task.getException() != null ?
                                task.getException().getMessage() : getString(R.string.register_failed);
                        SnackbarHelper.showSnackbar(binding.getRoot(), errorMessage,
                                SnackbarHelper.SnackbarType.ERROR);
                    }
                });
    }

    private void showProgressDialog(String message) {
        runOnUiThread(() -> {
            try {
                if (progressDialog == null) {
                    progressDialog = new ProgressDialog(this);
                    progressDialog.setCancelable(false);
                    progressDialog.setCanceledOnTouchOutside(false);
                }
                progressDialog.setMessage(message);
                if (!progressDialog.isShowing()) {
                    progressDialog.show();
                }
            } catch (Exception e) {
                Log.e(TAG, "Error showing progress dialog", e);
            }
        });
    }

    private void updateProgressDialog(String message) {
        runOnUiThread(() -> {
            try {
                if (progressDialog != null && progressDialog.isShowing()) {
                    progressDialog.setMessage(message);
                }
            } catch (Exception e) {
                Log.e(TAG, "Error updating progress dialog", e);
            }
        });
    }

    private void hideProgressDialog() {
        runOnUiThread(() -> {
            try {
                if (progressDialog != null && progressDialog.isShowing()) {
                    progressDialog.dismiss();
                }
            } catch (Exception e) {
                Log.e(TAG, "Error hiding progress dialog", e);
            }
        });
    }

    private void saveUserToFirestore(FirebaseUser firebaseUser, String name) {
        String uid = FirebaseAuth.getInstance().getUid();
        FirebaseUser user = firebaseAuth.getCurrentUser();
        // ... (الكود الحالي لحفظ المستخدم)
        firestore.collection("users").document(uid).set(user)
                .addOnSuccessListener(aVoid -> {
                    // ✅ بعد النجاح، أظهر ديالوج يطلب من المستخدم التحقق
                    showVerificationDialog(String.valueOf(user.getDisplayName()));
                })
                .addOnFailureListener(e -> {
                    // ...
                });
    }

    private void showVerificationDialog(String name) {
        //showLoading(false);
        new MaterialAlertDialogBuilder(this)
                .setTitle(getString(R.string.verify_email))
                .setMessage(getString(R.string.verify_email_message))
                .setPositiveButton(getString(R.string.understand_action), (dialog, which) -> {
                    // بعد الضغط على موافق، انتقل للشاشة الرئيسية
                    //showLoading(true);
                    updateAuthProfileName(name);
                })
                .setCancelable(false)
                .show();
    }

    private void updateAuthProfileName(String name) {
        FirebaseUser firebaseUser = firebaseAuth.getCurrentUser();
        if (firebaseUser == null) {
            //showLoading(false);
            return;
        }

        UserProfileChangeRequest profileUpdates = new UserProfileChangeRequest.Builder()
                .setDisplayName(name)
                .build();

        firebaseUser.updateProfile(profileUpdates)
                .addOnCompleteListener(task -> {
                    if (task.isSuccessful()) {
                        // الخطوة 2: نجح تحديث الاسم
                        // الخطوة 3: الآن أظهر ديالوج إعداد العملة

                    } else {
                        //showLoading(false);
                        Toast.makeText(this, "فشل تحديث الاسم.", Toast.LENGTH_SHORT).show();
                    }
                    checkLocationPermission();
                });
    }

    /// --------------------------------------lockscreen--------------

    private void setupBiometricPrompt() {
        biometricPrompt = new BiometricPrompt(this, executor, new BiometricPrompt.AuthenticationCallback() {
            @Override
            public void onAuthenticationSucceeded(@NonNull BiometricPrompt.AuthenticationResult result) {
                super.onAuthenticationSucceeded(result);

                Log.d(TAG, "Biometric authentication succeeded");
                runOnUiThread(() -> {
                    navigateToMainActivity(false);
                });

            }

//            @Override
//            public void onAuthenticationError(int errorCode, @NonNull CharSequence errString) {
//                super.onAuthenticationError(errorCode, errString);
//                // إذا ألغى المستخدم العملية، أغلق التطبيق
//                if (errorCode == BiometricPrompt.ERROR_USER_CANCELED || errorCode == BiometricPrompt.ERROR_NEGATIVE_BUTTON) {
//                    finish();
//                }
//            }

            @Override
            public void onAuthenticationError(int errorCode, @NonNull CharSequence errString) {
                super.onAuthenticationError(errorCode, errString);
                Log.d(TAG, "Biometric authentication error: " + errorCode + " - " + errString);

                // إذا ألغى المستخدم العملية، أغلق التطبيق فقط عند الأخطاء الحرجة
                if (errorCode == BiometricPrompt.ERROR_USER_CANCELED ||
                        errorCode == BiometricPrompt.ERROR_NEGATIVE_BUTTON) {
                    runOnUiThread(() -> {
                        //  Toast.makeText(LoginActivity.this, "تم إلغاء المصادقة", Toast.LENGTH_SHORT).show();
                        finish();
                    });
                } else if (errorCode == BiometricPrompt.ERROR_LOCKOUT ||
                        errorCode == BiometricPrompt.ERROR_LOCKOUT_PERMANENT) {
                    // في حالة قفل البصمة، انتقل لقفل كلمة المرور
                    runOnUiThread(() -> {
                        // Toast.makeText(LoginActivity.this, "تم قفل البصمة، استخدم كلمة المرور", Toast.LENGTH_LONG).show();
                        lockType = "password";
                        setupPasswordScreen();
                    });
                }
            }

            @Override
            public void onAuthenticationFailed() {
                super.onAuthenticationFailed();
                Log.d(TAG, "Biometric authentication failed");
                runOnUiThread(() -> {
                    // Toast.makeText(LoginActivity.this, "فشلت المصادقة بالبصمة", Toast.LENGTH_SHORT).show();
                });
            }

        });

        promptInfo = new BiometricPrompt.PromptInfo.Builder()
                .setTitle(getString(R.string.lock_title))
                .setSubtitle(getString(R.string.use_biometric))
                .setNegativeButtonText(getString(R.string.close))
                .build();
    }

    private void setupPasswordScreen1() {
        binding.loginTextView.setOnClickListener(v -> toggleFormVisibility("emailEnter"));
        binding.oldPasswordLayout.setVisibility(View.VISIBLE); // إظهار واجهة كلمة المرور
        binding.btUnlockScrean.setOnClickListener(v -> verifyPassword());
        binding.tvChangePassword.setOnClickListener(v -> showChangePasswordDialog());
        binding.tvForgotPasswordScreen.setOnClickListener(v -> handleForgotPassword());
    }

    private void setupPasswordScreen() {
        binding.oldPasswordLayout.setVisibility(View.VISIBLE);
        binding.passwordEditText.setText(""); // تنظيف الحقل أولاً

        // إعداد مراقبة النص للتغيير التلقائي
        binding.passwordEditText.addTextChangedListener(new TextWatcher() {
            @Override
            public void beforeTextChanged(CharSequence s, int start, int count, int after) {
            }

            @Override
            public void onTextChanged(CharSequence s, int start, int before, int count) {
            }

            @Override
            public void afterTextChanged(Editable s) {
                String enteredPassword = s.toString().trim();
                if (!enteredPassword.isEmpty()) {
                    verifyPasswordAutomatically(enteredPassword);
                }
            }
        });

        // الاحتفاظ بزر الدخول كخيار بديل
        binding.btUnlockScrean.setOnClickListener(v -> {
            String enteredPassword = binding.passwordEditText.getText().toString().trim();
            verifyPasswordManually(enteredPassword);
        });

        binding.tvChangePassword.setOnClickListener(v -> showChangePasswordDialog());
        binding.tvForgotPasswordScreen.setOnClickListener(v -> handleForgotPassword());
    }

    private void verifyPasswordAutomatically(String enteredPassword) {
        viewModelUserProfile.getUserProfile().observe(this, new Observer<User>() {
            @Override
            public void onChanged(User user) {
                if (user != null) {
                    // إزالة المراقب بعد الاستخدام لمنع التكرار
                    viewModelUserProfile.getUserProfile().removeObserver(this);

                    if (enteredPassword.equals(user.getPassword())) {
                        // كلمة المرور صحيحة - الانتقال مباشرة
                        Log.d(TAG, "Password verified automatically");
                        navigateToMainActivity(false);
                    }
                }
            }
        });
    }

    private void verifyPasswordManually(String enteredPassword) {
        if (TextUtils.isEmpty(enteredPassword)) {
            binding.passwordLayout.setError(getString(R.string.lock_error_empty));
            return;
        }

        viewModelUserProfile.getUserProfile().observe(this, new Observer<User>() {
            @Override
            public void onChanged(User user) {
                if (user != null) {
                    viewModelUserProfile.getUserProfile().removeObserver(this);

                    if (enteredPassword.equals(user.getPassword())) {
                        navigateToMainActivity(false);
                    } else {
                        showPasswordError();
                    }
                }
            }
        });
    }

    private void showPasswordError() {
        new MaterialAlertDialogBuilder(this)
                .setTitle(getString(R.string.error_text))
                .setMessage(getString(R.string.lock_error_incorrect))
                .setPositiveButton(getString(R.string.ok), (dialog, which) -> {
                    binding.passwordEditText.setText("");
                    binding.passwordEditText.requestFocus();
                })
                .show();
    }

    private void verifyPassword() {
        String enteredPassword = binding.passwordEditText.getText().toString();
        if (TextUtils.isEmpty(enteredPassword)) {
            binding.passwordLayout.setError(getString(R.string.lock_error_empty));
            return;
        }

        viewModelUserProfile.getUserProfile().observe(this, user -> {
            if (user != null && enteredPassword.equals(user.getPassword())) {
                navigateToMainActivity(false);
            } else {
                new MaterialAlertDialogBuilder(this)
                        .setTitle(getString(R.string.error_text))
                        .setMessage(getString(R.string.lock_error_incorrect))
                        .setPositiveButton(getString(R.string.ok), null)
                        .show();
                binding.passwordEditText.setText("");
            }
        });
    }

    private void showChangePasswordDialog() {
        DialogChangePasswordBinding dialogBinding = DialogChangePasswordBinding.inflate(getLayoutInflater());
        AlertDialog dialog = new MaterialAlertDialogBuilder(this)
                .setTitle(getString(R.string.change_password_title))
                .setView(dialogBinding.getRoot())
                .setPositiveButton(getString(R.string.change_password_confirm), null)
                .setNegativeButton(getString(R.string.change_password_cancel), null)
                .create();

        dialog.setOnShowListener(dialogInterface -> {
            dialog.getButton(AlertDialog.BUTTON_POSITIVE).setOnClickListener(v -> {
                String oldPass = dialogBinding.oldPasswordEdit.getText().toString();
                String newPass = dialogBinding.newPasswordEdit.getText().toString();
                String confirmPass = dialogBinding.confirmPasswordEdit.getText().toString();

                // التحقق من صحة المدخلات
                if (TextUtils.isEmpty(oldPass) || TextUtils.isEmpty(newPass) || TextUtils.isEmpty(confirmPass)) {
                    Toast.makeText(this, getString(R.string.change_password_error_fields), Toast.LENGTH_SHORT).show();
                    return;
                }
                if (!newPass.equals(confirmPass)) {
                    dialogBinding.confirmPasswordLayout.setError(getString(R.string.change_password_error_mismatch));
                    return;
                }

                // التحقق من كلمة المرور القديمة وحفظ الجديدة
                viewModelUserProfile.getUserProfile().observe(this, user -> {
                    if (user != null && oldPass.equals(user.getPassword())) {
                        user.setPassword(newPass);
                        viewModelUserProfile.updateUserProfile(user);
                        Toast.makeText(this, getString(R.string.change_password_success), Toast.LENGTH_SHORT).show();
                        dialog.dismiss();
                    } else {
                        dialogBinding.oldPasswordLayout.setError(getString(R.string.change_password_error_old_incorrect));
                    }
                });
            });
        });
        dialog.show();
    }

    private void handleForgotPassword() {
        new MaterialAlertDialogBuilder(this)
                .setTitle(getString(R.string.forgot_password_lock_title))
                .setMessage(getString(R.string.forgot_password_lock_message))
                .setPositiveButton(getString(R.string.forgot_password_lock_yes), (d, w) -> {
                    googleDriveHelper.startSignInAndUpload();
                })
                .setNegativeButton(getString(R.string.forgot_password_lock_cancel), null)
                .show();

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

    // ✅ تحسين إعداد تسجيل الدخول بالفيسبوك
    private void setupFacebookLogin() {
        binding.facebookSignInButton.setOnClickListener(v -> {
            if (!isNetworkAvailable()) {
                SnackbarHelper.showSnackbar(binding.getRoot(),
                        getString(R.string.no_internet), SnackbarHelper.SnackbarType.ERROR);
                return;
            }
            loginWithFacebook();
        });
    }

    // ✅ تحسين دالة تسجيل الدخول بالفيسبوك
    private void loginWithFacebook() {
        if (isRegistrationInProgress) {
            Log.d(TAG, "تسجيل الدخول بالفيسبوك مرفوض - العملية جارية بالفعل");
            return;
        }

        isRegistrationInProgress = true;
        showProgressDialog(getString(R.string.connecting_facebook));
        Log.d(TAG, "بدء تسجيل الدخول بالفيسبوك");

        // ✅ استخدام الطريقة الصحيحة مع تمرير Activity
        googleAuthHelper.signInWithFacebook(this, new GoogleAuthHelper.AuthCallback() {
            @Override
            public void onSignInProgress(String message) {
                Log.d(TAG, "تقدم تسجيل الدخول بالفيسبوك: " + message);
                updateProgressDialog(message);
            }

            @Override
            public void onSignInSuccess(FirebaseUser user, AuthResult authResult) {
                isRegistrationInProgress = false;
                Log.d(TAG, "تم تسجيل الدخول بنجاح - Facebook - User: " + user.getEmail());

                // ✅ التحقق من الحساب المحذوف أولاً
                checkIfUserDeleted(user.getEmail(), new UserCheckCallback() {
                    @Override
                    public void onCheckComplete(boolean isDeleted) {
                        if (isDeleted) {
                            Log.e(TAG, "الحساب محذوف - Facebook: " + user.getEmail());
                            hideProgressDialog();
                            dialogeDelete();
                            performLogout();
                            return;
                        }

                        isNewUser = authResult.getAdditionalUserInfo().isNewUser();
                        prefs.edit().putBoolean("isNewUser", isNewUser).apply();
                        Log.d(TAG, "isNewUser - Facebook: " + isNewUser);

                        if (isNewUser) {
                            Log.d(TAG, "مستخدم جديد - Facebook");
                            handleNewUserRegistration(user);
                        } else {
                            Log.d(TAG, "مستخدم موجود - Facebook");
                            performDeviceLicenseCheck(user);
                        }
                    }
                });
            }

            @Override
            public void onSignInFailure(String error) {
                isRegistrationInProgress = false;
                hideProgressDialog();
                Log.e(TAG, "فشل تسجيل الدخول بالفيسبوك: " + error);
                SnackbarHelper.showSnackbar(binding.getRoot(),
                        "فشل تسجيل الدخول بالفيسبوك: " + error,
                        SnackbarHelper.SnackbarType.ERROR);
            }

            @Override
            public void onSignOutSuccess() {
                // غير مستخدم هنا
            }
        });
    }

    // ✅ معالجة onActivityResult للفيسبوك
    @Override
    protected void onActivityResult(int requestCode, int resultCode, @Nullable Intent data) {
        super.onActivityResult(requestCode, resultCode, data);

        Log.d(TAG, "onActivityResult - requestCode: " + requestCode + ", resultCode: " + resultCode);

        // معالجة نتيجة جوجل
        if (requestCode == GoogleAuthHelper.getSignInRequestCode()) {
            Log.d(TAG, "معالجة نتيجة جوجل");
            googleAuthHelper.handleSignInResult(data);
        }

        // ✅ معالجة نتيجة الفيسبوك
        if (googleAuthHelper.onFacebookActivityResult(requestCode, resultCode, data)) {
            Log.d(TAG, "تمت معالجة نتيجة الفيسبوك");
        }
    }

    // ✅ تحسين دالة التحقق من الحساب المحذوف
    private void checkIfUserDeleted(String email, UserCheckCallback callback) {
        if (email == null) {
            Log.d(TAG, "البريد الإلكتروني فارغ - تخطي التحقق");
            callback.onCheckComplete(false);
            return;
        }

        Log.d(TAG, "التحقق من الحساب المحذوف: " + email);
        FirebaseFirestore firestore = FirebaseFirestore.getInstance();

        firestore.collection("deletedAccounts")
                .whereEqualTo("email", email.toLowerCase())
                .get()
                .addOnCompleteListener(task -> {
                    if (task.isSuccessful()) {
                        QuerySnapshot userSnapshot = task.getResult();
                        if (!userSnapshot.isEmpty()) {
                            Log.e(TAG, "تم العثور على الحساب المحذوف: " + email);
                            callback.onCheckComplete(true);
                        } else {
                            Log.d(TAG, "الحساب غير محذوف: " + email);
                            callback.onCheckComplete(false);
                        }
                    } else {
                        Log.e(TAG, "خطأ في التحقق من الحساب المحذوف: " + email);
                        // في حالة الخطأ، نفترض أن الحساب غير محذوف للمتابعة
                        callback.onCheckComplete(false);
                    }
                })
                .addOnFailureListener(e -> {
                    Log.e(TAG, "فشل التحقق من الحساب المحذوف: " + e.getMessage());
                    callback.onCheckComplete(false);
                });
    }

    // ✅ تحسين إدارة حالة التقدم
    private void showRegistrationProgress() {
        Log.d(TAG, "بدء إعداد بيانات الحساب الجديد - Facebook");
        updateProgressDialog(getString(R.string.preparing_account));

//        new Handler(Looper.getMainLooper()).postDelayed(() -> {
//            Log.d(TAG, "جاري إعداد البيانات الأساسية - Facebook");
//            updateProgressDialog(getString(R.string.preparing_basic_data));
//            checkLocationPermission();
//        }, 1000);
    }

    /**
     * دالة مركزية للتعامل مع تسجيل المستخدم الجديد
     */
    private void handleNewUserRegistration(FirebaseUser user) {
        Log.d(TAG, "بدء إعداد بيانات الحساب الجديد");

        // تحديث حالة isNewUser في SharedPreferences
        SharedPreferences.Editor editor = prefs.edit();
        editor.putBoolean("isNewUser", true);
        editor.apply();

        // تطبيق مكافآت الإحالة إذا كانت متاحة
        if (referrerUid != null && !referrerUid.isEmpty()) {
            referralManager.applyReferralRewardIfAvailable(user.getUid());
            SharedPreferences referralPrefs = getSharedPreferences("referral_prefs", MODE_PRIVATE);
            referralPrefs.edit().remove("referrer_uid").apply();

            SnackbarHelper.showSnackbar(binding.getRoot(),
                    getString(R.string.reward_message),
                    SnackbarHelper.SnackbarType.SUCCESS);
        }

        // إذا كان في وضع تحويل الضيف
        if (isRegisterGuestMode && isGuest) {
            convertGuestToOfficialUser(user, user.getDisplayName(), user.getEmail());
        } else {
            // الانتقال المباشر لإعداد العملة بدون تأخير
            showProgressDialog(getString(R.string.preparing_account));
            checkLocationPermission();
        }
    }

}