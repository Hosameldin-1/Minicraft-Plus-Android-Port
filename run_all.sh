#!/bin/bash
# Regression tests. Run ./build.sh first.   Usage: tests/run_all.sh [quick|full|tree|torch|audio|save|stall|boat|hold|grow ...]
#   quick (~1 min):  PNG decoder, control layouts, asset extraction, touch-driven playthrough   (default)
#   full  (~10 min): quick + tree punching, torch light, audio latency, autosave, sapling growth
#   or name individual groups: tree torch audio save stall boat hold grow
# The game runs headlessly on a desktop JVM using exactly the classes that go into the APK (after lambda conversion).
set -uo pipefail
cd "$(dirname "$0")/.."
ARGS=" ${*:-quick} "
has() { [[ "$ARGS" == *" full "* || "$ARGS" == *" $1 "* ]]; }
APK=out/Minicraft-Plus-Android.apk
[ -f "$APK" ] || { echo "Build the APK first (./build.sh)"; exit 1; }
UP=work/upstream/src/client/resources
ANN=/usr/share/java/org.jetbrains.annotations-java8.jar
T=work/tests; rm -rf $T; mkdir -p $T/classes $T/out
javac --release 8 -nowarn -cp work/classes -d $T/classes app/java/app/minicraftplus/android/AssetExtractor.java tests/*.java 2>&1 | grep -v "^Note" 
# Unpack the APK exactly like the app does on first launch, and run the game from that folder only.
java -cp $T/classes app.minicraftplus.android.ExtractTest "$APK" "$UP" $T/files | tee $T/out/extract.txt
RES=$T/files/gamefiles-3
CP=work/classes:$RES:$ANN:$T/classes
PASS=0; FAIL=0
check() { # name, output-file, regex that must match
  if grep -Eq "$3" "$2"; then echo "  PASS  $1"; PASS=$((PASS+1)); else echo "  FAIL  $1   (see $2)"; FAIL=$((FAIL+1)); fi; }
run() { name=$1; shift; java -Xverify:all -Djava.awt.headless=true -cp $CP "$@" > $T/out/$name.txt 2>&1; }

echo "== running tests ($ARGS)"
if has quick || [[ "$ARGS" == *" full "* ]]; then
run png PngCheck "$UP";                                    check "PNG decoder matches the JDK on every game image" $T/out/png.txt "bad=0"
check "APK unpacks to byte-identical game files" $T/out/extract.txt "problems=0"
run controls ControlsTest $T/out
if grep -q PROBLEMS $T/out/controls.txt; then echo "  FAIL  Touch layouts (see $T/out/controls.txt)"; FAIL=$((FAIL+1)); else echo "  PASS  Touch layouts fit 6 device profiles (no overlap/off-screen)"; PASS=$((PASS+1)); fi
check "Multi-touch produces the right key events" $T/out/controls.txt "events: \[\+39, \+10, \+38, -38, \+40, -10, -39, -40, KB\]"
mkdir -p $T/out/e2e; run e2e TouchE2E $T/out/e2e $RES;      check "Playthrough via touch controls (menus, world, walk, inventory, craft)" $T/out/e2e.txt "alive; player=true"
fi
  has tree  && { mkdir -p $T/out/tree;  run tree TreeTest $T/out/tree $RES;     check "Bare-handed punching breaks a tree in survival" $T/out/tree.txt "tree is now GRASS" ; }
  has torch && { mkdir -p $T/out/torch; run torch TorchTest $T/out/torch $RES;  check "A placed torch lights up its surroundings at night" $T/out/torch.txt "after=(1[0-9][0-9]|[2-9][0-9][0-9])\." ; }
  has audio && { mkdir -p $T/out/audio; run audio AudioTest $T/out/audio $RES;  check "Menu sounds are audible within 100 ms of input" $T/out/audio.txt "audible \(ms\): \[([0-9]{1,2}\.[0-9]+(, )?){5}\]" ; }
  has save  && { mkdir -p $T/out/save;  run save SaveTest $T/out/save $RES;     check "Background autosave writes the same files as a normal save (only live-changing data may differ)" $T/out/save.txt "differing files: [0-2];.*leftover \.tmp files: 0" ; }
  has stall && { mkdir -p $T/out/stall; run stall AutosaveStallTest $T/out/stall $RES; check "Autosave never stalls the game for more than 250 ms" $T/out/stall.txt "GAME TICKS around autosave: ([0-9]{1,2}|1[0-9]{2}|2[0-4][0-9]) ms" ; }
  has boat  && { mkdir -p $T/out/boat;  run boat BoatTest $T/out/boat $RES;     check "Placing a boat uses up one boat from the stack" $T/out/boat.txt "RESULT: PASS" ; }
  has hold  && { mkdir -p $T/out/hold;  run hold HoldRepeatTest $T/out/hold $RES; check "Holding a key in menus repeats after a pause, stops on release" $T/out/hold.txt "RESULT: PASS" ; }
  has grow  && { mkdir -p $T/out/grow;  run grow GrowTest $T/out/grow $RES;     check "Saplings grow in about 1.5 minutes (median 70-120 s)" $T/out/grow.txt "median (7[0-9]|8[0-9]|9[0-9]|1[01][0-9])," ; }
echo; echo "result: $PASS passed, $FAIL failed   (details in $T/out/)"
[ $FAIL -eq 0 ]
