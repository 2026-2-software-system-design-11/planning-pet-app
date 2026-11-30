# 그림을 만든 길

`design/`의 재료로 만든 그림마다 만든 길과 생성 문장을 적는다(D-112). 그림을 넣거나 바꾸는 PR은 이 표의 그 줄도 고친다.

| 그림 | 크기 | 만든 길 | 비고 |
|---|---|---|---|
| `src/package/macos/PlanningPet.icns`, `src/package/windows/PlanningPet.ico` | `.icns` 16~512의 1배와 2배, `.ico` 16, 24, 32, 48, 64, 256 | 코드로 그림. macOS의 저장소 맨 위 폴더에서 `sh design/tools/app-icon.sh`(`AppIcon.java`가 창 없이 그리고 `iconutil`이 `.icns`로 묶는다) | 설치 아이콘(D-115, #705). 민트 판 위에 `PetArt.drawLogo`의 고양이 얼굴. 판과 여백의 까닭은 [릴리스](../docs/porting/release.md) R-a 2절. 생성 문장 없음 |
