package com.hpp.daftree.ui;

import static com.hpp.daftree.models.AppSession.isGuest;

import java.text.NumberFormat;

import android.app.DatePickerDialog;
import android.app.ProgressDialog;
import android.content.ActivityNotFoundException;
import android.content.Context;
import android.content.Intent;
import android.net.ConnectivityManager;
import android.net.NetworkInfo;
import android.net.Uri;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.text.Editable;
import android.text.TextUtils;
import android.text.TextWatcher;
import android.util.Log;
import android.view.View;
import android.view.inputmethod.EditorInfo;
import android.view.inputmethod.InputMethodManager;
import android.widget.ArrayAdapter;
import android.widget.AutoCompleteTextView;
import android.widget.Button;
import android.widget.TextView;
import android.widget.Toast;

import androidx.appcompat.app.AlertDialog;
import androidx.lifecycle.Observer;
import androidx.lifecycle.ViewModelProvider;
import androidx.recyclerview.widget.LinearLayoutManager;

import com.google.android.material.button.MaterialButton;
import com.google.android.material.dialog.MaterialAlertDialogBuilder;
import com.google.firebase.auth.FirebaseAuth;
import com.hpp.daftree.AccountTypeViewModel;
import com.hpp.daftree.models.AppSession;
import com.hpp.daftree.models.DaftreeRepository;
import com.hpp.daftree.MyApplication;
import com.hpp.daftree.R;
import com.hpp.daftree.syncmanagers.SyncPreferences;
import com.hpp.daftree.adapters.TransactionHistoryAdapter;
import com.hpp.daftree.TransactionItem;
import com.hpp.daftree.database.AppDatabase;
import com.hpp.daftree.databinding.ActivityAddTransactionBinding;
import com.hpp.daftree.databinding.DialogAddAccountBinding;

import java.text.SimpleDateFormat;
import java.util.ArrayList;
import java.util.Calendar;
import java.util.Date;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

import com.hpp.daftree.databinding.DialogEditAccountBinding;

import java.util.Objects;

import com.hpp.daftree.databinding.DialogShareOptionsBinding;
import com.hpp.daftree.dialogs.CalculatorDialog;
import com.hpp.daftree.dialogs.PurchaseCodeDialog;
import com.hpp.daftree.database.Account;
import com.hpp.daftree.database.AccountType;
import com.hpp.daftree.database.Currency;
import com.hpp.daftree.database.Transaction;
import com.hpp.daftree.database.User;
import com.hpp.daftree.utils.GoogleAuthHelper;
import com.hpp.daftree.utils.LicenseManager;
import com.hpp.daftree.utils.ReferralManager;
import com.hpp.daftree.utils.SecureLicenseManager;

import java.util.stream.Collectors;

public class AddTransactionActivity extends BaseActivity implements CalculatorDialog.OnCalculationCompleteListener {

    private ActivityAddTransactionBinding binding;
    private AddTransactionViewModel viewModel;
    private final Map<String, Integer> accountNameToIdMap = new HashMap<>();
    private final List<String> accountNamesList = new ArrayList<>();
    private TransactionHistoryAdapter historyAdapter;
    private SyncPreferences syncPreferences;
    private final Calendar selectedDate = Calendar.getInstance();
    private Transaction lastSavedTransaction;
    private DaftreeRepository repository;
    private CurrencyViewModel currencyViewModel; // ViewModel جديد للعملات
    private final List<Currency> availableCurrencies = new ArrayList<>(); // قائمة لتخزين العملات
    private AccountTypeViewModel accountTypeViewModel;
    private List<AccountType> availableAccountTypes = new ArrayList<>();
    private String isOld = "false";
    private User currentUser;
    private LicenseManager licenseManager;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        binding = ActivityAddTransactionBinding.inflate(getLayoutInflater());
        setContentView(binding.getRoot());
        MyApplication.applyGlobalTextWatcher(binding.getRoot());
        isNewAccAdded = false;
        viewModel = new ViewModelProvider(this).get(AddTransactionViewModel.class);
        viewModel.getAllAccounts().observe(this, this::updateAccountSuggestions);
        // ✅ سجل حجم القوائم للتحقق
        Log.d("AppStart", "Initial accountNamesList size: " + accountNamesList.size());
        Log.d("AppStart", "Initial accountNameToIdMap size: " + accountNameToIdMap.size());
        currencyViewModel = new ViewModelProvider(this).get(CurrencyViewModel.class); // تهيئة
        accountTypeViewModel = new ViewModelProvider(this).get(AccountTypeViewModel.class);
        syncPreferences = new SyncPreferences(this);
        repository = new DaftreeRepository(getApplication());
        licenseManager = new LicenseManager(this);
        viewModel.getUserProfile().observe(this, user -> {
            if (user != null) {
                this.currentUser = user;
            }
        });
        setupInitialState();
        setupObservers();
        setupCurrencySpinner();
        setupRecyclerView();
        setupEventListeners();
        setupAmountFormatting();


