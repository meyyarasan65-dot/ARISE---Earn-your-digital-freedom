package com.arise.app.di

import android.content.Context
import androidx.room.Room
import com.arise.app.data.db.AriseDatabase
import com.arise.app.data.db.dao.BackupDao
import com.arise.app.data.db.dao.CreditLedgerDao
import com.arise.app.data.db.dao.EnforcementDao
import com.arise.app.data.db.dao.ExerciseDao
import com.arise.app.data.db.dao.PersonalRecordDao
import com.arise.app.data.db.dao.Phase7Dao
import com.arise.app.data.db.dao.ProductivityDao
import com.arise.app.data.db.dao.ProgressDao
import com.arise.app.data.db.dao.RoutineDao
import com.arise.app.data.db.dao.WalletSettingsDao
import com.arise.app.data.db.dao.WorkoutDao
import dagger.Module
import dagger.Provides
import dagger.hilt.InstallIn
import dagger.hilt.android.qualifiers.ApplicationContext
import dagger.hilt.components.SingletonComponent
import javax.inject.Singleton

@Module
@InstallIn(SingletonComponent::class)
object DatabaseModule {

    @Provides
    @Singleton
    fun provideAriseDatabase(
        @ApplicationContext context: Context
    ): AriseDatabase {
        return Room.databaseBuilder(
            context,
            AriseDatabase::class.java,
            AriseDatabase.DATABASE_NAME
        )
            .addMigrations(
                AriseDatabase.MIGRATION_1_2,
                AriseDatabase.MIGRATION_2_3,
                AriseDatabase.MIGRATION_3_4,
                AriseDatabase.MIGRATION_4_5,
                AriseDatabase.MIGRATION_5_6
            )
            .build()
    }

    @Provides
    fun provideExerciseDao(database: AriseDatabase): ExerciseDao = database.exerciseDao()

    @Provides
    fun provideRoutineDao(database: AriseDatabase): RoutineDao = database.routineDao()

    @Provides
    fun provideWorkoutDao(database: AriseDatabase): WorkoutDao = database.workoutDao()

    @Provides
    fun providePersonalRecordDao(database: AriseDatabase): PersonalRecordDao = database.personalRecordDao()

    @Provides
    fun provideCreditLedgerDao(database: AriseDatabase): CreditLedgerDao = database.creditLedgerDao()

    @Provides
    fun provideWalletSettingsDao(database: AriseDatabase): WalletSettingsDao = database.walletSettingsDao()

    @Provides
    fun provideEnforcementDao(database: AriseDatabase): EnforcementDao = database.enforcementDao()

    @Provides
    fun provideProductivityDao(database: AriseDatabase): ProductivityDao = database.productivityDao()

    @Provides
    fun provideProgressDao(database: AriseDatabase): ProgressDao = database.progressDao()

    @Provides
    fun provideBackupDao(database: AriseDatabase): BackupDao = database.backupDao()

    @Provides
    fun providePhase7Dao(database: AriseDatabase): Phase7Dao = database.phase7Dao()
}
