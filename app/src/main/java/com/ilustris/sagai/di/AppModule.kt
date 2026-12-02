package com.ilustris.sagai.di

import com.ilustris.sagai.features.characters.data.source.CharacterKnowledgeDao
import com.ilustris.sagai.features.progression.data.source.ProgressionDao
import com.ilustris.sagai.features.saga.datasource.EpilogueMessageDao
import android.content.Context
import androidx.work.WorkManager
import coil3.ImageLoader
import coil3.request.crossfade
import com.google.firebase.Firebase
import com.google.firebase.remoteconfig.FirebaseRemoteConfig
import com.google.firebase.remoteconfig.remoteConfig
import com.google.firebase.remoteconfig.remoteConfigSettings
import com.google.gson.Gson
import com.ilustris.sagai.core.ai.AudioGenClient
import com.ilustris.sagai.core.ai.AudioGenClientImpl
import com.ilustris.sagai.core.ai.GemmaClient
import com.ilustris.sagai.core.ai.ImageGenerator
import com.ilustris.sagai.core.ai.ImageGeneratorImpl
import com.ilustris.sagai.core.ai.ImagenClient
import com.ilustris.sagai.core.ai.ImagenClientImpl
import com.ilustris.sagai.core.ai.debug.DebugImageFallbackService
import com.ilustris.sagai.core.ai.key.QuotaStatusService
import com.ilustris.sagai.core.ai.key.UserApiKeyStore
import com.ilustris.sagai.core.ai.key.UserApiKeyStoreImpl
import com.ilustris.sagai.core.ai.local.LocalAiConfigLoader
import com.ilustris.sagai.core.ai.local.LocalAiExecutor
import com.ilustris.sagai.core.ai.local.MlKitLocalAiExecutor
import com.ilustris.sagai.core.ai.services.GenreConfigService
import com.ilustris.sagai.core.ai.services.GenreVisualConfigService
import com.ilustris.sagai.core.ai.services.ImageConfigService
import com.ilustris.sagai.core.ai.services.PromptService
import com.ilustris.sagai.core.ai.services.PromptServiceImpl
import com.ilustris.sagai.core.analytics.AnalyticsService
import com.ilustris.sagai.core.database.DatabaseBuilder
import com.ilustris.sagai.core.database.SagaDatabase
import com.ilustris.sagai.core.database.backup.DatabaseBackupService
import com.ilustris.sagai.core.database.source.AIAuditLogDao
import com.ilustris.sagai.core.datastore.DataStorePreferences
import com.ilustris.sagai.core.datastore.DataStorePreferencesImpl
import com.ilustris.sagai.core.file.BackupService
import com.ilustris.sagai.core.file.FileCacheService
import com.ilustris.sagai.core.file.FileHelper
import com.ilustris.sagai.core.file.FileManager
import com.ilustris.sagai.core.file.GenreReferenceHelper
import com.ilustris.sagai.core.lifecycle.AppLifecycleManager
import com.ilustris.sagai.core.lifecycle.AppLifecycleManagerImpl
import com.ilustris.sagai.core.media.MediaPlayerManager
import com.ilustris.sagai.core.media.MediaPlayerManagerImpl
import com.ilustris.sagai.core.media.SoundFxService
import com.ilustris.sagai.core.network.GeminiApiClient
import com.ilustris.sagai.core.notifications.ScheduledNotificationService
import com.ilustris.sagai.core.notifications.ScheduledNotificationServiceImpl
import com.ilustris.sagai.core.notifications.WorkManagerScheduler
import com.ilustris.sagai.core.notifications.WorkManagerSchedulerImpl
import com.ilustris.sagai.core.permissions.PermissionService
import com.ilustris.sagai.core.segmentation.ImageSegmentationHelper
import com.ilustris.sagai.core.services.AgeVerificationService
import com.ilustris.sagai.core.services.BillingService
import com.ilustris.sagai.core.services.EmotionalToneVisualService
import com.ilustris.sagai.core.services.FirebaseInstallationService
import com.ilustris.sagai.core.services.MascotExpressionService
import com.ilustris.sagai.core.services.RemoteConfigService
import com.ilustris.sagai.core.services.SideEffectService
import com.ilustris.sagai.core.usecase.PaletteUseCase
import com.ilustris.sagai.core.usecase.PaletteUseCaseImpl
import com.ilustris.sagai.core.utils.StringResourceHelper
import com.ilustris.sagai.features.act.data.repository.ActRepository
import com.ilustris.sagai.features.act.data.repository.ActRepositoryImpl
import com.ilustris.sagai.features.act.data.source.ActDao
import com.ilustris.sagai.features.act.data.usecase.ActUseCase
import com.ilustris.sagai.features.act.data.usecase.ActUseCaseImpl
import com.ilustris.sagai.features.act.data.usecase.BookUseCase
import com.ilustris.sagai.features.act.data.usecase.BookUseCaseImpl
import com.ilustris.sagai.features.act.ui.BookPageMapper
import com.ilustris.sagai.features.chapter.data.repository.ChapterRepository
import com.ilustris.sagai.features.chapter.data.repository.ChapterRepositoryImpl
import com.ilustris.sagai.features.chapter.data.source.ChapterDao
import com.ilustris.sagai.features.chapter.data.usecase.ChapterUseCase
import com.ilustris.sagai.features.chapter.data.usecase.ChapterUseCaseImpl
import com.ilustris.sagai.features.characters.data.source.CharacterDao
import com.ilustris.sagai.features.characters.data.usecase.CharacterUseCase
import com.ilustris.sagai.features.characters.data.usecase.CharacterUseCaseImpl
import com.ilustris.sagai.features.characters.events.data.repository.CharacterEventRepository
import com.ilustris.sagai.features.characters.events.data.repository.CharacterEventRepositoryImpl
import com.ilustris.sagai.features.characters.events.data.source.CharacterEventDao
import com.ilustris.sagai.features.characters.relations.data.repository.CharacterRelationRepository
import com.ilustris.sagai.features.characters.relations.data.repository.CharacterRelationRepositoryImpl
import com.ilustris.sagai.features.characters.relations.data.source.CharacterRelationDao
import com.ilustris.sagai.features.characters.relations.data.source.RelationshipUpdateEventDao
import com.ilustris.sagai.features.characters.relations.data.usecase.CharacterRelationUseCase
import com.ilustris.sagai.features.characters.relations.data.usecase.CharacterRelationUseCaseImpl
import com.ilustris.sagai.features.characters.repository.CharacterRepository
import com.ilustris.sagai.features.characters.repository.CharacterRepositoryImpl
import com.ilustris.sagai.features.faq.data.repository.FaqRepository
import com.ilustris.sagai.features.faq.data.repository.FaqRepositoryImpl
import com.ilustris.sagai.features.home.data.usecase.HomeUseCase
import com.ilustris.sagai.features.home.data.usecase.HomeUseCaseImpl
import com.ilustris.sagai.features.home.data.usecase.SagaHistoryUseCase
import com.ilustris.sagai.features.home.data.usecase.SagaHistoryUseCaseImpl
import com.ilustris.sagai.features.onboarding.data.OnboardingStateMapper
import com.ilustris.sagai.features.onboarding.domain.OnboardingUseCase
import com.ilustris.sagai.features.onboarding.domain.OnboardingUseCaseImpl
import com.ilustris.sagai.features.player.data.repository.PlayerProfileRepository
import com.ilustris.sagai.features.player.data.repository.PlayerProfileRepositoryImpl
import com.ilustris.sagai.features.player.domain.PlayerProfileUseCase
import com.ilustris.sagai.features.player.domain.PlayerProfileUseCaseImpl
import com.ilustris.sagai.features.player.domain.UserIdentityUseCase
import com.ilustris.sagai.features.player.domain.UserIdentityUseCaseImpl
import com.ilustris.sagai.features.playthrough.PlaythroughUseCase
import com.ilustris.sagai.features.playthrough.PlaythroughUseCaseImpl
import com.ilustris.sagai.features.saga.chat.data.manager.ChatNotificationManager
import com.ilustris.sagai.features.saga.chat.data.manager.ChatNotificationManagerImpl
import com.ilustris.sagai.features.saga.chat.data.manager.NarrativeActionExecutorImpl
import com.ilustris.sagai.features.saga.chat.data.manager.SagaContentManager
import com.ilustris.sagai.features.saga.chat.data.manager.SagaContentManagerImpl
import com.ilustris.sagai.features.saga.chat.data.usecase.EpilogueChatUseCase
import com.ilustris.sagai.features.saga.chat.data.usecase.EpilogueChatUseCaseImpl
import com.ilustris.sagai.features.saga.chat.data.usecase.GetInputSuggestionsUseCase
import com.ilustris.sagai.features.saga.chat.data.usecase.GetInputSuggestionsUseCaseImpl
import com.ilustris.sagai.features.saga.chat.data.usecase.MessageUseCase
import com.ilustris.sagai.features.saga.chat.data.usecase.MessageUseCaseImpl
import com.ilustris.sagai.features.saga.chat.domain.manager.NarrativeActionExecutor
import com.ilustris.sagai.features.saga.chat.repository.MessageRepository
import com.ilustris.sagai.features.saga.chat.repository.MessageRepositoryImpl
import com.ilustris.sagai.features.saga.chat.repository.ReactionRepository
import com.ilustris.sagai.features.saga.chat.repository.SagaBackupService
import com.ilustris.sagai.features.saga.chat.repository.SagaBackupServiceImpl
import com.ilustris.sagai.features.saga.chat.repository.SagaRepository
import com.ilustris.sagai.features.saga.chat.repository.SagaRepositoryImpl
import com.ilustris.sagai.features.saga.datasource.MessageDao
import com.ilustris.sagai.features.saga.datasource.ReactionDao
import com.ilustris.sagai.features.saga.datasource.ReactionRepositoryImpl
import com.ilustris.sagai.features.saga.datasource.SagaDao
import com.ilustris.sagai.features.saga.detail.data.usecase.SagaDetailUseCase
import com.ilustris.sagai.features.saga.detail.data.usecase.SagaDetailUseCaseImpl
import com.ilustris.sagai.features.saga.detail.data.usecase.mapper.SagaDetailUIMapper
import com.ilustris.sagai.features.saga.detail.review.domain.SagaReviewUseCase
import com.ilustris.sagai.features.saga.detail.review.domain.SagaReviewUseCaseImpl
import com.ilustris.sagai.features.settings.domain.SettingsUseCase
import com.ilustris.sagai.features.settings.domain.SettingsUseCaseImpl
import com.ilustris.sagai.features.settings.domain.audit.usecase.AIAuditLogUseCaseImpl
import com.ilustris.sagai.features.share.domain.SharePlayUseCase
import com.ilustris.sagai.features.share.domain.SharePlayUseCaseImpl
import com.ilustris.sagai.features.timeline.data.repository.TimelineRepository
import com.ilustris.sagai.features.timeline.data.repository.TimelineRepositoryImpl
import com.ilustris.sagai.features.timeline.data.source.TimelineDao
import com.ilustris.sagai.features.timeline.domain.TimelineMapper
import com.ilustris.sagai.features.progression.domain.CharacterProgressionUseCase
import com.ilustris.sagai.features.progression.domain.CharacterProgressionUseCaseImpl
import com.ilustris.sagai.features.timeline.domain.TimelineUseCase
import com.ilustris.sagai.features.timeline.domain.TimelineUseCaseImpl
import com.ilustris.sagai.features.wiki.data.mapper.WikiMapper
import com.ilustris.sagai.features.geography.data.repository.WorldLocationRepository
import com.ilustris.sagai.features.geography.data.repository.WorldLocationRepositoryImpl
import com.ilustris.sagai.features.geography.data.usecase.WorldLocationUseCase
import com.ilustris.sagai.features.geography.data.usecase.WorldLocationUseCaseImpl
import com.ilustris.sagai.features.wiki.data.repository.WikiRepository
import com.ilustris.sagai.features.wiki.data.repository.WikiRepositoryImpl
import com.ilustris.sagai.features.wiki.data.source.WikiDao
import com.ilustris.sagai.features.wiki.data.usecase.EmotionalUseCase
import com.ilustris.sagai.features.wiki.data.usecase.EmotionalUseCaseImpl
import com.ilustris.sagai.features.wiki.data.usecase.WikiUseCase
import com.ilustris.sagai.features.wiki.data.usecase.WikiUseCaseImpl
import dagger.Binds
import dagger.Module
import dagger.Provides
import dagger.hilt.InstallIn
import dagger.hilt.android.qualifiers.ApplicationContext
import dagger.hilt.components.SingletonComponent
import javax.inject.Singleton

