@echo off
cd /d "%~dp0backend"
echo Starting StayNest Backend...
.\mvnw.cmd spring-boot:run
