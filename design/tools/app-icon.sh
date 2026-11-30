#!/bin/sh
# 설치 아이콘(#705)을 다시 만든다. macOS의 저장소 맨 위 폴더에서 sh design/tools/app-icon.sh 로 돌린다.
# 창 없이 그려 src/package의 .icns와 .ico를 바꾸고, 확인용 PNG는 build/app-icon/에 남긴다.
set -e
./gradlew compileJava -q
rm -rf build/app-icon
java -Djava.awt.headless=true -cp build/classes/java/main design/tools/AppIcon.java build/app-icon
iconutil -c icns build/app-icon/PlanningPet.iconset -o src/package/macos/PlanningPet.icns
cp build/app-icon/PlanningPet.ico src/package/windows/PlanningPet.ico
