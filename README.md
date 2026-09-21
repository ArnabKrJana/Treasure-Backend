<p align="center">
  <img src="assets/banner.png" alt="Treasure Backend Banner" width="100%">
</p>

<h1 align="center">Treasure Backend</h1>

<p align="center">
  <strong>Backend-for-Frontend powering the Treasure Android ecosystem.</strong>
</p>

<p align="center">
  <img src="https://img.shields.io/badge/Kotlin-2.3-7F52FF?logo=kotlin&logoColor=white">
  <img src="https://img.shields.io/badge/Spring_Boot-4.1.0-6DB33F?logo=springboot&logoColor=white">
  <img src="https://img.shields.io/badge/PostgreSQL-16-4169E1?logo=postgresql&logoColor=white">
  <img src="https://img.shields.io/badge/License-MIT-yellow.svg">
  <a href="https://github.com/ArnabKrJana/Treasure-gamedeals/tags">
  <img src="https://img.shields.io/badge/GitHub-Download_APK-181717?style=for-the-badge&logo=github&logoColor=white">
</a>
</p>

---

# Overview

Treasure Backend is a **Backend-for-Frontend (BFF)** built specifically for the Treasure Android application.

Instead of allowing the mobile application to communicate directly with multiple third-party services, the backend acts as an **API aggregation layer**, combining data from **IsThereAnyDeal**, **IGDB**, and the **Steam Storefront API** into a single optimized response.

It also manages authentication, caching, persistence, and asynchronous asset processing, while providing the APIs required for the Android client's offline-first architecture.

---

# Companion Project

This repository powers the Treasure Android application.

| Repository | Description |
|------------|-------------|
| **Treasure Android** | Jetpack Compose client consuming this backend |
| **Treasure Backend** | Spring Boot Backend-for-Frontend *(Current Repository)* |

### Android Repository

https://github.com/ArnabKrJana/Treasure-gamedeals

### Download Latest APK

[https://github.com/ArnabKrJana/Treasure-gamedeals/releases/tag/](https://github.com/ArnabKrJana/Treasure-gamedeals/tags)

---

# Core Features

- Aggregates ITAD, Steam and IGDB into one unified REST API.
- JWT Authentication with Refresh Token support.
- Google OAuth2 authentication.
- Google Drive asset synchronization for game wallpapers.
- APIs designed for the Android client's offline-first Paging 3 architecture.
- Redis caching to reduce repeated external API usage.
- RabbitMQ powered asynchronous wallpaper download and Google Drive upload pipeline.
- Scheduled backend price refresh from external game APIs, with Android WorkManager requesting updated prices.
- Distributed Rate Limiting using Bucket4j + Redis.
- Automatic retry strategy using Spring Retry.
- Interactive Swagger/OpenAPI documentation.
- Fully containerized using Docker Compose.

### Key Backend Workflows

**Wishlist synchronization**
- Wishlist changes are synchronized through direct HTTPS requests between the Android client and backend.
- RabbitMQ is not used for wishlist synchronization.

**Game price synchronization**
- Android `WorkManager` periodically requests the backend for the latest prices of wishlisted games.
- Backend scheduled jobs run at different intervals/tiers and pull fresh game data from external APIs.
- Updated prices are then returned to the Android client through the normal HTTP API flow.

**Wallpaper / Google Drive pipeline**
- Wallpaper processing is handled asynchronously through RabbitMQ.
- The backend publishes wallpaper-processing jobs to RabbitMQ.
- A worker consumes the jobs, downloads the required game wallpaper/assets, and uploads them to Google Drive.
- Retry and Dead-Letter Exchange handling are used for failed asynchronous processing.

---

# Technology Stack

## Backend

<p align="left">

<img src="assets/icons/kotlin.png" height="38">
&nbsp;
<img src="assets/icons/spring.png" height="38">
&nbsp;
<img src="assets/icons/postgres.png" height="38">
&nbsp;
<img src="assets/icons/flyway.webp" height="38">

</p>

- Kotlin
- Spring Boot 4
- Spring Security
- Spring Data JPA
- Hibernate
- Flyway

---

## Infrastructure

<p align="left">

<img src="assets/icons/redis.png" height="38">
&nbsp;
<img src="assets/icons/rabbitmq.svg" height="38">
&nbsp;
<img src="assets/icons/docker.svg" height="38">
&nbsp;
<img src="assets/icons/aws.svg" height="38">

</p>

- Redis
- RabbitMQ
- Docker
- Docker Compose
- AWS Elastic Beanstalk

---

## Security

<p align="left">

<img src="assets/icons/jwt.svg" height="38">
&nbsp;
<img src="assets/icons/google.svg" height="38">
&nbsp;
<img src="assets/icons/bucket4j.png" height="38">

</p>

- JWT Authentication
- Google OAuth2
- Bucket4j Rate Limiting

---

## External Services

<p align="left">

<img src="assets/icons/Swagger.svg" height="38">

</p>

- IsThereAnyDeal API
- Steam Storefront API
- IGDB API
- Google Drive API
- OpenAPI / Swagger

---

# Preview

<p align="center">

<img src="assets/screenshots/screenshot_1.png" width="30%">
<img src="assets/screenshots/screenshot_2.png" width="30%">
<img src="assets/screenshots/screenshot_3.png" width="30%">

</p>

---

```mermaid
flowchart TB

    Android["Treasure Android"]
    Backend["Spring Boot Backend"]
    DB[(PostgreSQL)]
    Cache[(Redis)]
    MQ["RabbitMQ"]
    Worker["Asset Worker"]
    ITAD["ITAD"]
    Steam["Steam"]
    IGDB["IGDB"]
    Drive["Google Drive"]

    Android -->|HTTPS + JWT| Backend

    Backend --> DB
    Backend --> Cache

    Backend -->|Wallpaper job| MQ
    MQ -->|Async asset processing| Worker
    Worker -->|Download wallpaper| Steam
    Worker -->|Upload asset| Drive

    Backend -->|Scheduled price refresh| ITAD
    Backend -->|Scheduled price refresh| Steam
    Backend -->|Scheduled metadata/price refresh| IGDB

    Android -->|WorkManager price request| Backend
```
# Project Structure

```text
src/main/kotlin/com/treasure/treasurebackend
│
├── client/          External API integrations (Steam, ITAD, IGDB, Google Drive)
├── config/          Spring Boot configurations
├── controller/      REST Controllers
├── dto/             Request & Response DTOs
├── entity/          JPA Entities
├── exception/       Global Exception Handling
├── interceptor/     Request Interceptors
├── job/             Scheduled Jobs & Background Tasks
├── listener/        RabbitMQ Consumers
├── repository/      Spring Data JPA Repositories
├── security/        JWT, OAuth2 & Security Filters
├── service/         Business Logic
└── util/            Helpers, Constants & Utilities
```

# License

MIT License.

---

<p align="center">

Built by Arnab Kumar Jana

</p>