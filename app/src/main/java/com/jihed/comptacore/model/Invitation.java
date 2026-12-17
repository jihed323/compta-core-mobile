package com.jihed.comptacore.model;

import com.google.firebase.Timestamp;
import com.google.firebase.firestore.DocumentId;

/** companies/{companyId}/invitations/{email en minuscules} */
public class Invitation {
    @DocumentId public String id;
    public String email;
    public String role;
    /** PENDING, ACCEPTED ou REVOKED. */
    public String status;
    public String companyId;
    public String companyName;
    public String invitedBy;
    public String invitedByName;
    public Timestamp createdAt;
    public Timestamp expiresAt;
    public Timestamp acceptedAt;

    public Invitation() {}
}
