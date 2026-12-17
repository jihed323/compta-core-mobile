package com.jihed.comptacore.ui.contacts;

import android.os.Bundle;
import android.util.Patterns;
import android.view.View;

import androidx.annotation.Nullable;

import com.jihed.comptacore.R;
import com.jihed.comptacore.core.Constants;
import com.jihed.comptacore.core.Session;
import com.jihed.comptacore.data.ContactRepository;
import com.jihed.comptacore.databinding.ActivityContactEditBinding;
import com.jihed.comptacore.model.Contact;
import com.jihed.comptacore.security.Permission;
import com.jihed.comptacore.ui.BaseActivity;
import com.jihed.comptacore.ui.Ui;

/** F4 : fiche client / fournisseur (ajout, modification, suppression). */
public class ContactEditActivity extends BaseActivity {
    public static final String EXTRA_ID = "id";

    private ActivityContactEditBinding b;
    private final ContactRepository repo = new ContactRepository();
    private Contact original;
    private boolean loaded;
    private String type = Constants.CONTACT_CLIENT;

    @Override
    protected void onCreate(@Nullable Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        if (!ensureSession()) return;
        b = ActivityContactEditBinding.inflate(getLayoutInflater());
        setContentView(b.getRoot());
        setupToolbar(b.toolbar, true);

        String id = getIntent().getStringExtra(EXTRA_ID);
        b.toolbar.setTitle(id == null ? R.string.contact_new : R.string.contact_edit);
        b.btnDelete.setVisibility(View.GONE);

        if (id == null && !Session.get().can(Permission.CONTACT_WRITE)) {
            toast(R.string.err_permission);
            finish();
            return;
        }

        b.toggleType.check(R.id.btnClient);
        b.toggleType.addOnButtonCheckedListener((g, checkedId, isChecked) -> {
            if (isChecked) {
                type = checkedId == R.id.btnSupplier ? Constants.CONTACT_SUPPLIER : Constants.CONTACT_CLIENT;
            }
        });
        b.btnSave.setOnClickListener(v -> save());
        b.btnDelete.setOnClickListener(v -> Ui.confirm(this, R.string.contact_delete_title,
                R.string.contact_delete_message, R.string.action_delete,
                () -> Ui.write(this, repo.delete(original), this::finish)));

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
    }

    @Override
    protected void setBusy(boolean busy) {
        b.progress.setVisibility(busy ? View.VISIBLE : View.INVISIBLE);
        b.btnSave.setEnabled(!busy);
        b.btnDelete.setEnabled(!busy);
    }

    private void fill() {
        type = original.type == null ? Constants.CONTACT_CLIENT : original.type;
        b.toggleType.check(Constants.CONTACT_SUPPLIER.equals(type) ? R.id.btnSupplier : R.id.btnClient);
        b.etName.setText(original.name);
        b.etPhone.setText(original.phone);
        b.etEmail.setText(original.email);
        b.etAddress.setText(original.address);
        b.etTaxId.setText(original.taxId);
        b.etNotes.setText(original.notes);

        Session s = Session.get();
        boolean canWrite = s.can(Permission.CONTACT_WRITE);
        if (!canWrite) {
            b.btnClient.setEnabled(false);
            b.btnSupplier.setEnabled(false);
            b.tilName.setEnabled(false);
            b.tilPhone.setEnabled(false);
            b.tilEmail.setEnabled(false);
            b.tilAddress.setEnabled(false);
            b.tilTaxId.setEnabled(false);
            b.tilNotes.setEnabled(false);
            b.btnSave.setVisibility(View.GONE);
        }
        b.btnDelete.setVisibility(s.can(Permission.CONTACT_DELETE) ? View.VISIBLE : View.GONE);
    }

    private void save() {
        Ui.hideKeyboard(b.getRoot());
        b.tilName.setError(null);
        b.tilEmail.setError(null);
        String name = Ui.text(b.etName);
        String email = Ui.text(b.etEmail);
        if (name.length() < 2) {
            b.tilName.setError(getString(R.string.err_name_required));
            return;
        }
        if (!email.isEmpty() && !Patterns.EMAIL_ADDRESS.matcher(email).matches()) {
            b.tilEmail.setError(getString(R.string.err_email_invalid));
            return;
        }
        Contact c = new Contact();
        c.name = name;
        c.type = type;
        c.phone = nullIfEmpty(Ui.text(b.etPhone));
        c.email = nullIfEmpty(email);
        c.address = nullIfEmpty(Ui.text(b.etAddress));
        c.taxId = nullIfEmpty(Ui.text(b.etTaxId));
        c.notes = nullIfEmpty(Ui.text(b.etNotes));
        if (original == null) Ui.write(this, repo.add(c), this::finish);
        else Ui.write(this, repo.update(original, c), this::finish);
    }

    private static String nullIfEmpty(String s) {
        return s == null || s.isEmpty() ? null : s;
    }
}
