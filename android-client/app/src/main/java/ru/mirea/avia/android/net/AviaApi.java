package ru.mirea.avia.android.net;

import java.util.List;
import java.util.Map;
import okhttp3.MultipartBody;
import retrofit2.Call;
import retrofit2.http.*;
import ru.mirea.avia.android.model.ApiModels;

/** Контракты актуального Spring Boot REST API Авиа ПЦС. */
public interface AviaApi {
    @POST("auth/login") Call<ApiModels.AuthResponse> login(@Body ApiModels.LoginRequest r);
    @POST("auth/refresh") Call<ApiModels.AuthResponse> refresh(@Body ApiModels.RefreshRequest r);
    @POST("auth/logout") Call<Void> logout(@Body ApiModels.RefreshRequest r);
    @POST("auth/change-password") Call<ApiModels.AuthResponse> changePassword(@Body ApiModels.ChangePasswordRequest r);
    @GET("auth/me") Call<ApiModels.CurrentUser> me();

    @GET("analytics") Call<ApiModels.Analytics> analytics();
    @GET("analytics/mobile") Call<ApiModels.MobileAnalytics> mobileAnalytics();

    @GET("items") Call<ApiModels.PageResponse<ApiModels.Booking>> bookings(
            @Query("q") String search,
            @Query("archived") boolean archived,
            @Query("status") String status,
            @Query("fareClass") String fareClass,
            @Query("urgency") String urgency,
            @Query("extraBaggage") Boolean extraBaggage,
            @Query("tag") String tag,
            @Query("sort") String sort,
            @Query("page") int page,
            @Query("size") int size);

    @GET("items/{id}") Call<ApiModels.Booking> booking(@Path("id") String id);
    @POST("items") Call<ApiModels.Booking> createBooking(@Body ApiModels.BookingRequest r);
    @PUT("items/{id}") Call<ApiModels.Booking> updateBooking(@Path("id") String id, @Body ApiModels.BookingRequest r);
    @PATCH("items/{id}/status") Call<ApiModels.Booking> changeBookingStatus(@Path("id") String id, @Body ApiModels.StatusRequest r);
    @PUT("items/{id}/tags") Call<ApiModels.Booking> setBookingTags(@Path("id") String id, @Body ApiModels.TagsRequest r);
    @GET("items/tags") Call<List<ApiModels.TagUsage>> tags();
    @DELETE("items/{id}") Call<ApiModels.Booking> archiveBooking(@Path("id") String id, @Query("version") long version);
    @POST("items/{id}/restore") Call<ApiModels.Booking> restoreBooking(@Path("id") String id, @Body ApiModels.VersionRequest r);
    @DELETE("items/{id}/permanent") Call<Void> deleteBookingPermanent(@Path("id") String id, @Query("version") long version);
    @POST("items/bulk") Call<ApiModels.BulkResult> bulkBookings(@Body ApiModels.BulkRequest r);

    @GET("items/{id}/notes") Call<List<ApiModels.BookingNote>> notes(@Path("id") String id);
    @POST("items/{id}/notes") Call<ApiModels.BookingNote> addNote(@Path("id") String id, @Body ApiModels.NoteRequest r);
    @PUT("items/{id}/notes/{noteId}") Call<ApiModels.BookingNote> updateNote(
            @Path("id") String id, @Path("noteId") String noteId, @Body ApiModels.NoteRequest r);
    @DELETE("items/{id}/notes/{noteId}") Call<Void> deleteNote(@Path("id") String id, @Path("noteId") String noteId);

    @GET("references/flights") Call<List<ApiModels.Flight>> flights();
    @POST("references/flights") Call<ApiModels.Flight> createFlight(@Body ApiModels.FlightRequest r);
    @PUT("references/flights/{id}") Call<ApiModels.Flight> updateFlight(@Path("id") String id, @Body ApiModels.FlightRequest r);
    @DELETE("references/flights/{id}") Call<Void> deleteFlight(@Path("id") String id, @Query("version") long version);

    @GET("references/passengers") Call<List<ApiModels.Passenger>> passengers();
    @POST("references/passengers") Call<ApiModels.Passenger> createPassenger(@Body ApiModels.PassengerRequest r);
    @PUT("references/passengers/{id}") Call<ApiModels.Passenger> updatePassenger(@Path("id") String id, @Body ApiModels.PassengerRequest r);
    @DELETE("references/passengers/{id}") Call<Void> deletePassenger(@Path("id") String id);

    @GET("bookings/management/csv") Call<ApiModels.CsvExportResponse> exportCsv();
    @Multipart @POST("bookings/management/csv/preview") Call<ApiModels.CsvPreviewResponse> previewCsv(@Part MultipartBody.Part file);
    @Multipart @POST("bookings/management/csv/apply") Call<Map<String, Integer>> applyCsv(@Part MultipartBody.Part file);

    @GET("admin/users") Call<ApiModels.PageResponse<ApiModels.AdminUser>> users(
            @Query("q") String search,
            @Query("role") String role,
            @Query("enabled") Boolean enabled,
            @Query("page") int page,
            @Query("size") int size);
    @POST("admin/users") Call<ApiModels.UserWithPasswordResponse> createUser(@Body ApiModels.CreateUserRequest r);
    @PUT("admin/users/{id}") Call<ApiModels.AdminUser> updateUser(@Path("id") String id, @Body ApiModels.UpdateUserRequest r);
    @POST("admin/users/{id}/reset-password") Call<ApiModels.UserWithPasswordResponse> resetUserPassword(@Path("id") String id);
    @POST("admin/users/{id}/unlock") Call<ApiModels.AdminUser> unlockUser(@Path("id") String id);

    @GET("admin/audit") Call<List<ApiModels.AuditEvent>> audit(
            @Query("q") String search,
            @Query("eventType") String eventType,
            @Query("limit") int limit);
}
