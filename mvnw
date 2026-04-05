#!/bin/sh
# Maven Wrapper Script (Unix/macOS)
# Downloads Maven 3.9.6 on first run if not already cached.

set -e

# ── Locate Java ───────────────────────────────────────────────────────────────
# If JAVA_HOME is already set and valid, use it.  Otherwise try the standard
# macOS discovery tool, then common Homebrew/SDKMAN paths.
if [ -z "${JAVA_HOME}" ] || [ ! -x "${JAVA_HOME}/bin/java" ]; then
  if [ -x "/usr/libexec/java_home" ]; then
    JAVA_HOME="$(/usr/libexec/java_home 2>/dev/null || true)"
  fi
fi

# Homebrew (Apple Silicon and Intel)
if [ -z "${JAVA_HOME}" ] || [ ! -x "${JAVA_HOME}/bin/java" ]; then
  for candidate in \
      /opt/homebrew/opt/openjdk/libexec/openjdk.jdk/Contents/Home \
      /opt/homebrew/opt/openjdk@21/libexec/openjdk.jdk/Contents/Home \
      /opt/homebrew/opt/openjdk@17/libexec/openjdk.jdk/Contents/Home \
      /usr/local/opt/openjdk/libexec/openjdk.jdk/Contents/Home \
      /usr/local/opt/openjdk@21/libexec/openjdk.jdk/Contents/Home \
      /usr/local/opt/openjdk@17/libexec/openjdk.jdk/Contents/Home; do
    if [ -x "${candidate}/bin/java" ]; then
      JAVA_HOME="${candidate}"
      break
    fi
  done
fi

# SDKMAN default
if [ -z "${JAVA_HOME}" ] || [ ! -x "${JAVA_HOME}/bin/java" ]; then
  SDKMAN_JAVA="${HOME}/.sdkman/candidates/java/current"
  if [ -x "${SDKMAN_JAVA}/bin/java" ]; then
    JAVA_HOME="${SDKMAN_JAVA}"
  fi
fi

if [ -z "${JAVA_HOME}" ] || [ ! -x "${JAVA_HOME}/bin/java" ]; then
  echo "[mvnw] ERROR: Java not found. Install a JDK (e.g. brew install openjdk@21)" >&2
  echo "[mvnw]        or set JAVA_HOME before running this script." >&2
  exit 1
fi

export JAVA_HOME
export PATH="${JAVA_HOME}/bin:${PATH}"
echo "[mvnw] Using Java: ${JAVA_HOME}/bin/java  ($(java -version 2>&1 | head -1))"

# ── Locate / download Maven ───────────────────────────────────────────────────
MAVEN_VERSION="3.9.6"
MAVEN_DIST_DIR="${HOME}/.m2/wrapper/dists/apache-maven-${MAVEN_VERSION}"
MAVEN_ZIP_URL="https://archive.apache.org/dist/maven/maven-3/${MAVEN_VERSION}/binaries/apache-maven-${MAVEN_VERSION}-bin.zip"
MAVEN_BIN="${MAVEN_DIST_DIR}/apache-maven-${MAVEN_VERSION}/bin/mvn"

if [ ! -f "${MAVEN_BIN}" ]; then
  echo "[mvnw] Maven ${MAVEN_VERSION} not found, downloading..."
  mkdir -p "${MAVEN_DIST_DIR}"
  TMP_ZIP="${MAVEN_DIST_DIR}/maven.zip"

  if command -v curl > /dev/null 2>&1; then
    curl -fsSL -o "${TMP_ZIP}" "${MAVEN_ZIP_URL}"
  elif command -v wget > /dev/null 2>&1; then
    wget -q -O "${TMP_ZIP}" "${MAVEN_ZIP_URL}"
  else
    echo "[mvnw] ERROR: neither curl nor wget found." >&2
    exit 1
  fi

  unzip -q "${TMP_ZIP}" -d "${MAVEN_DIST_DIR}"
  rm -f "${TMP_ZIP}"
  echo "[mvnw] Maven ${MAVEN_VERSION} installed at ${MAVEN_DIST_DIR}"
fi

exec "${MAVEN_BIN}" "$@"
