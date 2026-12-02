FROM eclipse-temurin:17-jdk-jammy
WORKDIR /app

COPY src /app/src
COPY backend/lib/zxing-core-3.5.3.jar /app/backend/lib/zxing-core-3.5.3.jar
COPY web /app/web
COPY models /app/models

RUN apt-get update && apt-get install -y --no-install-recommends curl ca-certificates libgomp1 \
    && curl -fsSL -o /app/backend/lib/opencv-4.9.0-0.jar \
       https://repo1.maven.org/maven2/org/openpnp/opencv/4.9.0-0/opencv-4.9.0-0.jar \
    && rm -rf /var/lib/apt/lists/* \
    && mkdir -p /app/out /app/data/notes \
    && javac --release 17 -cp "/app/backend/lib/*" -d /app/out \
       src/SmartCampusServer.java src/GateModule.java \
       src/main/java/com/smartcampus/model/*.java \
       src/main/java/com/smartcampus/service/*.java \
       src/main/java/com/smartcampus/navigation/*.java \
    && jar --create --file /app/SmartCampusBackend.jar --main-class SmartCampusServer -C /app/out . \
    && rm -rf /app/out

ENV PORT=8080
ENV SMARTCAMPUS_DATA_DIR=/app/data
EXPOSE 8080
CMD ["sh", "-c", "java --add-modules jdk.httpserver -cp SmartCampusBackend.jar:backend/lib/* SmartCampusServer ${PORT}"]
