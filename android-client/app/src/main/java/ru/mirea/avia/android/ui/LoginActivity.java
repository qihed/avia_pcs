package ru.mirea.avia.android.ui;

import android.content.Intent;
import android.os.Bundle;
import android.view.View;
import android.widget.ProgressBar;
import android.widget.TextView;
import androidx.annotation.Nullable;
import com.google.android.material.dialog.MaterialAlertDialogBuilder;
import com.google.android.material.textfield.TextInputEditText;
import ru.mirea.avia.android.R;
import ru.mirea.avia.android.model.ApiModels;
import ru.mirea.avia.android.util.PasswordValidator;

/** Вход/восстановление сессии. Пароль никогда не сохраняется. */
public final class LoginActivity extends SecureActivity {
    private TextInputEditText login, password;
    private ProgressBar progress;
    private TextView error;
    private View button;
    private boolean restoring;

    @Override protected void onCreate(@Nullable Bundle state) {
        super.onCreate(state);
        setContentView(R.layout.activity_login);
        login = findViewById(R.id.email);
        password = findViewById(R.id.password);
        progress = findViewById(R.id.progress);
        error = findViewById(R.id.error);
        button = findViewById(R.id.loginButton);
        button.setOnClickListener(v -> signIn());
    }

    @Override protected void onStart() {
        super.onStart();
        if (!restoring && api().session().hasAccessToken() && api().session().user()!=null) {
            proceed();
        } else if (!restoring && api().session().hasRefreshToken()) {
            restore();
        }
    }
    private void busy(boolean value) {
        button.setEnabled(!value);
        progress.setVisibility(value ? View.VISIBLE : View.GONE);
    }
    private void showError(String text) {
        error.setVisibility(View.VISIBLE);
        error.setText(text);
    }
    private static String value(TextView field) { return field.getText() == null ? "" : field.getText().toString(); }

    private void signIn() {
        error.setVisibility(View.GONE);
        String username = value(login).trim();
        String secret = value(password);
        if (username.isEmpty() || secret.isEmpty()) { showError("Введите логин и пароль"); return; }
        busy(true);
        enqueue(api().publicApi().login(new ApiModels.LoginRequest(username, secret)), result -> {
            busy(false);
            password.setText("");
            if (result == null || result.accessToken == null || result.user == null) {
                showError("Сервер вернул неполные данные авторизации"); return;
            }
            api().session().apply(result);
            proceed();
        }, message -> { busy(false); showError(message); });
    }

    private void restore() {
        String refresh = api().session().refreshToken();
        if (refresh == null) return;
        restoring = true; busy(true);
        enqueue(api().publicApi().refresh(new ApiModels.RefreshRequest(refresh)), result -> {
            restoring = false; busy(false);
            if (result == null || result.accessToken == null || result.user == null) { api().session().clear(); return; }
            api().session().apply(result);
            proceed();
        }, failure -> {
            restoring = false; busy(false); api().session().clear();
            showError("Сохранённая сессия истекла. Выполните вход заново.");
        });
    }

    private void proceed() {
        ApiModels.CurrentUser user = api().session().user();
        if (user == null) { showError("Нет профиля пользователя"); return; }
        if (user.mustChangePassword) { showPasswordChange(); return; }
        startActivity(new Intent(this, MainActivity.class)); finish();
    }

    /** Наш backend требует currentPassword и возвращает новые токены после смены. */
    private void showPasswordChange() {
        View view = getLayoutInflater().inflate(R.layout.dialog_change_password, null, false);
        TextInputEditText current = view.findViewById(R.id.currentPassword);
        TextInputEditText next = view.findViewById(R.id.newPassword);
        TextInputEditText confirm = view.findViewById(R.id.confirmPassword);
        TextView message = view.findViewById(R.id.dialogError);
        androidx.appcompat.app.AlertDialog dialog = new MaterialAlertDialogBuilder(this)
                .setTitle("Смена временного пароля")
                .setMessage("Для работы с системой нужно заменить временный пароль.")
                .setView(view).setCancelable(false)
                .setNegativeButton("Выход", (d, w) -> { api().session().clear(); })
                .setPositiveButton("Изменить", null).create();
        dialog.setOnShowListener(ignored -> dialog.getButton(androidx.appcompat.app.AlertDialog.BUTTON_POSITIVE)
                .setOnClickListener(v -> {
                    String currentText = value(current), nextText = value(next);
                    String bad = PasswordValidator.validate(nextText, currentUser().login);
                    if (currentText.isEmpty()) bad = "Укажите текущий пароль";
                    if (bad == null && !nextText.equals(value(confirm))) bad = "Пароли не совпадают";
                    if (bad != null) { message.setVisibility(View.VISIBLE); message.setText(bad); return; }
                    dialog.getButton(androidx.appcompat.app.AlertDialog.BUTTON_POSITIVE).setEnabled(false);
                    enqueue(api().secureApi().changePassword(new ApiModels.ChangePasswordRequest(currentText, nextText)), result -> {
                        if (result == null || result.accessToken == null) {
                            dialog.getButton(androidx.appcompat.app.AlertDialog.BUTTON_POSITIVE).setEnabled(true);
                            message.setText("Сервер не вернул токены"); message.setVisibility(View.VISIBLE); return;
                        }
                        api().session().apply(result);
                        current.setText(""); next.setText(""); confirm.setText("");
                        dialog.dismiss(); proceed();
                    }, fail -> {
                        dialog.getButton(androidx.appcompat.app.AlertDialog.BUTTON_POSITIVE).setEnabled(true);
                        message.setText(fail); message.setVisibility(View.VISIBLE);
                    });
                }));
        dialog.show();
    }
}
