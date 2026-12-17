package com.jihed.comptacore.ui.workspace;

import android.content.Intent;
import android.os.Bundle;
import android.util.Log;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.ArrayAdapter;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.appcompat.app.AlertDialog;
import androidx.recyclerview.widget.LinearLayoutManager;
import androidx.recyclerview.widget.RecyclerView;

import com.google.android.gms.tasks.Task;
import com.google.android.gms.tasks.Tasks;
import com.google.android.material.dialog.MaterialAlertDialogBuilder;
import com.google.firebase.auth.FirebaseAuth;
import com.google.firebase.auth.FirebaseUser;
import com.jihed.comptacore.R;
import com.jihed.comptacore.core.Constants;
import com.jihed.comptacore.core.Session;
import com.jihed.comptacore.data.AuthRepository;
import com.jihed.comptacore.data.WorkspaceRepository;
import com.jihed.comptacore.databinding.ActivityWorkspaceBinding;
import com.jihed.comptacore.databinding.DialogCreateCompanyBinding;
import com.jihed.comptacore.databinding.ItemInvitationBinding;
import com.jihed.comptacore.databinding.ItemWorkspaceBinding;
import com.jihed.comptacore.model.Invitation;
import com.jihed.comptacore.ui.BaseActivity;
import com.jihed.comptacore.ui.Labels;
import com.jihed.comptacore.ui.Router;
import com.jihed.comptacore.ui.Ui;
import com.jihed.comptacore.ui.main.MainActivity;
import com.jihed.comptacore.util.Money;
import com.jihed.comptacore.util.Net;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

/**
 * Choix de l'espace de travail : mes entreprises, invitations reçues, création d'une entreprise.
 * Comme dans QuickBooks / Xero / Odoo, un utilisateur peut appartenir à plusieurs entreprises avec un rôle différent dans chacune.
 */
public class WorkspaceActivity extends BaseActivity {
    public static final String EXTRA_AUTO_OPEN = "autoOpen";

    private ActivityWorkspaceBinding b;
    private final WorkspaceRepository repo = new WorkspaceRepository();
    private final AuthRepository auth = new AuthRepository();
    private final WorkspaceAdapter wsAdapter = new WorkspaceAdapter();
    private final InviteAdapter inviteAdapter = new InviteAdapter();
    private boolean autoOpen;
    private boolean opening;

    @Override
    protected void onCreate(@Nullable Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        b = ActivityWorkspaceBinding.inflate(getLayoutInflater());
        setContentView(b.getRoot());

        FirebaseUser u = FirebaseAuth.getInstance().getCurrentUser();
        if (u == null || !u.isEmailVerified()) {
            Router.start(this);
            return;
        }
        autoOpen = getIntent().getBooleanExtra(EXTRA_AUTO_OPEN, false) && savedInstanceState == null;

        setupToolbar(b.toolbar, false);
        b.tvUser.setText(getString(R.string.ws_signed_in_as, u.getEmail()));

        b.rvWorkspaces.setLayoutManager(new LinearLayoutManager(this));
        b.rvWorkspaces.setAdapter(wsAdapter);
        b.rvInvites.setLayoutManager(new LinearLayoutManager(this));
        b.rvInvites.setAdapter(inviteAdapter);

        b.btnCreate.setOnClickListener(v -> showCreateDialog());
        b.btnRefresh.setOnClickListener(v -> load());
        b.btnSignOut.setOnClickListener(v -> {
            setBusy(true);
            auth.signOut().addOnCompleteListener(this, t -> Router.start(this));
        });
        load();
    }

    @Override
    protected void setBusy(boolean busy) {
        b.progress.setVisibility(busy ? View.VISIBLE : View.INVISIBLE);
        b.btnCreate.setEnabled(!busy);
        b.btnSignOut.setEnabled(!busy);
        b.btnRefresh.setEnabled(!busy);
    }

    private String displayName() {
        FirebaseUser u = FirebaseAuth.getInstance().getCurrentUser();
        if (u == null) return "";
        if (u.getDisplayName() != null && !u.getDisplayName().trim().isEmpty()) return u.getDisplayName();
        return u.getEmail() == null ? "" : u.getEmail();
    }

