package ru.mirea.avia.android.ui;

import android.os.Bundle;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.ArrayAdapter;
import android.widget.CheckBox;
import android.widget.EditText;
import android.widget.Spinner;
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
import java.util.Locale;
import ru.mirea.avia.android.R;
import ru.mirea.avia.android.model.ApiModels;
import ru.mirea.avia.android.util.AnalyticsFormatter;
import ru.mirea.avia.android.util.BookingFormatter;
import ru.mirea.avia.android.util.BookingValidator;

/** Справочники рейсов и пассажиров: просмотр, создание, изменение, включение/отключение и удаление. */
public final class ReferencesActivity extends SecureActivity {
    private static final String[] FLIGHT_STATUSES = {"SCHEDULED", "DELAYED", "DEPARTED", "ARRIVED", "CANCELLED"};
    private static final String[] FLIGHT_STATUS_LABELS = {"По расписанию", "Задержан", "Вылетел", "Прибыл", "Отменён"};
    private static final String[] DOC_TYPES = {"PASSPORT_RF", "INTERNATIONAL_PASSPORT", "BIRTH_CERTIFICATE", "FOREIGN_DOCUMENT"};
    private static final String[] DOC_TYPE_LABELS = {"Паспорт РФ", "Загранпаспорт", "Свид. о рождении", "Иностранный документ"};

    private boolean showFlights = true;
    private SwipeRefreshLayout refresh;
    private TextView countView;
    private View tabFlights, tabPassengers;
    private SimpleListAdapter adapter;
    private final List<ApiModels.Flight> flights = new ArrayList<>();
    private final List<ApiModels.Passenger> passengers = new ArrayList<>();

    @Override protected void onCreate(@Nullable Bundle state) {
        super.onCreate(state);
        if (!requireSession()) return;
        setContentView(R.layout.activity_references);

        findViewById(R.id.backButton).setOnClickListener(v -> finish());
        refresh = findViewById(R.id.refRefresh);
        countView = findViewById(R.id.refCount);
        tabFlights = findViewById(R.id.tabFlights);
        tabPassengers = findViewById(R.id.tabPassengers);

        View addButton = findViewById(R.id.addReferenceButton);
        addButton.setVisibility(currentUser().canEdit() ? View.VISIBLE : View.GONE);
        addButton.setOnClickListener(v -> {
            if (showFlights) showFlightDialog(null);
            else showPassengerDialog(null);
        });

        RecyclerView list = findViewById(R.id.refList);
        list.setLayoutManager(new LinearLayoutManager(this));
        adapter = new SimpleListAdapter(pos -> {
            if (showFlights) {
                if (pos >= 0 && pos < flights.size()) showFlightActions(flights.get(pos));
            } else {
                if (pos >= 0 && pos < passengers.size()) showPassengerActions(passengers.get(pos));
            }
        });
        list.setAdapter(adapter);

        tabFlights.setOnClickListener(v -> { showFlights = true; updateTabs(); load(); });
        tabPassengers.setOnClickListener(v -> { showFlights = false; updateTabs(); load(); });
        refresh.setOnRefreshListener(this::load);

        updateTabs();
        load();
    }

    private void updateTabs() {
        tabFlights.setAlpha(showFlights ? 1f : 0.6f);
        tabPassengers.setAlpha(showFlights ? 0.6f : 1f);
    }