@InstallIn(SingletonComponent::class)
@Module
object AppModule {
    @Provides
    @Singleton
    fun providesAppLifecycleManager(): AppLifecycleManager = AppLifecycleManagerImpl()

    @Provides
    @Singleton
    fun providesFileManager(
        @ApplicationContext context: Context,
        fileHelper: FileHelper,
    ) = FileManager(
        fileHelper,
        context,
    )

    @Provides
    @Singleton
    fun providesPermissionService(
        @ApplicationContext context: Context,
    ) = PermissionService(context)

    @Provides
    @Singleton
    fun providesBackupService(
        @ApplicationContext context: Context,
        preferences: DataStorePreferences,
        fileHelper: FileHelper,
        database: SagaDatabase,
    ) = BackupService(context, preferences, fileHelper, database)

    @Provides
    @Singleton
    fun providesImageSegmentationHelper(
        @ApplicationContext context: Context,
    ) = ImageSegmentationHelper(
        context,
    )

    @Provides
    @Singleton
    fun provideImageLoader(
        @ApplicationContext context: Context,
    ): ImageLoader =
        ImageLoader
            .Builder(context)
            .crossfade(true)
            .build()

    @Provides
    @Singleton
    fun providesReferenceHelper(
        @ApplicationContext context: Context,
        firebaseRemoteConfig: RemoteConfigService,
        imageLoader: ImageLoader,
    ) = GenreReferenceHelper(
        context,
        firebaseRemoteConfig,
        imageLoader,
    )

