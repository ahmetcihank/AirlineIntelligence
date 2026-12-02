-- Outcome classification and leakage.
--
-- V3 answered "what share of bookings took a bag". This answers "and why didn't the rest", which
-- is the half that turns a number into an action: a passenger who never saw the offer and one who
-- saw it and refused call for opposite responses, and an attach rate cannot tell them apart.
--
-- Still read-side, with one exception: the journey projection gains the fare family, because
-- whether an ancillary was ever the passenger's to buy is a property of the fare they booked.

-- ---------------------------------------------------------------------------------------------
-- 1. Journey projection: fare family, cabin, last ancillary offer
--
-- fare_family is what INCLUDED_IN_FARE is decided from. Without it a route selling bag-inclusive
-- fares looks like it is leaking badly, when in fact it has nothing left to sell.
-- ---------------------------------------------------------------------------------------------
ALTER TABLE journey ADD COLUMN fare_family VARCHAR(64);
ALTER TABLE journey ADD COLUMN cabin VARCHAR(64);
ALTER TABLE journey ADD COLUMN last_ancillary_offer_at TIMESTAMPTZ;

-- ---------------------------------------------------------------------------------------------
-- 2. Reference data
-- ---------------------------------------------------------------------------------------------

-- Which products a fare already includes. Small, airline-specific, maintained by hand: the
-- definitions come from the commercial team, not from the event stream.
CREATE TABLE fare_family_includes (
    fare_family  VARCHAR(64) NOT NULL,
    product_type VARCHAR(32) NOT NULL,
    PRIMARY KEY (fare_family, product_type)
);

-- Peer grouping for the leakage baseline. Comparing a short leisure route against a long business
-- one produces a confident, meaningless number; haul and market are the cheapest split that makes
-- the comparison defensible. An empty table degrades to "compare against everything", which the
-- API reports rather than hides.
CREATE TABLE route_meta (
    route  VARCHAR(32) PRIMARY KEY,
    haul   VARCHAR(16) NOT NULL,
    market VARCHAR(16) NOT NULL
);

-- Small key/value settings that belong to the data rather than to the deployment.
CREATE TABLE app_config (
    key   VARCHAR(128) PRIMARY KEY,
    value TEXT NOT NULL
);

-- When ANCILLARY_OFFER_SHOWN started being produced. Bookings before it cannot be classified as
-- "never saw the offer" — the offer may well have been shown and simply not recorded — so they
-- are reported as UNTRACKED and excluded from the denominator instead of being blamed on
-- visibility. The epoch default means "we have always tracked", which is correct for a fresh
-- install; an existing deployment sets this to its rollout date.
INSERT INTO app_config (key, value)
VALUES ('ancillary_offer_tracking_since', '1970-01-01T00:00:00Z');

-- ---------------------------------------------------------------------------------------------
-- 3. Route-level ancillary insights
--
-- Unlike journey insights these belong to a route and a point in the booking curve, not to a
-- passenger. Rebuilt wholesale after every bucket refresh; no history is kept, because "since
-- when" is a question for the sliding-window alarm, which owns its own state.
-- ---------------------------------------------------------------------------------------------
CREATE TABLE route_ancillary_insight (
    insight_id        VARCHAR(255) PRIMARY KEY,
    route             VARCHAR(32)   NOT NULL,
    dtd_band          VARCHAR(16)   NOT NULL,
    product_type      VARCHAR(32)   NOT NULL,
    insight_type      VARCHAR(64)   NOT NULL,
    leaked_amount     NUMERIC(14,2) NOT NULL,
    currency          VARCHAR(8),
    dominant_outcome  VARCHAR(32)   NOT NULL,
    suggested_action  VARCHAR(64)   NOT NULL,
    reason            VARCHAR(2048) NOT NULL,
    confidence        VARCHAR(16)   NOT NULL,
    computed_at       TIMESTAMPTZ   NOT NULL
);

CREATE UNIQUE INDEX uq_route_ancillary_insight
    ON route_ancillary_insight (route, dtd_band, product_type);

CREATE INDEX ix_route_ancillary_insight_amount
    ON route_ancillary_insight (leaked_amount DESC);

