package com.jihed.comptacore.model;

import com.google.firebase.Timestamp;
import com.google.firebase.firestore.DocumentId;

/** companies/{companyId} */
public class Company {
    @DocumentId public String id;
    public String name;
    public String address;
    public String phone;
    public String taxId;
    public String currency;
    public String ownerUid;
    /** Solde d'ouverture en unités mineures (millimes pour le TND). */
    public long openingBalanceMinor;
    public Timestamp createdAt;

    public Company() {}
}
