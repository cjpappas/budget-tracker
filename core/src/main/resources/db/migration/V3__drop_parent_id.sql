ALTER TABLE category DROP COLUMN parent_id;
CREATE UNIQUE INDEX uq_category_name ON category (lower(name));