    // ---------------------------------------------------------------- chargement

    private void load() {
        FirebaseUser u = FirebaseAuth.getInstance().getCurrentUser();
        if (u == null || u.getEmail() == null) return;
        setBusy(true);
        final Task<List<WorkspaceRepository.Workspace>> t1 = repo.myWorkspaces(u.getUid());
        final Task<List<Invitation>> t2 = repo.pendingInvitations(u.getEmail().toLowerCase(Locale.ROOT));
        Tasks.whenAllComplete(t1, t2).addOnCompleteListener(this, t -> {
            setBusy(false);
            List<WorkspaceRepository.Workspace> ws = new ArrayList<>();
            List<Invitation> invites = new ArrayList<>();
            if (t1.isSuccessful()) {
                ws = t1.getResult();
            } else {
                Log.w("Workspace", "memberships", t1.getException());
                showError(t1.getException());
            }
            if (t2.isSuccessful()) {
                invites = t2.getResult();
            } else {
                Log.w("Workspace", "invitations (index collectionGroup déployé ?)", t2.getException());
                toast(R.string.err_invites_load);
            }
            wsAdapter.set(ws);
            inviteAdapter.set(invites);
            b.tvNoWorkspace.setVisibility(ws.isEmpty() ? View.VISIBLE : View.GONE);
            b.rvWorkspaces.setVisibility(ws.isEmpty() ? View.GONE : View.VISIBLE);
            b.invitesGroup.setVisibility(invites.isEmpty() ? View.GONE : View.VISIBLE);
            maybeAutoOpen(ws, invites);
        });
    }

    private void maybeAutoOpen(List<WorkspaceRepository.Workspace> ws, List<Invitation> invites) {
        if (!autoOpen || opening) return;
        autoOpen = false;
        String last = Session.get().lastCompanyId();
        WorkspaceRepository.Workspace pick = null;
        List<WorkspaceRepository.Workspace> active = new ArrayList<>();
        for (WorkspaceRepository.Workspace w : ws) {
            if (Constants.STATUS_ACTIVE.equals(w.status)) active.add(w);
        }
        for (WorkspaceRepository.Workspace w : active) {
            if (w.companyId.equals(last)) pick = w;
        }
        if (pick == null && active.size() == 1 && invites.isEmpty()) pick = active.get(0);
        if (pick != null) open(pick.companyId);
    }

    private void open(String companyId) {
        opening = true;
        setBusy(true);
        Session.get().open(companyId, new Session.OpenCallback() {
            @Override
            public void onReady() {
                startActivity(new Intent(WorkspaceActivity.this, MainActivity.class));
                finish();
            }

            @Override
            public void onError(int message) {
                opening = false;
                setBusy(false);
                toast(message);
                load();
            }
        });
    }

    // ---------------------------------------------------------------- création / invitation

    private void showCreateDialog() {
        final DialogCreateCompanyBinding d = DialogCreateCompanyBinding.inflate(getLayoutInflater());
        d.acCurrency.setAdapter(new ArrayAdapter<>(this, android.R.layout.simple_dropdown_item_1line, Constants.CURRENCIES));
        d.acCurrency.setText(Constants.DEFAULT_CURRENCY, false);

        final AlertDialog dialog = new MaterialAlertDialogBuilder(this)
                .setTitle(R.string.ws_create_title)
                .setView(d.getRoot())
                .setNegativeButton(R.string.action_cancel, null)
                .setPositiveButton(R.string.ws_create_btn, null)
                .create();
        dialog.setOnShowListener(x -> dialog.getButton(AlertDialog.BUTTON_POSITIVE).setOnClickListener(v -> {
            String name = Ui.text(d.etName);
            String address = Ui.text(d.etAddress);
            String currency = d.acCurrency.getText().toString().trim();
            d.tilName.setError(null);
            d.tilOpening.setError(null);
            if (name.length() < 2) {
                d.tilName.setError(getString(R.string.err_name_required));
                return;
            }
            long opening = 0;
            String raw = Ui.text(d.etOpening);
            if (!raw.isEmpty()) {
                try {
                    opening = Money.parse(raw, currency);
                } catch (NumberFormatException e) {
                    d.tilOpening.setError(getString(R.string.err_amount_invalid));
                    return;
                }
            }
            if (!Net.isOnline(this)) {
                toast(R.string.err_online_required);
                return;
            }
            dialog.dismiss();
            createCompany(name, address, currency, opening);
        }));
        dialog.show();
    }

