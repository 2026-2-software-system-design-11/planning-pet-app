# 그림을 만든 길

`design/`의 재료로 만든 그림마다 만든 길과 생성 문장을 적는다(D-112). 그림을 넣거나 바꾸는 PR은 이 표의 그 줄도 고친다.

| 그림 | 크기 | 만든 길 | 비고 |
|---|---|---|---|
| `src/package/macos/PlanningPet.icns`, `src/package/windows/PlanningPet.ico` | `.icns` 16~512의 1배와 2배, `.ico` 16, 24, 32, 48, 64, 256 | 코드로 그림. macOS의 저장소 맨 위 폴더에서 `sh design/tools/app-icon.sh`(`AppIcon.java`가 창 없이 그리고 `iconutil`이 `.icns`로 묶는다) | 설치 아이콘(D-115, #705). 민트 판 위에 `PetArt.drawLogo`의 고양이 얼굴. 판과 여백의 까닭은 [릴리스](../docs/porting/release.md) R-a 2절. 생성 문장 없음 |
| `src/main/resources/planningpet/images/pets/{cat,dog}_lv{1_3,4_6,7_10}/`(`parts/*.png`, `parts.json`) | 파츠 그림은 512 캔버스 좌표의 2배, `parts.json`은 512 좌표 | 저장소 밖 생성 도구(`agy`)로 그린 수채화풍 펫 그림을 파츠로 나눈 판(#740). 1차 고침(#748): 목걸이를 숨겼을 때 목의 흔적, 노래 앞발을 들 때의 흔적, 꼬리 마디 틈. 2차 고침(#754): 다른 목걸이를 고른 강아지 귀 밑의 붉은 조각과 바탕의 가로 경계, 강아지 꼬리 뿌리, 고양이 3단계 꼬리 뿌리 아래 쐐기. 받은 `parts.json`은 내용 그대로 한 줄로 줄이고 설명 글의 가운뎃점을 쉼표로 바꿔 넣는다 | 펫 그림(D-124). 생성 문장은 저장소 밖에 있어 고친 점만 적는다. 넣을 때 파츠마다 칠한 화소 수를 06 T-RIG-16으로 본다 |
| `src/main/resources/planningpet/images/wear/`(`<장신구>/<벌>.png`, `wear.json`, `cards/<이름>.png`) | 펫에 입히는 그림은 512 캔버스 좌표의 2배, 카드는 256x256 | 저장소 밖 생성 도구(`agy`)로 그린 수채화풍 장신구 그림(#741). 2차 고침(#754): 안경 카드(`cards/glasses.png`)를 옅은 회색 선에서 진한 선 그림으로 바꿨다(펫 패널 장신구 칸에서 잘 보이지 않았다). 펫에 입히는 안경 그림은 그대로다 | 장신구 그림(D-125). 생성 문장은 저장소 밖에 있어 고친 점만 적는다 |
