package ru.mirea.avia.android.ui;

import android.os.Bundle;
import android.view.View;
import android.widget.ArrayAdapter;
import android.widget.CheckBox;
import android.widget.EditText;
import android.widget.ProgressBar;
import android.widget.Spinner;
import android.widget.TextView;
import androidx.annotation.Nullable;
import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import ru.mirea.avia.android.R;
import ru.mirea.avia.android.model.ApiModels;
import ru.mirea.avia.android.util.AnalyticsFormatter;
import ru.mirea.avia.android.util.BookingFormatter;
import ru.mirea.avia.android.util.BookingValidator;

/** Форма создания и редактирования бронирования с клиентской валидацией и optimistic locking (version). */
public final class BookingFormActivity extends SecureActivity {
    public static final String EXTRA_BOOKING_ID = "bookingId";

    private static final String[] FARE_KEYS = {"ECONOMY", "COMFORT", "BUSINESS"};
    private static final String[] FARE_LABELS = {"Эконом", "Комфорт", "Бизнес"};

    private String bookingId;
    private ApiModels.Booking editing;
    private List<ApiModels.Passenger> passengers = new ArrayList<>();
    private List<ApiModels.Flight> flights = new ArrayList<>();
    private final List<String> statusKeys = new ArrayList<>();

    private Spinner passengerSpinner, flightSpinner, fareSpinner, statusSpinner;
    private View statusGroup, saveButton;
    private EditText seatInput, priceInput, tagsInput;
    private CheckBox extraBaggageBox;
    private TextView errorView;
    private ProgressBar progress;

    private int pendingLoads = 0;

    @Override protected void onCreate(@Nullable Bundle state) {
        super.onCreate(state);
        if (!requireSession()) return;
        if (!currentUser().canEdit()) { finish(); return; }

        bookingId = getIntent().getStringExtra(EXTRA_BOOKING_ID);
        setContentView(R.layout.activity_booking_form);

        findViewById(R.id.backButton).setOnClickListener(v -> finish());
        ((TextView) findViewById(R.id.formTitle)).setText(
                bookingId == null ? "Новое бронирование" : "Редактирование бронирования");

        passengerSpinner = findViewById(R.id.passengerSpinner);
        flightSpinner = findViewById(R.id.flightSpinner);
        fareSpinner = findViewById(R.id.fareSpinner);
        statusSpinner = findViewById(R.id.statusSpinner);
        statusGroup = findViewById(R.id.statusGroup);
        seatInput = findViewById(R.id.seatInput);
        priceInput = findViewById(R.id.priceInput);
        tagsInput = findViewById(R.id.tagsInput);
        extraBaggageBox = findViewById(R.id.extraBaggageBox);
        errorView = findViewById(R.id.formError);
        progress = findViewById(R.id.formProgress);
        saveButton = findViewById(R.id.saveButton);

        fareSpinner.setAdapter(new ArrayAdapter<>(this, android.R.layout.simple_spinner_dropdown_item, FARE_LABELS));
        saveButton.setOnClickListener(v -> submit());

        loadReferences();
    }

    private void setBusy(boolean busy) {
        progress.setVisibility(busy ? View.VISIBLE : View.GONE);
        saveButton.setEnabled(!busy);
    }

    private void loadReferences() {
        pendingLoads = bookingId == null ? 2 : 3;
        setBusy(true);

        enqueue(api().secureApi().passengers(), list -> {
            passengers = list == null ? new ArrayList<>() : list;
            List<String> labels = new ArrayList<>();
            for (ApiModels.Passenger p : passengers) labels.add(p.fullName());
            passengerSpinner.setAdapter(new ArrayAdapter<>(this, android.R.layout.simple_spinner_dropdown_item, labels));
            onReferenceLoaded();
        }, fail -> { errorDialog("Ошибка загрузки пассажиров", fail); onReferenceLoaded(); });

        enqueue(api().secureApi().flights(), list -> {
            flights = list == null ? new ArrayList<>() : list;
            List<String> labels = new ArrayList<>();
            for (ApiModels.Flight f : flights) {
                String label = BookingFormatter.flight(f.flightNumber, f.departureAirport, f.arrivalAirport);
                if (!f.active) label += " (выкл)";
                labels.add(label);
            }
            flightSpinner.setAdapter(new ArrayAdapter<>(this, android.R.layout.simple_spinner_dropdown_item, labels));
            onReferenceLoaded();
        }, fail -> { errorDialog("Ошибка загрузки рейсов", fail); onReferenceLoaded(); });

        if (bookingId != null) {
            enqueue(api().secureApi().booking(bookingId), b -> {
                editing = b;
                onReferenceLoaded();
            }, fail -> { errorDialog("Ошибка загрузки брони", fail); onReferenceLoaded(); });
        }
    }

    private void onReferenceLoaded() {
        pendingLoads--;
        if (pendingLoads > 0) return;
        setBusy(false);
        if (editing != null) bindEditing();
    }

