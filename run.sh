#!/usr/bin/env bash
set -euo pipefail
cd "$(dirname "$0")"
mkdir -p out
javac --add-modules jdk.httpserver -d out \
  -cp "backend/lib/*" \
  src/SmartCampusServer.java \
  src/GateModule.java \
  src/main/java/com/smartcampus/model/*.java \
  src/main/java/com/smartcampus/service/*.java \
  src/main/java/com/smartcampus/navigation/*.java
JAVA_MAJOR=$(java -version 2>&1 | sed -n '1s/.*version "\([0-9][0-9]*\).*/\1/p')
if [[ "$JAVA_MAJOR" =~ ^[0-9]+$ ]] && [ "$JAVA_MAJOR" -ge 24 ]; then
  exec java --enable-native-access=ALL-UNNAMED --add-modules jdk.httpserver -cp "out:backend/lib/*" SmartCampusServer
fi
exec java --add-modules jdk.httpserver -cp "out:backend/lib/*" SmartCampusServer
