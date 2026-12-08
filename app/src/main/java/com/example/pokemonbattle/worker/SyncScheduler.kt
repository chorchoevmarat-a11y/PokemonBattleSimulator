package com.example.pokemonbattle.worker

import android.content.Context
import androidx.work.ExistingWorkPolicy
import androidx.work.OneTimeWorkRequestBuilder
import androidx.work.WorkManager
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.emitAll
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.map
import javax.inject.Inject
import javax.inject.Singleton

/** Lets a ViewModel start the background sync without touching WorkManager from UI code. */
interface SyncScheduler {
    /** True while the rival sync work is queued or running. */
    val isSyncing: Flow<Boolean>
    fun syncNow()
}

@Singleton
class WorkManagerSyncScheduler @Inject constructor(
    @ApplicationContext private val context: Context
) : SyncScheduler {

    override val isSyncing: Flow<Boolean> = flow {
        emitAll(
            WorkManager.getInstance(context)
                .getWorkInfosForUniqueWorkFlow(UNIQUE_NAME)
                .map { infos -> infos.any { !it.state.isFinished } }
        )
    }

    override fun syncNow() {
        WorkManager.getInstance(context).enqueueUniqueWork(
            UNIQUE_NAME,
            ExistingWorkPolicy.KEEP,
            OneTimeWorkRequestBuilder<DailyRivalSyncWorker>().build()
        )
    }

    private companion object {
        const val UNIQUE_NAME = "daily_rival_sync"
    }
}
