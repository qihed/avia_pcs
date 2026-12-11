package ru.mirea.avia.android.ui.adapter;

import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.CheckBox;
import android.widget.TextView;
import androidx.annotation.NonNull;
import androidx.recyclerview.widget.RecyclerView;
import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;
import java.util.function.Consumer;
import ru.mirea.avia.android.R;
import ru.mirea.avia.android.model.ApiModels;
import ru.mirea.avia.android.util.AnalyticsFormatter;
import ru.mirea.avia.android.util.BookingFormatter;
import ru.mirea.avia.android.util.BookingValidator;

public final class BookingAdapter extends RecyclerView.Adapter<BookingAdapter.Holder> {
    private final List<ApiModels.Booking> items = new ArrayList<>();
    private final Set<String> selectedIds = new LinkedHashSet<>();
    private boolean selectionMode = false;
    private Consumer<ApiModels.Booking> onClick = x -> {};
    private Runnable onSelectionChanged = () -> {};

    public void setOnClick(Consumer<ApiModels.Booking> consumer) { onClick = consumer; }
    public void setOnSelectionChanged(Runnable callback) { onSelectionChanged = callback; }

    public void setSelectionMode(boolean enabled) {
        selectionMode = enabled;
        if (!enabled) selectedIds.clear();
        notifyDataSetChanged();
        onSelectionChanged.run();
    }

    public boolean isSelectionMode() { return selectionMode; }

    public List<String> selectedIds() { return new ArrayList<>(selectedIds); }

    public int selectedCount() { return selectedIds.size(); }

    public void clearSelection() {
        selectedIds.clear();
        notifyDataSetChanged();
        onSelectionChanged.run();
    }

    public void submit(List<ApiModels.Booking> list) {
        items.clear();
        if (list != null) items.addAll(list);
        notifyDataSetChanged();
    }

    @NonNull @Override
    public Holder onCreateViewHolder(@NonNull ViewGroup parent, int type) {
        View row = LayoutInflater.from(parent.getContext()).inflate(R.layout.item_booking, parent, false);
        return new Holder(row);
    }

    @Override
    public void onBindViewHolder(@NonNull Holder h, int position) {
        ApiModels.Booking b = items.get(position);
        String passenger = b.passenger == null ? "—" : b.passenger.fullName();
        String code = b.bookingCode == null ? "Бронь" : b.bookingCode;
        h.a.setText(code + "  ·  " + AnalyticsFormatter.status(b.status) + (b.archived ? " (архив)" : ""));
        String flight = b.flight == null ? "Рейс неизвестен"
                : BookingFormatter.flight(b.flight.flightNumber, b.flight.departureAirport, b.flight.arrivalAirport);
        h.b.setText(passenger + " · " + flight + " · " + AnalyticsFormatter.money(b.price));

        StringBuilder meta = new StringBuilder();
        meta.append("Место ").append(b.seatNumber == null ? "—" : b.seatNumber)
                .append(" · ").append(AnalyticsFormatter.fare(b.fareClass))
                .append(" · Срочность: ").append(AnalyticsFormatter.urgency(b.urgencyLevel));
        if (b.extraBaggage) meta.append(" · Багаж+");
        if (b.tags != null && !b.tags.isEmpty()) meta.append(" · #").append(BookingValidator.joinTags(b.tags));
        h.meta.setText(meta.toString());

        h.checkBox.setVisibility(selectionMode ? View.VISIBLE : View.GONE);
        h.checkBox.setOnCheckedChangeListener(null);
        h.checkBox.setChecked(b.id != null && selectedIds.contains(b.id));
        h.checkBox.setOnCheckedChangeListener((btn, checked) -> {
            if (b.id == null) return;
            if (checked) selectedIds.add(b.id);
            else selectedIds.remove(b.id);
            onSelectionChanged.run();
        });

        h.itemView.setOnClickListener(v -> {
            if (selectionMode && b.id != null) {
                if (selectedIds.contains(b.id)) selectedIds.remove(b.id);
                else selectedIds.add(b.id);
                h.checkBox.setChecked(selectedIds.contains(b.id));
                onSelectionChanged.run();
            } else {
                onClick.accept(b);
            }
        });
    }

    @Override public int getItemCount() { return items.size(); }

    static final class Holder extends RecyclerView.ViewHolder {
        final TextView a, b, meta;
        final CheckBox checkBox;
        Holder(View v) {
            super(v);
            a = v.findViewById(android.R.id.text1);
            b = v.findViewById(android.R.id.text2);
            meta = v.findViewById(R.id.bookingMeta);
            checkBox = v.findViewById(R.id.selectBox);
        }
    }
}
