<?php
declare(strict_types=1);
require __DIR__ . '/../../src/bootstrap.php';

allow_methods('PATCH', 'DELETE');
$user = require_user();
$id = record_id_from_query();

if ((int) find_record($id)['user_id'] !== (int) $user['user_id']) {
    throw new ApiError(403, 'You can only change your own records.');
}

if ($_SERVER['REQUEST_METHOD'] === 'DELETE') {
    db()->prepare('DELETE FROM Campus_records WHERE record_id = ?')->execute([$id]);
    respond(['deleted' => true]);
}

$changes = validate_record(json_body(), partial: true);
if (!$changes) {
    throw new ApiError(422, 'There is nothing to update.');
}
// The column names come from validate_record, not from the request.
$set = implode(', ', array_map(fn (string $column) => "$column = :$column", array_keys($changes)));
db()->prepare("UPDATE Campus_records SET $set WHERE record_id = :id")->execute($changes + ['id' => $id]);

respond(['record' => record_json(find_record($id), $user)]);
