# Outliers

A mentorship workspace for mentees and mentors: tasks, goals, progress and conversation in one place.

**Stack:** React + Vite · Spring Boot 4.2 (Java 27, Gradle 9) · PostgreSQL 19 · Gmail SMTP

## Features

- **Roles**: mentee and mentor
- **People**: a directory of everyone. Anyone can send a connection request to anyone, mentor or mentee
- **Posts**: several photos (grid and full-screen viewer), videos, files and links in one post. Visible to everyone, to my connections, to one of my groups, to selected people, or only to me. Edit or delete your posts, like, comment, edit or delete your comments, and reply to comments
- **Mentor posts**: shown in a gold frame so they stand out in the feed
- **Milestones**: achieving a goal or receiving an achievement automatically posts a celebration card to the feed
- **Groups**: mentors sort their mentees into groups, filter the Mentees page by group, assign tasks to a whole group and post to a group
- **Tasks**: mentors assign a task to one mentee, a group, several or all mentees. Mentees submit their work with a message, links (Google Drive, GitHub, Figma…) and files, including videos. Mentors review it, approve it or ask for changes, and the whole review history stays on the task
- **Events**: challenges like “Improve your LinkedIn profile”, created by a mentor for their mentees or by a mentee for themselves and connected mentees. One-time steps and daily habits earn XP, a daily update earns XP once a day, and every day with activity grows the streak. Each event has a leaderboard, levels, a start from a LinkedIn template, email reminders, and an achievement when a mentee finishes every one-time step. The mentor of a mentee who created an event can manage it. An AI coach is shown as coming soon
- **Reminders**: mentors email a reminder with a personal message to one mentee or to everyone who has the task, plus a daily digest of due tasks and active events
- **Track**: goals with progress, achievements awarded by mentors, a weekly chart and an activity timeline
- **Messages**: one-to-one chat between connected people
- **Profile**: photo, cover image, headline, bio, location, and LinkedIn / GitHub / Instagram / website links
- **Account**: email verification with a one-time code (verified badge), forgot password with an emailed code, password change with a strength meter, account deletion
- **Languages**: English, Russian and Azerbaijani (interface and emails)
- **Themes**: light, dark and system

## Run locally

You need Docker, Java 27 and Node 18+.

**1. Database**

```bash
docker compose up -d
```

The data is kept in the `pgdata19` Docker volume.

**2. Backend** (http://localhost:8080)

```bash
cd backend
./gradlew bootRun
```

On Windows: `.\gradlew.bat bootRun`

**3. Frontend** (http://localhost:3000)

```bash
cd frontend
npm install
npm run dev
```

Open http://localhost:3000. To try it on a phone, open `http://<your-computer-ip>:3000` on the same Wi-Fi.

## Email

Emails go out through Gmail SMTP. The Gmail address and an App Password are read from two environment variables, so they never end up in the repository:

| Variable | Value |
|---|---|
| `MAIL_USERNAME` | your Gmail address |
| `MAIL_APP_PASSWORD` | a 16-character App Password |

To create the App Password: Google Account → Security → 2-Step Verification → App passwords.

```bash
MAIL_USERNAME=you@gmail.com MAIL_APP_PASSWORD=abcdabcdabcdabcd ./gradlew bootRun
```

On Windows PowerShell:

```powershell
$env:MAIL_USERNAME="you@gmail.com"; $env:MAIL_APP_PASSWORD="abcdabcdabcdabcd"; .\gradlew.bat bootRun
```

In IntelliJ IDEA, add them under *Run → Edit Configurations → Environment variables*.

Without them everything still works, and emails (including verification and password reset codes) are written to the backend log instead.

At startup the backend logs which account it sends as and how long the app password is (it should be 16 letters; spaces are removed automatically). If sending fails, the log shows Gmail's exact reason. To see the whole conversation with Gmail, also set `MAIL_DEBUG=true` (the password is never printed).

## Configuration

Everything else lives in [`backend/src/main/resources/application.yml`](backend/src/main/resources/application.yml): database connection, the app URL used in emails, the time of the daily reminder digest and of the daily cleanup of unused files. The database settings match [`docker-compose.yml`](docker-compose.yml).

## Project structure

```
outliers/
├── docker-compose.yml      PostgreSQL for local development
├── backend/                Spring Boot API (Gradle)
│   ├── Dockerfile          image of the API
│   └── src/main/
│       ├── java/com/outliers/
│       │   ├── config/         typed application settings
│       │   ├── controller/     REST controllers, each returning ResponseEntity
│       │   ├── dto/            request and response records
│       │   ├── handler/        global exception handler and custom exceptions
│       │   ├── model/          JPA entities
│       │   ├── repository/     Spring Data repositories and file storage
│       │   ├── security/       JWT authentication and security configuration
│       │   ├── service/        business logic
│       │   └── util/           constants, enums and small helpers
│       └── resources/i18n/     email texts in English, Russian and Azerbaijani
└── frontend/               React + Vite
    └── src/
        ├── pages/          landing, auth, forgot password, feed, tasks, track, messages, people, profile, settings
        ├── components/     app shell, modal / bottom sheet, composer, post card, comments, media gallery, shared UI
        ├── locales/        en, ru, az
        └── styles.css      design tokens and the liquid glass look
```

## API

All endpoints live under `/api` and take JSON with `Authorization: Bearer <token>`. Creating something returns `201`, deleting returns `204`, and errors return `{"message": "<code>"}` with a matching status.

| Area | Endpoints |
|---|---|
| Auth | `POST /auth/register`, `POST /auth/login`, `POST /auth/forgot`, `POST /auth/reset` |
| Me | `GET` / `PUT /me`, `POST` / `DELETE /me/avatar`, `POST` / `DELETE /me/cover`, `PUT /me/password`, `GET /me/summary`, `POST /me/verification`, `POST /me/verification/confirm`, `POST /me/delete` |
| People | `GET /users?role=&q=`, `GET /users/{id}`, `GET` / `POST /connections`, `POST /connections/{id}/accept`, `DELETE /connections/{id}` |
| Posts | `GET` / `POST /posts`, `PUT` / `DELETE /posts/{id}`, `POST /posts/{id}/like`, `GET` / `POST /posts/{id}/comments`, `PUT` / `DELETE /posts/{id}/comments/{commentId}` |
| Groups | `GET` / `POST /groups`, `PUT` / `DELETE /groups/{id}` |
| Tasks | `GET` / `POST /tasks`, `PUT` / `DELETE /tasks/{id}`, `PATCH /tasks/{id}/status`, `POST /tasks/{id}/submit`, `POST /tasks/{id}/review`, `POST /tasks/{id}/remind` |
| Events | `GET` / `POST /events`, `GET` / `PUT` / `DELETE /events/{id}`, `POST /events/{id}/steps/{stepId}/toggle`, `POST /events/{id}/remind`, `GET` / `POST /events/{id}/updates?before=`, `DELETE /events/{id}/updates/{updateId}` |
| Track | `GET` / `POST /goals`, `PUT` / `DELETE /goals/{id}`, `PATCH /goals/{id}/status`, `GET` / `POST /achievements`, `GET /track`, `GET /track/mentees` |
| Chat | `GET /chat`, `GET` / `POST /chat/{userId}` |
| Files | `POST /uploads/file` (images, documents and archives up to 20 MB, videos up to 100 MB), `GET /files/{id}` |

The database schema is created and updated automatically on startup. Uploaded files are stored in the database too (in 1 MB pieces), so nothing is written to disk. Files that are no longer used anywhere are removed once a day.
