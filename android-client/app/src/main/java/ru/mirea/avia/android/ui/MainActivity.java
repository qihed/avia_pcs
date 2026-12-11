package ru.mirea.avia.android.ui;

import android.content.Intent;
import android.os.Bundle;
import android.view.View;
import android.widget.TextView;
import androidx.annotation.Nullable;
import com.google.android.material.dialog.MaterialAlertDialogBuilder;
import com.google.android.material.textfield.TextInputEditText;
import ru.mirea.avia.android.R;
import ru.mirea.avia.android.model.ApiModels;
import ru.mirea.avia.android.util.PasswordValidator;

/** Командное меню. Остальные разделы подключаются коллегами через ModuleActivity. */
public final class MainActivity extends SecureActivity {
    @Override protected void onCreate(@Nullable Bundle state) {
        super.onCreate(state);
        if (!requireSession()) return;
        setContentView(R.layout.activity_main);
        ApiModels.CurrentUser u = currentUser();
        ((TextView) findViewById(R.id.userInfo)).setText(
                (u.displayName == null ? u.login : u.displayName) + "\n" + u.login +
                "\nРоль: " + (u.isAdmin() ? "Администратор" : "Модератор"));
        findViewById(R.id.dashboardButton).setOnClickListener(v -> open(DashboardActivity.class));
        findViewById(R.id.bookingsButton).setOnClickListener(v -> open(BookingsActivity.class));
        linkModule(R.id.referenceButton, "Справочники: рейсы и пассажиры");
        linkModule(R.id.bulkButton, "Массовые операции и CSV");
        linkModule(R.id.usersButton, "Управление пользователями");
        linkModule(R.id.auditButton, "Журнал аудита");
        findViewById(R.id.usersButton).setVisibility(u.isAdmin() ? View.VISIBLE : View.GONE);
        findViewById(R.id.auditButton).setVisibility(u.isAdmin() ? View.VISIBLE : View.GONE);
        findViewById(R.id.changePasswordButton).setOnClickListener(v -> changePassword());
        findViewById(R.id.logoutButton).setOnClickListener(v -> logout());
    }
    private void open(Class<?> type) { startActivity(new Intent(this, type)); }
    private void linkModule(int button, String title) {
        findViewById(button).setOnClickListener(v ->
                startActivity(new Intent(this, ModuleActivity.class).putExtra("title", title)));
    }
    private static String value(TextView view) { return view.getText()==null ? "" : view.getText().toString(); }
    private void changePassword() {
        View view = getLayoutInflater().inflate(R.layout.dialog_change_password, null, false);
        TextInputEditText current = view.findViewById(R.id.currentPassword);
        TextInputEditText next = view.findViewById(R.id.newPassword);
        TextInputEditText confirm = view.findViewById(R.id.confirmPassword);
        TextView error = view.findViewById(R.id.dialogError);
        androidx.appcompat.app.AlertDialog dlg = new MaterialAlertDialogBuilder(this)
                .setTitle("Смена пароля").setView(view)
                .setNegativeButton("Отмена", null).setPositiveButton("Сохранить", null).create();
        dlg.setOnShowListener(x -> dlg.getButton(androidx.appcompat.app.AlertDialog.BUTTON_POSITIVE)
                .setOnClickListener(v -> {
                    String oldText=value(current), newText=value(next);
                    String problem=PasswordValidator.validate(newText, currentUser().login);
                    if (oldText.isEmpty()) problem="Введите старый пароль";
                    if (problem==null && !newText.equals(value(confirm))) problem="Новые пароли не совпадают";
                    if (problem!=null) { error.setVisibility(View.VISIBLE); error.setText(problem); return; }
                    dlg.getButton(androidx.appcompat.app.AlertDialog.BUTTON_POSITIVE).setEnabled(false);
                    enqueue(api().secureApi().changePassword(new ApiModels.ChangePasswordRequest(oldText,newText)), result -> {
                        if(result!=null && result.accessToken!=null){
                            api().session().apply(result); dlg.dismiss(); message("Пароль обновлён");
                        }else { error.setText("Не получены новые токены"); error.setVisibility(View.VISIBLE); }
                    }, failure -> { dlg.getButton(androidx.appcompat.app.AlertDialog.BUTTON_POSITIVE).setEnabled(true);
                        error.setText(failure); error.setVisibility(View.VISIBLE); });
                }));
        dlg.show();
    }
    private void logout() {
        String refresh=api().session().refreshToken();
        if(refresh==null){ finishLogout(); return; }
        enqueue(api().publicApi().logout(new ApiModels.RefreshRequest(refresh)), ignored -> finishLogout(),
                ignored -> finishLogout());
    }
    private void finishLogout() {
        api().session().clear();
        Intent back=new Intent(this, LoginActivity.class);
        back.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_CLEAR_TASK);
        startActivity(back); finish();
    }
}
