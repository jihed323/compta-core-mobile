package com.jihed.comptacore.model;

import com.google.firebase.Timestamp;

/**
 * companies/{companyId}/stats/summary : totaux cumulés tenus à jour atomiquement
 * (FieldValue.increment dans le même batch que chaque écriture de transaction).
 */
public class Stats {
    public long incomeMinor;
    public long expenseMinor;
    public Timestamp updatedAt;

    public Stats() {}
}
