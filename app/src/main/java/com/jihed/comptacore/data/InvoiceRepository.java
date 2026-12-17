package com.jihed.comptacore.data;

import androidx.lifecycle.LiveData;

import com.google.android.gms.tasks.Task;
import com.google.firebase.Timestamp;
import com.google.firebase.firestore.DocumentReference;
import com.google.firebase.firestore.DocumentSnapshot;
import com.google.firebase.firestore.FieldValue;
import com.google.firebase.firestore.Query;
import com.google.firebase.firestore.WriteBatch;
import com.jihed.comptacore.core.Constants;
import com.jihed.comptacore.core.Session;
import com.jihed.comptacore.model.FinTransaction;
import com.jihed.comptacore.model.Invoice;
import com.jihed.comptacore.util.Money;

import java.util.Calendar;
import java.util.Date;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

public class InvoiceRepository {

    private String cid() {
        return Session.get().companyId();
    }

    public LiveData<Resource<List<Invoice>>> live() {
        Query q = Paths.col(cid(), Constants.INVOICES)
                .orderBy("issueDate", Query.Direction.DESCENDING)
                .limit(Constants.INVOICE_LIMIT);
        return FirestoreLive.query(q, Invoice.class);
    }

    public LiveData<Resource<Invoice>> liveOne(String id) {
        return FirestoreLive.doc(Paths.col(cid(), Constants.INVOICES).document(id), Invoice.class);
    }

    /**
     * Crée une facture. Si le numéro est vide, il est attribué automatiquement (FAC-2026-0001...)
     * dans une transaction Firestore, ce qui garantit l'absence de doublon entre appareils.
     * (La numérotation automatique nécessite d'être en ligne ; hors ligne, saisir le numéro à la main.)
     */
    public Task<Void> create(Invoice inv) {
        final String cid = cid();
        final DocumentReference ref = Paths.col(cid, Constants.INVOICES).document();
        if (inv.number != null && !inv.number.trim().isEmpty()) {
            WriteBatch b = Paths.db().batch();
            b.set(ref, toMap(inv, true));
            AuditWriter.log(b, cid, Constants.A_CREATE, Constants.E_INVOICE, ref.getId(), describe(inv));
            return b.commit();
        }
        final DocumentReference counter = Paths.col(cid, Constants.COUNTERS).document("invoice");
        final Calendar cal = Calendar.getInstance();
        cal.setTime(inv.issueDate.toDate());
        final int year = cal.get(Calendar.YEAR);
        return Paths.db().runTransaction(tr -> {
            DocumentSnapshot snap = tr.get(counter);
            long next = 1;
            if (snap.exists() && snap.getLong("next") != null) next = snap.getLong("next");
            Map<String, Object> c = new HashMap<>();
            c.put("next", next + 1);
            tr.set(counter, c);
            inv.number = String.format(Locale.ROOT, "FAC-%d-%04d", year, next);
            tr.set(ref, toMap(inv, true));
            AuditWriter.log(tr, cid, Constants.A_CREATE, Constants.E_INVOICE, ref.getId(), describe(inv));
            return null;
        });
    }

    /** Modification d'une facture en attente (une facture payée est verrouillée). */
    public Task<Void> update(Invoice old, Invoice changed) {
        String cid = cid();
        WriteBatch b = Paths.db().batch();
        b.update(Paths.col(cid, Constants.INVOICES).document(old.id), toMap(changed, false));
        AuditWriter.log(b, cid, Constants.A_UPDATE, Constants.E_INVOICE, old.id, describe(changed));
        return b.commit();
    }

