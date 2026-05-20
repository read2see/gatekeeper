```mermaid
erDiagram
    USERS ||--o{ MEMBERSHIPS : has
    ORGANIZATIONS ||--o{ MEMBERSHIPS : has
    ROLES ||--o{ MEMBERSHIPS : assigned_to

    USERS ||--o{ USER_PLATFORM_ROLES : has
    ROLES ||--o{ USER_PLATFORM_ROLES : assigned_as

    ROLES ||--o{ ROLE_PERMISSIONS : has
    PERMISSIONS ||--o{ ROLE_PERMISSIONS : granted_by

    USERS ||--o{ USER_TOKENS : owns

    ORGANIZATIONS ||--o{ ORGANIZATION_INVITES : sends
    ROLES ||--o{ ORGANIZATION_INVITES : offered_as
    USERS ||--o{ ORGANIZATION_INVITES : invited_by
    USERS ||--o{ ORGANIZATION_INVITES : accepted_by

    ORGANIZATIONS ||--o{ API_SERVICES : owns
    ORGANIZATIONS ||--o{ API_CONSUMERS : has
    ORGANIZATIONS ||--o{ API_KEYS : owns
    ORGANIZATIONS ||--o{ USAGE_LOGS : records

    API_SERVICES ||--o{ ROUTE_RULES : defines
    API_SERVICES ||--o{ API_KEYS : issues_for
    API_SERVICES ||--o{ USAGE_LOGS : receives

    API_CONSUMERS ||--o{ API_KEYS : owns
    API_CONSUMERS ||--o{ USAGE_LOGS : generates

    USERS ||--o{ API_KEYS : creates
    API_KEYS ||--o| API_RATE_LIMIT_POLICIES : has
    API_KEYS ||--o{ RATE_LIMIT_COUNTERS : counted_by
    API_KEYS ||--o{ USAGE_LOGS : used_in

    USERS {
        uuid id PK
        string email
        string password
        string full_name
        boolean active
        boolean email_verified
        string avatar_url
        datetime deleted_at
        datetime created_at
        datetime updated_at
    }

    ROLES {
        uuid id PK
        string name
        string code
        string scope_type
        boolean system_role
        datetime created_at
        datetime updated_at
    }

    PERMISSIONS {
        uuid id PK
        string code
        string description
        string category
        string scope_type
        datetime created_at
        datetime updated_at
    }

    ROLE_PERMISSIONS {
        uuid role_id PK, FK
        uuid permission_id PK, FK
    }

    USER_PLATFORM_ROLES {
        uuid id PK
        uuid user_id FK
        uuid role_id FK
        datetime assigned_at
    }

    USER_TOKENS {
        uuid id PK
        uuid user_id FK
        string token_hash
        string type
        datetime expires_at
        datetime used_at
        datetime created_at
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
        uuid role_id FK
        string status
        datetime joined_at
    }

    ORGANIZATION_INVITES {
        uuid id PK
        uuid organization_id FK
        string email
        uuid role_id FK
        uuid invited_by_user_id FK
        string token_hash
        string status
        datetime expires_at
        datetime created_at
        datetime accepted_at
        uuid accepted_by_user_id FK
    }

    API_SERVICES {
        uuid id PK
        uuid organization_id FK
        string name
        string slug
        string base_url
        string internal_auth_header_name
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
        datetime deleted_at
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
        uuid organization_id FK
        uuid api_service_id FK
        uuid created_by_user_id FK
        uuid api_consumer_id FK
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

    API_RATE_LIMIT_POLICIES {
        uuid id PK
        uuid api_key_id FK
        int request_limit
        string window_unit
        int window_size
        boolean active
        datetime created_at
        datetime updated_at
    }

    RATE_LIMIT_COUNTERS {
        uuid api_key_id PK
        datetime window_start PK
        int count
        datetime expires_at
    }

    USAGE_LOGS {
        uuid id PK
        uuid organization_id FK
        uuid api_service_id FK
        uuid api_consumer_id FK
        uuid api_key_id FK
        string request_id
        string method
        string path
        string target_url
        int status_code
        int response_time_ms
        boolean rate_limited
        string client_ip
        string user_agent
        string error_code
        datetime created_at
    }
```
