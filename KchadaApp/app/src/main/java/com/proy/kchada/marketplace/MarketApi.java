package com.proy.kchada.marketplace;

import com.google.gson.JsonArray;
import com.google.gson.JsonObject;

import retrofit2.Call;
import retrofit2.http.Body;
import retrofit2.http.DELETE;
import retrofit2.http.GET;
import retrofit2.http.HTTP;
import retrofit2.http.PATCH;
import retrofit2.http.POST;
import retrofit2.http.PUT;
import retrofit2.http.Path;
import retrofit2.http.Query;

public interface MarketApi {

    @GET("api/posts")
    Call<JsonArray> posts(
            @Query("limit") int limit,
            @Query("after") String after
    );

    @GET("api/posts/explore")
    Call<JsonArray> explore(
            @Query("category") String category,
            @Query("department") String department,
            @Query("q") String search,
            @Query("limit") int limit
    );

    @GET("api/posts/{id}")
    Call<JsonObject> post(@Path("id") String id);

    @POST("api/posts")
    Call<JsonObject> createPost(@Body JsonObject body);

    @GET("api/posts/categories")
    Call<JsonArray> categories();

    @GET("api/departments")
    Call<JsonArray> departments();

    @GET("api/interactions/saved")
    Call<JsonArray> saved();

    @GET("api/interactions/{id}/me")
    Call<JsonObject> myInteraction(@Path("id") String id);

    @PUT("api/interactions/{id}/like")
    Call<JsonObject> like(@Path("id") String id);

    @DELETE("api/interactions/{id}/like")
    Call<JsonObject> unlike(@Path("id") String id);

    @PUT("api/interactions/{id}/save")
    Call<JsonObject> save(@Path("id") String id);

    @DELETE("api/interactions/{id}/save")
    Call<JsonObject> unsave(@Path("id") String id);

    @GET("api/posts/{id}/comments")
    Call<JsonArray> comments(@Path("id") String id);

    @POST("api/posts/{id}/comments")
    Call<JsonObject> comment(
            @Path("id") String id,
            @Body JsonObject body
    );

    @GET("api/notifications")
    Call<JsonArray> notifications();

    @GET("api/notifications/unread-count")
    Call<JsonObject> unreadNotificationCount();

    @PUT("api/notifications/{id}/read")
    Call<Void> markNotificationRead(@Path("id") String id);

    @PUT("api/notifications/read-all")
    Call<Void> markAllNotificationsRead();

    @DELETE("api/notifications/{id}")
    Call<Void> deleteNotification(@Path("id") String id);

    @PUT("api/notifications/devices")
    Call<Void> registerNotificationDevice(
            @Body JsonObject body
    );

    @HTTP(
            method = "DELETE",
            path = "api/notifications/devices",
            hasBody = true
    )
    Call<Void> unregisterNotificationDevice(
            @Body JsonObject body
    );

    @GET("api/profile/me")
    Call<JsonObject> myProfile();

    @GET("api/profile/{id}")
    Call<JsonObject> profile(@Path("id") String id);

    @GET("api/profile/{id}")
    Call<JsonObject> profileView(@Path("id") String id);

    @GET("api/profile/{id}/posts")
    Call<JsonArray> profilePosts(@Path("id") String id);

    @PUT("api/profile/me")
    Call<JsonObject> editProfile(@Body JsonObject body);

    @PUT("api/profile/me")
    Call<JsonObject> updateMyProfile(@Body JsonObject body);

    @PUT("api/profile/{id}/follow")
    Call<JsonObject> follow(
            @Path("id") String id,
            @Body JsonObject body
    );

    @PUT("api/profile/{id}/follow")
    Call<JsonObject> setFollow(
            @Path("id") String id,
            @Body JsonObject body
    );

    @POST("api/posts/editor")
    Call<JsonObject> publishThreePhotos(
            @Body JsonObject body
    );

    @PUT("api/posts/{id}/editor")
    Call<JsonObject> editPublication(
            @Path("id") String id,
            @Body JsonObject body
    );

    @PUT("api/posts/{id}/availability")
    Call<JsonObject> setPublicationAvailability(
            @Path("id") String id,
            @Body JsonObject body
    );

    @PATCH("api/posts/{id}/management/sold")
    Call<JsonObject> markPostSold(@Path("id") String id);

    @DELETE("api/posts/{id}/management")
    Call<Void> deleteMyPost(@Path("id") String id);
}
