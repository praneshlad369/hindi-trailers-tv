#!/bin/bash
# Checks the language filter, film names and release dates against test/samples.tsv.
set -euo pipefail
cd "$(dirname "$0")"
[ -n "${JAVA_HOME:-}" ] && export PATH="$JAVA_HOME/bin:$PATH"
D=$(mktemp -d); trap 'rm -rf "$D"' EXIT
javac -encoding UTF-8 -d "$D" app/src/com/cleantv/trailers/Filter.java test/FilterTest.java
java -Dfile.encoding=UTF-8 -Dstdout.encoding=UTF-8 -cp "$D" com.cleantv.trailers.FilterTest test/samples.tsv | cut -f1-3,5- > "$D/out.tsv"
diff -u test/expected.tsv "$D/out.tsv" && echo "All $(wc -l < test/expected.tsv | tr -d ' ') samples passed"
