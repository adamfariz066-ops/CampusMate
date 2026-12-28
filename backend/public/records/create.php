<?php
declare(strict_types=1);
require __DIR__ . '/../../src/bootstrap.php';

allow_methods('POST');
$user = require_user();
$record = validate_record(json_body());

db()->prepare(
    'INSERT INTO Campus_records (user_id, title, description, location_name, category, latitude, longitude)
     VALUES (:user_id, :title, :description, :location_name, :category, :latitude, :longitude)'
)->execute(['user_id' => $user['user_id']] + $record);

respond(['record' => record_json(find_record((int) db()->lastInsertId()), $user)], 201);
