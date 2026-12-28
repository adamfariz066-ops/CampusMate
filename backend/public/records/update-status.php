<?php
declare(strict_types=1);
require __DIR__ . '/../../src/bootstrap.php';

// Body: {"record_id": 1, "status": "Verified"}
allow_methods('POST');
$admin = require_admin();
$body = json_body();

if (!is_int($body['record_id'] ?? null)) {
    throw new ApiError(422, 'A valid record_id is required.');
}
if (!in_array($body['status'] ?? null, STATUSES, true)) {
    throw new ApiError(422, 'Status must be one of: ' . implode(', ', STATUSES) . '.');
}

find_record($body['record_id']);
db()->prepare('UPDATE Campus_records SET status = ? WHERE record_id = ?')->execute([$body['status'], $body['record_id']]);
respond(['record' => record_json(find_record($body['record_id']), $admin)]);
