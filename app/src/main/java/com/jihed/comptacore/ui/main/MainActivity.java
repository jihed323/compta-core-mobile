package com.jihed.comptacore.ui.main;

import android.content.Intent;
import android.os.Bundle;
import android.view.View;

import androidx.activity.OnBackPressedCallback;
import androidx.annotation.IdRes;
import androidx.annotation.Nullable;
import androidx.fragment.app.Fragment;
import androidx.fragment.app.FragmentManager;
import androidx.fragment.app.FragmentTransaction;
import androidx.lifecycle.ViewModelProvider;

import com.jihed.comptacore.R;
import com.jihed.comptacore.core.Session;
import com.jihed.comptacore.databinding.ActivityMainBinding;
import com.jihed.comptacore.ui.BaseActivity;
import com.jihed.comptacore.ui.contacts.ContactsFragment;
import com.jihed.comptacore.ui.dashboard.DashboardFragment;
import com.jihed.comptacore.ui.invoices.InvoicesFragment;
import com.jihed.comptacore.ui.more.MoreFragment;
import com.jihed.comptacore.ui.transactions.TransactionsFragment;
import com.jihed.comptacore.ui.workspace.WorkspaceActivity;
import com.jihed.comptacore.util.Net;

/** Écran principal : barre de navigation basse + 5 onglets conservés en vie (temps réel sur tous les onglets). */
public class MainActivity extends BaseActivity {

    private static final String TAG_DASH = "tab_dashboard";
    private static final String TAG_TX = "tab_transactions";
    private static final String TAG_INV = "tab_invoices";
    private static final String TAG_CONTACTS = "tab_contacts";
    private static final String TAG_MORE = "tab_more";
    private static final String[] TAGS = {TAG_DASH, TAG_TX, TAG_INV, TAG_CONTACTS, TAG_MORE};

    private ActivityMainBinding b;

    @Override
    protected void onCreate(@Nullable Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        if (!ensureSession()) return;
        b = ActivityMainBinding.inflate(getLayoutInflater());
        setContentView(b.getRoot());

        // Initialise le ViewModel partagé avant les fragments.
        new ViewModelProvider(this).get(MainViewModel.class);

        FragmentManager fm = getSupportFragmentManager();
        if (savedInstanceState == null) {
            fm.beginTransaction()
                    .setReorderingAllowed(true)
                    .add(R.id.fragmentContainer, new DashboardFragment(), TAG_DASH)
                    .add(R.id.fragmentContainer, new TransactionsFragment(), TAG_TX)
                    .add(R.id.fragmentContainer, new InvoicesFragment(), TAG_INV)
                    .add(R.id.fragmentContainer, new ContactsFragment(), TAG_CONTACTS)
                    .add(R.id.fragmentContainer, new MoreFragment(), TAG_MORE)
                    .commitNow();
            showTab(TAG_DASH);
        }

        b.bottomNav.setOnItemSelectedListener(item -> {
            int id = item.getItemId();
            if (id == R.id.navDashboard) showTab(TAG_DASH);
            else if (id == R.id.navTransactions) showTab(TAG_TX);
            else if (id == R.id.navInvoices) showTab(TAG_INV);
            else if (id == R.id.navContacts) showTab(TAG_CONTACTS);
            else if (id == R.id.navMore) showTab(TAG_MORE);
            else return false;
            return true;
        });

        // Retour : depuis un autre onglet, on revient d'abord au tableau de bord.
        getOnBackPressedDispatcher().addCallback(this, new OnBackPressedCallback(true) {
            @Override
            public void handleOnBackPressed() {
                if (b.bottomNav.getSelectedItemId() != R.id.navDashboard) {
                    b.bottomNav.setSelectedItemId(R.id.navDashboard);
                } else {
                    setEnabled(false);
                    getOnBackPressedDispatcher().onBackPressed();
                }
            }
        });

        // Accès retiré ou suspendu pendant l'utilisation : retour au choix de l'entreprise.
        Session.get().accessLost().observe(this, lost -> {
            if (lost != null && lost) {
                toast(R.string.err_no_access);
                Intent i = new Intent(this, WorkspaceActivity.class);
                i.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_CLEAR_TASK);
                startActivity(i);
                finish();
            }
        });

        Net.live(this).observe(this, online ->
                b.offlineBanner.setVisibility(online != null && !online ? View.VISIBLE : View.GONE));
    }

    private void showTab(String tag) {
        FragmentManager fm = getSupportFragmentManager();
        FragmentTransaction ft = fm.beginTransaction().setReorderingAllowed(true);
        for (String t : TAGS) {
            Fragment f = fm.findFragmentByTag(t);
            if (f == null) continue;
            if (t.equals(tag)) ft.show(f);
            else ft.hide(f);
        }
        ft.commit();
    }

    /** Permet à un fragment (bouton « Voir tout ») de changer d'onglet. */
    public void selectTab(@IdRes int navId) {
        b.bottomNav.setSelectedItemId(navId);
    }
}