    private void bindEditing() {
        if (editing.passenger != null && editing.passenger.id != null) {
            for (int i = 0; i < passengers.size(); i++) {
                if (editing.passenger.id.equals(passengers.get(i).id)) {
                    passengerSpinner.setSelection(i);
                    break;
                }
            }
        }
        if (editing.flight != null && editing.flight.id != null) {
            for (int i = 0; i < flights.size(); i++) {
                if (editing.flight.id.equals(flights.get(i).id)) {
                    flightSpinner.setSelection(i);
                    break;
                }
            }
        }
        if (editing.seatNumber != null) seatInput.setText(editing.seatNumber);
        if (editing.fareClass != null) {
            for (int i = 0; i < FARE_KEYS.length; i++) {
                if (FARE_KEYS[i].equals(editing.fareClass)) { fareSpinner.setSelection(i); break; }
            }
        }
        if (editing.price != null) priceInput.setText(editing.price.toPlainString());
        extraBaggageBox.setChecked(editing.extraBaggage);
        tagsInput.setText(BookingValidator.joinTags(editing.tags));

        statusKeys.clear();
        List<String> statusLabels = new ArrayList<>();
        if (editing.status != null) {
            statusKeys.add(editing.status);
            statusLabels.add(AnalyticsFormatter.status(editing.status));
            for (String next : BookingValidator.allowedNextStatuses(editing.status)) {
                statusKeys.add(next);
                statusLabels.add(AnalyticsFormatter.status(next));
            }
        }
        if (!statusKeys.isEmpty()) {
            statusGroup.setVisibility(View.VISIBLE);
            statusSpinner.setAdapter(new ArrayAdapter<>(this, android.R.layout.simple_spinner_dropdown_item, statusLabels));
            statusSpinner.setSelection(0);
        }
    }

    private void showError(String msg) {
        errorView.setVisibility(View.VISIBLE);
        errorView.setText(msg);
    }

    private void submit() {
        errorView.setVisibility(View.GONE);
        if (passengers.isEmpty() || passengerSpinner.getSelectedItemPosition() < 0) {
            showError("Нет доступных пассажиров. Создайте пассажира в справочнике.");
            return;
        }
        if (flights.isEmpty() || flightSpinner.getSelectedItemPosition() < 0) {
            showError("Нет доступных рейсов. Создайте рейс в справочнике.");
            return;
        }
        String seat = seatInput.getText() == null ? "" : seatInput.getText().toString().trim().toUpperCase(Locale.ROOT);
        String seatErr = BookingValidator.validateSeat(seat);
        if (seatErr != null) { showError(seatErr); return; }

        String priceText = priceInput.getText() == null ? "" : priceInput.getText().toString().trim();
        String priceErr = BookingValidator.validatePrice(priceText);
        if (priceErr != null) { showError(priceErr); return; }

        BigDecimal price = BookingValidator.parsePrice(priceText);
        String passengerId = passengers.get(passengerSpinner.getSelectedItemPosition()).id;
        String flightId = flights.get(flightSpinner.getSelectedItemPosition()).id;
        String fare = FARE_KEYS[Math.max(0, fareSpinner.getSelectedItemPosition())];
        boolean extraBaggage = extraBaggageBox.isChecked();
        List<String> tags = BookingValidator.parseTags(tagsInput.getText() == null ? "" : tagsInput.getText().toString());
        Long version = editing == null ? null : editing.version;

        ApiModels.BookingRequest req = new ApiModels.BookingRequest(
                passengerId, flightId, seat, fare, price, extraBaggage, version);

        setBusy(true);
        if (editing == null) {
            enqueue(api().secureApi().createBooking(req), created -> {
                if (created != null && !tags.isEmpty()) {
                    applyTagsThenFinish(created.id, created.version, tags, "Бронирование создано");
                } else {
                    setBusy(false);
                    message("Бронирование создано");
                    finish();
                }
            }, fail -> { setBusy(false); showError(fail); });
        } else {
            String desiredStatus = statusKeys.isEmpty() ? editing.status
                    : statusKeys.get(Math.max(0, statusSpinner.getSelectedItemPosition()));
            boolean statusChanged = desiredStatus != null && !desiredStatus.equals(editing.status);
            List<String> oldTags = editing.tags == null ? new ArrayList<>() : editing.tags;
            boolean tagsChanged = !tags.equals(oldTags);

            enqueue(api().secureApi().updateBooking(editing.id, req), updated -> {
                if (updated == null) { setBusy(false); finish(); return; }
                if (statusChanged) {
                    enqueue(api().secureApi().changeBookingStatus(updated.id,
                            new ApiModels.StatusRequest(desiredStatus, updated.version)), afterStatus -> {
                        if (afterStatus != null && tagsChanged) {
                            applyTagsThenFinish(afterStatus.id, afterStatus.version, tags, "Бронирование обновлено");
                        } else {
                            setBusy(false);
                            message("Бронирование обновлено");
                            finish();
                        }
                    }, fail -> { setBusy(false); errorDialog("Бронь обновлена, но статус не изменён", fail); finish(); });
                } else if (tagsChanged) {
                    applyTagsThenFinish(updated.id, updated.version, tags, "Бронирование обновлено");
                } else {
                    setBusy(false);
                    message("Бронирование обновлено");
                    finish();
                }
            }, fail -> { setBusy(false); showError(fail); });
        }
    }

    private void applyTagsThenFinish(String id, long version, List<String> tags, String successMsg) {
        enqueue(api().secureApi().setBookingTags(id, new ApiModels.TagsRequest(tags, version)), ignored -> {
            setBusy(false);
            message(successMsg);
            finish();
        }, fail -> {
            setBusy(false);
            errorDialog("Теги не сохранены", fail);
            finish();
        });
    }
}
