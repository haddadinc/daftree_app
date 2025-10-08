package com.hpp.daftree.adapters;

import android.content.Context;
import android.text.Html;
import android.util.TypedValue;
import android.view.LayoutInflater;
import android.view.ViewGroup;
import androidx.annotation.NonNull;
import androidx.core.content.ContextCompat;
import androidx.recyclerview.widget.DiffUtil;
import androidx.recyclerview.widget.ListAdapter;
import androidx.recyclerview.widget.RecyclerView;

import com.hpp.daftree.MyApplication;
import com.hpp.daftree.R;
import com.hpp.daftree.TransactionItem;
import com.hpp.daftree.databinding.ItemTransactionHistoryBinding;
import com.hpp.daftree.database.Transaction;

import java.text.NumberFormat;
import java.text.SimpleDateFormat;
import java.util.Locale;

public class TransactionHistoryAdapter extends ListAdapter<TransactionItem, TransactionHistoryAdapter.TransactionViewHolder> {

    public interface OnItemInteractionListener {
        void onItemLongClick(TransactionItem transactionItem);
    }

    private final OnItemInteractionListener listener;
    private final Context context;

    public TransactionHistoryAdapter(Context context, OnItemInteractionListener listener) {
        super(DIFF_CALLBACK);
        this.context = context;
        this.listener = listener;
    }

    private static final DiffUtil.ItemCallback<TransactionItem> DIFF_CALLBACK = new DiffUtil.ItemCallback<TransactionItem>() {
        @Override
        public boolean areItemsTheSame(@NonNull TransactionItem oldItem, @NonNull TransactionItem newItem) {
            return oldItem.getTransaction().getId() == newItem.getTransaction().getId();
        }

        @Override
        public boolean areContentsTheSame(@NonNull TransactionItem oldItem, @NonNull TransactionItem newItem) {
            return oldItem.getBalanceAfter() == newItem.getBalanceAfter() &&
                    oldItem.getTransaction().getAmount() == newItem.getTransaction().getAmount() &&
                    oldItem.getTransaction().getDetails().equals(newItem.getTransaction().getDetails());

        }
    };

    @NonNull
    @Override
    public TransactionViewHolder onCreateViewHolder(@NonNull ViewGroup parent, int viewType) {
        ItemTransactionHistoryBinding binding = ItemTransactionHistoryBinding.inflate(LayoutInflater.from(parent.getContext()), parent, false);
        return new TransactionViewHolder(binding);
    }


    @Override
    public void onBindViewHolder(@NonNull TransactionViewHolder holder, int position) {
        TransactionItem transactionItem = getItem(position);
        holder.bind(transactionItem, position);
        MyApplication.applyGlobalTextWatcher(holder.itemView);
        holder.itemView.setOnLongClickListener(v -> {
            if (listener != null) {
                listener.onItemLongClick(transactionItem);
            }
            return true;
        });
    }

    class TransactionViewHolder extends RecyclerView.ViewHolder {
        private final ItemTransactionHistoryBinding binding;

        public TransactionViewHolder(ItemTransactionHistoryBinding binding) {
            super(binding.getRoot());
            this.binding = binding;
        }

        void bind(TransactionItem item, int position) {
              if (position % 2 == 0) {
                // الصفوف الزوجية
                itemView.setBackgroundColor(ContextCompat.getColor(context, R.color.striped_row_background));
            } else {
                // الصفوف الفردية، نستخدم لون السطح الافتراضي للثيم
                TypedValue typedValue = new TypedValue();
                context.getTheme().resolveAttribute(com.google.android.material.R.attr.colorSurface, typedValue, true);
                itemView.setBackgroundColor(typedValue.data);
            }
            Transaction transaction = item.getTransaction();

            // **المنطق الجديد: دمج نوع الفاتورة مع التفاصيل**
            if (transaction.getBillType() != null && !transaction.getBillType().isEmpty()) {
                String combinedDetails = "<b>" + transaction.getBillType() + ":</b> " + transaction.getDetails();
                binding.detailsTextView.setText(Html.fromHtml(combinedDetails));
                // يمكنك إضافة أيقونة مميزة للفواتير هنا
                // binding.invoiceIcon.setVisibility(View.VISIBLE);
            } else {
                binding.detailsTextView.setText(transaction.getDetails());
                // binding.invoiceIcon.setVisibility(View.GONE);
            }
            NumberFormat numberFormat = NumberFormat.getNumberInstance(Locale.US);

            binding.dateTextView.setText(new SimpleDateFormat("yyyy-MM-dd", Locale.US).format(transaction.getTimestamp()));
            binding.timeTextView.setText(new SimpleDateFormat("HH:mm", Locale.US).format(transaction.getTimestamp()));
            binding.detailsTextView.setText(transaction.getDetails());
            binding.amountTextView.setText(numberFormat.format(transaction.getAmount()));

            // عرض الرصيد التراكمي المحسوب مسبقًا
            binding.balanceTextView.setText(numberFormat.format(item.getBalanceAfter()));

            if (transaction.getType() == 1) { // مدين (له)
                binding.arrowImageView.setImageResource(R.drawable.ic_arrow_down_red1);
                binding.amountTextView.setTextColor(ContextCompat.getColor(context, R.color.red));
            } else { // دائن (عليه)
                binding.arrowImageView.setImageResource(R.drawable.ic_arrow_up_green1);
                binding.amountTextView.setTextColor(ContextCompat.getColor(context, R.color.green));
            }
        }
    }
}