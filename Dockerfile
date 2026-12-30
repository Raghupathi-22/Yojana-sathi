# Single "api" service: Spring Boot backend + Python AI service in one container (e.g. one Railway service).
# The backend listens on $PORT (public); the AI service listens on 127.0.0.1:8000 (internal only).
# Build from the repository root:  docker build -t yojanasathi-api .

# Build the backend jar
FROM maven:3.9-eclipse-temurin-21 AS build
WORKDIR /src
COPY backend/pom.xml .
RUN mvn -q -B dependency:go-offline
COPY backend/src ./src
RUN mvn -q -B package -DskipTests

# Runtime: Java 21 JRE + Python 3 (Ubuntu base)
FROM eclipse-temurin:21-jre
RUN apt-get update \
    && apt-get install -y --no-install-recommends python3 python3-venv \
    && rm -rf /var/lib/apt/lists/*

WORKDIR /app
COPY ai-service/requirements.txt /tmp/requirements.txt
RUN python3 -m venv /opt/ai-venv \
    && grep -v '^pytest' /tmp/requirements.txt > /tmp/requirements-prod.txt \
    && /opt/ai-venv/bin/pip install --no-cache-dir -r /tmp/requirements-prod.txt \
    && rm /tmp/requirements*.txt

COPY ai-service/app ./ai-service/app
COPY --from=build /src/target/yojana-sathi-backend-1.0.0.jar ./app.jar
COPY start.sh ./start.sh
RUN sed -i 's/\r$//' ./start.sh && chmod +x ./start.sh \
    && useradd --system --uid 10001 app

ENV AI_SERVICE_URL=http://127.0.0.1:8000
USER app
EXPOSE 8080
CMD ["/app/start.sh"]
