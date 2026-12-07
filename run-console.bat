@echo off
setlocal
if not exist out mkdir out
javac -encoding UTF-8 -d out src\main\java\com\ride\exception\*.java src\main\java\com\ride\vehicle\*.java src\main\java\com\ride\trip\*.java src\main\java\com\ride\matching\*.java src\main\java\com\ride\app\*.java
if %errorlevel% neq 0 exit /b %errorlevel%
java -cp out com.ride.app.CampusRideConsoleApp
