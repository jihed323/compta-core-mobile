package com.jihed.comptacore.ui.invoices;

import android.view.LayoutInflater;
import android.view.ViewGroup;

import androidx.annotation.NonNull;
import androidx.recyclerview.widget.DiffUtil;
import androidx.recyclerview.widget.ListAdapter;
import androidx.recyclerview.widget.RecyclerView;

import com.jihed.comptacore.R;
import com.jihed.comptacore.core.Session;
import com.jihed.comptacore.databinding.ItemInvoiceBinding;
import com.jihed.comptacore.model.Invoice;
import com.jihed.comptacore.ui.Labels;
import com.jihed.comptacore.util.DateUtils;
import com.jihed.comptacore.util.InvoiceUtil;
import com.jihed.comptacore.util.Money;

import java.util.Objects;

public class InvoiceAdapter extends ListAdapter<Invoice, InvoiceAdapter.VH> {

    public interface OnClick {
        void onClick(Invoice inv);
    }

    private final OnClick listener;

    public InvoiceAdapter(OnClick listener) {
        super(new DiffUtil.ItemCallback<Invoice>() {
            @Override
            public boolean areItemsTheSame(@NonNull Invoice a, @NonNull Invoice b) {
                return Objects.equals(a.id, b.id);
            }

            @Override
            public boolean areContentsTheSame(@NonNull Invoice a, @NonNull Invoice b) {
                return a.amountMinor == b.amountMinor
                        && Objects.equals(a.number, b.number)
                        && Objects.equals(a.status, b.status)
                        && Objects.equals(a.contactName, b.contactName)
                        && Objects.equals(a.dueDate, b.dueDate)
                        && Objects.equals(a.issueDate, b.issueDate);
            }
        });
        this.listener = listener;
    }

    @NonNull
    @Override
    public VH onCreateViewHolder(@NonNull ViewGroup parent, int viewType) {
        return new VH(ItemInvoiceBinding.inflate(LayoutInflater.from(parent.getContext()), parent, false));
    }

    @Override
    public void onBindViewHolder(@NonNull VH h, int position) {
        final Invoice inv = getItem(position);
        String effective = InvoiceUtil.effectiveStatus(inv);
        h.b.tvNumber.setText(inv.number == null ? "—" : inv.number);
        String who = inv.contactName == null ? "—" : inv.contactName;
        h.b.tvContact.setText(who + " · " + h.b.getRoot().getContext().getString(Labels.contactType(inv.contactType)));
        h.b.tvDue.setText(h.b.getRoot().getContext().getString(R.string.invoice_due_on, DateUtils.date(inv.dueDate)));
        h.b.tvAmount.setText(Money.format(inv.amountMinor, Session.get().currency()));
        h.b.tvStatus.setText(InvoiceUtil.labelRes(effective));
        h.b.tvStatus.setTextColor(h.b.getRoot().getContext().getColor(InvoiceUtil.colorRes(effective)));
        h.b.getRoot().setOnClickListener(v -> {
            if (listener != null) listener.onClick(inv);
        });
    }

    static class VH extends RecyclerView.ViewHolder {
        final ItemInvoiceBinding b;

        VH(ItemInvoiceBinding b) {
            super(b.getRoot());
            this.b = b;
        }
    }
}
