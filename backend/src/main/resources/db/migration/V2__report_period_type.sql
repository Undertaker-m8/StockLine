-- A month can start on a Monday: without its type, the monthly report would
-- collide with the weekly report that starts on the same day.
ALTER TABLE weekly_report
    ADD COLUMN period_type VARCHAR(10) NOT NULL DEFAULT 'WEEK',
    ADD CONSTRAINT chk_weekly_report_period_type
        CHECK (period_type IN ('WEEK', 'MONTH'));

ALTER TABLE weekly_report
    DROP CONSTRAINT uq_weekly_report_period_location;

ALTER TABLE weekly_report
    ADD CONSTRAINT uq_weekly_report_period_location
        UNIQUE NULLS NOT DISTINCT (period_type, period_start, location_id);

-- Indexes for the journal, the sales list and the reports.
CREATE INDEX idx_stock_movement_product_location
    ON stock_movement (product_id, location_id, occurred_at);
CREATE INDEX idx_stock_movement_location_date
    ON stock_movement (location_id, occurred_at);
CREATE INDEX idx_sale_location_date
    ON sale (location_id, created_at);
CREATE INDEX idx_sale_date
    ON sale (created_at);
