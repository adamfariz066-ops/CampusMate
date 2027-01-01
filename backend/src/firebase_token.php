<?php
declare(strict_types=1);

const FIREBASE_CERTS_URL = 'https://www.googleapis.com/robot/v1/metadata/x509/securetoken@system.gserviceaccount.com';

/**
 * Verifies a Firebase ID token following
 * https://firebase.google.com/docs/auth/admin/verify-id-tokens#verify_id_tokens_using_a_third-party_jwt_library
 *
 * @param callable(): array<string, string> $certificates returns key ID => PEM certificate
 * @return array|null the token's claims, or null when the token is not valid
 */
function verify_firebase_token(string $token, string $projectId, callable $certificates): ?array
{
    $parts = explode('.', $token);
    if (count($parts) !== 3) {
        return null;
    }
    $header = json_decode(base64url_decode($parts[0]), true);
    $claims = json_decode(base64url_decode($parts[1]), true);
    if (!is_array($header) || !is_array($claims) || ($header['alg'] ?? '') !== 'RS256' || !is_string($header['kid'] ?? null)) {
        return null;
    }

    $now = time();
    $leeway = 60; // allows for small clock differences
    $valid = ($claims['aud'] ?? null) === $projectId
        && ($claims['iss'] ?? null) === "https://securetoken.google.com/$projectId"
        && is_string($claims['sub'] ?? null) && $claims['sub'] !== '' && strlen($claims['sub']) <= 128
        && is_int($claims['exp'] ?? null) && $claims['exp'] > $now - $leeway
        && is_int($claims['iat'] ?? null) && $claims['iat'] <= $now + $leeway
        && is_int($claims['auth_time'] ?? null) && $claims['auth_time'] <= $now + $leeway;
    if (!$valid) {
        return null;
    }

    $certificate = $certificates()[$header['kid']] ?? null;
    if ($certificate === null) {
        return null;
    }
    $verified = openssl_verify("$parts[0].$parts[1]", base64url_decode($parts[2]), $certificate, OPENSSL_ALGO_SHA256);
    return $verified === 1 ? $claims : null;
}

function base64url_decode(string $value): string
{
    return (string) base64_decode(strtr($value, '-_', '+/'));
}

/** Google's public certificates, cached until the expiry time Google sends with them. */
function firebase_certificates(): array
{
    $cacheFile = __DIR__ . '/../cache/firebase_certs.json';
    $cache = is_file($cacheFile) ? json_decode((string) file_get_contents($cacheFile), true) : null;
    if (is_array($cache) && $cache['expires'] > time()) {
        return $cache['certificates'];
    }

    $context = stream_context_create(['http' => ['timeout' => 10]]);
    $json = @file_get_contents(FIREBASE_CERTS_URL, false, $context);
    $certificates = $json === false ? null : json_decode($json, true);
    if (!is_array($certificates)) {
        error_log('Could not download the Firebase certificates: ' . (error_get_last()['message'] ?? 'unexpected reply'));
        throw new ApiError(503, 'The server has no internet connection. Connect it and try again.');
    }

    $maxAge = preg_match('/max-age=(\d+)/', implode("\n", $http_response_header ?? []), $m) ? (int) $m[1] : 0;
    // If the cache folder is not writable the API still works, it just downloads the certificates each time.
    @file_put_contents($cacheFile, json_encode(['expires' => time() + $maxAge, 'certificates' => $certificates]), LOCK_EX);
    return $certificates;
}
