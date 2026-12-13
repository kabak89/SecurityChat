#!/usr/bin/env bash
set -euo pipefail

cd "$(dirname "$0")/.."

if [[ $# -gt 1 || ($# -eq 1 && $1 != --build-logic) ]]; then
    echo "Usage: $0 [--build-logic]" >&2
    exit 2
fi

results=()
exit_code=0

run_check() {
    local name=$1
    shift
    printf '\n==> %s (./gradlew %s)\n' "$name" "$*"
    if ./gradlew "$@"; then
        results+=("PASS  $name")
    else
        results+=("FAIL  $name")
        exit_code=1
    fi
}

run_check "JVM unit tests" jvmTest
run_check "Screenshot comparisons" checkScreenshots
run_check "UI scenarios" uiTest
run_check "Android debug APK" :androidApp:assembleDebug

if [[ $(uname -s) == Darwin ]]; then
    run_check "iOS simulator compilation" :shared:compileKotlinIosSimulatorArm64
else
    results+=("SKIP  iOS simulator compilation (requires macOS)")
    exit_code=1
fi

if [[ $# -eq 1 ]] || ! changes=$(git status --porcelain -- build-logic/) || [[ -n $changes ]]; then
    run_check "Build logic tests" -p build-logic test
fi

printf '\nVerification results\n'
printf '  %s\n' "${results[@]}"
exit "$exit_code"
