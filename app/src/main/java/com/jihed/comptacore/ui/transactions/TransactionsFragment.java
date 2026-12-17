package com.jihed.comptacore.ui.transactions;

import android.content.Intent;
import android.net.Uri;
import android.os.Bundle;
import android.text.Editable;
import android.text.TextWatcher;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.core.content.FileProvider;
import androidx.core.util.Pair;
import androidx.fragment.app.Fragment;
import androidx.lifecycle.LiveData;
import androidx.lifecycle.Observer;
import androidx.lifecycle.ViewModelProvider;
import androidx.recyclerview.widget.LinearLayoutManager;

import com.google.android.material.datepicker.MaterialDatePicker;
import com.google.android.material.dialog.MaterialAlertDialogBuilder;
import com.jihed.comptacore.R;
import com.jihed.comptacore.core.Constants;
import com.jihed.comptacore.core.Session;
import com.jihed.comptacore.data.AuditWriter;
import com.jihed.comptacore.data.Resource;
import com.jihed.comptacore.data.TransactionRepository;
import com.jihed.comptacore.databinding.FragmentTransactionsBinding;
import com.jihed.comptacore.model.Category;
import com.jihed.comptacore.model.FinTransaction;
import com.jihed.comptacore.security.Permission;
import com.jihed.comptacore.ui.Ui;
import com.jihed.comptacore.ui.main.MainViewModel;
import com.jihed.comptacore.util.Csv;
import com.jihed.comptacore.util.DateUtils;
import com.jihed.comptacore.util.Money;

import java.io.File;
import java.io.FileOutputStream;
import java.io.IOException;
import java.io.OutputStreamWriter;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Date;
import java.util.List;
import java.util.Locale;

/** F2 + F7 : liste des transactions avec recherche, filtres (période, catégorie, type) et export CSV. */
public class TransactionsFragment extends Fragment {

    private FragmentTransactionsBinding b;
    private final TransactionRepository repo = new TransactionRepository();
    private TransactionAdapter adapter;
    private MainViewModel vm;

    private LiveData<Resource<List<FinTransaction>>> source;
    private List<FinTransaction> raw = new ArrayList<>();
    private List<FinTransaction> filtered = new ArrayList<>();
    private List<Category> categories = new ArrayList<>();

    private Date from = DateUtils.startOfMonth(0);
    private Date to = null;
    private String periodLabel;
    private String typeFilter = null;
    private String categoryId = null;
    private String categoryLabel = null;
    private String query = "";
    private String errorText = null;

    private final Observer<Resource<List<FinTransaction>>> observer = r -> {
        if (r == null || b == null) return;
        if (!r.isOk()) {
            errorText = Ui.errorText(requireContext(), r.error);
        } else {
            errorText = null;
            raw = r.data;
        }
        applyFilter();
    };

    @Nullable
    @Override
    public View onCreateView(@NonNull LayoutInflater inflater, @Nullable ViewGroup container, @Nullable Bundle state) {
        b = FragmentTransactionsBinding.inflate(inflater, container, false);
        return b.getRoot();
    }

    @Override
    public void onViewCreated(@NonNull View view, @Nullable Bundle state) {
        super.onViewCreated(view, state);
        vm = new ViewModelProvider(requireActivity()).get(MainViewModel.class);
        if (periodLabel == null) periodLabel = getString(R.string.period_this_month);

        adapter = new TransactionAdapter(t -> startActivity(new Intent(requireContext(), TransactionEditActivity.class)
                .putExtra(TransactionEditActivity.EXTRA_ID, t.id)));
        b.rvTransactions.setLayoutManager(new LinearLayoutManager(requireContext()));
        b.rvTransactions.setAdapter(adapter);

        b.fabAdd.setOnClickListener(v -> startActivity(new Intent(requireContext(), TransactionEditActivity.class)));
        b.btnExport.setOnClickListener(v -> exportCsv());
        b.btnPeriod.setOnClickListener(v -> choosePeriod());
        b.btnCategory.setOnClickListener(v -> chooseCategory());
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
        b.chipGroupType.setOnCheckedStateChangeListener((group, ids) -> {
            int id = ids.isEmpty() ? R.id.chipAll : ids.get(0);
            if (id == R.id.chipIncome) typeFilter = Constants.TYPE_INCOME;
            else if (id == R.id.chipExpense) typeFilter = Constants.TYPE_EXPENSE;
            else typeFilter = null;
            applyFilter();
        });

        vm.categories.observe(getViewLifecycleOwner(), r -> {
            if (r != null && r.isOk()) categories = r.data;
        });
        Session.get().memberLive().observe(getViewLifecycleOwner(), m -> updatePermissions());
        updatePermissions();
        updateFilterButtons();
        loadPeriod();
    }

