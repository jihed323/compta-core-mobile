package com.jihed.comptacore.ui;

import android.view.View;
import android.widget.Toast;

import androidx.activity.EdgeToEdge;
import androidx.annotation.Nullable;
import androidx.annotation.StringRes;
import androidx.appcompat.app.AppCompatActivity;
import androidx.core.graphics.Insets;
import androidx.core.view.ViewCompat;
import androidx.core.view.WindowInsetsCompat;
import android.os.Bundle;

import com.google.android.material.appbar.MaterialToolbar;
import com.jihed.comptacore.core.Session;

/** Base commune : affichage bord à bord (Android 15+), barre d'outils, garde de session, messages d'erreur. */
public abstract class BaseActivity extends AppCompatActivity {

    @Override
    protected void onCreate(@Nullable Bundle savedInstanceState) {
        EdgeToEdge.enable(this);
        super.onCreate(savedInstanceState);
    }

    @Override
    public void setContentView(View view) {
        super.setContentView(view);
        View content = findViewById(android.R.id.content);
        ViewCompat.setOnApplyWindowInsetsListener(content, (v, insets) -> {
            Insets bars = insets.getInsets(WindowInsetsCompat.Type.systemBars()
                    | WindowInsetsCompat.Type.displayCutout());
            Insets ime = insets.getInsets(WindowInsetsCompat.Type.ime());
            v.setPadding(bars.left, bars.top, bars.right, Math.max(bars.bottom, ime.bottom));
            return WindowInsetsCompat.CONSUMED;
        });
    }

    protected void setupToolbar(MaterialToolbar toolbar, boolean showUp) {
        setSupportActionBar(toolbar);
        if (showUp && getSupportActionBar() != null) {
            getSupportActionBar().setDisplayHomeAsUpEnabled(true);
        }
    }

    @Override
    public boolean onSupportNavigateUp() {
        getOnBackPressedDispatcher().onBackPressed();
        return true;
    }

    /**
     * À appeler en tête de onCreate des écrans qui exigent une entreprise ouverte. Si le processus a été
     * recréé par Android (la session en mémoire est perdue), on repasse par le routeur au lieu de planter.
     *
     * @return false si l'écran doit s'arrêter là
     */
    protected boolean ensureSession() {
        if (Session.get().isReady()) return true;
        Router.start(this);
        return false;
    }

    /** Active / désactive l'état « opération en cours » (indicateur de progression, boutons). */
    protected void setBusy(boolean busy) {
    }

    protected void toast(@StringRes int res) {
        Toast.makeText(this, res, Toast.LENGTH_SHORT).show();
    }

    protected void toast(String text) {
        Toast.makeText(this, text, Toast.LENGTH_LONG).show();
    }

    protected void showError(Throwable t) {
        toast(Ui.errorText(this, t));
    }
}
