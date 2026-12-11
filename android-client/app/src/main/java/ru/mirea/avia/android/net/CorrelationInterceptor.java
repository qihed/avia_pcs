package ru.mirea.avia.android.net;
import androidx.annotation.NonNull;
import java.io.IOException;
import java.util.UUID;
import okhttp3.Interceptor;
import okhttp3.Response;

public final class CorrelationInterceptor implements Interceptor {
    @NonNull @Override public Response intercept(@NonNull Chain chain) throws IOException {
        return chain.proceed(chain.request().newBuilder()
                .header("X-Correlation-Id", UUID.randomUUID().toString()).build());
    }
}
