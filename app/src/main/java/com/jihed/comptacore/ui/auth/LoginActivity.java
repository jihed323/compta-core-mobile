package com.jihed.comptacore.ui.auth;

import android.os.Bundle;
import android.util.Patterns;
import android.view.View;

import androidx.annotation.Nullable;

import com.google.firebase.auth.FirebaseAuth;
import com.jihed.comptacore.R;
import com.jihed.comptacore.data.AuthRepository;
import com.jihed.comptacore.databinding.ActivityLoginBinding;
import com.jihed.comptacore.ui.BaseActivity;
import com.jihed.comptacore.ui.Router;
import com.jihed.comptacore.ui.Ui;

/** F1 : connexion, inscription et mot de passe oublié (Firebase Authentication, email / mot de passe). */
public class LoginActivity extends BaseActivity {

    private ActivityLoginBinding b;
    private final AuthRepository auth = new AuthRepository();
    private boolean registerMode;

    @Override
    protected void onCreate(@Nullable Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        b = ActivityLoginBinding.inflate(getLayoutInflater());
        setContentView(b.getRoot());

        if (FirebaseAuth.getInstance().getCurrentUser() != null) {
            Router.start(this);
            return;
        }

        if (savedInstanceState != null) registerMode = savedInstanceState.getBoolean("register", false);
        render();

        b.btnSubmit.setOnClickListener(v -> submit());
        b.btnToggle.setOnClickListener(v -> {
            registerMode = !registerMode;
            render();
        });
        b.btnForgot.setOnClickListener(v -> forgotPassword());
    }

    @Override
    protected void onSaveInstanceState(android.os.Bundle outState) {
        super.onSaveInstanceState(outState);
        outState.putBoolean("register", registerMode);
    }

    private void render() {
        b.tilName.setVisibility(registerMode ? View.VISIBLE : View.GONE);
        b.btnForgot.setVisibility(registerMode ? View.GONE : View.VISIBLE);
        b.tvSubtitle.setText(registerMode ? R.string.login_subtitle_register : R.string.login_subtitle_login);
        b.btnSubmit.setText(registerMode ? R.string.login_btn_register : R.string.login_btn_login);
        b.btnToggle.setText(registerMode ? R.string.login_toggle_to_login : R.string.login_toggle_to_register);
        b.tilName.setError(null);
        b.tilEmail.setError(null);
        b.tilPassword.setError(null);
    }

    @Override
    protected void setBusy(boolean busy) {
        b.progress.setVisibility(busy ? View.VISIBLE : View.INVISIBLE);
        b.btnSubmit.setEnabled(!busy);
        b.btnToggle.setEnabled(!busy);
        b.btnForgot.setEnabled(!busy);
    }

    private void submit() {
        Ui.hideKeyboard(b.getRoot());
        String name = Ui.text(b.etName);
        String email = Ui.text(b.etEmail);
        String password = b.etPassword.getText() == null ? "" : b.etPassword.getText().toString();

        boolean ok = true;
        b.tilName.setError(null);
        b.tilEmail.setError(null);
        b.tilPassword.setError(null);
        if (registerMode && name.length() < 2) {
            b.tilName.setError(getString(R.string.err_name_required));
            ok = false;
        }
        if (!Patterns.EMAIL_ADDRESS.matcher(email).matches()) {
            b.tilEmail.setError(getString(R.string.err_email_invalid));
            ok = false;
        }
        if (registerMode && password.length() < 8) {
            b.tilPassword.setError(getString(R.string.err_password_short));
            ok = false;
        } else if (!registerMode && password.isEmpty()) {
            b.tilPassword.setError(getString(R.string.err_password_required));
            ok = false;
        }
        if (!ok) return;

        setBusy(true);
        if (registerMode) {
            auth.register(name, email, password).addOnCompleteListener(this, t -> {
                setBusy(false);
                if (t.isSuccessful()) Router.start(this);
                else showError(t.getException());
            });
        } else {
            auth.signIn(email, password).addOnCompleteListener(this, t -> {
                setBusy(false);
                if (t.isSuccessful()) Router.start(this);
                else showError(t.getException());
            });
        }
    }

    private void forgotPassword() {
        String email = Ui.text(b.etEmail);
        if (!Patterns.EMAIL_ADDRESS.matcher(email).matches()) {
            b.tilEmail.setError(getString(R.string.err_email_invalid));
            return;
        }
        setBusy(true);
        auth.sendPasswordReset(email).addOnCompleteListener(this, t -> {
            setBusy(false);
            // Message identique que le compte existe ou non (pas d'énumération de comptes).
            toast(R.string.msg_reset_sent);
        });
    }
}
