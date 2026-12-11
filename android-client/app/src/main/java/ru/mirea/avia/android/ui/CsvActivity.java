package ru.mirea.avia.android.ui;

import android.content.Intent;
import android.net.Uri;
import android.os.Bundle;
import android.view.View;
import android.widget.ProgressBar;
import android.widget.TextView;
import androidx.activity.result.ActivityResultLauncher;
import androidx.activity.result.contract.ActivityResultContracts;
import androidx.annotation.Nullable;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import okhttp3.MediaType;
import okhttp3.MultipartBody;
import okhttp3.RequestBody;
import ru.mirea.avia.android.R;
import ru.mirea.avia.android.model.ApiModels;
import ru.mirea.avia.android.util.FileUtil;

/** Импорт CSV (multipart/form-data с предварительной проверкой) и экспорт CSV через SAF. */
public final class CsvActivity extends SecureActivity {
    private final ExecutorService io = Executors.newSingleThreadExecutor();

    private ProgressBar progress;
    private TextView selectedFileLabel, previewSummary, previewRowsText;
    private View exportButton, pickButton, confirmButton;

    private byte[] selectedBytes;
    private String selectedFileName = "bookings.csv";
    private String pendingExportCsv;

    private final ActivityResultLauncher<String[]> openCsvLauncher =
            registerForActivityResult(new ActivityResultContracts.OpenDocument(), this::onCsvPicked);

    private final ActivityResultLauncher<String> createCsvLauncher =
            registerForActivityResult(new ActivityResultContracts.CreateDocument("text/csv"), this::onExportTargetChosen);

    @Override protected void onCreate(@Nullable Bundle state) {
        super.onCreate(state);
        if (!requireSession()) return;
        if (!currentUser().canEdit()) { finish(); return; }
        setContentView(R.layout.activity_csv);

        findViewById(R.id.backButton).setOnClickListener(v -> finish());
        progress = findViewById(R.id.csvProgress);
        selectedFileLabel = findViewById(R.id.selectedFileLabel);
        previewSummary = findViewById(R.id.previewSummary);
        previewRowsText = findViewById(R.id.previewRowsText);
        exportButton = findViewById(R.id.exportCsvButton);
        pickButton = findViewById(R.id.pickCsvButton);
        confirmButton = findViewById(R.id.confirmImportButton);

        exportButton.setOnClickListener(v -> startExport());
        pickButton.setOnClickListener(v -> openCsvLauncher.launch(new String[]{"text/csv", "text/comma-separated-values", "text/plain", "*/*"}));
        confirmButton.setOnClickListener(v -> confirmImport());
        findViewById(R.id.openBulkButton).setOnClickListener(v ->
                startActivity(new Intent(this, BookingsActivity.class).putExtra("startSelection", true)));
    }

    @Override protected void onDestroy() {
        super.onDestroy();
        io.shutdownNow();
    }

    private void setBusy(boolean busy) {
        progress.setVisibility(busy ? View.VISIBLE : View.GONE);
        exportButton.setEnabled(!busy);
        pickButton.setEnabled(!busy);
        if (busy) confirmButton.setEnabled(false);
    }

    private void startExport() {
        setBusy(true);
        enqueue(api().secureApi().exportCsv(), resp -> {
            setBusy(false);
            if (resp == null || resp.csv == null) {
                errorDialog("Ошибка экспорта", "Сервер не вернул CSV-данные");
                return;
            }
            pendingExportCsv = resp.csv;
            String name = (resp.filename == null || resp.filename.isBlank()) ? "bookings.csv" : resp.filename;
            createCsvLauncher.launch(name);
        }, fail -> {
            setBusy(false);
            errorDialog("Ошибка экспорта CSV", fail);
        });
    }

