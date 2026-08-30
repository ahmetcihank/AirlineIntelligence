-- Indexes supporting the read-only Journey Query API (GET /journeys, GET /journeys/{journeyId}).
-- Additive only: no existing table or index is modified.

-- GET /journeys/{journeyId} looks up insights by journey. V1 only indexed flight_key, which serves
-- the flight-retail-insight aggregation, not per-journey reads.
CREATE INDEX idx_insight_journey ON journey_insight (journey_id);

-- GET /journeys orders by updated_at descending with journey_id as the tie-breaker.
CREATE INDEX idx_journey_updated_at ON journey (updated_at DESC, journey_id);
