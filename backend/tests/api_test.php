<?php
// End-to-end API test. It makes its own signing key and puts the matching certificate in the API's
// certificate cache, so it can sign tokens for a student and an administrator without real accounts.
declare(strict_types=1);

const API = 'http://api';
const PROJECT = 'campusmate-66dad';

function b64(string $s): string { return rtrim(strtr(base64_encode($s), '+/', '-_'), '='); }

function new_key(): array
{
    $key = openssl_pkey_new(['private_key_bits' => 2048, 'private_key_type' => OPENSSL_KEYTYPE_RSA]);
    openssl_x509_export(openssl_csr_sign(openssl_csr_new(['commonName' => 'test'], $key), null, $key, 1), $pem);
    return [$key, $pem];
}

function token(string $uid, array $claims = [], $key = null, array $header = []): string
{
    global $signingKey;
    $claims += ['aud' => PROJECT, 'iss' => 'https://securetoken.google.com/' . PROJECT, 'sub' => $uid, 'iat' => time(),
        'auth_time' => time(), 'exp' => time() + 3600, 'email' => "$uid@example.com", 'name' => ucfirst($uid)];
    $data = b64(json_encode($header + ['alg' => 'RS256', 'kid' => 'test'])) . '.' . b64(json_encode($claims));
    openssl_sign($data, $signature, $key ?? $signingKey, OPENSSL_ALGO_SHA256);
    return "$data." . b64($signature);
}

function call(string $method, string $path, ?string $token, mixed $body = null): array
{
    $curl = curl_init(API . $path);
    curl_setopt_array($curl, [
        CURLOPT_CUSTOMREQUEST => $method,
        CURLOPT_RETURNTRANSFER => true,
        CURLOPT_TIMEOUT => 15,
        CURLOPT_HTTPHEADER => array_merge(['Content-Type: application/json'], $token ? ["Authorization: Bearer $token"] : []),
    ]);
    if ($body !== null) {
        curl_setopt($curl, CURLOPT_POSTFIELDS, is_string($body) ? $body : json_encode($body));
    }
    $response = (string) curl_exec($curl);
    return [curl_getinfo($curl, CURLINFO_RESPONSE_CODE), json_decode($response, true)];
}

$failures = 0;
function check(string $name, mixed $expected, mixed $actual): void
{
    global $failures;
    $ok = $expected === $actual;
    $failures += $ok ? 0 : 1;
    echo ($ok ? 'PASS ' : 'FAIL ') . $name . ($ok ? '' : ' - expected ' . json_encode($expected) . ', got ' . json_encode($actual)) . "\n";
}

[$signingKey, $certificate] = new_key();
[$otherKey] = new_key();
file_put_contents('/certs/firebase_certs.json', json_encode(['expires' => time() + 3600, 'certificates' => ['test' => $certificate]]));

$student = token('student');
$other = token('other');
$admin = token('admin');
$db = new PDO('mysql:host=db;dbname=campusmate;charset=utf8mb4', getenv('DB_USER'), getenv('DB_PASSWORD'));

// --- Authentication
$list = '/records/list.php';
check('no token', 401, call('GET', $list, null)[0]);
check('garbage token', 401, call('GET', $list, 'a.b.c')[0]);
check('expired token', 401, call('GET', $list, token('student', ['exp' => time() - 120]))[0]);
check('token for another project', 401, call('GET', $list, token('student', ['aud' => 'other']))[0]);
check('wrong issuer', 401, call('GET', $list, token('student', ['iss' => 'https://evil.example']))[0]);
check('empty subject', 401, call('GET', $list, token(''))[0]);
check('signed with another key', 401, call('GET', $list, token('student', [], $otherKey))[0]);
check('alg none', 401, call('GET', $list, token('student', [], null, ['alg' => 'none']))[0]);
check('unknown key id', 401, call('GET', $list, token('student', [], null, ['kid' => 'nope']))[0]);
[$head, , $sig] = explode('.', $student);
$forged = json_decode(base64_decode(strtr(explode('.', $student)[1], '-_', '+/')), true);
$forged['sub'] = 'admin';
check('changed claims', 401, call('GET', $list, "$head." . b64(json_encode($forged)) . ".$sig")[0]);

// --- Profile
[$code, $body] = call('GET', '/users/me.php', $student);
check('profile is created on first use', [200, 'Student', 'student@example.com', 'student'],
    [$code, $body['user']['display_name'], $body['user']['email'], $body['user']['role']]);
check('role cannot be set by the client', 'student',
    call('PATCH', '/users/me.php', $student, ['display_name' => 'Siti', 'role' => 'admin'])[1]['user']['role']);
check('name is saved', 'Siti', call('GET', '/users/me.php', $student)[1]['user']['display_name']);
check('empty name', 422, call('PATCH', '/users/me.php', $student, ['display_name' => '  '])[0]);
call('GET', '/users/me.php', $admin);
$db->exec("UPDATE Users SET role = 'admin' WHERE authentication_uid = 'admin'");

