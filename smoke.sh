set -u
P=app.beansontoast.brume
mkdir -p out
adb install brume.apk || exit 1
adb logcat -c
adb shell monkey -p $P -c android.intent.category.LAUNCHER 1
sleep 12
adb exec-out screencap -p > out/1-launch.png
adb shell pidof $P > out/pid.txt || { echo "NOT RUNNING after launch"; adb logcat -d > out/logcat.txt; exit 1; }
for i in 1 2 3; do
  adb shell monkey -p $P -s $((i * 17)) --pct-syskeys 0 --pct-appswitch 2 --throttle 150 400 > out/monkey-$i.txt 2>&1
  echo "monkey $i: $(grep -cE 'CRASH|NOT RESPONDING' out/monkey-$i.txt) problems, $(grep -E 'Events injected' out/monkey-$i.txt)"
  adb exec-out screencap -p > out/2-after-$i.png
done
adb shell am force-stop $P
adb shell monkey -p $P -c android.intent.category.LAUNCHER 1
sleep 8
adb exec-out screencap -p > out/3-relaunch.png
adb logcat -d > out/logcat.txt
adb shell pidof $P || { echo "NOT RUNNING after relaunch"; exit 1; }
if grep -E "FATAL EXCEPTION|ANR in $P" out/logcat.txt; then grep -A25 "FATAL EXCEPTION" out/logcat.txt | head -60; exit 1; fi
echo "SMOKE OK"
