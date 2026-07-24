-- Journey Engine persistence schema.
-- All timestamps are stored as timestamptz (mapped from java.time.Instant).

CREATE TABLE journey (
    journey_id            VARCHAR(255) PRIMARY KEY,
    passenger_id          VARCHAR(255) NOT NULL,
    flight_number         VARCHAR(255),
    origin                VARCHAR(255),
    destination           VARCHAR(255),
    departure_date        DATE,
    sales_channel         VARCHAR(64),
    product_id            VARCHAR(255),
    product_type          VARCHAR(64),
    product_name_or_code  VARCHAR(255),
    product_price         NUMERIC(19, 4),
    product_currency      VARCHAR(8),
    started_at            TIMESTAMPTZ  NOT NULL,
    current_stage         VARCHAR(64)  NOT NULL,
    basket_status         VARCHAR(64)  NOT NULL,
    payment_status        VARCHAR(64)  NOT NULL,
    booking_status        VARCHAR(64)  NOT NULL,
    last_event_type       VARCHAR(64),
    last_event_time       TIMESTAMPTZ,
    updated_at            TIMESTAMPTZ  NOT NULL
);

CREATE TABLE journey_event_history (
    seq            BIGSERIAL PRIMARY KEY,
    event_id       VARCHAR(255) NOT NULL,
    event_version  INT          NOT NULL,
    event_type     VARCHAR(64)  NOT NULL,
    journey_id     VARCHAR(255) NOT NULL,
    passenger_id   VARCHAR(255) NOT NULL,
    occurred_at    TIMESTAMPTZ  NOT NULL,
    payload        JSONB        NOT NULL
);

CREATE INDEX idx_event_history_journey
    ON journey_event_history (passenger_id, journey_id, occurred_at, seq);

CREATE TABLE journey_signal (
    signal_id          VARCHAR(255) PRIMARY KEY,
    passenger_id       VARCHAR(255)     NOT NULL,
    journey_id         VARCHAR(255)     NOT NULL,
    signal_type        VARCHAR(64)      NOT NULL,
    source_event_type  VARCHAR(64)      NOT NULL,
    detected_at        TIMESTAMPTZ      NOT NULL,
    confidence         DOUBLE PRECISION NOT NULL,
    reason             VARCHAR(1024)    NOT NULL
);

CREATE INDEX idx_signal_journey ON journey_signal (journey_id);

CREATE TABLE journey_insight (
    insight_id       VARCHAR(255) PRIMARY KEY,
    passenger_id     VARCHAR(255)  NOT NULL,
    journey_id       VARCHAR(255)  NOT NULL,
    type             VARCHAR(64)   NOT NULL,
    business_impact  VARCHAR(64)   NOT NULL,
    severity         VARCHAR(64)   NOT NULL,
    source_signal_id VARCHAR(255)  NOT NULL,
    detected_at      TIMESTAMPTZ   NOT NULL,
    explanation      VARCHAR(2048) NOT NULL,
    flight_key       VARCHAR(255)  NOT NULL,
    flight_number    VARCHAR(255),
    origin           VARCHAR(255),
    destination      VARCHAR(255),
    departure_date   DATE
);

CREATE INDEX idx_insight_flight_key ON journey_insight (flight_key);

CREATE TABLE suggested_action (
    action_id         VARCHAR(255) PRIMARY KEY,
    passenger_id      VARCHAR(255)  NOT NULL,
    journey_id        VARCHAR(255)  NOT NULL,
    action_type       VARCHAR(64)   NOT NULL,
    source_insight_id VARCHAR(255)  NOT NULL,
    suggested_at      TIMESTAMPTZ   NOT NULL,
    reason            VARCHAR(1024) NOT NULL
);

CREATE INDEX idx_action_passenger_journey ON suggested_action (passenger_id, journey_id);

CREATE TABLE flight_retail_insight (
    insight_id             VARCHAR(255) PRIMARY KEY,
    flight_key             VARCHAR(255)  NOT NULL,
    flight_number          VARCHAR(255)  NOT NULL,
    origin                 VARCHAR(255),
    destination            VARCHAR(255),
    departure_date         DATE          NOT NULL,
    type                   VARCHAR(64)   NOT NULL,
    affected_journey_count INT           NOT NULL,
    detected_at            TIMESTAMPTZ   NOT NULL,
    explanation            VARCHAR(2048) NOT NULL
);

CREATE INDEX idx_flight_insight_flight_key ON flight_retail_insight (flight_key);

CREATE TABLE processed_journey_event (
    event_id     VARCHAR(255) PRIMARY KEY,
    processed_at TIMESTAMPTZ  NOT NULL
);
