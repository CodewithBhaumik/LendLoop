#!/usr/bin/env sh
# LendLoop launcher (macOS / Linux): builds on first run, then starts the app.
cd "$(dirname "$0")" || exit 1
if [ ! -f target/LendLoop.jar ]; then
  echo "Building LendLoop for the first time, please wait..."
  ./mvnw -q -DskipTests package || exit 1
fi
exec java -jar target/LendLoop.jar
