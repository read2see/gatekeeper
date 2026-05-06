## Initial ERD draft

```mermaid
erDiagram
    USERS ||--o{ MEMBERSHIPS : has
    ORGANIZATIONS ||--o{ MEMBERSHIPS : has

    ORGANIZATIONS ||--o{ API_SERVICES : owns
    ORGANIZATIONS ||--o{ API_CONSUMERS : has
    ORGANIZATIONS ||--o{ USAGE_LOGS : records

    API_SERVICES ||--o{ ROUTE_RULES : defines
    API_SERVICES ||--o{ API_KEYS : issues_for
    API_SERVICES ||--o{ USAGE_LOGS : receives

    API_CONSUMERS ||--o{ API_KEYS : owns
    API_CONSUMERS ||--o{ USAGE_LOGS : generates

    API_KEYS ||--o| RATE_LIMIT_POLICIES : has
    API_KEYS ||--o{ USAGE_LOGS : used_in

    USERS ||--o{ API_KEYS : creates

    USERS {
        uuid id PK
        string email
        string password_hash
        string full_name
        boolean email_verified
        string profile_picture_url
        string status
        datetime created_at
        datetime updated_at
    }

    ORGANIZATIONS {
        uuid id PK
        string name
        string slug
        string status
        datetime created_at
        datetime updated_at
    }

    MEMBERSHIPS {
        uuid id PK
        uuid user_id FK
        uuid organization_id FK
        string role
        string status
        datetime joined_at
    }

    API_SERVICES {
        uuid id PK
        uuid organization_id FK
        string name
        string slug
        string base_url
        string internal_auth_header
        string encrypted_internal_secret
        string status
        datetime created_at
        datetime updated_at
    }


    ROUTE_RULES {
        uuid id PK
        uuid api_service_id FK
        string method
        string path_pattern
        string required_scope
        boolean active
        datetime created_at
        datetime updated_at
    }

    API_CONSUMERS {
        uuid id PK
        uuid organization_id FK
        string name
        string type
        string status
        datetime created_at
        datetime updated_at
    }

    API_KEYS {
        uuid id PK
        uuid api_service_id FK
        uuid api_consumer_id FK
        uuid created_by_user_id FK
        string name
        string key_prefix
        string key_hash
        string scopes
        string status
        datetime expires_at
        datetime last_used_at
        datetime created_at
        datetime updated_at
    }

    RATE_LIMIT_POLICIES {
        uuid id PK
        uuid api_key_id FK
        int request_limit
        string window_unit
        int window_size
        boolean active
        datetime created_at
        datetime updated_at
    }

    USAGE_LOGS {
        uuid id PK
        uuid organization_id FK
        uuid api_service_id FK
        uuid api_consumer_id FK
        uuid api_key_id FK
        string method
        string path
        int status_code
        int response_time_ms
        boolean rate_limited
        datetime created_at
    }
```
