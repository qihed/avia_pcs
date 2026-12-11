package ru.mirea.avia.android.net;
import com.google.gson.Gson;
import java.net.ConnectException;
import java.net.SocketTimeoutException;
import java.net.UnknownHostException;
import java.io.IOException;
import java.util.Map;
import retrofit2.Response;
import ru.mirea.avia.android.model.ApiModels;

public final class ApiErrorUtil {
    private ApiErrorUtil() {}
    public static String message(Response<?> response) {
        try {
            ApiModels.ApiError value = new Gson().fromJson(response.errorBody().charStream(), ApiModels.ApiError.class);
            if (value == null) return "HTTP " + response.code();
            StringBuilder result = new StringBuilder(value.message == null ? "HTTP " + response.code() : value.message);
            if (value.validationErrors != null)
                for (Map.Entry<String, String> pair : value.validationErrors.entrySet())
                    result.append("\n").append(pair.getKey()).append(": ").append(pair.getValue());
            if (value.correlationId != null) result.append("\nID: ").append(value.correlationId);
            return result.toString();
        } catch (Exception ignored) { return "HTTP " + response.code(); }
    }
    public static String throwable(Throwable error) {
        if (error instanceof SocketTimeoutException) return "Время ожидания сервера истекло";
        if (error instanceof UnknownHostException || error instanceof ConnectException) return "Сервер авиабронирований недоступен";
        if (error instanceof IOException) return "Ошибка сети";
        return "Не удалось выполнить запрос";
    }
}
