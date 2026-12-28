<?php
declare(strict_types=1);

require __DIR__ . '/firebase_token.php';
require __DIR__ . '/records.php';

ini_set('display_errors', '0');
header('Content-Type: application/json; charset=utf-8');
header('Cache-Control: no-store');

/** An error whose message is safe to show to the app user. */
final class ApiError extends Exception
{
    public function __construct(public readonly int $httpStatus, string $message, public readonly array $fields = [])
    {
        parent::__construct($message);
    }
}

set_exception_handler(function (Throwable $e): void {
    if ($e instanceof ApiError) {
        $body = ['error' => $e->getMessage()];
        if ($e->fields) {
            $body['fields'] = $e->fields;
        }
        respond($body, $e->httpStatus);
    }
    error_log((string) $e);
    respond(['error' => 'Server error. Please try again.'], 500);
});

function respond(array $body, int $status = 200): never
{
    http_response_code($status);
    echo json_encode($body, JSON_UNESCAPED_UNICODE | JSON_UNESCAPED_SLASHES | JSON_INVALID_UTF8_SUBSTITUTE);
    exit;
}

function config(string $key): string
{
    static $file = null;
    $file ??= is_file(__DIR__ . '/../config.php') ? require __DIR__ . '/../config.php' : [];
    $value = $file[$key] ?? getenv($key);
    if ($value === false) {
        throw new RuntimeException("Missing configuration: $key");
    }
    return (string) $value;
}

function db(): PDO
{
    static $pdo = null;
    return $pdo ??= new PDO(
        'mysql:host=' . config('DB_HOST') . ';dbname=' . config('DB_NAME') . ';charset=utf8mb4',
        config('DB_USER'),
        config('DB_PASSWORD'),
        [
            PDO::ATTR_ERRMODE => PDO::ERRMODE_EXCEPTION,
            PDO::ATTR_DEFAULT_FETCH_MODE => PDO::FETCH_ASSOC,
            PDO::ATTR_EMULATE_PREPARES => false,
            PDO::MYSQL_ATTR_INIT_COMMAND => "SET time_zone = '+00:00'",
        ]
    );
}

/** Rejects any HTTP method the endpoint does not support. */
function allow_methods(string ...$methods): void
{
    if (!in_array($_SERVER['REQUEST_METHOD'], $methods, true)) {
        header('Allow: ' . implode(', ', $methods));
        throw new ApiError(405, 'Method not allowed.');
    }
}

function json_body(): array
{
    $body = json_decode((string) file_get_contents('php://input'), true);
    if (!is_array($body)) {
        throw new ApiError(400, 'The request body must be a JSON object.');
    }
    return $body;
}

/**
 * Checks the Firebase ID token and returns the matching Users row, creating it on first use.
 * The user is only ever taken from the token, never from the request body.
 */
function require_user(): array
{
    $header = $_SERVER['HTTP_AUTHORIZATION'] ?? $_SERVER['REDIRECT_HTTP_AUTHORIZATION'] ?? '';
    $claims = preg_match('/^Bearer\s+(\S+)$/i', $header, $m)
        ? verify_firebase_token($m[1], config('FIREBASE_PROJECT_ID'), firebase_certificates(...))
        : null;
    if ($claims === null) {
        throw new ApiError(401, 'Please sign in again.');
    }

    $find = db()->prepare('SELECT * FROM Users WHERE authentication_uid = ?');
    $find->execute([$claims['sub']]);
    $user = $find->fetch();
    if ($user) {
        return $user;
    }

    $email = (string) ($claims['email'] ?? '');
    $name = trim((string) ($claims['name'] ?? '')) ?: (strstr($email, '@', true) ?: 'Student');
    db()->prepare('INSERT IGNORE INTO Users (authentication_uid, display_name, email) VALUES (?, ?, ?)')
        ->execute([$claims['sub'], mb_substr($name, 0, 80), mb_substr($email, 0, 255)]);
    $find->execute([$claims['sub']]);
    return $find->fetch();
}

function require_admin(): array
{
    $user = require_user();
    if ($user['role'] !== 'admin') {
        throw new ApiError(403, 'Only administrators can do this.');
    }
    return $user;
}
