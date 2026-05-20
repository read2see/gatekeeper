# Gatekeeper FastAPI Simulators

This folder contains two small in-memory FastAPI services for local gateway and Postman testing.

## Services

- Organization registered service: `http://localhost:8101`
- Partner consumer service: `http://localhost:8102`

## Run With Docker Compose

From the repository root:

```powershell
docker compose -f docker-compose.simulators.yml up --build
```

## CRUD Endpoints

Organization registered service:

- `POST /registered-services`
- `GET /registered-services/{service_id}`
- `PUT /registered-services/{service_id}`
- `DELETE /registered-services/{service_id}`

Partner consumer service:

- `POST /partner-consumers`
- `GET /partner-consumers/{consumer_id}`
- `PUT /partner-consumers/{consumer_id}`
- `DELETE /partner-consumers/{consumer_id}`

## Postman Collections

Import these files into Postman:

- `simulators/postman/organization-registered-service.postman_collection.json`
- `simulators/postman/partner-consumer-service.postman_collection.json`

Run the requests in order. The create requests save the generated ids into collection variables for the read, update, and delete requests.
