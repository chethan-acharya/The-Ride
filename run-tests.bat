@echo off
setlocal
if not exist out mkdir out
set JUNIT_CP=%USERPROFILE%\.m2\repository\org\junit\jupiter\junit-jupiter-api\5.11.0\junit-jupiter-api-5.11.0.jar;%USERPROFILE%\.m2\repository\org\opentest4j\opentest4j\1.3.0\opentest4j-1.3.0.jar;%USERPROFILE%\.m2\repository\org\apiguardian\apiguardian-api\1.1.2\apiguardian-api-1.1.2.jar;%USERPROFILE%\.m2\repository\org\junit\platform\junit-platform-commons\1.11.0\junit-platform-commons-1.11.0.jar
javac -encoding UTF-8 -cp "%JUNIT_CP%" -d out src\main\java\com\ride\exception\*.java src\main\java\com\ride\vehicle\*.java src\main\java\com\ride\trip\*.java src\main\java\com\ride\matching\*.java src\main\java\com\ride\app\*.java src\test\java\com\ride\*.java
if %errorlevel% neq 0 exit /b %errorlevel%
java -cp "out;%JUNIT_CP%" com.ride.TestRunner
