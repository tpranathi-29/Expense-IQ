# Deployment Checklist

## 1. Create a managed MySQL database

Create a MySQL service with a managed provider such as Aiven. This application uses MySQL; Render's free managed database is PostgreSQL and is not compatible without a database migration. Create an application database and copy the provider's host, port, database name, username, and password. Require TLS for public connections.

## 2. Prepare Cloudinary

Create a Cloudinary account and copy the cloud name, API key, and API secret. New receipt uploads use Cloudinary, so configure all three values on the backend. The application still starts without them, but receipt uploads will return a configuration error.

## 3. Deploy the backend to Render

1. Push this repository to a Git provider and create a Render **Blueprint** from it, or create a Docker web service with this repository's `Dockerfile`.
2. Keep the service in the same region as the database when possible.
3. Configure the environment variables below. Set `CORS_ALLOWED_ORIGINS` after the Vercel URL is known.
4. Confirm Render's health check path is `/actuator/health` and wait for the deployment to report healthy.

Required backend variables:

| Variable | Value |
| --- | --- |
| `DB_URL` | `jdbc:mysql://HOST:PORT/DATABASE?sslMode=REQUIRED&serverTimezone=UTC` |
| `DB_USERNAME` | Managed database username |
| `DB_PASSWORD` | Managed database password |
| `JWT_SECRET` | Random secret of at least 32 characters |
| `CORS_ALLOWED_ORIGINS` | `https://YOUR-VERCEL-DOMAIN` (comma-separated if needed) |
| `CLOUDINARY_CLOUD_NAME` | Cloudinary cloud name |
| `CLOUDINARY_API_KEY` | Cloudinary API key |
| `CLOUDINARY_API_SECRET` | Cloudinary API secret |

`PORT` is supplied by Render. Flyway applies the database migrations at startup. Do not put database credentials or API secrets in this repository.

Optional email variables (email is disabled unless `MAIL_ENABLED=true`):

| Variable | Value |
| --- | --- |
| `MAIL_ENABLED` | `true` to enable group-added and settlement notifications; otherwise `false` |
| `MAIL_HOST` | SMTP host |
| `MAIL_PORT` | SMTP port supported by the provider and Render plan |
| `MAIL_USERNAME` | SMTP username |
| `MAIL_PASSWORD` | SMTP password or provider token |
| `MAIL_FROM` | Verified sender address |
| `MAIL_SMTP_AUTH` | Usually `true` |
| `MAIL_SMTP_STARTTLS` | Usually `true` |

Render Free blocks outbound SMTP on ports 25, 465, and 587. For JavaMail notifications, use a Render plan/provider/SMTP port combination that permits outbound mail; email remains optional if you leave it disabled.

## 4. Deploy the Vite frontend to Vercel

1. Import the repository into Vercel and set **Root Directory** to `frontend`.
2. Use `npm run build` as the build command and `dist` as the output directory.
3. Add `VITE_API_URL=https://YOUR-RENDER-SERVICE.onrender.com` for Production and Preview as appropriate.
4. Deploy, copy the frontend's production domain, then set that exact HTTPS origin in Render's `CORS_ALLOWED_ORIGINS` and redeploy the backend.

Vite embeds `VITE_API_URL` at build time, so redeploy the frontend after changing it. Never place backend secrets in `VITE_*` variables.

## 5. Verify the deployment

1. Open `https://YOUR-RENDER-SERVICE.onrender.com/actuator/health`; expect `{"status":"UP"}`.
2. Open the Vercel URL, register a user, log in, add an expense, export CSV, and test a shared amount/percentage split.
3. Upload a JPG/PNG/PDF receipt and confirm it is retained after a backend redeploy. HEIC/WebP files are not supported; convert them to JPG or PNG.
4. If email is enabled, add a group member and record a settlement, then inspect the recipient inbox and Render logs.

## Free-tier availability

Render Free web services spin down after 15 minutes without inbound traffic and can take about a minute to wake on the next request. There is no supported setting that keeps a Free service continuously awake; use a paid always-on instance to avoid cold starts. Periodic pings are not a guaranteed or supported substitute. Vercel's static frontend remains available while the backend is asleep. Render Free Postgres expires after 30 days, and it is not MySQL-compatible; use a durable managed MySQL plan for this application.