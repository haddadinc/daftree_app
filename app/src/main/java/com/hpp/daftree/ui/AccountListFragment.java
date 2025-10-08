package com.hpp.daftree.ui;

import android.os.Bundle;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.fragment.app.Fragment;
import androidx.lifecycle.ViewModelProvider;
import androidx.recyclerview.widget.LinearLayoutManager;
import androidx.recyclerview.widget.RecyclerView;

import com.hpp.daftree.adapters.AccountsAdapter;
import com.hpp.daftree.MainActivity;
import com.hpp.daftree.MainViewModel;
import com.hpp.daftree.databinding.FragmentAccountListBinding;

public class AccountListFragment extends Fragment {

    private static final String ARG_ACCOUNT_TYPE = "account_type";
    private FragmentAccountListBinding binding;
    private MainViewModel mainViewModel;
    private AccountsAdapter accountsAdapter;

    public static AccountListFragment newInstance(@Nullable String accountType) {
        AccountListFragment fragment = new AccountListFragment();
        Bundle args = new Bundle();
        args.putString(ARG_ACCOUNT_TYPE, accountType); // null يعني "كل الحسابات"
        fragment.setArguments(args);
        return fragment;
    }

    @Override
    public View onCreateView(@NonNull LayoutInflater inflater, ViewGroup container, Bundle savedInstanceState) {
        binding = FragmentAccountListBinding.inflate(inflater, container, false);
        return binding.getRoot();
    }

    @Override
    public void onViewCreated(@NonNull View view, @Nullable Bundle savedInstanceState) {
        super.onViewCreated(view, savedInstanceState);

        // **مهم:** استخدام ViewModel الخاص بالـ Activity لتبقى البيانات متزامنة
        mainViewModel = new ViewModelProvider(requireActivity()).get(MainViewModel.class);

        setupRecyclerView();

        String accountType = getArguments() != null ? getArguments().getString(ARG_ACCOUNT_TYPE) : null;
        mainViewModel.setFilter(accountType); // ضبط الفلتر لهذا الـ Fragment

        // هذا المراقب سيراقب الحسابات ويعرضها
        mainViewModel.getAccounts().observe(getViewLifecycleOwner(), accounts -> {
            if (accountsAdapter != null) {
                accountsAdapter.submitList(accounts);
            }
        });

        // **وهذا المراقب سيراقب العملة ويقوم بتحديث الـ Adapter بها**
        mainViewModel.getCurrency().observe(getViewLifecycleOwner(), currency -> {
            if (accountsAdapter != null) {
                accountsAdapter.setCurrency(currency);
            }
        });
    }

    private void setupRecyclerView() {
        // تمرير الـ Activity كـ Listener
        accountsAdapter = new AccountsAdapter((AccountsAdapter.OnAccountInteractionListener) requireActivity());
        binding.accountsRecyclerView.setLayoutManager(new LinearLayoutManager(getContext()));
        binding.accountsRecyclerView.setAdapter(accountsAdapter);

        // إضافة مستمع لمعرفة متى يبدأ وينتهي التمرير في RecyclerView
        binding.accountsRecyclerView.addOnScrollListener(new RecyclerView.OnScrollListener() {
            @Override
            public void onScrollStateChanged(@NonNull RecyclerView recyclerView, int newState) {
                super.onScrollStateChanged(recyclerView, newState);

                // إعلام MainActivity بحالة التمرير
                if (getActivity() instanceof MainActivity) {
                    MainActivity mainActivity = (MainActivity) getActivity();
                    if (newState == RecyclerView.SCROLL_STATE_DRAGGING) {
                        mainActivity.setRecyclerViewScrolling(true);
                    } else if (newState == RecyclerView.SCROLL_STATE_IDLE) {
                        mainActivity.setRecyclerViewScrolling(false);
                    }
                }
            }
        });
    }
}