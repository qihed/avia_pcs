package ru.mirea.avia.android;
import android.app.Application;
import ru.mirea.avia.android.net.ApiProvider;

public final class AviaApp extends Application {
    private ApiProvider provider;
    @Override public void onCreate() { super.onCreate(); provider = new ApiProvider(this, BuildConfig.API_BASE_URL); }
    public ApiProvider api() { return provider; }
}
