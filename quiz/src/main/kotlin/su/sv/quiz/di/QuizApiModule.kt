package su.sv.quiz.di

import android.content.Context
import dagger.Module
import dagger.Provides
import dagger.hilt.InstallIn
import dagger.hilt.android.qualifiers.ApplicationContext
import dagger.hilt.components.SingletonComponent
import okhttp3.Cache
import okhttp3.OkHttpClient
import retrofit2.Retrofit
import retrofit2.converter.gson.GsonConverterFactory
import su.sv.commonarchitecture.mock.MockInterceptor
import su.sv.quiz.data.api.QuizApi
import java.util.concurrent.TimeUnit
import javax.inject.Qualifier
import javax.inject.Singleton

/**
 * Qualifier для Quiz Retrofit — отдельный от Wiki, чтобы независимые клиенты
 * могли иметь свои таймауты/кэш.
 */
@Qualifier
@Retention(AnnotationRetention.BINARY)
annotation class QuizRetrofit

private const val CONNECTION_TIMEOUT_MS = 20_000L
private const val QUIZ_BASE_URL = "https://svremya.su/"
private const val CACHE_SIZE_BYTES = 5 * 1024 * 1024L // 5 MB

@Module
@InstallIn(SingletonComponent::class)
object QuizApiModule {

    @Provides
    @Singleton
    @QuizRetrofit
    fun provideQuizOkHttpClient(
        @ApplicationContext context: Context,
        mockInterceptor: MockInterceptor,
    ): OkHttpClient {
        return OkHttpClient.Builder()
            .connectTimeout(CONNECTION_TIMEOUT_MS, TimeUnit.MILLISECONDS)
            .readTimeout(CONNECTION_TIMEOUT_MS, TimeUnit.MILLISECONDS)
            .writeTimeout(CONNECTION_TIMEOUT_MS, TimeUnit.MILLISECONDS)
            .cache(Cache(context.cacheDir.resolve("quiz_http_cache"), CACHE_SIZE_BYTES))
            .addInterceptor(mockInterceptor)
            .build()
    }

    @Provides
    @Singleton
    @QuizRetrofit
    fun provideQuizRetrofit(
        @QuizRetrofit client: OkHttpClient,
    ): Retrofit {
        return Retrofit.Builder()
            .baseUrl(QUIZ_BASE_URL)
            .client(client)
            .addConverterFactory(GsonConverterFactory.create())
            .build()
    }

    @Provides
    @Singleton
    fun provideQuizApi(
        @QuizRetrofit retrofit: Retrofit,
    ): QuizApi {
        return retrofit.create(QuizApi::class.java)
    }
}
