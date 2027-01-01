package com.franvi.gymlog.data.remote

import retrofit2.Response
import retrofit2.http.Body
import retrofit2.http.DELETE
import retrofit2.http.GET
import retrofit2.http.Header
import retrofit2.http.POST
import retrofit2.http.PUT
import retrofit2.http.Query

interface SupabaseApi {
    // GoTrue Auth
    @POST("auth/v1/signup")
    suspend fun signUp(@Body body: AuthCredentialsRequest): Response<AuthSessionResponse>

    @POST("auth/v1/token?grant_type=password")
    suspend fun signInWithPassword(@Body body: AuthCredentialsRequest): Response<AuthSessionResponse>

    @POST("auth/v1/token?grant_type=refresh_token")
    suspend fun refreshToken(@Body body: RefreshTokenRequest): Response<AuthSessionResponse>

    @POST("auth/v1/logout")
    suspend fun logout(): Response<Unit>

    @POST("auth/v1/recover")
    suspend fun recoverPassword(@Body body: RecoverPasswordRequest): Response<Unit>

    @PUT("auth/v1/user")
    suspend fun updatePassword(@Body body: UpdatePasswordRequest): Response<AuthUserDto>

    @POST("functions/v1/delete-account")
    suspend fun deleteAccount(): Response<Unit>

    // Contract #2 & #3: Workouts RPCs
    // Raw rows on purpose: the RPC serves flat rows (one per set) since
    // migration 20261210120000_bilbo_method and nested workouts on legacy
    // deployments. RemoteWorkoutParser regroups both shapes; a typed DTO here
    // would reject whichever shape the deployment does not use.
    @POST("rest/v1/rpc/get_workouts_with_sets")
    suspend fun getWorkoutsWithSets(
        @Body params: Map<String, @JvmSuppressWildcards Any>
    ): Response<List<Map<String, @JvmSuppressWildcards Any?>>>

    @POST("rest/v1/rpc/save_workout_with_sets")
    suspend fun saveWorkoutWithSets(
        @Body payload: Map<String, @JvmSuppressWildcards Any?>
    ): Response<Unit>

    @DELETE("rest/v1/workouts")
    suspend fun deleteWorkout(
        @Query("id") idFilter: String
    ): Response<Unit>

    // Exercises & Favorites
    @POST("rest/v1/rpc/get_exercises_with_usage")
    suspend fun getExercisesWithUsage(): Response<List<ExerciseRemoteDto>>

    @GET("rest/v1/exercises")
    suspend fun getExercises(
        @Query("select") select: String = "*",
        @Query("order") order: String = "name.asc"
    ): Response<List<ExerciseRemoteDto>>

    @POST("rest/v1/exercises")
    suspend fun upsertExercise(
        @Header("Prefer") prefer: String = "resolution=merge-duplicates",
        @Body dto: ExerciseRemoteDto
    ): Response<Unit>

    @DELETE("rest/v1/exercises")
    suspend fun deleteExercise(
        @Query("id") idFilter: String
    ): Response<Unit>

    @GET("rest/v1/exercise_favorites")
    suspend fun getExerciseFavorites(
        @Query("select") select: String = "user_id,exercise_id"
    ): Response<List<ExerciseFavoriteRemoteDto>>

    @POST("rest/v1/exercise_favorites")
    suspend fun upsertExerciseFavorite(
        @Header("Prefer") prefer: String = "resolution=merge-duplicates",
        @Body dto: ExerciseFavoriteRemoteDto
    ): Response<Unit>

    @DELETE("rest/v1/exercise_favorites")
    suspend fun deleteExerciseFavorite(
        @Query("user_id") userIdFilter: String,
        @Query("exercise_id") exerciseIdFilter: String
    ): Response<Unit>

    // Contract #1: user_routines(user_id, routine jsonb, updated_at), on_conflict=user_id
    @GET("rest/v1/user_routines")
    suspend fun getUserRoutines(
        @Query("user_id") userIdFilter: String,
        @Query("select") select: String = "user_id,routine,updated_at"
    ): Response<List<UserRoutineRowDto>>

    @POST("rest/v1/user_routines")
    suspend fun upsertUserRoutines(
        @Query("on_conflict") onConflict: String = "user_id",
        @Header("Prefer") prefer: String = "resolution=merge-duplicates",
        @Body row: UserRoutineRowDto
    ): Response<Unit>

    // Note: exercise_goals does NOT exist on backend — kept strictly local in Room.

    // Contract #6: body_measurements(date), on_conflict=user_id,date
    @GET("rest/v1/body_measurements")
    suspend fun getBodyMeasurements(
        @Query("select") select: String = "*",
        @Query("order") order: String = "date.desc"
    ): Response<List<BodyMeasurementRemoteDto>>

    @POST("rest/v1/body_measurements")
    suspend fun upsertBodyMeasurement(
        @Query("on_conflict") onConflict: String = "user_id,date",
        @Header("Prefer") prefer: String = "resolution=merge-duplicates",
        @Body dto: BodyMeasurementRemoteDto
    ): Response<Unit>

    @DELETE("rest/v1/body_measurements")
    suspend fun deleteBodyMeasurement(
        @Query("user_id") userIdFilter: String,
        @Query("date") dateFilter: String
    ): Response<Unit>

    // Contract #7: Cardio — save via save_cardio_session RPC
    @GET("rest/v1/cardio_sessions")
    suspend fun getCardioSessions(
        @Query("select") select: String = "*"
    ): Response<List<CardioRemoteDto>>

    @POST("rest/v1/rpc/save_cardio_session")
    suspend fun saveCardioSession(
        @Body payload: Map<String, @JvmSuppressWildcards Any?>
    ): Response<Unit>

    @DELETE("rest/v1/cardio_sessions")
    suspend fun deleteCardioSession(
        @Query("id") idFilter: String
    ): Response<Unit>

    // Note: progression_log does NOT exist on backend — kept strictly local in Room.

    // Contract #9: Bilbo cycles — written by RPCs only, never direct table writes
    @GET("rest/v1/bilbo_cycles")
    suspend fun getBilboCycles(
        @Query("select") select: String = "*"
    ): Response<List<BilboRemoteDto>>

    @POST("rest/v1/rpc/get_or_init_bilbo_cycle")
    suspend fun getOrInitBilboCycle(
        @Body payload: BilboRpcPayload
    ): Response<BilboRemoteDto>

    @POST("rest/v1/rpc/propose_next_bilbo_weight")
    suspend fun proposeNextBilboWeight(
        @Body payload: BilboRpcPayload
    ): Response<BilboRemoteDto>

    // Contract #4: personal_records — strictly read-only (server-generated)
    @GET("rest/v1/personal_records")
    suspend fun getPersonalRecords(
        @Query("select") select: String = "*"
    ): Response<List<PersonalRecordRemoteDto>>
}

