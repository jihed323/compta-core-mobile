package com.jihed.comptacore.ui.invoices;

import android.content.Intent;
import android.os.Bundle;
import android.text.Editable;
import android.text.TextWatcher;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.fragment.app.Fragment;
import androidx.lifecycle.ViewModelProvider;
import androidx.recyclerview.widget.LinearLayoutManager;

import com.jihed.comptacore.R;
import com.jihed.comptacore.core.Constants;
import com.jihed.comptacore.core.Session;
import com.jihed.comptacore.databinding.FragmentInvoicesBinding;
import com.jihed.comptacore.model.Invoice;
import com.jihed.comptacore.security.Permission;
import com.jihed.comptacore.ui.Ui;
import com.jihed.comptacore.ui.main.MainViewModel;
import com.jihed.comptacore.util.InvoiceUtil;
import com.jihed.comptacore.util.Money;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

/** F3 : liste des factures, filtrée par statut (en attente, en retard, payées) avec recherche. */
public class InvoicesFragment extends Fragment {

    private FragmentInvoicesBinding b;
    private InvoiceAdapter adapter;
    private List<Invoice> all = new ArrayList<>();
    private String statusFilter = null; // null = toutes
    private String query = "";
    private String errorText = null;

    @Nullable
    @Override
    public View onCreateView(@NonNull LayoutInflater inflater, @Nullable ViewGroup container, @Nullable Bundle state) {
        b = FragmentInvoicesBinding.inflate(inflater, container, false);
        return b.getRoot();
    }

    @Override
    public void onViewCreated(@NonNull View view, @Nullable Bundle state) {
        super.onViewCreated(view, state);
        MainViewModel vm = new ViewModelProvider(requireActivity()).get(MainViewModel.class);

        adapter = new InvoiceAdapter(inv -> startActivity(new Intent(requireContext(), InvoiceDetailActivity.class)
                .putExtra(InvoiceDetailActivity.EXTRA_ID, inv.id)));
        b.rvInvoices.setLayoutManager(new LinearLayoutManager(requireContext()));
        b.rvInvoices.setAdapter(adapter);

        b.fabAdd.setOnClickListener(v -> startActivity(new Intent(requireContext(), InvoiceEditActivity.class)));
        b.etSearch.addTextChangedListener(new TextWatcher() {
            @Override
            public void beforeTextChanged(CharSequence s, int st, int c, int a) {
            }

            @Override
            public void onTextChanged(CharSequence s, int st, int bf, int c) {
                query = s.toString().trim().toLowerCase(Locale.ROOT);
                applyFilter();
            }

            @Override
            public void afterTextChanged(Editable s) {
            }
        });
        b.chipGroupStatus.setOnCheckedStateChangeListener((group, ids) -> {
            int id = ids.isEmpty() ? R.id.chipAll : ids.get(0);
            if (id == R.id.chipPending) statusFilter = Constants.INV_PENDING;
            else if (id == R.id.chipOverdue) statusFilter = Constants.INV_OVERDUE;
            else if (id == R.id.chipPaid) statusFilter = Constants.INV_PAID;
            else statusFilter = null;
            applyFilter();
        });

        vm.invoices.observe(getViewLifecycleOwner(), r -> {
            if (r == null) return;
            if (r.isOk()) {
                errorText = null;
                all = r.data;
            } else {
                errorText = Ui.errorText(requireContext(), r.error);
            }
            applyFilter();
        });
        Session.get().memberLive().observe(getViewLifecycleOwner(), m ->
                b.fabAdd.setVisibility(Session.get().can(Permission.INVOICE_CREATE) ? View.VISIBLE : View.GONE));
    }

    @Override
    public void onDestroyView() {
        super.onDestroyView();
        b = null;
    }

    private void applyFilter() {
        if (b == null) return;
        List<Invoice> out = new ArrayList<>();
        long total = 0;
        for (Invoice inv : all) {
            String eff = InvoiceUtil.effectiveStatus(inv);
            if (statusFilter != null) {
                if (Constants.INV_PENDING.equals(statusFilter)) {
                    // « En attente » = à traiter : en attente ou en retard.
                    if (!Constants.INV_PENDING.equals(eff) && !Constants.INV_OVERDUE.equals(eff)) continue;
                } else if (!statusFilter.equals(eff)) {
                    continue;
                }
            }
            if (!query.isEmpty()) {
                String hay = ((inv.number == null ? "" : inv.number) + " "
                        + (inv.contactName == null ? "" : inv.contactName)).toLowerCase(Locale.ROOT);
                if (!hay.contains(query)) continue;
            }
            out.add(inv);
            if (!Constants.INV_CANCELLED.equals(inv.status)) total += inv.amountMinor;
        }
        adapter.submitList(out);
        b.tvSummary.setText(getString(R.string.invoice_summary,
                getResources().getQuantityString(R.plurals.invoice_count, out.size(), out.size()),
                Money.format(total, Session.get().currency())));
        b.tvEmpty.setVisibility(out.isEmpty() ? View.VISIBLE : View.GONE);
        b.tvEmpty.setText(errorText != null ? errorText : getString(R.string.invoice_empty));
    }
}
