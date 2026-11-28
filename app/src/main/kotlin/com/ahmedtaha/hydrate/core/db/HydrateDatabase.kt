package com.ahmedtaha.hydrate.core.db

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase
import com.ahmedtaha.hydrate.goal.DayRecordEntity
import com.ahmedtaha.hydrate.intake.IntakeEntity
import dagger.Module
import dagger.Provides
import dagger.hilt.InstallIn
import dagger.hilt.android.qualifiers.ApplicationContext
import dagger.hilt.components.SingletonComponent
import javax.inject.Singleton

// DAOs arrive with the Intake and History slices.
@Database(entities = [IntakeEntity::class, DayRecordEntity::class], version = 1)
abstract class HydrateDatabase : RoomDatabase()

@Module
@InstallIn(SingletonComponent::class)
object DatabaseModule {
  @Provides
  @Singleton
  fun database(@ApplicationContext context: Context): HydrateDatabase =
    Room.databaseBuilder(context, HydrateDatabase::class.java, "hydrate.db").build()
}
