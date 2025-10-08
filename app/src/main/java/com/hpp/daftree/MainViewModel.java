package com.hpp.daftree;

import android.app.Application;
import androidx.annotation.NonNull;
import androidx.lifecycle.AndroidViewModel;
import androidx.lifecycle.LiveData;
import androidx.lifecycle.MediatorLiveData;
import androidx.lifecycle.MutableLiveData;
import com.google.firebase.auth.FirebaseAuth;
import com.hpp.daftree.database.Account;
import com.hpp.daftree.database.Currency;
import com.hpp.daftree.models.AccountWithBalance;
import com.hpp.daftree.models.DaftreeRepository;
import com.hpp.daftree.syncmanagers.SyncPreferences;

import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;

public class MainViewModel extends AndroidViewModel {

    private final DaftreeRepository mRepository;
    private final MutableLiveData<String> currentCurrencyName;
    private final MutableLiveData<String> searchQuery = new MutableLiveData<>("");
    private final MutableLiveData<String> accountTypeFirestoreIdFilter = new MutableLiveData<>(null); // الفلتر الجديد والوحيد
    private final MutableLiveData<Boolean> refreshTrigger = new MutableLiveData<>(false);

    private final MediatorLiveData<List<AccountWithBalance>> accounts = new MediatorLiveData<>();
    private LiveData<List<AccountWithBalance>> currentSource = null;

    private final LiveData<List<Currency>> allCurrencies;
    private final Map<String, Integer> currencyNameToIdMap = new HashMap<>();
    private final LiveData<List<String>> currenciesWithTransactions;

    public MainViewModel(@NonNull Application application) {
        super(application);
        mRepository = new DaftreeRepository(application);
        SyncPreferences syncPreferences = new SyncPreferences(application);

        currentCurrencyName = new MutableLiveData<>(syncPreferences.getLocalCurrency(SyncPreferences.DEFAULT_CURRENCY));
        allCurrencies = mRepository.getAllCurrencies();
        currenciesWithTransactions = mRepository.getCurrenciesWithTransactions();
        accounts.addSource(refreshTrigger, s -> updateDataSource());
        // ربط جميع مصادر التغيير بدالة التحديث
        accounts.addSource(allCurrencies, currencies -> {
            currencyNameToIdMap.clear();
            if (currencies != null) {
                for (Currency c : currencies) {
                    currencyNameToIdMap.put(c.name, c.id);
                }
            }
            updateDataSource();
        });
        accounts.addSource(currentCurrencyName, s -> updateDataSource());
        accounts.addSource(searchQuery, s -> updateDataSource());

        // **!! الإصلاح الرئيسي هنا: تمت مراقبة الفلتر الصحيح !!**
        accounts.addSource(accountTypeFirestoreIdFilter, s -> updateDataSource());

        updateDataSource();
    }
    public LiveData<String> getFilter() {
        return accountTypeFirestoreIdFilter;
    }
    private void updateDataSource() {
        if (currentSource != null) {
            accounts.removeSource(currentSource);
        }

        String currencyName = currentCurrencyName.getValue();
        String search = searchQuery.getValue();
        String filterId = accountTypeFirestoreIdFilter.getValue();

        Integer currencyId = currencyNameToIdMap.get(currencyName);
        if (currencyId == null) {
            currencyId = 1; // استخدام قيمة افتراضية آمنة
        }

        currentSource = mRepository.getAccountsWithBalances(
                currencyId,
                filterId, // <-- تمرير firestoreId مباشرة
                search != null ? search : ""
        );

        accounts.addSource(currentSource, accounts::setValue);
    }
    public void refreshData() {
        // تغيير القيمة سيؤدي تلقائيًا إلى استدعاء updateDataSource()
        refreshTrigger.setValue(!Boolean.TRUE.equals(refreshTrigger.getValue()));
    }

    // --- Getters and Setters for UI ---
    public LiveData<List<AccountWithBalance>> getAccounts() { return accounts; }
    public LiveData<String> getCurrency() { return currentCurrencyName; }
    public void setCurrency(String currencyName) { this.currentCurrencyName.setValue(currencyName); }
    public LiveData<List<String>> getCurrenciesWithTransactions() { return currenciesWithTransactions; }

    // دالة واحدة فقط للفلتر تتعامل مع firestoreId
    public void setFilter(String firestoreId) {
        if (!Objects.equals(this.accountTypeFirestoreIdFilter.getValue(), firestoreId)) {
            this.accountTypeFirestoreIdFilter.setValue(firestoreId);
        }
    }

    public void setSearchQuery(String query) { this.searchQuery.setValue(query); }
    public void deleteAccount(Account account) { mRepository.deleteAccount(account); }
    public void updateAccount(Account account) { mRepository.updateAccount(account); }
}