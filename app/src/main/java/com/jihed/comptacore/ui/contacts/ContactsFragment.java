package com.jihed.comptacore.ui.contacts;

import android.content.Intent;
import android.os.Bundle;
import android.text.Editable;
import android.text.TextWatcher;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.fragment.app.Fragment;
import androidx.lifecycle.ViewModelProvider;
import androidx.recyclerview.widget.LinearLayoutManager;

import com.jihed.comptacore.R;
import com.jihed.comptacore.core.Constants;
import com.jihed.comptacore.core.Session;
import com.jihed.comptacore.databinding.FragmentContactsBinding;
import com.jihed.comptacore.model.Contact;
import com.jihed.comptacore.security.Permission;
import com.jihed.comptacore.ui.Ui;
import com.jihed.comptacore.ui.main.MainViewModel;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

/** F4 : clients et fournisseurs, avec recherche et filtre par type. */
public class ContactsFragment extends Fragment {

    private FragmentContactsBinding b;
    private ContactAdapter adapter;
    private List<Contact> all = new ArrayList<>();
    private String typeFilter = null;
    private String query = "";
    private String errorText = null;

    @Nullable
    @Override
    public View onCreateView(@NonNull LayoutInflater inflater, @Nullable ViewGroup container, @Nullable Bundle state) {
        b = FragmentContactsBinding.inflate(inflater, container, false);
        return b.getRoot();
    }

    @Override
    public void onViewCreated(@NonNull View view, @Nullable Bundle state) {
        super.onViewCreated(view, state);
        MainViewModel vm = new ViewModelProvider(requireActivity()).get(MainViewModel.class);

        adapter = new ContactAdapter(c -> startActivity(new Intent(requireContext(), ContactEditActivity.class)
                .putExtra(ContactEditActivity.EXTRA_ID, c.id)));
        b.rvContacts.setLayoutManager(new LinearLayoutManager(requireContext()));
        b.rvContacts.setAdapter(adapter);

        b.fabAdd.setOnClickListener(v -> startActivity(new Intent(requireContext(), ContactEditActivity.class)));
        b.etSearch.addTextChangedListener(new TextWatcher() {
            @Override
            public void beforeTextChanged(CharSequence s, int st, int c, int a) {
            }

            @Override
            public void onTextChanged(CharSequence s, int st, int bf, int c) {
                query = s.toString().trim().toLowerCase(Locale.ROOT);
                applyFilter();
            }

            @Override
            public void afterTextChanged(Editable s) {
            }
        });
        b.chipGroupType.setOnCheckedStateChangeListener((group, ids) -> {
            int id = ids.isEmpty() ? R.id.chipAll : ids.get(0);
            if (id == R.id.chipClients) typeFilter = Constants.CONTACT_CLIENT;
            else if (id == R.id.chipSuppliers) typeFilter = Constants.CONTACT_SUPPLIER;
            else typeFilter = null;
            applyFilter();
        });

        vm.contacts.observe(getViewLifecycleOwner(), r -> {
            if (r == null) return;
            if (r.isOk()) {
                errorText = null;
                all = r.data;
            } else {
                errorText = Ui.errorText(requireContext(), r.error);
            }
            applyFilter();
        });
        Session.get().memberLive().observe(getViewLifecycleOwner(), m ->
                b.fabAdd.setVisibility(Session.get().can(Permission.CONTACT_WRITE) ? View.VISIBLE : View.GONE));
    }

    @Override
    public void onDestroyView() {
        super.onDestroyView();
        b = null;
    }

    private void applyFilter() {
        if (b == null) return;
        List<Contact> out = new ArrayList<>();
        for (Contact c : all) {
            if (typeFilter != null && !typeFilter.equals(c.type)) continue;
            if (!query.isEmpty()) {
                String hay = ((c.name == null ? "" : c.name) + " " + (c.phone == null ? "" : c.phone) + " "
                        + (c.email == null ? "" : c.email)).toLowerCase(Locale.ROOT);
                if (!hay.contains(query)) continue;
            }
            out.add(c);
        }
        adapter.submitList(out);
        b.tvEmpty.setVisibility(out.isEmpty() ? View.VISIBLE : View.GONE);
        b.tvEmpty.setText(errorText != null ? errorText : getString(R.string.contact_empty));
    }
}
