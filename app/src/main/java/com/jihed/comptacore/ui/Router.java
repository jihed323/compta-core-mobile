package com.jihed.comptacore.ui;

import android.app.Activity;
import android.content.Intent;

import com.google.firebase.auth.FirebaseAuth;
import com.google.firebase.auth.FirebaseUser;
import com.jihed.comptacore.ui.auth.LoginActivity;
import com.jihed.comptacore.ui.auth.VerifyEmailActivity;
import com.jihed.comptacore.ui.workspace.WorkspaceActivity;

/** Aiguillage de démarrage : connexion → vérification de l'email → choix de l'entreprise → application. */
public final class Router {
    private Router() {}

    public static void start(Activity from) {
        FirebaseUser u = FirebaseAuth.getInstance().getCurrentUser();
        Intent i;
        if (u == null) {
            i = new Intent(from, LoginActivity.class);
        } else if (!u.isEmailVerified()) {
            i = new Intent(from, VerifyEmailActivity.class);
        } else {
            i = new Intent(from, WorkspaceActivity.class);
            i.putExtra(WorkspaceActivity.EXTRA_AUTO_OPEN, true);
        }
        i.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_CLEAR_TASK);
        from.startActivity(i);
        from.finish();
    }
}
