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
</p>

---

# ✨ Overview

Treasure Backend is a **Backend-for-Frontend (BFF)** built specifically for the Treasure Android application.

Instead of allowing the mobile application to communicate directly with multiple third-party services, the backend acts as an **API aggregation layer**, combining data from **IsThereAnyDeal**, **IGDB**, and the **Steam Storefront API** into a single optimized response.

It also manages authentication, caching, cloud synchronization, asynchronous workloads, and persistence, enabling the Android client to remain lightweight, secure, and offline-first.

---

# 📱 Companion Project

This repository powers the Treasure Android application.

| Repository | Description |
|------------|-------------|
| 📱 **Treasure Android** | Jetpack Compose client consuming this backend |
| 🌐 **Treasure Backend** | Spring Boot Backend-for-Frontend *(Current Repository)* |

### Android Repository

https://github.com/ArnabKrJana/Treasure-gamedeals

### Download Latest APK

https://github.com/ArnabKrJana/Treasure-gamedeals/releases/tag/v1.0.0-beta5

---

# 🚀 Core Features

- 🎮 Aggregates ITAD, Steam and IGDB into one unified REST API.
- 🔐 JWT Authentication with Refresh Token support.
- 🔑 Google OAuth2 authentication.
- ☁ Google Drive synchronization.
- 📦 Offline-first API designed for Android Paging 3.
- ⚡ Redis caching to reduce external API usage.
- 📨 RabbitMQ powered asynchronous processing.
- 🛡 Distributed Rate Limiting using Bucket4j + Redis.
- 🔄 Automatic retry strategy using Spring Retry.
- 📑 Interactive Swagger/OpenAPI documentation.
- 🐳 Fully containerized using Docker Compose.

---

# 🛠 Technology Stack

## Backend

<p align="left">

<img src="assets/icons/kotlin.png" height="38">
&nbsp;
<img src="assets/icons/spring.png" height="38">
&nbsp;
<img src="assets/icons/postgres.png" height="38">
&nbsp;
<img src="assets/icons/flyway.png" height="38">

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
<img src="assets/icons/rabbitmq.png" height="38">
&nbsp;
<img src="assets/icons/docker.png" height="38">
&nbsp;
<img src="assets/icons/aws.png" height="38">

</p>

- Redis
- RabbitMQ
- Docker
- Docker Compose
- AWS Elastic Beanstalk

---

## Security

<p align="left">

<img src="assets/icons/jwt.png" height="38">
&nbsp;
<img src="assets/icons/google.png" height="38">
&nbsp;
<img src="assets/icons/bucket4j.png" height="38">

</p>

- JWT Authentication
- Google OAuth2
- Bucket4j Rate Limiting

---

## External Services

<p align="left">

<img src="assets/icons/swagger.png" height="38">

</p>

- IsThereAnyDeal API
- Steam Storefront API
- IGDB API
- Google Drive API
- OpenAPI / Swagger

---

# 📸 Preview

> Replace with your screenshots.

<p align="center">

<img src="assets/screenshots/swagger.png" width="48%">
<img src="assets/screenshots/docker.png" width="48%">

<br><br>

<img src="assets/screenshots/postman.png" width="48%">
<img src="assets/screenshots/dashboard.png" width="48%">

</p>

---

# 🏗 System Architecture

<p align="center">

<img src="assets/architecture.png" width="100%">

</p>

```mermaid
graph TD

A[Android App]
A --> B[Spring Boot Backend]

B --> C[(PostgreSQL)]
B --> D[(Redis)]
B --> E[RabbitMQ)]

B --> F[ITAD]
B --> G[Steam]
B --> H[IGDB]
B --> I[Google Drive]

```

---

# ⚙ Request Flow

```text
Android App
      │
      ▼
Spring Boot REST API
      │
 ┌────┼───────────────┐
 ▼    ▼               ▼
ITAD Steam         IGDB
      │
      ▼
Merge + Normalize
      │
      ▼
 PostgreSQL Cache
      │
      ▼
 JSON Response
```

---

# 📂 Project Structure

```text
src
├── config
├── controller
├── service
├── repository
├── security
├── entity
├── dto
├── client
├── mapper
├── interceptor
├── scheduler
└── util
```

---

# 🚀 Running Locally

```bash
git clone https://github.com/ArnabKrJana/Treasure-Backend.git

cd Treasure-Backend

docker compose up --build
```

The Docker Compose setup provisions:

- Spring Boot Backend
- PostgreSQL
- Redis
- RabbitMQ

allowing the complete backend stack to run with a single command. The repository includes a multi-stage Docker build, Flyway migrations, Redis integration, RabbitMQ messaging, Spring Retry, and scheduling support. :contentReference[oaicite:0]{index=0}

---

# 📄 License

MIT License.

---

<p align="center">

Built with ❤️ using Kotlin & Spring Boot

</p>