    @Provides
    @Singleton
    fun provideWorkManager(
        @ApplicationContext context: Context,
    ): WorkManager = WorkManager.getInstance(context)

    @Provides
    @Singleton
    fun provideGson(): Gson = Gson()

    @Provides
    @Singleton
    fun provideSagaDatabase(databaseBuilder: DatabaseBuilder): SagaDatabase = databaseBuilder.buildDataBase()

    @Provides
    @Singleton
    fun provideAIAuditLogDao(database: SagaDatabase): AIAuditLogDao = database.aiAuditLogDao()

    @Provides
    fun provideApiUsageDao(
        database: SagaDatabase,
    ): com.ilustris.sagai.core.database.source.ApiUsageDao = database.apiUsageDao()

    @Provides
    @Singleton
    fun provideBookDao(database: SagaDatabase): com.ilustris.sagai.features.act.data.source.BookDao = database.bookDao()

    @Provides
    @Singleton
    fun provideBookAudioDao(database: SagaDatabase): com.ilustris.sagai.features.audiobook.data.source.BookAudioDao =
        database.bookAudioDao()

    @Provides
    @Singleton
    fun provideCharacterArcDao(database: SagaDatabase): com.ilustris.sagai.features.characters.data.source.CharacterArcDao =
        database.characterArcDao()

