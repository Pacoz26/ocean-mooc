-- G1/G3: database-level sibling uniqueness and optimistic version for categories.
-- parent_key maps root (NULL parent_id) to 0 so unique constraints cover root siblings too.
ALTER TABLE category ADD COLUMN version BIGINT NOT NULL DEFAULT 0;
ALTER TABLE category ADD COLUMN parent_key BIGINT GENERATED ALWAYS AS (COALESCE(parent_id, 0));
ALTER TABLE category ADD COLUMN name_key VARCHAR(64) GENERATED ALWAYS AS (LOWER(name));
ALTER TABLE category ADD CONSTRAINT uk_category_parent_name UNIQUE (parent_key, name_key);
ALTER TABLE category ADD CONSTRAINT uk_category_parent_sort UNIQUE (parent_key, sort_order);
