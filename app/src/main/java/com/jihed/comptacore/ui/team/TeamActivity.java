package com.jihed.comptacore.ui.team;

import android.os.Bundle;
import android.util.Patterns;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.ArrayAdapter;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.appcompat.app.AlertDialog;
import androidx.recyclerview.widget.LinearLayoutManager;
import androidx.recyclerview.widget.RecyclerView;

import com.google.android.material.dialog.MaterialAlertDialogBuilder;
import com.jihed.comptacore.R;
import com.jihed.comptacore.core.Constants;
import com.jihed.comptacore.core.Session;
import com.jihed.comptacore.data.MemberRepository;
import com.jihed.comptacore.databinding.ActivityTeamBinding;
import com.jihed.comptacore.databinding.DialogInviteBinding;
import com.jihed.comptacore.databinding.ItemMemberBinding;
import com.jihed.comptacore.databinding.ItemPendingInviteBinding;
import com.jihed.comptacore.model.Invitation;
import com.jihed.comptacore.model.Member;
import com.jihed.comptacore.security.Permission;
import com.jihed.comptacore.security.Role;
import com.jihed.comptacore.ui.BaseActivity;
import com.jihed.comptacore.ui.Labels;
import com.jihed.comptacore.ui.Ui;
import com.jihed.comptacore.util.DateUtils;

import java.util.ArrayList;
import java.util.Collections;
import java.util.Date;
import java.util.List;
import java.util.Locale;

/** Équipe : membres, rôles, invitations par email, suspension, retrait, transfert de propriété. */
public class TeamActivity extends BaseActivity {

    private ActivityTeamBinding b;
    private final MemberRepository repo = new MemberRepository();
    private final MemberAdapter memberAdapter = new MemberAdapter();
    private final InviteAdapter inviteAdapter = new InviteAdapter();

    @Override
    protected void onCreate(@Nullable Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        if (!ensureSession()) return;
        if (!Session.get().can(Permission.MEMBER_MANAGE)) {
            toast(R.string.err_permission);
            finish();
            return;
        }
        b = ActivityTeamBinding.inflate(getLayoutInflater());
        setContentView(b.getRoot());
        setupToolbar(b.toolbar, true);

        b.rvMembers.setLayoutManager(new LinearLayoutManager(this));
        b.rvMembers.setNestedScrollingEnabled(false);
        b.rvMembers.setAdapter(memberAdapter);
        b.rvInvites.setLayoutManager(new LinearLayoutManager(this));
        b.rvInvites.setNestedScrollingEnabled(false);
        b.rvInvites.setAdapter(inviteAdapter);
        b.fabInvite.setOnClickListener(v -> showInviteDialog());

        repo.liveMembers().observe(this, r -> {
            if (r == null) return;
            if (r.isOk()) memberAdapter.set(r.data);
            else showError(r.error);
        });
        repo.liveInvitations().observe(this, r -> {
            if (r == null || !r.isOk()) return;
            List<Invitation> pending = new ArrayList<>();
            Date now = new Date();
            for (Invitation i : r.data) {
                if (Constants.INVITE_PENDING.equals(i.status)) pending.add(i);
            }
            inviteAdapter.set(pending, now);
            b.tvInvitesTitle.setVisibility(pending.isEmpty() ? View.GONE : View.VISIBLE);
            b.rvInvites.setVisibility(pending.isEmpty() ? View.GONE : View.VISIBLE);
        });
    }

    @Override
    protected void setBusy(boolean busy) {
        b.progress.setVisibility(busy ? View.VISIBLE : View.INVISIBLE);
        b.fabInvite.setEnabled(!busy);
    }

    // ---------------------------------------------------------------- invitation