    @Override
    public void onDestroyView() {
        super.onDestroyView();
        if (source != null) source.removeObserver(observer);
        source = null;
        b = null;
    }

    private void updatePermissions() {
        if (b == null) return;
        Session s = Session.get();
        b.fabAdd.setVisibility(s.can(Permission.TRANSACTION_CREATE) ? View.VISIBLE : View.GONE);
        b.btnExport.setVisibility(s.can(Permission.EXPORT) ? View.VISIBLE : View.GONE);
    }

    // ---------------------------------------------------------------- période / catégorie

    private void loadPeriod() {
        if (source != null) source.removeObserver(observer);
        source = repo.live(from, to, Constants.TX_LIMIT);
        source.observe(getViewLifecycleOwner(), observer);
        updateFilterButtons();
    }

    private void updateFilterButtons() {
        b.btnPeriod.setText(periodLabel);
        b.btnCategory.setText(categoryLabel == null ? getString(R.string.filter_all_categories) : categoryLabel);
    }

    private void choosePeriod() {
        final String[] items = {
                getString(R.string.period_this_month), getString(R.string.period_last_month),
                getString(R.string.period_3_months), getString(R.string.period_this_year),
                getString(R.string.period_all), getString(R.string.period_custom)};
        new MaterialAlertDialogBuilder(requireContext())
                .setTitle(R.string.filter_period)
                .setItems(items, (d, which) -> {
                    switch (which) {
                        case 0:
                            from = DateUtils.startOfMonth(0);
                            to = null;
                            break;
                        case 1:
                            from = DateUtils.startOfMonth(-1);
                            to = DateUtils.startOfMonth(0);
                            break;
                        case 2:
                            from = DateUtils.startOfMonth(-2);
                            to = null;
                            break;
                        case 3:
                            from = DateUtils.startOfYear();
                            to = null;
                            break;
                        case 4:
                            from = null;
                            to = null;
                            break;
                        default:
                            pickCustomRange();
                            return;
                    }
                    periodLabel = items[which];
                    loadPeriod();
                })
                .show();
    }

    private void pickCustomRange() {
        MaterialDatePicker<Pair<Long, Long>> picker = MaterialDatePicker.Builder.dateRangePicker()
                .setTitleText(R.string.period_custom)
                .build();
        picker.addOnPositiveButtonClickListener(sel -> {
            Date start = DateUtils.utcPickerToLocal(sel.first);
            Date end = DateUtils.utcPickerToLocal(sel.second);
            from = start;
            to = DateUtils.addDays(end, 1); // borne supérieure exclue : on inclut le dernier jour
            periodLabel = DateUtils.date(start) + " – " + DateUtils.date(end);
            loadPeriod();
        });
        picker.show(getChildFragmentManager(), "range");
    }

    private void chooseCategory() {
        List<String> names = new ArrayList<>();
        names.add(getString(R.string.filter_all_categories));
        for (Category c : categories) names.add(c.name);
        new MaterialAlertDialogBuilder(requireContext())
                .setTitle(R.string.filter_category)
                .setItems(names.toArray(new String[0]), (d, which) -> {
                    if (which == 0) {
                        categoryId = null;
                        categoryLabel = null;
                    } else {
                        categoryId = categories.get(which - 1).id;
                        categoryLabel = categories.get(which - 1).name;
                    }
                    updateFilterButtons();
                    applyFilter();
                })
                .show();
    }

    // ---------------------------------------------------------------- filtrage et affichage

