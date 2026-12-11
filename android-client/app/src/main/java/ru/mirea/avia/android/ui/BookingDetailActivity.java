package ru.mirea.avia.android.ui;

import android.content.Intent;
import android.graphics.Color;
import android.graphics.Typeface;
import android.os.Bundle;
import android.view.View;
import android.widget.CheckBox;
import android.widget.EditText;
import android.widget.LinearLayout;
import android.widget.TextView;
import androidx.annotation.Nullable;
import androidx.swiperefreshlayout.widget.SwipeRefreshLayout;
import com.google.android.material.button.MaterialButton;
import com.google.android.material.card.MaterialCardView;
import com.google.android.material.dialog.MaterialAlertDialogBuilder;
import java.util.List;
import ru.mirea.avia.android.R;
import ru.mirea.avia.android.model.ApiModels;
import ru.mirea.avia.android.util.AnalyticsFormatter;
import ru.mirea.avia.android.util.BookingFormatter;
import ru.mirea.avia.android.util.BookingValidator;

/** Карточка бронирования: детали, статус, теги, архивирование/восстановление/удаление и заметки. */
public final class BookingDetailActivity extends SecureActivity {
    public static final String EXTRA_BOOKING_ID = "bookingId";

    private String bookingId;
    private ApiModels.Booking current;
    private SwipeRefreshLayout refresh;
    private TextView titleView, codeStatusView, bodyView;
    private View editButton, statusButton, tagsButton, archiveButton, restoreButton, permanentDeleteButton, addNoteButton;
    private LinearLayout notesContainer;

    @Override protected void onCreate(@Nullable Bundle state) {
        super.onCreate(state);
        if (!requireSession()) return;
        bookingId = getIntent().getStringExtra(EXTRA_BOOKING_ID);
        if (bookingId == null || bookingId.isEmpty()) { finish(); return; }

        setContentView(R.layout.activity_booking_detail);
        findViewById(R.id.backButton).setOnClickListener(v -> finish());
        refresh = findViewById(R.id.detailRefresh);
        titleView = findViewById(R.id.detailTitle);
        codeStatusView = findViewById(R.id.detailCodeStatus);
        bodyView = findViewById(R.id.detailBody);
        editButton = findViewById(R.id.editButton);
        statusButton = findViewById(R.id.statusButton);
        tagsButton = findViewById(R.id.tagsButton);
        archiveButton = findViewById(R.id.archiveButton);
        restoreButton = findViewById(R.id.restoreButton);
        permanentDeleteButton = findViewById(R.id.permanentDeleteButton);
        addNoteButton = findViewById(R.id.addNoteButton);
        notesContainer = findViewById(R.id.notesContainer);

        refresh.setOnRefreshListener(this::loadAll);
        editButton.setOnClickListener(v -> {
            if (current == null) return;
            startActivity(new Intent(this, BookingFormActivity.class)
                    .putExtra(BookingFormActivity.EXTRA_BOOKING_ID, current.id));
        });
        statusButton.setOnClickListener(v -> showStatusDialog());
        tagsButton.setOnClickListener(v -> showTagsDialog());
        archiveButton.setOnClickListener(v -> confirmArchive());
        restoreButton.setOnClickListener(v -> doRestore());
        permanentDeleteButton.setOnClickListener(v -> confirmPermanentDelete());
        addNoteButton.setOnClickListener(v -> showNoteDialog(null));
    }

    @Override protected void onResume() {
        super.onResume();
        if (api().session().hasAccessToken() && currentUser() != null) {
            loadAll();
        }
    }

    private void loadAll() {
        refresh.setRefreshing(true);
        enqueue(api().secureApi().booking(bookingId), booking -> {
            refresh.setRefreshing(false);
            if (booking == null) { errorDialog("Ошибка", "Бронирование не найдено"); finish(); return; }
            current = booking;
            renderBooking(booking);
            loadNotes();
        }, fail -> {
            refresh.setRefreshing(false);
            errorDialog("Не удалось загрузить карточку", fail);
        });
    }

