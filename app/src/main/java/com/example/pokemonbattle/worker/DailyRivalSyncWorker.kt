package com.example.pokemonbattle.worker

import android.content.Context
import androidx.hilt.work.HiltWorker
import androidx.work.CoroutineWorker
import androidx.work.OneTimeWorkRequestBuilder
import androidx.work.WorkManager
import androidx.work.WorkerParameters
import com.example.pokemonbattle.data.repository.PokemonRepository
import com.example.pokemonbattle.data.repository.SettingsRepository
import com.example.pokemonbattle.data.repository.TrainerRepository
import dagger.assisted.Assisted
import dagger.assisted.AssistedInject

@HiltWorker
class DailyRivalSyncWorker @AssistedInject constructor(
    @Assisted appContext: Context,
    @Assisted workerParams: WorkerParameters,
    private val pokemonRepository: PokemonRepository,
    private val trainerRepository: TrainerRepository,
    private val settingsRepository: SettingsRepository,
    private val notificationHelper: NotificationHelper
) : CoroutineWorker(appContext, workerParams) {

    override suspend fun doWork(): Result {
        trainerRepository.ensureDefaultTrainers()
        val syncResult = pokemonRepository.refreshPokedex(limit = 30)
        return if (syncResult.isSuccess) {
            settingsRepository.updateLastSync(System.currentTimeMillis())
            notificationHelper.showRivalNotification(
                title = "Daily Rival Challenge Ready!",
                message = "Pokédex synced. Pick your 3-Pokémon team and challenge a Trainer!"
            )
            Result.success()
        } else {
            Result.retry()
        }
    }

    companion object {
        fun enqueueOneTime(context: Context) {
            val request = OneTimeWorkRequestBuilder<DailyRivalSyncWorker>().build()
            WorkManager.getInstance(context).enqueue(request)
        }
    }
}
