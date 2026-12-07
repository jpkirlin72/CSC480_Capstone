@echo off
setlocal
pushd "%~dp0.." || exit /b 1
if not exist ".env" (
  echo Copy .env.example to .env and set DELI_DB_PASSWORD first.
  popd
  exit /b 1
)
where docker.exe >nul 2>&1
if errorlevel 1 (
  echo Docker CLI is unavailable. Install and start Docker Desktop, then reopen the terminal.
  popd
  exit /b 1
)
set "DELI_DB_PASSWORD="
docker compose --env-file .env up -d --wait postgres
if errorlevel 1 (
  popd
  exit /b 1
)
docker compose --env-file .env ps postgres
set "result=%errorlevel%"
popd
exit /b %result%
