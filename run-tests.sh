#!/bin/bash
# Unit test JVM untuk PingMeteor (PingEngine, AutoStartPolicy, PanelStyle, PanelGesture, SettingsSelection) (tanpa Android/emulator).
set -euo pipefail
cd "$(dirname "$0")"
if [ -d "$HOME/workspace/tools/jdk17" ]; then
  export JAVA_HOME="${JAVA_HOME:-$HOME/workspace/tools/jdk17}"
  export PATH="$JAVA_HOME/bin:$PATH"
fi
OUT="build/test"
rm -rf "$OUT"
mkdir -p "$OUT"
javac -encoding UTF-8 -d "$OUT" \
  app/src/main/java/com/fatkhur/bozz/PingEngine.java \
  app/src/main/java/com/fatkhur/bozz/AutoStartPolicy.java \
  app/src/main/java/com/fatkhur/bozz/PanelStyle.java \
  app/src/main/java/com/fatkhur/bozz/PanelGesture.java \
  app/src/main/java/com/fatkhur/bozz/SettingsSelection.java \
  tests/PingEngineTest.java \
  tests/AutoStartPolicyTest.java \
  tests/PanelStyleTest.java \
  tests/PanelGestureTest.java \
  tests/SettingsSelectionTest.java
java -cp "$OUT" PingEngineTest
java -cp "$OUT" AutoStartPolicyTest
java -cp "$OUT" PanelStyleTest
java -cp "$OUT" PanelGestureTest
java -cp "$OUT" SettingsSelectionTest
