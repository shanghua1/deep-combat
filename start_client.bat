@echo off
cd /d "%~dp0"
echo Starting Deep Combat (NeoForge 1.21.1) dev client...
call gradlew.bat runClient --no-daemon -x createMinecraftArtifacts
pause
