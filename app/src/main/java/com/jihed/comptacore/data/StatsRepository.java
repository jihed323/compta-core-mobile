package com.jihed.comptacore.data;

import androidx.lifecycle.LiveData;

import com.google.android.gms.tasks.Task;
import com.google.android.gms.tasks.Tasks;
import com.google.firebase.firestore.AggregateField;
import com.google.firebase.firestore.AggregateQuerySnapshot;
import com.google.firebase.firestore.FieldValue;
import com.google.firebase.firestore.SetOptions;
import com.google.firebase.firestore.WriteBatch;
import com.jihed.comptacore.core.Constants;
import com.jihed.comptacore.core.Session;
import com.jihed.comptacore.model.Stats;

import java.util.HashMap;
import java.util.Map;

/**
 * Totaux cumulés recettes / dépenses (companies/{id}/stats/summary).
 * Ils sont modifiés avec FieldValue.increment dans le même batch que chaque transaction : le solde
 * du tableau de bord se lit en un seul document, sans parcourir toutes les opérations.
 */
public class StatsRepository {

    public LiveData<Resource<Stats>> live() {
        return FirestoreLive.doc(Paths.stats(Session.get().companyId()), Stats.class);
    }

    /** Ajoute (ou retire, si négatif) un delta aux totaux dans le batch fourni. */
    public static void apply(WriteBatch batch, String companyId, long incomeDelta, long expenseDelta) {
        if (incomeDelta == 0 && expenseDelta == 0) return;
        Map<String, Object> m = new HashMap<>();
        m.put("incomeMinor", FieldValue.increment(incomeDelta));
        m.put("expenseMinor", FieldValue.increment(expenseDelta));
        m.put("updatedAt", FieldValue.serverTimestamp());
        batch.set(Paths.stats(companyId), m, SetOptions.merge());
    }

    /**
     * Recalcule les totaux avec des requêtes d'agrégation côté serveur (somme sans télécharger les documents).
     * À utiliser si les totaux semblent incohérents (réservé au gérant / administrateur).
     */
    public Task<Void> recalculate() {
        final String cid = Session.get().companyId();
        final AggregateField sum = AggregateField.sum("amountMinor");
        Task<AggregateQuerySnapshot> income = Paths.col(cid, Constants.TRANSACTIONS)
                .whereEqualTo("type", Constants.TYPE_INCOME).aggregate(sum).get(
                        com.google.firebase.firestore.AggregateSource.SERVER);
        Task<AggregateQuerySnapshot> expense = Paths.col(cid, Constants.TRANSACTIONS)
                .whereEqualTo("type", Constants.TYPE_EXPENSE).aggregate(sum).get(
                        com.google.firebase.firestore.AggregateSource.SERVER);
        return Tasks.whenAllSuccess(income, expense).onSuccessTask(results -> {
            AggregateQuerySnapshot in = (AggregateQuerySnapshot) results.get(0);
            AggregateQuerySnapshot out = (AggregateQuerySnapshot) results.get(1);
            Long inSum = in.getLong(sum);
            Long outSum = out.getLong(sum);
            Map<String, Object> m = new HashMap<>();
            m.put("incomeMinor", inSum == null ? 0L : inSum);
            m.put("expenseMinor", outSum == null ? 0L : outSum);
            m.put("updatedAt", FieldValue.serverTimestamp());
            WriteBatch b = Paths.db().batch();
            b.set(Paths.stats(cid), m, SetOptions.merge());
            AuditWriter.log(b, cid, Constants.A_RECALC, Constants.E_COMPANY, cid, "Recalcul des totaux");
            return b.commit();
        });
    }
}
