# Gatekeeper

Gatekeeper is a multi-tenant API gateway and API key management platform. It helps organizations register upstream services, define route-level access rules, issue scoped API keys to consumers, enforce rate limits, proxy approved traffic, and inspect usage through operational analytics.

## Features

- User registration, login, logout, email verification, password reset, and profile management
- Organization management with memberships, invitations, and organization-scoped roles
- Platform and organization RBAC through roles, permissions, and role assignments
- API service registry with upstream base URLs and internal authentication secrets
- Route rule management for HTTP method, path pattern, and required scope checks
- API consumer management for internal and partner consumers
- API key creation, status changes, scope updates, expiry tracking, and last-used tracking
- Gateway proxy endpoint that validates API keys before forwarding traffic upstream
- Per-key rate limit policies with persistent counter storage
- Usage log collection for requests, response times, status codes, client metadata, and gateway errors
- Organization and platform analytics for overview metrics, time series, service breakdowns, consumers, API keys, methods, status codes, and paths
- Postman collection import for generating service route rules
- Local avatar upload support
- Seeders for admin, RBAC, and demo data

## Tech Stack

- Java 17
- Spring Boot 4
- Spring Web MVC
- Spring Security
- Spring Data JPA / Hibernate
- PostgreSQL
- Maven
- MapStruct
- Lombok
- JJWT
- Thymeleaf email templates
- Docker Compose for local simulator services

## Getting Started

To run the application locally, you need:

- Java Development Kit 17 or newer
- Maven, or the included Maven wrapper
- PostgreSQL running locally
- A database named `keeper`
- Optional: Docker Desktop for upstream simulator services
- Optional: a local SMTP testing service such as Mailpit on port `1025`

The default development profile is enabled in [application.properties](src/main/resources/application.properties). Development database and mail settings are defined in [application-dev.properties](src/main/resources/application-dev.properties).

## Installation

Clone the repository:

```bash
git clone <repository-url>
cd gatekeeper
```

Create the PostgreSQL database:

```sql
CREATE DATABASE keeper;
```

Review the development configuration:

```properties
spring.datasource.url=jdbc:postgresql://localhost:5432/keeper
spring.datasource.username=postgres
spring.datasource.password=12345678
```

If your local PostgreSQL credentials differ, update [application-dev.properties](src/main/resources/application-dev.properties) before starting the app.

Install dependencies and run tests:

```bash
./mvnw test
```

On Windows PowerShell:

```powershell
.\mvnw.cmd test
```

Run the application:

```bash
./mvnw spring-boot:run
```

On Windows PowerShell:

```powershell
.\mvnw.cmd spring-boot:run
```

The application starts on the default Spring Boot port:

```text
http://localhost:8080
```

## Running Via Docker Compose

Build and start the application stack:

```bash
docker compose up --build
```

The Docker stack includes:

- Gatekeeper API on `http://localhost:8080`
- PostgreSQL on `localhost:5432`
- pgAdmin on `http://localhost:5050`
- Mailpit SMTP on `localhost:1025`
- Mailpit web inbox on `http://localhost:8025`

Stop the stack:

```bash
docker compose down
```

Remove containers and named volumes:

```bash
docker compose down -v
```

## Usage

After startup, the development seeders can create initial platform data and demo records when enabled:

```properties
app.run-seeders=true
app.demo-seed.enabled=true
seed.admin.email=admin@gatekeeper.local
seed.admin.password=admin@12345
```

Typical setup flow:

1. Log in as the seeded admin user.
2. Create or select an organization.
3. Add organization members or send organization invites.
4. Register an API service with an upstream `base_url`.
5. Add route rules that define allowed methods, paths, and required scopes.
6. Create an API consumer.
7. Issue an API key for the service and consumer.
8. Optionally attach a rate limit policy to the API key.
9. Call the gateway with the issued key using the configured header:

```http
X-Api-Key: <api-key>
```

Gateway traffic is served under:

```text
/gateway/**
```

Administrative and management APIs are served under:

```text
/api/**
```

