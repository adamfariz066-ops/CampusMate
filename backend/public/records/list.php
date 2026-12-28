<?php
declare(strict_types=1);
require __DIR__ . '/../../src/bootstrap.php';

// Optional filters: ?category=Campus Issues&status=New&mine=1
allow_methods('GET');
$user = require_user();

$where = [];
$params = [];
foreach (['category' => CATEGORIES, 'status' => STATUSES] as $field => $allowed) {
    $value = $_GET[$field] ?? '';
    if ($value === '') {
        continue;
    }
    if (!in_array($value, $allowed, true)) {
        throw new ApiError(422, "Unknown $field.");
    }
    $where[] = "r.$field = ?";
    $params[] = $value;
}
if (($_GET['mine'] ?? '') === '1') {
    $where[] = 'r.user_id = ?';
    $params[] = $user['user_id'];
}

$query = db()->prepare(
    RECORD_SELECT . ($where ? ' WHERE ' . implode(' AND ', $where) : '') . ' ORDER BY r.record_id DESC'
);
$query->execute($params);

respond(['records' => array_map(fn (array $row) => record_json($row, $user), $query->fetchAll())]);
