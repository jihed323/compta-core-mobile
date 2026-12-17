package com.jihed.comptacore.ui.settings;

import android.os.Bundle;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.appcompat.app.AlertDialog;
import androidx.recyclerview.widget.DiffUtil;
import androidx.recyclerview.widget.LinearLayoutManager;
import androidx.recyclerview.widget.ListAdapter;
import androidx.recyclerview.widget.RecyclerView;

import com.google.android.material.dialog.MaterialAlertDialogBuilder;
import com.jihed.comptacore.R;
import com.jihed.comptacore.core.Constants;
import com.jihed.comptacore.core.Session;
import com.jihed.comptacore.data.CategoryRepository;
import com.jihed.comptacore.databinding.ActivityCategoriesBinding;
import com.jihed.comptacore.databinding.DialogCategoryBinding;
import com.jihed.comptacore.databinding.ItemCategoryBinding;
import com.jihed.comptacore.model.Category;
import com.jihed.comptacore.security.Permission;
import com.jihed.comptacore.ui.BaseActivity;
import com.jihed.comptacore.ui.Ui;

import java.util.Objects;

/** Catégories de transactions : ajout, renommage, suppression, restauration des catégories par défaut. */
public class CategoriesActivity extends BaseActivity {

    private ActivityCategoriesBinding b;
    private final CategoryRepository repo = new CategoryRepository();

    @Override
    protected void onCreate(@Nullable Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        if (!ensureSession()) return;
        if (!Session.get().can(Permission.CATEGORY_MANAGE)) {
            toast(R.string.err_permission);
            finish();
            return;
        }
        b = ActivityCategoriesBinding.inflate(getLayoutInflater());
        setContentView(b.getRoot());
        setupToolbar(b.toolbar, true);

        final Adapter adapter = new Adapter();
        b.rvCategories.setLayoutManager(new LinearLayoutManager(this));
        b.rvCategories.setAdapter(adapter);
        b.fabAdd.setOnClickListener(v -> showDialog(null));
        b.btnRestore.setOnClickListener(v -> Ui.write(this, repo.seedDefaults(Session.get().companyId()),
                () -> toast(R.string.cat_restored)));

        repo.live().observe(this, r -> {
            if (r == null) return;
            if (!r.isOk()) {
                showError(r.error);
                return;
            }
            adapter.submitList(r.data);
            b.emptyGroup.setVisibility(r.data.isEmpty() ? View.VISIBLE : View.GONE);
        });
    }

    @Override
    protected void setBusy(boolean busy) {
        b.progress.setVisibility(busy ? View.VISIBLE : View.INVISIBLE);
    }

    private void showDialog(@Nullable final Category existing) {
        final DialogCategoryBinding d = DialogCategoryBinding.inflate(getLayoutInflater());
        final String[] type = {existing != null ? existing.type : Constants.TYPE_EXPENSE};
        d.toggleType.check(Constants.TYPE_INCOME.equals(type[0]) ? R.id.btnIncome : R.id.btnExpense);
        d.toggleType.addOnButtonCheckedListener((g, id, checked) -> {
            if (checked) type[0] = id == R.id.btnIncome ? Constants.TYPE_INCOME : Constants.TYPE_EXPENSE;
        });
        if (existing != null) d.etName.setText(existing.name);

        final AlertDialog dialog = new MaterialAlertDialogBuilder(this)
                .setTitle(existing == null ? R.string.cat_new : R.string.cat_edit)
                .setView(d.getRoot())
                .setNegativeButton(R.string.action_cancel, null)
                .setPositiveButton(R.string.action_save, null)
                .create();
        dialog.setOnShowListener(x -> dialog.getButton(AlertDialog.BUTTON_POSITIVE).setOnClickListener(v -> {
            String name = Ui.text(d.etName);
            if (name.length() < 2) {
                d.tilName.setError(getString(R.string.err_name_required));
                return;
            }
            dialog.dismiss();
            if (existing == null) Ui.write(this, repo.add(name, type[0]), () -> {});
            else Ui.write(this, repo.rename(existing, name, type[0]), () -> {});
        }));
        dialog.show();
    }

    private final class Adapter extends ListAdapter<Category, Adapter.VH> {
        Adapter() {
            super(new DiffUtil.ItemCallback<Category>() {
                @Override
                public boolean areItemsTheSame(@NonNull Category a, @NonNull Category c) {
                    return Objects.equals(a.id, c.id);
                }

                @Override
                public boolean areContentsTheSame(@NonNull Category a, @NonNull Category c) {
                    return Objects.equals(a.name, c.name) && Objects.equals(a.type, c.type);
                }
            });
        }

        @NonNull
        @Override
        public VH onCreateViewHolder(@NonNull ViewGroup parent, int viewType) {
            return new VH(ItemCategoryBinding.inflate(LayoutInflater.from(parent.getContext()), parent, false));
        }

        @Override
        public void onBindViewHolder(@NonNull VH h, int position) {
            final Category c = getItem(position);
            boolean income = Constants.TYPE_INCOME.equals(c.type);
            h.b.tvName.setText(c.name);
            h.b.tvType.setText(income ? R.string.type_income : R.string.type_expense);
            h.b.tvType.setTextColor(getColor(income ? R.color.income : R.color.expense));
            h.b.getRoot().setOnClickListener(v -> showDialog(c));
            h.b.btnDelete.setOnClickListener(v -> Ui.confirm(CategoriesActivity.this, R.string.cat_delete_title,
                    R.string.cat_delete_message, R.string.action_delete,
                    () -> Ui.write(CategoriesActivity.this, repo.delete(c), () -> {})));
        }

        final class VH extends RecyclerView.ViewHolder {
            final ItemCategoryBinding b;

            VH(ItemCategoryBinding b) {
                super(b.getRoot());
                this.b = b;
            }
        }
    }
}
