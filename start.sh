#!/bin/sh
# Starts the Python AI service in the background (restarted if it crashes), then the Spring Boot backend.
# The backend is the main process: when it stops, the container stops.

(
  cd /app/ai-service
  while true; do
    /opt/ai-venv/bin/uvicorn app.main:app --host 127.0.0.1 --port 8000 --log-level warning
    echo "ai-service exited with code $?; restarting in 2s" >&2
    sleep 2
  done
) &

exec java -XX:MaxRAMPercentage=75 -jar /app/app.jar
