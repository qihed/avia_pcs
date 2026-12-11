package ru.mirea.avia.android.ui;

import android.content.Intent;
import android.os.Bundle;
import android.text.Editable;
import android.text.TextWatcher;
import android.view.View;
import android.widget.ArrayAdapter;
import android.widget.EditText;
import android.widget.Spinner;
import android.widget.TextView;
import androidx.annotation.Nullable;
import androidx.recyclerview.widget.LinearLayoutManager;
import androidx.recyclerview.widget.RecyclerView;
import androidx.swiperefreshlayout.widget.SwipeRefreshLayout;
import com.google.android.material.button.MaterialButton;
import com.google.android.material.dialog.MaterialAlertDialogBuilder;
import java.util.ArrayList;
import java.util.List;
import ru.mirea.avia.android.R;
import ru.mirea.avia.android.model.ApiModels;
import ru.mirea.avia.android.ui.adapter.BookingAdapter;
import ru.mirea.avia.android.util.AnalyticsFormatter;

/** Список бронирований: поиск, умный фильтр, серверная пагинация, массовые операции и переход в карточку/форму/CSV. */
public final class BookingsActivity extends SecureActivity {
    private static final int SIZE = 20;
    private static final String[] STATUS_KEYS = {null, "CREATED", "PAID", "CHECKED_IN", "COMPLETED", "CANCELLED", "EXPIRED"};
    private static final String[] STATUS_LABELS = {"Все статусы", "Создано", "Оплачено", "Регистрация", "Завершено", "Отменено", "Истекло"};
    private static final String[] FARE_KEYS = {null, "ECONOMY", "COMFORT", "BUSINESS"};
    private static final String[] FARE_LABELS = {"Все классы", "Эконом", "Комфорт", "Бизнес"};
    private static final String[] URGENCY_KEYS = {null, "CRITICAL", "HIGH", "MEDIUM", "LOW", "NONE"};
    private static final String[] URGENCY_LABELS = {"Любая срочность", "Критическая", "Высокая", "Средняя", "Низкая", "Нет"};
    private static final String[] BAGGAGE_LABELS = {"Любой багаж", "С доп. багажом", "Без доп. багажа"};
    private static final String[] SORT_KEYS = {null, "createdAt,desc", "price,desc", "price,asc", "bookingCode,asc"};
    private static final String[] SORT_LABELS = {"По умолчанию", "Сначала новые", "Цена: по убыванию", "Цена: по возрастанию", "Код брони: А–Я"};

    private int page = 0, pages = 0;
    private String q = "";
    private boolean archived = false, loading = false;
    private int statusIdx = 0, fareIdx = 0, urgencyIdx = 0, baggageIdx = 0, sortIdx = 0;
    private String filterTag = "";

    private BookingAdapter adapter;
    private SwipeRefreshLayout refresh;
    private TextView count, activeFiltersInfo, selectedCount;
    private View previous, next, bulkBar;
    private MaterialButton archiveToggle, selectModeButton;

    @Override protected void onCreate(@Nullable Bundle state) {
        super.onCreate(state);
        if (!requireSession()) return;
        setContentView(R.layout.activity_bookings);

        findViewById(R.id.backButton).setOnClickListener(v -> finish());
        count = findViewById(R.id.pageInfo);
        activeFiltersInfo = findViewById(R.id.activeFiltersInfo);
        selectedCount = findViewById(R.id.selectedCount);
        bulkBar = findViewById(R.id.bulkBar);
        previous = findViewById(R.id.previousButton);
        next = findViewById(R.id.nextButton);
        archiveToggle = findViewById(R.id.archiveToggle);
        selectModeButton = findViewById(R.id.selectModeButton);

        boolean canEdit = currentUser().canEdit();
        View createButton = findViewById(R.id.createButton);
        createButton.setVisibility(canEdit ? View.VISIBLE : View.GONE);
        createButton.setOnClickListener(v -> startActivity(new Intent(this, BookingFormActivity.class)));

        View csvButton = findViewById(R.id.csvButton);
        csvButton.setVisibility(canEdit ? View.VISIBLE : View.GONE);
        csvButton.setOnClickListener(v -> startActivity(new Intent(this, CsvActivity.class)));

        selectModeButton.setVisibility(canEdit ? View.VISIBLE : View.GONE);
        selectModeButton.setOnClickListener(v -> toggleSelectionMode());

        RecyclerView list = findViewById(R.id.bookingList);
        list.setLayoutManager(new LinearLayoutManager(this));
        adapter = new BookingAdapter();
        list.setAdapter(adapter);
        adapter.setOnClick(item -> {
            if (item == null || item.id == null) return;
            startActivity(new Intent(this, BookingDetailActivity.class)
                    .putExtra(BookingDetailActivity.EXTRA_BOOKING_ID, item.id));
        });
        adapter.setOnSelectionChanged(this::updateBulkBar);

        refresh = findViewById(R.id.refresh);
        refresh.setOnRefreshListener(this::load);

        previous.setOnClickListener(v -> { if (!loading && page > 0) { page--; load(); } });
        next.setOnClickListener(v -> { if (!loading && page + 1 < pages) { page++; load(); } });

        EditText search = findViewById(R.id.search);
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

        findViewById(R.id.filterButton).setOnClickListener(v -> showFilterDialog());
        archiveToggle.setOnClickListener(v -> {
            archived = !archived;
            page = 0;
            archiveToggle.setText(archived ? "Архив" : "Активные");
            load();
        });
        findViewById(R.id.bulkActionButton).setOnClickListener(v -> showBulkActionDialog());
        findViewById(R.id.clearSelectionButton).setOnClickListener(v -> adapter.clearSelection());

        if (getIntent().getBooleanExtra("startSelection", false) && canEdit) {
            toggleSelectionMode();
        }
        updateFilterSummary();
    }

