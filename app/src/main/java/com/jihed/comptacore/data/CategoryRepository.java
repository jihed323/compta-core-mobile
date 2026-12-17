package com.jihed.comptacore.data;

import androidx.lifecycle.LiveData;

import com.google.android.gms.tasks.Task;
import com.google.firebase.firestore.DocumentReference;
import com.google.firebase.firestore.Query;
import com.google.firebase.firestore.WriteBatch;
import com.jihed.comptacore.core.Constants;
import com.jihed.comptacore.core.Session;
import com.jihed.comptacore.model.Category;

import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

public class CategoryRepository {

    /** Catégories par défaut : id fixe → {nom, type}. Idempotent : les recréer n'ajoute pas de doublons. */
    public static Map<String, String[]> defaults() {
        Map<String, String[]> d = new LinkedHashMap<>();
        d.put("cat_sales", new String[]{"Ventes", Constants.TYPE_INCOME});
        d.put("cat_services", new String[]{"Prestations de services", Constants.TYPE_INCOME});
        d.put("cat_inv_in", new String[]{"Factures clients", Constants.TYPE_INCOME});
        d.put("cat_other_in", new String[]{"Autres recettes", Constants.TYPE_INCOME});
        d.put("cat_rent", new String[]{"Loyer", Constants.TYPE_EXPENSE});
        d.put("cat_salaries", new String[]{"Salaires", Constants.TYPE_EXPENSE});
        d.put("cat_supplies", new String[]{"Fournitures", Constants.TYPE_EXPENSE});
        d.put("cat_utilities", new String[]{"Eau, électricité, internet", Constants.TYPE_EXPENSE});
        d.put("cat_taxes", new String[]{"Impôts et taxes", Constants.TYPE_EXPENSE});
        d.put("cat_transport", new String[]{"Transport", Constants.TYPE_EXPENSE});
        d.put("cat_inv_out", new String[]{"Factures fournisseurs", Constants.TYPE_EXPENSE});
        d.put("cat_other_out", new String[]{"Autres dépenses", Constants.TYPE_EXPENSE});
        return d;
    }

    private String cid() {
        return Session.get().companyId();
    }

    public LiveData<Resource<List<Category>>> live() {
        Query q = Paths.col(cid(), Constants.CATEGORIES).orderBy("name");
        return FirestoreLive.query(q, Category.class);
    }

    public Task<Void> add(String name, String type) {
        String cid = cid();
        DocumentReference ref = Paths.col(cid, Constants.CATEGORIES).document();
        WriteBatch b = Paths.db().batch();
        b.set(ref, map(name, type));
        AuditWriter.log(b, cid, Constants.A_CREATE, Constants.E_CATEGORY, ref.getId(), "Catégorie : " + name);
        return b.commit();
    }

    public Task<Void> rename(Category c, String name, String type) {
        String cid = cid();
        WriteBatch b = Paths.db().batch();
        b.set(Paths.col(cid, Constants.CATEGORIES).document(c.id), map(name, type));
        AuditWriter.log(b, cid, Constants.A_UPDATE, Constants.E_CATEGORY, c.id, "Catégorie : " + c.name + " → " + name);
        return b.commit();
    }

    public Task<Void> delete(Category c) {
        String cid = cid();
        WriteBatch b = Paths.db().batch();
        b.delete(Paths.col(cid, Constants.CATEGORIES).document(c.id));
        AuditWriter.log(b, cid, Constants.A_DELETE, Constants.E_CATEGORY, c.id, "Catégorie : " + c.name);
        return b.commit();
    }

    /** Recrée les catégories par défaut manquantes. */
    public Task<Void> seedDefaults(String companyId) {
        WriteBatch b = Paths.db().batch();
        for (Map.Entry<String, String[]> e : defaults().entrySet()) {
            b.set(Paths.col(companyId, Constants.CATEGORIES).document(e.getKey()),
                    map(e.getValue()[0], e.getValue()[1]));
        }
        return b.commit();
    }

    private static Map<String, Object> map(String name, String type) {
        Map<String, Object> m = new HashMap<>();
        m.put("name", name);
        m.put("type", type);
        return m;
    }
}