        if (getIntent().hasExtra("ACCOUNT_ID")) {
            int passedAccountId = getIntent().getIntExtra("ACCOUNT_ID", -1);
            String passedAccountName = getIntent().getStringExtra("ACCOUNT_NAME");
            String passedCurrency = getIntent().getStringExtra("CURRENCY");
            isOld = getIntent().getStringExtra("isOld");
            if (passedAccountId != -1) {
                // تعبئة الحقول وتعطيلها
                binding.accountNameAutoComplete.setText(passedAccountName);
                binding.accountNameAutoComplete.setEnabled(false);
                viewModel.setSelectedAccount(passedAccountId);
                viewModel.setSelectedCurrency(passedCurrency);
                Log.e("amountEditText.requestFocus()", "amountEditText  0");
                binding.amountEditText.requestFocus();
                repository.debugAccounts();
                // تحديث العمليات فوراً عند فتح الشاشة بحساب محدد
                new Handler().postDelayed(() -> {
                    viewModel.updateTransactionSource();
                }, 300);
            }
        } else {
            String passedCurrency = getIntent().getStringExtra("CURRENCY");
            viewModel.setSelectedCurrency(passedCurrency);
        }

    }

    private void setupCurrencySpinner() {
        currencyViewModel.getAllCurrencies().observe(this, currencies -> {
            if (currencies != null && !currencies.isEmpty()) {
                availableCurrencies.clear();
                availableCurrencies.addAll(currencies); // <-- تخزين القائمة الكاملة هنا

                List<String> currencyNames = availableCurrencies.stream()
                        .map(c -> c.name)
                        .collect(Collectors.toList());

                ArrayAdapter<String> adapter = new ArrayAdapter<>(this,
                        android.R.layout.simple_dropdown_item_1line, currencyNames);
                binding.currencySpinnerAutocomplete.setAdapter(adapter);

                int itemHeight = (int) (48 * getResources().getDisplayMetrics().density);
                binding.currencySpinnerAutocomplete.setDropDownHeight(itemHeight * 4);

                // **تمت الإضافة: مستمع لتحديث الـ ViewModel عند تغيير العملة**
                binding.currencySpinnerAutocomplete.setOnItemClickListener((parent, view, position, id) -> {
                    String selectedCurrency = (String) parent.getItemAtPosition(position);
                    viewModel.setSelectedCurrency(selectedCurrency);
                    viewModel.updateTransactionSource(); // تحديث العمليات فوراً
                });

                // مستمع للتغييرات النصية
                binding.currencySpinnerAutocomplete.addTextChangedListener(new TextWatcher() {
                    @Override
                    public void beforeTextChanged(CharSequence s, int start, int count, int after) {
                    }

                    @Override
                    public void onTextChanged(CharSequence s, int start, int before, int count) {
                    }

                    @Override
                    public void afterTextChanged(Editable s) {
                        if (!s.toString().isEmpty()) {
                            viewModel.setSelectedCurrency(s.toString());
                            viewModel.updateTransactionSource();
                        }
                    }
                });

                String passedCurrency = getIntent().getStringExtra("CURRENCY");
                if (passedCurrency != null && currencyNames.contains(passedCurrency)) {
                    binding.currencySpinnerAutocomplete.setText(passedCurrency, false);
                    // **مهم: إخبار الـ ViewModel بالعملة الأولية**
                    viewModel.setSelectedCurrency(passedCurrency);
                } else if (!currencyNames.isEmpty()) {
                    binding.currencySpinnerAutocomplete.setText(currencyNames.get(0), false);
                    viewModel.setSelectedCurrency(currencyNames.get(0));
                }

                // تهيئة خريطة العملات في ViewModel
                viewModel.initCurrencyMap(availableCurrencies);
            }
        });
    }

    private void setupAmountFormatting() {
        binding.amountEditText.addTextChangedListener(new TextWatcher() {
            private String current = "";

            @Override
            public void beforeTextChanged(CharSequence s, int start, int count, int after) {
            }

            @Override
            public void onTextChanged(CharSequence s, int start, int before, int count) {
                if (!s.toString().equals(current)) {
                    // إزالة المستمع مؤقتاً لتجنب الدخول في حلقة لا نهائية
                    binding.amountEditText.removeTextChangedListener(this);

                    String cleanString = s.toString().replaceAll("[,]", "");

                    if (!cleanString.isEmpty()) {
                        try {
                            // استخدام DecimalFormat لضمان إضافة الفواصل
                            double parsed = Double.parseDouble(cleanString);
                            NumberFormat numberFormat = NumberFormat.getNumberInstance(Locale.US);
                            // DecimalFormat formatter = new DecimalFormat("#,###");
                            String formatted = numberFormat.format(parsed);


                            current = formatted;
                            binding.amountEditText.setText(formatted);
                            binding.amountEditText.setSelection(formatted.length());
                        } catch (NumberFormatException e) {
                            // في حالة حدوث خطأ، لا تفعل شيئاً
                        }
                    } else {
                        current = "";
                    }

                    // إعادة إضافة المستمع
                    binding.amountEditText.addTextChangedListener(this);
                }
            }

            @Override
            public void afterTextChanged(Editable s) {

            }
        });
    }

    private void showDatePicker() {
        DatePickerDialog.OnDateSetListener dateSetListener = (view, year, month, dayOfMonth) -> {
            selectedDate.set(Calendar.YEAR, year);
            selectedDate.set(Calendar.MONTH, month);
            selectedDate.set(Calendar.DAY_OF_MONTH, dayOfMonth);
            updateDateInView();
            binding.detailsEditText.requestFocus();
        };
        new DatePickerDialog(this, dateSetListener,
                selectedDate.get(Calendar.YEAR), selectedDate.get(Calendar.MONTH), selectedDate.get(Calendar.DAY_OF_MONTH)).show();
    }

    private void updateDateInView() {
        SimpleDateFormat sdf = new SimpleDateFormat("dd-MM-yyyy", Locale.getDefault());
        binding.dateEditText.setText(sdf.format(selectedDate.getTime()));
    }

    // 1. الإعدادات الأولية
    private void setupInitialState() {
        binding.accountNameAutoComplete.requestFocus();
        InputMethodManager imm = (InputMethodManager) getSystemService(Context.INPUT_METHOD_SERVICE);
        imm.showSoftInput(binding.accountNameAutoComplete, InputMethodManager.SHOW_IMPLICIT);
        updateDateInView();
    }

    private void setupRecyclerView() {
        // إصلاح 2: تهيئة المتغير الصحيح
        historyAdapter = new TransactionHistoryAdapter(this, null);
        binding.transactionsHistoryRecyclerView.setLayoutManager(new LinearLayoutManager(this));
        binding.transactionsHistoryRecyclerView.setAdapter(historyAdapter);
    }

    private void setupObservers() {
        viewModel.getAllAccounts().observe(this, this::updateAccountSuggestions);
        // مراقب للحساب المحدد
        viewModel.getSelectedAccount().observe(this, accountId -> {
            if (accountId != null && accountId != -1) {
                viewModel.updateTransactionSource();
            }
        });
        // ✅ سجل حجم القوائم للتحقق
        Log.d("AppStart2", "Initial accountNamesList size: " + accountNamesList.size());
        Log.d("AppStart2", "Initial accountNameToIdMap size: " + accountNameToIdMap.size());
        // جديد: مراقبة قائمة الاقتراحات وتحديث الـ Adapter الخاص بها
        viewModel.getDetailSuggestions().observe(this, suggestions -> {
            ArrayAdapter<String> adapter = new ArrayAdapter<>(this,
                    android.R.layout.simple_dropdown_item_1line, suggestions);
            binding.detailsEditText.setAdapter(adapter);
            int itemHeight = (int) (48 * getResources().getDisplayMetrics().density);
            binding.detailsEditText.setDropDownHeight(itemHeight * 4);

            // قد تحتاج لعرض القائمة يدويًا في بعض الحالات
            if (!suggestions.isEmpty()) {
                binding.detailsEditText.showDropDown();
            }
        });

        viewModel.getSelectedTransactionItems().observe(this, transactionItems -> {
            Log.d("TransactionDebug", "onChanged: transactionItems size=" + (transactionItems != null ? transactionItems.size() : 0));
            if (historyAdapter != null) {
                historyAdapter.submitList(transactionItems, () -> {
                    // هذا الكود سيتم تنفيذه فقط بعد أن يتم تحديث القائمة بالكامل
                    if (transactionItems != null && !transactionItems.isEmpty()) {
                        // استخدام smoothScroll للحركة السلسة
                        binding.transactionsHistoryRecyclerView.smoothScrollToPosition(0);
                    }
                });
            }
        });
    }

    private void updateAccountSuggestions_1(List<Account> accounts) {
        accountNamesList.clear();
        accountNameToIdMap.clear();
        for (Account account : accounts) {
            accountNamesList.add(account.getAccountName());
            accountNameToIdMap.put(account.getAccountName(), account.getId());
        }
        ArrayAdapter<String> adapter = new ArrayAdapter<>(this, android.R.layout.simple_dropdown_item_1line, accountNamesList);
        binding.accountNameAutoComplete.setAdapter(adapter);
        int itemHeight = (int) (48 * getResources().getDisplayMetrics().density);
        binding.accountNameAutoComplete.setDropDownHeight(itemHeight * 4);

    }
    private void updateAccountSuggestions(List<Account> accounts) {
        accountNamesList.clear();
        accountNameToIdMap.clear();

        String currentUID;
        if (isGuest()) {
            currentUID = SecureLicenseManager.getInstance(this).guestUID();
        } else {
            currentUID = FirebaseAuth.getInstance().getCurrentUser().getUid();
        }

        Log.d("AccountList", "Updating account list for UID: " + currentUID);
        Log.d("AccountList", "Total accounts from DB: " + accounts.size());

        for (Account account : accounts) {
            if (account.getOwnerUID().equals(currentUID)) {
                accountNamesList.add(account.getAccountName());
                accountNameToIdMap.put(account.getAccountName(), account.getId());
                Log.d("AccountList", "Added account: " + account.getAccountName() + " ID: " + account.getId());
            }
        }

        Log.d("AccountList", "Final accountNamesList size: " + accountNamesList.size());
        Log.d("AccountList", "Final accountNameToIdMap size: " + accountNameToIdMap.size());

        ArrayAdapter<String> adapter = new ArrayAdapter<>(this,
                android.R.layout.simple_dropdown_item_1line, accountNamesList);
        binding.accountNameAutoComplete.setAdapter(adapter);

        int itemHeight = (int) (48 * getResources().getDisplayMetrics().density);
        binding.accountNameAutoComplete.setDropDownHeight(itemHeight * 4);
    }

    private void showKeyboard(View view) {
        if (view.requestFocus()) {
            InputMethodManager imm = (InputMethodManager) getSystemService(Context.INPUT_METHOD_SERVICE);
            imm.showSoftInput(view, InputMethodManager.SHOW_IMPLICIT);
        }
    }

    // 3. إعداد مستمعي الأحداث
    private void setupEventListeners() {
        binding.toolbar.setNavigationOnClickListener(v -> finish());
        binding.accountNameAutoComplete.setOnClickListener(v -> showKeyboard(binding.accountNameAutoComplete));
        binding.dateEditText.setOnClickListener(v -> showDatePicker());

        // عند اختيار حساب من القائمة
        binding.accountNameAutoComplete.setOnItemClickListener((parent, view, position, id) -> {
            String selectedName = (String) parent.getItemAtPosition(position);
            Integer accountId = accountNameToIdMap.get(selectedName);
            if (accountId != null) {
                viewModel.setSelectedAccount(accountId);
                Log.e("amountEditText.requestFocus()", "amountEditText  1");
                // الانتقال لتكست المبلغ
                String currentCurrency = binding.currencySpinnerAutocomplete.getText().toString();
                viewModel.setSelectedCurrency(currentCurrency);
                binding.amountEditText.requestFocus();
                showKeyboard(binding.amountEditText);

                // تحديث العمليات فوراً
                viewModel.updateTransactionSource();
            }
        });

        binding.amountEditText.setOnEditorActionListener((v, actionId, event) -> {
            if (actionId == EditorInfo.IME_ACTION_NEXT) {
                binding.detailsEditText.requestFocus();
                return true;
            }
            return false;
        });

        // إخفاء لوحة المفاتيح بعد التفاصيل
        binding.detailsEditText.setOnEditorActionListener((v, actionId, event) -> {
            if (actionId == EditorInfo.IME_ACTION_DONE) {
                hideKeyboard();
                return true;
            }
            return false;
        });

//        // التعامل مع اسم جديد
//        binding.accountNameAutoComplete.setOnEditorActionListener((v, actionId, event) -> {
//            if ((actionId == EditorInfo.IME_ACTION_NEXT) || (actionId == EditorInfo.IME_ACTION_DONE)) {
//                if (isValidate()) {
//                    Log.e("amountEditText.requestFocus()", "amountEditText 2");
//                    String currentCurrency = binding.currencySpinnerAutocomplete.getText().toString();
//                    viewModel.setSelectedCurrency(currentCurrency);
//                    binding.amountEditText.requestFocus();
//                    showKeyboard(binding.amountEditText);
//                } else {
//                    String name = binding.accountNameAutoComplete.getText().toString().trim();
//                    showAddNewAccountDialog(name, true);
//                }
//                return true; // لمنع أي سلوك افتراضي آخر
//            }
//            return false;
//        });
        binding.accountNameAutoComplete.setOnEditorActionListener((v, actionId, event) -> {
            if ((actionId == EditorInfo.IME_ACTION_NEXT) || (actionId == EditorInfo.IME_ACTION_DONE)) {
                if (isValidate()) {
                    // الحساب موجود، انتقل للمبلغ
                    Log.e("amountEditText.requestFocus()", "amountEditText 2");
                    String currentCurrency = binding.currencySpinnerAutocomplete.getText().toString();
                    viewModel.setSelectedCurrency(currentCurrency);
                    binding.amountEditText.requestFocus();
                    showKeyboard(binding.amountEditText);
                } else {
                    // الحساب جديد، اعرض ديالوج الإضافة
                    String name = binding.accountNameAutoComplete.getText().toString().trim();
                    showAddNewAccountDialog(name, true);
                }
                return true;
            }
            return false;
        });

        // ======== التعديل الرئيسي هنا ========
        // التعامل مع اسم جديد عند فقدان التركيز
        binding.accountNameAutoComplete.setOnFocusChangeListener((v, hasFocus) -> {
            if (!isValidate()) return;
            if (Objects.equals(isOld, "true")) {
                return;
            }
            if (!hasFocus) {
                // فقط استدعِ الدالة، لا حاجة للانتقال هنا لأن المستخدم قد ينقر في أي مكان آخر
                if (!isNewAccAdded && !isValidate()) {
                    String name = binding.accountNameAutoComplete.getText().toString().trim();
                    showAddNewAccountDialog(name, true);
                } else {
                    //  binding.amountEditText.requestFocus();
                    showKeyboard(binding.amountEditText);
                }
            } else {
                binding.accountNameAutoComplete.selectAll();
            }
        });

        // أزرار الحفظ
        binding.debitButton.setOnClickListener(v -> validateAndSaveTransaction(1));
        binding.creditButton.setOnClickListener(v -> validateAndSaveTransaction(-1));

        // زر الآلة الحاسبة
        binding.amountLayout.setEndIconOnClickListener(v -> {
            String currentValue = binding.amountEditText.getText().toString().replaceAll("[,]", "");
            CalculatorDialog calculatorDialog = CalculatorDialog.newInstance(currentValue);
            calculatorDialog.show(getSupportFragmentManager(), "CalculatorDialog");
        });

        binding.detailsEditText.addTextChangedListener(new TextWatcher() {
            @Override
            public void beforeTextChanged(CharSequence s, int start, int count, int after) {
            }

            @Override
            public void onTextChanged(CharSequence s, int start, int before, int count) {
            }

            @Override
            public void afterTextChanged(Editable s) {
                String text = s.toString();
                // نفحص إذا كان المستخدم لا يزال يكتب في الكلمة الأولى
                if (!text.contains(" ")) {
                    viewModel.setDetailsQuery(text);
                } else {
                    // إذا بدأ في كتابة الكلمة الثانية، نوقف الاقتراحات
                    viewModel.setDetailsQuery(null);
                }
            }
        });

        binding.accountNameAutoComplete.addTextChangedListener(new TextWatcher() {
            @Override
            public void beforeTextChanged(CharSequence s, int start, int count, int after) {}

            @Override
            public void onTextChanged(CharSequence s, int start, int before, int count) {}

            @Override
            public void afterTextChanged(Editable s) {
                // منع التصحيح التلقائي
                if (s.length() > 0) {
                    binding.accountNameAutoComplete.setSelection(s.length());
                }
            }
        });

        // إضافة تأخير قبل فتح لوحة المفاتيح
        binding.accountNameAutoComplete.setOnFocusChangeListener((v, hasFocus) -> {
            if (hasFocus) {
                new Handler().postDelayed(() -> {
                    if (binding.accountNameAutoComplete.hasFocus()) {
                        showKeyboard(binding.accountNameAutoComplete);
                    }
                }, 100);
            }
        });
    }

    boolean isNewAccAdded = true;
    private boolean isValidate() {
        String name = binding.accountNameAutoComplete.getText().toString().trim();
        if (name.isEmpty()) {
            Toast.makeText(this, R.string.error_account_name_empty, Toast.LENGTH_SHORT).show();
            binding.accountNameAutoComplete.requestFocus();
            return false;
        }

        // التحقق من وجود الحساب في القائمة
        if (accountNamesList.contains(name)) {
            Integer accountId = accountNameToIdMap.get(name);
            if (accountId != null) {
                viewModel.setSelectedAccount(accountId);
                return true;
            }
        }

        // للحسابات الجديدة، نرجع false ليتم عرض الديالوج
        return false;
    }
    private boolean isValidate1() {

        String name = binding.accountNameAutoComplete.getText().toString().trim();
        if (name.isEmpty()) {
            Toast.makeText(this, R.string.error_account_name_empty, Toast.LENGTH_SHORT).show();
            binding.accountNameAutoComplete.requestFocus();
            return false;
        }
//        if (name.split("\\s+").length < 2) {
//            binding.accountNameAutoComplete.setError(getString(R.string.error_account_name_length));
//            binding.accountNameAutoComplete.requestFocus();
//            return false;
//        }
        if (accountNamesList.contains(name)) {
            Integer accountId = accountNameToIdMap.get(name);
            viewModel.setSelectedAccount(accountId);
            return true;
        } else {
            return false;
        }

    }

    private void showAddNewAccountDialog(String name, Boolean isSave) {
        // 1. تحميل واجهة الديالوج وتعبئة Spinner (لا تغيير هنا)
        DialogAddAccountBinding dialogBinding = DialogAddAccountBinding.inflate(getLayoutInflater());
        dialogBinding.dialogAccountNameEditText.setText(name);
        MyApplication.applyGlobalTextWatcher(dialogBinding.getRoot());

        AutoCompleteTextView accountTypeSpinner = dialogBinding.spinnerAccountType;
        accountTypeViewModel.getAllAccountTypes().observe(this, types -> {
            if (types != null && !types.isEmpty()) {
                this.availableAccountTypes = types;
                List<String> typeNames = types.stream().map(t -> t.name).collect(Collectors.toList());
                ArrayAdapter<String> adapter = new ArrayAdapter<>(this,
                        android.R.layout.simple_dropdown_item_1line, typeNames);
                accountTypeSpinner.setAdapter(adapter);
                if (!typeNames.isEmpty()) {
                    accountTypeSpinner.setText(typeNames.get(0), false);
                }
            }
        });

        // --- بداية الحل الجديد والمبسط ---

        // 2. بناء الديالوج بدون مستمع لزر الحفظ مبدئيًا
        AlertDialog.Builder builder = new AlertDialog.Builder(this)
                .setTitle(R.string.add_new_account_title)
                .setView(dialogBinding.getRoot())
                .setPositiveButton(R.string.add_account, null) // <-- مهم جدًا: نضع null هنا
                .setNegativeButton(R.string.cancel, (dialog, which) -> {
                    binding.accountNameAutoComplete.selectAll();
                    binding.accountNameAutoComplete.requestFocus();
                });

        // 3. إنشاء وإظهار الديالوج
        AlertDialog dialog = builder.create();
        dialog.show();

        // 4. التحكم الكامل بزر الحفظ بعد إظهار الديالوج
        Button positiveButton = dialog.getButton(AlertDialog.BUTTON_POSITIVE);
        positiveButton.setOnClickListener(v -> {
            // كل منطق التحقق والحفظ موجود هنا الآن
            String finalName = dialogBinding.dialogAccountNameEditText.getText().toString().trim();
            String phone = dialogBinding.dialogPhoneNumberEditText.getText().toString().trim();
            String type = accountTypeSpinner.getText().toString();

            // -- التحقق من صحة المدخلات --
//            if (TextUtils.isEmpty(finalName) || finalName.split("\\s+").length < 2) {
//                Toast.makeText(this, R.string.error_account_name_length, Toast.LENGTH_SHORT).show();
//                return; // <-- لن يتم إغلاق الديالوج هنا
//            }
            if (TextUtils.isEmpty(type)) {
                dialogBinding.accountTypeSpinnerLayout.setError(getString(R.string.required));
                return; // <-- لن يتم إغلاق الديالوج هنا
            }
            if (accountNamesList.contains(finalName)) {
                Toast.makeText(this, R.string.error_account_exists, Toast.LENGTH_SHORT).show();
                return; // <-- لن يتم إغلاق الديالوج هنا
            }
            isNewAccAdded = true;
            // -- كل شيء سليم، قم بإنشاء وحفظ الحساب الجديد --
            Account newAccount = new Account();
            String uid;
            if (isGuest()) {
                uid = SecureLicenseManager.getInstance(this).guestUID();
            } else {
                uid = FirebaseAuth.getInstance().getCurrentUser().getUid();
            }

            String selectedAcTypeFirestoreId = findFirestoreIdByAccountTypeName(type);
            newAccount.setOwnerUID(uid);
            newAccount.setAccountName(finalName);
            newAccount.setPhoneNumber(phone);
            newAccount.setAccountType(type);
            assert selectedAcTypeFirestoreId != null;
            newAccount.setAcTypeFirestoreId(selectedAcTypeFirestoreId);
            viewModel.createAccount(newAccount); // استدعاء دالة الحفظ البسيطة
            binding.accountNameAutoComplete.setText(finalName);
            accountNameToIdMap.put(newAccount.getAccountName(), newAccount.getId());
            int accountId = newAccount.getId();
            Log.d("New acc ", " new Acc " + uid + " accountId: " + accountId);
            // تحديث قائمة الحسابات فوراً
            viewModel.setSelectedAccount(accountId);
//            viewModel.setSelectedAccount(accountNameToIdMap.get(finalName));
            viewModel.updateTransactionSource();
            binding.amountEditText.requestFocus();
            dialog.dismiss();
            showKeyboard(v);
        });
//            viewModel.createAccount(newAccount);
//// مراقبة معرف الحساب الجديد
//            viewModel.getNewAccountId().observe(this, newAccountId -> {
//                if (newAccountId != null && newAccountId > 0) {
//                    binding.accountNameAutoComplete.setText(finalName);
//                    accountNameToIdMap.put(finalName, Math.toIntExact(newAccountId));
//                    viewModel.setSelectedAccount(Math.toIntExact(newAccountId));
//                    viewModel.updateTransactionSource();
//                    binding.amountEditText.requestFocus();
//                    dialog.dismiss();
//                    if (isSave) {
//                        // إذا كنا نريد حفظ العملية بعد إضافة الحساب
//                        binding.amountEditText.requestFocus();
//                        showKeyboard(binding.amountEditText);
//                    }
//                    // إزالة المراقب بعد الاستخدام
//                    viewModel.getNewAccountId().removeObservers(this);
//                }
//            });
//        });
    }

    private String findFirestoreIdByAccountTypeName(String name) {
        if (availableAccountTypes == null || name.isEmpty()) return null;
        for (AccountType type : availableAccountTypes) {
            if (type.getName().equals(name)) {
                return type.getFirestoreId();
            }
        }
        return null;
    }

    @Override
    public void onCalculationComplete(String result) {
        if (result != null && !result.isEmpty()) {
            try {
                String cleanString = result.replaceAll("[,]", "");
                // تنسيق الناتج مع فواصل الآلاف
                double parsed = Double.parseDouble(cleanString);
                // DecimalFormat formatter = new DecimalFormat("#,###");

                NumberFormat numberFormat = NumberFormat.getNumberInstance(Locale.US);
                String formattedResult = numberFormat.format(parsed);
                binding.amountEditText.setText(formattedResult);
                binding.amountEditText.setSelection(formattedResult.length()); // نقل المؤشر للنهاية
            } catch (NumberFormatException e) {
                binding.amountEditText.setText(result); // عرض الناتج كما هو إذا فشل التنسيق
            }
            binding.detailsEditText.requestFocus(); // نقل التركيز للتفاصيل
        }
    }

    // تعديل 3: تعديل دالة الإفراغ لتكون أكثر ذكاءً
    private void resetFieldsForNewEntry(String accountName, int accountId) {
        // إفراغ حقول المبلغ والتفاصيل فقط
        binding.amountEditText.setText("");
        binding.detailsEditText.setText("");

        // إبقاء اسم الحساب كما هو
        binding.accountNameAutoComplete.setText(accountName);
        binding.accountNameAutoComplete.dismissDropDown(); // إخفاء القائمة المنسدلة

        // إخبار الـ ViewModel بأن الحساب لا يزال مختارًا لتحديث القائمة
        viewModel.setSelectedAccount(accountId);
        Log.e("amountEditText.requestFocus()", " amountEditText 4");
        // إعادة التركيز على حقل المبلغ
        binding.amountEditText.requestFocus();

        // تحديث العمليات فوراً
        viewModel.updateTransactionSource();
    }

    private void hideKeyboard() {
        View view = this.getCurrentFocus();
        if (view != null) {
            InputMethodManager imm = (InputMethodManager) getSystemService(Context.INPUT_METHOD_SERVICE);
            imm.hideSoftInputFromWindow(view.getWindowToken(), 0);
        }
    }

    private void hideKeyboard(View view) {
        InputMethodManager imm = (InputMethodManager) getSystemService(Context.INPUT_METHOD_SERVICE);
        if (imm != null) {
            imm.hideSoftInputFromWindow(view.getWindowToken(), 0);
        }
    }

    private void validateAndSaveTransaction(int type) {

        if (!licenseManager.canCreateTransaction()) {
            if (syncPreferences.canCreateTransaction()) {
                showNoOperationsDialog(getString(R.string.trans_limit_titel), getString(R.string.transaction_limit));
                syncPreferences.setCanCreateTransaction(false);
            } else if (!licenseManager.checkDailyLimit()) {
                showNoOperationsDialog(getString(R.string.daily_limit_titel), getString(R.string.daily_limit));
                return;
            }
            syncPreferences.setCanCreateTransaction(false);
        }


        String accountName = binding.accountNameAutoComplete.getText().toString().trim();
        String amountStr = binding.amountEditText.getText().toString().trim().replaceAll(",", "");
        String details = binding.detailsEditText.getText().toString().trim();
        if (!isValidate() && isNewAccAdded) {
            String name = binding.accountNameAutoComplete.getText().toString().trim();
            showAddNewAccountDialog(name, false);
        }
        String currencyName = binding.currencySpinnerAutocomplete.getText().toString();
        if (TextUtils.isEmpty(currencyName)) {
            binding.currencySpinnerLayout.setError("يجب اختيار عملة");
            return;
        } else {
            binding.currencySpinnerLayout.setError(null);
        }

        if (TextUtils.isEmpty(accountName) || accountNameToIdMap.get(accountName) == null) {
            binding.accountNameAutoComplete.setError(getString(R.string.wronge_account));
            return;
        }
        if (TextUtils.isEmpty(details)) {
            binding.detailsEditText.setError(getString(R.string.details_required));
            return;
        }
        if (TextUtils.isEmpty(amountStr) || Double.parseDouble(amountStr) == 0) {
            binding.amountEditText.setError(getString(R.string.amount_required));
            return;
        }
        Integer currencyId = availableCurrencies.stream()
                .filter(currency ->
                        currency.name.equals(currencyName))
                .findFirst().map(currency -> currency.id)
                .orElse(null);
        if (currencyId == null) {
            Toast.makeText(this, getString(R.string.wronge_currency), Toast.LENGTH_SHORT).show();
            return;
        }
        Integer accountId = accountNameToIdMap.get(accountName);
        double amount = Double.parseDouble(amountStr);
        AppDatabase.databaseWriteExecutor.execute(() -> {
            long dateWithoutTime = getStartOfDay(selectedDate.getTime()).getTime();
            int duplicateCount = repository.findDuplicateTransaction(accountId, dateWithoutTime, amount, type, currencyId);

            runOnUiThread(() -> {
                if (duplicateCount > 0) {
                    // إذا وجد تكرار، اعرض ديالوج التأكيد
                    showDuplicateWarningDialog(() -> saveTransaction(type, accountName, amount, details, currencyId));
                } else {
                    // إذا لم يوجد تكرار، احفظ مباشرة
                    saveTransaction(type, accountName, amount, details, currencyId);
                }
            });
        });
    }

    //    private void showSyncWarningDialog(int pendingCount) {
