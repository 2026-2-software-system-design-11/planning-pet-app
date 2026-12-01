# 그림을 만든 길

`design/`의 재료로 만든 그림마다 만든 길과 생성 문장을 적는다(D-112). 그림을 넣거나 바꾸는 PR은 이 표의 그 줄도 고친다.

| 그림 | 크기 | 만든 길 | 비고 |
|---|---|---|---|
| `design/app-icon/app-icon-1024.png`(원본), `src/package/macos/PlanningPet.icns`, `src/package/windows/PlanningPet.ico`, `src/main/resources/planningpet/images/ui/app-icon-{32,48,64,512}.png` | 원본 1024, `.icns` 16~512의 1배와 2배, `.ico` 16, 24, 32, 48, 64, 256, 앱이 읽는 그림 32, 48, 64, 512 | 원본은 저장소 밖 생성 도구 neon(agy)으로 받은 그림이다(받은 곳은 저장소 밖 작업 폴더 `work/pet-art/app-icon/`). 생성 문장 파일은 없다. 크기별 파일은 macOS의 저장소 맨 위 폴더에서 `sh design/tools/app-icon.sh`로 만든다(`app-icon.py`가 Pillow의 Lanczos로 줄이고 `iconutil`이 `.icns`로 묶는다) | 설치 아이콘(D-115, D-126, #705, #755). 수채화 질감의 초록 둥근 네모 판 위의 수채화풍 고양이 얼굴. 판과 여백은 [릴리스](../docs/porting/release.md) R-a 2절. #705에서 `PetIcon`의 코드 그림(민트 판 위의 `PetArt.drawLogo`)을 파일로 묶던 `design/tools/AppIcon.java`는 #755에서 지웠다 |
