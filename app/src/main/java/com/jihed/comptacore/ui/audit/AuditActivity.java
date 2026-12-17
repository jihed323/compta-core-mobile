package com.jihed.comptacore.ui.audit;

import android.os.Bundle;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.recyclerview.widget.DiffUtil;
import androidx.recyclerview.widget.LinearLayoutManager;
import androidx.recyclerview.widget.ListAdapter;
import androidx.recyclerview.widget.RecyclerView;

import com.jihed.comptacore.R;
import com.jihed.comptacore.core.Constants;
import com.jihed.comptacore.core.Session;
import com.jihed.comptacore.data.AuditRepository;
import com.jihed.comptacore.databinding.ActivityAuditBinding;
import com.jihed.comptacore.databinding.ItemAuditBinding;
import com.jihed.comptacore.model.AuditLog;
import com.jihed.comptacore.security.Permission;
import com.jihed.comptacore.ui.BaseActivity;
import com.jihed.comptacore.util.DateUtils;

import java.util.Objects;

/** Journal d'audit : qui a fait quoi et quand (lecture seule, entrées immuables). */
public class AuditActivity extends BaseActivity {

    @Override
    protected void onCreate(@Nullable Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        if (!ensureSession()) return;
        if (!Session.get().can(Permission.AUDIT_VIEW)) {
            toast(R.string.err_permission);
            finish();
            return;
        }
        final ActivityAuditBinding b = ActivityAuditBinding.inflate(getLayoutInflater());
        setContentView(b.getRoot());
        setupToolbar(b.toolbar, true);

        final AuditAdapter adapter = new AuditAdapter();
        b.rvAudit.setLayoutManager(new LinearLayoutManager(this));
        b.rvAudit.setAdapter(adapter);

        new AuditRepository().live().observe(this, r -> {
            if (r == null) return;
            if (!r.isOk()) {
                showError(r.error);
                return;
            }
            adapter.submitList(r.data);
            b.tvEmpty.setVisibility(r.data.isEmpty() ? View.VISIBLE : View.GONE);
            b.tvLimit.setVisibility(r.data.size() >= Constants.AUDIT_LIMIT ? View.VISIBLE : View.GONE);
        });
    }

    private static final class AuditAdapter extends ListAdapter<AuditLog, AuditAdapter.VH> {
        AuditAdapter() {
            super(new DiffUtil.ItemCallback<AuditLog>() {
                @Override
                public boolean areItemsTheSame(@NonNull AuditLog a, @NonNull AuditLog b) {
                    return Objects.equals(a.id, b.id);
                }

                @Override
                public boolean areContentsTheSame(@NonNull AuditLog a, @NonNull AuditLog b) {
                    return Objects.equals(a.summary, b.summary) && Objects.equals(a.at, b.at);
                }
            });
        }

        @NonNull
        @Override
        public VH onCreateViewHolder(@NonNull ViewGroup parent, int viewType) {
            return new VH(ItemAuditBinding.inflate(LayoutInflater.from(parent.getContext()), parent, false));
        }

        @Override
        public void onBindViewHolder(@NonNull VH h, int position) {
            AuditLog a = getItem(position);
            h.b.tvSummary.setText(a.summary == null ? "" : a.summary);
            h.b.tvMeta.setText((a.actorName == null ? "—" : a.actorName) + " · " + DateUtils.dateTime(a.at));
            h.b.tvAction.setText(a.action == null ? "" : a.action);
        }

        static final class VH extends RecyclerView.ViewHolder {
            final ItemAuditBinding b;

            VH(ItemAuditBinding b) {
                super(b.getRoot());
                this.b = b;
            }
        }
    }
}