    private void renderBooking(ApiModels.Booking b) {
        String code = b.bookingCode == null ? "Бронь" : b.bookingCode;
        titleView.setText("Бронь " + code);
        codeStatusView.setText(code + " · " + AnalyticsFormatter.status(b.status) + (b.archived ? " (Архив)" : ""));

        String passenger = b.passenger == null ? "—" : b.passenger.fullName();
        String flight = b.flight == null ? "—"
                : BookingFormatter.flight(b.flight.flightNumber, b.flight.departureAirport, b.flight.arrivalAirport);
        String depTime = b.flight == null ? "—" : BookingValidator.shortDateTime(b.flight.departureTime);
        String tagsText = (b.tags == null || b.tags.isEmpty()) ? "нет" : BookingValidator.joinTags(b.tags);

        StringBuilder sb = new StringBuilder();
        sb.append("Пассажир: ").append(passenger);
        sb.append("\nРейс: ").append(flight);
        sb.append("\nВылет: ").append(depTime);
        sb.append("\nМесто: ").append(b.seatNumber == null ? "—" : b.seatNumber);
        sb.append("\nКласс обслуживания: ").append(AnalyticsFormatter.fare(b.fareClass));
        sb.append("\nЦена: ").append(AnalyticsFormatter.money(b.price));
        sb.append("\nДоп. багаж: ").append(b.extraBaggage ? "Да" : "Нет");
        sb.append("\nСрочность вылета: ").append(AnalyticsFormatter.urgency(b.urgencyLevel));
        sb.append("\nТеги: ").append(tagsText);
        sb.append("\nВерсия: ").append(b.version);
        sb.append("\nСоздано: ").append(BookingValidator.shortDateTime(b.createdAt));
        sb.append("\nОбновлено: ").append(BookingValidator.shortDateTime(b.updatedAt));
        bodyView.setText(sb.toString());

        boolean canEdit = currentUser().canEdit();
        boolean isAdmin = currentUser().isAdmin();
        boolean hasNextStatuses = BookingValidator.allowedNextStatuses(b.status).length > 0;

        editButton.setVisibility(canEdit && !b.archived ? View.VISIBLE : View.GONE);
        statusButton.setVisibility(canEdit && !b.archived && hasNextStatuses ? View.VISIBLE : View.GONE);
        tagsButton.setVisibility(canEdit ? View.VISIBLE : View.GONE);
        archiveButton.setVisibility(canEdit && !b.archived ? View.VISIBLE : View.GONE);
        restoreButton.setVisibility(canEdit && b.archived ? View.VISIBLE : View.GONE);
        permanentDeleteButton.setVisibility(isAdmin && b.archived ? View.VISIBLE : View.GONE);
        addNoteButton.setVisibility(canEdit ? View.VISIBLE : View.GONE);
    }

    private void showStatusDialog() {
        if (current == null) return;
        String[] nextKeys = BookingValidator.allowedNextStatuses(current.status);
        if (nextKeys.length == 0) { message("Для текущего статуса переходы недоступны"); return; }
        String[] labels = new String[nextKeys.length];
        for (int i = 0; i < nextKeys.length; i++) labels[i] = AnalyticsFormatter.status(nextKeys[i]);
        new MaterialAlertDialogBuilder(this)
                .setTitle("Сменить статус")
                .setItems(labels, (d, which) -> {
                    refresh.setRefreshing(true);
                    enqueue(api().secureApi().changeBookingStatus(current.id,
                            new ApiModels.StatusRequest(nextKeys[which], current.version)), updated -> {
                        refresh.setRefreshing(false);
                        if (updated != null) { current = updated; renderBooking(updated); }
                        message("Статус обновлён");
                    }, fail -> {
                        refresh.setRefreshing(false);
                        errorDialog("Не удалось изменить статус", fail);
                        loadAll();
                    });
                })
                .setNegativeButton("Отмена", null)
                .show();
    }

