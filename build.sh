#!/usr/bin/env bash
# Build shortcuts for GraphQL Navigator.
#
#   ./build.sh                      build out/graphql-navigator.jar (same as ./build.sh jar)
#   ./build.sh check <dir> [args]   build, then run ResolverCheck on a GraphQL folder (extra args go to it)
#   ./build.sh usages <dir> <Type|Type.field>...   build, then list usages with UsagesCheck
#   ./build.sh clean                delete out/
#
# The IDE to compile against is found automatically (the first app in /Applications or ~/Applications that ships
# the Kotlin compiler); set IDE to the app's Contents folder to pick one, e.g.
#   IDE="/Applications/IntelliJ IDEA.app/Contents" ./build.sh
set -euo pipefail

cd "$(dirname "$0")" >/dev/null
OUT=out
JAR="$OUT/graphql-navigator.jar"

find_ide() {
  if [[ -n "${IDE:-}" ]]; then
    echo "$IDE"
    return
  fi
  local app
  for app in /Applications/*.app "$HOME"/Applications/*.app; do
    if [[ -x "$app/Contents/plugins/Kotlin/kotlinc/bin/kotlinc" && -d "$app/Contents/lib" ]]; then
      echo "$app/Contents"
      return
    fi
  done
  echo "No IntelliJ-based IDE with a bundled Kotlin compiler found; set IDE=/path/to/App.app/Contents" >&2
  exit 1
}

IDE="$(find_ide)"
KOTLIN_HOME="$IDE/plugins/Kotlin/kotlinc"
KOTLINC="$KOTLIN_HOME/bin/kotlinc"

build_jar() {
  echo "Compiling against $IDE"
  rm -rf "$OUT/classes"
  "$KOTLINC" src/main/kotlin -cp "$(ls "$IDE"/lib/*.jar | tr '\n' ':')" -jvm-target 21 -d "$OUT/classes"
  cp src/main/resources/META-INF/plugin.xml "$OUT/classes/META-INF/"
  rm -f "$JAR"
  (cd "$OUT/classes" >/dev/null && jar cf ../graphql-navigator.jar .)
  echo "Built $JAR"
}

build_checks() {
  rm -rf "$OUT/test"
  "$KOTLINC" src/test/kotlin -cp "$OUT/classes" -Xfriend-paths="$OUT/classes" -jvm-target 21 -d "$OUT/test"
}

run_check() {
  java -cp "$OUT/classes:$OUT/test:$KOTLIN_HOME/lib/kotlin-stdlib.jar" "com.alirezaiyan.graphqlnavigator.$1" "${@:2}"
}

case "${1:-jar}" in
  jar)
    build_jar
    ;;
  check)
    [[ $# -ge 2 ]] || { echo "usage: ./build.sh check <graphql dir> [SomeQuery.graphql]" >&2; exit 1; }
    build_jar && build_checks && run_check ResolverCheck "${@:2}"
    ;;
  usages)
    [[ $# -ge 3 ]] || { echo "usage: ./build.sh usages <graphql dir> <Type|Type.field>..." >&2; exit 1; }
    build_jar && build_checks && run_check UsagesCheck "${@:2}"
    ;;
  clean)
    rm -rf "$OUT"
    echo "Removed $OUT/"
    ;;
  *)
    sed -n '2,11p' "$0" | sed 's/^# \{0,1\}//'
    exit 1
    ;;
esac
