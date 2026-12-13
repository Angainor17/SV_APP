package su.sv.quiz.di

import dagger.Binds
import dagger.Module
import dagger.Provides
import dagger.hilt.InstallIn
import dagger.hilt.components.SingletonComponent
import su.sv.quiz.data.repository.QuizRepositoryImpl
import su.sv.quiz.data.source.ApiQuizDataSource
import su.sv.quiz.data.source.MockQuizDataSource
import su.sv.quiz.data.source.QuizDataSource
import su.sv.quiz.data.storage.QuizStateStorage
import su.sv.quiz.data.storage.QuizStateStorageImpl
import su.sv.quiz.domain.repository.QuizRepository
import javax.inject.Singleton

@Module
@InstallIn(SingletonComponent::class)
abstract class QuizModule {

    @Binds
    @Singleton
    abstract fun bindQuizRepository(impl: QuizRepositoryImpl): QuizRepository

    @Binds
    @Singleton
    abstract fun bindQuizStateStorage(impl: QuizStateStorageImpl): QuizStateStorage

    companion object {

        /**
         * Переключатель источника данных.
         * true  — мок-данные с искусственной задержкой;
         * false — реальный API: квизы читаются с svremya.su (страницы `Quiz:`).
         */
        private const val USE_MOCK_DATA_SOURCE = false

        @Provides
        @Singleton
        fun provideDataSource(
            mock: MockQuizDataSource,
            api: ApiQuizDataSource,
        ): QuizDataSource = if (USE_MOCK_DATA_SOURCE) mock else api
    }
}
