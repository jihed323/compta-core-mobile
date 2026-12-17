package com.jihed.comptacore.ui;

import android.content.Context;
import android.content.DialogInterface;
import android.view.View;
import android.view.inputmethod.InputMethodManager;

import androidx.annotation.StringRes;

import com.google.android.gms.tasks.Task;
import com.google.android.material.dialog.MaterialAlertDialogBuilder;
import com.google.firebase.FirebaseNetworkException;
import com.google.firebase.auth.FirebaseAuthInvalidCredentialsException;
import com.google.firebase.auth.FirebaseAuthInvalidUserException;
import com.google.firebase.auth.FirebaseAuthUserCollisionException;
import com.google.firebase.auth.FirebaseAuthWeakPasswordException;
import com.google.firebase.firestore.FirebaseFirestoreException;
import com.jihed.comptacore.R;
import com.jihed.comptacore.data.ContactRepository;
import com.jihed.comptacore.util.Net;

public final class Ui {
    private Ui() {}

    /** Message d'erreur lisible en français pour l'utilisateur. */
    public static String errorText(Context c, Throwable t) {
        if (t instanceof ContactRepository.BlockedException) return t.getMessage();
        if (t instanceof FirebaseAuthUserCollisionException) return c.getString(R.string.err_email_in_use);
        if (t instanceof FirebaseAuthWeakPasswordException) return c.getString(R.string.err_weak_password);
        if (t instanceof FirebaseAuthInvalidCredentialsException
                || t instanceof FirebaseAuthInvalidUserException) {
            return c.getString(R.string.err_credentials);
        }
        if (t instanceof FirebaseNetworkException) return c.getString(R.string.err_network);
        if (t instanceof FirebaseFirestoreException) {
            FirebaseFirestoreException.Code code = ((FirebaseFirestoreException) t).getCode();
            if (code == FirebaseFirestoreException.Code.PERMISSION_DENIED) return c.getString(R.string.err_permission);
            if (code == FirebaseFirestoreException.Code.UNAVAILABLE) return c.getString(R.string.err_network);
            if (code == FirebaseFirestoreException.Code.FAILED_PRECONDITION) return c.getString(R.string.err_precondition);
        }
        return c.getString(R.string.err_generic);
    }

    /**
     * Écriture « hors ligne d'abord » : en ligne, on attend l'accusé du serveur (et on affiche l'erreur éventuelle) ;
     * hors ligne, Firestore a déjà enregistré l'écriture localement et la synchronisera au retour du réseau,
     * donc on ne bloque pas l'utilisateur (extension E4 du cahier des charges).
     */
    public static void write(BaseActivity a, Task<?> task, Runnable onDone) {
        if (!Net.isOnline(a)) {
            a.toast(R.string.msg_saved_offline);
            onDone.run();
            return;
        }
        a.setBusy(true);
        task.addOnCompleteListener(a, t -> {
            a.setBusy(false);
            if (t.isSuccessful()) {
                onDone.run();
            } else {
                a.showError(t.getException());
            }
        });
    }

    /** Opération qui exige le serveur (numérotation automatique, création d'entreprise, invitation acceptée). */
    public static void writeOnline(BaseActivity a, Task<?> task, Runnable onDone) {
        a.setBusy(true);
        task.addOnCompleteListener(a, t -> {
            a.setBusy(false);
            if (t.isSuccessful()) {
                onDone.run();
            } else {
                a.showError(t.getException());
            }
        });
    }

    public static void confirm(Context c, @StringRes int title, @StringRes int message,
                               @StringRes int positive, Runnable onYes) {
        new MaterialAlertDialogBuilder(c)
                .setTitle(title)
                .setMessage(message)
                .setNegativeButton(R.string.action_cancel, null)
                .setPositiveButton(positive, (DialogInterface d, int w) -> onYes.run())
                .show();
    }

    public static void confirm(Context c, String title, String message,
                               @StringRes int positive, Runnable onYes) {
        new MaterialAlertDialogBuilder(c)
                .setTitle(title)
                .setMessage(message)
                .setNegativeButton(R.string.action_cancel, null)
                .setPositiveButton(positive, (DialogInterface d, int w) -> onYes.run())
                .show();
    }

    public static void hideKeyboard(View v) {
        InputMethodManager imm = (InputMethodManager) v.getContext().getSystemService(Context.INPUT_METHOD_SERVICE);
        if (imm != null) imm.hideSoftInputFromWindow(v.getWindowToken(), 0);
    }

    public static String text(com.google.android.material.textfield.TextInputEditText et) {
        return et.getText() == null ? "" : et.getText().toString().trim();
    }
}
