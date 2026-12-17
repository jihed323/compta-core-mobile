package com.jihed.comptacore.model;

import com.google.firebase.firestore.DocumentId;

/** companies/{companyId}/categories/{id} */
public class Category {
    @DocumentId public String id;
    public String name;
    /** INCOME ou EXPENSE. */
    public String type;

    public Category() {}
}
