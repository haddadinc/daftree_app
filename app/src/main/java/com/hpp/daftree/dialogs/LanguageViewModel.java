package com.hpp.daftree.dialogs;

import androidx.lifecycle.LiveData;
import androidx.lifecycle.MutableLiveData;

public class LanguageViewModel extends androidx.lifecycle.ViewModel {
    private final MutableLiveData<String> selectedLanguage = new MutableLiveData<>();

    public LiveData<String> getSelectedLanguage() {
        return selectedLanguage;
    }

    public void setLanguage(String langCode) {
        selectedLanguage.setValue(langCode);
    }
}

