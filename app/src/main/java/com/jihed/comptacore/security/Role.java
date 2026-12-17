package com.jihed.comptacore.security;

import java.util.ArrayList;
import java.util.Collections;
import java.util.EnumSet;
import java.util.List;

/**
 * Rôles d'un membre au sein d'une entreprise (le rôle est stocké par entreprise, pas par utilisateur).
 *
 * <pre>
 * OWNER       gérant : tout, y compris transfert de propriété (un seul par entreprise)
 * ADMIN       administrateur : tout sauf transfert de propriété ; gère employés et comptables
 * EMPLOYEE    saisie : crée transactions/factures/contacts, modifie uniquement ses propres saisies
 * ACCOUNTANT  comptable : lecture seule + export + journal d'audit
 * </pre>
 */
public enum Role {
    OWNER("owner"),
    ADMIN("admin"),
    EMPLOYEE("employee"),
    ACCOUNTANT("accountant");

    public final String key;

    Role(String key) {
        this.key = key;
    }

    private static final EnumSet<Permission> EMPLOYEE_SET = EnumSet.of(
            Permission.VIEW_DASHBOARD,
            Permission.TRANSACTION_CREATE, Permission.TRANSACTION_EDIT_OWN,
            Permission.INVOICE_CREATE, Permission.INVOICE_EDIT_OWN,
            Permission.CONTACT_WRITE);

    private static final EnumSet<Permission> ACCOUNTANT_SET = EnumSet.of(
            Permission.VIEW_DASHBOARD, Permission.AUDIT_VIEW, Permission.EXPORT);

    public boolean can(Permission p) {
        switch (this) {
            case OWNER:
                return true;
            case ADMIN:
                return p != Permission.OWNERSHIP_TRANSFER;
            case EMPLOYEE:
                return EMPLOYEE_SET.contains(p);
            case ACCOUNTANT:
                return ACCOUNTANT_SET.contains(p);
            default:
                return false;
        }
    }

    /** Principe du moindre privilège : une clé inconnue donne le rôle le plus restreint. */
    public static Role fromKey(String key) {
        if (key != null) {
            for (Role r : values()) {
                if (r.key.equals(key)) return r;
            }
        }
        return ACCOUNTANT;
    }

    /** Peut modifier une transaction/facture créée par {@code creatorUid} ? */
    public boolean canEditEntry(boolean isInvoice, String creatorUid, String myUid) {
        Permission any = isInvoice ? Permission.INVOICE_EDIT_ANY : Permission.TRANSACTION_EDIT_ANY;
        Permission own = isInvoice ? Permission.INVOICE_EDIT_OWN : Permission.TRANSACTION_EDIT_OWN;
        if (can(any)) return true;
        return can(own) && creatorUid != null && creatorUid.equals(myUid);
    }

    /** Ce rôle peut-il modifier / retirer un membre ayant le rôle {@code target} ? */
    public boolean canManage(Role target) {
        if (this == OWNER) return target != OWNER;
        if (this == ADMIN) return target == EMPLOYEE || target == ACCOUNTANT;
        return false;
    }

    /** Rôles que ce rôle a le droit d'attribuer (invitation ou changement de rôle). */
    public List<Role> assignable() {
        List<Role> out = new ArrayList<>();
        if (this == OWNER) {
            Collections.addAll(out, ADMIN, EMPLOYEE, ACCOUNTANT);
        } else if (this == ADMIN) {
            Collections.addAll(out, EMPLOYEE, ACCOUNTANT);
        }
        return out;
    }
}