    @Provides
    @Singleton
    fun provideSagaDao(database: SagaDatabase): SagaDao = database.sagaDao()

    @Provides
    @Singleton
    fun provideMessageDao(database: SagaDatabase): MessageDao = database.messageDao()

    @Provides
    @Singleton
    fun provideEpilogueMessageDao(database: SagaDatabase): EpilogueMessageDao = database.epilogueMessageDao()

    @Provides
    @Singleton
    fun provideCharacterKnowledgeDao(database: SagaDatabase): CharacterKnowledgeDao = database.characterKnowledgeDao()

    @Provides
    @Singleton
    fun provideProgressionDao(database: SagaDatabase): ProgressionDao = database.progressionDao()

    @Provides
    @Singleton
    fun provideChapterDao(database: SagaDatabase): ChapterDao = database.chapterDao()

    @Provides
    @Singleton
    fun provideCharacterDao(database: SagaDatabase): CharacterDao = database.characterDao()

    @Provides
    @Singleton
    fun provideWikiDao(database: SagaDatabase): WikiDao = database.wikiDao()

    @Provides
    @Singleton
    fun provideTimelineDao(database: SagaDatabase): TimelineDao = database.timelineDao()

    @Provides
    @Singleton
    fun provideActDao(database: SagaDatabase): ActDao = database.actDao()

    @Provides
    @Singleton
    fun provideCharacterEventDao(database: SagaDatabase): CharacterEventDao = database.characterEventDao()

    @Provides
    @Singleton
    fun provideCharacterRelationDao(database: SagaDatabase): CharacterRelationDao = database.characterRelationDao()

    @Provides
    @Singleton
    fun provideRelationshipUpdateEventDao(database: SagaDatabase): RelationshipUpdateEventDao = database.relationshipUpdateEventDao()

    @Provides
    @Singleton
    fun provideReactionDao(database: SagaDatabase): ReactionDao = database.reactionDao()

