-- V2: Add missing composite performance indexes identified by Database Architecture Audit
-- 1. Partner performance & booking list sorted by created_at DESC
CREATE INDEX idx_bookings_property_created ON bookings (property_id, created_at DESC);

-- 2. Partner operations (departures today by property, status, check_out_date)
CREATE INDEX idx_bookings_property_status_checkout ON bookings (property_id, status, check_out_date);

-- 3. Scheduled refresh token cleanup (eliminates full table scan on refresh_tokens)
CREATE INDEX idx_refresh_expires_id ON refresh_tokens (expires_at, id);

-- 4. Partner performance received payments over date range
CREATE INDEX idx_payments_booking_paid_at ON payments (booking_id, paid_at);

-- 5. Top properties public listing sorted by star_rating DESC, id DESC
CREATE INDEX idx_properties_status_star_id ON properties (status, star_rating DESC, id DESC);

-- 6. Property gallery ordering without filesort
CREATE INDEX idx_property_images_prop_order ON property_images (property_id, display_order, id);

-- 7. Room gallery ordering without filesort
CREATE INDEX idx_room_images_room_order ON room_images (room_type_id, display_order, id);
