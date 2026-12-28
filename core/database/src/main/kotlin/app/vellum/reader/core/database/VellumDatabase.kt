package app.vellum.reader.core.database

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase
import androidx.room.TypeConverters
import dagger.Module
import dagger.Provides
import dagger.hilt.InstallIn
import dagger.hilt.android.qualifiers.ApplicationContext
import dagger.hilt.components.SingletonComponent
import javax.inject.Singleton

@Database(
    entities = [
        BookEntity::class,
        CollectionEntity::class,
        BookCollectionCrossRef::class,
        BookmarkEntity::class,
        HighlightEntity::class,
        NoteEntity::class,
        VocabularyEntity::class,
        ReadingSessionEntity::class,
        CustomFontEntity::class,
    ],
    version = 1,
    exportSchema = true,
)
@TypeConverters(VellumTypeConverters::class)
abstract class VellumDatabase : RoomDatabase() {
    abstract fun bookDao(): BookDao
    abstract fun collectionDao(): CollectionDao
    abstract fun annotationDao(): AnnotationDao
    abstract fun statisticsDao(): StatisticsDao
    abstract fun customFontDao(): CustomFontDao
}

@Module
@InstallIn(SingletonComponent::class)
object DatabaseModule {
    @Provides
    @Singleton
    fun provideVellumDatabase(@ApplicationContext context: Context): VellumDatabase =
        Room.databaseBuilder(
            context,
            VellumDatabase::class.java,
            "vellum_library.db",
        ).build()

    @Provides
    fun provideBookDao(db: VellumDatabase): BookDao = db.bookDao()

    @Provides
    fun provideCollectionDao(db: VellumDatabase): CollectionDao = db.collectionDao()

    @Provides
    fun provideAnnotationDao(db: VellumDatabase): AnnotationDao = db.annotationDao()

    @Provides
    fun provideStatisticsDao(db: VellumDatabase): StatisticsDao = db.statisticsDao()

    @Provides
    fun provideCustomFontDao(db: VellumDatabase): CustomFontDao = db.customFontDao()
}
