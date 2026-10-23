# Package `com.treasure.treasurebackend.listener`

## Overview

The `listener` package provides asynchronous message consumer endpoints integrated with **RabbitMQ** for processing background Google Drive media synchronization tasks.

By listening to dedicated AMQP queues, listeners decouple user-facing REST API requests from long-running, external network I/O operations (downloading image assets and uploading them to Google Drive), ensuring low-latency HTTP responses.

---

## Files in Package

| File | Component | Queues Listened | Description |
| :--- | :--- | :--- | :--- |
| [`DriveSyncListener.kt`](file:///src/main/kotlin/com/treasure/treasurebackend/listener/DriveSyncListener.kt) | `@Component DriveSyncListener` | `MAIN_QUEUE`, `DLQ_QUEUE` | AMQP consumer routing sync tasks to coroutine workers and capturing dead-letter messages when retries are exhausted. |

---

## Detailed Business Logic & Queue Routing

### 1. Main Queue Consumer (`handleDriveSyncMessage`)
- **Queue**: `treasure.drive.sync.queue` (`MAIN_QUEUE`).
- **Payload**: `logId: Long` representing the database primary key of a `DriveSyncLog`.
- **Workflow**:
  1. Receives task messages routed through RabbitMQ from the REST controller or internal schedulers.
  2. Bridges Spring AMQP's synchronous container thread to Kotlin Coroutines via `runBlocking`.
  3. Delegates execution to `DriveSyncService.processSingleSyncTask(logId)`.
  4. Downloads the remote game image asset, obtains user Google Drive credentials, and streams the upload to the user's dedicated Google Drive folder.
  5. If an unrecoverable exception is thrown, RabbitMQ's retry interceptor attempts delivery up to 3 times with exponential backoff before sending the message to the Dead Letter Queue.

### 2. Dead Letter Queue Consumer (`handleDeadLetterMessage`)
- **Queue**: `treasure.drive.sync.dlq` (`DLQ_QUEUE`).
- **Payload**: `logId: Long`.
- **Workflow**:
  1. Catches messages that have exhausted all configured delivery retries.
  2. Acts as a safety net to prevent message drops or lingering unacknowledged messages.
  3. Invokes `DriveSyncService.markTaskAsFailed(logId)` within a coroutine bridge to record the terminal `FAILED` status and log the error in PostgreSQL, maintaining accurate state in client applications.
