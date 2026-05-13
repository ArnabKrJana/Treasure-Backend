package com.treasure.treasurebackend.entity


import com.treasure.treasurebackend.entity.enums.SyncStatus
import jakarta.persistence.*
import org.hibernate.annotations.CreationTimestamp
import java.time.LocalDateTime

@Entity
@Table(name = "drive_sync_logs")
class DriveSyncLog(
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    val id: Long = 0,

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "user_id", nullable = false)
    val user: User, // The owning side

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