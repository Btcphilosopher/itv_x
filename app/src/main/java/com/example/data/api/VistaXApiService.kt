package com.example.data.api

import com.example.data.model.AuthResponseDto
import com.example.data.model.BrandConfigDto
import com.example.data.model.ChannelDto
import com.example.data.model.PlaybackAuthorizeRequestDto
import com.example.data.model.PlaybackSessionDto
import com.example.data.model.ProfileDto
import com.example.data.model.ProfilePreferencesPatchDto
import com.example.data.model.ProgrammeDto
import com.example.data.model.ProgressOutDto
import com.example.data.model.ProgressUpsertDto
import com.example.data.model.RecoverConfirmDto
import com.example.data.model.RecoverRequestDto
import com.example.data.model.SearchResponseDto
import com.example.data.model.SignInRequestDto
import com.example.data.model.SubscriptionDto
import com.example.data.model.SubscriptionSimulateDto
import com.example.data.model.WatchlistToggleDto
import retrofit2.http.Body
import retrofit2.http.DELETE
import retrofit2.http.GET
import retrofit2.http.PATCH
import retrofit2.http.POST
import retrofit2.http.Path
import retrofit2.http.Query

interface VistaXApiService {
    @GET("api/v1/health")
    suspend fun health(): Map<String, String>

    @GET("api/v1/config")
    suspend fun getBrandConfig(): BrandConfigDto

    @POST("api/v1/auth/signin")
    suspend fun signIn(@Body req: SignInRequestDto): AuthResponseDto

    @POST("api/v1/auth/recover")
    suspend fun requestRecovery(@Body req: RecoverRequestDto): Map<String, String>

    @POST("api/v1/auth/recover/confirm")
    suspend fun confirmRecovery(@Body req: RecoverConfirmDto): Map<String, String>

    @GET("api/v1/profiles")
    suspend fun getProfiles(): List<ProfileDto>

    @PATCH("api/v1/profiles/{profileId}/preferences")
    suspend fun updateProfilePreferences(
        @Path("profileId") profileId: String,
        @Body patch: ProfilePreferencesPatchDto
    ): ProfileDto

    @GET("api/v1/programmes")
    suspend fun getProgrammes(
        @Query("profile_id") profileId: String? = null,
        @Query("genre") genre: String? = null
    ): List<ProgrammeDto>

    @GET("api/v1/recommendations/{profileId}")
    suspend fun getRecommendations(@Path("profileId") profileId: String): List<ProgrammeDto>

    @GET("api/v1/search")
    suspend fun search(
        @Query("q") query: String,
        @Query("genre") genre: String? = null,
        @Query("profile_id") profileId: String? = null
    ): SearchResponseDto

    @POST("api/v1/playback/authorize")
    suspend fun authorizePlayback(@Body req: PlaybackAuthorizeRequestDto): PlaybackSessionDto

    @GET("api/v1/progress/{profileId}")
    suspend fun getProgress(@Path("profileId") profileId: String): List<ProgressOutDto>

    @POST("api/v1/progress")
    suspend fun upsertProgress(@Body req: ProgressUpsertDto): ProgressOutDto

    @DELETE("api/v1/progress/{profileId}")
    suspend fun clearHistory(@Path("profileId") profileId: String): Map<String, String>

    @GET("api/v1/watchlist/{profileId}")
    suspend fun getWatchlist(@Path("profileId") profileId: String): List<ProgrammeDto>

    @POST("api/v1/watchlist")
    suspend fun addToWatchlist(@Body req: WatchlistToggleDto): Map<String, String>

    @DELETE("api/v1/watchlist/{profileId}/{programmeId}")
    suspend fun removeFromWatchlist(
        @Path("profileId") profileId: String,
        @Path("programmeId") programmeId: String
    ): Map<String, String>

    @GET("api/v1/channels")
    suspend fun getChannels(): List<ChannelDto>

    @GET("api/v1/subscriptions/{accountId}")
    suspend fun getSubscription(@Path("accountId") accountId: String): SubscriptionDto

    @POST("api/v1/subscriptions/sandbox-event")
    suspend fun simulateSubscriptionEvent(@Body req: SubscriptionSimulateDto): SubscriptionDto
}
