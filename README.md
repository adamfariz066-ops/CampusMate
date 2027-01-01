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
6. XAMPP uses a different address from Docker, so change these in step 3:
   - **USB cable:** set `campusmate.apiUrl=http://localhost:8088/campusmate/public/` and end the command with
     `reverse tcp:8088 tcp:80`.
   - **Wi-Fi:** `campusmate.apiUrl=http://192.168.1.20/campusmate/public/`, with your computer's own address.
   - **Emulator:** `campusmate.apiUrl=http://10.0.2.2/campusmate/public/`.

To check the server, open <http://localhost:8088/records/list.php> (Docker) or
<http://localhost/campusmate/public/records/list.php> (XAMPP) in a browser. It should show
`{"error":"Please sign in again."}`.

## 3. Run the app

Start the server first (step 2), and run every command from the project folder.

### On an Android phone with a USB cable (recommended)

The phone needs Android 7 or newer, and internet access for sign-in and the map.

1. On the phone, open **Settings → About phone** and tap **Build number** 7 times. Then turn on **USB debugging** in
   **Developer options**, plug the phone into the computer and tap **Allow**.
2. Add this line to `local.properties`. Each computer has its own copy of this file, and it is not shared through Git.

   ```properties
   campusmate.apiUrl=http://localhost:8088/
   ```

3. Let the phone reach the server through the cable. Repeat this whenever the phone is unplugged or restarted.

   ```powershell
   & "$env:LOCALAPPDATA\Android\Sdk\platform-tools\adb.exe" reverse tcp:8088 tcp:8088
   ```

   If it reports more than one device, close the emulator and try again.
4. Choose the phone in Android Studio and press **Run**.

### On an Android phone over Wi-Fi

Use this to walk around without a cable. Connect the phone and computer to the same network. Campus Wi-Fi often blocks
devices from reaching each other, so the phone's own hotspot is usually a better choice.

1. Find the computer's IPv4 address with `ipconfig`.
2. Put it in `local.properties`, for example `campusmate.apiUrl=http://192.168.1.20:8088/`.
3. Allow the connection if Windows Firewall asks, then press **Run** once with the cable connected to install the app.

The address is built into the app, so run it again if the computer's address changes.

### On the emulator

Remove the `campusmate.apiUrl` line from `local.properties` if you added one, then press **Run**. With the Docker server
there is nothing else to set up. To set a fake GPS position, use the emulator's **⋮ → Location** menu.

### If something goes wrong

- **"Check your connection and try again"**: the server is not running, or the USB command in step 3 needs repeating.
- **"The server has no internet connection"**: the computer running the server must be online too, because it checks each
  sign-in with Google. Connect it to Wi-Fi or a hotspot, then tap **Retry**.
- Plain `http://` works only in debug builds. A release build needs an `https://` server.
- The map first opens at `CAMPUS_CENTRE` in `MapViews.kt`. Change it to your own campus.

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
