-- Fictional records for testing, placed at UiTM Kampus Kuala Terengganu. The sample owner cannot sign in (its UID is not a real Firebase UID).
SET NAMES utf8mb4;
INSERT IGNORE INTO Users (authentication_uid, display_name, email)
VALUES ('sample-user', 'Aina (sample)', 'aina@example.com');

INSERT INTO Campus_records (user_id, title, description, category, status, location_name, latitude, longitude)
SELECT u.user_id, s.title, s.description, s.category, s.status, s.location_name, s.latitude, s.longitude
FROM Users u
JOIN (
    SELECT 'Study area' title, 'Quiet tables with power sockets.' description, 'Study Spaces' category, 'Verified' status, 'Blok A' location_name, 5.262795 latitude, 103.165536 longitude
    UNION ALL SELECT 'Prayer room', 'Separate areas and a place for wudu.', 'Campus Facilities', 'Verified', 'Surau UiTM', 5.261512, 103.165873
    UNION ALL SELECT 'Broken light', 'Light has been off for three days.', 'Campus Issues', 'New', 'Near Blok B entrance', 5.263071, 103.165172
    UNION ALL SELECT 'Cracked step', 'Third step from the bottom is cracked.', 'Campus Issues', 'Resolved', 'Blok C staircase', 5.263271, 103.165508
) s
WHERE u.authentication_uid = 'sample-user'
  AND NOT EXISTS (SELECT 1 FROM Campus_records r WHERE r.user_id = u.user_id);
