#!/bin/bash
# Starts the automatic test in a separate game. Pictures land in run/prod/screenshots.
cd "$(dirname "$0")"
J21="$(cygpath -m "$LOCALAPPDATA")/Packages/Microsoft.4297127D64EC6_8wekyb3d8bbwe/LocalCache/Local/runtime/java-runtime-delta/windows-x64/java-runtime-delta"
export JAVA_HOME="/c/Program Files/Eclipse Adoptium/jdk-25.0.3.9-hotspot"
rm -rf run/prod/screenshots run/prod/saves run/prod/config/buildclient-worlds run/prod/config/buildclient.json
rm -rf run/prod/buildclient-pictures "run/prod/schematics/Build Client"; mkdir -p run/prod/replay_videos
py src/gametest/fake_obs.py build/fake-obs.json build/fake-obs.log & FAKE=$!
sleep 1
timeout 900 ../BuildView/.tools/gradle-9.5.1/bin/gradle gameTest "-Porg.gradle.java.installations.paths=$J21" --console=plain "$@" > build/gametest.log 2>&1
echo "exit $?"
kill $FAKE 2>/dev/null
echo "--- fake OBS got:"; cat build/fake-obs.log
grep -E 'TEST |error:|AssertionError|BUILD' build/gametest.log | head -150
# The game also ends with exit code 0 if its window is closed too early.
if grep -q 'TEST DONE' build/gametest.log; then echo "RUN COMPLETE"; else echo "RUN INCOMPLETE: the game ended before the last check"; fi
ls run/prod/screenshots