    @Provides
    @Singleton
    fun provideEmbeddingDao(database: SagaDatabase): com.ilustris.sagai.core.ai.rag.EmbeddingDao = database.embeddingDao()

    @Provides
    @Singleton
    fun provideDatabaseBackupService(
        @ApplicationContext context: Context,
        preferences: DataStorePreferences,
        database: SagaDatabase,
    ): DatabaseBackupService = DatabaseBackupService(context, preferences, database)

    @Provides
    @Singleton
    fun provideSagasArchiveService(
        @ApplicationContext context: Context,
        database: SagaDatabase,
        preferences: DataStorePreferences,
    ): com.ilustris.sagai.core.database.backup.SagasArchiveService =
        com.ilustris.sagai.core.database.backup.SagasArchiveService(context, database, preferences)

    @Provides
    @Singleton
    fun providesAgeVerificationService(
        @ApplicationContext context: Context,
    ): AgeVerificationService = AgeVerificationService(context)

    @Provides
    @Singleton
    fun providesLocalAiExecutor(executor: MlKitLocalAiExecutor): LocalAiExecutor = executor

    @Provides
    @Singleton
    fun providesLocalAiConfigLoader(remoteConfigService: RemoteConfigService): LocalAiConfigLoader =
        LocalAiConfigLoader(remoteConfigService)

    @Provides
    @Singleton
    fun providesSummarizationClient(
        remoteConfigService: RemoteConfigService,
        promptService: PromptService,
        aiAuditLogDao: AIAuditLogDao,
        sideEffectService: SideEffectService,
        geminiApiClient: GeminiApiClient,
        ageVerificationService: AgeVerificationService,
        localAiExecutor: LocalAiExecutor,
        localAiConfigLoader: LocalAiConfigLoader,
        userApiKeyStore: UserApiKeyStore,
        quotaStatusService: QuotaStatusService,
        modelCatalog: com.ilustris.sagai.core.ai.ModelCatalog,
        apiUsageTracker: com.ilustris.sagai.core.ai.key.ApiUsageTracker,
        modelFallbackNotifier: com.ilustris.sagai.core.ai.ModelFallbackNotifier,
    ): GemmaClient =
        GemmaClient(
            remoteConfig = remoteConfigService,
            sideEffectService = sideEffectService,
            geminiApiClient = geminiApiClient,
            promptService = promptService,
            aiAuditLogDao = aiAuditLogDao,
            ageVerificationService = ageVerificationService,
            userApiKeyStore = userApiKeyStore,
            quotaStatusService = quotaStatusService,
            modelCatalog = modelCatalog,
            apiUsageTracker = apiUsageTracker,
            modelFallbackNotifier = modelFallbackNotifier,
            localAiExecutor = localAiExecutor,
            localAiConfigLoader = localAiConfigLoader,
        )

    @Provides
    @Singleton
    fun bindsFileHelper(
        @ApplicationContext context: Context,
    ) = FileHelper(context)

    @Provides
    @Singleton
    fun bindsFileCacheService(
        @ApplicationContext context: Context,
        @DownloadOkHttpClient downloadClient: okhttp3.OkHttpClient,
    ) = FileCacheService(context, downloadClient)

    @Provides
    fun bindsWikiMapper(stringResourceHelper: StringResourceHelper) =
        WikiMapper(
            stringResourceHelper = stringResourceHelper,
        )

    @Provides
    fun providesBookPageMapper(
        fileHelper: FileHelper,
        stringResourceHelper: StringResourceHelper,
    ) = BookPageMapper(fileHelper, stringResourceHelper)

    @Provides
    fun providesTimelineMapper(
        genreVisualConfigService: GenreVisualConfigService,
        remoteConfigService: RemoteConfigService,
    ) = TimelineMapper(
        genreVisualConfigService,
        remoteConfigService,
    )

    @Provides
    fun bindsSagaDetailUIMapper(
        stringResourceHelper: StringResourceHelper,
        remoteConfigService: RemoteConfigService,
        imageSegmentationHelper: ImageSegmentationHelper,
        sagaDetailUseCase: SagaDetailUseCase,
        timelineMapper: TimelineMapper,
        wikiMapper: WikiMapper,
        emotionalUseCase: EmotionalUseCase,
    ) = SagaDetailUIMapper(
        stringResourceHelper,
        remoteConfigService,
        imageSegmentationHelper,
        sagaDetailUseCase,
        timelineMapper,
        wikiMapper,
        emotionalUseCase,
    )

