package com.jihed.comptacore.ui.transactions;

import android.view.LayoutInflater;
import android.view.ViewGroup;

import androidx.annotation.NonNull;
import androidx.recyclerview.widget.DiffUtil;
import androidx.recyclerview.widget.ListAdapter;
import androidx.recyclerview.widget.RecyclerView;

import com.jihed.comptacore.R;
import com.jihed.comptacore.core.Constants;
import com.jihed.comptacore.core.Session;
import com.jihed.comptacore.databinding.ItemTransactionBinding;
import com.jihed.comptacore.model.FinTransaction;
import com.jihed.comptacore.util.DateUtils;
import com.jihed.comptacore.util.Money;

import java.util.Objects;

public class TransactionAdapter extends ListAdapter<FinTransaction, TransactionAdapter.VH> {

    public interface OnClick {
        void onClick(FinTransaction t);
    }

    private final OnClick listener;

    public TransactionAdapter(OnClick listener) {
        super(new DiffUtil.ItemCallback<FinTransaction>() {
            @Override
            public boolean areItemsTheSame(@NonNull FinTransaction a, @NonNull FinTransaction b) {
                return Objects.equals(a.id, b.id);
            }

            @Override
            public boolean areContentsTheSame(@NonNull FinTransaction a, @NonNull FinTransaction b) {
                return a.amountMinor == b.amountMinor
                        && Objects.equals(a.type, b.type)
                        && Objects.equals(a.date, b.date)
                        && Objects.equals(a.categoryName, b.categoryName)
                        && Objects.equals(a.description, b.description)
                        && Objects.equals(a.contactName, b.contactName)
                        && Objects.equals(a.createdByName, b.createdByName);
            }
        });
        this.listener = listener;
    }

    @NonNull
    @Override
    public VH onCreateViewHolder(@NonNull ViewGroup parent, int viewType) {
        return new VH(ItemTransactionBinding.inflate(LayoutInflater.from(parent.getContext()), parent, false));
    }

    @Override
    public void onBindViewHolder(@NonNull VH h, int position) {
        final FinTransaction t = getItem(position);
        boolean income = Constants.TYPE_INCOME.equals(t.type);
        String title = t.categoryName != null && !t.categoryName.isEmpty() ? t.categoryName : "—";
        h.b.tvTitle.setText(title);

        StringBuilder sub = new StringBuilder(DateUtils.date(t.date));
        if (t.description != null && !t.description.isEmpty()) sub.append(" · ").append(t.description);
        else if (t.contactName != null && !t.contactName.isEmpty()) sub.append(" · ").append(t.contactName);
        h.b.tvSubtitle.setText(sub);

        String amount = Money.format(t.amountMinor, Session.get().currency());
        h.b.tvAmount.setText((income ? "+ " : "− ") + amount);
        h.b.tvAmount.setTextColor(h.b.getRoot().getContext().getColor(income ? R.color.income : R.color.expense));
        h.b.ivType.setImageResource(income ? R.drawable.ic_arrow_down : R.drawable.ic_arrow_up);
        h.b.ivType.setColorFilter(h.b.getRoot().getContext().getColor(income ? R.color.income : R.color.expense));
        h.b.getRoot().setOnClickListener(v -> {
            if (listener != null) listener.onClick(t);
        });
    }

    static class VH extends RecyclerView.ViewHolder {
        final ItemTransactionBinding b;

        VH(ItemTransactionBinding b) {
            super(b.getRoot());
            this.b = b;
        }
    }
}
