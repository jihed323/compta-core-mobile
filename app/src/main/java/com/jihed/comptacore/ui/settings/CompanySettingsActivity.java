package com.jihed.comptacore.ui.settings;

import android.os.Bundle;
import android.view.View;

import androidx.annotation.Nullable;

import com.jihed.comptacore.R;
import com.jihed.comptacore.core.Session;
import com.jihed.comptacore.data.MemberRepository;
import com.jihed.comptacore.data.StatsRepository;
import com.jihed.comptacore.databinding.ActivityCompanySettingsBinding;
import com.jihed.comptacore.model.Company;
import com.jihed.comptacore.security.Permission;
import com.jihed.comptacore.ui.BaseActivity;
import com.jihed.comptacore.ui.Ui;
import com.jihed.comptacore.util.Money;
import com.jihed.comptacore.util.Net;

/** Informations de l'entreprise. La devise est figée à la création (elle change l'échelle de tous les montants). */
public class CompanySettingsActivity extends BaseActivity {

    private ActivityCompanySettingsBinding b;
    private final MemberRepository repo = new MemberRepository();

    @Override
    protected void onCreate(@Nullable Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        if (!ensureSession()) return;
        if (!Session.get().can(Permission.COMPANY_EDIT)) {
            toast(R.string.err_permission);
            finish();
            return;
        }
        b = ActivityCompanySettingsBinding.inflate(getLayoutInflater());
        setContentView(b.getRoot());
        setupToolbar(b.toolbar, true);

        Company c = Session.get().company();
        String cur = Session.get().currency();
        if (c != null) {
            b.etName.setText(c.name);
            b.etAddress.setText(c.address);
            b.etPhone.setText(c.phone);
            b.etTaxId.setText(c.taxId);
            b.etOpening.setText(Money.plain(c.openingBalanceMinor, cur));
        }
        b.tilOpening.setSuffixText(cur);
        b.tvCurrency.setText(getString(R.string.company_currency_fixed, cur));

        b.btnSave.setOnClickListener(v -> save());
        boolean canRecalc = Session.get().can(Permission.STATS_RECALC);
        b.recalcGroup.setVisibility(canRecalc ? View.VISIBLE : View.GONE);
        b.btnRecalc.setOnClickListener(v -> {
            if (!Net.isOnline(this)) {
                toast(R.string.err_online_required);
                return;
            }
            Ui.confirm(this, R.string.recalc_title, R.string.recalc_message, R.string.recalc_confirm,
                    () -> Ui.writeOnline(this, new StatsRepository().recalculate(), () -> toast(R.string.recalc_done)));
        });
    }

    @Override
    protected void setBusy(boolean busy) {
        b.progress.setVisibility(busy ? View.VISIBLE : View.INVISIBLE);
        b.btnSave.setEnabled(!busy);
        b.btnRecalc.setEnabled(!busy);
    }

    private void save() {
        Ui.hideKeyboard(b.getRoot());
        b.tilName.setError(null);
        b.tilOpening.setError(null);
        String name = Ui.text(b.etName);
        if (name.length() < 2) {
            b.tilName.setError(getString(R.string.err_name_required));
            return;
        }
        long opening;
        String raw = Ui.text(b.etOpening);
        try {
            opening = raw.isEmpty() ? 0 : Money.parse(raw, Session.get().currency());
        } catch (NumberFormatException e) {
            b.tilOpening.setError(getString(R.string.err_amount_invalid));
            return;
        }
        Ui.write(this, repo.updateCompany(name, Ui.text(b.etAddress), Ui.text(b.etPhone), Ui.text(b.etTaxId), opening),
                this::finish);
    }
}
