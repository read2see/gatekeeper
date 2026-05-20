from typing import Dict, List
from uuid import UUID, uuid4

from fastapi import FastAPI, HTTPException, status
from pydantic import BaseModel, EmailStr, Field


app = FastAPI(
    title="Partner Consumer Simulator",
    version="1.0.0",
    description="Mini service that simulates a partner consuming a Gatekeeper-registered API service.",
)


class PartnerConsumerCreate(BaseModel):
    partner_name: str = Field(..., examples=["Acme Integration Partner"])
    contact_email: EmailStr = Field(..., examples=["integrations@acme.example"])
    requested_service_id: str = Field(..., examples=["claims-api"])
    status: str = Field("PENDING", examples=["PENDING"])
    allowed_scopes: List[str] = Field(default_factory=list, examples=[["claims:read"]])


class PartnerConsumerUpdate(BaseModel):
    partner_name: str = Field(..., examples=["Acme Integration Partner"])
    contact_email: EmailStr = Field(..., examples=["integrations@acme.example"])
    requested_service_id: str = Field(..., examples=["claims-api"])
    status: str = Field(..., examples=["ACTIVE"])
    allowed_scopes: List[str] = Field(default_factory=list, examples=[["claims:read", "claims:write"]])


class PartnerConsumer(PartnerConsumerCreate):
    id: UUID


partner_consumers: Dict[UUID, PartnerConsumer] = {}


@app.post(
    "/partner-consumers",
    response_model=PartnerConsumer,
    status_code=status.HTTP_201_CREATED,
)
def create_partner_consumer(payload: PartnerConsumerCreate) -> PartnerConsumer:
    consumer = PartnerConsumer(id=uuid4(), **payload.model_dump())
    partner_consumers[consumer.id] = consumer
    return consumer


@app.get("/partner-consumers/{consumer_id}", response_model=PartnerConsumer)
def get_partner_consumer(consumer_id: UUID) -> PartnerConsumer:
    consumer = partner_consumers.get(consumer_id)
    if consumer is None:
        raise HTTPException(status_code=status.HTTP_404_NOT_FOUND, detail="Partner consumer not found")
    return consumer


@app.put("/partner-consumers/{consumer_id}", response_model=PartnerConsumer)
def update_partner_consumer(consumer_id: UUID, payload: PartnerConsumerUpdate) -> PartnerConsumer:
    if consumer_id not in partner_consumers:
        raise HTTPException(status_code=status.HTTP_404_NOT_FOUND, detail="Partner consumer not found")

    consumer = PartnerConsumer(id=consumer_id, **payload.model_dump())
    partner_consumers[consumer_id] = consumer
    return consumer


@app.delete("/partner-consumers/{consumer_id}", status_code=status.HTTP_204_NO_CONTENT)
def delete_partner_consumer(consumer_id: UUID) -> None:
    if partner_consumers.pop(consumer_id, None) is None:
        raise HTTPException(status_code=status.HTTP_404_NOT_FOUND, detail="Partner consumer not found")
