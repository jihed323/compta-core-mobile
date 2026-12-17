package com.jihed.comptacore.ui.transactions;

import android.os.Bundle;
import android.view.View;
import android.widget.ArrayAdapter;

import androidx.annotation.Nullable;

import com.google.android.material.datepicker.MaterialDatePicker;
import com.google.firebase.Timestamp;
import com.jihed.comptacore.R;
import com.jihed.comptacore.core.Constants;
import com.jihed.comptacore.core.Session;
import com.jihed.comptacore.data.CategoryRepository;
import com.jihed.comptacore.data.ContactRepository;
import com.jihed.comptacore.data.TransactionRepository;
import com.jihed.comptacore.databinding.ActivityTransactionEditBinding;
import com.jihed.comptacore.model.Category;
import com.jihed.comptacore.model.Contact;
import com.jihed.comptacore.model.FinTransaction;
import com.jihed.comptacore.security.Permission;
import com.jihed.comptacore.ui.BaseActivity;
import com.jihed.comptacore.ui.Ui;
import com.jihed.comptacore.util.DateUtils;
import com.jihed.comptacore.util.Money;

import java.util.ArrayList;
import java.util.Date;
import java.util.List;

/** F2 : ajout, modification, suppression d'une recette ou d'une dépense (lecture seule selon le rôle). */
public class TransactionEditActivity extends BaseActivity {
    public static final String EXTRA_ID = "id";
    public static final String EXTRA_TYPE = "type";

    private ActivityTransactionEditBinding b;
    private final TransactionRepository repo = new TransactionRepository();

    private String id;
    private FinTransaction original;
    private boolean loaded;
    private boolean readOnly;

    private String type = Constants.TYPE_EXPENSE;
    private Date date = new Date();
    private String currency;

    private List<Category> allCategories = new ArrayList<>();
    private List<Category> shownCategories = new ArrayList<>();
    private String selectedCategoryId;
    private String selectedCategoryName;

    private List<Contact> contacts = new ArrayList<>();
    private String selectedContactId;
    private String selectedContactName;

    @Override
    protected void onCreate(@Nullable Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        if (!ensureSession()) return;
        b = ActivityTransactionEditBinding.inflate(getLayoutInflater());
        setContentView(b.getRoot());
        setupToolbar(b.toolbar, true);

        currency = Session.get().currency();
        id = getIntent().getStringExtra(EXTRA_ID);
        b.toolbar.setTitle(id == null ? R.string.tx_new : R.string.tx_edit);
        b.tilAmount.setSuffixText(currency);
        b.etDate.setText(DateUtils.date(date));

        if (id == null) {
            if (!Session.get().can(Permission.TRANSACTION_CREATE)) {
                toast(R.string.err_permission);
                finish();
                return;
            }
            String t = getIntent().getStringExtra(EXTRA_TYPE);
            if (Constants.TYPE_INCOME.equals(t)) type = Constants.TYPE_INCOME;
            b.btnDelete.setVisibility(View.GONE);
        }
        b.toggleType.check(Constants.TYPE_INCOME.equals(type) ? R.id.btnIncome : R.id.btnExpense);
        b.toggleType.addOnButtonCheckedListener((group, checkedId, isChecked) -> {
            if (!isChecked) return;
            type = checkedId == R.id.btnIncome ? Constants.TYPE_INCOME : Constants.TYPE_EXPENSE;
            refreshCategories();
        });

        b.etDate.setOnClickListener(v -> pickDate());
        b.acCategory.setOnItemClickListener((p, v, pos, rowId) -> {
            Category c = shownCategories.get(pos);
            selectedCategoryId = c.id;
            selectedCategoryName = c.name;
            b.tilCategory.setError(null);
        });
        b.acContact.setOnItemClickListener((p, v, pos, rowId) -> {
            if (pos == 0) {
                selectedContactId = null;
                selectedContactName = null;
                b.acContact.setText("", false);
            } else {
                Contact c = contacts.get(pos - 1);
                selectedContactId = c.id;
                selectedContactName = c.name;
            }
        });
        b.btnSave.setOnClickListener(v -> save());
        b.btnDelete.setOnClickListener(v -> Ui.confirm(this, R.string.tx_delete_title, R.string.tx_delete_message,
                R.string.action_delete, () -> Ui.write(this, repo.delete(original), this::finish)));

        new CategoryRepository().live().observe(this, r -> {
            if (r != null && r.isOk()) {
                allCategories = r.data;
                refreshCategories();
            }
        });
        new ContactRepository().live().observe(this, r -> {
            if (r != null && r.isOk()) {
                contacts = r.data;
                refreshContacts();
            }
        });

        if (id != null) {
            repo.liveOne(id).observe(this, r -> {
                if (loaded || r == null || !r.isOk()) return;
                if (r.data == null) {
                    if (!r.fromCache) {
                        toast(R.string.err_not_found);
                        finish();
                    }
                    return;
                }
                loaded = true;
                original = r.data;
                fill();
            });
        }
        refreshCategories();
    }