## Using Simulators with the Gatekeeper API

The repository includes two lightweight FastAPI simulator services that act as upstream APIs for local gateway testing. They are in-memory CRUD APIs with no authentication of their own; Gatekeeper handles API keys, scopes, rate limits, and usage logging when traffic is routed through the gateway.

| Service | Base URL | Role |
| --- | --- | --- |
| Organization registered service | `http://localhost:8101` | Simulates an organization-owned API registered in Gatekeeper |
| Partner consumer service | `http://localhost:8102` | Simulates a partner application consuming a registered service |

Start the simulators (Gatekeeper can run separately on port `8080`):

```bash
docker compose -f docker-compose.simulators.yml up --build
```

On Windows PowerShell:

```powershell
docker compose -f docker-compose.simulators.yml up --build
```

Each simulator exposes interactive OpenAPI docs at `/docs` (for example `http://localhost:8101/docs`).

### Gateway path mapping

When a service `base_url` points at a simulator, the gateway strips the organization and service prefix and forwards the remainder to the upstream host.

| Client request | Upstream request (base `http://localhost:8101`) |
| --- | --- |
| `POST /gateway/acme-fintech/orders-api/registered-services` | `POST http://localhost:8101/registered-services` |
| `GET /gateway/acme-fintech/orders-api/registered-services/{id}` | `GET http://localhost:8101/registered-services/{id}` |

Use the management API (`/api/**`) to register the service, define route rules whose `path_pattern` values match simulator paths, create a consumer and API key with scopes that satisfy those rules, then call the gateway with `X-Api-Key`.

### Typical setup workflow

1. Start Gatekeeper and the simulator stack.
2. Authenticate to Gatekeeper (for example log in as the seeded admin or a demo user when `app.demo-seed.enabled=true`).
3. Create or select an organization and note its `slug` (demo example: `acme-fintech`).
4. Register an API service with `base_url` set to `http://localhost:8101` or `http://localhost:8102`, and optional `internal_auth_header_name` / `internal_secret` if you want the gateway to inject an upstream header (simulators ignore unknown headers).
5. Add route rules for each simulator path and HTTP method, each with a `required_scope` string.
6. Create an API consumer and issue an API key whose scopes include every scope required by the routes you plan to call.
7. Send traffic to `/gateway/{orgSlug}/{serviceSlug}/...` with the `X-Api-Key` header.

Example route rules for the organization registered service (`8101`):

| Method | Path pattern | Example scope |
| --- | --- | --- |
| POST | `/registered-services` | `registered-services.write` |
| GET | `/registered-services/**` | `registered-services.read` |
| PUT | `/registered-services/**` | `registered-services.write` |
| DELETE | `/registered-services/**` | `registered-services.write` |

Example route rules for the partner consumer service (`8102`):

| Method | Path pattern | Example scope |
| --- | --- | --- |
| POST | `/partner-consumers` | `partner-consumers.write` |
| GET | `/partner-consumers/**` | `partner-consumers.read` |
| PUT | `/partner-consumers/**` | `partner-consumers.write` |
| DELETE | `/partner-consumers/**` | `partner-consumers.write` |

Example gateway call after setup (replace slugs, service slug, key, and UUID):

```http
POST /gateway/acme-fintech/orders-api/registered-services HTTP/1.1
Host: localhost:8080
X-Api-Key: gk_live_your_key
Content-Type: application/json

{
  "organization_id": "org-ga",
  "service_name": "Claims API",
  "base_url": "https://claims.example.test",
  "status": "ACTIVE",
  "scopes": ["claims:read", "claims:write"]
}
```

You can hit simulators directly on ports `8101` / `8102` for quick CRUD checks without the gateway. Use the gateway path when validating API keys, scopes, rate limits, internal auth injection, and usage logs.

Postman collections for direct simulator calls and for Gatekeeper management live under [simulators/postman](simulators/postman) and [postman/gatekeeper.postman_collection.json](postman/gatekeeper.postman_collection.json). The Gatekeeper collection includes examples that register a service with `base_url` `http://localhost:8101`.

