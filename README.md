# CampusMate

Android app that helps students find study spaces and campus facilities, and report campus issues, on a shared map.
Group CS2703B2, ICT602.

| Part | Technology | Folder |
| --- | --- | --- |
| Android app | Kotlin, XML views, osmdroid (OpenStreetMap) | `app/` |
| API | PHP 8.1+ (JSON) | `backend/public/` |
| Database | MySQL 8 | `backend/sql/` |
| Accounts | Firebase Authentication | |

## 1. Turn on Firebase sign-in

In the [Firebase console](https://console.firebase.google.com), open the project, then **Authentication → Sign-in method**,
and enable **Email/Password** and **Google**.

Google sign-in also needs the SHA-1 of every computer that builds the app: run `.\gradlew signingReport`, add the SHA-1 under
**Project settings → Your apps**, then download the new `google-services.json` into `app/`.

## 2. Start the server

**With Docker Desktop** (easiest):

```powershell
docker compose -f backend/docker-compose.yml up -d --build
```

The API runs at `http://localhost:8088/`. The database is created with four fictional sample records.
`docker compose -f backend/docker-compose.yml down` stops it and keeps the data; add `-v` to erase the data too.

**With XAMPP** instead (PHP 8.1 or newer):

1. Copy the `backend` folder to `C:\xampp\htdocs\campusmate`.
2. In phpMyAdmin, create a database called `campusmate`, then import `sql/schema.sql` and `sql/sample_data.sql`.
3. Copy `config.example.php` to `config.php` and check the values.
4. Create an empty folder called `cache` next to it.
5. Make sure `extension=openssl` is enabled in `php.ini`.
6. Set the app's address (next step) to `http://10.0.2.2/campusmate/public/`.

Opening `/records/list.php` in a browser should show `{"error":"Please sign in again."}`. That means the server works.

## 3. Run the app

Open the project in Android Studio and press Run. On the **emulator** it finds the Docker server without any setup.

For a **real phone**, connect the phone and computer to the same Wi-Fi, find the computer's IPv4 address with `ipconfig`,
add this line to `local.properties`, and build again:

```properties
campusmate.apiUrl=http://192.168.1.20:8088/
```

Windows Firewall must allow the connection. Plain `http://` works only in debug builds; a release build needs an `https://` server.

The map first opens at `CAMPUS_CENTRE` in `MapViews.kt`. Change it to your own campus.

## 4. Make an administrator

Sign in to the app once with that account, so the server knows it. Then run:

```powershell
docker compose -f backend/docker-compose.yml exec db mysql -ucampusmate -pcampusmate-local campusmate -e "UPDATE Users SET role='admin' WHERE email='admin@example.com'"
```

(With XAMPP, run the `UPDATE` in phpMyAdmin.) **Review reports** appears on that account's dashboard. The app itself can never change a role.

## API

Every request needs the header `Authorization: Bearer <Firebase ID token>`.

| Action | Request | Who |
| --- | --- | --- |
| Add record | `POST /records/create.php` | Signed-in users |
| List records | `GET /records/list.php?category=&status=&mine=1` (all optional) | Signed-in users |
| View record | `GET /records/detail.php?id=1` | Signed-in users |
| Edit or delete | `PATCH` or `DELETE /records/manage.php?id=1` | Record owner |
| Update status | `POST /records/update-status.php` | Administrators |
| Own profile | `GET` or `PATCH /users/me.php` | Signed-in users |

Errors look like `{"error": "message", "fields": {"title": "message"}}`.

## Tests

```powershell
.\gradlew testDebugUnitTest
```

API tests, using a separate throwaway database with a student and an administrator:

```powershell
docker compose -p campusmate-test -f backend/docker-compose.yml -f backend/docker-compose.test.yml up --build --abort-on-container-exit --exit-code-from tests
```

```powershell
docker compose -p campusmate-test -f backend/docker-compose.yml -f backend/docker-compose.test.yml down -v
```
