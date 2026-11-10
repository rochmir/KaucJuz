package pl.kaucjuz.app.data.repository

import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.onStart
import kotlinx.serialization.json.Json
import pl.kaucjuz.app.data.local.dao.NetworkDao
import pl.kaucjuz.app.data.local.entity.NetworkEntity
import pl.kaucjuz.app.data.mapper.toDomain
import pl.kaucjuz.app.data.mapper.toEntity
import pl.kaucjuz.app.data.remote.ApiResult
import pl.kaucjuz.app.data.remote.KaucApi
import pl.kaucjuz.app.data.remote.safeApiCall
import pl.kaucjuz.app.domain.model.Network
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class NetworkRepository @Inject constructor(
    private val networkDao: NetworkDao,
    private val kaucApi: KaucApi,
    private val json: Json
) {
    companion object {
        val INITIAL_NETWORKS = listOf(
            NetworkEntity("biedronka", "Biedronka", "B", "#E30613", onlyIssuingStore = false, active = true, order = 1),
            NetworkEntity("lidl", "Lidl", "L", "#0050AA", onlyIssuingStore = false, active = true, order = 2),
            NetworkEntity("kaufland", "Kaufland", "K", "#E10915", onlyIssuingStore = false, active = true, order = 3),
            NetworkEntity("zabka", "Żabka", "Ż", "#00843D", onlyIssuingStore = false, active = true, order = 4),
            NetworkEntity("auchan", "Auchan", "A", "#E0001A", onlyIssuingStore = false, active = true, order = 5),
            NetworkEntity("carrefour", "Carrefour", "C", "#004E9F", onlyIssuingStore = false, active = true, order = 6),
            NetworkEntity("dino", "Dino", "D", "#D6001C", onlyIssuingStore = false, active = true, order = 7),
            NetworkEntity("netto", "Netto", "N", "#B38F00", onlyIssuingStore = false, active = true, order = 8),
            NetworkEntity("aldi", "Aldi", "A", "#00005F", onlyIssuingStore = false, active = true, order = 9),
            NetworkEntity("stokrotka", "Stokrotka", "S", "#D4007A", onlyIssuingStore = false, active = true, order = 10),
            NetworkEntity("inna", "Inna", "I", "#587066", onlyIssuingStore = true, active = true, order = 11)
        )
    }

    suspend fun ensureInitialNetworks() {
        if (networkDao.count() == 0) {
            networkDao.upsertAll(INITIAL_NETWORKS)
        }
    }

    fun observe(): Flow<List<Network>> = networkDao.observeAll()
        .onStart { ensureInitialNetworks() }
        .map { list ->
            if (list.isEmpty()) {
                INITIAL_NETWORKS.map { it.toDomain() }
            } else {
                list.map { it.toDomain() }
            }
        }

    fun observeActive(): Flow<List<Network>> = networkDao.observeActive()
        .onStart { ensureInitialNetworks() }
        .map { list ->
            if (list.isEmpty()) {
                INITIAL_NETWORKS.filter { it.active }.map { it.toDomain() }
            } else {
                list.map { it.toDomain() }
            }
        }

    suspend fun refresh(): ApiResult<List<Network>> {
        return safeApiCall(json) {
            val response = kaucApi.networks()
            val entities = response.sieci.mapIndexed { index, dto ->
                dto.toEntity(orderIndex = dto.kolejnosc ?: (index + 1))
            }
            if (entities.isNotEmpty()) {
                networkDao.replaceAll(entities)
            }
            entities.map { it.toDomain() }
        }
    }
}