-- ---------------------------------------------------------------------------------------------
-- 4. journey_product_outcome: one row per booked journey per product type
--
-- Kept as its own view rather than folded into the bucket so a single journey's story can be read
-- back on its detail page ("this passenger added a bag and dropped it after the payment failed").
-- The bucket joins to it for the counters.
--
-- Only booked journeys appear. A journey that never booked has no ancillary outcome worth
-- recording: it did not buy a bag because it did not buy a ticket.
-- ---------------------------------------------------------------------------------------------
CREATE MATERIALIZED VIEW journey_product_outcome AS
WITH events AS (
    SELECT DISTINCT ON (event_id)
        seq,
        event_id,
        event_type,
        journey_id,
        occurred_at,
        payload -> 'product' ->> 'productType' AS product_type,
        payload -> 'product' ->> 'productId'   AS product_id,
        payload ->> 'placement'                AS placement
    FROM journey_event_history
    ORDER BY event_id, seq
),
booking AS (
    SELECT journey_id, MIN(occurred_at) AS booked_at
    FROM events
    WHERE event_type = 'BOOKING_CREATED'
    GROUP BY journey_id
),
-- The same list the bucket cross-joins, UNKNOWN included. The two must agree exactly: every
-- bucket row needs an outcome row behind it, or the "counters sum to bookings" check fails on
-- precisely the product type nobody thought about.
product_types AS (
    SELECT unnest(ARRAY['BAG', 'SEAT', 'MEAL', 'BUNDLE', 'FARE_UPGRADE',
                        'PRIORITY_BOARDING', 'INSURANCE', 'UNKNOWN']) AS product_type
),
-- Net quantity per individual product, mirroring the bucket's net_basket. Grouping by product_id
-- and not only by type is what makes BOUGHT identical to the bucket's attached_bookings: a
-- passenger who dropped one bag and kept another has bought a bag either way.
net_by_product AS (
    SELECT e.journey_id, e.product_type, e.product_id,
           SUM(CASE e.event_type
                   WHEN 'PRODUCT_ADDED_TO_BASKET'     THEN 1
                   WHEN 'PRODUCT_REMOVED_FROM_BASKET' THEN -1
                   ELSE 0 END) AS qty
    FROM events e
    JOIN booking b ON b.journey_id = e.journey_id
    WHERE e.event_type IN ('PRODUCT_ADDED_TO_BASKET', 'PRODUCT_REMOVED_FROM_BASKET')
      AND e.product_type IS NOT NULL
      AND e.occurred_at <= b.booked_at
    GROUP BY e.journey_id, e.product_type, e.product_id
),
bought AS (
    SELECT journey_id, product_type
    FROM net_by_product
    WHERE qty > 0
    GROUP BY journey_id, product_type
),
signals AS (
    SELECT b.journey_id,
           pt.product_type,
           b.booked_at,
           COALESCE(BOOL_OR(e.event_type = 'PRODUCT_ADDED_TO_BASKET'), FALSE)     AS any_add,
           COALESCE(BOOL_OR(e.event_type = 'PRODUCT_REMOVED_FROM_BASKET'), FALSE) AS any_remove,
           COALESCE(BOOL_OR(e.event_type = 'ANCILLARY_OFFER_SHOWN'), FALSE)       AS any_shown,
           MIN(e.occurred_at) FILTER (WHERE e.event_type = 'PRODUCT_ADDED_TO_BASKET')     AS first_add_at,
           MAX(e.occurred_at) FILTER (WHERE e.event_type = 'PRODUCT_REMOVED_FROM_BASKET') AS last_remove_at
    FROM booking b
    CROSS JOIN product_types pt
    LEFT JOIN events e
           ON e.journey_id = b.journey_id
          AND e.product_type = pt.product_type
          AND e.occurred_at <= b.booked_at
          AND e.event_type IN ('PRODUCT_ADDED_TO_BASKET', 'PRODUCT_REMOVED_FROM_BASKET',
                               'ANCILLARY_OFFER_SHOWN')
    GROUP BY b.journey_id, pt.product_type, b.booked_at
),
pay_fail AS (
    SELECT journey_id, occurred_at FROM events WHERE event_type = 'PAYMENT_FAILED'
),
tracking_since AS (
    SELECT value::timestamptz AS since FROM app_config WHERE key = 'ancillary_offer_tracking_since'
)
SELECT s.journey_id,
       s.product_type,
       s.booked_at,
       CASE
         -- Order is the definition. The first label that fits wins, so a passenger who both had
         -- the bag in their fare and bought another one still counts as having bought.
         WHEN EXISTS (SELECT 1 FROM bought bo
                       WHERE bo.journey_id = s.journey_id
                         AND bo.product_type = s.product_type)              THEN 'BOUGHT'
         WHEN EXISTS (SELECT 1 FROM fare_family_includes f
                       JOIN journey j ON j.journey_id = s.journey_id
                      WHERE f.fare_family = j.fare_family
                        AND f.product_type = s.product_type)                THEN 'INCLUDED_IN_FARE'
         -- The payment failure has to sit between picking the product up and putting it down;
         -- an unrelated earlier failure must not get the blame for this one.
         WHEN s.any_add AND s.any_remove
              AND EXISTS (SELECT 1 FROM pay_fail p
                           WHERE p.journey_id = s.journey_id
                             AND p.occurred_at BETWEEN s.first_add_at AND s.last_remove_at)
                                                                            THEN 'REMOVED_AFTER_PAY_FAIL'
         WHEN s.any_add AND s.any_remove                                    THEN 'ADDED_REMOVED'
         WHEN s.any_shown                                                   THEN 'SHOWN_NOT_ADDED'
         WHEN s.booked_at < (SELECT since FROM tracking_since)              THEN 'UNTRACKED'
         ELSE                                                                    'NOT_SHOWN'
       END AS outcome
