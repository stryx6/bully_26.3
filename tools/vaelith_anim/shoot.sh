#!/bin/sh
# usage: shoot.sh "clip,ticks,phase,0,2,angle,dist,height" ...   (one clip line per argument; frames land in build/shots)
cd "$(dirname "$0")/../.."
: > build/clipvideo.txt
for l in "$@"; do echo "$l" >> build/clipvideo.txt; done
rm -rf build/run/clientGameTest/screenshots
./gradlew.bat runClientGameTest -PclipVideo --console=plain > build/clipvideo_run.log 2>&1
rm -rf build/shots
mkdir -p build/shots
for f in build/run/clientGameTest/screenshots/*clip_*.png; do b=$(basename "$f"); mv "$f" "build/shots/${b#*_}"; done
echo FINISHED >> build/clipvideo_run.log
