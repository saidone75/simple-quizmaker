@echo off
setlocal
cd /d "%~dp0"
set "COMPOSE=docker compose -f docker/docker-compose.postgres.yml"

if "%~1"=="" goto start
if /i "%~1"=="noqm" goto noqm
if /i "%~1"=="stop" goto stop
if /i "%~1"=="logs" goto logs
echo Usage: %~nx0 [noqm^|stop^|logs] >&2
exit /b 2

:start
%COMPOSE% up --build -d
exit /b %errorlevel%

:noqm
%COMPOSE% stop quizmaker
if errorlevel 1 exit /b %errorlevel%
%COMPOSE% up -d --wait postgres
exit /b %errorlevel%

:stop
%COMPOSE% down
exit /b %errorlevel%

:logs
%COMPOSE% logs -f
exit /b %errorlevel%
