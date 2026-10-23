package com.treasure.treasurebackend.entity

import com.treasure.treasurebackend.entity.enums.SyncStatus
import jakarta.persistence.*
import org.hibernate.annotations.CreationTimestamp
import java.time.LocalDateTime

/**
 * JPA entity representing an audit log entry for Google Drive synchronization tasks.
 *
 * Tracks asynchronous background jobs that export game cover images or media assets
 * to a user's linked Google Drive storage. Maintains lifecycle status, asset identifiers,
 * target URLs, failure reasons, and creation timestamps for auditing and retries.
 *
 * @property id Unique numeric identifier generated automatically by the database.
 * @property user Owning [User] who initiated or owns the Drive synchronization task.
 * @property gameId Identifier of the game title whose media is being synced.
 * @property imageUrl Source URL of the media asset or game thumbnail being uploaded.
 * @property status Current processing state of the sync task ([SyncStatus]).
 * @property errorMessage Detailed error description or diagnostic message if the sync failed; null otherwise.
 * @property createdAt Timestamp recording when the log record was initially created.
 */
@Entity
@Table(name = "drive_sync_logs")
class DriveSyncLog(
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    val id: Long = 0,

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "user_id", nullable = false)
    val user: User,

    @Column(name = "game_id", nullable = false)
    val gameId: String,

    @Column(name = "image_url", nullable = false)
    val imageUrl: String,

    @Enumerated(EnumType.STRING)
    @Column(nullable = false)
    var status: SyncStatus = SyncStatus.PENDING,

    @Column(name = "error_message")
    var errorMessage: String? = null,

    @CreationTimestamp
    @Column(name = "created_at", updatable = false)
    val createdAt: LocalDateTime? = null
)
