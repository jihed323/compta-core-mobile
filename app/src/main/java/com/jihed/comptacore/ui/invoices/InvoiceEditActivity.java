package com.jihed.comptacore.ui.invoices;

import android.net.Uri;
import android.os.Bundle;
import android.view.View;
import android.widget.ArrayAdapter;

import androidx.activity.result.ActivityResultLauncher;
import androidx.activity.result.contract.ActivityResultContracts;
import androidx.annotation.Nullable;

import com.google.android.gms.tasks.Task;
import com.google.android.material.datepicker.MaterialDatePicker;
import com.google.firebase.Timestamp;
import com.google.firebase.storage.FirebaseStorage;
import com.google.firebase.storage.StorageReference;
import com.jihed.comptacore.R;
import com.jihed.comptacore.core.Constants;
import com.jihed.comptacore.core.Session;
import com.jihed.comptacore.data.ContactRepository;
import com.jihed.comptacore.data.InvoiceRepository;
import com.jihed.comptacore.databinding.ActivityInvoiceEditBinding;
import com.jihed.comptacore.model.Contact;
import com.jihed.comptacore.model.Invoice;
import com.jihed.comptacore.security.Permission;
import com.jihed.comptacore.ui.BaseActivity;
import com.jihed.comptacore.ui.Ui;
import com.jihed.comptacore.util.DateUtils;
import com.jihed.comptacore.util.Money;
import com.jihed.comptacore.util.Net;

import java.util.ArrayList;
import java.util.Date;
import java.util.List;
import java.util.UUID;

/** F3 : création / modification d'une facture (client à encaisser ou fournisseur à payer). */
public class InvoiceEditActivity extends BaseActivity {
    public static final String EXTRA_ID = "id";

    private ActivityInvoiceEditBinding b;
    private final InvoiceRepository repo = new InvoiceRepository();

    private String id;
    private Invoice original;
    private boolean loaded;
    private String contactType = Constants.CONTACT_CLIENT;
    private Date issueDate = new Date();
    private Date dueDate = DateUtils.addDays(new Date(), 30);
    private String currency;

    private List<Contact> allContacts = new ArrayList<>();
    private List<Contact> shownContacts = new ArrayList<>();
    private String selectedContactId;
    private String selectedContactName;
    private Uri pendingImage;

    private final ActivityResultLauncher<String> imagePicker =
            registerForActivityResult(new ActivityResultContracts.GetContent(), uri -> {
                if (uri != null) {
                    pendingImage = uri;
                    b.tvImage.setText(R.string.invoice_image_selected);
                }
            });

