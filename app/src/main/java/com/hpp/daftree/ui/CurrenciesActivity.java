package com.hpp.daftree.ui;

import android.content.DialogInterface;
import android.os.Bundle;

import androidx.appcompat.app.AlertDialog;

// CurrenciesActivity.java
import android.text.InputFilter;
import android.util.Log;
import android.view.LayoutInflater;
import android.view.View;
import android.widget.Button;
import android.widget.EditText;
import android.widget.LinearLayout;
import android.widget.Toast;

import androidx.lifecycle.ViewModelProvider;
import androidx.recyclerview.widget.LinearLayoutManager;
import com.google.android.material.dialog.MaterialAlertDialogBuilder;
import com.google.firebase.auth.FirebaseAuth;
import com.hpp.daftree.adapters.CurrenciesAdapter;
import com.hpp.daftree.models.AppSession;
import com.hpp.daftree.models.DaftreeRepository;
import com.hpp.daftree.MyApplication;
import com.hpp.daftree.R;
import com.hpp.daftree.UUIDGenerator;
import com.hpp.daftree.database.AppDatabase;
import com.hpp.daftree.databinding.ActivityCurrenciesBinding;
import com.hpp.daftree.database.Currency;
import com.hpp.daftree.utils.SecureLicenseManager;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;

import android.view.Gravity;
import android.graphics.Typeface;
public class CurrenciesActivity extends BaseActivity implements CurrenciesAdapter.OnItemInteractionListener {


    private static final String TAG = "CurrenciesActivity";
    private ActivityCurrenciesBinding binding;
    private CurrencyViewModel currencyViewModel;
    private CurrenciesAdapter adapter;
    private final List<Currency> defaultCurrencies = new ArrayList<>();
    private final List<Currency> allCurrencies = new ArrayList<>();
    @Override
    public void onCurrencyLongClicked(Currency currency) {
        List<String> defaultCurrencies = Arrays.asList("محلي", "سعودي", "دولار");

        if (defaultCurrencies.contains(currency.name)) {
            // إذا كان العنصر من العناصر الافتراضية، اعرض رسالة تحذير فقط
            showDefaultItemWarning();
        } else {
            // إذا كان عنصرًا مضافًا من قبل المستخدم، اعرض الديالوج الكامل
            showEditDeleteCurrencyDialog(currency);
        }
    }

    // **دالة جديدة لعرض رسالة التحذير بشكل احترافي**
    private void showDefaultItemWarning() {
        new MaterialAlertDialogBuilder(this)
                .setTitle("عنصر افتراضي")
                .setMessage("لا يمكن تعديل أو حذف العناصر الافتراضية للتطبيق.")
                .setPositiveButton("موافق", null)
                .setIcon(R.drawable.ic_info) // تأكد من وجود أيقونة معلومات في مشروعك
                .show();
    }
    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        binding = ActivityCurrenciesBinding.inflate(getLayoutInflater());
        setContentView(binding.getRoot());

        MyApplication.applyGlobalTextWatcher(binding.getRoot());
        binding.toolbarCurrencies.setNavigationOnClickListener(v -> finish());

