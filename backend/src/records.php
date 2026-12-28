<?php
declare(strict_types=1);

const CATEGORIES = ['Study Spaces', 'Campus Facilities', 'Campus Issues'];
const STATUSES = ['New', 'Verified', 'Resolved'];

const RECORD_SELECT = 'SELECT r.*, u.display_name FROM Campus_records r JOIN Users u ON u.user_id = r.user_id';

/**
 * Checks the record fields sent by the app. Unknown fields (user_id, status, timestamp...) are ignored,
 * so a client can never change them here.
 *
 * @param bool $partial true for PATCH, where only the fields being changed are sent
 */
function validate_record(array $input, bool $partial = false): array
{
    $clean = [];
    $errors = [];

    foreach (['title' => 100, 'description' => 1000, 'location_name' => 255] as $field => $max) {
        if ($partial && !array_key_exists($field, $input)) {
            continue;
        }
        $value = is_string($input[$field] ?? null) ? trim($input[$field]) : '';
        if ($value === '') {
            $errors[$field] = 'This field is required.';
        } elseif (mb_strlen($value) > $max) {
            $errors[$field] = "Use $max characters or fewer.";
        }
        $clean[$field] = $value;
    }

    if (!$partial || array_key_exists('category', $input)) {
        $clean['category'] = $input['category'] ?? null;
        if (!in_array($clean['category'], CATEGORIES, true)) {
            $errors['category'] = 'Choose one of: ' . implode(', ', CATEGORIES) . '.';
        }
    }

    foreach (['latitude' => 90, 'longitude' => 180] as $field => $limit) {
        if ($partial && !array_key_exists($field, $input)) {
            continue;
        }
        $value = $input[$field] ?? null;
        if ((!is_int($value) && !is_float($value)) || abs($value) > $limit) {
            $errors[$field] = "Must be a number from -$limit to $limit.";
        }
        $clean[$field] = $value;
    }

    if ($errors) {
        throw new ApiError(422, 'Please check the highlighted fields.', $errors);
    }
    return $clean;
}

function record_id_from_query(): int
{
    $id = filter_var($_GET['id'] ?? null, FILTER_VALIDATE_INT, ['options' => ['min_range' => 1]]);
    if ($id === false) {
        throw new ApiError(400, 'A valid record id is required.');
    }
    return $id;
}

function find_record(int $id): array
{
    $query = db()->prepare(RECORD_SELECT . ' WHERE r.record_id = ?');
    $query->execute([$id]);
    return $query->fetch() ?: throw new ApiError(404, 'This record no longer exists.');
}

/** The JSON shape sent to the app. It names the author but never exposes their email or account ID. */
function record_json(array $row, array $viewer): array
{
    return [
        'record_id' => (int) $row['record_id'],
        'title' => $row['title'],
        'description' => $row['description'],
        'category' => $row['category'],
        'status' => $row['status'],
        'location_name' => $row['location_name'],
        'latitude' => (float) $row['latitude'],
        'longitude' => (float) $row['longitude'],
        'timestamp' => str_replace(' ', 'T', $row['timestamp']) . 'Z',
        'created_by' => $row['display_name'],
        'is_owner' => (int) $row['user_id'] === (int) $viewer['user_id'],
        'can_update_status' => $viewer['role'] === 'admin',
    ];
}