    @Override protected void onResume() {
        super.onResume();
        if (api().session().hasAccessToken() && currentUser() != null) {
            load();
        }
    }

    private final Runnable searchJob = this::load;

    private void toggleSelectionMode() {
        boolean nextMode = !adapter.isSelectionMode();
        adapter.setSelectionMode(nextMode);
        selectModeButton.setText(nextMode ? "Готово" : "Выбор");
        bulkBar.setVisibility(nextMode ? View.VISIBLE : View.GONE);
        updateBulkBar();
    }

    private void updateBulkBar() {
        int n = adapter.selectedCount();
        selectedCount.setText("Выбрано: " + n);
        findViewById(R.id.bulkActionButton).setEnabled(n > 0);
    }

    private void showFilterDialog() {
        View view = getLayoutInflater().inflate(R.layout.dialog_booking_filter, null, false);
        Spinner spStatus = setupSpinner(view.findViewById(R.id.filterStatus), STATUS_LABELS, statusIdx);
        Spinner spFare = setupSpinner(view.findViewById(R.id.filterFare), FARE_LABELS, fareIdx);
        Spinner spUrgency = setupSpinner(view.findViewById(R.id.filterUrgency), URGENCY_LABELS, urgencyIdx);
        Spinner spBaggage = setupSpinner(view.findViewById(R.id.filterBaggage), BAGGAGE_LABELS, baggageIdx);
        Spinner spSort = setupSpinner(view.findViewById(R.id.filterSort), SORT_LABELS, sortIdx);
        EditText tagInput = view.findViewById(R.id.filterTag);
        tagInput.setText(filterTag);

        new MaterialAlertDialogBuilder(this)
                .setTitle("Умный фильтр")
                .setView(view)
                .setNeutralButton("Сбросить", (d, w) -> {
                    statusIdx = 0; fareIdx = 0; urgencyIdx = 0; baggageIdx = 0; sortIdx = 0; filterTag = "";
                    page = 0;
                    updateFilterSummary();
                    load();
                })
                .setNegativeButton("Отмена", null)
                .setPositiveButton("Применить", (d, w) -> {
                    statusIdx = spStatus.getSelectedItemPosition();
                    fareIdx = spFare.getSelectedItemPosition();
                    urgencyIdx = spUrgency.getSelectedItemPosition();
                    baggageIdx = spBaggage.getSelectedItemPosition();
                    sortIdx = spSort.getSelectedItemPosition();
                    filterTag = tagInput.getText() == null ? "" : tagInput.getText().toString().trim();
                    page = 0;
                    updateFilterSummary();
                    load();
                })
                .show();
    }

    private Spinner setupSpinner(Spinner spinner, String[] items, int selected) {
        ArrayAdapter<String> a = new ArrayAdapter<>(this, android.R.layout.simple_spinner_dropdown_item, items);
        spinner.setAdapter(a);
        spinner.setSelection(Math.max(0, Math.min(selected, items.length - 1)));
        return spinner;
    }

    private void updateFilterSummary() {
        List<String> parts = new ArrayList<>();
        if (statusIdx > 0) parts.add(STATUS_LABELS[statusIdx]);
        if (fareIdx > 0) parts.add(FARE_LABELS[fareIdx]);
        if (urgencyIdx > 0) parts.add("Срочность: " + URGENCY_LABELS[urgencyIdx]);
        if (baggageIdx > 0) parts.add(BAGGAGE_LABELS[baggageIdx]);
        if (!filterTag.isEmpty()) parts.add("#" + filterTag);
        if (sortIdx > 0) parts.add(SORT_LABELS[sortIdx]);

        if (parts.isEmpty()) {
            activeFiltersInfo.setVisibility(View.GONE);
        } else {
            activeFiltersInfo.setVisibility(View.VISIBLE);
            activeFiltersInfo.setText("Фильтры: " + String.join(" · ", parts));
        }
    }