    private void load() {
        refresh.setRefreshing(true);
        if (showFlights) {
            enqueue(api().secureApi().flights(), list -> {
                refresh.setRefreshing(false);
                flights.clear();
                if (list != null) flights.addAll(list);
                List<RowItem> rows = new ArrayList<>();
                for (ApiModels.Flight f : flights) {
                    String title = BookingFormatter.flight(f.flightNumber, f.departureAirport, f.arrivalAirport)
                            + (f.active ? "" : " [Отключён]");
                    String sub = (f.airline == null ? "" : f.airline + " · ")
                            + BookingValidator.shortDateTime(f.departureTime)
                            + " · " + BookingValidator.flightStatus(f.status);
                    String meta = "ВС: " + (f.aircraftType == null ? "—" : f.aircraftType)
                            + " · Мест: " + f.totalSeats
                            + " · Базовая цена: " + AnalyticsFormatter.money(f.basePrice);
                    rows.add(new RowItem(title, sub, meta));
                }
                countView.setText("Рейсов: " + flights.size());
                adapter.submit(rows);
            }, fail -> { refresh.setRefreshing(false); errorDialog("Ошибка загрузки рейсов", fail); });
        } else {
            enqueue(api().secureApi().passengers(), list -> {
                refresh.setRefreshing(false);
                passengers.clear();
                if (list != null) passengers.addAll(list);
                List<RowItem> rows = new ArrayList<>();
                for (ApiModels.Passenger p : passengers) {
                    String title = p.fullName();
                    String sub = BookingValidator.documentType(p.documentType) + ": "
                            + (p.documentNumber == null ? "—" : p.documentNumber)
                            + " · ДР: " + (p.birthDate == null ? "—" : p.birthDate);
                    String meta = (p.email == null ? "" : p.email)
                            + (p.phone == null ? "" : " · " + p.phone);
                    rows.add(new RowItem(title, sub, meta));
                }
                countView.setText("Пассажиров: " + passengers.size());
                adapter.submit(rows);
            }, fail -> { refresh.setRefreshing(false); errorDialog("Ошибка загрузки пассажиров", fail); });
        }
    }

    private void showFlightActions(ApiModels.Flight f) {
        if (!currentUser().canEdit()) return;
        List<String> options = new ArrayList<>();
        options.add("Изменить рейс");
        options.add(f.active ? "Отключить рейс" : "Включить рейс");
        if (currentUser().isAdmin()) options.add("Удалить рейс");

        new MaterialAlertDialogBuilder(this)
                .setTitle(BookingFormatter.flight(f.flightNumber, f.departureAirport, f.arrivalAirport))
                .setItems(options.toArray(new String[0]), (d, which) -> {
                    if (which == 0) showFlightDialog(f);
                    else if (which == 1) toggleFlightActive(f);
                    else if (which == 2 && currentUser().isAdmin()) confirmDeleteFlight(f);
                })
                .setNegativeButton("Отмена", null)
                .show();
    }

    private void toggleFlightActive(ApiModels.Flight f) {
        ApiModels.FlightRequest req = new ApiModels.FlightRequest(
                f.flightNumber, f.airline, f.departureAirport, f.arrivalAirport,
                f.departureTime, f.arrivalTime, f.aircraftType, f.totalSeats,
                f.basePrice, f.status, !f.active, f.version);
        refresh.setRefreshing(true);
        enqueue(api().secureApi().updateFlight(f.id, req), updated -> {
            refresh.setRefreshing(false);
            message(!f.active ? "Рейс включён" : "Рейс отключён");
            load();
        }, fail -> { refresh.setRefreshing(false); errorDialog("Ошибка обновления рейса", fail); load(); });
    }

    private void confirmDeleteFlight(ApiModels.Flight f) {
        new MaterialAlertDialogBuilder(this)
                .setTitle("Удалить рейс " + f.flightNumber + "?")
                .setMessage("Удаление возможно только если рейс не используется в бронированиях.")
                .setNegativeButton("Отмена", null)
                .setPositiveButton("Удалить", (d, w) -> {
                    refresh.setRefreshing(true);
                    enqueue(api().secureApi().deleteFlight(f.id, f.version), ignored -> {
                        refresh.setRefreshing(false);
                        message("Рейс удалён");
                        load();
                    }, fail -> { refresh.setRefreshing(false); errorDialog("Ошибка удаления рейса", fail); });
                })
                .show();
    }