### Organization registered service endpoints

Base URL: `http://localhost:8101`

| Request Type | URL | Functionality | Access |
| --- | --- | --- | --- |
| POST | `/registered-services` | Create an in-memory registered service record; returns `201` with a generated `id`. | Public |
| GET | `/registered-services/{service_id}` | Get a registered service by UUID. | Public |
| PUT | `/registered-services/{service_id}` | Replace a registered service by UUID. | Public |
| DELETE | `/registered-services/{service_id}` | Delete a registered service by UUID; returns `204`. | Public |

Create body (`application/json`):

```json
{
  "organization_id": "org-ga",
  "service_name": "Claims API",
  "base_url": "https://claims.example.test",
  "status": "ACTIVE",
  "scopes": ["claims:read", "claims:write"]
}
```

Update body uses the same fields (all required on PUT). Responses include the request fields plus `id` (UUID).

### Partner consumer service endpoints

Base URL: `http://localhost:8102`

| Request Type | URL | Functionality | Access |
| --- | --- | --- | --- |
| POST | `/partner-consumers` | Create an in-memory partner consumer record; returns `201` with a generated `id`. | Public |
| GET | `/partner-consumers/{consumer_id}` | Get a partner consumer by UUID. | Public |
| PUT | `/partner-consumers/{consumer_id}` | Replace a partner consumer by UUID. | Public |
| DELETE | `/partner-consumers/{consumer_id}` | Delete a partner consumer by UUID; returns `204`. | Public |

Create body (`application/json`):

```json
{
  "partner_name": "Acme Integration Partner",
  "contact_email": "integrations@acme.example",
  "requested_service_id": "claims-api",
  "status": "PENDING",
  "allowed_scopes": ["claims:read"]
}
```

Update body uses the same fields (all required on PUT). Responses include the request fields plus `id` (UUID).

Simulator data is stored in process memory only and is cleared when a container restarts. See [simulators/README.md](simulators/README.md) for simulator-specific notes.

## Final API Spec

### Authentication

| Request Type | URL | Functionality | Access |
| --- | --- | --- | --- |
| POST | `/api/auth/register` | Register a new user account. | Public |
| POST | `/api/auth/login` | Authenticate a user and issue the auth cookie/token response. | Public |
| POST | `/api/auth/logout` | Clear the authentication cookie/session token. | Public |
| GET | `/api/auth/me` | Return the currently authenticated user's auth context. | Private |
| GET | `/api/auth/verify-email` | Verify a user email address from a verification token and redirect to the frontend login page. | Public |
| POST | `/api/auth/resend-verification` | Request a new email verification message. | Public |
| POST | `/api/auth/forgot-password` | Request a password reset email. | Public |
| POST | `/api/auth/reset-password` | Reset a password using a password reset token. | Public |
| POST | `/api/auth/change-password` | Change the current authenticated user's password. | Private |

### Users

| Request Type | URL | Functionality | Access |
| --- | --- | --- | --- |
| GET | `/api/users/me` | Get the current user's profile. | Private |
| PATCH | `/api/users/me` | Update the current user's profile. | Private |
| PATCH | `/api/users/me/status` | Deactivate the current user account. | Private |
| PUT | `/api/users/me/avatar` | Upload or replace the current user's avatar image. | Private |
| DELETE | `/api/users/me/avatar` | Delete the current user's avatar image. | Private |
| GET | `/api/users/{userId}/avatar` | Fetch a user's avatar resource. | Public |

### Organizations

| Request Type | URL | Functionality | Access |
| --- | --- | --- | --- |
| POST | `/api/organizations` | Create a new organization. | Private |
| GET | `/api/organizations` | List organizations visible to the current user with optional filters and pagination. | Private |
| GET | `/api/organizations/{organizationId}` | Get an organization by ID. | Private |
| PATCH | `/api/organizations/{organizationId}` | Update an organization's name or slug. | Private |

### Organization Memberships

