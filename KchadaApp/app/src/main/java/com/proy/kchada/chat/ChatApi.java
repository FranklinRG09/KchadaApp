
package com.proy.kchada.chat;

import com.google.gson.JsonArray;
import com.google.gson.JsonObject;

import retrofit2.Call;
import retrofit2.http.Body;
import retrofit2.http.GET;
import retrofit2.http.POST;
import retrofit2.http.PUT;
import retrofit2.http.Path;
import retrofit2.http.Query;

public interface ChatApi {

    @GET("api/auth/me")
    Call<JsonObject> getCurrentUser();

    @GET("api/chats")
    Call<JsonArray> myChats(@Query("limit") int limit);

    @POST("api/chats")
    Call<JsonObject> openChat(
            @Body JsonObject request
    );

    @GET("api/chats/{id}")
    Call<JsonObject> getChat(
            @Path("id") String chatId
    );

    @GET("api/chats/{id}/messages")
    Call<JsonArray> messages(
            @Path("id") String chatId,
            @Query("limit") int limit,
            @Query("before") Long before
    );

    @POST("api/chats/{id}/messages")
    Call<JsonObject> sendMessage(
            @Path("id") String chatId,
            @Body JsonObject request
    );

    @PUT("api/chats/{id}/read")
    Call<JsonObject> markRead(
            @Path("id") String chatId
    );

    @GET("api/profile/{id}")
    Call<JsonObject> getProfile(
            @Path("id") String userId
    );

    @GET("api/posts/{id}")
    Call<JsonObject> getPost(
            @Path("id") String postId
    );
}
