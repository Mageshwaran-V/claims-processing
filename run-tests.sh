#!/usr/bin/env bash
# ─────────────────────────────────────────────────────────────────
# run-tests.sh — Compile and run all COBOL-to-Java unit tests
# Usage: ./run-tests.sh [--clean] [--verbose]
# ─────────────────────────────────────────────────────────────────
set -euo pipefail

SCRIPT_DIR="$(cd "$(dirname "${BASH_SOURCE[0]}")" && pwd)"
cd "$SCRIPT_DIR"

# ── Directories ───────────────────────────────────────────────────
SRC_MAIN="src/main/java"
SRC_TEST="src/test/java"
OUT_MAIN="out"
OUT_TEST="out-test"
LIB_DIR="lib"

# ── JARs ──────────────────────────────────────────────────────────
JUNIT_JAR="$LIB_DIR/junit-4.13.2.jar"
HAMCREST_JAR="$LIB_DIR/hamcrest-2.2.jar"

# ── Test classes ──────────────────────────────────────────────────
TEST_CLASSES=(
  com.claims.service.InitializeClaimTest
  com.claims.service.ValidateClaimTest
  com.claims.service.CalculatePayableTest
  com.claims.service.DetermineStatusTest
  com.claims.service.DisplayResultsTest
  com.claims.service.MainParaTest
)

# ── Flags ─────────────────────────────────────────────────────────
CLEAN=false
VERBOSE=false
for arg in "$@"; do
  case "$arg" in
    --clean)   CLEAN=true ;;
    --verbose) VERBOSE=true ;;
    --help|-h)
      echo "Usage: $0 [--clean] [--verbose]"
      echo "  --clean    Wipe compiled output before building"
      echo "  --verbose  Show full test output (stdout from displayResults)"
      exit 0 ;;
    *) echo "Unknown option: $arg" >&2; exit 1 ;;
  esac
done

# ── Colours ───────────────────────────────────────────────────────
RED='\033[0;31m'; GREEN='\033[0;32m'; YELLOW='\033[1;33m'
CYAN='\033[0;36m'; BOLD='\033[1m'; RESET='\033[0m'

sep() { printf '%s\n' "─────────────────────────────────────────────────────────────────"; }

# ─────────────────────────────────────────────────────────────────
# 1. Pre-flight checks
# ─────────────────────────────────────────────────────────────────
echo -e "${BOLD}${CYAN}"
echo "═══════════════════════════════════════════════════════════════"
echo "   CLAIMS PROCESSING — TEST RUNNER"
echo "═══════════════════════════════════════════════════════════════"
echo -e "${RESET}"

# Java runtime
if ! command -v java &>/dev/null; then
  echo -e "${RED}ERROR: 'java' not found on PATH.${RESET}" >&2; exit 1
fi
# javac
if ! command -v javac &>/dev/null; then
  echo -e "${RED}ERROR: 'javac' not found on PATH.${RESET}" >&2; exit 1
fi

JAVA_VER=$(java -version 2>&1 | head -1)
JAVAC_VER=$(javac -version 2>&1)
echo -e "  Runtime : ${JAVA_VER}"
echo -e "  Compiler: ${JAVAC_VER}"

# JARs
for jar in "$JUNIT_JAR" "$HAMCREST_JAR"; do
  if [[ ! -f "$jar" ]]; then
    echo -e "${RED}ERROR: Missing JAR — $jar${RESET}" >&2
    echo "  Run: mkdir -p lib && \\" >&2
    echo "    wget https://repo1.maven.org/maven2/junit/junit/4.13.2/junit-4.13.2.jar -P lib && \\" >&2
    echo "    wget https://repo1.maven.org/maven2/org/hamcrest/hamcrest/2.2/hamcrest-2.2.jar -P lib" >&2
    exit 1
  fi
done

echo ""

# ─────────────────────────────────────────────────────────────────
# 2. Clean
# ─────────────────────────────────────────────────────────────────
if $CLEAN; then
  echo -e "${YELLOW}[CLEAN]${RESET} Removing compiled output..."
  rm -rf "$OUT_MAIN" "$OUT_TEST"
fi
mkdir -p "$OUT_MAIN" "$OUT_TEST"

# ─────────────────────────────────────────────────────────────────
# 3. Compile — main sources
# ─────────────────────────────────────────────────────────────────
sep
echo -e "${BOLD}[1/3] Compiling main sources...${RESET}"

MAIN_SOURCES=$(find "$SRC_MAIN" -name "*.java" | tr '\n' ' ')
# shellcheck disable=SC2086
if javac --release 17 -d "$OUT_MAIN" $MAIN_SOURCES 2>&1; then
  echo -e "  ${GREEN}OK${RESET}"
