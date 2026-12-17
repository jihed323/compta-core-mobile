package com.jihed.comptacore.security;

/**
 * Permissions fonctionnelles de l'application.
 * La matrice rôle → permissions est définie dans {@link Role} et reproduite dans firestore.rules.
 */
public enum Permission {
    VIEW_DASHBOARD,
    TRANSACTION_CREATE,
    TRANSACTION_EDIT_ANY,
    TRANSACTION_EDIT_OWN,
    TRANSACTION_DELETE,
    INVOICE_CREATE,
    INVOICE_EDIT_ANY,
    INVOICE_EDIT_OWN,
    INVOICE_DELETE,
    CONTACT_WRITE,
    CONTACT_DELETE,
    CATEGORY_MANAGE,
    MEMBER_MANAGE,
    COMPANY_EDIT,
    OWNERSHIP_TRANSFER,
    AUDIT_VIEW,
    EXPORT,
    STATS_RECALC
}
