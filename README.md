# Kerala Compass

Kerala Compass is a shared trip planner for groups of friends, built with Java 17, Spring Boot, React, and Vite. Create a trip, get Kerala itinerary ideas, track group expenses, and see an exact-to-the-cent settle-up breakdown.

## Features

- Email/password sign-up and sign-in; passwords are stored as BCrypt hashes.
- Session tokens are held in HttpOnly cookies and are never exposed to frontend JavaScript.
- Shared-trip dashboard, expense tracking, and suggested settlements.
- Kerala travel chatbot using Gemini when `GEMINI_API_KEY` is configured, otherwise OpenAI when `OPENAI_API_KEY` is configured.
- The default Gemini model is configured in `backend/src/main/resources/application.yml`.

**Shared access is intentional:** every signed-in account can view every trip and add or remove expenses on any trip. There is no private-per-user trip data. Do not enter sensitive personal or payment information. Registration is open and does not currently verify email addresses.

Chat suggestions are estimates, not live travel information. Confirm prices, opening hours, transport schedules, and availability with official providers before booking.

## Requirements

- Java 17+ and Maven 3.9+
- Node.js 18+ and npm 9+
- A Gemini API key to use the chatbot (or an OpenAI API key)

## Run locally

1. Configure a chat provider key in PowerShell:

   ```powershell
   $env:GEMINI_API_KEY = "your-gemini-api-key"
   ```

   Or store `GEMINI_API_KEY=...` in the Git-ignored `backend/.env.gemini` file. The backend starts without an AI key, but chat requests return `503 Service Unavailable` until one is configured. Never commit API keys.

2. Start the backend with the default in-memory H2 database:

   ```powershell
   $env:SERVER_PORT = "18082"
   cd backend
   mvn spring-boot:run
   ```

   The API is at `http://localhost:18082`. H2 data is reset when the backend stops.

3. In a second terminal, start the frontend:

   ```powershell
   $env:VITE_API_PROXY_TARGET = "http://localhost:18082"
   cd frontend
   npm install
   npm run dev
   ```

   Open `http://localhost:5173`, create an account with a password of at least 12 characters, and create or open a shared trip.

For persistent local PostgreSQL storage, configure `WALLET_DB_PASSWORD`, start the included database, then run the backend with the `postgres` profile:

```powershell
$env:WALLET_DB_PASSWORD = "choose-a-local-password"
docker compose up -d
cd backend
mvn spring-boot:run "-Dspring-boot.run.profiles=postgres"
```

## Deploy to Render

The root `render.yaml` provisions a Docker web service and PostgreSQL database. The web service is on Render's free plan; the database uses the smallest persistent paid plan (currently about **$6/month**, subject to provider pricing changes). This avoids Render's free Postgres database, which expires after 30 days.

1. Push this repository to GitHub and connect it in Render using **New → Blueprint**.
2. Render will prompt for `GEMINI_API_KEY`; enter it in Render, not in this repository or chat. Alternatively, add an `OPENAI_API_KEY` environment variable in Render.
3. Deploy. The app builds the React frontend into Spring Boot and serves both frontend and API on one HTTPS origin. Render provisions the database URL and a strong JWT signing secret.
4. Share the generated `onrender.com` URL with your friends. Each friend creates an account; all accounts share the same trip data.

Render's free web service spins down after 15 minutes without traffic and can take about a minute to wake up. For a faster, always-on experience, upgrade the web service to a paid plan. Set `GEMINI_MODEL` in Render if you want to override the model in `application.yml`.

## API

All trip and chat endpoints require a signed-in session. The browser sends the HttpOnly session cookie automatically.

| Method | Endpoint | Description |
| --- | --- | --- |
| `POST` | `/api/auth/register` | Create an account and sign in |
| `POST` | `/api/auth/login` | Sign in |
| `GET` | `/api/auth/me` | Get the current account |
| `POST` | `/api/auth/logout` | Clear the session cookie |
| `GET` | `/api/health` | Deployment health check |
| `POST` | `/api/trips` | Create a shared trip |
| `GET` | `/api/trips` | List all shared trips |
| `GET` | `/api/trips/{tripId}` | Read trip details |
| `POST` | `/api/trips/{tripId}/expenses` | Add an expense |
| `GET` | `/api/trips/{tripId}/expenses` | List expenses |
| `DELETE` | `/api/trips/{tripId}/expenses/{expenseId}` | Remove an expense |
| `GET` | `/api/trips/{tripId}/summary` | Get totals, per-person balances, and suggested settlements |
| `POST` | `/api/chat` | Send chat history and trip context to the configured model |

Example trip:

```json
{
  "name": "Kerala with friends",
  "originCity": "Bengaluru",
  "startDate": "2026-12-20",
  "days": 5,
  "participants": ["Asha", "Rahul", "Sam"]
}
```

Expense categories are `TRANSPORT`, `ACCOMMODATION`, `FOOD`, `ACTIVITIES`, and `OTHER`.

## Verify changes

```powershell
cd backend
mvn test
cd ..\frontend
npm run build
```
