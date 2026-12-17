package com.jihed.comptacore.util;

import com.jihed.comptacore.R;
import com.jihed.comptacore.core.Constants;
import com.jihed.comptacore.model.Invoice;

import java.util.Date;

public final class InvoiceUtil {
    private InvoiceUtil() {}

    /**
     * Statut effectif : « en retard » n'est jamais stocké (il changerait tout seul avec le temps),
     * il est déduit d'une facture en attente dont l'échéance est dépassée.
     */
    public static String effectiveStatus(Invoice inv) {
        if (inv == null || inv.status == null) return Constants.INV_PENDING;
        if (Constants.INV_PENDING.equals(inv.status) && inv.dueDate != null
                && inv.dueDate.toDate().before(DateUtils.startOfDay(new Date()))) {
            return Constants.INV_OVERDUE;
        }
        return inv.status;
    }

    public static int labelRes(String effectiveStatus) {
        if (Constants.INV_PAID.equals(effectiveStatus)) return R.string.status_paid;
        if (Constants.INV_OVERDUE.equals(effectiveStatus)) return R.string.status_overdue;
        if (Constants.INV_CANCELLED.equals(effectiveStatus)) return R.string.status_cancelled;
        return R.string.status_pending;
    }

    public static int colorRes(String effectiveStatus) {
        if (Constants.INV_PAID.equals(effectiveStatus)) return R.color.income;
        if (Constants.INV_OVERDUE.equals(effectiveStatus)) return R.color.expense;
        if (Constants.INV_CANCELLED.equals(effectiveStatus)) return R.color.muted;
        return R.color.warning;
    }

    public static boolean isClient(Invoice inv) {
        return Constants.CONTACT_CLIENT.equals(inv.contactType);
    }
}
