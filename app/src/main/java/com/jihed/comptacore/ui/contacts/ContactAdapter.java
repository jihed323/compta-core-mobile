package com.jihed.comptacore.ui.contacts;

import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;

import androidx.annotation.NonNull;
import androidx.recyclerview.widget.DiffUtil;
import androidx.recyclerview.widget.ListAdapter;
import androidx.recyclerview.widget.RecyclerView;

import com.jihed.comptacore.databinding.ItemContactBinding;
import com.jihed.comptacore.model.Contact;
import com.jihed.comptacore.ui.Labels;

import java.util.Objects;

public class ContactAdapter extends ListAdapter<Contact, ContactAdapter.VH> {

    public interface OnClick {
        void onClick(Contact c);
    }

    private final OnClick listener;

    public ContactAdapter(OnClick listener) {
        super(new DiffUtil.ItemCallback<Contact>() {
            @Override
            public boolean areItemsTheSame(@NonNull Contact a, @NonNull Contact b) {
                return Objects.equals(a.id, b.id);
            }

            @Override
            public boolean areContentsTheSame(@NonNull Contact a, @NonNull Contact b) {
                return Objects.equals(a.name, b.name)
                        && Objects.equals(a.type, b.type)
                        && Objects.equals(a.phone, b.phone)
                        && Objects.equals(a.email, b.email);
            }
        });
        this.listener = listener;
    }

    @NonNull
    @Override
    public VH onCreateViewHolder(@NonNull ViewGroup parent, int viewType) {
        return new VH(ItemContactBinding.inflate(LayoutInflater.from(parent.getContext()), parent, false));
    }

    @Override
    public void onBindViewHolder(@NonNull VH h, int position) {
        final Contact c = getItem(position);
        String name = c.name == null ? "—" : c.name;
        h.b.tvName.setText(name);
        h.b.tvInitial.setText(name.isEmpty() ? "?" : name.substring(0, 1).toUpperCase());
        h.b.tvType.setText(Labels.contactType(c.type));
        StringBuilder sub = new StringBuilder();
        if (c.phone != null && !c.phone.isEmpty()) sub.append(c.phone);
        if (c.email != null && !c.email.isEmpty()) {
            if (sub.length() > 0) sub.append(" · ");
            sub.append(c.email);
        }
        h.b.tvSub.setText(sub);
        h.b.tvSub.setVisibility(sub.length() == 0 ? View.GONE : View.VISIBLE);
        h.b.getRoot().setOnClickListener(v -> {
            if (listener != null) listener.onClick(c);
        });
    }

    static class VH extends RecyclerView.ViewHolder {
        final ItemContactBinding b;

        VH(ItemContactBinding b) {
            super(b.getRoot());
            this.b = b;
        }
    }
}
