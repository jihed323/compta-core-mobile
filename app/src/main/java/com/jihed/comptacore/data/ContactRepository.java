package com.jihed.comptacore.data;

import androidx.lifecycle.LiveData;

import com.google.android.gms.tasks.Task;
import com.google.android.gms.tasks.Tasks;
import com.google.firebase.firestore.DocumentReference;
import com.google.firebase.firestore.FieldValue;
import com.google.firebase.firestore.Query;
import com.google.firebase.firestore.WriteBatch;
import com.jihed.comptacore.core.Constants;
import com.jihed.comptacore.core.Session;
import com.jihed.comptacore.model.Contact;

import java.util.HashMap;
import java.util.List;
import java.util.Map;

public class ContactRepository {

    /** Exception portant un message destiné à l'utilisateur (suppression refusée...). */
    public static class BlockedException extends Exception {
        public BlockedException(String message) {
            super(message);
        }
    }

    private String cid() {
        return Session.get().companyId();
    }

    public LiveData<Resource<List<Contact>>> live() {
        Query q = Paths.col(cid(), Constants.CONTACTS).orderBy("name");
        return FirestoreLive.query(q, Contact.class);
    }

    public LiveData<Resource<Contact>> liveOne(String id) {
        return FirestoreLive.doc(Paths.col(cid(), Constants.CONTACTS).document(id), Contact.class);
    }

    public Task<Void> add(Contact c) {
        String cid = cid();
        DocumentReference ref = Paths.col(cid, Constants.CONTACTS).document();
        WriteBatch b = Paths.db().batch();
        b.set(ref, toMap(c, true));
        AuditWriter.log(b, cid, Constants.A_CREATE, Constants.E_CONTACT, ref.getId(), "Contact : " + c.name);
        return b.commit();
    }

    public Task<Void> update(Contact old, Contact changed) {
        String cid = cid();
        WriteBatch b = Paths.db().batch();
        b.update(Paths.col(cid, Constants.CONTACTS).document(old.id), toMap(changed, false));
        AuditWriter.log(b, cid, Constants.A_UPDATE, Constants.E_CONTACT, old.id, "Contact : " + changed.name);
        return b.commit();
    }

    /** Refuse de supprimer un contact encore utilisé par une facture (intégrité des données). */
    public Task<Void> delete(Contact c) {
        final String cid = cid();
        final String name = c.name;
        final String id = c.id;
        return Paths.col(cid, Constants.INVOICES).whereEqualTo("contactId", id).limit(1).get()
                .onSuccessTask(snap -> {
                    if (!snap.isEmpty()) {
                        return Tasks.<Void>forException(new BlockedException(
                                "Ce contact est lié à au moins une facture : suppression impossible."));
                    }
                    WriteBatch b = Paths.db().batch();
                    b.delete(Paths.col(cid, Constants.CONTACTS).document(id));
                    AuditWriter.log(b, cid, Constants.A_DELETE, Constants.E_CONTACT, id, "Contact : " + name);
                    return b.commit();
                });
    }

    private static Map<String, Object> toMap(Contact c, boolean isNew) {
        Map<String, Object> m = new HashMap<>();
        m.put("name", c.name);
        m.put("type", c.type);
        m.put("phone", c.phone);
        m.put("email", c.email);
        m.put("address", c.address);
        m.put("taxId", c.taxId);
        m.put("notes", c.notes);
        if (isNew) {
            m.put("createdBy", Session.get().uid());
            m.put("createdAt", FieldValue.serverTimestamp());
        }
        return m;
    }
}
