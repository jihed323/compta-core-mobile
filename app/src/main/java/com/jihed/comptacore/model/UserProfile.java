package com.jihed.comptacore.model;

import com.google.firebase.Timestamp;
import com.google.firebase.firestore.DocumentId;

/** users/{uid} */
public class UserProfile {
    @DocumentId public String id;
    public String name;
    public String email;
    public String defaultCompanyId;
    public Timestamp createdAt;

    public UserProfile() {}
}
