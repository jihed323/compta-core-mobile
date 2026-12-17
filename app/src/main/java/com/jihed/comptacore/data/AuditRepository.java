package com.jihed.comptacore.data;

import androidx.lifecycle.LiveData;

import com.google.firebase.firestore.Query;
import com.jihed.comptacore.core.Constants;
import com.jihed.comptacore.core.Session;
import com.jihed.comptacore.model.AuditLog;

import java.util.List;

public class AuditRepository {

    public LiveData<Resource<List<AuditLog>>> live() {
        Query q = Paths.col(Session.get().companyId(), Constants.AUDIT)
                .orderBy("at", Query.Direction.DESCENDING)
                .limit(Constants.AUDIT_LIMIT);
        return FirestoreLive.query(q, AuditLog.class);
    }
}
