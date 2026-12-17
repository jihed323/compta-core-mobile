package com.jihed.comptacore.model;

import com.google.firebase.Timestamp;
import com.google.firebase.firestore.DocumentId;

/** companies/{companyId}/contacts/{id} : client ou fournisseur. */
public class Contact {
    @DocumentId public String id;
    public String name;
    /** CLIENT ou SUPPLIER. */
    public String type;
    public String phone;
    public String email;
    public String address;
    public String taxId;
    public String notes;
    public String createdBy;
    public Timestamp createdAt;

    public Contact() {}
}
