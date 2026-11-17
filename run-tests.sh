#!/usr/bin/env bash
# Compile and run the plain-Java tests. ChatExtractorService needs the Android SDK and is
# not compiled here. Usage: ./run-tests.sh /path/to/junit-4.13.2.jar /path/to/hamcrest-core-1.3.jar
set -euo pipefail
JUNIT="${1:?junit jar}"; HAMCREST="${2:?hamcrest jar}"
OUT="$(mktemp -d)"
javac -d "$OUT" -cp "$JUNIT" MessageStore.java TargetApps.java PairingManager.java test/*.java
java -cp "$OUT:$JUNIT:$HAMCREST" org.junit.runner.JUnitCore \
  com.companionport.extractor.MessageStoreTest \
  com.companionport.extractor.TargetAppsTest \
  com.companionport.pairing.PairingManagerTest