    @Provides
    @Singleton
    fun provideFirebaseRemoteConfig(): FirebaseRemoteConfig {
        val remoteConfig = Firebase.remoteConfig
        val configSettings =
            remoteConfigSettings {
                minimumFetchIntervalInSeconds = 60
            }
        remoteConfig.setConfigSettingsAsync(configSettings)
        return remoteConfig
    }

    @Provides
    @Singleton
    fun providesRemoteConfigService(): RemoteConfigService = RemoteConfigService()

    @Provides
    @Singleton
    fun providesGenreConfigService(
        remoteConfigService: RemoteConfigService,
        promptService: PromptService,
    ): GenreConfigService = GenreConfigService(remoteConfigService, promptService)

    @Provides
    @Singleton
    fun providesGenreVisualConfigService(remoteConfigService: RemoteConfigService): GenreVisualConfigService =
        GenreVisualConfigService(remoteConfigService)

    @Provides
    @Singleton
    fun provideAnalyticsService(
        @ApplicationContext context: Context,
    ): AnalyticsService = AnalyticsService(context)

    @Provides
    @Singleton
    fun providePromptService(remoteConfigService: RemoteConfigService): PromptService = PromptServiceImpl(remoteConfigService)

    @Provides
    @Singleton
    fun provideDebugImageFallbackService(
        validationService: com.ilustris.sagai.core.ai.services.ManualImageValidationService,
    ): DebugImageFallbackService = DebugImageFallbackService(validationService)

    @Provides
    @Singleton
    fun provideImageGenerator(
        debugImageFallbackService: DebugImageFallbackService,
        geminiApiClient: GeminiApiClient,
        userApiKeyStore: UserApiKeyStore,
        sideEffectService: SideEffectService,
        mediaModelResolver: com.ilustris.sagai.core.ai.MediaModelResolver,
        apiUsageTracker: com.ilustris.sagai.core.ai.key.ApiUsageTracker,
    ): ImageGenerator =
        ImageGeneratorImpl(
            debugImageFallbackService,
            geminiApiClient,
            userApiKeyStore,
            sideEffectService,
            mediaModelResolver,
            apiUsageTracker,
        )

    @Provides
    @Singleton
    fun provideImagenClient(
        remoteConfigService: RemoteConfigService,
        genreConfigService: GenreConfigService,
        billingService: BillingService,
        analyticsService: AnalyticsService,
        imageConfigService: ImageConfigService,
        gemmaClient: GemmaClient,
        promptService: PromptService,
        reasoningSynthesizerService: com.ilustris.sagai.core.ai.services.ReasoningSynthesizerService,
        imageGenerator: ImageGenerator,
    ): ImagenClient =
        ImagenClientImpl(
            billingService,
            remoteConfigService,
            genreConfigService,
            imageConfigService,
            gemmaClient,
            analyticsService,
            promptService,
            reasoningSynthesizerService,
            imageGenerator,
        )

    @Provides
    @Singleton
    fun provideAudioGenClient(
        geminiApiClient: GeminiApiClient,
        userApiKeyStore: UserApiKeyStore,
        mediaModelResolver: com.ilustris.sagai.core.ai.MediaModelResolver,
        apiUsageTracker: com.ilustris.sagai.core.ai.key.ApiUsageTracker,
    ): AudioGenClient =
        AudioGenClientImpl(
            geminiApiClient,
            userApiKeyStore,
            mediaModelResolver,
            apiUsageTracker,
        )

    @Provides
    @Singleton
    fun provideMediaPlayerManager(
        @ApplicationContext context: Context,
    ): MediaPlayerManager = MediaPlayerManagerImpl(context)

    @Provides
    @Singleton
    fun provideSoundFxService(
        @ApplicationContext context: Context,
    ): SoundFxService = SoundFxService(context)

    @Provides
    @Singleton
    fun provideBillingService(
        @ApplicationContext context: Context,
        remoteConfigService: RemoteConfigService,
    ): BillingService = BillingService(context, remoteConfigService)

    @Provides
    @Singleton
    fun provideDataStorePreferences(
        @ApplicationContext context: Context,
    ): DataStorePreferences = DataStorePreferencesImpl(context)

    @Provides
    @Singleton
    fun provideFirebaseInstallationService(): FirebaseInstallationService = FirebaseInstallationService()

