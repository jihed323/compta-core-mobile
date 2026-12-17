package com.jihed.comptacore.data;

import com.google.firebase.firestore.DocumentReference;
import com.google.firebase.firestore.FieldValue;
import com.google.firebase.firestore.Transaction;
import com.google.firebase.firestore.WriteBatch;
import com.jihed.comptacore.core.Constants;
import com.jihed.comptacore.core.Session;

import java.util.HashMap;
import java.util.Map;

/**
 * Journal d'audit : une entrée immuable (création seule, jamais de modification ni de suppression, cf. règles)
 * est ajoutée dans le même batch que l'opération qu'elle décrit, donc les deux réussissent ou échouent ensemble.
 */
public final class AuditWriter {
    private AuditWriter() {}

    private static DocumentReference newRef(String companyId) {
        return Paths.col(companyId, Constants.AUDIT).document();
    }

    private static Map<String, Object> entry(String action, String entity, String entityId, String summary) {
        Session s = Session.get();
        Map<String, Object> m = new HashMap<>();
        m.put("actorUid", s.uid());
        m.put("actorName", s.userName());
        m.put("action", action);
        m.put("entity", entity);
        m.put("entityId", entityId);
        m.put("summary", summary);
        m.put("at", FieldValue.serverTimestamp());
        return m;
    }

    public static void log(WriteBatch batch, String companyId, String action, String entity,
                           String entityId, String summary) {
        batch.set(newRef(companyId), entry(action, entity, entityId, summary));
    }

    /** Entrée d'audit isolée (sans autre écriture associée), par exemple pour un export. */
    public static void logNow(String companyId, String action, String entity, String entityId, String summary) {
        WriteBatch b = Paths.db().batch();
        log(b, companyId, action, entity, entityId, summary);
        b.commit();
    }

    public static void log(Transaction tr, String companyId, String action, String entity,
                           String entityId, String summary) {
        tr.set(newRef(companyId), entry(action, entity, entityId, summary));
    }
}
