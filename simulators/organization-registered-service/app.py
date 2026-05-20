from typing import Dict, List
from uuid import UUID, uuid4

from fastapi import FastAPI, HTTPException, status
from pydantic import BaseModel, Field, HttpUrl


app = FastAPI(
    title="Organization Registered Service Simulator",
    version="1.0.0",
    description="Mini service that simulates an organization-owned API service registered in Gatekeeper.",
)


class RegisteredServiceCreate(BaseModel):
    organization_id: str = Field(..., examples=["org-ga"])
    service_name: str = Field(..., examples=["Claims API"])
    base_url: HttpUrl = Field(..., examples=["https://claims.example.test"])
    status: str = Field("ACTIVE", examples=["ACTIVE"])
    scopes: List[str] = Field(default_factory=list, examples=[["claims:read", "claims:write"]])


class RegisteredServiceUpdate(BaseModel):
    organization_id: str = Field(..., examples=["org-ga"])
    service_name: str = Field(..., examples=["Claims API v2"])
    base_url: HttpUrl = Field(..., examples=["https://claims-v2.example.test"])
    status: str = Field(..., examples=["ACTIVE"])
    scopes: List[str] = Field(default_factory=list, examples=[["claims:read"]])


class RegisteredService(RegisteredServiceCreate):
    id: UUID


registered_services: Dict[UUID, RegisteredService] = {}


@app.post(
    "/registered-services",
    response_model=RegisteredService,
    status_code=status.HTTP_201_CREATED,
)
def create_registered_service(payload: RegisteredServiceCreate) -> RegisteredService:
    service = RegisteredService(id=uuid4(), **payload.model_dump())
    registered_services[service.id] = service
    return service


@app.get("/registered-services/{service_id}", response_model=RegisteredService)
def get_registered_service(service_id: UUID) -> RegisteredService:
    service = registered_services.get(service_id)
    if service is None:
        raise HTTPException(status_code=status.HTTP_404_NOT_FOUND, detail="Registered service not found")
    return service


@app.put("/registered-services/{service_id}", response_model=RegisteredService)
def update_registered_service(service_id: UUID, payload: RegisteredServiceUpdate) -> RegisteredService:
    if service_id not in registered_services:
        raise HTTPException(status_code=status.HTTP_404_NOT_FOUND, detail="Registered service not found")

    service = RegisteredService(id=service_id, **payload.model_dump())
    registered_services[service_id] = service
    return service


@app.delete("/registered-services/{service_id}", status_code=status.HTTP_204_NO_CONTENT)
def delete_registered_service(service_id: UUID) -> None:
    if registered_services.pop(service_id, None) is None:
        raise HTTPException(status_code=status.HTTP_404_NOT_FOUND, detail="Registered service not found")