| Request Type | URL | Functionality | Access |
| --- | --- | --- | --- |
| GET | `/api/organizations/{organizationId}/memberships` | List organization memberships with optional filters and pagination. | Private |
| GET | `/api/organizations/{organizationId}/memberships/{membershipId}` | Get a single organization membership. | Private |
| POST | `/api/organizations/{organizationId}/memberships` | Add a user to an organization by user ID or email and role code. | Private |
| DELETE | `/api/organizations/{organizationId}/memberships/{membershipId}` | Remove a membership from an organization. | Private |
| PATCH | `/api/organizations/{organizationId}/memberships/{membershipId}/role` | Update a membership role. | Private |

### API Services

| Request Type | URL | Functionality | Access |
| --- | --- | --- | --- |
| POST | `/api/organizations/{organizationId}/services` | Create an API service for an organization. | Private |
| GET | `/api/organizations/{organizationId}/services` | List API services with optional filters and pagination. | Private |
| GET | `/api/organizations/{organizationId}/services/{serviceId}` | Get an API service by ID. | Private |
| PATCH | `/api/organizations/{organizationId}/services/{serviceId}` | Update API service details, upstream base URL, or internal auth settings. | Private |
| PATCH | `/api/organizations/{organizationId}/services/{serviceId}/status` | Update an API service status. | Private |
| DELETE | `/api/organizations/{organizationId}/services/{serviceId}` | Archive or delete an API service. | Private |

### Route Rules

| Request Type | URL | Functionality | Access |
| --- | --- | --- | --- |
| POST | `/api/organizations/{organizationId}/services/{serviceId}/route-rules` | Create a route rule for an API service. | Private |
| GET | `/api/organizations/{organizationId}/services/{serviceId}/route-rules` | List route rules with optional filters and pagination. | Private |
| GET | `/api/organizations/{organizationId}/services/{serviceId}/route-rules/{routeRuleId}` | Get a route rule by ID. | Private |
| PATCH | `/api/organizations/{organizationId}/services/{serviceId}/route-rules/{routeRuleId}` | Update route rule method, path pattern, scope, or active flag. | Private |
| PATCH | `/api/organizations/{organizationId}/services/{serviceId}/route-rules/{routeRuleId}/status` | Activate or deactivate a route rule. | Private |
| DELETE | `/api/organizations/{organizationId}/services/{serviceId}/route-rules/{routeRuleId}` | Delete a route rule. | Private |

### API Consumers

| Request Type | URL | Functionality | Access |
| --- | --- | --- | --- |
| POST | `/api/organizations/{organizationId}/consumers` | Create an API consumer for an organization. | Private |
| GET | `/api/organizations/{organizationId}/consumers` | List API consumers with optional filters and pagination. | Private |
| GET | `/api/organizations/{organizationId}/consumers/{consumerId}` | Get an API consumer by ID. | Private |
| PATCH | `/api/organizations/{organizationId}/consumers/{consumerId}` | Update API consumer details. | Private |
| PATCH | `/api/organizations/{organizationId}/consumers/{consumerId}/status` | Update an API consumer status. | Private |
| DELETE | `/api/organizations/{organizationId}/consumers/{consumerId}` | Archive or delete an API consumer. | Private |

### API Keys

| Request Type | URL | Functionality | Access |
| --- | --- | --- | --- |
| POST | `/api/organizations/{organizationId}/services/{serviceId}/api-keys` | Create and issue a new API key for a service consumer. | Private |
| GET | `/api/organizations/{organizationId}/services/{serviceId}/api-keys` | List API keys with optional filters and pagination. | Private |
| GET | `/api/organizations/{organizationId}/services/{serviceId}/api-keys/{keyId}` | Get API key metadata by ID. | Private |
| PATCH | `/api/organizations/{organizationId}/services/{serviceId}/api-keys/{keyId}/status` | Update an API key status. | Private |
| PATCH | `/api/organizations/{organizationId}/services/{serviceId}/api-keys/{keyId}/scopes` | Update API key scopes. | Private |
| DELETE | `/api/organizations/{organizationId}/services/{serviceId}/api-keys/{keyId}` | Revoke an API key. | Private |

