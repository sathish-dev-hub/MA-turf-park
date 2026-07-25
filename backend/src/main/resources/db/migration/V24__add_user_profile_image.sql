-- Profile photo for customers. Stored as a media_assets reference (bytea),
-- consistent with events/gallery image storage. updated_at already exists (V15).
ALTER TABLE users ADD COLUMN profile_image_id BIGINT;
ALTER TABLE users ADD CONSTRAINT fk_users_profile_image FOREIGN KEY (profile_image_id) REFERENCES media_assets (id);