    private void createCompany(String name, String address, String currency, long openingMinor) {
        FirebaseUser u = FirebaseAuth.getInstance().getCurrentUser();
        if (u == null) return;
        setBusy(true);
        repo.createCompany(name, address, currency, openingMinor, u.getUid(), displayName(),
                        u.getEmail() == null ? "" : u.getEmail())
                .addOnCompleteListener(this, t -> {
                    if (t.isSuccessful()) {
                        open(t.getResult());
                    } else {
                        setBusy(false);
                        showError(t.getException());
                    }
                });
    }

    private void accept(Invitation inv) {
        FirebaseUser u = FirebaseAuth.getInstance().getCurrentUser();
        if (u == null) return;
        Ui.writeOnline(this,
                repo.acceptInvitation(inv, u.getUid(), displayName(), u.getEmail() == null ? "" : u.getEmail()),
                () -> open(inv.companyId));
    }

    // ---------------------------------------------------------------- adaptateurs

    private class WorkspaceAdapter extends RecyclerView.Adapter<WorkspaceAdapter.VH> {
        private final List<WorkspaceRepository.Workspace> items = new ArrayList<>();

        void set(List<WorkspaceRepository.Workspace> list) {
            items.clear();
            items.addAll(list);
            notifyDataSetChanged();
        }

        @NonNull
        @Override
        public VH onCreateViewHolder(@NonNull ViewGroup parent, int viewType) {
            return new VH(ItemWorkspaceBinding.inflate(LayoutInflater.from(parent.getContext()), parent, false));
        }

        @Override
        public void onBindViewHolder(@NonNull VH h, int position) {
            final WorkspaceRepository.Workspace w = items.get(position);
            boolean active = Constants.STATUS_ACTIVE.equals(w.status);
            h.b.tvName.setText(w.companyName == null ? "—" : w.companyName);
            h.b.tvRole.setText(Labels.roleOf(w.role));
            h.b.tvStatus.setVisibility(active ? View.GONE : View.VISIBLE);
            h.b.getRoot().setAlpha(active ? 1f : 0.55f);
            h.b.getRoot().setOnClickListener(v -> {
                if (active) open(w.companyId);
                else toast(R.string.err_no_access);
            });
        }

        @Override
        public int getItemCount() {
            return items.size();
        }

        class VH extends RecyclerView.ViewHolder {
            final ItemWorkspaceBinding b;

            VH(ItemWorkspaceBinding b) {
                super(b.getRoot());
                this.b = b;
            }
        }
    }

    private class InviteAdapter extends RecyclerView.Adapter<InviteAdapter.VH> {
        private final List<Invitation> items = new ArrayList<>();

        void set(List<Invitation> list) {
            items.clear();
            items.addAll(list);
            notifyDataSetChanged();
        }

        @NonNull
        @Override
        public VH onCreateViewHolder(@NonNull ViewGroup parent, int viewType) {
            return new VH(ItemInvitationBinding.inflate(LayoutInflater.from(parent.getContext()), parent, false));
        }

        @Override
        public void onBindViewHolder(@NonNull VH h, int position) {
            final Invitation inv = items.get(position);
            h.b.tvCompany.setText(inv.companyName == null ? "—" : inv.companyName);
            h.b.tvInfo.setText(getString(R.string.invite_info, getString(Labels.roleOf(inv.role)),
                    inv.invitedByName == null ? "—" : inv.invitedByName));
            h.b.btnAccept.setOnClickListener(v -> accept(inv));
        }

        @Override
        public int getItemCount() {
            return items.size();
        }

        class VH extends RecyclerView.ViewHolder {
            final ItemInvitationBinding b;

            VH(ItemInvitationBinding b) {
                super(b.getRoot());
                this.b = b;
            }
        }
    }
}
