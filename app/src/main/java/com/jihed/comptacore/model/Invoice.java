package com.jihed.comptacore.model;

import com.google.firebase.Timestamp;
import com.google.firebase.firestore.DocumentId;

/**
 * companies/{companyId}/invoices/{id}.
 * Facture client (contactType CLIENT = à encaisser) ou facture fournisseur (SUPPLIER = à payer).
 * Le statut stocké est PENDING, PAID ou CANCELLED ; « en retard » est calculé à l'affichage.
 */
public class Invoice {
    @DocumentId public String id;
    public String number;
    public String contactId;
    public String contactName;
    public String contactType;
    public long amountMinor;
    public Timestamp issueDate;
    public Timestamp dueDate;
    public Timestamp paidAt;
    public String status;
    public String notes;
    public String imageUrl;
    public String imagePath;
    public String createdBy;
    public String createdByName;
    public Timestamp createdAt;
    public Timestamp updatedAt;

    public Invoice() {}
}