    /**
     * Marque la facture comme payée ET crée l'opération de trésorerie correspondante (recette pour une
     * facture client, dépense pour une facture fournisseur) dans le même batch : impossible d'avoir l'une sans l'autre.
     */
    public Task<Void> markPaid(Invoice inv, Date paidOn) {
        String cid = cid();
        Session s = Session.get();
        boolean income = Constants.CONTACT_CLIENT.equals(inv.contactType);

        FinTransaction t = new FinTransaction();
        t.type = income ? Constants.TYPE_INCOME : Constants.TYPE_EXPENSE;
        t.amountMinor = inv.amountMinor;
        t.date = new Timestamp(paidOn);
        t.categoryId = income ? "cat_inv_in" : "cat_inv_out";
        t.categoryName = income ? "Factures clients" : "Factures fournisseurs";
        t.description = "Paiement facture " + inv.number;
        t.contactId = inv.contactId;
        t.contactName = inv.contactName;
        t.invoiceId = inv.id;

        WriteBatch b = Paths.db().batch();
        Map<String, Object> upd = new HashMap<>();
        upd.put("status", Constants.INV_PAID);
        upd.put("paidAt", new Timestamp(paidOn));
        upd.put("updatedAt", FieldValue.serverTimestamp());
        b.update(Paths.col(cid, Constants.INVOICES).document(inv.id), upd);
        b.set(Paths.col(cid, Constants.TRANSACTIONS).document(linkedTransactionId(inv.id)),
                TransactionRepository.toMap(t, true));
        TransactionRepository.applyDelta(b, cid, t, +1);
        AuditWriter.log(b, cid, Constants.A_PAY, Constants.E_INVOICE, inv.id,
                "Facture " + inv.number + " payée : " + Money.format(inv.amountMinor, s.currency()));
        return b.commit();
    }

    /** Annule un paiement : supprime l'opération liée et corrige les totaux (réservé gérant / administrateur). */
    public Task<Void> markUnpaid(Invoice inv) {
        String cid = cid();
        FinTransaction t = new FinTransaction();
        t.type = Constants.CONTACT_CLIENT.equals(inv.contactType) ? Constants.TYPE_INCOME : Constants.TYPE_EXPENSE;
        t.amountMinor = inv.amountMinor;

        WriteBatch b = Paths.db().batch();
        Map<String, Object> upd = new HashMap<>();
        upd.put("status", Constants.INV_PENDING);
        upd.put("paidAt", FieldValue.delete());
        upd.put("updatedAt", FieldValue.serverTimestamp());
        b.update(Paths.col(cid, Constants.INVOICES).document(inv.id), upd);
        b.delete(Paths.col(cid, Constants.TRANSACTIONS).document(linkedTransactionId(inv.id)));
        TransactionRepository.applyDelta(b, cid, t, -1);
        AuditWriter.log(b, cid, Constants.A_UNPAY, Constants.E_INVOICE, inv.id,
                "Paiement annulé pour la facture " + inv.number);
        return b.commit();
    }

    public Task<Void> cancel(Invoice inv) {
        String cid = cid();
        WriteBatch b = Paths.db().batch();
        Map<String, Object> upd = new HashMap<>();
        upd.put("status", Constants.INV_CANCELLED);
        upd.put("updatedAt", FieldValue.serverTimestamp());
        b.update(Paths.col(cid, Constants.INVOICES).document(inv.id), upd);
        AuditWriter.log(b, cid, Constants.A_CANCEL, Constants.E_INVOICE, inv.id, "Facture " + inv.number + " annulée");
        return b.commit();
    }

    public Task<Void> delete(Invoice inv) {
        String cid = cid();
        WriteBatch b = Paths.db().batch();
        b.delete(Paths.col(cid, Constants.INVOICES).document(inv.id));
        AuditWriter.log(b, cid, Constants.A_DELETE, Constants.E_INVOICE, inv.id, describe(inv));
        return b.commit();
    }

    // ---------------------------------------------------------------- utilitaires

    /** Identifiant déterministe : payer deux fois la même facture ne peut pas créer deux opérations. */
    static String linkedTransactionId(String invoiceId) {
        return "inv_" + invoiceId;
    }

    private static String describe(Invoice inv) {
        String who = inv.contactName == null ? "" : " · " + inv.contactName;
        return "Facture " + (inv.number == null ? "" : inv.number) + who + " · "
                + Money.format(inv.amountMinor, Session.get().currency());
    }

    private static Map<String, Object> toMap(Invoice i, boolean isNew) {
        Session s = Session.get();
        Map<String, Object> m = new HashMap<>();
        m.put("number", i.number);
        m.put("contactId", i.contactId);
        m.put("contactName", i.contactName);
        m.put("contactType", i.contactType);
        m.put("amountMinor", i.amountMinor);
        m.put("issueDate", i.issueDate);
        m.put("dueDate", i.dueDate);
        m.put("notes", i.notes);
        m.put("imageUrl", i.imageUrl);
        m.put("imagePath", i.imagePath);
        m.put("updatedAt", FieldValue.serverTimestamp());
        if (isNew) {
            m.put("status", Constants.INV_PENDING);
            m.put("createdBy", s.uid());
            m.put("createdByName", s.userName());
            m.put("createdAt", FieldValue.serverTimestamp());
        }
        return m;
    }
}
