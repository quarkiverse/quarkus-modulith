CREATE TABLE tracking_events (id SERIAL PRIMARY KEY, shipment_id INT NOT NULL REFERENCES shipments (id));
INSERT INTO migration_log (entry) VALUES ('tracking');