    private void showFlightDialog(@Nullable ApiModels.Flight existing) {
        View v = getLayoutInflater().inflate(R.layout.dialog_flight_form, null, false);
        EditText num = v.findViewById(R.id.flightNumber);
        EditText airline = v.findViewById(R.id.flightAirline);
        EditText from = v.findViewById(R.id.flightFrom);
        EditText to = v.findViewById(R.id.flightTo);
        EditText dep = v.findViewById(R.id.flightDepTime);
        EditText arr = v.findViewById(R.id.flightArrTime);
        EditText aircraft = v.findViewById(R.id.flightAircraft);
        EditText seats = v.findViewById(R.id.flightSeats);
        EditText price = v.findViewById(R.id.flightBasePrice);
        Spinner statusSp = v.findViewById(R.id.flightStatus);
        CheckBox activeBox = v.findViewById(R.id.flightActive);
        TextView errorView = v.findViewById(R.id.flightFormError);

        statusSp.setAdapter(new ArrayAdapter<>(this, android.R.layout.simple_spinner_dropdown_item, FLIGHT_STATUS_LABELS));
        if (existing != null) {
            num.setText(existing.flightNumber);
            airline.setText(existing.airline);
            from.setText(existing.departureAirport);
            to.setText(existing.arrivalAirport);
            dep.setText(trimSeconds(existing.departureTime));
            arr.setText(trimSeconds(existing.arrivalTime));
            aircraft.setText(existing.aircraftType);
            seats.setText(String.valueOf(existing.totalSeats));
            if (existing.basePrice != null) price.setText(existing.basePrice.toPlainString());
            activeBox.setChecked(existing.active);
            for (int i = 0; i < FLIGHT_STATUSES.length; i++) {
                if (FLIGHT_STATUSES[i].equals(existing.status)) { statusSp.setSelection(i); break; }
            }
        }

        AlertDialog dlg = new MaterialAlertDialogBuilder(this)
                .setTitle(existing == null ? "Новый рейс" : "Редактировать рейс")
                .setView(v)
                .setNegativeButton("Отмена", null)
                .setPositiveButton("Сохранить", null)
                .create();
        dlg.setOnShowListener(x -> dlg.getButton(AlertDialog.BUTTON_POSITIVE).setOnClickListener(btn -> {
            String err = BookingValidator.validateFlight(
                    text(num), text(airline), text(from), text(to),
                    text(dep), text(arr), text(aircraft), text(seats), text(price));
            if (err != null) { errorView.setVisibility(View.VISIBLE); errorView.setText(err); return; }

            ApiModels.FlightRequest req = new ApiModels.FlightRequest(
                    text(num).toUpperCase(Locale.ROOT),
                    text(airline),
                    text(from).toUpperCase(Locale.ROOT),
                    text(to).toUpperCase(Locale.ROOT),
                    ensureSeconds(text(dep)),
                    ensureSeconds(text(arr)),
                    text(aircraft),
                    Integer.parseInt(text(seats)),
                    BookingValidator.parsePrice(text(price)),
                    FLIGHT_STATUSES[Math.max(0, statusSp.getSelectedItemPosition())],
                    activeBox.isChecked(),
                    existing == null ? null : existing.version);

            dlg.getButton(AlertDialog.BUTTON_POSITIVE).setEnabled(false);
            retrofit2.Call<ApiModels.Flight> call = existing == null
                    ? api().secureApi().createFlight(req)
                    : api().secureApi().updateFlight(existing.id, req);
            enqueue(call, res -> {
                dlg.dismiss();
                message(existing == null ? "Рейс создан" : "Рейс обновлён");
                load();
            }, fail -> {
                dlg.getButton(AlertDialog.BUTTON_POSITIVE).setEnabled(true);
                errorView.setVisibility(View.VISIBLE);
                errorView.setText(fail);
            });
        }));
        dlg.show();
    }

    private void showPassengerActions(ApiModels.Passenger p) {
        if (!currentUser().canEdit()) return;
        List<String> options = new ArrayList<>();
        options.add("Изменить пассажира");
        if (currentUser().isAdmin()) options.add("Удалить пассажира");

        new MaterialAlertDialogBuilder(this)
                .setTitle(p.fullName())
                .setItems(options.toArray(new String[0]), (d, which) -> {
                    if (which == 0) showPassengerDialog(p);
                    else if (which == 1 && currentUser().isAdmin()) confirmDeletePassenger(p);
                })
                .setNegativeButton("Отмена", null)
                .show();
    }

    private void confirmDeletePassenger(ApiModels.Passenger p) {
        new MaterialAlertDialogBuilder(this)
                .setTitle("Удалить пассажира?")
                .setMessage("Удалить " + p.fullName() + "? Возможно только при отсутствии броней.")
                .setNegativeButton("Отмена", null)
                .setPositiveButton("Удалить", (d, w) -> {
                    refresh.setRefreshing(true);
                    enqueue(api().secureApi().deletePassenger(p.id), ignored -> {
                        refresh.setRefreshing(false);
                        message("Пассажир удалён");
                        load();
                    }, fail -> { refresh.setRefreshing(false); errorDialog("Ошибка удаления пассажира", fail); });
                })
                .show();
    }

