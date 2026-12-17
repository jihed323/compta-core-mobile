package com.jihed.comptacore.model;

import com.google.firebase.Timestamp;
import com.google.firebase.firestore.DocumentId;

/**
 * companies/{companyId}/transactions/{id} : une recette ou une dépense.
 * Le montant est toujours positif, en unités mineures (millimes pour le TND) ; le sens est donné par {@code type}.
 * (Nommée FinTransaction pour éviter la confusion avec com.google.firebase.firestore.Transaction.)
 */
public class FinTransaction {
    @DocumentId public String id;
    /** INCOME ou EXPENSE. */
    public String type;
    public long amountMinor;
    public Timestamp date;
    public String categoryId;
    public String categoryName;
    public String description;
    public String contactId;
    public String contactName;
    /** Renseigné si l'opération a été générée par le paiement d'une facture. */
    public String invoiceId;
    public String createdBy;
    public String createdByName;
    public Timestamp createdAt;
    public Timestamp updatedAt;

    public FinTransaction() {}
}