### API Key Rate Limit Policy

| Request Type | URL | Functionality | Access |
| --- | --- | --- | --- |
| POST | `/api/organizations/{organizationId}/services/{serviceId}/api-keys/{apiKeyId}/rate-limit-policy` | Create a rate limit policy for an API key. | Private |
| GET | `/api/organizations/{organizationId}/services/{serviceId}/api-keys/{apiKeyId}/rate-limit-policy` | Get an API key rate limit policy. | Private |
| PATCH | `/api/organizations/{organizationId}/services/{serviceId}/api-keys/{apiKeyId}/rate-limit-policy` | Update rate limit policy limits, window, or active flag. | Private |
| PATCH | `/api/organizations/{organizationId}/services/{serviceId}/api-keys/{apiKeyId}/rate-limit-policy/status` | Activate or deactivate an API key rate limit policy. | Private |
| DELETE | `/api/organizations/{organizationId}/services/{serviceId}/api-keys/{apiKeyId}/rate-limit-policy` | Delete an API key rate limit policy. | Private |

### Usage Logs

| Request Type | URL | Functionality | Access |
| --- | --- | --- | --- |
| GET | `/api/organizations/{organizationId}/usage-logs` | List organization usage logs with optional filters and pagination. | Private |
| GET | `/api/organizations/{organizationId}/usage-logs/{logId}` | Get an organization usage log entry by ID. | Private |

### Organization Analytics

| Request Type | URL | Functionality | Access |
| --- | --- | --- | --- |
| GET | `/api/organizations/{organizationId}/analytics/overview` | Get organization analytics totals and summary metrics. | Private |
| GET | `/api/organizations/{organizationId}/analytics/timeseries` | Get organization analytics time series data by bucket. | Private |
| GET | `/api/organizations/{organizationId}/analytics/breakdown/services` | Get organization analytics broken down by service. | Private |
| GET | `/api/organizations/{organizationId}/analytics/breakdown/consumers` | Get organization analytics broken down by consumer. | Private |
| GET | `/api/organizations/{organizationId}/analytics/breakdown/api-keys` | Get organization analytics broken down by API key. | Private |
| GET | `/api/organizations/{organizationId}/analytics/breakdown/methods` | Get organization analytics broken down by HTTP method. | Private |
| GET | `/api/organizations/{organizationId}/analytics/breakdown/status-codes` | Get organization analytics broken down by status code. | Private |
| GET | `/api/organizations/{organizationId}/analytics/breakdown/top-paths` | Get the highest-volume paths for organization analytics. | Private |
| GET | `/api/organizations/{organizationId}/analytics/breakdown/slowest-paths` | Get the slowest paths for organization analytics. | Private |

### Platform Admin

| Request Type | URL | Functionality | Access |
| --- | --- | --- | --- |
| GET | `/api/admin/health` | Check platform admin API health; requires platform admin role. | Private |
| GET | `/api/admin/organizations` | List all organizations for platform administration. | Private |
| GET | `/api/admin/organizations/{organizationId}` | Get platform admin details for an organization. | Private |
| PATCH | `/api/admin/organizations/{organizationId}/status` | Update an organization status as a platform admin. | Private |
| POST | `/api/admin/organizations/{organizationId}/suspend` | Suspend an organization as a platform admin. | Private |
| POST | `/api/admin/organizations/{organizationId}/reactivate` | Reactivate an organization as a platform admin. | Private |
| GET | `/api/admin/users` | List all users for platform administration. | Private |
| GET | `/api/admin/users/{userId}` | Get platform admin details for a user. | Private |
| PATCH | `/api/admin/users/{userId}/status` | Update a user active status as a platform admin. | Private |
| POST | `/api/admin/users/{userId}/suspend` | Suspend a user as a platform admin. | Private |
| POST | `/api/admin/users/{userId}/reactivate` | Reactivate a user as a platform admin. | Private |
| DELETE | `/api/admin/users/{userId}` | Soft delete a user as a platform admin. | Private |
| GET | `/api/admin/support/users/{userId}` | Inspect user support details. | Private |
| GET | `/api/admin/support/organizations/{organizationId}` | Inspect organization support details. | Private |