    private void showInviteDialog() {
        final Role me = Session.get().role();
        final List<Role> roles = me.assignable();
        if (roles.isEmpty()) return;
        final DialogInviteBinding d = DialogInviteBinding.inflate(getLayoutInflater());
        final List<String> labels = new ArrayList<>();
        for (Role r : roles) labels.add(getString(Labels.role(r)));
        d.acRole.setAdapter(new ArrayAdapter<>(this, android.R.layout.simple_dropdown_item_1line, labels));
        final int[] selected = {roles.indexOf(Role.EMPLOYEE) >= 0 ? roles.indexOf(Role.EMPLOYEE) : 0};
        d.acRole.setText(labels.get(selected[0]), false);
        d.tvRoleHelp.setText(Labels.roleDescription(roles.get(selected[0])));
        d.acRole.setOnItemClickListener((p, v, pos, id) -> {
            selected[0] = pos;
            d.tvRoleHelp.setText(Labels.roleDescription(roles.get(pos)));
        });

        final AlertDialog dialog = new MaterialAlertDialogBuilder(this)
                .setTitle(R.string.team_invite_title)
                .setView(d.getRoot())
                .setNegativeButton(R.string.action_cancel, null)
                .setPositiveButton(R.string.team_invite_send, null)
                .create();
        dialog.setOnShowListener(x -> dialog.getButton(AlertDialog.BUTTON_POSITIVE).setOnClickListener(v -> {
            String email = Ui.text(d.etEmail).toLowerCase(Locale.ROOT);
            d.tilEmail.setError(null);
            if (!Patterns.EMAIL_ADDRESS.matcher(email).matches()) {
                d.tilEmail.setError(getString(R.string.err_email_invalid));
                return;
            }
            if (email.equals(Session.get().userEmail().toLowerCase(Locale.ROOT))) {
                d.tilEmail.setError(getString(R.string.team_invite_self));
                return;
            }
            dialog.dismiss();
            Ui.write(this, repo.invite(email, roles.get(selected[0])), () -> toast(R.string.team_invite_sent));
        }));
        dialog.show();
    }

    // ---------------------------------------------------------------- actions sur un membre

    private void showMemberActions(final Member m) {
        final Session s = Session.get();
        final Role me = s.role();
        final Role target = Role.fromKey(m.role);
        if (m.uid.equals(s.uid())) {
            toast(R.string.team_self_hint);
            return;
        }
        if (!me.canManage(target)) {
            toast(R.string.team_cannot_manage);
            return;
        }
        final boolean active = Constants.STATUS_ACTIVE.equals(m.status);
        final List<String> items = new ArrayList<>();
        final List<Runnable> actions = new ArrayList<>();

        items.add(getString(R.string.team_change_role));
        actions.add(() -> chooseRole(m));
        items.add(getString(active ? R.string.team_suspend : R.string.team_reactivate));
        actions.add(() -> Ui.write(this, repo.setStatus(m, active ? Constants.STATUS_DISABLED : Constants.STATUS_ACTIVE),
                () -> {}));
        if (me.can(Permission.OWNERSHIP_TRANSFER) && active) {
            items.add(getString(R.string.team_transfer));
            actions.add(() -> Ui.confirm(this, getString(R.string.team_transfer_title),
                    getString(R.string.team_transfer_message, m.name), R.string.team_transfer_confirm,
                    () -> Ui.write(this, repo.transferOwnership(m), () -> toast(R.string.team_transferred))));
        }
        items.add(getString(R.string.team_remove));
        actions.add(() -> Ui.confirm(this, getString(R.string.team_remove_title),
                getString(R.string.team_remove_message, m.name), R.string.team_remove,
                () -> Ui.write(this, repo.remove(m), () -> {})));

        new MaterialAlertDialogBuilder(this)
                .setTitle(m.name == null ? m.email : m.name)
                .setItems(items.toArray(new String[0]), (dlg, which) -> actions.get(which).run())
                .show();
    }

    private void chooseRole(final Member m) {
        final List<Role> roles = Session.get().role().assignable();
        final String[] labels = new String[roles.size()];
        int current = -1;
        for (int i = 0; i < roles.size(); i++) {
            labels[i] = getString(Labels.role(roles.get(i)));
            if (roles.get(i).key.equals(m.role)) current = i;
        }
        new MaterialAlertDialogBuilder(this)
                .setTitle(R.string.team_change_role)
                .setSingleChoiceItems(labels, current, (dlg, which) -> {
                    dlg.dismiss();
                    Role chosen = roles.get(which);
                    if (!chosen.key.equals(m.role)) Ui.write(this, repo.setRole(m, chosen), () -> {});
                })
                .setNegativeButton(R.string.action_cancel, null)
                .show();
    }

