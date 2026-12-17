package com.jihed.comptacore.ui.dashboard;

import android.content.Intent;
import android.graphics.Color;
import android.os.Bundle;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.fragment.app.Fragment;
import androidx.lifecycle.ViewModelProvider;
import androidx.recyclerview.widget.LinearLayoutManager;

import com.github.mikephil.charting.components.Legend;
import com.github.mikephil.charting.components.XAxis;
import com.github.mikephil.charting.data.BarData;
import com.github.mikephil.charting.data.BarDataSet;
import com.github.mikephil.charting.data.BarEntry;
import com.github.mikephil.charting.data.PieData;
import com.github.mikephil.charting.data.PieDataSet;
import com.github.mikephil.charting.data.PieEntry;
import com.github.mikephil.charting.formatter.IndexAxisValueFormatter;
import com.github.mikephil.charting.formatter.ValueFormatter;
import com.jihed.comptacore.R;
import com.jihed.comptacore.core.Constants;
import com.jihed.comptacore.core.Session;
import com.jihed.comptacore.databinding.FragmentDashboardBinding;
import com.jihed.comptacore.model.Company;
import com.jihed.comptacore.model.FinTransaction;
import com.jihed.comptacore.model.Invoice;
import com.jihed.comptacore.model.Stats;
import com.jihed.comptacore.ui.Labels;
import com.jihed.comptacore.ui.main.MainActivity;
import com.jihed.comptacore.ui.main.MainViewModel;
import com.jihed.comptacore.ui.transactions.TransactionAdapter;
import com.jihed.comptacore.ui.transactions.TransactionEditActivity;
import com.jihed.comptacore.util.DateUtils;
import com.jihed.comptacore.util.InvoiceUtil;
import com.jihed.comptacore.util.Money;

import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.Collections;
import java.util.Date;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

/** F5 : tableau de bord (solde, totaux, factures à encaisser / à payer, graphique mensuel, répartition par catégorie). */
public class DashboardFragment extends Fragment {

    private FragmentDashboardBinding b;
    private Stats stats;
    private List<FinTransaction> recent = new ArrayList<>();
    private List<Invoice> invoices = new ArrayList<>();
    private TransactionAdapter adapter;

    @Nullable
    @Override
    public View onCreateView(@NonNull LayoutInflater inflater, @Nullable ViewGroup container, @Nullable Bundle state) {
        b = FragmentDashboardBinding.inflate(inflater, container, false);
        return b.getRoot();
    }

    @Override
    public void onViewCreated(@NonNull View view, @Nullable Bundle state) {
        super.onViewCreated(view, state);
        MainViewModel vm = new ViewModelProvider(requireActivity()).get(MainViewModel.class);

        adapter = new TransactionAdapter(t -> startActivity(new Intent(requireContext(), TransactionEditActivity.class)
                .putExtra(TransactionEditActivity.EXTRA_ID, t.id)));
        b.rvRecent.setLayoutManager(new LinearLayoutManager(requireContext()));
        b.rvRecent.setNestedScrollingEnabled(false);
        b.rvRecent.setAdapter(adapter);
        b.btnSeeAll.setOnClickListener(v -> ((MainActivity) requireActivity()).selectTab(R.id.navTransactions));

        styleBarChart();
        stylePieChart();

        Session.get().companyLive().observe(getViewLifecycleOwner(), c -> render());
        Session.get().memberLive().observe(getViewLifecycleOwner(), m -> render());
        vm.stats.observe(getViewLifecycleOwner(), r -> {
            if (r != null && r.isOk()) {
                stats = r.data;
                render();
            }
        });
        vm.recent.observe(getViewLifecycleOwner(), r -> {
            if (r != null && r.isOk()) {
                recent = r.data;
                render();
            }
        });
        vm.invoices.observe(getViewLifecycleOwner(), r -> {
            if (r != null && r.isOk()) {
                invoices = r.data;
                render();
            }
        });
    }

    @Override
    public void onDestroyView() {
        super.onDestroyView();
        b = null;
    }

    // ---------------------------------------------------------------- calculs et affichage