    @Override
    protected void setBusy(boolean busy) {
        b.progress.setVisibility(busy ? View.VISIBLE : View.INVISIBLE);
        b.btnSave.setEnabled(!busy);
        b.btnDelete.setEnabled(!busy);
    }

    private void fill() {
        type = original.type == null ? Constants.TYPE_EXPENSE : original.type;
        b.toggleType.check(Constants.TYPE_INCOME.equals(type) ? R.id.btnIncome : R.id.btnExpense);
        b.etAmount.setText(Money.plain(original.amountMinor, currency));
        if (original.date != null) date = original.date.toDate();
        b.etDate.setText(DateUtils.date(date));
        b.etDescription.setText(original.description == null ? "" : original.description);
        selectedCategoryId = original.categoryId;
        selectedCategoryName = original.categoryName;
        b.acCategory.setText(selectedCategoryName == null ? "" : selectedCategoryName, false);
        selectedContactId = original.contactId;
        selectedContactName = original.contactName;
        b.acContact.setText(selectedContactName == null ? "" : selectedContactName, false);
        refreshCategories();

        String uid = Session.get().uid();
        boolean linked = original.invoiceId != null;
        readOnly = linked || !Session.get().role().canEditEntry(false, original.createdBy, uid);
        b.tvInfo.setVisibility(View.VISIBLE);
        String author = original.createdByName == null ? "—" : original.createdByName;
        if (linked) b.tvInfo.setText(R.string.tx_linked_invoice);
        else if (readOnly) b.tvInfo.setText(getString(R.string.tx_read_only, author));
        else b.tvInfo.setText(getString(R.string.tx_created_by, author, DateUtils.dateTime(original.createdAt)));

        if (readOnly) {
            b.btnIncome.setEnabled(false);
            b.btnExpense.setEnabled(false);
            b.tilAmount.setEnabled(false);
            b.tilDate.setEnabled(false);
            b.etDate.setEnabled(false);
            b.tilCategory.setEnabled(false);
            b.tilContact.setEnabled(false);
            b.tilDescription.setEnabled(false);
            b.btnSave.setVisibility(View.GONE);
        }
        boolean canDelete = !linked && Session.get().can(Permission.TRANSACTION_DELETE);
        b.btnDelete.setVisibility(canDelete ? View.VISIBLE : View.GONE);
    }

    private void refreshCategories() {
        if (b == null) return;
        shownCategories = new ArrayList<>();
        List<String> names = new ArrayList<>();
        for (Category c : allCategories) {
            if (type.equals(c.type)) {
                shownCategories.add(c);
                names.add(c.name);
            }
        }
        b.acCategory.setAdapter(new ArrayAdapter<>(this, android.R.layout.simple_dropdown_item_1line, names));
        // Si la catégorie choisie appartient à l'autre type (on a basculé recette ↔ dépense), on l'efface.
        if (selectedCategoryId != null) {
            for (Category c : allCategories) {
                if (c.id.equals(selectedCategoryId) && !type.equals(c.type)) {
                    selectedCategoryId = null;
                    selectedCategoryName = null;
                    b.acCategory.setText("", false);
                    break;
                }
            }
        }
    }

    private void refreshContacts() {
        if (b == null) return;
        List<String> names = new ArrayList<>();
        names.add(getString(R.string.none_option));
        for (Contact c : contacts) names.add(c.name);
        b.acContact.setAdapter(new ArrayAdapter<>(this, android.R.layout.simple_dropdown_item_1line, names));
    }

    private void pickDate() {
        MaterialDatePicker<Long> picker = MaterialDatePicker.Builder.datePicker()
                .setSelection(DateUtils.localToUtcPicker(date))
                .setTitleText(R.string.field_date)
                .build();
        picker.addOnPositiveButtonClickListener(sel -> {
            date = DateUtils.utcPickerToLocal(sel);
            b.etDate.setText(DateUtils.date(date));
        });
        picker.show(getSupportFragmentManager(), "date");
    }

    private void save() {
        Ui.hideKeyboard(b.getRoot());
        b.tilAmount.setError(null);
        b.tilCategory.setError(null);

        long amount;
        try {
            amount = Money.parse(Ui.text(b.etAmount), currency);
        } catch (NumberFormatException e) {
            b.tilAmount.setError(getString(R.string.err_amount_invalid));
            return;
        }
        if (amount <= 0 || amount > Constants.MAX_AMOUNT_MINOR) {
            b.tilAmount.setError(getString(R.string.err_amount_range));
            return;
        }
        if (selectedCategoryId == null) {
            b.tilCategory.setError(getString(R.string.err_category_required));
            return;
        }
        String desc = Ui.text(b.etDescription);

        FinTransaction t = new FinTransaction();
        t.type = type;
        t.amountMinor = amount;
        t.date = new Timestamp(date);
        t.categoryId = selectedCategoryId;
        t.categoryName = selectedCategoryName;
        t.description = desc.isEmpty() ? null : desc;
        t.contactId = selectedContactId;
        t.contactName = selectedContactName;

        if (original == null) Ui.write(this, repo.add(t), this::finish);
        else Ui.write(this, repo.update(original, t), this::finish);
    }
}
