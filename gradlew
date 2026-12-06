#!/usr/bin/env sh
# Lightweight bootstrap wrapper. CI provisions Gradle with gradle/actions/setup-gradle.
set -eu
GRADLE_VERSION="9.6.0"
if command -v gradle >/dev/null 2>&1; then
  exec gradle "$@"
fi
GRADLE_USER_HOME="${GRADLE_USER_HOME:-$HOME/.gradle}"
INSTALL_DIR="$GRADLE_USER_HOME/mindnest-gradle/gradle-$GRADLE_VERSION"
if [ ! -x "$INSTALL_DIR/bin/gradle" ]; then
  mkdir -p "$GRADLE_USER_HOME/mindnest-gradle"
  ARCHIVE="$GRADLE_USER_HOME/mindnest-gradle/gradle-$GRADLE_VERSION-bin.zip"
  if command -v curl >/dev/null 2>&1; then
    curl -fL --retry 3 "https://services.gradle.org/distributions/gradle-$GRADLE_VERSION-bin.zip" -o "$ARCHIVE"
  elif command -v wget >/dev/null 2>&1; then
    wget -O "$ARCHIVE" "https://services.gradle.org/distributions/gradle-$GRADLE_VERSION-bin.zip"
  else
    echo "Gradle is missing and neither curl nor wget is available." >&2; exit 1
  fi
  unzip -q -o "$ARCHIVE" -d "$GRADLE_USER_HOME/mindnest-gradle"
fi
exec "$INSTALL_DIR/bin/gradle" "$@"
