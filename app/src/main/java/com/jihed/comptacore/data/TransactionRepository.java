package com.jihed.comptacore.data;

import androidx.lifecycle.LiveData;

import com.google.android.gms.tasks.Task;
import com.google.firebase.Timestamp;
import com.google.firebase.firestore.DocumentReference;
import com.google.firebase.firestore.FieldValue;
import com.google.firebase.firestore.Query;
import com.google.firebase.firestore.WriteBatch;
import com.jihed.comptacore.core.Constants;
import com.jihed.comptacore.core.Session;
import com.jihed.comptacore.model.FinTransaction;
import com.jihed.comptacore.util.DateUtils;
import com.jihed.comptacore.util.Money;

import java.util.Date;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

public class TransactionRepository {

    private String cid() {
        return Session.get().companyId();
    }

    /** Opérations de la période [from, to[ (bornes facultatives), les plus récentes d'abord. */
    public LiveData<Resource<List<FinTransaction>>> live(Date from, Date to, int limit) {
        Query q = Paths.col(cid(), Constants.TRANSACTIONS).orderBy("date", Query.Direction.DESCENDING);
        if (from != null) q = q.whereGreaterThanOrEqualTo("date", new Timestamp(from));
        if (to != null) q = q.whereLessThan("date", new Timestamp(to));
        return FirestoreLive.query(q.limit(limit), FinTransaction.class);
    }

    public LiveData<Resource<FinTransaction>> liveOne(String id) {
        return FirestoreLive.doc(Paths.col(cid(), Constants.TRANSACTIONS).document(id), FinTransaction.class);
    }

    public Task<Void> add(FinTransaction t) {
        String cid = cid();
        DocumentReference ref = Paths.col(cid, Constants.TRANSACTIONS).document();
        WriteBatch b = Paths.db().batch();
        b.set(ref, toMap(t, true));
        applyDelta(b, cid, t, +1);
        AuditWriter.log(b, cid, Constants.A_CREATE, Constants.E_TRANSACTION, ref.getId(), describe(t));
        return b.commit();
    }

    public Task<Void> update(FinTransaction old, FinTransaction changed) {
        String cid = cid();
        DocumentReference ref = Paths.col(cid, Constants.TRANSACTIONS).document(old.id);
        WriteBatch b = Paths.db().batch();
        b.update(ref, toMap(changed, false));
        applyDelta(b, cid, old, -1);
        applyDelta(b, cid, changed, +1);
        AuditWriter.log(b, cid, Constants.A_UPDATE, Constants.E_TRANSACTION, old.id,
                describe(old) + "  →  " + describe(changed));
        return b.commit();
    }

    public Task<Void> delete(FinTransaction t) {
        String cid = cid();
        WriteBatch b = Paths.db().batch();
        b.delete(Paths.col(cid, Constants.TRANSACTIONS).document(t.id));
        applyDelta(b, cid, t, -1);
        AuditWriter.log(b, cid, Constants.A_DELETE, Constants.E_TRANSACTION, t.id, describe(t));
        return b.commit();
    }

    // ---------------------------------------------------------------- utilitaires partagés

    /** Répercute une transaction (sign = +1) ou son annulation (sign = -1) sur les totaux. */
    static void applyDelta(WriteBatch b, String cid, FinTransaction t, int sign) {
        long income = Constants.TYPE_INCOME.equals(t.type) ? t.amountMinor * sign : 0;
        long expense = Constants.TYPE_EXPENSE.equals(t.type) ? t.amountMinor * sign : 0;
        StatsRepository.apply(b, cid, income, expense);
    }

    static String describe(FinTransaction t) {
        String kind = Constants.TYPE_INCOME.equals(t.type) ? "Recette" : "Dépense";
        StringBuilder sb = new StringBuilder(kind).append(' ')
                .append(Money.format(t.amountMinor, Session.get().currency()));
        if (t.categoryName != null && !t.categoryName.isEmpty()) sb.append(" · ").append(t.categoryName);
        if (t.date != null) sb.append(" · ").append(DateUtils.date(t.date));
        return sb.toString();
    }

    /** @param isNew true pour une création (ajoute auteur et date de création, qui ne changent plus ensuite) */
    static Map<String, Object> toMap(FinTransaction t, boolean isNew) {
        Session s = Session.get();
        Map<String, Object> m = new HashMap<>();
        m.put("type", t.type);
        m.put("amountMinor", t.amountMinor);
        m.put("date", t.date);
        m.put("categoryId", t.categoryId);
        m.put("categoryName", t.categoryName);
        m.put("description", t.description);
        m.put("contactId", t.contactId);
        m.put("contactName", t.contactName);
        m.put("updatedAt", FieldValue.serverTimestamp());
        if (isNew) {
            m.put("invoiceId", t.invoiceId);
            m.put("createdBy", s.uid());
            m.put("createdByName", s.userName());
            m.put("createdAt", FieldValue.serverTimestamp());
        }
        return m;
    }
}
