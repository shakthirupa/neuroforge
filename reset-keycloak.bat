@echo off
echo Stopping containers...
docker-compose down

echo Removing Keycloak DB volume (app data is safe)...
docker volume rm practice_keycloak_postgres_data 2>nul
docker volume rm neuroforge_keycloak_postgres_data 2>nul

echo Starting fresh...
docker-compose up -d

echo.
echo Waiting 40 seconds for Keycloak to import realm...
timeout /t 40 /nobreak

echo.
echo Done! Keycloak is at http://localhost:8180
echo Login with admin / admin123
echo Your app DB is untouched.
