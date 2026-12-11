package ru.mirea.avia.android.ui;

import android.os.Bundle;
import android.text.Editable;
import android.text.TextWatcher;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.EditText;
import android.widget.TextView;
import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.recyclerview.widget.LinearLayoutManager;
import androidx.recyclerview.widget.RecyclerView;
import androidx.swiperefreshlayout.widget.SwipeRefreshLayout;
import java.util.ArrayList;
import java.util.List;
import ru.mirea.avia.android.R;
import ru.mirea.avia.android.model.ApiModels;
import ru.mirea.avia.android.util.BookingValidator;

/** Журнал аудита с поиском и фильтром по типу события (доступно только ADMIN). */
public final class AuditActivity extends SecureActivity {
    private static final int LIMIT = 100;

    private String q = "";
    private String eventType = "";
    private SwipeRefreshLayout refresh;
    private TextView countView;
    private AuditAdapter adapter;

    @Override protected void onCreate(@Nullable Bundle state) {
        super.onCreate(state);
        if (!requireSession()) return;
        if (!currentUser().isAdmin()) { message("Доступ только для администратора"); finish(); return; }
        setContentView(R.layout.activity_audit);

        findViewById(R.id.backButton).setOnClickListener(v -> finish());
        refresh = findViewById(R.id.auditRefresh);
        countView = findViewById(R.id.auditCount);

        RecyclerView list = findViewById(R.id.auditList);
        list.setLayoutManager(new LinearLayoutManager(this));
        adapter = new AuditAdapter();
        list.setAdapter(adapter);
        refresh.setOnRefreshListener(this::load);

        EditText searchInput = findViewById(R.id.auditSearch);
        EditText typeInput = findViewById(R.id.auditEventType);

        TextWatcher watcher = new TextWatcher() {
            public void beforeTextChanged(CharSequence s, int start, int count, int after) {}
            public void onTextChanged(CharSequence s, int start, int before, int count) {
                searchInput.removeCallbacks(searchJob);
                q = searchInput.getText() == null ? "" : searchInput.getText().toString().trim();
                eventType = typeInput.getText() == null ? "" : typeInput.getText().toString().trim();
                searchInput.postDelayed(searchJob, 450);
            }
            public void afterTextChanged(Editable e) {}
        };
        searchInput.addTextChangedListener(watcher);
        typeInput.addTextChangedListener(watcher);

        load();
    }

    private final Runnable searchJob = this::load;

    private void load() {
        refresh.setRefreshing(true);
        enqueue(api().secureApi().audit(q, eventType, LIMIT), list -> {
            refresh.setRefreshing(false);
            int n = list == null ? 0 : list.size();
            countView.setText("Событий: " + n);
            adapter.submit(list);
        }, fail -> {
            refresh.setRefreshing(false);
            errorDialog("Не удалось загрузить журнал аудита", fail);
        });
    }

    private static final class AuditAdapter extends RecyclerView.Adapter<AuditAdapter.Holder> {
        private final List<ApiModels.AuditEvent> items = new ArrayList<>();
        void submit(List<ApiModels.AuditEvent> list) {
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
            ApiModels.AuditEvent e = items.get(position);
            String title = (e.eventType == null ? "EVENT" : e.eventType)
                    + (e.entityType == null || e.entityType.isEmpty() ? "" : " · " + e.entityType);
            h.a.setText(title);
            h.b.setText(e.description == null ? "—" : e.description);
            String meta = (e.username == null ? "system" : e.username)
                    + " · " + BookingValidator.shortDateTime(e.createdAt)
                    + (e.correlationId == null ? "" : " · ID: " + e.correlationId);
            h.meta.setText(meta);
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