        currencyViewModel = new ViewModelProvider(this).get(CurrencyViewModel.class);
        currencyViewModel.getAllCurrencies().observe(this, currencies -> {
            if (adapter != null) {
                adapter.setCurrencies(currencies);
            }
        });
        setupRecyclerView();
        binding.fabAddCurrency.setOnClickListener(v -> showCurrencyDialog(null,false));
    }
    private void showEditDeleteCurrencyDialog(final Currency currency) {
        // 1. إنشاء مكونات الديالوج برمجيًا
        LinearLayout layout = new LinearLayout(this);
        layout.setOrientation(LinearLayout.VERTICAL);
        layout.setPadding(50, 50, 50, 50);

        final EditText input = new EditText(this);
        input.setText(currency.name);
        input.setGravity(Gravity.CENTER_HORIZONTAL);
        input.setTypeface(null, Typeface.BOLD);
        input.setEnabled(false);
        input.setFilters(new InputFilter[]{new InputFilter.LengthFilter(30), (source, start, end, dest, dstart, dend) -> {
            String text = dest.toString() + source.toString();
            if (text.split("\\s+").length > 2) return "";
            return null;
        }});
        layout.addView(input);

        AlertDialog dialog = new MaterialAlertDialogBuilder(this)
                .setTitle("تعديل / حذف عملة")
                .setView(layout)
                .setPositiveButton("حفظ", null)
                .setNeutralButton("تعديل", null)
                .setNegativeButton("حذف", null)
                .create();

        dialog.setOnShowListener(dialogInterface -> {
            Button buttonSave = dialog.getButton(AlertDialog.BUTTON_POSITIVE);
            Button buttonEdit = dialog.getButton(AlertDialog.BUTTON_NEUTRAL);
            Button buttonDelete = dialog.getButton(AlertDialog.BUTTON_NEGATIVE);

            buttonSave.setVisibility(View.GONE);

            buttonEdit.setOnClickListener(v -> {
                input.setEnabled(true);
                input.requestFocus();
                buttonEdit.setVisibility(View.GONE);
                buttonSave.setVisibility(View.VISIBLE);
            });

            buttonSave.setOnClickListener(v -> {
                String newName = input.getText().toString().trim();
                if (newName.isEmpty() || newName.equals(currency.name)) {
                    dialog.dismiss();
                    return;
                }

                // **المنطق الجديد: التحقق من الاسم المكرر قبل الحفظ**
                DaftreeRepository repo = new DaftreeRepository(getApplication());
                AppDatabase.databaseWriteExecutor.execute(() -> {
                    Currency existing = repo.getCurrencyByName(newName);
                    runOnUiThread(() -> {
                        if (existing != null) {
                            Toast.makeText(this, "يوجد عملة بهذا الاسم بالفعل!", Toast.LENGTH_SHORT).show();
                        } else {
                            repo.updateCurrency(currency, newName);
                            Toast.makeText(this, "تم تحديث العملة بنجاح", Toast.LENGTH_SHORT).show();
                            dialog.dismiss();
                        }
                    });
                });
            });
            buttonDelete.setOnClickListener(v -> {
                // **منطق الحذف مع التحقق**
                DaftreeRepository repo = new DaftreeRepository(getApplication());
                AppDatabase.databaseWriteExecutor.execute(() -> {
                    int count = repo.getTransactionCountForCurrency(currency.id);
                    runOnUiThread(() -> {
                        if (count > 0) {
                            new MaterialAlertDialogBuilder(this)
                                    .setTitle("لا يمكن الحذف")
                                    .setMessage("لا يمكن حذف هذه العملة لأنها مستخدمة في " + count + " عملية. يرجى تعديل هذه العمليات أولاً.")
                                    .setPositiveButton("موافق", null)
                                    .setIcon(R.drawable.ic_alert)
                                    .show();
                        } else {
                            new MaterialAlertDialogBuilder(this)
                                    .setTitle("تأكيد الحذف")
                                    .setMessage("هل أنت متأكد من حذف عملة '" + currency.name + "'؟")
                                    .setNegativeButton("إلغاء", null)
                                    .setPositiveButton("حذف", (d, w) -> {
                                        repo.deleteCurrency(currency);
                                        Toast.makeText(this, "تم حذف العملة", Toast.LENGTH_SHORT).show();
                                    })
                                    .show();
                        }
                        dialog.dismiss();
                    });
                });
            });
        });
        dialog.show();
    }
    private void setupDefaultCurrencies() {
        Currency local = new Currency();
        local.name = "محلي";
        Currency saudi = new Currency();
        saudi.name = "سعودي";
        Currency usd = new Currency();
        usd.name = "دولار";
        defaultCurrencies.add(local);
        defaultCurrencies.add(saudi);
        defaultCurrencies.add(usd);
    }

    private void setupRecyclerView() {
        adapter = new CurrenciesAdapter(new ArrayList<>(),this);
        binding.currenciesRecyclerView.setLayoutManager(new LinearLayoutManager(this));
        binding.currenciesRecyclerView.setAdapter(adapter);
    }

    private void showAddCurrencyDialog() {
        EditText input = new EditText(this);
        // فلتر لمنع إدخال أكثر من كلمتين
        input.setFilters(new InputFilter[] { (source, start, end, dest, dstart, dend) -> {
            String text = dest.toString() + source.toString();
            if (text.split("\\s+").length > 2) {
                return ""; // منع الإدخال
            }
            return null; // السماح بالإدخال
        }});

        new MaterialAlertDialogBuilder(this)
                .setTitle("إضافة عملة جديدة")
                .setMessage("أدخل اسم العملة (كلمتين بحد أقصى)")
                .setView(input)
                .setPositiveButton("حفظ", (dialog, which) -> {
                    String currencyName = input.getText().toString().trim();
                    if (validateCurrencyName(currencyName)) {
//                        saveNewCurrency(currencyName);
                        saveNewCurrency(currencyName, () -> {
                            // نجاح -> اغلاق الديالوج على الـ UI thread
                            runOnUiThread(dialog::dismiss);
                        });
                    }
                })
                .setNegativeButton("إلغاء", null)
                .show();
    }

    private boolean validateCurrencyName1(String name) {
        if (name.isEmpty()) {
            Toast.makeText(this, "اسم العملة لا يمكن أن يكون فارغًا", Toast.LENGTH_SHORT).show();
            return false;
        }
        // التحقق من عدم تكرار العملة
        for (Currency currency : allCurrencies) {
            if (currency.name.equalsIgnoreCase(name)) {
                Toast.makeText(this, "هذه العملة موجودة بالفعل", Toast.LENGTH_SHORT).show();
                return false;
            }
        }
        return true;
    }
    private boolean validateCurrencyName(String name) {
        List<Currency> currentList = adapter.getCurrencies(allCurrencies); // افترض وجود دالة getter في Adapter
        if (name.isEmpty()) {
            Toast.makeText(this, "اسم العملة لا يمكن أن يكون فارغًا", Toast.LENGTH_SHORT).show();
            return false;
        }
        for (Currency currency : currentList) {
            Log.d(TAG, "currency.name: " + currency.name);
            if (currency.name.equalsIgnoreCase(name)) {
                Toast.makeText(this, "هذه العملة موجودة بالفعل", Toast.LENGTH_SHORT).show();
                return false;
            }
        }
        if ( name.split("\\s+").length > 2) {
            Toast.makeText(this, R.string.error_name_length, Toast.LENGTH_SHORT).show();
            return false; // <-- لن يتم إغلاق الديالوج هنا
        }
        return true;
    }

    private void saveNewCurrency1(String name) {
        String uid;
        if (AppSession.isGuest()) {
            uid = SecureLicenseManager.getInstance(this).guestUID();
        } else {
            uid = FirebaseAuth.getInstance().getCurrentUser().getUid();
        }
        if (uid == null) {
            Toast.makeText(this, "خطأ: المستخدم غير مسجل", Toast.LENGTH_SHORT).show();
            return;
        }
        if (!validateCurrencyName(name)){
            return;
        }
        String sequentialUUID = UUIDGenerator.generateSequentialUUID();
        Currency newCurrency = new Currency();
        newCurrency.name = name;
        newCurrency.setOwnerUID(uid);
        newCurrency.setFirestoreId(UUIDGenerator.generateSequentialUUID());
        newCurrency.setSyncStatus("NEW");
        newCurrency.setLastModified(System.currentTimeMillis());
        newCurrency.setDefault(false);
        currencyViewModel.insert(newCurrency);
        Toast.makeText(this, "تمت إضافة العملة بنجاح", Toast.LENGTH_SHORT).show();
    }

    /**
     * حفظ عملة جديدة — يقوم بفحص التكرار في DB داخل Background thread
     * @param name اسم العملة
     * @param onSuccess Runnable يُستدعى على UI thread عند نجاح الحفظ (مثلاً لإغلاق الديالوج)
     */
    private void saveNewCurrency(String name, Runnable onSuccess) {
        if (name == null) return;
        final String trimmed = name.trim();
        if (!validateCurrencyName(trimmed)) return;

        final String uid;
        if (AppSession.isGuest()) {
            uid = SecureLicenseManager.getInstance(this).guestUID();
        } else {
            if (FirebaseAuth.getInstance().getCurrentUser() == null) {
                Toast.makeText(this, "خطأ: المستخدم غير مسجل", Toast.LENGTH_SHORT).show();
                return;
            }
            uid = FirebaseAuth.getInstance().getCurrentUser().getUid();
        }

        if (uid == null) {
            Toast.makeText(this, "خطأ: المستخدم غير مسجل", Toast.LENGTH_SHORT).show();
            return;
        }

        // فحص وجود العملة في القاعدة ثم الإدخال
        DaftreeRepository repo = new DaftreeRepository(getApplication());
        AppDatabase.databaseWriteExecutor.execute(() -> {
            Currency existing = repo.getCurrencyByName(trimmed);
            runOnUiThread(() -> {
                if (existing != null) {
                    Toast.makeText(this, "يوجد عملة بهذا الاسم بالفعل!", Toast.LENGTH_SHORT).show();
                } else {
                    Currency newCurrency = new Currency();
                    newCurrency.name = trimmed;
                    newCurrency.setOwnerUID(uid);
                    newCurrency.setFirestoreId(UUIDGenerator.generateSequentialUUID());
                    newCurrency.setSyncStatus("NEW");
                    newCurrency.setLastModified(System.currentTimeMillis());
                    newCurrency.setDefault(false);

                    // استخدم ViewModel لإدخال العملة (سيتعامل مع الـ repo داخليًا)
                    currencyViewModel.insert(newCurrency);

                    Toast.makeText(this, "تمت إضافة العملة بنجاح", Toast.LENGTH_SHORT).show();

                    if (onSuccess != null) {
                        onSuccess.run(); // عادة إغلاق الديالوج
                    }
                }
            });
        });
    }
    @Override
    public void onEditCurrency(Currency currency) {
        showCurrencyDialog(currency, true);
    }

    @Override
    public void onDeleteCurrency(Currency currency) {
        if (currency.isDefault()) {
            Toast.makeText(this, R.string.error_deleted, Toast.LENGTH_SHORT).show();
            return;
        }
        DaftreeRepository repo = new DaftreeRepository(getApplication());
        AppDatabase.databaseWriteExecutor.execute(() -> {
            int count = repo.getTransactionCountForCurrency(currency.id);
            runOnUiThread(() -> {
                if (count > 0) {
                    new MaterialAlertDialogBuilder(this)
                            .setTitle("لا يمكن الحذف")
                            .setMessage("لا يمكن حذف هذه العملة لأنها مستخدمة في " + count + " عملية. يرجى حذف هذه العمليات أولاً.")
                            .setPositiveButton("موافق", null)
                            .setIcon(R.drawable.ic_info)
                            .show();
                } else {
                    new MaterialAlertDialogBuilder(this)
                            .setTitle(R.string.delete_confirmation_title)
                            .setMessage("هل أنت متأكد من حذف عملة '" + currency.name + "'؟")
                            .setNegativeButton("إلغاء", null)
                            .setPositiveButton("حذف", (d, w) -> {
                                repo.deleteCurrency(currency);
                                Toast.makeText(this, "تم حذف العملة", Toast.LENGTH_SHORT).show();
                            })
                            .show();
                }
            });
        });
    }
    private void showCurrencyDialog(Currency currency, boolean isEdit) {
        View dialogView = LayoutInflater.from(this).inflate(R.layout.dialog_edite, null);
        EditText editName = dialogView.findViewById(R.id.edit_name);

        if (isEdit && currency != null) {
            editName.setText(currency.getName());
        }

        AlertDialog.Builder builder = new AlertDialog.Builder(this);
        builder.setTitle(isEdit ? R.string.edit_currency : R.string.add_currency)
                .setView(dialogView)
                .setPositiveButton(R.string.save, null) // سنعالج الزر يدوياً
                .setNegativeButton(R.string.cancel, null);

        final AlertDialog dialog = builder.create();
        dialog.setOnShowListener(d -> {
            Button positive = dialog.getButton(DialogInterface.BUTTON_POSITIVE);
            positive.setOnClickListener(v -> {
                String name = editName.getText().toString().trim();
                if (!validateCurrencyName(name)) {
                    return; // لا تغلق الديالوج
                }

                if (isEdit) {
                    updateCurrency(currency, name);
                    dialog.dismiss();
                } else {
                    // عند الإضافة: نفحص DB ثم نحفظ. سنغلق الديالوج فقط عند النجاح
                    saveNewCurrency(name, () -> {
                        // نجاح -> اغلاق الديالوج على الـ UI thread
                        runOnUiThread(dialog::dismiss);
                    });
                }
            });
        });

        dialog.show();
    }

    private void showCurrencyDialog11(Currency currency, boolean isEdit) {
        View dialogView = LayoutInflater.from(this).inflate(R.layout.dialog_edite, null);
        EditText editName = dialogView.findViewById(R.id.edit_name);

        if (isEdit && currency != null) {
            editName.setText(currency.getName());
        }

        android.app.AlertDialog.Builder builder = new android.app.AlertDialog.Builder(this);
        builder.setTitle(isEdit ? R.string.edit_currency : R.string.add_currency)
                .setView(dialogView)
                .setPositiveButton(R.string.save, (dialog, which) -> {
                    String name = editName.getText().toString().trim();

                    if (!validateCurrencyName(name)) return;
                    if (name.isEmpty()) {
                        Toast.makeText(this, R.string.required_field, Toast.LENGTH_SHORT).show();
                        return;
                    }

                    if (isEdit) {
                        updateCurrency(currency, name);
                    } else {
                        saveNewCurrency(name, () -> {
                            // نجاح -> اغلاق الديالوج على الـ UI thread
                            runOnUiThread(dialog::dismiss);
                        });
                    }
                })
                .setNegativeButton(R.string.cancel, null)
                .show();
    }
    private void updateCurrency(Currency currency, String name) {
            if ( name.equals(currency.name)) {
                return;
            }
           if (!validateCurrencyName(name)){
               return;
           }
            // **المنطق الجديد: التحقق من الاسم المكرر قبل الحفظ**
            DaftreeRepository repo = new DaftreeRepository(getApplication());
            AppDatabase.databaseWriteExecutor.execute(() -> {
                Currency existing = repo.getCurrencyByName(name);
                runOnUiThread(() -> {
                    if (existing == null) {
                        repo.updateCurrency(currency, name);
                        Toast.makeText(this, R.string.currency_saved_successfully, Toast.LENGTH_SHORT).show();
                    }
                });
            });

    }

}