    private void showBulkActionDialog() {
        List<String> ids = adapter.selectedIds();
        if (ids.isEmpty()) { message("Выберите хотя бы одну бронь"); return; }
        String[] actions = {"Архивировать", "Восстановить из архива", "Изменить статус", "Добавить тег", "Удалить тег"};
        new MaterialAlertDialogBuilder(this)
                .setTitle("Массовая операция (" + ids.size() + ")")
                .setItems(actions, (d, which) -> {
                    switch (which) {
                        case 0 -> executeBulk(new ApiModels.BulkRequest(ids, "ARCHIVE", null, null));
                        case 1 -> executeBulk(new ApiModels.BulkRequest(ids, "RESTORE", null, null));
                        case 2 -> promptBulkStatus(ids);
                        case 3 -> promptBulkTag(ids, "ADD_TAG", "Добавить тег");
                        case 4 -> promptBulkTag(ids, "REMOVE_TAG", "Удалить тег");
                        default -> {}
                    }
                })
                .setNegativeButton("Отмена", null)
                .show();
    }

    private void promptBulkStatus(List<String> ids) {
        String[] keys = {"CREATED", "PAID", "CHECKED_IN", "COMPLETED", "CANCELLED", "EXPIRED"};
        String[] labels = new String[keys.length];
        for (int i = 0; i < keys.length; i++) labels[i] = AnalyticsFormatter.status(keys[i]);
        new MaterialAlertDialogBuilder(this)
                .setTitle("Новый статус")
                .setItems(labels, (d, which) ->
                        executeBulk(new ApiModels.BulkRequest(ids, "SET_STATUS", keys[which], null)))
                .setNegativeButton("Отмена", null)
                .show();
    }

    private void promptBulkTag(List<String> ids, String action, String title) {
        EditText input = new EditText(this);
        input.setHint("Название тега (например, vip)");
        int pad = (int) (getResources().getDisplayMetrics().density * 18);
        input.setPadding(pad, pad, pad, pad);
        new MaterialAlertDialogBuilder(this)
                .setTitle(title)
                .setView(input)
                .setNegativeButton("Отмена", null)
                .setPositiveButton("Выполнить", (d, w) -> {
                    String tag = input.getText() == null ? "" : input.getText().toString().trim();
                    if (tag.isEmpty()) { message("Введите тег"); return; }
                    executeBulk(new ApiModels.BulkRequest(ids, action, null, tag));
                })
                .show();
    }

    private void executeBulk(ApiModels.BulkRequest request) {
        refresh.setRefreshing(true);
        enqueue(api().secureApi().bulkBookings(request), result -> {
            refresh.setRefreshing(false);
            if (result == null) { message("Операция выполнена"); load(); return; }
            StringBuilder sb = new StringBuilder();
            sb.append("Обработано успешно: ").append(result.succeeded)
                    .append(" из ").append(result.requested);
            int failCount = result.failures == null ? 0 : result.failures.size();
            sb.append("\nОшибок: ").append(failCount);
            if (failCount > 0) {
                sb.append("\n");
                for (ApiModels.BulkFailure f : result.failures) {
                    sb.append("\n• ").append(f.bookingCode == null ? f.id : f.bookingCode)
                            .append(": ").append(f.message);
                }
            }
            adapter.clearSelection();
            new MaterialAlertDialogBuilder(this)
                    .setTitle("Результат массовой операции")
                    .setMessage(sb.toString())
                    .setPositiveButton("OK", null)
                    .show();
            load();
        }, failure -> {
            refresh.setRefreshing(false);
            errorDialog("Ошибка массовой операции", failure);
        });
    }

    private void load() {
        if (loading) return;
        loading = true;
        refresh.setRefreshing(true);
        Boolean extraBaggage = baggageIdx == 1 ? Boolean.TRUE : (baggageIdx == 2 ? Boolean.FALSE : null);
        enqueue(api().secureApi().bookings(
                q.isEmpty() ? null : q,
                archived,
                STATUS_KEYS[statusIdx],
                FARE_KEYS[fareIdx],
                URGENCY_KEYS[urgencyIdx],
                extraBaggage,
                filterTag.isEmpty() ? null : filterTag,
                SORT_KEYS[sortIdx],
                page,
                SIZE
        ), response -> {
            loading = false;
            refresh.setRefreshing(false);
            if (response == null) { count.setText("Нет данных"); return; }
            pages = response.totalPages;
            adapter.submit(response.content);
            count.setText("Стр. " + (page + 1) + " из " + Math.max(1, pages) + " · всего " + response.totalElements);
            previous.setEnabled(page > 0);
            next.setEnabled(page + 1 < pages);
        }, failure -> {
            loading = false;
            refresh.setRefreshing(false);
            errorDialog("Не удалось загрузить бронирования", failure);
        });
    }
}
