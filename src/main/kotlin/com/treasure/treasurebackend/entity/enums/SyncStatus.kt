package com.treasure.treasurebackend.entity.enums

/**
 * Enumeration representing the execution state of an asynchronous Google Drive asset synchronization task.
 */
enum class SyncStatus {
    /**
     * The synchronization request has been queued or is actively being processed by background workers.
     */
    PENDING,

    /**
     * The asset was successfully exported and verified in the user's Google Drive storage.
     */
    SUCCESS,

    /**
     * The synchronization operation failed due to authorization, network, or upstream storage issues.
     */
    FAILED
}
