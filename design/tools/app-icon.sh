#!/bin/sh
# 설치 아이콘(D-126, #755)을 다시 만든다. macOS의 저장소 맨 위 폴더에서 sh design/tools/app-icon.sh 로 돌린다.
# python3와 Pillow(pip install Pillow), macOS의 iconutil이 필요하다.
# 원본 design/app-icon/app-icon-1024.png를 줄여 src/package의 .icns와 .ico, 앱이 읽는 images/ui/app-icon-*.png를 바꾼다. 중간 파일은 build/app-icon/에 남는다.
set -e
rm -rf build/app-icon
python3 design/tools/app-icon.py design/app-icon/app-icon-1024.png build/app-icon
iconutil -c icns build/app-icon/PlanningPet.iconset -o src/package/macos/PlanningPet.icns
cp build/app-icon/PlanningPet.ico src/package/windows/PlanningPet.ico
cp build/app-icon/app-icon-*.png src/main/resources/planningpet/images/ui/