// --- Create
$valid = ['title' => 'Water leak 💧', 'description' => "It's \"wet\"; DROP TABLE Users;--", 'category' => 'Campus Issues',
    'location_name' => 'Block C', 'latitude' => 3.0738, 'longitude' => 101.5183];
[$code, $body] = call('POST', '/records/create.php', $student, $valid + ['user_id' => 1, 'status' => 'Resolved', 'timestamp' => '2000-01-01']);
$record = $body['record'];
$id = $record['record_id'];
check('create', 201, $code);
check('text is stored unchanged', [$valid['title'], $valid['description']], [$record['title'], $record['description']]);
check('coordinates are stored', [3.0738, 101.5183], [$record['latitude'], $record['longitude']]);
check('client cannot choose owner or status', ['New', 'Siti', true], [$record['status'], $record['created_by'], $record['is_owner']]);
check('server sets the time', true, abs(strtotime($record['timestamp']) - time()) < 60);
foreach (['title' => ' ', 'description' => null, 'category' => 'Parties', 'location_name' => '', 'latitude' => 91, 'longitude' => '101'] as $field => $bad) {
    [$code, $body] = call('POST', '/records/create.php', $student, [$field => $bad] + $valid);
    check("create rejects bad $field", [422, [$field]], [$code, array_keys($body['fields'] ?? [])]);
}
check('title too long', 422, call('POST', '/records/create.php', $student, ['title' => str_repeat('a', 101)] + $valid)[0]);
check('body is not JSON', 400, call('POST', '/records/create.php', $student, 'hello')[0]);
check('create needs sign-in', 401, call('POST', '/records/create.php', null, $valid)[0]);
check('create needs POST', 405, call('GET', '/records/create.php', $student)[0]);

// --- Read
check('sample data and new record are listed', 5, count(call('GET', $list, $other)[1]['records']));
check('filter by category and status', ['Water leak 💧', 'Broken light'],
    array_column(call('GET', "$list?category=Campus%20Issues&status=New", $other)[1]['records'], 'title'));
check('my records', [1, 0], [count(call('GET', "$list?mine=1", $student)[1]['records']), count(call('GET', "$list?mine=1", $other)[1]['records'])]);
check('unknown filter', 422, call('GET', "$list?status=Lost", $student)[0]);
[$code, $body] = call('GET', "/records/detail.php?id=$id", $other);
check('detail for another student', [200, false], [$code, $body['record']['is_owner']]);
check('only admins are offered status changes', [false, true], [$body['record']['can_update_status'], call('GET', "/records/detail.php?id=$id", $admin)[1]['record']['can_update_status']]);
check('no email or account id is exposed', [], array_intersect(array_keys($body['record']), ['email', 'user_id', 'authentication_uid']));
check('missing record', 404, call('GET', '/records/detail.php?id=99999', $student)[0]);
check('bad id', 400, call('GET', '/records/detail.php?id=abc', $student)[0]);

// --- Edit and delete
$manage = "/records/manage.php?id=$id";
check('other student cannot edit', 403, call('PATCH', $manage, $other, ['title' => 'x'])[0]);
check('other student cannot delete', 403, call('DELETE', $manage, $other)[0]);
check('admin cannot edit the content', 403, call('PATCH', $manage, $admin, ['title' => 'x'])[0]);
check('owner edits, status is ignored', [200, 'Leak', 'New'], (function () use ($manage, $student) {
    [$code, $body] = call('PATCH', $manage, $student, ['title' => 'Leak', 'status' => 'Resolved', 'user_id' => 1]);
    return [$code, $body['record']['title'], $body['record']['status']];
})());
check('owner edit is validated', 422, call('PATCH', $manage, $student, ['latitude' => 200])[0]);
check('empty edit', 422, call('PATCH', $manage, $student, ['user_id' => 1])[0]);

// --- Status
$status = '/records/update-status.php';
check('student cannot change status', 403, call('POST', $status, $student, ['record_id' => $id, 'status' => 'Verified'])[0]);
check('admin changes status', [200, 'Verified'], (function () use ($status, $admin, $id) {
    [$code, $body] = call('POST', $status, $admin, ['record_id' => $id, 'status' => 'Verified']);
    return [$code, $body['record']['status']];
})());
check('unknown status', 422, call('POST', $status, $admin, ['record_id' => $id, 'status' => 'Lost'])[0]);
check('status of missing record', 404, call('POST', $status, $admin, ['record_id' => 99999, 'status' => 'New'])[0]);

check('owner deletes', 200, call('DELETE', $manage, $student)[0]);
check('deleted record is gone', 404, call('GET', "/records/detail.php?id=$id", $student)[0]);

echo $failures ? "\n$failures FAILED\n" : "\nAll passed\n";
exit($failures ? 1 : 0);
