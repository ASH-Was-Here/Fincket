#!/usr/bin/env bash
set -eu
cd "$(dirname "$0")/.."
out="$(mktemp -d)"
trap 'rm -rf "$out"' EXIT
java -m jdk.compiler/com.sun.tools.javac.Main -source 11 -target 11 -Xlint:-options -d "$out" \
  app/src/main/java/com/fincket/app/util/ReportClient.java tools/ReportClientTest.java
java -cp "$out" ReportClientTest "$out/message.txt"
node report-service/apps-script/test.cjs "${1:-report-service/apps-script/Code.gs}" "$out/message.txt"
