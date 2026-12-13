package com.example.pokemonbattle

import com.example.pokemonbattle.data.local.dao.TrainerDao
import com.example.pokemonbattle.data.local.entity.TrainerEntity
import com.example.pokemonbattle.data.repository.TrainerRepositoryImpl
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class TrainerRosterTest {

    @Test
    fun oldRosterIsReplacedAndItsBadgeCleared() = runTest {
        val dao = FakeTrainerDao()
        dao.upsertAll(listOf(TrainerEntity(1, "Brock", "Pewter Gym Leader", "rock", "74,95,74", true)))

        TrainerRepositoryImpl(dao).ensureDefaultTrainers()

        assertEquals("Giovanni", dao.getById(1)?.name)
        assertFalse(dao.getById(1)!!.isDefeated)
        assertEquals(5, dao.count())
    }

    @Test
    fun badgesSurviveWhenTheRosterIsUnchanged() = runTest {
        val dao = FakeTrainerDao()
        val repository = TrainerRepositoryImpl(dao)
        repository.ensureDefaultTrainers()
        repository.markDefeated(1)

        repository.ensureDefaultTrainers()

        assertTrue(dao.getById(1)!!.isDefeated)
    }
}

private class FakeTrainerDao : TrainerDao {
    private val rows = MutableStateFlow<Map<Int, TrainerEntity>>(emptyMap())

    override fun observeAll(): Flow<List<TrainerEntity>> = rows.map { it.values.toList() }
    override suspend fun getById(trainerId: Int): TrainerEntity? = rows.value[trainerId]
    override suspend fun count(): Int = rows.value.size
    override suspend fun upsertAll(trainers: List<TrainerEntity>) {
        rows.value = rows.value + trainers.associateBy { it.trainerId }
    }
    override suspend fun setDefeated(trainerId: Int, defeated: Boolean) {
        val row = rows.value[trainerId] ?: return
        rows.value = rows.value + (trainerId to row.copy(isDefeated = defeated))
    }
}