else
  echo -e "  ${RED}FAILED — fix compilation errors above.${RESET}" >&2; exit 1
fi

# ─────────────────────────────────────────────────────────────────
# 4. Compile — test sources
# ─────────────────────────────────────────────────────────────────
sep
echo -e "${BOLD}[2/3] Compiling test sources...${RESET}"

TEST_SOURCES=$(find "$SRC_TEST" -name "*.java" | tr '\n' ' ')
CP_COMPILE="$OUT_MAIN:$JUNIT_JAR:$HAMCREST_JAR"
# shellcheck disable=SC2086
if javac --release 17 -cp "$CP_COMPILE" -d "$OUT_TEST" $TEST_SOURCES 2>&1; then
  echo -e "  ${GREEN}OK${RESET}"
else
  echo -e "  ${RED}FAILED — fix test compilation errors above.${RESET}" >&2; exit 1
fi

# ─────────────────────────────────────────────────────────────────
# 5. Run tests
# ─────────────────────────────────────────────────────────────────
sep
echo -e "${BOLD}[3/3] Running tests...${RESET}"
echo ""

CP_RUN="$OUT_MAIN:$OUT_TEST:$JUNIT_JAR:$HAMCREST_JAR"

# Suppress displayResults stdout unless --verbose
if $VERBOSE; then
  RAW=$(java -cp "$CP_RUN" org.junit.runner.JUnitCore "${TEST_CLASSES[@]}" 2>&1) || true
else
  RAW=$(java -cp "$CP_RUN" org.junit.runner.JUnitCore "${TEST_CLASSES[@]}" 2>&1 \
    | grep -v "^===" \
    | grep -v "^CLAIM\|^POLICY\|^CLAIM\|^DEDUCTIBLE\|^COVERAGE\|^NET\|^PAYABLE\|^STATUS\|^ERROR" \
    ) || true
fi

echo "$RAW"
echo ""

# ─────────────────────────────────────────────────────────────────
# 6. Parse results and print summary
# ─────────────────────────────────────────────────────────────────
sep
echo -e "${BOLD}SUMMARY${RESET}"
sep

TOTAL=$(echo "$RAW" | grep -oP '(?<=\()[\d]+(?= test)' || echo "0")
FAILURES=$(echo "$RAW" | grep -oP '(?<=failures: )[\d]+' || echo "0")
ERRORS=$(echo "$RAW"   | grep -oP '(?<=errors: )[\d]+'   || echo "0")
TIME=$(echo "$RAW"     | grep -oP 'Time: [\d.]+' | head -1 || echo "Time: ?")

# Fallback: count dots for total if grep missed it
if [[ "$TOTAL" == "0" ]]; then
  TOTAL=$(echo "$RAW" | tr -cd '.' | wc -c | tr -d ' ')
fi

PASSED=$(( TOTAL - FAILURES - ERRORS ))

printf "  %-20s %s\n" "Tests run:"  "$TOTAL"
printf "  %-20s %s\n" "Passed:"     "$PASSED"
printf "  %-20s %s\n" "Failures:"   "$FAILURES"
printf "  %-20s %s\n" "Errors:"     "$ERRORS"
printf "  %-20s %s\n" "$TIME" ""

echo ""

# Paragraph-level breakdown
echo -e "${BOLD}  Paragraph coverage:${RESET}"
PARA_MAP=(
  "InitializeClaimTest:INITIALIZE-CLAIM"
  "ValidateClaimTest:VALIDATE-CLAIM"
  "CalculatePayableTest:CALCULATE-PAYABLE"
  "DetermineStatusTest:DETERMINE-STATUS"
  "DisplayResultsTest:DISPLAY-RESULTS"
  "MainParaTest:MAIN-PARA"
)
for entry in "${PARA_MAP[@]}"; do
  CLASS="${entry%%:*}"
  PARA="${entry##*:}"
  COUNT=$(echo "$RAW" | grep -c "$CLASS" 2>/dev/null || echo "?")
  printf "    %-28s → %s\n" "$PARA" "$CLASS"
done

echo ""

# ─────────────────────────────────────────────────────────────────
# 7. Exit code
# ─────────────────────────────────────────────────────────────────
if echo "$RAW" | grep -q "^OK"; then
  echo -e "${GREEN}${BOLD}  ALL TESTS PASSED${RESET}"
  echo ""
  exit 0
else
  echo -e "${RED}${BOLD}  TESTS FAILED — see output above for details.${RESET}"
  echo ""
  exit 1
fi
