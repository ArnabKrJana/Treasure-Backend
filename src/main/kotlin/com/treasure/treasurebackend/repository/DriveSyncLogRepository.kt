package com.treasure.treasurebackend.repository


import com.treasure.treasurebackend.entity.DriveSyncLog
import com.treasure.treasurebackend.entity.enums.SyncStatus
import org.springframework.data.jpa.repository.EntityGraph
import org.springframework.data.jpa.repository.JpaRepository

interface DriveSyncLogRepository : JpaRepository<DriveSyncLog, Long> {

    // For the worker: Fetch the oldest X pending tasks
    fun findTop15ByStatusOrderByCreatedAtAsc(status: SyncStatus): List<DriveSyncLog>

    // For the Android app: Check the status of a specific user's requests
    fun findByUserIdAndGameIdIn(userId: Long, gameIds: List<String>): List<DriveSyncLog>

    //  Fetches the Log AND the User in a single SQL query
    @EntityGraph(attributePaths = ["user"])
    fun findWithUserById(id: Long): DriveSyncLog?
}