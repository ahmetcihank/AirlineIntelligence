-- Ancillary attach-rate bucket layer.
--
-- Read-side only: the event history remains the source of truth and no counters are updated
-- anywhere. A miscount is corrected by a single REFRESH. Nothing in the ingest pipeline changes.
--
-- All day boundaries (bucket_date, days-to-departure) are evaluated in UTC via
-- "AT TIME ZONE 'UTC'" so the view is independent of the session TimeZone. Switching to an
-- airline-local calendar is a change in exactly these expressions.

-- 1. Duplicate history rows are possible today (event_id is not unique in V1). The view guards
--    itself with DISTINCT ON (event_id); this index stops new duplicates at the database.
DELETE FROM journey_event_history
 WHERE seq NOT IN (SELECT MIN(seq) FROM journey_event_history GROUP BY event_id);

CREATE UNIQUE INDEX uq_journey_event_history_event_id
    ON journey_event_history (event_id);

-- 2. Expression indexes for the JSON fields the view reads most.
CREATE INDEX ix_jeh_booking_flight
    ON journey_event_history ((payload -> 'flightContext' ->> 'origin'),
                              (payload -> 'flightContext' ->> 'destination'))
    WHERE event_type = 'BOOKING_CREATED';

CREATE INDEX ix_jeh_type_journey
    ON journey_event_history (event_type, journey_id, occurred_at);

-- 3. Refresh bookkeeping. pg_matviews carries no refresh timestamp, so the API's "asOf" is served
--    from this single-row table, written by the refresher in the same transaction as the REFRESH.
CREATE TABLE ancillary_bucket_meta (
    singleton         BOOLEAN      PRIMARY KEY DEFAULT TRUE,
    last_refreshed_at TIMESTAMPTZ,
    row_count         BIGINT       NOT NULL DEFAULT 0,
    duration_ms       BIGINT       NOT NULL DEFAULT 0,
    CONSTRAINT ancillary_bucket_meta_single_row CHECK (singleton)
);

INSERT INTO ancillary_bucket_meta (singleton, last_refreshed_at, row_count, duration_ms)
VALUES (TRUE, NULL, 0, 0);

