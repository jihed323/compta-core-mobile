package com.jihed.comptacore.ui.auth;

import android.os.Bundle;
import android.os.CountDownTimer;
import android.view.View;

import androidx.annotation.Nullable;

import com.google.firebase.auth.FirebaseAuth;
import com.google.firebase.auth.FirebaseUser;
import com.jihed.comptacore.R;
import com.jihed.comptacore.data.AuthRepository;
import com.jihed.comptacore.databinding.ActivityVerifyEmailBinding;
import com.jihed.comptacore.ui.BaseActivity;
import com.jihed.comptacore.ui.Router;

/** L'email doit être vérifié avant d'accéder aux données : c'est ce qui rend les invitations sûres. */
public class VerifyEmailActivity extends BaseActivity {

    private ActivityVerifyEmailBinding b;
    private final AuthRepository auth = new AuthRepository();
    private CountDownTimer cooldown;

    @Override
    protected void onCreate(@Nullable Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        b = ActivityVerifyEmailBinding.inflate(getLayoutInflater());
        setContentView(b.getRoot());

        FirebaseUser u = FirebaseAuth.getInstance().getCurrentUser();
        if (u == null || u.isEmailVerified()) {
            Router.start(this);
            return;
        }
        b.tvEmail.setText(u.getEmail());

        b.btnChecked.setOnClickListener(v -> check(true));
        b.btnResend.setOnClickListener(v -> resend());
        b.btnSwitch.setOnClickListener(v -> {
            setBusy(true);
            auth.signOut().addOnCompleteListener(this, t -> Router.start(this));
        });
    }

    @Override
    protected void onResume() {
        super.onResume();
        // L'utilisateur revient souvent de sa boîte mail : on vérifie sans le lui demander.
        if (FirebaseAuth.getInstance().getCurrentUser() != null) check(false);
    }

    @Override
    protected void onDestroy() {
        if (cooldown != null) cooldown.cancel();
        super.onDestroy();
    }

    @Override
    protected void setBusy(boolean busy) {
        b.progress.setVisibility(busy ? View.VISIBLE : View.INVISIBLE);
        b.btnChecked.setEnabled(!busy);
        b.btnSwitch.setEnabled(!busy);
    }

    private void check(boolean manual) {
        if (manual) setBusy(true);
        auth.reload().addOnCompleteListener(this, t -> {
            if (manual) setBusy(false);
            FirebaseUser u = FirebaseAuth.getInstance().getCurrentUser();
            if (t.isSuccessful() && u != null && u.isEmailVerified()) {
                Router.start(this);
            } else if (manual) {
                toast(R.string.msg_not_verified_yet);
            }
        });
    }

    private void resend() {
        b.btnResend.setEnabled(false);
        auth.sendVerification().addOnCompleteListener(this, t -> {
            if (t.isSuccessful()) toast(R.string.msg_verification_sent);
            else showError(t.getException());
        });
        cooldown = new CountDownTimer(30_000, 1_000) {
            @Override
            public void onTick(long ms) {
                b.btnResend.setText(getString(R.string.verify_resend_wait, ms / 1000));
            }

            @Override
            public void onFinish() {
                b.btnResend.setText(R.string.verify_resend);
                b.btnResend.setEnabled(true);
            }
        }.start();
    }
}