### Platform Roles

| Request Type | URL | Functionality | Access |
| --- | --- | --- | --- |
| GET | `/api/admin/roles` | List platform roles. | Private |
| GET | `/api/admin/users/{userId}/roles` | List platform role assignments for a user. | Private |
| POST | `/api/admin/users/{userId}/roles` | Assign a platform role to a user. | Private |
| DELETE | `/api/admin/users/{userId}/roles/{roleId}` | Remove a platform role from a user. | Private |

### Platform Usage Logs

| Request Type | URL | Functionality | Access |
| --- | --- | --- | --- |
| GET | `/api/admin/usage-logs` | List platform-wide usage logs with optional filters and pagination. | Private |
| GET | `/api/admin/usage-logs/{usageLogId}` | Get a platform-wide usage log entry by ID. | Private |

### Platform Analytics

| Request Type | URL | Functionality | Access |
| --- | --- | --- | --- |
| GET | `/api/admin/analytics/overview` | Get platform-wide analytics totals and summary metrics. | Private |
| GET | `/api/admin/analytics/timeseries` | Get platform-wide analytics time series data by bucket. | Private |
| GET | `/api/admin/analytics/breakdown/organizations` | Get platform analytics broken down by organization. | Private |
| GET | `/api/admin/analytics/breakdown/services` | Get platform analytics broken down by service. | Private |
| GET | `/api/admin/analytics/breakdown/consumers` | Get platform analytics broken down by consumer. | Private |
| GET | `/api/admin/analytics/breakdown/api-keys` | Get platform analytics broken down by API key. | Private |
| GET | `/api/admin/analytics/breakdown/status-codes` | Get platform analytics broken down by status code. | Private |
| GET | `/api/admin/analytics/breakdown/top-paths` | Get the highest-volume paths for platform analytics. | Private |
| GET | `/api/admin/analytics/breakdown/slowest-paths` | Get the slowest paths for platform analytics. | Private |

### Gateway Proxy

| Request Type | URL | Functionality | Access |
| --- | --- | --- | --- |
| GET, POST, PUT, PATCH, DELETE, HEAD, OPTIONS | `/gateway/{orgSlug}/{serviceSlug}/**` | Proxy a configured organization service route to its upstream service using gateway route rules, API key authentication, scopes, and rate limiting. | Private |

---
## Project Structure

- [src/main/java/com/ga/gatekeeper/controller](src/main/java/com/ga/gatekeeper/controller): REST controllers for auth, organizations, API services, keys, analytics, and admin operations
- [src/main/java/com/ga/gatekeeper/gateway](src/main/java/com/ga/gatekeeper/gateway): gateway proxy, route matching, upstream forwarding, usage logging, and rate limit enforcement
- [src/main/java/com/ga/gatekeeper/model](src/main/java/com/ga/gatekeeper/model): JPA entities and enums
- [src/main/java/com/ga/gatekeeper/repository](src/main/java/com/ga/gatekeeper/repository): Spring Data repositories and analytics projections
- [src/main/java/com/ga/gatekeeper/service](src/main/java/com/ga/gatekeeper/service): application services and domain logic
- [src/main/java/com/ga/gatekeeper/security](src/main/java/com/ga/gatekeeper/security): JWT, API key, cookie, and Spring Security configuration
- [src/main/java/com/ga/gatekeeper/seed](src/main/java/com/ga/gatekeeper/seed): admin, RBAC, organization, and demo data seeders
- [src/main/resources/templates/mail](src/main/resources/templates/mail): HTML email templates
- [diagrams](diagrams): ERD documentation
- [simulators](simulators): local upstream API simulator services
- [src/test](src/test): unit and integration tests

## Database

Gatekeeper uses Hibernate with `spring.jpa.hibernate.ddl-auto=update` in the current development profile. The main tables are:

