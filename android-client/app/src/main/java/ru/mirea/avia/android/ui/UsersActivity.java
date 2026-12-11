package ru.mirea.avia.android.ui;

import android.content.ClipData;
import android.content.ClipboardManager;
import android.content.Context;
import android.os.Bundle;
import android.text.Editable;
import android.text.TextWatcher;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.CheckBox;
import android.widget.EditText;
import android.widget.TextView;
import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.appcompat.app.AlertDialog;
import androidx.recyclerview.widget.LinearLayoutManager;
import androidx.recyclerview.widget.RecyclerView;
import androidx.swiperefreshlayout.widget.SwipeRefreshLayout;
import com.google.android.material.dialog.MaterialAlertDialogBuilder;
import java.util.ArrayList;
import java.util.List;
import ru.mirea.avia.android.R;
import ru.mirea.avia.android.model.ApiModels;
import ru.mirea.avia.android.util.BookingValidator;

/** Управление учётными записями (доступно только ADMIN). */
public final class UsersActivity extends SecureActivity {
    private static final int SIZE = 20;

    private int page = 0, pages = 0;
    private String q = "";
    private boolean loading = false;
    private SwipeRefreshLayout refresh;
    private TextView pageInfo;
    private View prevBtn, nextBtn;
    private UserAdapter adapter;

    @Override protected void onCreate(@Nullable Bundle state) {
        super.onCreate(state);
        if (!requireSession()) return;
        if (!currentUser().isAdmin()) { message("Доступ только для администратора"); finish(); return; }
        setContentView(R.layout.activity_users);

        findViewById(R.id.backButton).setOnClickListener(v -> finish());
        findViewById(R.id.createUserButton).setOnClickListener(v -> showUserDialog(null));
        refresh = findViewById(R.id.usersRefresh);
        pageInfo = findViewById(R.id.usersPageInfo);
        prevBtn = findViewById(R.id.usersPrevButton);
        nextBtn = findViewById(R.id.usersNextButton);

        RecyclerView list = findViewById(R.id.usersList);
        list.setLayoutManager(new LinearLayoutManager(this));
        adapter = new UserAdapter(this::showUserActions);
        list.setAdapter(adapter);

        refresh.setOnRefreshListener(this::load);
        prevBtn.setOnClickListener(v -> { if (!loading && page > 0) { page--; load(); } });
        nextBtn.setOnClickListener(v -> { if (!loading && page + 1 < pages) { page++; load(); } });

        EditText search = findViewById(R.id.userSearch);
        search.addTextChangedListener(new TextWatcher() {
            public void beforeTextChanged(CharSequence s, int start, int count, int after) {}
            public void onTextChanged(CharSequence s, int start, int before, int count) {
                search.removeCallbacks(searchJob);
                q = s.toString().trim();
                page = 0;
                search.postDelayed(searchJob, 450);
            }
            public void afterTextChanged(Editable e) {}
        });

        load();
    }

    private final Runnable searchJob = this::load;

    private void load() {
        if (loading) return;
        loading = true;
        refresh.setRefreshing(true);
        enqueue(api().secureApi().users(q.isEmpty() ? null : q, null, null, page, SIZE), resp -> {
            loading = false;
            refresh.setRefreshing(false);
            if (resp == null) { pageInfo.setText("Нет данных"); return; }
            pages = resp.totalPages;
            adapter.submit(resp.content);
            pageInfo.setText("Стр. " + (page + 1) + " из " + Math.max(1, pages) + " · всего " + resp.totalElements);
            prevBtn.setEnabled(page > 0);
            nextBtn.setEnabled(page + 1 < pages);
        }, fail -> {
            loading = false;
            refresh.setRefreshing(false);
            errorDialog("Не удалось загрузить пользователей", fail);
        });
    }

    private void showUserActions(ApiModels.AdminUser u) {
        List<String> options = new ArrayList<>();
        options.add("Изменить роли / имя / активность");
        options.add(u.enabled ? "Отключить учётную запись" : "Включить учётную запись");
        options.add("Сбросить временный пароль");
        if (u.locked) options.add("Разблокировать учётную запись");

        new MaterialAlertDialogBuilder(this)
                .setTitle(u.displayName + " (" + u.login + ")")
                .setItems(options.toArray(new String[0]), (d, which) -> {
                    if (which == 0) showUserDialog(u);
                    else if (which == 1) toggleUserEnabled(u);
                    else if (which == 2) confirmResetPassword(u);
                    else if (which == 3 && u.locked) unlockUser(u);
                })
                .setNegativeButton("Отмена", null)
                .show();
    }

