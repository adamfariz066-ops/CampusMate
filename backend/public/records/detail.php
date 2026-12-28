<?php
declare(strict_types=1);
require __DIR__ . '/../../src/bootstrap.php';

allow_methods('GET');
$user = require_user();
respond(['record' => record_json(find_record(record_id_from_query()), $user)]);
