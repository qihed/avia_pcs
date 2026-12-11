package ru.mirea.avia.android.net;

import java.util.List;
import java.util.Map;
import retrofit2.Call;
import retrofit2.http.*;
import ru.mirea.avia.android.model.ApiModels;

/** Контракты актуального Spring Boot API. Коллеги расширяют этот интерфейс своими методами. */
public interface AviaApi {
    @POST("auth/login") Call<ApiModels.AuthResponse> login(@Body ApiModels.LoginRequest r);
    @POST("auth/refresh") Call<ApiModels.AuthResponse> refresh(@Body ApiModels.RefreshRequest r);
    @POST("auth/logout") Call<Void> logout(@Body ApiModels.RefreshRequest r);
    @POST("auth/change-password") Call<ApiModels.AuthResponse> changePassword(@Body ApiModels.ChangePasswordRequest r);
    @GET("auth/me") Call<ApiModels.CurrentUser> me();

    @GET("analytics") Call<ApiModels.Analytics> analytics();
    @GET("analytics/mobile") Call<ApiModels.MobileAnalytics> mobileAnalytics();

    @GET("items") Call<ApiModels.PageResponse<ApiModels.Booking>> bookings(
            @Query("q") String search, @Query("archived") boolean archived,
            @Query("page") int page, @Query("size") int size);
    @GET("items/{id}") Call<ApiModels.Booking> booking(@Path("id") String id);
    @GET("references/flights") Call<List<ApiModels.Flight>> flights();
    @GET("references/passengers") Call<List<ApiModels.Passenger>> passengers();
    // Точки интеграции для команды. Создание/изменение бронирований, заметки и массовые
    // операции реализуются по /api/items, CSV — по /api/bookings/management/csv/*.
}