    @Override
    protected void onCreate(@Nullable Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        if (!ensureSession()) return;
        b = ActivityInvoiceEditBinding.inflate(getLayoutInflater());
        setContentView(b.getRoot());
        setupToolbar(b.toolbar, true);

        currency = Session.get().currency();
        id = getIntent().getStringExtra(EXTRA_ID);
        b.toolbar.setTitle(id == null ? R.string.invoice_new : R.string.invoice_edit);
        b.tilAmount.setSuffixText(currency);
        b.etIssue.setText(DateUtils.date(issueDate));
        b.etDue.setText(DateUtils.date(dueDate));

        if (id == null && !Session.get().can(Permission.INVOICE_CREATE)) {
            toast(R.string.err_permission);
            finish();
            return;
        }

        b.toggleParty.check(R.id.btnClient);
        b.toggleParty.addOnButtonCheckedListener((group, checkedId, isChecked) -> {
            if (!isChecked) return;
            contactType = checkedId == R.id.btnSupplier ? Constants.CONTACT_SUPPLIER : Constants.CONTACT_CLIENT;
            selectedContactId = null;
            selectedContactName = null;
            b.acContact.setText("", false);
            refreshContacts();
        });
        b.etIssue.setOnClickListener(v -> pickDate(true));
        b.etDue.setOnClickListener(v -> pickDate(false));
        b.acContact.setOnItemClickListener((p, v, pos, rowId) -> {
            Contact c = shownContacts.get(pos);
            selectedContactId = c.id;
            selectedContactName = c.name;
            b.tilContact.setError(null);
        });

        boolean storage = Constants.STORAGE_ENABLED;
        b.imageRow.setVisibility(storage ? View.VISIBLE : View.GONE);
        b.btnImage.setOnClickListener(v -> imagePicker.launch("image/*"));
        b.btnSave.setOnClickListener(v -> save());

        new ContactRepository().live().observe(this, r -> {
            if (r != null && r.isOk()) {
                allContacts = r.data;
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
    }

    @Override
    protected void setBusy(boolean busy) {
        b.progress.setVisibility(busy ? View.VISIBLE : View.INVISIBLE);
        b.btnSave.setEnabled(!busy);
    }

    private void fill() {
        // Une facture payée ou annulée est verrouillée (piste d'audit) : il faut d'abord annuler le paiement.
        boolean editable = Constants.INV_PENDING.equals(original.status)
                && Session.get().role().canEditEntry(true, original.createdBy, Session.get().uid());
        if (!editable) {
            toast(R.string.invoice_locked);
            finish();
            return;
        }
        contactType = original.contactType == null ? Constants.CONTACT_CLIENT : original.contactType;
        b.toggleParty.check(Constants.CONTACT_SUPPLIER.equals(contactType) ? R.id.btnSupplier : R.id.btnClient);
        selectedContactId = original.contactId;
        selectedContactName = original.contactName;
        b.acContact.setText(selectedContactName == null ? "" : selectedContactName, false);
        b.etNumber.setText(original.number == null ? "" : original.number);
        b.etAmount.setText(Money.plain(original.amountMinor, currency));
        if (original.issueDate != null) issueDate = original.issueDate.toDate();
        if (original.dueDate != null) dueDate = original.dueDate.toDate();
        b.etIssue.setText(DateUtils.date(issueDate));
        b.etDue.setText(DateUtils.date(dueDate));
        b.etNotes.setText(original.notes == null ? "" : original.notes);
        if (original.imageUrl != null) b.tvImage.setText(R.string.invoice_image_present);
        refreshContacts();
    }

    private void refreshContacts() {
        if (b == null) return;
        shownContacts = new ArrayList<>();
        List<String> names = new ArrayList<>();
        for (Contact c : allContacts) {
            if (contactType.equals(c.type)) {
                shownContacts.add(c);
                names.add(c.name);
            }
        }
        b.acContact.setAdapter(new ArrayAdapter<>(this, android.R.layout.simple_dropdown_item_1line, names));
        b.tilContact.setHelperText(shownContacts.isEmpty() ? getString(R.string.invoice_no_contact) : null);
    }

    private void pickDate(final boolean issue) {
        MaterialDatePicker<Long> picker = MaterialDatePicker.Builder.datePicker()
                .setSelection(DateUtils.localToUtcPicker(issue ? issueDate : dueDate))
                .setTitleText(issue ? R.string.field_issue_date : R.string.field_due_date)
                .build();
        picker.addOnPositiveButtonClickListener(sel -> {
            Date d = DateUtils.utcPickerToLocal(sel);
            if (issue) {
                issueDate = d;
                b.etIssue.setText(DateUtils.date(d));
            } else {
                dueDate = d;
                b.etDue.setText(DateUtils.date(d));
            }
        });
        picker.show(getSupportFragmentManager(), issue ? "issue" : "due");
    }

    private void save() {
        Ui.hideKeyboard(b.getRoot());
        b.tilAmount.setError(null);
        b.tilContact.setError(null);
        b.tilDue.setError(null);

        if (selectedContactId == null) {
            b.tilContact.setError(getString(R.string.err_contact_required));
            return;
        }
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
        if (dueDate.before(DateUtils.startOfDay(issueDate))) {
            b.tilDue.setError(getString(R.string.err_due_before_issue));
            return;
        }
        String number = Ui.text(b.etNumber);
        boolean autoNumber = original == null && number.isEmpty();
        if (autoNumber && !Net.isOnline(this)) {
            b.tilNumber.setError(getString(R.string.err_number_offline));
            return;
        }
        b.tilNumber.setError(null);
        String notes = Ui.text(b.etNotes);

        Invoice inv = new Invoice();
        inv.number = number;
        inv.contactId = selectedContactId;
        inv.contactName = selectedContactName;
        inv.contactType = contactType;
        inv.amountMinor = amount;
        inv.issueDate = new Timestamp(issueDate);
        inv.dueDate = new Timestamp(dueDate);
        inv.notes = notes.isEmpty() ? null : notes;
        if (original != null) {
            inv.imageUrl = original.imageUrl;
            inv.imagePath = original.imagePath;
        }
        if (original != null && number.isEmpty()) inv.number = original.number;

        if (pendingImage != null && Constants.STORAGE_ENABLED) {
            Ui.writeOnline(this, uploadThenStore(inv), this::finish);
        } else if (autoNumber) {
            Ui.writeOnline(this, repo.create(inv), this::finish);
        } else {
            Ui.write(this, original == null ? repo.create(inv) : repo.update(original, inv), this::finish);
        }
    }

    /** Envoi de l'image dans Cloud Storage (plan Blaze requis) puis enregistrement de la facture avec son URL. */
    private Task<Void> uploadThenStore(final Invoice inv) {
        final StorageReference ref = FirebaseStorage.getInstance().getReference()
                .child("companies/" + Session.get().companyId() + "/invoices/" + UUID.randomUUID() + ".jpg");
        return ref.putFile(pendingImage)
                .onSuccessTask(snap -> ref.getDownloadUrl())
                .onSuccessTask(url -> {
                    inv.imageUrl = url.toString();
                    inv.imagePath = ref.getPath();
                    return original == null ? repo.create(inv) : repo.update(original, inv);
                });
    }
}
