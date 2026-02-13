#!/usr/bin/env bash
set -euo pipefail

SCRIPT_DIR="$(cd "$(dirname "${BASH_SOURCE[0]}")" && pwd)"
cd "$SCRIPT_DIR"

mvn -q clean package
JAVA_BIN="${JAVA_HOME:-/opt/homebrew/opt/openjdk}/bin/java"
"$JAVA_BIN" -jar target/ipt-cbt-java-1.0.0.jar
