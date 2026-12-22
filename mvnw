#!/bin/sh
set -eu

SCRIPT_DIR=$(CDPATH= cd -- "$(dirname -- "$0")" && pwd)
MAVEN_VERSION="3.10.2"
DIST_ROOT="${HOME}/.m2/wrapper/dists/apache-maven-${MAVEN_VERSION}-bin"
DIST_URL="https://repo.maven.apache.org/maven2/org/apache/maven/apache-maven/${MAVEN_VERSION}/apache-maven-${MAVEN_VERSION}-bin.zip"

PROPS_FILE="${SCRIPT_DIR}/.mvn/wrapper/maven-wrapper.properties"
if [ -f "$PROPS_FILE" ]; then
    PROP_URL=$(grep '^distributionUrl=' "$PROPS_FILE" | head -n 1 | cut -d= -f2-)
    if [ -n "$PROP_URL" ]; then
        DIST_URL="$PROP_URL"
    fi
fi

MVN_CMD=""

# 1. Reuse already-cached Maven Wrapper distribution
if [ -d "$DIST_ROOT" ]; then
    MVN_CMD=$(find "$DIST_ROOT" -name mvn -type f | head -n 1 || true)
fi

# 2. Fallback to globally installed mvn
if [ -z "$MVN_CMD" ] && command -v mvn >/dev/null 2>&1; then
    MVN_CMD=$(command -v mvn)
fi

# 3. Download and extract distributionUrl
if [ -z "$MVN_CMD" ]; then
    DEST="${DIST_ROOT}/manual"
    ZIP="${TMPDIR:-/tmp}/apache-maven-${MAVEN_VERSION}-bin.zip"
    mkdir -p "$DEST"
    echo "Downloading Apache Maven ${MAVEN_VERSION} from ${DIST_URL} ..."
    if command -v curl >/dev/null 2>&1; then
        curl -fsSL "$DIST_URL" -o "$ZIP"
    elif command -v wget >/dev/null 2>&1; then
        wget -qO "$ZIP" "$DIST_URL"
    else
        echo "Error: curl or wget is required to download Maven." >&2
        exit 1
    fi
    unzip -qo "$ZIP" -d "$DEST"
    rm -f "$ZIP"
    MVN_CMD=$(find "$DIST_ROOT" -name mvn -type f | head -n 1 || true)
    chmod +x "$MVN_CMD"
fi

if [ -z "$MVN_CMD" ] || [ ! -x "$MVN_CMD" ]; then
    echo "Error: Unable to locate executable mvn." >&2
    exit 1
fi

exec "$MVN_CMD" "$@"