    // ---------------------------------------------------------------- adaptateurs

    private class MemberAdapter extends RecyclerView.Adapter<MemberAdapter.VH> {
        private final List<Member> items = new ArrayList<>();

        void set(List<Member> list) {
            items.clear();
            items.addAll(list);
            // Le gérant d'abord, puis par rôle, puis par nom.
            Collections.sort(items, (x, y) -> {
                int c = Integer.compare(Role.fromKey(x.role).ordinal(), Role.fromKey(y.role).ordinal());
                if (c != 0) return c;
                String nx = x.name == null ? "" : x.name.toLowerCase(Locale.ROOT);
                String ny = y.name == null ? "" : y.name.toLowerCase(Locale.ROOT);
                return nx.compareTo(ny);
            });
            notifyDataSetChanged();
        }

        @NonNull
        @Override
        public VH onCreateViewHolder(@NonNull ViewGroup parent, int viewType) {
            return new VH(ItemMemberBinding.inflate(LayoutInflater.from(parent.getContext()), parent, false));
        }

        @Override
        public void onBindViewHolder(@NonNull VH h, int position) {
            final Member m = items.get(position);
            String name = m.name == null || m.name.isEmpty() ? (m.email == null ? "?" : m.email) : m.name;
            h.b.tvName.setText(name);
            h.b.tvInitial.setText(name.substring(0, 1).toUpperCase(Locale.ROOT));
            h.b.tvEmail.setText(m.email);
            h.b.tvRole.setText(Labels.roleOf(m.role));
            boolean active = Constants.STATUS_ACTIVE.equals(m.status);
            h.b.tvStatus.setVisibility(active ? View.GONE : View.VISIBLE);
            h.b.getRoot().setAlpha(active ? 1f : 0.6f);
            h.b.getRoot().setOnClickListener(v -> showMemberActions(m));
        }

        @Override
        public int getItemCount() {
            return items.size();
        }

        class VH extends RecyclerView.ViewHolder {
            final ItemMemberBinding b;

            VH(ItemMemberBinding b) {
                super(b.getRoot());
                this.b = b;
            }
        }
    }

    private class InviteAdapter extends RecyclerView.Adapter<InviteAdapter.VH> {
        private final List<Invitation> items = new ArrayList<>();
        private Date now = new Date();

        void set(List<Invitation> list, Date now) {
            items.clear();
            items.addAll(list);
            this.now = now;
            notifyDataSetChanged();
        }

        @NonNull
        @Override
        public VH onCreateViewHolder(@NonNull ViewGroup parent, int viewType) {
            return new VH(ItemPendingInviteBinding.inflate(LayoutInflater.from(parent.getContext()), parent, false));
        }

        @Override
        public void onBindViewHolder(@NonNull VH h, int position) {
            final Invitation inv = items.get(position);
            boolean expired = inv.expiresAt != null && inv.expiresAt.toDate().before(now);
            h.b.tvEmail.setText(inv.email);
            h.b.tvInfo.setText(expired
                    ? getString(R.string.team_invite_expired, getString(Labels.roleOf(inv.role)))
                    : getString(R.string.team_invite_pending, getString(Labels.roleOf(inv.role)),
                    DateUtils.date(inv.expiresAt)));
            h.b.btnRevoke.setOnClickListener(v -> Ui.confirm(TeamActivity.this, R.string.team_revoke_title,
                    R.string.team_revoke_message, R.string.team_revoke,
                    () -> Ui.write(TeamActivity.this, repo.revoke(inv), () -> {})));
        }

        @Override
        public int getItemCount() {
            return items.size();
        }

        class VH extends RecyclerView.ViewHolder {
            final ItemPendingInviteBinding b;

            VH(ItemPendingInviteBinding b) {
                super(b.getRoot());
                this.b = b;
            }
        }
    }
}