    private void showTagsDialog() {
        if (current == null) return;
        EditText input = new EditText(this);
        input.setHint("Теги через запятую (например, vip, urgent)");
        input.setText(BookingValidator.joinTags(current.tags));
        int pad = dp(18);
        input.setPadding(pad, pad, pad, pad);
        new MaterialAlertDialogBuilder(this)
                .setTitle("Теги бронирования")
                .setView(input)
                .setNegativeButton("Отмена", null)
                .setPositiveButton("Сохранить", (d, w) -> {
                    String raw = input.getText() == null ? "" : input.getText().toString();
                    List<String> tags = BookingValidator.parseTags(raw);
                    refresh.setRefreshing(true);
                    enqueue(api().secureApi().setBookingTags(current.id,
                            new ApiModels.TagsRequest(tags, current.version)), updated -> {
                        refresh.setRefreshing(false);
                        if (updated != null) { current = updated; renderBooking(updated); }
                        message("Теги обновлены");
                    }, fail -> {
                        refresh.setRefreshing(false);
                        errorDialog("Не удалось обновить теги", fail);
                        loadAll();
                    });
                })
                .show();
    }

    private void confirmArchive() {
        if (current == null) return;
        new MaterialAlertDialogBuilder(this)
                .setTitle("Архивировать бронирование?")
                .setMessage("Бронь " + current.bookingCode + " будет перенесена в архив.")
                .setNegativeButton("Отмена", null)
                .setPositiveButton("В архив", (d, w) -> {
                    refresh.setRefreshing(true);
                    enqueue(api().secureApi().archiveBooking(current.id, current.version), updated -> {
                        refresh.setRefreshing(false);
                        if (updated != null) { current = updated; renderBooking(updated); }
                        message("Бронирование архивировано");
                    }, fail -> {
                        refresh.setRefreshing(false);
                        errorDialog("Ошибка архивирования", fail);
                        loadAll();
                    });
                })
                .show();
    }

    private void doRestore() {
        if (current == null) return;
        refresh.setRefreshing(true);
        enqueue(api().secureApi().restoreBooking(current.id, new ApiModels.VersionRequest(current.version)), updated -> {
            refresh.setRefreshing(false);
            if (updated != null) { current = updated; renderBooking(updated); }
            message("Бронирование восстановлено");
        }, fail -> {
            refresh.setRefreshing(false);
            errorDialog("Ошибка восстановления", fail);
            loadAll();
        });
    }

    private void confirmPermanentDelete() {
        if (current == null || !currentUser().isAdmin() || !current.archived) return;
        new MaterialAlertDialogBuilder(this)
                .setTitle("Окончательное удаление")
                .setMessage("Удалить архивную бронь " + current.bookingCode + " навсегда? Это действие необратимо.")
                .setNegativeButton("Отмена", null)
                .setPositiveButton("Удалить", (d, w) -> {
                    refresh.setRefreshing(true);
                    enqueue(api().secureApi().deleteBookingPermanent(current.id, current.version), ignored -> {
                        refresh.setRefreshing(false);
                        message("Бронирование удалено");
                        finish();
                    }, fail -> {
                        refresh.setRefreshing(false);
                        errorDialog("Ошибка удаления", fail);
                        loadAll();
                    });
                })
                .show();
    }

    private void loadNotes() {
        enqueue(api().secureApi().notes(bookingId), this::renderNotes, fail -> {
            notesContainer.removeAllViews();
            TextView tv = new TextView(this);
            tv.setText("Не удалось загрузить заметки: " + fail);
            tv.setTextColor(getColor(R.color.danger));
            notesContainer.addView(tv);
        });
    }

