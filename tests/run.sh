#!/bin/sh
# Pruebas de la lógica en la PC (solo hace falta un JDK).
set -e
cd "$(dirname "$0")/.."
out=$(mktemp -d)
javac -d "$out" app/src/main/java/app/pokelauncher/android/core/*.java tests/CoreTest.java
java -cp "$out" CoreTest