    private void applyFilter() {
        if (b == null) return;
        List<FinTransaction> out = new ArrayList<>();
        long in = 0;
        long ex = 0;
        for (FinTransaction t : raw) {
            if (typeFilter != null && !typeFilter.equals(t.type)) continue;
            if (categoryId != null && !categoryId.equals(t.categoryId)) continue;
            if (!query.isEmpty() && !matches(t)) continue;
            out.add(t);
            if (Constants.TYPE_INCOME.equals(t.type)) in += t.amountMinor;
            else ex += t.amountMinor;
        }
        filtered = out;
        adapter.submitList(out);

        String cur = Session.get().currency();
        b.tvSumIncome.setText(Money.format(in, cur));
        b.tvSumExpense.setText(Money.format(ex, cur));
        b.tvSumNet.setText(Money.format(in - ex, cur));
        b.tvSumNet.setTextColor(requireContext().getColor(in - ex < 0 ? R.color.expense : R.color.income));

        boolean empty = out.isEmpty();
        b.tvEmpty.setVisibility(empty ? View.VISIBLE : View.GONE);
        b.tvEmpty.setText(errorText != null ? errorText : getString(R.string.tx_empty));
        b.tvLimitNote.setVisibility(raw.size() >= Constants.TX_LIMIT ? View.VISIBLE : View.GONE);
    }

    private boolean matches(FinTransaction t) {
        String hay = ((t.categoryName == null ? "" : t.categoryName) + " "
                + (t.description == null ? "" : t.description) + " "
                + (t.contactName == null ? "" : t.contactName) + " "
                + (t.createdByName == null ? "" : t.createdByName) + " "
                + Money.plain(t.amountMinor, Session.get().currency())).toLowerCase(Locale.ROOT);
        return hay.contains(query);
    }

    // ---------------------------------------------------------------- export CSV

    /** Exporte la liste filtrée (ce que l'on voit à l'écran) en CSV compatible Excel français. */
    private void exportCsv() {
        if (filtered.isEmpty()) {
            Ui.hideKeyboard(b.getRoot());
            com.google.android.material.snackbar.Snackbar.make(b.getRoot(), R.string.export_empty,
                    com.google.android.material.snackbar.Snackbar.LENGTH_SHORT).show();
            return;
        }
        String cur = Session.get().currency();
        StringBuilder sb = new StringBuilder("﻿"); // BOM UTF-8 : Excel reconnaît les accents
        Csv.appendRow(sb, Arrays.asList("Date", "Type", "Catégorie", "Description", "Tiers", "Montant (" + cur + ")",
                "Saisi par"));
        for (FinTransaction t : filtered) {
            boolean income = Constants.TYPE_INCOME.equals(t.type);
            Csv.appendRow(sb, Arrays.asList(
                    DateUtils.date(t.date),
                    income ? "Recette" : "Dépense",
                    t.categoryName,
                    t.description,
                    t.contactName,
                    (income ? "" : "-") + Money.csv(t.amountMinor, cur),
                    t.createdByName));
        }
        try {
            File dir = new File(requireContext().getCacheDir(), "exports");
            if (!dir.exists() && !dir.mkdirs()) throw new IOException("dossier");
            File file = new File(dir, "transactions_" + DateUtils.fileStamp() + ".csv");
            try (OutputStreamWriter w = new OutputStreamWriter(new FileOutputStream(file), StandardCharsets.UTF_8)) {
                w.write(sb.toString());
            }
            Uri uri = FileProvider.getUriForFile(requireContext(),
                    requireContext().getPackageName() + ".fileprovider", file);
            Intent send = new Intent(Intent.ACTION_SEND);
            send.setType("text/csv");
            send.putExtra(Intent.EXTRA_STREAM, uri);
            send.putExtra(Intent.EXTRA_SUBJECT, getString(R.string.export_subject, periodLabel));
            send.addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION);
            startActivity(Intent.createChooser(send, getString(R.string.export_share)));
            AuditWriter.logNow(Session.get().companyId(), Constants.A_EXPORT, Constants.E_TRANSACTION, "-",
                    "Export CSV : " + filtered.size() + " opérations (" + periodLabel + ")");
        } catch (IOException | IllegalArgumentException e) {
            com.google.android.material.snackbar.Snackbar.make(b.getRoot(), R.string.err_generic,
                    com.google.android.material.snackbar.Snackbar.LENGTH_LONG).show();
        }
    }
}
