#!/usr/bin/env bash
set -eu
cd "$(dirname "$0")/.."
out="$(mktemp -d)"
trap 'rm -rf "$out"' EXIT
src=app/src/main/java/com/fincket/app/util
java -m jdk.compiler/com.sun.tools.javac.Main -source 11 -target 11 -Xlint:-options -d "$out" \
    "$src"/{GoalMath,AmountParser,DateKey,FinanceMath,InstallmentPlanner,BudgetForecast,ReminderAdvice,ReminderPeriod,Settlement,DebtMath,LedgerExport,BackupCrypto,ReportClient,FinancialHealth,Analytics}.java tools/*.java
for file in tools/*Test.java; do
    echo "$(basename "$file")"
    java -cp "$out" "$(basename "$file" .java)"
done
