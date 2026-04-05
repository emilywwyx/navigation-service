#!/usr/bin/env bash
# ─────────────────────────────────────────────────────────────────────────────
# run-tests.sh
#
# Run the navigation-core test suite.
#
# Usage:
#   ./scripts/run-tests.sh              # unit tests only (fast)
#   ./scripts/run-tests.sh --all        # unit + integration test with real OSM file
#   ./scripts/run-tests.sh --integration-only
# ─────────────────────────────────────────────────────────────────────────────
set -euo pipefail

SCRIPT_DIR="$(cd "$(dirname "${BASH_SOURCE[0]}")" && pwd)"
REPO_ROOT="$(cd "${SCRIPT_DIR}/.." && pwd)"
MVN="${REPO_ROOT}/mvnw"

MODE="${1:-}"

cd "${REPO_ROOT}"

case "${MODE}" in
  --all)
    echo "Running unit tests + integration test (real map file)…"
    "${MVN}" -pl navigation-core test \
      -Dosm.integration.test=true
    ;;
  --integration-only)
    echo "Running integration test only…"
    "${MVN}" -pl navigation-core test \
      -Dtest=OsmConversionIntegrationTest \
      -Dosm.integration.test=true
    ;;
  *)
    echo "Running unit tests…"
    "${MVN}" -pl navigation-core test
    ;;
esac
