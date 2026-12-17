package com.jihed.comptacore.data;

import com.google.firebase.firestore.CollectionReference;
import com.google.firebase.firestore.DocumentReference;
import com.google.firebase.firestore.FirebaseFirestore;
import com.jihed.comptacore.core.Constants;

/** Chemins Firestore centralisés : tout est rangé sous companies/{companyId}/... */
public final class Paths {
    private Paths() {}

    public static FirebaseFirestore db() {
        return FirebaseFirestore.getInstance();
    }

    public static DocumentReference user(String uid) {
        return db().collection(Constants.USERS).document(uid);
    }

    public static DocumentReference company(String companyId) {
        return db().collection(Constants.COMPANIES).document(companyId);
    }

    public static CollectionReference col(String companyId, String name) {
        return company(companyId).collection(name);
    }

    public static DocumentReference member(String companyId, String uid) {
        return col(companyId, Constants.MEMBERS).document(uid);
    }

    public static DocumentReference stats(String companyId) {
        return col(companyId, Constants.STATS).document(Constants.STATS_DOC);
    }
}
