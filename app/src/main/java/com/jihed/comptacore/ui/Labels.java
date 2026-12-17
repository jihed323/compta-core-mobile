package com.jihed.comptacore.ui;

import com.jihed.comptacore.R;
import com.jihed.comptacore.core.Constants;
import com.jihed.comptacore.security.Role;

/** Libellés français des rôles et des types (les clés techniques restent en anglais dans Firestore). */
public final class Labels {
    private Labels() {}

    public static int role(Role r) {
        switch (r) {
            case OWNER:
                return R.string.role_owner;
            case ADMIN:
                return R.string.role_admin;
            case EMPLOYEE:
                return R.string.role_employee;
            default:
                return R.string.role_accountant;
        }
    }

    public static int roleOf(String key) {
        return role(Role.fromKey(key));
    }

    public static int roleDescription(Role r) {
        switch (r) {
            case ADMIN:
                return R.string.role_admin_desc;
            case EMPLOYEE:
                return R.string.role_employee_desc;
            case ACCOUNTANT:
                return R.string.role_accountant_desc;
            default:
                return R.string.role_owner_desc;
        }
    }

    public static int contactType(String type) {
        return Constants.CONTACT_SUPPLIER.equals(type) ? R.string.contact_supplier : R.string.contact_client;
    }
}
