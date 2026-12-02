#!/usr/bin/env bash
set -euo pipefail
cd "$(dirname "$0")/.."
mkdir -p desktop/out
javac -d desktop/out desktop/src/SmartCampusAdminDesktop.java
exec java -cp desktop/out SmartCampusAdminDesktop