FROM signals s;

CREATE UNIQUE INDEX uq_journey_product_outcome
    ON journey_product_outcome (journey_id, product_type);

CREATE INDEX ix_journey_product_outcome_type
    ON journey_product_outcome (product_type, outcome);

-- ---------------------------------------------------------------------------------------------
-- 5. ancillary_daily_bucket, rebuilt with outcome counters
--
-- The grain is unchanged. What is added is, for every cell, the breakdown of why its non-buyers
-- did not buy, plus the denominator that breakdown implies.
--
-- eligible_bookings = bookings - included_in_fare - untracked. Attach rate and leakage are both
-- measured against it rather than against bookings: a fare that already includes the bag was
-- never a sale to miss, and a booking from before the offer was tracked cannot be judged at all.
-- Counting either one against the route would manufacture leakage out of bookkeeping.
--
-- Invariant, asserted per row by BucketOutcomeSumTest: the seven counters sum to bookings.
--
-- A materialized view cannot be replaced in place, so it is dropped and rebuilt; its indexes go
-- with it and are recreated below.
-- ---------------------------------------------------------------------------------------------
DROP MATERIALIZED VIEW ancillary_daily_bucket;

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
journey_flight AS (
    SELECT DISTINCT ON (journey_id)
        journey_id, origin, destination, departure_date
    FROM events
    WHERE event_type IN ('BOOKING_CREATED', 'FLIGHT_SEARCHED')
      AND origin IS NOT NULL
      AND destination IS NOT NULL
      AND departure_date IS NOT NULL
    ORDER BY journey_id,
             CASE event_type WHEN 'BOOKING_CREATED' THEN 0 ELSE 1 END,
             occurred_at DESC,
             seq DESC
),
journey_channel AS (
    SELECT DISTINCT ON (journey_id)
        journey_id, sales_channel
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
net_basket AS (
    SELECT e.journey_id, e.product_id, e.product_type,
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
product_types AS (
    SELECT unnest(ARRAY['BAG', 'SEAT', 'MEAL', 'BUNDLE', 'FARE_UPGRADE',
                        'PRIORITY_BOARDING', 'INSURANCE', 'UNKNOWN']) AS product_type
),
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
       -- Why the rest did not buy. DISTINCT because net_basket fans a journey out across its
       -- individual products; the outcome is one per journey and product type.
       COUNT(DISTINCT bf.journey_id) FILTER (WHERE o.outcome = 'BOUGHT')                 AS bought,
       COUNT(DISTINCT bf.journey_id) FILTER (WHERE o.outcome = 'INCLUDED_IN_FARE')       AS included_in_fare,
       COUNT(DISTINCT bf.journey_id) FILTER (WHERE o.outcome = 'REMOVED_AFTER_PAY_FAIL') AS removed_after_pay_fail,
       COUNT(DISTINCT bf.journey_id) FILTER (WHERE o.outcome = 'ADDED_REMOVED')          AS added_removed,
       COUNT(DISTINCT bf.journey_id) FILTER (WHERE o.outcome = 'SHOWN_NOT_ADDED')        AS shown_not_added,
       COUNT(DISTINCT bf.journey_id) FILTER (WHERE o.outcome = 'NOT_SHOWN')              AS not_shown,
       COUNT(DISTINCT bf.journey_id) FILTER (WHERE o.outcome = 'UNTRACKED')              AS untracked,
       COUNT(DISTINCT bf.journey_id)
         - COUNT(DISTINCT bf.journey_id) FILTER (WHERE o.outcome = 'INCLUDED_IN_FARE')
         - COUNT(DISTINCT bf.journey_id) FILTER (WHERE o.outcome = 'UNTRACKED')          AS eligible_bookings,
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
  LEFT JOIN journey_product_outcome o
         ON o.journey_id = bf.journey_id
        AND o.product_type = pt.product_type
 GROUP BY g.route, g.dtd, g.bucket_date, g.sales_channel, pt.product_type;

CREATE UNIQUE INDEX uq_ancillary_daily_bucket
    ON ancillary_daily_bucket (route, dtd, bucket_date, product_type, sales_channel);

CREATE INDEX ix_ancillary_daily_bucket_date
    ON ancillary_daily_bucket (bucket_date, route, product_type);