    private void render() {
        if (b == null) return;
        Session s = Session.get();
        Company company = s.company();
        final String cur = s.currency();

        b.tvCompany.setText(company == null || company.name == null ? "" : company.name);
        b.tvRole.setText(Labels.role(s.role()));

        // Solde = solde d'ouverture + recettes cumulées - dépenses cumulées (totaux tenus à jour par les batchs).
        long opening = company == null ? 0 : company.openingBalanceMinor;
        long totalIn = stats == null ? 0 : stats.incomeMinor;
        long totalOut = stats == null ? 0 : stats.expenseMinor;
        long balance = opening + totalIn - totalOut;
        b.tvBalance.setText(Money.format(balance, cur));
        b.tvBalance.setTextColor(requireContext().getColor(balance < 0 ? R.color.expense : R.color.on_primary_container));
        b.tvTotalIn.setText(Money.format(totalIn, cur));
        b.tvTotalOut.setText(Money.format(totalOut, cur));

        // Mois courant et six derniers mois.
        int nowKey = DateUtils.monthKey(new Date());
        long[] inc = new long[6];
        long[] exp = new long[6];
        Map<String, Long> byCategory = new HashMap<>();
        long monthIn = 0;
        long monthOut = 0;
        for (FinTransaction t : recent) {
            if (t.date == null) continue;
            int idx = DateUtils.monthKey(t.date.toDate()) - (nowKey - 5);
            if (idx < 0 || idx > 5) continue;
            boolean income = Constants.TYPE_INCOME.equals(t.type);
            if (income) inc[idx] += t.amountMinor;
            else exp[idx] += t.amountMinor;
            if (idx == 5) {
                if (income) {
                    monthIn += t.amountMinor;
                } else {
                    monthOut += t.amountMinor;
                    String key = t.categoryName == null || t.categoryName.isEmpty() ? "—" : t.categoryName;
                    Long old = byCategory.get(key);
                    byCategory.put(key, (old == null ? 0L : old) + t.amountMinor);
                }
            }
        }
        b.tvMonthIn.setText(Money.format(monthIn, cur));
        b.tvMonthOut.setText(Money.format(monthOut, cur));
        long net = monthIn - monthOut;
        b.tvMonthNet.setText(Money.format(net, cur));
        b.tvMonthNet.setTextColor(requireContext().getColor(net < 0 ? R.color.expense : R.color.income));
        b.tvMonthTitle.setText(getString(R.string.dash_this_month, DateUtils.monthLong(new Date())));
        b.tvLimitNote.setVisibility(recent.size() >= Constants.DASH_TX_LIMIT ? View.VISIBLE : View.GONE);

        // Factures.
        long receivable = 0;
        long payable = 0;
        long overdueSum = 0;
        int overdueCount = 0;
        for (Invoice inv : invoices) {
            if (!Constants.INV_PENDING.equals(inv.status)) continue;
            if (Constants.CONTACT_CLIENT.equals(inv.contactType)) receivable += inv.amountMinor;
            else payable += inv.amountMinor;
            if (Constants.INV_OVERDUE.equals(InvoiceUtil.effectiveStatus(inv))) {
                overdueCount++;
                overdueSum += inv.amountMinor;
            }
        }
        b.tvReceivable.setText(Money.format(receivable, cur));
        b.tvPayable.setText(Money.format(payable, cur));
        b.tvOverdue.setText(Money.format(overdueSum, cur));
        b.tvOverdueCount.setText(getResources().getQuantityString(R.plurals.invoice_count, overdueCount, overdueCount));

        // Dernières opérations.
        adapter.submitList(new ArrayList<>(recent.subList(0, Math.min(5, recent.size()))));
        b.tvRecentEmpty.setVisibility(recent.isEmpty() ? View.VISIBLE : View.GONE);
        b.btnSeeAll.setVisibility(recent.isEmpty() ? View.GONE : View.VISIBLE);

        showBars(inc, exp, cur, nowKey);
        showPie(byCategory, monthOut, cur);
    }

    private static float toMajor(long minor, int decimals) {
        return BigDecimal.valueOf(minor, decimals).floatValue();
    }

    // ---------------------------------------------------------------- graphiques

    private void styleBarChart() {
        int text = requireContext().getColor(R.color.on_surface_variant);
        b.chartBars.getDescription().setEnabled(false);
        b.chartBars.getAxisRight().setEnabled(false);
        b.chartBars.setScaleEnabled(false);
        b.chartBars.setPinchZoom(false);
        b.chartBars.setDoubleTapToZoomEnabled(false);
        b.chartBars.setNoDataText(getString(R.string.dash_no_data));
        b.chartBars.setExtraBottomOffset(6f);
        b.chartBars.getLegend().setTextColor(text);
        b.chartBars.getLegend().setHorizontalAlignment(Legend.LegendHorizontalAlignment.CENTER);

        XAxis x = b.chartBars.getXAxis();
        x.setPosition(XAxis.XAxisPosition.BOTTOM);
        x.setDrawGridLines(false);
        x.setGranularity(1f);
        x.setCenterAxisLabels(true);
        x.setTextColor(text);

        b.chartBars.getAxisLeft().setAxisMinimum(0f);
        b.chartBars.getAxisLeft().setTextColor(text);
        b.chartBars.getAxisLeft().setGridColor(requireContext().getColor(R.color.outline_variant));
        b.chartBars.getAxisLeft().setValueFormatter(new ValueFormatter() {
            @Override
            public String getFormattedValue(float v) {
                if (v >= 1_000_000f) return String.format(Locale.FRANCE, "%.1f M", v / 1_000_000f);
                if (v >= 1_000f) return String.format(Locale.FRANCE, "%.0f k", v / 1_000f);
                return String.format(Locale.FRANCE, "%.0f", v);
            }
        });
    }