    private void showPassengerDialog(@Nullable ApiModels.Passenger existing) {
        View v = getLayoutInflater().inflate(R.layout.dialog_passenger_form, null, false);
        EditText last = v.findViewById(R.id.pLastName);
        EditText first = v.findViewById(R.id.pFirstName);
        EditText middle = v.findViewById(R.id.pMiddleName);
        EditText birth = v.findViewById(R.id.pBirthDate);
        Spinner docType = v.findViewById(R.id.pDocType);
        EditText docNum = v.findViewById(R.id.pDocNumber);
        EditText email = v.findViewById(R.id.pEmail);
        EditText phone = v.findViewById(R.id.pPhone);
        TextView errorView = v.findViewById(R.id.pFormError);

        docType.setAdapter(new ArrayAdapter<>(this, android.R.layout.simple_spinner_dropdown_item, DOC_TYPE_LABELS));
        if (existing != null) {
            last.setText(existing.lastName);
            first.setText(existing.firstName);
            middle.setText(existing.middleName);
            birth.setText(existing.birthDate);
            docNum.setText(existing.documentNumber);
            email.setText(existing.email);
            phone.setText(existing.phone);
            for (int i = 0; i < DOC_TYPES.length; i++) {
                if (DOC_TYPES[i].equals(existing.documentType)) { docType.setSelection(i); break; }
            }
        }

        AlertDialog dlg = new MaterialAlertDialogBuilder(this)
                .setTitle(existing == null ? "Новый пассажир" : "Редактировать пассажира")
                .setView(v)
                .setNegativeButton("Отмена", null)
                .setPositiveButton("Сохранить", null)
                .create();
        dlg.setOnShowListener(x -> dlg.getButton(AlertDialog.BUTTON_POSITIVE).setOnClickListener(btn -> {
            String err = BookingValidator.validatePassenger(
                    text(last), text(first), text(birth), text(docNum), text(email), text(phone));
            if (err != null) { errorView.setVisibility(View.VISIBLE); errorView.setText(err); return; }

            String mid = text(middle);
            ApiModels.PassengerRequest req = new ApiModels.PassengerRequest(
                    text(last), text(first), mid.isEmpty() ? null : mid, text(birth),
                    DOC_TYPES[Math.max(0, docType.getSelectedItemPosition())],
                    text(docNum), text(email), text(phone));

            dlg.getButton(AlertDialog.BUTTON_POSITIVE).setEnabled(false);
            retrofit2.Call<ApiModels.Passenger> call = existing == null
                    ? api().secureApi().createPassenger(req)
                    : api().secureApi().updatePassenger(existing.id, req);
            enqueue(call, res -> {
                dlg.dismiss();
                message(existing == null ? "Пассажир создан" : "Пассажир обновлён");
                load();
            }, fail -> {
                dlg.getButton(AlertDialog.BUTTON_POSITIVE).setEnabled(true);
                errorView.setVisibility(View.VISIBLE);
                errorView.setText(fail);
            });
        }));
        dlg.show();
    }

    private static String text(EditText e) { return e.getText() == null ? "" : e.getText().toString().trim(); }
    private static String trimSeconds(String iso) {
        if (iso == null) return "";
        return iso.length() > 16 ? iso.substring(0, 16) : iso;
    }
    private static String ensureSeconds(String dt) {
        return dt.length() == 16 ? dt + ":00" : dt;
    }

    private record RowItem(String title, String subtitle, String meta) {}

    private static final class SimpleListAdapter extends RecyclerView.Adapter<SimpleListAdapter.Holder> {
        private final List<RowItem> items = new ArrayList<>();
        private final java.util.function.IntConsumer onClick;
        SimpleListAdapter(java.util.function.IntConsumer onClick) { this.onClick = onClick; }
        void submit(List<RowItem> list) { items.clear(); items.addAll(list); notifyDataSetChanged(); }

        @NonNull @Override
        public Holder onCreateViewHolder(@NonNull ViewGroup parent, int viewType) {
            View row = LayoutInflater.from(parent.getContext()).inflate(R.layout.item_booking, parent, false);
            return new Holder(row);
        }

        @Override
        public void onBindViewHolder(@NonNull Holder h, int position) {
            RowItem item = items.get(position);
            h.a.setText(item.title);
            h.b.setText(item.subtitle);
            h.meta.setText(item.meta);
            h.itemView.setOnClickListener(v -> onClick.accept(position));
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
