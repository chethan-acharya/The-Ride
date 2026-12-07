@echo off
setlocal
if not exist out mkdir out
javac -encoding UTF-8 -d out src\main\java\com\ride\exception\*.java src\main\java\com\ride\vehicle\*.java src\main\java\com\ride\trip\*.java src\main\java\com\ride\matching\*.java src\main\java\com\ride\app\*.java
if %errorlevel% neq 0 exit /b %errorlevel%
echo Starting The Ride Web Server on http://localhost:8080 ...
java -cp out com.ride.app.CampusRideWebServer 8080