//        new AlertDialog.Builder(this)
//                .setTitle("تنبيه")
//                .setMessage("لديك " + pendingCount + " عملية تنتظر المزامنة. " +
//                        "يجب مزامنة هذه العمليات أولاً قبل إنشاء عمليات جديدة.")
//                .setPositiveButton("مزامنة الآن", (dialog, which) -> {
//                    // بدء عملية المزامنة
//                    LicenseSyncManager syncManager = new LicenseSyncManager(this);
//                    syncManager.smartSync();
//                })
//                .setNegativeButton("لاحقاً", null)
//                .show();
//    }
    private void showDailyLimitExceededDialog() {
        new MaterialAlertDialogBuilder(this)
                .setTitle("تم استيفاء الحصة اليومية")
                .setMessage("لقد استهلكت حصتك المجانية من العمليات لهذا اليوم. للحصول على عدد غير محدود من العمليات، يرجى ترقية حسابك.")
                .setPositiveButton("شراء التطبيق الآن", (dialog, which) -> {
                    PurchaseCodeDialog.newInstance().show(getSupportFragmentManager(), "PurchaseCodeDialog");
                })
                .setNegativeButton("لاحقاً", null)
                .setIcon(R.drawable.ic_alert) // تأكد من وجود أيقونة مناسبة
                .show();
    }

    private void saveTransaction(int type, String accountName, double amount, String details, int currency) {
        Integer accountId = accountNameToIdMap.get(accountName);
        Transaction newTransaction = new Transaction();
        newTransaction.setAccountId(accountId);
        newTransaction.setAmount(amount);
        newTransaction.setType(type);
        newTransaction.setCurrencyId(currency);
        newTransaction.setDetails(details);
        newTransaction.setTimestamp(selectedDate.getTime());
        viewModel.addTransaction(newTransaction);
        this.lastSavedTransaction = newTransaction;
        onTransactionSaved(amount * type);
        resetFieldsForNewEntry(accountName, accountId);
        isNewAccAdded = false;

        licenseManager.incrementTransactionCount();
//        currentUser.setTransactions_count(currentUser.getTransactions_count() + 1);
//        SecureLicenseManager licenseManager = SecureLicenseManager.getInstance(this);
//        licenseManager.incrementTransactionsCount();
//
//        // زيادة عدد العمليات المنتظرة
//        int pendingCount = licenseManager.getPendingTransactionsCount();
//        licenseManager.setPendingTransactionsCount(pendingCount + 1);

        // طلب مزامنة فورية إذا كان الإنترنت متوفراً
//        if (isNetworkAvailable()) {
//            LicenseSyncManager syncManager = new LicenseSyncManager(this);
//            syncManager.smartSync();
//        }
    }

    private boolean isNetworkAvailable() {
        ConnectivityManager connectivityManager = (ConnectivityManager) getSystemService(Context.CONNECTIVITY_SERVICE);
        if (connectivityManager != null) {
            NetworkInfo activeNetworkInfo = connectivityManager.getActiveNetworkInfo();
            return activeNetworkInfo != null && activeNetworkInfo.isConnected();
        }
        return false;
    }

    // دالة جديدة لعرض ديالوج التحذير
    private void showDuplicateWarningDialog(Runnable onConfirm) {
        new MaterialAlertDialogBuilder(this)
                .setTitle(getString(R.string.caution_titel))
                .setMessage(getString(R.string.info_same_trans))
                .setPositiveButton(getString(R.string.yes_save), (dialog, which) -> onConfirm.run())
                .setNegativeButton(getString(R.string.cancel), null)
                .setIcon(R.drawable.ic_alert)
                .show();
    }

    // دالة مساعدة للحصول على بداية اليوم
    private Date getStartOfDay(Date date) {
        Calendar calendar = Calendar.getInstance();
        calendar.setTime(date);
        calendar.set(Calendar.HOUR_OF_DAY, 0);
        calendar.set(Calendar.MINUTE, 0);
        calendar.set(Calendar.SECOND, 0);
        calendar.set(Calendar.MILLISECOND, 0);
        return calendar.getTime();
    }

    private void onTransactionSaved(double finalAmount) {
        // نراقب القائمة للحصول على الرصيد النهائي المحدث
        viewModel.getSelectedTransactionItems().observe(this, new Observer<List<TransactionItem>>() {
            @Override
            public void onChanged(List<TransactionItem> transactionItems) {
                if (transactionItems != null && !transactionItems.isEmpty()) {
                    // أول عنصر في القائمة (المرتبة تنازليًا) هو الأحدث ويحمل الرصيد النهائي
                    double finalBalance = transactionItems.get(0).getBalanceAfter();

                    showSaveConfirmationBanner(lastSavedTransaction, finalBalance + finalAmount);
                    // نزيل المراقب فورًا لمنع استدعائه مرة أخرى بشكل غير مقصود
                    viewModel.getSelectedTransactionItems().removeObserver(this);
                }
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

    private void simulateWatchAd() {
        ProgressDialog progressDialog = new ProgressDialog(this);
        progressDialog.setMessage("جاري عرض الإعلان...");
        progressDialog.setCancelable(false);
        progressDialog.show();

        new Handler(Looper.getMainLooper()).postDelayed(() -> {
            progressDialog.dismiss();
            licenseManager.addAdRewardTransactions(currentUser); // <-- استدعاء الدالة الجديدة
        }, 3000); // محاكاة 3 ثواني
    }

    private void handlePurchaseApp() {

        GoogleAuthHelper googleAuthHelper = new GoogleAuthHelper(this, new LicenseManager(this), repository);
        if (!googleAuthHelper.isSignedIn()) {
            Toast.makeText(this, "يجب تسجيل الدخول أولاً", Toast.LENGTH_SHORT).show();
            return;
        }
        PurchaseCodeDialog.newInstance().show(getSupportFragmentManager(), "PurchaseCodeDialog");
    }

    private void showSaveConfirmationBanner(Transaction transaction, double finalBalance) {
        View bannerView = binding.saveConfirmationBanner.getRoot();
        Button shareButton = bannerView.findViewById(R.id.button_share);

        shareButton.setOnClickListener(v -> shareTransaction(transaction, finalBalance));

        bannerView.setVisibility(View.VISIBLE);
        bannerView.setAlpha(0f);
        bannerView.setTranslationY(200f);

        bannerView.animate()
                .translationY(0f)
                .alpha(1f)
                .setDuration(600)
                .start();

        new Handler(Looper.getMainLooper()).postDelayed(() -> {
            bannerView.animate()
                    .alpha(0f)
                    .setDuration(500)
                    .withEndAction(() -> bannerView.setVisibility(View.GONE))
                    .start();
        }, 5000); // إخفاء البانر بعد 5 ثواني
    }

    // جديد: دالة لإنشاء نص الرسالة
    private String generateShareMessage(Transaction transaction, double finalBalance) {
        String genMessage = "";
        String transactionType = transaction.getType() == 1 ? getString(R.string.on_you) : getString(R.string.for_you) ;
        String balanceType ;//= finalBalance < 0 ? " لكم " : " عليكم ";
        if (finalBalance < 0) {
            balanceType = getString(R.string.report_balance_type_credit);
        } else if (finalBalance > 0) {
            balanceType = getString(R.string.report_balance_type_debit);
        } else {
            return   getString(R.string.zero_balance,binding.accountNameAutoComplete.getText().toString(),binding.currencySpinnerAutocomplete.getText().toString());
//            return "مرحباً " + currentAccount.getAccountName() + "، ليس هناك رصيد حالي بعملة (" + currency + ").";
        }
        // الرصيد المتبقي
        String formattedAmount = NumberFormat.getInstance(Locale.US).format(transaction.getAmount());
        String formattedBalance = NumberFormat.getInstance(Locale.US).format(Math.abs(finalBalance));
        String details = " " + transaction.getDetails() + " ";

        genMessage = transactionType +  getString(R.string.amonts)  + formattedAmount + details + "\n" +
                getString(R.string.fianal_remain)  + balanceType + formattedBalance + binding.currencySpinnerAutocomplete.getText().toString();

        return genMessage;
    }

    private void showEditAccountDialogForSharing(Account accountToEdit, Transaction transaction, double finalBalance) {
        DialogEditAccountBinding dialogBinding = DialogEditAccountBinding.inflate(getLayoutInflater());
        dialogBinding.editAccountName.setText(accountToEdit.getAccountName());
        dialogBinding.editAccountPhone.setText(accountToEdit.getPhoneNumber());
        dialogBinding.editAccountName.setVisibility(View.GONE); // إخفاء نوع الحساب
        new MaterialAlertDialogBuilder(this)
                .setTitle(getString(R.string.edit_1))
                .setView(dialogBinding.getRoot())
                .setNegativeButton(R.string.cancel, null)
                .setPositiveButton(R.string.ok, (d, which) -> {
                    String newName = dialogBinding.editAccountName.getText().toString().trim();
                    String newPhone = dialogBinding.editAccountPhone.getText().toString().trim();
                    if (!newPhone.isEmpty()) {
                        accountToEdit.setAccountName(newName);
                        accountToEdit.setPhoneNumber(newPhone);
                        viewModel.updateAccount(accountToEdit); // تحديث الحساب
                        String message = generateShareMessage(transaction, finalBalance);
                        openSmsIntent(newPhone, message);
                    }
                })
                .show();
    }

    // جديد: دالة لفتح تطبيق الرسائل مباشرة
    private void openSmsIntent(String phoneNumber, String message) {
        Intent intent = new Intent(Intent.ACTION_SENDTO);
        intent.setData(Uri.parse("smsto:" + phoneNumber));
        intent.putExtra("sms_body", message);
        try {
            startActivity(intent);
        } catch (Exception e) {
            Toast.makeText(this, getString(R.string.cant_open_app), Toast.LENGTH_SHORT).show();
        }
    }

    private void shareTransaction(Transaction transaction, double finalBalance) {
        viewModel.getSelectedAccountDetails().observe(this, new Observer<Account>() {
            @Override
            public void onChanged(Account account) {
                if (account == null) return;
                viewModel.getSelectedAccountDetails().removeObserver(this);

                String phoneNumber = account.getPhoneNumber();
                if (phoneNumber == null || phoneNumber.trim().isEmpty()) {
                    showEditAccountDialogForSharing(account, transaction, finalBalance);
                } else {
                    String message = generateShareMessage(transaction, finalBalance);
                    showShareOptionsDialog(phoneNumber, message);
                }
            }
        });
    }

    private void showShareOptionsDialog(String phoneNumber, String message) {
        DialogShareOptionsBinding dialogBinding = DialogShareOptionsBinding.inflate(getLayoutInflater());

        AlertDialog dialog = new MaterialAlertDialogBuilder(this)
                .setView(dialogBinding.getRoot())
                .create();

        // الضغط على خيار الواتساب
        dialogBinding.optionWhatsapp.setOnClickListener(v -> {
            openWhatsApp(phoneNumber, message);
            dialog.dismiss();
        });

        // الضغط على خيار الرسائل
        dialogBinding.optionSms.setOnClickListener(v -> {
            openSmsIntent(phoneNumber, message);
            dialog.dismiss();
        });

        dialog.show();
    }

    private void openWhatsApp(String phoneNumber, String message) {
        try {
            // تنظيف الرقم من أي رموز وإضافة رمز الدولة الدولي (افتراضي لليمن)
            String formattedNumber = phoneNumber.replaceAll("[\\s\\-()]", "");
            if (!formattedNumber.startsWith("967")) {
                // يمكنك تعديل هذا الشرط ليتناسب مع أرقام بلدك
                // formattedNumber = "967" + formattedNumber;
            }

            Intent intent = new Intent(Intent.ACTION_VIEW);
            intent.setData(Uri.parse("https://api.whatsapp.com/send?phone=" + formattedNumber + "&text=" + Uri.encode(message)));
            startActivity(intent);
        } catch (ActivityNotFoundException e) {
            // إذا لم يكن واتساب مثبتًا، يتم توجيه المستخدم للمتجر
            Toast.makeText(this, "تطبيق واتساب غير مثبت. جاري توجيهك للمتجر...", Toast.LENGTH_SHORT).show();
            try {
                startActivity(new Intent(Intent.ACTION_VIEW, Uri.parse("market://details?id=com.whatsapp")));
            } catch (ActivityNotFoundException playStoreException) {
                startActivity(new Intent(Intent.ACTION_VIEW, Uri.parse("https://play.google.com/store/apps/details?id=com.whatsapp")));
            }
        }
    }
}