- `users`
- `organizations`
- `memberships`
- `organization_invites`
- `roles`
- `permissions`
- `role_permissions`
- `user_platform_roles`
- `user_tokens`
- `api_services`
- `route_rules`
- `api_consumers`
- `api_keys`
- `api_rate_limit_policies`
- `rate_limit_counters`
- `usage_logs`

The final ERD is documented in [diagrams/erd-final.md](diagrams/erd-final.md).

## Documentation

- [README.md](README.md): project overview, local setup, and simulator usage with the gateway
- [diagrams/erd-final.md](diagrams/erd-final.md): final entity relationship diagram
- [drafts/api-spec/api-endpoints.md](drafts/api-spec/api-endpoints.md): source endpoint reference mirrored in the Final API Spec section
- [simulators/README.md](simulators/README.md): simulator services overview and Postman collections
- [docker-compose.simulators.yml](docker-compose.simulators.yml): simulator service configuration

## Testing

Run the full test suite:

```bash
./mvnw test
```

On Windows PowerShell:

```powershell
.\mvnw.cmd test
```

Tests cover controller flows, security behavior, gateway proxying, rate limiting, service logic, token flows, RBAC validation, Postman import parsing, analytics, storage, and seeders.

## Configuration Notes

The production profile is present but currently marked as not production-ready. Before deploying, review:

- Database URL, username, and password
- `jwt.secret`
- `app.encryption.secret`
- Cookie security settings
- Mail host and sender settings
- Seeder settings
- Avatar storage path
- `app.backend.base-url`
- `app.mail.frontend-base-url`

Do not reuse the development secrets in production.

---

## Resources

### Security
- [OWASP API Security Top 10](https://owasp.org/API-Security/editions/2023/en/0x00-header/)
- [OWASP CSS | REST Security](https://cheatsheetseries.owasp.org/cheatsheets/REST_Security_Cheat_Sheet.html)
- [OWASP CSS | JWT](https://cheatsheetseries.owasp.org/cheatsheets/JSON_Web_Token_for_Java_Cheat_Sheet.html)
- [OWASP CSS | Cryptographic Storage](https://cheatsheetseries.owasp.org/cheatsheets/Cryptographic_Storage_Cheat_Sheet.html)
- [OWASP CSS | Authorization & Access Control](https://cheatsheetseries.owasp.org/cheatsheets/Authorization_Cheat_Sheet.html)
- [OWASP CSS | Multi-Tenant App Security](https://cheatsheetseries.owasp.org/cheatsheets/Multi_Tenant_Security_Cheat_Sheet.html)
- [OWASP CSS | Forgot Password](https://cheatsheetseries.owasp.org/cheatsheets/Forgot_Password_Cheat_Sheet.html)


### Multi-Tenancy & SaaS
- [Guidance for Multi-Tenant Architectures on AWS](https://aws.amazon.com/solutions/guidance/multi-tenant-architectures-on-aws/)
- [SaaS Architecture Fundamentals](https://docs.aws.amazon.com/whitepapers/latest/saas-architecture-fundamentals/)
- [Let's Architect! Designing archetictures for multi-tenancy](https://aws.amazon.com/blogs/architecture/lets-architect-multi-tenant-saas-architectures/)

### API Gateway & API Management

- [API Gateway Pattern](https://microservices.io/patterns/apigateway.html)
- [API Gateway Design](https://learn.microsoft.com/en-us/azure/architecture/microservices/design/gateway)
- [BFF](https://samnewman.io/patterns/architectural/bff/)
- [Azure API Management](https://learn.microsoft.com/en-us/azure/api-management/api-management-key-concepts)
- [Rate Limit Policy](https://learn.microsoft.com/en-us/azure/api-management/rate-limit-by-key-policy)
- [Spring Cloud Gateway](https://docs.spring.io/spring-cloud-gateway/reference/index.html)
- [API Keys](https://docs.cloud.google.com/apigee/docs/api-platform/security/api-keys)
- [Best practices for managing secret API keys](https://docs.stripe.com/keys-best-practices)

---
## Related Projects' Repositories

[Front-End](https://github.com/read2see/gatekeeper-fe)
