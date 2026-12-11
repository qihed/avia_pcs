package ru.mirea.avia.android.net;

import androidx.annotation.NonNull;

import java.io.IOException;


import okhttp3.Interceptor;
import okhttp3.Request;
import okhttp3.Response;
import ru.mirea.avia.android.security.SessionManager;

/** Добавляет Bearer access JWT (Correlation ID добавляет отдельный interceptor), никогда не журналируя секреты. */
public final class AuthInterceptor implements Interceptor {
    private final SessionManager session;

    public AuthInterceptor(SessionManager session) {
        this.session = session;
    }

    @NonNull
    @Override
    public Response intercept(@NonNull Chain chain) throws IOException {
        Request original = chain.request();
        Request.Builder builder = original.newBuilder();

        String token = session.accessToken();
        if (token != null) {
            builder.header("Authorization", "Bearer " + token);
        }
        return chain.proceed(builder.build());
    }
}