    @Provides
    fun providesNotificationManager(
        @ApplicationContext context: Context,
        fileHelper: FileHelper,
        lifecycleManager: AppLifecycleManager,
    ): ChatNotificationManager =
        ChatNotificationManagerImpl(
            context,
            fileHelper,
            lifecycleManager,
        )

    @Provides
    fun providesScheduleNotificationService(
        @ApplicationContext context: Context,
        workManagerScheduler: WorkManagerScheduler,
        preferences: DataStorePreferences,
    ): ScheduledNotificationService =
        ScheduledNotificationServiceImpl(
            context,
            context.getSystemService(Context.ALARM_SERVICE) as android.app.AlarmManager,
            workManagerScheduler,
            preferences,
        )

    @Provides
    @Singleton
    fun providesWorkManagerScheduler(
        @ApplicationContext context: Context,
    ): WorkManagerScheduler = WorkManagerSchedulerImpl(context)

    @Provides
    @Singleton
    fun providesOnboardingStateMapper(
        stringResourceHelper: StringResourceHelper,
        genreConfigService: GenreVisualConfigService,
        remoteConfigService: RemoteConfigService,
    ): OnboardingStateMapper =
        OnboardingStateMapper(
            stringResourceHelper,
            genreConfigService,
            remoteConfigService,
        )

    @Provides
    @Singleton
    fun provideMascotExpressionService(remoteConfigService: RemoteConfigService): MascotExpressionService =
        MascotExpressionService(remoteConfigService)

    @Provides
    @Singleton
    fun provideEmotionalToneVisualService(remoteConfigService: RemoteConfigService): EmotionalToneVisualService =
        EmotionalToneVisualService(remoteConfigService)
}

@InstallIn(SingletonComponent::class)
@Module
abstract class UseCaseModule {
    @Binds
    abstract fun providesReviewUseCase(reviewUseCaseImpl: SagaReviewUseCaseImpl): SagaReviewUseCase

    @Binds
    abstract fun providesSaveShare(sharePlayUseCaseImpl: SharePlayUseCaseImpl): SharePlayUseCase

    @Binds
    abstract fun providesEmotionalUseCase(emotionalUseCaseImpl: EmotionalUseCaseImpl): EmotionalUseCase

    @Binds
    abstract fun providesSagaHistoryUseCase(sagaHistoryUseCaseImpl: SagaHistoryUseCaseImpl): SagaHistoryUseCase

    @Binds
    abstract fun providesHomeUseCase(homeUseCaseImpl: HomeUseCaseImpl): HomeUseCase

    @Binds
    abstract fun providesMessageUseCase(messageUseCaseImpl: MessageUseCaseImpl): MessageUseCase

    @Binds
    abstract fun providesEpilogueChatUseCase(epilogueChatUseCaseImpl: EpilogueChatUseCaseImpl): EpilogueChatUseCase

    @Binds
    abstract fun providesChapterUseCase(chapterUseCaseImpl: ChapterUseCaseImpl): ChapterUseCase

    @Binds
    abstract fun providesCharacterUseCase(characterUseCaseImpl: CharacterUseCaseImpl): CharacterUseCase

    @Binds
    abstract fun providesCharacterRelationUseCase(characterRelationUseCaseImpl: CharacterRelationUseCaseImpl): CharacterRelationUseCase

    @Binds
    abstract fun providesSagaDetailUseCase(sagaDetailUseCaseImpl: SagaDetailUseCaseImpl): SagaDetailUseCase

    @Binds
    abstract fun providesWikiUseCase(wikiUseCaseImpl: WikiUseCaseImpl): WikiUseCase

    @Binds
    abstract fun providesWorldLocationUseCase(worldLocationUseCaseImpl: WorldLocationUseCaseImpl): WorldLocationUseCase

    @Binds
    @Singleton
    abstract fun providesSagaContentManager(sagaContentManagerImpl: SagaContentManagerImpl): SagaContentManager

    @Binds
    abstract fun providesNarrativeActionExecutor(narrativeActionExecutorImpl: NarrativeActionExecutorImpl): NarrativeActionExecutor

    @Binds
    abstract fun proviesTimelineUseCase(timelineUseCaseImpl: TimelineUseCaseImpl): TimelineUseCase

    @Binds
    abstract fun providesCharacterProgressionUseCase(impl: CharacterProgressionUseCaseImpl): CharacterProgressionUseCase

    @Binds
    abstract fun providesActUseCase(actUseCaseImpl: ActUseCaseImpl): ActUseCase

