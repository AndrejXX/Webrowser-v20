#!/usr/bin/env bash
set -e

mkdir -p app/src/main/res/drawable
mkdir -p app/src/main/res/mipmap-anydpi-v26
mkdir -p app/src/main/res/mipmap-mdpi
mkdir -p app/src/main/res/mipmap-hdpi
mkdir -p app/src/main/res/mipmap-xhdpi
mkdir -p app/src/main/res/mipmap-xxhdpi
mkdir -p app/src/main/res/mipmap-xxxhdpi

[ -f "ic_launcher_foreground.png" ] && cp -f "ic_launcher_foreground.png" "app/src/main/res/drawable/ic_launcher_foreground.png"
[ -f "ic_launcher_background.png" ] && cp -f "ic_launcher_background.png" "app/src/main/res/drawable/ic_launcher_background.png"
[ -f "ic_launcher.xml" ] && cp -f "ic_launcher.xml" "app/src/main/res/mipmap-anydpi-v26/ic_launcher.xml"
[ -f "ic_launcher_round.xml" ] && cp -f "ic_launcher_round.xml" "app/src/main/res/mipmap-anydpi-v26/ic_launcher_round.xml"

for d in mdpi hdpi xhdpi xxhdpi xxxhdpi; do
  [ -f "ic_launcher_${d}.png" ] && cp -f "ic_launcher_${d}.png" "app/src/main/res/mipmap-${d}/ic_launcher.png"
  [ -f "ic_launcher_round_${d}.png" ] && cp -f "ic_launcher_round_${d}.png" "app/src/main/res/mipmap-${d}/ic_launcher_round.png"
done

echo "Ikone uspješno raspoređene u app/src/main/res/"
