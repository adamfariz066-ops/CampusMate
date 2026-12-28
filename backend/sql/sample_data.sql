-- Fictional records for testing. The sample owner cannot sign in (its UID is not a real Firebase UID).
SET NAMES utf8mb4;
INSERT IGNORE INTO Users (authentication_uid, display_name, email)
VALUES ('sample-user', 'Aina (sample)', 'aina@example.com');

INSERT INTO Campus_records (user_id, title, description, category, status, location_name, latitude, longitude)
SELECT u.user_id, s.title, s.description, s.category, s.status, s.location_name, s.latitude, s.longitude
FROM Users u
JOIN (
    SELECT 'Library study area' title, 'Quiet tables with power sockets on level 2.' description, 'Study Spaces' category, 'Verified' status, 'Library, level 2' location_name, 3.069800 latitude, 101.503700 longitude
    UNION ALL SELECT 'Prayer room', 'Separate rooms and wudu area. Open all day.', 'Campus Facilities', 'Verified', 'Student centre, ground floor', 3.071100, 101.501200
    UNION ALL SELECT 'Broken light', 'Light has been off for three days.', 'Campus Issues', 'New', 'Near library entrance', 3.070200, 101.504300
    UNION ALL SELECT 'Cracked step', 'Third step from the bottom is cracked.', 'Campus Issues', 'Resolved', 'Block C staircase', 3.068500, 101.500100
) s
WHERE u.authentication_uid = 'sample-user'
  AND NOT EXISTS (SELECT 1 FROM Campus_records r WHERE r.user_id = u.user_id);