    private void onExportTargetChosen(@Nullable Uri uri) {
        if (uri == null || pendingExportCsv == null) return;
        final String content = pendingExportCsv;
        setBusy(true);
        io.execute(() -> {
            try {
                FileUtil.writeText(getContentResolver(), uri, content);
                runOnUiThread(() -> {
                    setBusy(false);
                    pendingExportCsv = null;
                    message("CSV успешно сохранён");
                });
            } catch (Exception e) {
                runOnUiThread(() -> {
                    setBusy(false);
                    errorDialog("Ошибка записи файла", e.getMessage() == null ? "Не удалось записать файл" : e.getMessage());
                });
            }
        });
    }

    private void onCsvPicked(@Nullable Uri uri) {
        if (uri == null) return;
        selectedBytes = null;
        confirmButton.setVisibility(View.GONE);
        previewSummary.setVisibility(View.GONE);
        previewRowsText.setVisibility(View.GONE);
        setBusy(true);

        io.execute(() -> {
            try {
                byte[] bytes = FileUtil.readBytes(getContentResolver(), uri);
                String name = FileUtil.displayName(getContentResolver(), uri, "import.csv");
                runOnUiThread(() -> {
                    selectedBytes = bytes;
                    selectedFileName = name;
                    selectedFileLabel.setVisibility(View.VISIBLE);
                    selectedFileLabel.setText("Файл: " + name + " (" + bytes.length + " байт)");
                    runPreview();
                });
            } catch (Exception e) {
                runOnUiThread(() -> {
                    setBusy(false);
                    errorDialog("Не удалось прочитать файл", e.getMessage() == null ? "Ошибка чтения" : e.getMessage());
                });
            }
        });
    }

    private MultipartBody.Part buildFilePart() {
        RequestBody body = RequestBody.create(selectedBytes, MediaType.parse("text/csv"));
        return MultipartBody.Part.createFormData("file", selectedFileName, body);
    }

    private void runPreview() {
        if (selectedBytes == null) { setBusy(false); return; }
        enqueue(api().secureApi().previewCsv(buildFilePart()), preview -> {
            setBusy(false);
            if (preview == null) { errorDialog("Ошибка", "Пустой ответ предварительной проверки"); return; }

            previewSummary.setVisibility(View.VISIBLE);
            previewSummary.setText("Всего строк: " + preview.totalRows
                    + "\nКорректных: " + preview.validRows
                    + "\nС ошибками: " + preview.invalidRows);

            boolean canConfirm = preview.totalRows > 0 && preview.invalidRows == 0;
            confirmButton.setVisibility(View.VISIBLE);
            confirmButton.setEnabled(canConfirm);

            if (preview.rows != null && !preview.rows.isEmpty()) {
                StringBuilder sb = new StringBuilder();
                int shown = 0;
                for (ApiModels.CsvPreviewRow r : preview.rows) {
                    if (shown >= 50) { sb.append("\n… и ещё ").append(preview.rows.size() - shown).append(" строк"); break; }
                    sb.append("Стр. ").append(r.line).append(" · ")
                            .append(r.bookingCode == null ? "?" : r.bookingCode)
                            .append(" · ").append(r.status == null ? "?" : r.status)
                            .append(" · ").append(r.valid ? "OK" : ("ОШИБКА: " + r.error))
                            .append("\n");
                    shown++;
                }
                previewRowsText.setVisibility(View.VISIBLE);
                previewRowsText.setText(sb.toString().trim());
            }
        }, fail -> {
            setBusy(false);
            errorDialog("Ошибка предварительной проверки CSV", fail);
        });
    }

    private void confirmImport() {
        if (selectedBytes == null) return;
        setBusy(true);
        enqueue(api().secureApi().applyCsv(buildFilePart()), result -> {
            setBusy(false);
            int updated = (result != null && result.get("updated") != null) ? result.get("updated") : 0;
            confirmButton.setEnabled(false);
            selectedBytes = null;
            message("Импорт завершён. Обновлено броней: " + updated);
        }, fail -> {
            setBusy(false);
            errorDialog("Ошибка импорта CSV", fail);
        });
    }
}
