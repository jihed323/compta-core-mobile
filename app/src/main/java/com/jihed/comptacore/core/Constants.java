package com.jihed.comptacore.core;

/** Constantes globales : noms de collections Firestore, clés métier, options. */
public final class Constants {
    private Constants() {}

    /**
     * Cloud Storage for Firebase exige le plan Blaze (depuis février 2026).
     * Laisser à false tant que le projet Firebase est sur le plan gratuit (Spark) :
     * l'application fonctionne alors sans stockage d'image de facture.
     */
    public static final boolean STORAGE_ENABLED = false;

    // ---- Collections Firestore ----
    public static final String USERS = "users";
    public static final String MEMBERSHIPS = "memberships";
    public static final String COMPANIES = "companies";
    public static final String MEMBERS = "members";
    public static final String INVITATIONS = "invitations";
    public static final String CONTACTS = "contacts";
    public static final String CATEGORIES = "categories";
    public static final String TRANSACTIONS = "transactions";
    public static final String INVOICES = "invoices";
    public static final String COUNTERS = "counters";
    public static final String STATS = "stats";
    public static final String STATS_DOC = "summary";
    public static final String AUDIT = "auditLogs";

    // ---- Types de transaction ----
    public static final String TYPE_INCOME = "INCOME";
    public static final String TYPE_EXPENSE = "EXPENSE";

    // ---- Statuts de facture (OVERDUE est calculé, jamais stocké) ----
    public static final String INV_PENDING = "PENDING";
    public static final String INV_PAID = "PAID";
    public static final String INV_CANCELLED = "CANCELLED";
    public static final String INV_OVERDUE = "OVERDUE";

    // ---- Types de contact ----
    public static final String CONTACT_CLIENT = "CLIENT";
    public static final String CONTACT_SUPPLIER = "SUPPLIER";

    // ---- Statuts de membre / invitation ----
    public static final String STATUS_ACTIVE = "ACTIVE";
    public static final String STATUS_DISABLED = "DISABLED";
    public static final String INVITE_PENDING = "PENDING";
    public static final String INVITE_ACCEPTED = "ACCEPTED";
    public static final String INVITE_REVOKED = "REVOKED";
    public static final int INVITATION_VALID_DAYS = 14;

    // ---- Journal d'audit ----
    public static final String A_CREATE = "CREATE";
    public static final String A_UPDATE = "UPDATE";
    public static final String A_DELETE = "DELETE";
    public static final String A_PAY = "PAY";
    public static final String A_UNPAY = "UNPAY";
    public static final String A_CANCEL = "CANCEL";
    public static final String A_INVITE = "INVITE";
    public static final String A_REVOKE = "REVOKE";
    public static final String A_ROLE = "ROLE";
    public static final String A_STATUS = "STATUS";
    public static final String A_REMOVE = "REMOVE";
    public static final String A_TRANSFER = "TRANSFER";
    public static final String A_EXPORT = "EXPORT";
    public static final String A_RECALC = "RECALC";

    public static final String E_TRANSACTION = "transaction";
    public static final String E_INVOICE = "invoice";
    public static final String E_CONTACT = "contact";
    public static final String E_CATEGORY = "category";
    public static final String E_MEMBER = "member";
    public static final String E_COMPANY = "company";

    // ---- Limites ----
    public static final int TX_LIMIT = 500;
    public static final int DASH_TX_LIMIT = 3000;
    public static final int INVOICE_LIMIT = 500;
    public static final int AUDIT_LIMIT = 150;
    public static final int EXPORT_LIMIT = 5000;
    public static final long MAX_AMOUNT_MINOR = 900_000_000_000_000L;

    public static final String[] CURRENCIES = {"TND", "EUR", "USD", "MAD", "DZD", "LYD", "GBP", "CAD"};
    public static final String DEFAULT_CURRENCY = "TND";
}
