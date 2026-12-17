package com.jihed.comptacore.ui.invoices;

import android.content.Intent;
import android.net.Uri;
import android.os.Bundle;
import android.view.View;

import androidx.annotation.Nullable;

import com.google.android.material.datepicker.MaterialDatePicker;
import com.jihed.comptacore.R;
import com.jihed.comptacore.core.Constants;
import com.jihed.comptacore.core.Session;
import com.jihed.comptacore.data.InvoiceRepository;
import com.jihed.comptacore.databinding.ActivityInvoiceDetailBinding;
import com.jihed.comptacore.model.Invoice;
import com.jihed.comptacore.security.Permission;
import com.jihed.comptacore.security.Role;
import com.jihed.comptacore.ui.BaseActivity;
import com.jihed.comptacore.ui.Labels;
import com.jihed.comptacore.ui.Ui;
import com.jihed.comptacore.util.DateUtils;
import com.jihed.comptacore.util.InvoiceUtil;
import com.jihed.comptacore.util.Money;

import java.util.Date;

/** F3 : détail d'une facture et actions (payer, annuler le paiement, annuler, modifier, supprimer). */
public class InvoiceDetailActivity extends BaseActivity {
    public static final String EXTRA_ID = "id";

    private ActivityInvoiceDetailBinding b;
    private final InvoiceRepository repo = new InvoiceRepository();
    private Invoice inv;

    @Override
    protected void onCreate(@Nullable Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        if (!ensureSession()) return;
        b = ActivityInvoiceDetailBinding.inflate(getLayoutInflater());
        setContentView(b.getRoot());
        setupToolbar(b.toolbar, true);

        String id = getIntent().getStringExtra(EXTRA_ID);
        if (id == null) {
            finish();
            return;
        }
        repo.liveOne(id).observe(this, r -> {
            if (r == null || !r.isOk()) return;
            if (r.data == null) {
                if (!r.fromCache) {
                    // supprimée sur un autre appareil
                    toast(R.string.err_not_found);
                    finish();
                }
                return;
            }
            inv = r.data;
            render();
        });

        b.btnPay.setOnClickListener(v -> askPaymentDate());
        b.btnUnpay.setOnClickListener(v -> Ui.confirm(this, R.string.invoice_unpay_title, R.string.invoice_unpay_message,
                R.string.invoice_unpay_confirm, () -> Ui.write(this, repo.markUnpaid(inv), () -> {})));
        b.btnCancelInvoice.setOnClickListener(v -> Ui.confirm(this, R.string.invoice_cancel_title,
                R.string.invoice_cancel_message, R.string.invoice_cancel_confirm,
                () -> Ui.write(this, repo.cancel(inv), () -> {})));
        b.btnEdit.setOnClickListener(v -> startActivity(new Intent(this, InvoiceEditActivity.class)
                .putExtra(InvoiceEditActivity.EXTRA_ID, inv.id)));
        b.btnDelete.setOnClickListener(v -> Ui.confirm(this, R.string.invoice_delete_title,
                R.string.invoice_delete_message, R.string.action_delete,
                () -> Ui.write(this, repo.delete(inv), this::finish)));
        b.btnImage.setOnClickListener(v -> {
            if (inv != null && inv.imageUrl != null) {
                startActivity(new Intent(Intent.ACTION_VIEW, Uri.parse(inv.imageUrl)));
            }
        });
    }

    @Override
    protected void setBusy(boolean busy) {
        b.progress.setVisibility(busy ? View.VISIBLE : View.INVISIBLE);
        b.btnPay.setEnabled(!busy);
        b.btnUnpay.setEnabled(!busy);
        b.btnCancelInvoice.setEnabled(!busy);
        b.btnEdit.setEnabled(!busy);
        b.btnDelete.setEnabled(!busy);
    }

    private void render() {
        Session s = Session.get();
        String cur = s.currency();
        String eff = InvoiceUtil.effectiveStatus(inv);
        boolean client = InvoiceUtil.isClient(inv);

        b.toolbar.setTitle(inv.number == null ? getString(R.string.invoice_title) : inv.number);
        b.tvNumber.setText(inv.number == null ? "—" : inv.number);
        b.tvStatus.setText(InvoiceUtil.labelRes(eff));
        b.tvStatus.setTextColor(getColor(InvoiceUtil.colorRes(eff)));
        b.tvContact.setText((inv.contactName == null ? "—" : inv.contactName) + " · "
                + getString(Labels.contactType(inv.contactType)));
        b.tvAmount.setText(Money.format(inv.amountMinor, cur));
        b.tvDirection.setText(client ? R.string.invoice_to_collect : R.string.invoice_to_pay);
        b.tvIssue.setText(DateUtils.date(inv.issueDate));
        b.tvDue.setText(DateUtils.date(inv.dueDate));
        b.paidRow.setVisibility(inv.paidAt != null ? View.VISIBLE : View.GONE);
        b.tvPaid.setText(DateUtils.date(inv.paidAt));
        boolean hasNotes = inv.notes != null && !inv.notes.isEmpty();
        b.notesGroup.setVisibility(hasNotes ? View.VISIBLE : View.GONE);
        b.tvNotes.setText(inv.notes);
        b.tvCreatedBy.setText(getString(R.string.tx_created_by,
                inv.createdByName == null ? "—" : inv.createdByName, DateUtils.dateTime(inv.createdAt)));
        b.btnImage.setVisibility(inv.imageUrl != null ? View.VISIBLE : View.GONE);

        Role role = s.role();
        boolean pending = Constants.INV_PENDING.equals(inv.status);
        boolean paid = Constants.INV_PAID.equals(inv.status);
        boolean mine = role.canEditEntry(true, inv.createdBy, s.uid());
        boolean canWriteTx = s.can(Permission.TRANSACTION_CREATE);

        b.btnPay.setVisibility(pending && mine && canWriteTx ? View.VISIBLE : View.GONE);
        b.btnPay.setText(client ? R.string.invoice_mark_collected : R.string.invoice_mark_paid);
        b.btnEdit.setVisibility(pending && mine ? View.VISIBLE : View.GONE);
        b.btnCancelInvoice.setVisibility(pending && mine ? View.VISIBLE : View.GONE);
        // Annuler un paiement supprime une opération de trésorerie : réservé à ceux qui peuvent en supprimer.
        b.btnUnpay.setVisibility(paid && role.can(Permission.INVOICE_EDIT_ANY)
                && role.can(Permission.TRANSACTION_DELETE) ? View.VISIBLE : View.GONE);
        // On ne supprime jamais une facture payée (piste comptable) ; on annule d'abord le paiement.
        b.btnDelete.setVisibility(!paid && role.can(Permission.INVOICE_DELETE) ? View.VISIBLE : View.GONE);
    }

    private void askPaymentDate() {
        MaterialDatePicker<Long> picker = MaterialDatePicker.Builder.datePicker()
                .setSelection(DateUtils.localToUtcPicker(new Date()))
                .setTitleText(R.string.invoice_payment_date)
                .build();
        picker.addOnPositiveButtonClickListener(sel -> {
            Date d = DateUtils.utcPickerToLocal(sel);
            Ui.write(this, repo.markPaid(inv, d), () -> {});
        });
        picker.show(getSupportFragmentManager(), "paid");
    }
}