    private void renderNotes(List<ApiModels.BookingNote> notes) {
        notesContainer.removeAllViews();
        if (notes == null || notes.isEmpty()) {
            TextView empty = new TextView(this);
            empty.setText("Заметок пока нет");
            empty.setTextColor(getColor(R.color.muted));
            empty.setPadding(dp(4), dp(8), dp(4), dp(8));
            notesContainer.addView(empty);
            return;
        }
        boolean canEdit = currentUser().canEdit();
        for (ApiModels.BookingNote note : notes) {
            MaterialCardView card = new MaterialCardView(this);
            card.setRadius(dp(14));
            card.setCardElevation(0);
            card.setStrokeWidth(dp(1));
            card.setStrokeColor(note.pinned ? getColor(R.color.secondary) : getColor(R.color.outline));
            card.setCardBackgroundColor(Color.WHITE);
            LinearLayout.LayoutParams cardLp = new LinearLayout.LayoutParams(
                    LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT);
            cardLp.setMargins(0, dp(4), 0, dp(8));
            card.setLayoutParams(cardLp);

            LinearLayout box = new LinearLayout(this);
            box.setOrientation(LinearLayout.VERTICAL);
            box.setPadding(dp(14), dp(12), dp(14), dp(12));

            TextView header = new TextView(this);
            String pinPrefix = note.pinned ? "[Закреплено] " : "";
            String author = note.authorName == null ? "Пользователь" : note.authorName;
            header.setText(pinPrefix + author + " · " + BookingValidator.shortDateTime(note.updatedAt != null ? note.updatedAt : note.createdAt));
            header.setTextSize(12);
            header.setTextColor(note.pinned ? getColor(R.color.secondary) : getColor(R.color.muted));
            if (note.pinned) header.setTypeface(Typeface.DEFAULT, Typeface.BOLD);
            box.addView(header);

            TextView body = new TextView(this);
            body.setText(note.text == null ? "" : note.text);
            body.setTextSize(14);
            body.setTextColor(getColor(R.color.ink));
            body.setPadding(0, dp(6), 0, dp(6));
            box.addView(body);

            if (canEdit) {
                LinearLayout row = new LinearLayout(this);
                row.setOrientation(LinearLayout.HORIZONTAL);

                MaterialButton editBtn = new MaterialButton(this, null, com.google.android.material.R.attr.borderlessButtonStyle);
                editBtn.setText("Изменить");
                editBtn.setOnClickListener(v -> showNoteDialog(note));
                row.addView(editBtn);

                MaterialButton delBtn = new MaterialButton(this, null, com.google.android.material.R.attr.borderlessButtonStyle);
                delBtn.setText("Удалить");
                delBtn.setTextColor(getColor(R.color.danger));
                delBtn.setOnClickListener(v -> confirmDeleteNote(note));
                row.addView(delBtn);

                box.addView(row);
            }

            card.addView(box);
            notesContainer.addView(card);
        }
    }

    private void showNoteDialog(@Nullable ApiModels.BookingNote existing) {
        View view = getLayoutInflater().inflate(R.layout.dialog_note, null, false);
        EditText textInput = view.findViewById(R.id.noteText);
        CheckBox pinnedBox = view.findViewById(R.id.notePinned);
        if (existing != null) {
            textInput.setText(existing.text);
            pinnedBox.setChecked(existing.pinned);
        }
        new MaterialAlertDialogBuilder(this)
                .setTitle(existing == null ? "Новая заметка" : "Изменить заметку")
                .setView(view)
                .setNegativeButton("Отмена", null)
                .setPositiveButton("Сохранить", (d, w) -> {
                    String text = textInput.getText() == null ? "" : textInput.getText().toString().trim();
                    if (text.isEmpty()) { message("Введите текст заметки"); return; }
                    ApiModels.NoteRequest req = new ApiModels.NoteRequest(text, pinnedBox.isChecked());
                    if (existing == null) {
                        enqueue(api().secureApi().addNote(bookingId, req), r -> {
                            message("Заметка добавлена");
                            loadNotes();
                        }, fail -> errorDialog("Ошибка добавления заметки", fail));
                    } else {
                        enqueue(api().secureApi().updateNote(bookingId, existing.id, req), r -> {
                            message("Заметка обновлена");
                            loadNotes();
                        }, fail -> errorDialog("Ошибка обновления заметки", fail));
                    }
                })
                .show();
    }

    private void confirmDeleteNote(ApiModels.BookingNote note) {
        new MaterialAlertDialogBuilder(this)
                .setTitle("Удалить заметку?")
                .setMessage(note.text)
                .setNegativeButton("Отмена", null)
                .setPositiveButton("Удалить", (d, w) ->
                        enqueue(api().secureApi().deleteNote(bookingId, note.id), ignored -> {
                            message("Заметка удалена");
                            loadNotes();
                        }, fail -> errorDialog("Ошибка удаления заметки", fail)))
                .show();
    }

    private int dp(int value) {
        return (int) (getResources().getDisplayMetrics().density * value + 0.5f);
    }
}
