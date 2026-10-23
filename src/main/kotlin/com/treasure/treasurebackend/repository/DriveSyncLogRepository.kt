package com.treasure.treasurebackend.repository

import com.treasure.treasurebackend.entity.DriveSyncLog
import com.treasure.treasurebackend.entity.enums.SyncStatus
import org.springframework.data.jpa.repository.EntityGraph
import org.springframework.data.jpa.repository.JpaRepository
import org.springframework.stereotype.Repository

/**
 * Spring Data JPA repository for managing [DriveSyncLog] persistence and batch queries.
 *
 * Provides specialized query methods for asynchronous worker task polling, client status
 * verification across multiple game titles, and optimized entity graph retrieval to prevent
 * lazy-initialization issues outside transaction boundaries.
 */
@Repository
interface DriveSyncLogRepository : JpaRepository<DriveSyncLog, Long> {

    /**
     * Retrieves the oldest pending synchronization tasks in batches of up to 15 records.
     *
     * Used by background worker processors to pull tasks in FIFO order according to creation time.
     *
     * @param status The target synchronization status to filter by (typically [SyncStatus.PENDING]).
     * @return List of up to 15 [DriveSyncLog] entities matching the requested status, sorted by creation time ascending.
     */
    fun findTop15ByStatusOrderByCreatedAtAsc(status: SyncStatus): List<DriveSyncLog>

    /**
     * Retrieves synchronization log records for a specific user across a collection of game IDs.
     *
     * Allows client applications to determine cloud synchronization statuses for multiple games
     * in a single batch query.
     *
     * @param userId The primary key identifier of the owning user.
     * @param gameIds Collection of game identifiers to query.
     * @return List of matching [DriveSyncLog] records.
     */
    fun findByUserIdAndGameIdIn(userId: Long, gameIds: List<String>): List<DriveSyncLog>

    /**
     * Retrieves a synchronization log record by its identifier, eagerly fetching the associated [DriveSyncLog.user].
     *
     * Uses an entity graph to fetch both the log and user entity in a single SQL query, avoiding
     * secondary selects or [org.hibernate.LazyInitializationException] during downstream worker processing.
     *
     * @param id The primary key identifier of the synchronization log.
     * @return The [DriveSyncLog] entity with populated user association, or `null` if not found.
     */
    @EntityGraph(attributePaths = ["user"])
    fun findWithUserById(id: Long): DriveSyncLog?
}
