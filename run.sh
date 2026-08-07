#!/usr/bin/env bash
#
# Builds and runs the Library Management System.
#
# The project has zero external dependencies — it uses java.util.logging from
# the JDK — so plain javac is all that is needed. Maven is optional (see pom.xml).
#
set -euo pipefail

cd "$(dirname "$0")"

SRC_DIR="src/main/java"
OUT_DIR="out"
MAIN_CLASS="com.library.Main"

echo "==> Compiling..."
rm -rf "$OUT_DIR"
mkdir -p "$OUT_DIR"

# -serial is disabled deliberately: the exception classes inherit Serializable
# from Throwable but are never serialised, so serialVersionUID would be noise.
find "$SRC_DIR" -name '*.java' -print0 \
  | xargs -0 javac -d "$OUT_DIR" -Xlint:all,-serial

echo "==> Running $MAIN_CLASS"
echo
java -cp "$OUT_DIR" "$MAIN_CLASS"
