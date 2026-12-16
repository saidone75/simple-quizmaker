@echo off
setlocal
if "%~1"=="" if "%~2"=="" goto help
set "COMMAND=%~1"
set "MODE=%~2"
if not "%~3"=="" goto usage
if not "%MODE%"=="" (
    if not "%MODE%"=="noqm" goto usage
    if not "%COMMAND%"=="start" if not "%COMMAND%"=="build_start" goto usage
)

pushd "%~dp0" || exit /b 1
set "COMPOSE=docker compose -f docker/docker-compose.postgres.yml"

if "%COMMAND%"=="noqm" goto db_only
if "%COMMAND%"=="build" goto build
if "%COMMAND%"=="build_start" goto build_start
if "%COMMAND%"=="start" goto start
if "%COMMAND%"=="on" goto on
if "%COMMAND%"=="off" goto off
if "%COMMAND%"=="stop" goto stop
if "%COMMAND%"=="purge" goto purge
if "%COMMAND%"=="tail" goto tail
if "%COMMAND%"=="logs" goto tail
popd
goto usage

:build
%COMPOSE% build quizmaker
goto finish

:build_start
%COMPOSE% down
if errorlevel 1 goto finish
goto start

:start
call :up
if errorlevel 1 goto finish
goto tail

:db_only
set "MODE=noqm"

call :up
goto finish

:on
%COMPOSE% up --build -d --no-deps quizmaker
goto finish

:off
%COMPOSE% stop quizmaker
goto finish

:stop
%COMPOSE% down --remove-orphans
goto finish

:purge
%COMPOSE% down --volumes
goto finish

:tail
%COMPOSE% logs -f
goto finish

:up
if "%MODE%"=="noqm" goto postgres
%COMPOSE% up --build -d
exit /b %errorlevel%

:postgres
%COMPOSE% stop quizmaker
if errorlevel 1 exit /b %errorlevel%
%COMPOSE% up -d --wait postgres
exit /b %errorlevel%

:finish
set "RESULT=%ERRORLEVEL%"
popd
endlocal & exit /b %RESULT%

:help
call :print_usage
exit /b 0

:usage
call :print_usage 1>&2
exit /b 2

:print_usage
echo Usage: %~nx0 {build^|build_start^|start^|stop^|purge^|tail^|on^|off} [noqm]
exit /b 0
