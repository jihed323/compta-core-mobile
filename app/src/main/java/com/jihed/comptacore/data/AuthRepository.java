package com.jihed.comptacore.data;

import com.google.android.gms.tasks.Task;
import com.google.android.gms.tasks.Tasks;
import com.google.firebase.auth.AuthResult;
import com.google.firebase.auth.FirebaseAuth;
import com.google.firebase.auth.FirebaseUser;
import com.google.firebase.auth.UserProfileChangeRequest;
import com.google.firebase.firestore.FieldValue;
import com.google.firebase.firestore.FirebaseFirestore;
import com.jihed.comptacore.core.Session;

import java.util.HashMap;
import java.util.Map;

public class AuthRepository {

    private final FirebaseAuth auth = FirebaseAuth.getInstance();

    public Task<AuthResult> signIn(String email, String password) {
        return auth.signInWithEmailAndPassword(email, password);
    }

    /**
     * Inscription : compte Firebase + profil users/{uid} + email de vérification.
     * La vérification de l'email est exigée avant tout accès (les règles Firestore refusent l'acceptation
     * d'une invitation si l'email n'est pas vérifié : on ne peut pas usurper l'adresse d'un autre).
     */
    public Task<Void> register(String name, String email, String password) {
        return auth.createUserWithEmailAndPassword(email, password).onSuccessTask(res -> {
            FirebaseUser u = res.getUser();
            if (u == null) return Tasks.<Void>forException(new IllegalStateException("user null"));
            UserProfileChangeRequest req = new UserProfileChangeRequest.Builder().setDisplayName(name).build();
            Map<String, Object> doc = new HashMap<>();
            doc.put("name", name);
            doc.put("email", email);
            doc.put("createdAt", FieldValue.serverTimestamp());
            Task<Void> profile = u.updateProfile(req);
            Task<Void> userDoc = Paths.user(u.getUid()).set(doc);
            u.sendEmailVerification();
            return Tasks.whenAll(profile, userDoc);
        });
    }

    public Task<Void> sendVerification() {
        FirebaseUser u = auth.getCurrentUser();
        if (u == null) return Tasks.forException(new IllegalStateException("user null"));
        return u.sendEmailVerification();
    }

    /** Recharge le profil Auth (pour voir si l'email a été vérifié) et rafraîchit le jeton d'identité. */
    public Task<Void> reload() {
        FirebaseUser u = auth.getCurrentUser();
        if (u == null) return Tasks.forException(new IllegalStateException("user null"));
        return u.reload().onSuccessTask(v -> u.getIdToken(true).continueWith(t -> (Void) null));
    }

    public Task<Void> sendPasswordReset(String email) {
        return auth.sendPasswordResetEmail(email);
    }

    /**
     * Déconnexion complète : ferme l'entreprise, déconnecte Firebase puis vide le cache Firestore local,
     * pour qu'un autre utilisateur du même téléphone ne voie jamais les données du précédent.
     */
    public Task<Void> signOut() {
        Session.get().close();
        auth.signOut();
        final FirebaseFirestore db = FirebaseFirestore.getInstance();
        return db.terminate().continueWithTask(t -> db.clearPersistence());
    }
}