-- 4. The bucket itself: route x dtd x day x product_type x sales_channel.
--
-- Grain is deliberately finer than any current API cut so that a later "is it only mobile?"
-- question does not require changing the view. Aggregation across channels / DTD bands happens
-- in the application tier.
CREATE MATERIALIZED VIEW ancillary_daily_bucket AS
WITH events AS (
    SELECT DISTINCT ON (event_id)
        seq,
        event_id,
        event_type,
        journey_id,
        occurred_at,
        payload -> 'flightContext' ->> 'origin'                  AS origin,
        payload -> 'flightContext' ->> 'destination'             AS destination,
        (payload -> 'flightContext' ->> 'departureDate')::date   AS departure_date,
        payload -> 'channelContext' ->> 'salesChannel'           AS sales_channel,
        payload -> 'product' ->> 'productId'                     AS product_id,
        payload -> 'product' ->> 'productType'                   AS product_type,
        (payload -> 'product' ->> 'price')::numeric              AS price,
        payload -> 'product' ->> 'currency'                      AS currency
    FROM journey_event_history
    ORDER BY event_id, seq
),
-- The journey's effective flight. A booking's flight wins over any search: when a journey
-- searched LHR-IST and then LHR-AMS, the booked flight is the one the attach belongs to.
journey_flight AS (
    SELECT DISTINCT ON (journey_id)
        journey_id,
        origin,
        destination,
        departure_date
    FROM events
    WHERE event_type IN ('BOOKING_CREATED', 'FLIGHT_SEARCHED')
      AND origin IS NOT NULL
      AND destination IS NOT NULL
      AND departure_date IS NOT NULL
    -- seq breaks a tie on occurred_at so the chosen flight is deterministic; without it two
    -- events stamped at the same instant would leave DISTINCT ON free to pick either, and the
    -- view could disagree with the calculator from one refresh to the next.
    ORDER BY journey_id,
             CASE event_type WHEN 'BOOKING_CREATED' THEN 0 ELSE 1 END,
             occurred_at DESC,
             seq DESC
),
journey_channel AS (
    SELECT DISTINCT ON (journey_id)
        journey_id,
        sales_channel
    FROM events
    WHERE sales_channel IS NOT NULL
    ORDER BY journey_id, occurred_at DESC, seq DESC
),
booking AS (
    SELECT journey_id, MIN(occurred_at) AS booked_at
    FROM events
    WHERE event_type = 'BOOKING_CREATED'
    GROUP BY journey_id
),
-- Net basket at the moment of booking, per productId: adds minus removes. A journey that added
-- and then removed the same product is not an attach. Post-booking add/remove is out of scope
-- for this version and is filtered out by the occurred_at <= booked_at predicate.
net_basket AS (
    SELECT e.journey_id,
           e.product_id,
           e.product_type,
           SUM(CASE e.event_type
                   WHEN 'PRODUCT_ADDED_TO_BASKET'     THEN 1
                   WHEN 'PRODUCT_REMOVED_FROM_BASKET' THEN -1
                   ELSE 0 END) AS qty
    FROM events e
    JOIN booking b ON b.journey_id = e.journey_id
    WHERE e.event_type IN ('PRODUCT_ADDED_TO_BASKET', 'PRODUCT_REMOVED_FROM_BASKET')
      AND e.product_type IS NOT NULL
      AND e.occurred_at <= b.booked_at
    GROUP BY e.journey_id, e.product_id, e.product_type
    HAVING SUM(CASE e.event_type
                   WHEN 'PRODUCT_ADDED_TO_BASKET'     THEN 1
                   WHEN 'PRODUCT_REMOVED_FROM_BASKET' THEN -1
                   ELSE 0 END) > 0
),
-- Kept in lockstep with com.journey.airlinejourney.domain.journeyevent.ProductType.
-- ProductTypeCoverageTest parses this literal and fails if the enum gains a constant.
product_types AS (
    SELECT unnest(ARRAY['BAG', 'SEAT', 'MEAL', 'BUNDLE', 'FARE_UPGRADE',
                        'PRIORITY_BOARDING', 'INSURANCE', 'UNKNOWN']) AS product_type
),
-- DTD for a booking is measured at the moment of purchase: "how many days before departure was
-- this bought". Searches and basket events are bucketed at their own moments instead.
booking_fact AS (
    SELECT b.journey_id,
           jf.origin || '-' || jf.destination                                 AS route,
           (jf.departure_date - (b.booked_at AT TIME ZONE 'UTC')::date)       AS dtd,
           (b.booked_at AT TIME ZONE 'UTC')::date                             AS bucket_date,
           COALESCE(jc.sales_channel, 'UNKNOWN')                              AS sales_channel
    FROM booking b
    JOIN journey_flight jf ON jf.journey_id = b.journey_id
    LEFT JOIN journey_channel jc ON jc.journey_id = b.journey_id
),
search_fact AS (
    SELECT e.journey_id,
           e.origin || '-' || e.destination                                   AS route,
           (e.departure_date - (e.occurred_at AT TIME ZONE 'UTC')::date)      AS dtd,
           (e.occurred_at AT TIME ZONE 'UTC')::date                           AS bucket_date,
           COALESCE(e.sales_channel, 'UNKNOWN')                               AS sales_channel
    FROM events e
    WHERE e.event_type = 'FLIGHT_SEARCHED'
      AND e.origin IS NOT NULL
      AND e.destination IS NOT NULL
      AND e.departure_date IS NOT NULL
),
-- Product events carry no reliable flight of their own (the convenience constructors leave it
-- null), so the route comes from the journey's resolved flight. This also keeps every row of one
-- journey on a single route.
basket_fact AS (
    SELECT e.journey_id,
           e.event_type,
           e.product_type,
           e.price,
           e.currency,
           jf.origin || '-' || jf.destination                                 AS route,
           (jf.departure_date - (e.occurred_at AT TIME ZONE 'UTC')::date)     AS dtd,
           (e.occurred_at AT TIME ZONE 'UTC')::date                           AS bucket_date,
           COALESCE(jc.sales_channel, 'UNKNOWN')                              AS sales_channel
    FROM events e
    JOIN journey_flight jf ON jf.journey_id = e.journey_id
    LEFT JOIN journey_channel jc ON jc.journey_id = e.journey_id
    WHERE e.event_type IN ('PRODUCT_ADDED_TO_BASKET', 'PRODUCT_REMOVED_FROM_BASKET')
      AND e.product_type IS NOT NULL
),
grain AS (
    SELECT route, dtd, bucket_date, sales_channel FROM booking_fact
    UNION
    SELECT route, dtd, bucket_date, sales_channel FROM search_fact
    UNION
    SELECT route, dtd, bucket_date, sales_channel FROM basket_fact
)
SELECT g.route,
       g.dtd,
       CASE WHEN g.dtd <= 1  THEN '0-1'
            WHEN g.dtd <= 3  THEN '2-3'
            WHEN g.dtd <= 7  THEN '4-7'
            WHEN g.dtd <= 14 THEN '8-14'
            WHEN g.dtd <= 30 THEN '15-30'
            WHEN g.dtd <= 60 THEN '31-60'
            ELSE '61+' END                                                    AS dtd_band,
       g.bucket_date,
       pt.product_type,
       g.sales_channel,
       (SELECT COUNT(*) FROM search_fact s
         WHERE (s.route, s.dtd, s.bucket_date, s.sales_channel)
             = (g.route, g.dtd, g.bucket_date, g.sales_channel))              AS searches,
       COUNT(DISTINCT bf.journey_id)                                          AS bookings,
       COUNT(DISTINCT nb.journey_id)                                          AS attached_bookings,
       COALESCE(SUM(nb.qty), 0)                                               AS attached_units,
       (SELECT COUNT(*) FROM basket_fact x
         WHERE x.event_type = 'PRODUCT_ADDED_TO_BASKET'
           AND x.product_type = pt.product_type
           AND (x.route, x.dtd, x.bucket_date, x.sales_channel)
             = (g.route, g.dtd, g.bucket_date, g.sales_channel))              AS basket_adds,
       (SELECT COUNT(*) FROM basket_fact x
         WHERE x.event_type = 'PRODUCT_REMOVED_FROM_BASKET'
           AND x.product_type = pt.product_type
           AND (x.route, x.dtd, x.bucket_date, x.sales_channel)
             = (g.route, g.dtd, g.bucket_date, g.sales_channel))              AS basket_removes,
       (SELECT ROUND(AVG(x.price), 2) FROM basket_fact x
         WHERE x.event_type = 'PRODUCT_ADDED_TO_BASKET'
           AND x.product_type = pt.product_type
           AND (x.route, x.dtd, x.bucket_date, x.sales_channel)
             = (g.route, g.dtd, g.bucket_date, g.sales_channel))              AS avg_price,
       (SELECT MODE() WITHIN GROUP (ORDER BY x.currency) FROM basket_fact x
         WHERE x.event_type = 'PRODUCT_ADDED_TO_BASKET'
           AND x.product_type = pt.product_type
           AND x.currency IS NOT NULL
           AND (x.route, x.dtd, x.bucket_date, x.sales_channel)
             = (g.route, g.dtd, g.bucket_date, g.sales_channel))              AS currency
  FROM grain g
 CROSS JOIN product_types pt
  LEFT JOIN booking_fact bf
         ON (bf.route, bf.dtd, bf.bucket_date, bf.sales_channel)
          = (g.route, g.dtd, g.bucket_date, g.sales_channel)
  LEFT JOIN net_basket nb
         ON nb.journey_id = bf.journey_id
        AND nb.product_type = pt.product_type
 GROUP BY g.route, g.dtd, g.bucket_date, g.sales_channel, pt.product_type;

-- REFRESH MATERIALIZED VIEW CONCURRENTLY requires a unique index covering every row.
CREATE UNIQUE INDEX uq_ancillary_daily_bucket
    ON ancillary_daily_bucket (route, dtd, bucket_date, product_type, sales_channel);

CREATE INDEX ix_ancillary_daily_bucket_date
    ON ancillary_daily_bucket (bucket_date, route, product_type);
