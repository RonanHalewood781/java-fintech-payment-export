#!/usr/bin/env sh
set -eu
cd "$(dirname "$0")"
mkdir -p out
javac -d out src/PaymentExportService.java src/PaymentExportServiceTest.java
java -cp out PaymentExportServiceTest
