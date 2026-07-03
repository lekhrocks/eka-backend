# EKA Auth Module — Authentication & Authorization

**Package:** `com.eka.auth`  
**Build:** `build.gradle` depends on `eka-common`, Spring Security, OAuth2 Client, JJWT  
**Type:** WebFlux (reactive) security module

---

## Overview

The auth module provides two authentication paths:

1. **OAuth2/OIDC login** — External identity provider (Google, GitHub) → local user record
2. **JWT Bearer authentication** — Every subsequent API request validated via RSA-256 JWT

Plus optional Redis-backed rate limiting.

---

## Component Diagram

```mermaid
flowchart TB
    subgraph "Clients"
        Browser[Browser]
        API[API Client / SDK]
    end

    subgraph "eka-auth"
        direction TB
        
        subgraph "Security Config"
            SC[SecurityConfig]
            JF[JwtAuthFilter<br/>WebFilter]
            RLF[RateLimitingFilter<br/>WebFilter]
        end
        
        subgraph "OAuth2 Login Flow"
            OAuthSvc[OAuth2UserService<br/>OidcReactiveOAuth2UserService]
            US[UserService]
        end
        
        subgraph "Token Management"
            JS[JwtService<br/>RSA-256]
        end
        
        subgraph "Rate Limiting"
            RLC[RateLimitChecker<br/>Interface]
        end
        
        subgraph "Persistence"
            UR[UserRepository]
        end
    end

    subgraph "eka-common"
        User[User Entity]
        Role[Role Enum]
    end

    subgraph "External"
        Google[Google OAuth2]
        GitHub[GitHub OAuth2]
    end

    subgraph "Infrastructure"
        Redis[(Redis)]
    end

    Browser --> |"/oauth2/authorization/google"| SC
    Browser --> |"/oauth2/authorization/github"| SC
    Google --> OAuthSvc
    GitHub --> OAuthSvc
    OAuthSvc --> US
    US --> UR
    UR --> User
    User --> Role

    API --> |"Authorization: Bearer <JWT>"| JF
    JF --> JS
    JF --> SC

    SC --> |"/api/v1/*"| RLF
    RLF --> RLC
    RLC --> Redis

    JS --> |"sign(user) : String"| JF
    JS --> |"validate(token) : Claims"| JF
```

---

## Endpoint Authorization Rules

| Path                                 | Required Role          | Notes                        |
|--------------------------------------|------------------------|------------------------------|
| `/api/v1/admin/**`                   | `ADMIN`                | User management, failed jobs |
| `/api/v1/chat/**`                    | `ADMIN` or `DEVELOPER` | Chat conversations           |
| `/api/v1/ai/**`                      | `ADMIN` or `DEVELOPER` | AI features                  |
| `/api/v1/search/**`                  | `authenticated()`      | Any authenticated user       |
| `/oauth2/**`, `/login/**`            | `permitAll()`          | OAuth2 login flow            |
| `/actuator/health`, `/actuator/info` | `permitAll()`          | Health checks                |
| Everything else                      | `authenticated()`      | Default                      |

---

## Class Details

### SecurityConfig

Spring Security configuration using `@EnableWebFluxSecurity`. Configures path-based authorization rules, wires
`JwtAuthFilter` at `SecurityWebFiltersOrder.AUTHENTICATION`, and conditionally enables OAuth2 login only when a
`ReactiveClientRegistrationRepository` bean exists.

### JwtAuthFilter

Reactive `WebFilter` that:

1. Extracts `Authorization: Bearer <token>` header
2. Validates token via `JwtService.validate()`
3. Extracts `subject` (user UUID) and `role` claim
4. Creates `UsernamePasswordAuthenticationToken` with `ROLE_<role>` authority
5. Injects into `ReactiveSecurityContextHolder`

Silently proceeds unauthenticated on error — authorization rules handle rejection.

### JwtService

Core token management:

| Method                             | Description                                                             |
|------------------------------------|-------------------------------------------------------------------------|
| `sign(User user) -> String`        | Creates RSA-256 signed JWT with subject, email, role claims, 24h expiry |
| `validate(String token) -> Claims` | Parses and verifies JWT using public key                                |

Keys are injected as PEM strings via configuration (`eka.jwt.private-key`, `eka.jwt.public-key`) — no BouncyCastle
dependency.

### OAuth2UserService

Extends `OidcReactiveOAuth2UserService`. After OIDC provider returns user info:

1. Extracts `email`, `name`, `provider` from OIDC attributes
2. Calls `UserService.findOrCreate()` on bounded elastic scheduler (JPA is blocking)
3. Returns original `OidcUser`

### UserService

Domain service for user lifecycle:

- `findOrCreate(email, name, provider)` — Looks up by email; creates new user with `Role.DEVELOPER` if not found

### UserRepository

Spring Data JPA repository for `User` entity. Custom query:

- `findByEmail(String email)` — User lookup by email

### RateLimitingFilter & RateLimitChecker

Optional filter gated behind `eka.rate-limiting.enabled=true`. Intercepts `/api/*` requests:

- Gets principal name (or `"anonymous"`)
- Calls `RateLimitChecker.isAllowed(userId, path)`
- If denied: returns HTTP 429 with `Retry-After: 60` header

The production implementation uses Redis with key `rate:{userId}:{path}`.

---

## Sequence: Login Flow

```mermaid
sequenceDiagram
    actor User
    participant Browser
    participant SecurityConfig
    participant OAuth2UserService
    participant UserService
    participant UserRepo
    participant DB as PostgreSQL

    User->>Browser: Click "Login with Google"
    Browser->>SecurityConfig: GET /oauth2/authorization/google
    SecurityConfig->>Google: Redirect to OAuth2 provider
    Google->>Browser: Authorization code redirect
    Browser->>SecurityConfig: GET /login/oauth2/code/google?code=...
    SecurityConfig->>OAuth2UserService: loadUser(OidcUserRequest)
    OAuth2UserService->>Google: Exchange code for user info
    Google-->>OAuth2UserService: email, name, sub
    OAuth2UserService->>UserService: findOrCreate(email, name, "google")
    UserService->>UserRepo: findByEmail(email)
    alt User exists
        UserRepo-->>UserService: Existing user
    else New user
        UserService->>UserRepo: save(new User(DEVELOPER))
        UserRepo-->>UserService: Created user
    end
    UserService-->>OAuth2UserService: User
    OAuth2UserService-->>SecurityConfig: Authenticated OidcUser
    SecurityConfig-->>Browser: Session established + JWT token
    User-->>Browser: Authenticated
```

## Sequence: API Request Authentication

```mermaid
sequenceDiagram
    actor Client
    participant JwtAuthFilter
    participant JwtService
    participant SecurityConfig
    participant API as API Controller

    Client->>JwtAuthFilter: GET /api/v1/chat with Bearer <JWT>
    JwtAuthFilter->>JwtService: validate(token)
    JwtService-->>JwtAuthFilter: Claims (subject, role, email)
    JwtAuthFilter->>SecurityConfig: Set authentication context
    SecurityConfig->>SecurityConfig: Check role for /api/v1/chat/**
    alt Role matches (ADMIN or DEVELOPER)
        SecurityConfig->>API: Allow request
        API-->>Client: Response
    else Role insufficient
        SecurityConfig-->>Client: 403 Forbidden
    end
```
