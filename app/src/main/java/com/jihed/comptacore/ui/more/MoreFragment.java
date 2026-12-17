package com.jihed.comptacore.ui.more;

import android.content.Intent;
import android.os.Bundle;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.fragment.app.Fragment;

import com.jihed.comptacore.BuildConfig;
import com.jihed.comptacore.R;
import com.jihed.comptacore.core.Session;
import com.jihed.comptacore.data.AuthRepository;
import com.jihed.comptacore.data.MemberRepository;
import com.jihed.comptacore.databinding.FragmentMoreBinding;
import com.jihed.comptacore.model.Company;
import com.jihed.comptacore.security.Permission;
import com.jihed.comptacore.security.Role;
import com.jihed.comptacore.ui.Labels;
import com.jihed.comptacore.ui.Router;
import com.jihed.comptacore.ui.Ui;
import com.jihed.comptacore.ui.audit.AuditActivity;
import com.jihed.comptacore.ui.settings.CategoriesActivity;
import com.jihed.comptacore.ui.settings.CompanySettingsActivity;
import com.jihed.comptacore.ui.team.TeamActivity;
import com.jihed.comptacore.ui.workspace.WorkspaceActivity;
import com.jihed.comptacore.util.Net;

/** Profil et paramètres : entreprise, équipe, catégories, audit, changement d'entreprise, déconnexion. */
public class MoreFragment extends Fragment {

    private FragmentMoreBinding b;
    private final AuthRepository auth = new AuthRepository();
    private final MemberRepository members = new MemberRepository();

    @Nullable
    @Override
    public View onCreateView(@NonNull LayoutInflater inflater, @Nullable ViewGroup container, @Nullable Bundle state) {
        b = FragmentMoreBinding.inflate(inflater, container, false);
        return b.getRoot();
    }

    @Override
    public void onViewCreated(@NonNull View view, @Nullable Bundle state) {
        super.onViewCreated(view, state);

        b.tvVersion.setText(getString(R.string.more_version, BuildConfig.VERSION_NAME));

        b.rowCompany.setOnClickListener(v -> startActivity(new Intent(requireContext(), CompanySettingsActivity.class)));
        b.rowTeam.setOnClickListener(v -> startActivity(new Intent(requireContext(), TeamActivity.class)));
        b.rowCategories.setOnClickListener(v -> startActivity(new Intent(requireContext(), CategoriesActivity.class)));
        b.rowAudit.setOnClickListener(v -> startActivity(new Intent(requireContext(), AuditActivity.class)));
        b.rowSwitch.setOnClickListener(v -> {
            Session.get().close();
            Session.get().forgetLastCompany();
            Intent i = new Intent(requireContext(), WorkspaceActivity.class);
            i.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_CLEAR_TASK);
            startActivity(i);
            requireActivity().finish();
        });
        b.rowLeave.setOnClickListener(v -> Ui.confirm(requireContext(), R.string.leave_title, R.string.leave_message,
                R.string.leave_confirm, this::leave));
        b.rowSignOut.setOnClickListener(v -> {
            if (!Net.isOnline(requireContext())) {
                Ui.confirm(requireContext(), R.string.signout_title, R.string.signout_offline_warning,
                        R.string.more_sign_out, this::signOut);
            } else {
                signOut();
            }
        });

        Session.get().companyLive().observe(getViewLifecycleOwner(), c -> render());
        Session.get().memberLive().observe(getViewLifecycleOwner(), m -> render());
        render();
    }

    @Override
    public void onDestroyView() {
        super.onDestroyView();
        b = null;
    }

    private void render() {
        if (b == null) return;
        Session s = Session.get();
        Company c = s.company();
        Role role = s.role();
        b.tvUserName.setText(s.userName());
        b.tvUserEmail.setText(s.userEmail());
        b.tvUserRole.setText(Labels.role(role));
        b.tvCompanyName.setText(c == null || c.name == null ? "" : c.name);
        b.tvCurrency.setText(getString(R.string.more_currency, s.currency()));

        b.rowCompany.setVisibility(s.can(Permission.COMPANY_EDIT) ? View.VISIBLE : View.GONE);
        b.rowTeam.setVisibility(s.can(Permission.MEMBER_MANAGE) ? View.VISIBLE : View.GONE);
        b.rowCategories.setVisibility(s.can(Permission.CATEGORY_MANAGE) ? View.VISIBLE : View.GONE);
        b.rowAudit.setVisibility(s.can(Permission.AUDIT_VIEW) ? View.VISIBLE : View.GONE);
        b.rowLeave.setVisibility(role == Role.OWNER ? View.GONE : View.VISIBLE);
    }

    private void leave() {
        Ui.write((com.jihed.comptacore.ui.BaseActivity) requireActivity(), members.leave(), () -> {
            Session.get().close();
            Session.get().forgetLastCompany();
            Router.start(requireActivity());
        });
    }

    private void signOut() {
        b.rowSignOut.setEnabled(false);
        auth.signOut().addOnCompleteListener(requireActivity(), t -> Router.start(requireActivity()));
    }
}