    private void toggleUserEnabled(ApiModels.AdminUser u) {
        List<ApiModels.Role> roles = (u.roles == null || u.roles.isEmpty())
                ? List.of(ApiModels.Role.MODERATOR) : u.roles;
        ApiModels.UpdateUserRequest req = new ApiModels.UpdateUserRequest(u.displayName, roles, !u.enabled, u.version);
        refresh.setRefreshing(true);
        enqueue(api().secureApi().updateUser(u.id, req), updated -> {
            refresh.setRefreshing(false);
            message(!u.enabled ? "Учётная запись включена" : "Учётная запись отключена");
            load();
        }, fail -> { refresh.setRefreshing(false); errorDialog("Ошибка обновления", fail); load(); });
    }

    private void confirmResetPassword(ApiModels.AdminUser u) {
        new MaterialAlertDialogBuilder(this)
                .setTitle("Сбросить пароль?")
                .setMessage("Будет сгенерирован новый временный пароль для " + u.login + ".")
                .setNegativeButton("Отмена", null)
                .setPositiveButton("Сбросить", (d, w) -> {
                    refresh.setRefreshing(true);
                    enqueue(api().secureApi().resetUserPassword(u.id), resp -> {
                        refresh.setRefreshing(false);
                        if (resp != null && resp.temporaryPassword != null) {
                            showTemporaryPasswordDialog(u.login, resp.temporaryPassword);
                        } else {
                            message("Пароль сброшен");
                        }
                        load();
                    }, fail -> { refresh.setRefreshing(false); errorDialog("Ошибка сброса пароля", fail); });
                })
                .show();
    }

    private void unlockUser(ApiModels.AdminUser u) {
        refresh.setRefreshing(true);
        enqueue(api().secureApi().unlockUser(u.id), resp -> {
            refresh.setRefreshing(false);
            message("Учётная запись разблокирована");
            load();
        }, fail -> { refresh.setRefreshing(false); errorDialog("Ошибка разблокировки", fail); });
    }

    private void showUserDialog(@Nullable ApiModels.AdminUser existing) {
        View v = getLayoutInflater().inflate(R.layout.dialog_user_form, null, false);
        EditText loginInput = v.findViewById(R.id.userLoginInput);
        EditText nameInput = v.findViewById(R.id.userDisplayNameInput);
        CheckBox modBox = v.findViewById(R.id.roleModeratorBox);
        CheckBox adminBox = v.findViewById(R.id.roleAdminBox);
        CheckBox enabledBox = v.findViewById(R.id.userEnabledBox);
        TextView errorView = v.findViewById(R.id.userFormError);

        if (existing != null) {
            loginInput.setText(existing.login);
            loginInput.setEnabled(false);
            nameInput.setText(existing.displayName);
            modBox.setChecked(existing.roles != null && existing.roles.contains(ApiModels.Role.MODERATOR));
            adminBox.setChecked(existing.roles != null && existing.roles.contains(ApiModels.Role.ADMIN));
            enabledBox.setVisibility(View.VISIBLE);
            enabledBox.setChecked(existing.enabled);
        }

        AlertDialog dlg = new MaterialAlertDialogBuilder(this)
                .setTitle(existing == null ? "Новый пользователь" : "Изменить пользователя")
                .setView(v)
                .setNegativeButton("Отмена", null)
                .setPositiveButton("Сохранить", null)
                .create();
        dlg.setOnShowListener(x -> dlg.getButton(AlertDialog.BUTTON_POSITIVE).setOnClickListener(btn -> {
            String login = loginInput.getText() == null ? "" : loginInput.getText().toString().trim();
            String name = nameInput.getText() == null ? "" : nameInput.getText().toString().trim();
            List<ApiModels.Role> roles = new ArrayList<>();
            if (modBox.isChecked()) roles.add(ApiModels.Role.MODERATOR);
            if (adminBox.isChecked()) roles.add(ApiModels.Role.ADMIN);

            String err = existing == null ? BookingValidator.validateLogin(login) : null;
            if (err == null && name.isEmpty()) err = "Укажите имя пользователя";
            if (err == null && roles.isEmpty()) err = "Выберите хотя бы одну роль";
            if (err != null) { errorView.setVisibility(View.VISIBLE); errorView.setText(err); return; }

            dlg.getButton(AlertDialog.BUTTON_POSITIVE).setEnabled(false);
            if (existing == null) {
                enqueue(api().secureApi().createUser(new ApiModels.CreateUserRequest(login, name, roles)), resp -> {
                    dlg.dismiss();
                    if (resp != null && resp.temporaryPassword != null) {
                        showTemporaryPasswordDialog(login, resp.temporaryPassword);
                    } else {
                        message("Пользователь создан");
                    }
                    load();
                }, fail -> {
                    dlg.getButton(AlertDialog.BUTTON_POSITIVE).setEnabled(true);
                    errorView.setVisibility(View.VISIBLE);
                    errorView.setText(fail);
                });
            } else {
                enqueue(api().secureApi().updateUser(existing.id,
                        new ApiModels.UpdateUserRequest(name, roles, enabledBox.isChecked(), existing.version)), resp -> {
                    dlg.dismiss();
                    message("Пользователь обновлён");
                    load();
                }, fail -> {
                    dlg.getButton(AlertDialog.BUTTON_POSITIVE).setEnabled(true);
                    errorView.setVisibility(View.VISIBLE);
                    errorView.setText(fail);
                });
            }
        }));
        dlg.show();
    }

