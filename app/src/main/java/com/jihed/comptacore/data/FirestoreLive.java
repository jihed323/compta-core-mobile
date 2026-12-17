package com.jihed.comptacore.data;

import androidx.annotation.NonNull;
import androidx.lifecycle.LiveData;

import com.google.firebase.firestore.DocumentReference;
import com.google.firebase.firestore.DocumentSnapshot;
import com.google.firebase.firestore.FirebaseFirestoreException;
import com.google.firebase.firestore.ListenerRegistration;
import com.google.firebase.firestore.MetadataChanges;
import com.google.firebase.firestore.Query;
import com.google.firebase.firestore.QuerySnapshot;

import java.util.List;

/**
 * Enveloppes LiveData autour des écouteurs Firestore : l'écouteur n'est actif que lorsque
 * l'écran est visible (onActive / onInactive), ce qui limite les lectures facturées (F6 : temps réel).
 */
public final class FirestoreLive {
    private FirestoreLive() {}

    public static <T> LiveData<Resource<List<T>>> query(Query query, Class<T> type) {
        return new QueryLiveData<>(query, type);
    }

    public static <T> LiveData<Resource<T>> doc(DocumentReference ref, Class<T> type) {
        return new DocLiveData<>(ref, type);
    }

    private static final class QueryLiveData<T> extends LiveData<Resource<List<T>>> {
        private final Query query;
        private final Class<T> type;
        private ListenerRegistration registration;

        QueryLiveData(Query query, Class<T> type) {
            this.query = query;
            this.type = type;
        }

        @Override
        protected void onActive() {
            registration = query.addSnapshotListener(MetadataChanges.INCLUDE,
                    (QuerySnapshot snap, FirebaseFirestoreException e) -> {
                        if (e != null) {
                            setValue(Resource.<List<T>>error(e));
                            return;
                        }
                        if (snap == null) return;
                        try {
                            setValue(Resource.ok(snap.toObjects(type), snap.getMetadata().isFromCache()));
                        } catch (RuntimeException ex) {
                            setValue(Resource.<List<T>>error(ex));
                        }
                    });
        }

        @Override
        protected void onInactive() {
            if (registration != null) {
                registration.remove();
                registration = null;
            }
        }
    }

    private static final class DocLiveData<T> extends LiveData<Resource<T>> {
        private final DocumentReference ref;
        private final Class<T> type;
        private ListenerRegistration registration;

        DocLiveData(DocumentReference ref, Class<T> type) {
            this.ref = ref;
            this.type = type;
        }

        @Override
        protected void onActive() {
            registration = ref.addSnapshotListener(MetadataChanges.INCLUDE,
                    (DocumentSnapshot snap, FirebaseFirestoreException e) -> {
                        if (e != null) {
                            setValue(Resource.<T>error(e));
                            return;
                        }
                        if (snap == null) return;
                        try {
                            T value = snap.exists() ? snap.toObject(type) : null;
                            setValue(Resource.ok(value, snap.getMetadata().isFromCache()));
                        } catch (RuntimeException ex) {
                            setValue(Resource.<T>error(ex));
                        }
                    });
        }

        @Override
        protected void onInactive() {
            if (registration != null) {
                registration.remove();
                registration = null;
            }
        }
    }
}