    @Binds
    abstract fun providesBookUseCase(bookUseCaseImpl: BookUseCaseImpl): BookUseCase

    @Binds
    abstract fun providesBookAudioUseCase(
        bookAudioUseCaseImpl: com.ilustris.sagai.features.audiobook.data.usecase.BookAudioUseCaseImpl,
    ): com.ilustris.sagai.features.audiobook.data.usecase.BookAudioUseCase

    @Binds
    abstract fun providesGetInputSuggestionsUseCase(
        getInputSuggestionsUseCaseImpl: GetInputSuggestionsUseCaseImpl,
    ): GetInputSuggestionsUseCase

    @Binds
    abstract fun provideSettingsUseCase(getSettingsUseCaseImpl: SettingsUseCaseImpl): SettingsUseCase

    @Binds
    abstract fun providesPlaythroughUseCase(playthroughUseCaseImpl: PlaythroughUseCaseImpl): PlaythroughUseCase

    @Binds
    abstract fun providesSagaBackupService(sagaBackupServiceImpl: SagaBackupServiceImpl): SagaBackupService

    @Binds
    abstract fun providesOnboardingUseCase(onboardingUseCaseImpl: OnboardingUseCaseImpl): OnboardingUseCase

    @Binds
    abstract fun providesPaletteUseCase(paletteUseCaseImpl: PaletteUseCaseImpl): PaletteUseCase

    @Binds
    abstract fun providesAIAuditLogUseCase(
        aiAuditLogUseCaseImpl: AIAuditLogUseCaseImpl,
    ): com.ilustris.sagai.features.settings.domain.audit.usecase.AIAuditLogUseCase

    @Binds
    abstract fun providesUserIdentityUseCase(userIdentityUseCaseImpl: UserIdentityUseCaseImpl): UserIdentityUseCase

    @Binds
    abstract fun providesUserApiKeyStore(userApiKeyStoreImpl: UserApiKeyStoreImpl): UserApiKeyStore

    @Binds
    abstract fun providesPlayerProfileUseCase(playerProfileUseCaseImpl: PlayerProfileUseCaseImpl): PlayerProfileUseCase
}

@InstallIn(SingletonComponent::class)
@Module
abstract class RepositoryModule {
    @Binds
    abstract fun bindsFaqRepository(faqRepositoryImpl: FaqRepositoryImpl): FaqRepository

    @Binds
    abstract fun bindsSagaRepository(sagaRepositoryImpl: SagaRepositoryImpl): SagaRepository

    @Binds
    abstract fun bindsCharacterRelationRepository(
        characterRelationRepositoryImpl: CharacterRelationRepositoryImpl,
    ): CharacterRelationRepository

    @Binds
    abstract fun bindsMessageRepository(messageRepositoryImpl: MessageRepositoryImpl): MessageRepository

    @Binds
    abstract fun bindsChapterRepository(chapterRepositoryImpl: ChapterRepositoryImpl): ChapterRepository

    @Binds
    abstract fun bindsCharacterRepository(characterRepositoryImpl: CharacterRepositoryImpl): CharacterRepository

    @Binds
    abstract fun bindsWikiRepository(wikiRepositoryImpl: WikiRepositoryImpl): WikiRepository

    @Binds
    abstract fun bindsWorldLocationRepository(worldLocationRepositoryImpl: WorldLocationRepositoryImpl): WorldLocationRepository

    @Binds
    abstract fun bindsTimelineRepository(timelineRepositoryImpl: TimelineRepositoryImpl): TimelineRepository

    @Binds
    abstract fun bindsCharacterEventRepository(characterEventRepositoryImpl: CharacterEventRepositoryImpl): CharacterEventRepository

    @Binds
    abstract fun bindsActRepository(actRepositoryImpl: ActRepositoryImpl): ActRepository

    @Binds
    abstract fun bindsReactionRepository(reactionRepositoryImpl: ReactionRepositoryImpl): ReactionRepository

    @Binds
    abstract fun bindsAIAuditLogRepository(
        aiAuditLogRepositoryImpl: com.ilustris.sagai.features.settings.domain.audit.repository.AIAuditLogRepositoryImpl,
    ): com.ilustris.sagai.features.settings.domain.audit.repository.AIAuditLogRepository

    @Binds
    abstract fun bindsPlayerProfileRepository(playerProfileRepositoryImpl: PlayerProfileRepositoryImpl): PlayerProfileRepository
}