    private void showTemporaryPasswordDialog(String login, String tempPassword) {
        new MaterialAlertDialogBuilder(this)
                .setTitle("Временный пароль")
                .setMessage("Пользователь: " + login + "\nВременный пароль (показывается один раз):\n\n" + tempPassword)
                .setNeutralButton("Копировать", (d, w) -> {
                    ClipboardManager cm = (ClipboardManager) getSystemService(Context.CLIPBOARD_SERVICE);
                    if (cm != null) cm.setPrimaryClip(ClipData.newPlainText("temp_password", tempPassword));
                    message("Пароль скопирован");
                })
                .setPositiveButton("Готово", null)
                .show();
    }

    private static final class UserAdapter extends RecyclerView.Adapter<UserAdapter.Holder> {
        private final List<ApiModels.AdminUser> items = new ArrayList<>();
        private final java.util.function.Consumer<ApiModels.AdminUser> onClick;
        UserAdapter(java.util.function.Consumer<ApiModels.AdminUser> onClick) { this.onClick = onClick; }
        void submit(List<ApiModels.AdminUser> list) {
            items.clear();
            if (list != null) items.addAll(list);
            notifyDataSetChanged();
        }

        @NonNull @Override
        public Holder onCreateViewHolder(@NonNull ViewGroup parent, int viewType) {
            View row = LayoutInflater.from(parent.getContext()).inflate(R.layout.item_booking, parent, false);
            return new Holder(row);
        }

        @Override
        public void onBindViewHolder(@NonNull Holder h, int position) {
            ApiModels.AdminUser u = items.get(position);
            String state = !u.enabled ? " [Отключён]" : (u.locked ? " [Заблокирован]" : "");
            h.a.setText((u.displayName == null ? u.login : u.displayName) + state);
            h.b.setText(u.login + " · Роли: " + (u.roles == null ? "—" : u.roles.toString()));
            String meta = "Последний вход: " + BookingValidator.shortDateTime(u.lastLoginAt)
                    + (u.mustChangePassword ? " · Требуется смена пароля" : "");
            h.meta.setText(meta);
            h.itemView.setOnClickListener(v -> onClick.accept(u));
        }

        @Override public int getItemCount() { return items.size(); }

        static final class Holder extends RecyclerView.ViewHolder {
            final TextView a, b, meta;
            Holder(View v) {
                super(v);
                a = v.findViewById(android.R.id.text1);
                b = v.findViewById(android.R.id.text2);
                meta = v.findViewById(R.id.bookingMeta);
            }
        }
    }
}