    private void showBars(long[] inc, long[] exp, String currency, int nowKey) {
        int d = Money.decimals(currency);
        List<BarEntry> in = new ArrayList<>();
        List<BarEntry> out = new ArrayList<>();
        List<String> labels = new ArrayList<>();
        boolean any = false;
        for (int i = 0; i < 6; i++) {
            in.add(new BarEntry(i, toMajor(inc[i], d)));
            out.add(new BarEntry(i, toMajor(exp[i], d)));
            if (inc[i] != 0 || exp[i] != 0) any = true;
            // Libellé du mois i : (mois courant - (5 - i)).
            labels.add(DateUtils.monthShort(DateUtils.startOfMonth(i - 5)));
        }
        if (!any) {
            b.chartBars.clear();
            b.chartBars.invalidate();
            return;
        }
        BarDataSet sIn = new BarDataSet(in, getString(R.string.dash_income));
        sIn.setColor(requireContext().getColor(R.color.income));
        sIn.setDrawValues(false);
        BarDataSet sOut = new BarDataSet(out, getString(R.string.dash_expense));
        sOut.setColor(requireContext().getColor(R.color.expense));
        sOut.setDrawValues(false);
        BarData data = new BarData(sIn, sOut);
        data.setBarWidth(0.35f);
        b.chartBars.setData(data);
        XAxis x = b.chartBars.getXAxis();
        x.setValueFormatter(new IndexAxisValueFormatter(labels));
        x.setAxisMinimum(0f);
        x.setAxisMaximum(6f);
        x.setLabelCount(6, false);
        b.chartBars.groupBars(0f, 0.2f, 0.05f);
        b.chartBars.invalidate();
    }

    private void stylePieChart() {
        b.chartPie.getDescription().setEnabled(false);
        b.chartPie.setDrawEntryLabels(false);
        b.chartPie.setUsePercentValues(true);
        b.chartPie.setHoleRadius(52f);
        b.chartPie.setTransparentCircleRadius(56f);
        b.chartPie.setRotationEnabled(false);
        b.chartPie.setCenterTextSize(13f);
        b.chartPie.setCenterTextColor(requireContext().getColor(R.color.on_surface));
        Legend l = b.chartPie.getLegend();
        l.setWordWrapEnabled(true);
        l.setTextColor(requireContext().getColor(R.color.on_surface_variant));
        l.setHorizontalAlignment(Legend.LegendHorizontalAlignment.CENTER);
    }

    private void showPie(Map<String, Long> byCategory, long total, String currency) {
        if (byCategory.isEmpty()) {
            b.chartPie.clear();
            b.chartPie.setVisibility(View.GONE);
            b.tvPieEmpty.setVisibility(View.VISIBLE);
            return;
        }
        b.chartPie.setVisibility(View.VISIBLE);
        b.tvPieEmpty.setVisibility(View.GONE);

        List<Map.Entry<String, Long>> sorted = new ArrayList<>(byCategory.entrySet());
        Collections.sort(sorted, (x, y) -> Long.compare(y.getValue(), x.getValue()));
        int d = Money.decimals(currency);
        List<PieEntry> entries = new ArrayList<>();
        long others = 0;
        for (int i = 0; i < sorted.size(); i++) {
            if (i < 5) entries.add(new PieEntry(toMajor(sorted.get(i).getValue(), d), sorted.get(i).getKey()));
            else others += sorted.get(i).getValue();
        }
        if (others > 0) entries.add(new PieEntry(toMajor(others, d), getString(R.string.dash_others)));

        PieDataSet set = new PieDataSet(entries, "");
        set.setColors(
                requireContext().getColor(R.color.chart_1), requireContext().getColor(R.color.chart_2),
                requireContext().getColor(R.color.chart_3), requireContext().getColor(R.color.chart_4),
                requireContext().getColor(R.color.chart_5), requireContext().getColor(R.color.chart_6));
        set.setSliceSpace(2f);
        PieData data = new PieData(set);
        data.setValueTextSize(11f);
        data.setValueTextColor(Color.WHITE);
        data.setValueFormatter(new ValueFormatter() {
            @Override
            public String getFormattedValue(float value) {
                return String.format(Locale.FRANCE, "%.0f %%", value);
            }
        });
        b.chartPie.setData(data);
        b.chartPie.setCenterText(Money.format(total, currency));
        b.chartPie.invalidate();
    }
}
