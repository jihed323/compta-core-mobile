package com.jihed.comptacore.model;

import com.google.firebase.Timestamp;
import com.google.firebase.firestore.DocumentId;

/** companies/{companyId}/auditLogs/{id} : entrée immuable du journal d'audit. */
public class AuditLog {
    @DocumentId public String id;
    public String actorUid;
    public String actorName;
    public String action;
    public String entity;
    public String entityId;
    public String summary;
    public Timestamp at;

    public AuditLog() {}
}
