<?php
declare(strict_types=1);
require __DIR__ . '/../../src/bootstrap.php';

allow_methods('GET', 'PATCH');
$user = require_user();

if ($_SERVER['REQUEST_METHOD'] === 'PATCH') {
    $name = json_body()['display_name'] ?? null;
    $name = is_string($name) ? trim($name) : '';
    if ($name === '' || mb_strlen($name) > 80) {
        throw new ApiError(422, 'Enter a name of 1 to 80 characters.', ['display_name' => 'Enter a name of 1 to 80 characters.']);
    }
    db()->prepare('UPDATE Users SET display_name = ? WHERE user_id = ?')->execute([$name, $user['user_id']]);
    $user['display_name'] = $name;
}

respond(['user' => [
    'display_name' => $user['display_name'],
    'email' => $user['email'],
    'role' => $user['role'],
]]);
