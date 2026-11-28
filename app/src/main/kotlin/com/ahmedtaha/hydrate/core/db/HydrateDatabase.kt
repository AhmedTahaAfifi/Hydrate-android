package com.ahmedtaha.hydrate.core.db

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase
import com.ahmedtaha.hydrate.goal.DayRecordDao
import com.ahmedtaha.hydrate.goal.DayRecordEntity
import com.ahmedtaha.hydrate.intake.IntakeDao
import com.ahmedtaha.hydrate.intake.IntakeEntity
import dagger.Module
import dagger.Provides
import dagger.hilt.InstallIn
import dagger.hilt.android.qualifiers.ApplicationContext
import dagger.hilt.components.SingletonComponent
import javax.inject.Singleton

@Database(entities = [IntakeEntity::class, DayRecordEntity::class], version = 1)
abstract class HydrateDatabase : RoomDatabase() {
  abstract fun intakeDao(): IntakeDao

  abstract fun dayRecordDao(): DayRecordDao
}

@Module
@InstallIn(SingletonComponent::class)
object DatabaseModule {
  @Provides
  @Singleton
  fun database(@ApplicationContext context: Context): HydrateDatabase =
    Room.databaseBuilder(context, HydrateDatabase::class.java, "hydrate.db").build()

  @Provides fun intakeDao(db: HydrateDatabase): IntakeDao = db.intakeDao()

  @Provides fun dayRecordDao(db: HydrateDatabase): DayRecordDao = db.dayRecordDao()
}
