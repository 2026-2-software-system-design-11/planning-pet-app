# 단위 R. 릴리스

[본 구현으로 옮기기](README.md) 1절 표의 단위 R이다. 실행 JAR와 운영체제별 설치 파일(macOS `.dmg`, Windows `.msi`)을 만들고(D-114) GitHub Releases에 올리는 길을 둔다. 07 클래스도 06 검사 줄도 없고 프로토타입에서 옮기는 동작도 없어 비교 기준이 없다(2절 6번). 기준은 D-114, D-108, D-29, D-47, 01 NFR-3, NFR-4, FR-SET-1, 05 설정 그림의 버전이다.

## 나누기

| 단위 | 이슈 | 하는 일 |
|---|---|---|
| R-a | #677 | 앱 버전을 한 곳에 두기, 실행 JAR 이름 고정, 아이콘 파일, Gradle `installer` 작업, `.github/workflows/release.yml`의 만들기 몫 |
| R-b | #678 | 만든 파일을 GitHub Releases에 초안으로 올리기, 릴리스 하는 차례, R-a PR의 CI 실행 결과 기록 |
| R-c | #679 | 설치 파일로 손으로 볼 것과 앱 창 전체 비교 |

## R-a 설치 파일 만들기 (#677)

### 1. 따라 할 단계

1. 저장소 맨 위 폴더에서 `./gradlew build`를 친다. 버전을 두어도 `build/libs/planning-pet-app.jar`가 생긴다.
2. macOS에서 `./gradlew installer`를 치면 `build/installer/PlanningPet-1.0.3.dmg`가, Windows에서 `gradlew.bat installer`를 치면 `build/installer/PlanningPet-1.0.3.msi`가 생긴다. 둘 다 Java를 품는다. Windows는 WiX Toolset 3이 깔려 있어야 한다.
3. `-PinstallerType=app-image`를 붙이면 설치 파일 대신 앱 폴더(macOS `build/installer/PlanningPet.app`)만 만든다. DMG를 만들 때 jpackage가 Finder로 디스크 창을 배치한다고 알려져 있어, 화면을 쓰는 중인 컴퓨터에서는 이 길로 본다.
4. Linux에서 `./gradlew installer`를 치면 "설치 파일은 macOS와 Windows에서만 만든다(D-114)"를 보이고 멈춘다.
5. GitHub의 Actions 탭에서 "Release" 워크플로를 수동으로 돌리면(또는 `build.gradle`, `release.yml`, `src/package/`를 바꾼 PR, main push) JAR, DMG, MSI가 그 실행의 산출물로 남는다. PR과 수동 실행에서는 릴리스, 태그, 초안을 만들지 않는다. main push에서만 R-b의 upload job이 초안을 만들어 올린다.

### 2. 정한 것과 그 까닭

- **버전은 `build.gradle`의 `version` 한 곳이다.** jpackage `--app-version`이 이 값을 쓰고, 테스트 JVM이 시스템 속성 `planningpet.version`으로 받아 설정 화면의 `SettingsScreen.VERSION`과 같은지 본다(E-REL-6). 처음 정한 버전은 1.0.0이다. 05 설정 그림은 0.1.0이었지만 macOS jpackage가 첫 수가 0인 버전을 받지 않는다고 알려져 있어(E-REL-5) 이 단위가 1.0.0으로 정하고 05 그림과 [settings.md](settings.md)를 먼저 고쳤다. 1.0.0으로는 초안 릴리스(발자국 설치 아이콘)까지 만들고 공개하지 않았다. 1.0.1은 펫 얼굴 설치 아이콘(D-115)을 main의 릴리스 초안에 담으려고, v1.0.0 초안을 지우지 않고 올린 버전이고(#708, D-116, E-REL-9) 2026-11-30에 공개했다. 1.0.2는 1.0.1 뒤에 develop에 들어간 것을 main의 릴리스 초안에 담으려고, v1.0.1과 v1.0.0 초안을 그대로 두고 올린 버전이고(#846, D-152) 2026-12-03에 공개했다. 지금 버전은 1.0.3이다. 1.0.2 뒤에 develop에 들어간 것을 main의 릴리스 초안에 담으려고, v1.0.2와 v1.0.1과 v1.0.0 초안을 그대로 두고 버전을 올렸다(#911, D-158).
- **JAR 이름은 버전을 두어도 `planning-pet-app.jar`다.** `version`을 두면 Gradle이 이름에 버전을 붙여 [build.md](build.md), [tray.md](tray.md), README의 `java -jar` 명령이 틀어진다.
- **플러그인 없이 툴체인 JDK의 `jpackage`를 `Exec` 작업으로 부른다.** D-114의 "외부 의존성이 늘지 않고"다. `--add-modules`를 두지 않아 jpackage 기본 모듈 묶음으로 Java를 품는다. 명세에 크기 요구가 없어 줄이지 않는다.
- **macOS 묶음 식별자는 `com.planningpet.app`이다.** 컴퓨터 켤 때 실행의 LaunchAgent `Label`([settings.md](settings.md) S10a)과 같고 화면에 보이지 않는다.
- **Windows `--win-upgrade-uuid`는 고정한다.** 다음 버전 MSI가 옛 설치를 바꿔 깔게 하려는 것이다(NFR-4). 데이터 폴더는 설치 폴더 밖이라 그대로다(06 21번).
- **Windows 시작 메뉴 바로 가기(`--win-menu`)는 늘 넣는다.** jpackage 기본 MSI에는 바로 가기가 없어 설치한 사람이 앱을 열 곳을 찾지 못한다(porting/README.md 3절 "사용자가 무슨 일이 일어났는지 모름"의 가장 작은 고침).
- **설치 파일 job은 테스트를 건너뛴다(`-x test`).** 테스트는 ubuntu JAR job과 PR CI가 돈다. macOS와 Windows에서 테스트를 돌리는 일은 명세에 없다.
- **설치 파일은 서명하지 않는다.** 서명은 유료 계정과 비밀 값이 필요하고 명세에 없다.
- **설치 아이콘은 초록 판 위의 수채화풍 고양이 얼굴이다(D-115, D-126, #705, #755).** #705에서는 사이드바 로고와 같은 `PetArt.drawLogo`의 고양이를 민트 판 위에 코드로 그렸고, 펫 그림이 수채화풍이 된 뒤(D-124, D-125) #755에서 같은 자리에 맞춘 수채화풍 그림으로 바꿨다. 원본은 `design/app-icon/app-icon-1024.png` 한 장이고 모든 크기가 이 원본을 줄인 것이다. 그림을 만든 길은 `design/prompts.md`에 있다.
  - 판: 수채화 질감의 초록 둥근 네모다. 1024 원본에서 위쪽 가운데는 `#3B7C5C`, 아래쪽은 `#2E654A`쯤으로 위에서 아래로 어두워지고 브랜드 색 `#2F6E51` 계열이다. 고양이의 흰 털과 회색 무늬, 갈색 외곽선이 판 위에서 갈린다.
  - 여백과 그림자: 1024 원본에서 불투명한 판은 가로세로 99에서 925까지(폭 826)이고 판 아래로 옅은 그림자가 퍼진다. #705에서 고른 macOS Big Sur 이후 앱 아이콘 격자로 알려진 1024 칸 안 824 판(둘레 100)과 거의 같아 Dock에서 다른 앱과 같은 크기와 높이로 보인다. Apple 템플릿 원문은 이번에도 열어 보지 않았다.
  - 작은 크기: 모든 크기를 원본에서 같은 방법(Lanczos)으로 줄인다. #705의 그림처럼 32px 이하에서 판을 넓히고 얼굴을 키우지 않아서 16px은 판 둘레가 2px쯤 비고 얼굴이 #705의 그림보다 작다. #755에서 두 그림의 16, 24, 32, 48, 64px을 창 없이 나란히 그려 보니 32px 이상은 귀, 감은 눈, 입이 보인다. 16px과 24px은 #705의 그림보다 외곽선이 옅고 얼굴이 작아 눈과 입이 흐리고, 회색 귀와 흰 얼굴로 고양이인 것만 보인다. 앱을 연 동안의 16, 20, 24px은 발자국이라(D-121) 이 크기의 새 그림은 설치 아이콘이 작게 보이는 곳(Finder 목록, Windows 작은 아이콘 보기 같은 곳. 이 크기를 쓰는 곳을 모두 확인하지는 않았다)에 나온다. 32px은 앱을 연 동안 Windows 배율 100%의 작업 표시줄과 Alt+Tab에 보이는 크기(D-121)인데, 불투명한 판의 폭이 #705의 30px(1에서 31)에서 24px(4에서 28)로 줄어 넓이로 약 64%다.
  - Windows도 같은 그림을 담는다. Windows는 판을 요구하지 않지만 두 운영체제에서 같은 앱으로 보이게 하려는 것이다. 그래서 `.ico`의 모든 크기는 둘레가 있어 캔버스를 꽉 채운 아이콘보다 조금 작게 보인다.
  - 다시 만드는 길: macOS의 저장소 맨 위 폴더에서 `sh design/tools/app-icon.sh`(`python3`와 Pillow가 필요하다)가 원본을 줄여 `.iconset`(16~512의 1배와 2배)과 PNG를 담은 `.ico`(16, 24, 32, 48, 64, 256)를 만들고, `iconutil`로 `.icns`를 묶어 `src/package/`의 두 파일을 바꾸고, 앱이 실행 중에 읽는 `src/main/resources/planningpet/images/ui/app-icon-{32,48,64,512}.png`도 바꾼다. JAR에는 이 넷만 넣고 1024 원본은 넣지 않는다(D-112). #755에서 받은 묶음은 이 스크립트가 만드는 것과 픽셀이 같다(PNG 압축 바이트는 Pillow와 zlib 판에 따라 조금 다를 수 있다).
  - 앱을 연 동안: `common.view.AppIcon`이 위 그림 넷을 읽어 창 아이콘 목록의 큰 크기(40px은 48px 그림을 줄인다), macOS Dock(`Taskbar.setIconImage`, 512px), macOS 알림 그림(64px)에 쓴다(D-121). 설치판은 묶음의 `.icns`가 이미 같은 그림이고, `java -jar`(D-108)로 열면 Java 기본 아이콘 대신 이 그림이 보인다. 그림 파일이 없으면 `Main`이 넘긴 #705의 그림(`pet.view.PetIcon`)을 그려 예외 없이 뜬다. 사이드바와 고르기 창 머리의 로고는 `PetArt.drawLogo` 그대로다.

잠정으로 둔 것(05, 06이 정하지 않음, 페르소나 투표 전 잠정). 코드와 워크플로의 그 줄에도 같은 말을 적었다.

| 선택 | 잠정 값 | 다른 선택지 | 자리 |
|---|---|---|---|
| O1 Windows 설치 꼴 | 시작 메뉴와 바탕 화면 바로 가기(`--win-shortcut`), 모든 사용자(Program Files, 관리자 확인 창) | 시작 메뉴만, 또는 사용자별 설치(`--win-per-user-install`) | `build.gradle` `installer` |
| O2 아이콘 파일 | 그림은 D-115(#705)와 D-126(#755)으로 닫았다. 원본 `design/app-icon/app-icon-1024.png`를 `design/tools/app-icon.sh`로 한 번 줄여 만든 `src/package/macos/PlanningPet.icns`, `src/package/windows/PlanningPet.ico`를 커밋 | 빌드가 그때마다 원본을 줄임 | `src/package/`, `design/` |
| O3 워크플로가 도는 때 | 수동 실행, 경로 조건이 맞는 PR, main push에서 만들기만 하고 산출물로 둔다 | main push에서만, 또는 수동 실행에서만 | `release.yml` `on` |
| O4 앱 이름 | `PlanningPet`(데이터 폴더, settings.md의 앱 경로 예, LaunchAgent와 같음) | `플래닝펫` | `build.gradle` `--name` |

Windows 러너는 WiX 3.14가 깔려 있다고 알려진 `windows-2022`로 두었다. JDK 21 jpackage가 WiX 3을 찾는 것으로 안다.

### 3. 입력의 경계

입력은 운영체제, `-PinstallerType`, 버전이다. 06에 검사 줄이 없어 모두 `E-REL` 번호다.

| 번호 | 입력과 경계 | 넣은 값 | 프로토타입 결과 | 본 구현 |
|---|---|---|---|---|
| E-REL-1 | macOS 러너의 기본 종류 | `./gradlew installer` | 없음 | 산출물에 파일 1개, 묶음 79,457,545바이트(6절) |
| E-REL-2 | Windows 러너의 기본 종류 | `./gradlew installer` | 없음 | 산출물에 파일 1개, 묶음 75,666,548바이트(6절) |
| E-REL-3 | Linux | `./gradlew installer` | 없음 | 글을 보이고 멈춤, 설치 파일 없음(코드를 읽어 확인, 4절) |
| E-REL-4 | 이 Mac의 앱 폴더 | `-PinstallerType=app-image` | 없음 | Finder 창 없이 `build/installer/PlanningPet.app`, 186MB(5절) |
| E-REL-5 | 첫 수가 0인 버전을 macOS jpackage에 넘김 | `--app-version 0.1.0` | 없음 | 이 Mac에서 거절됨(5절). 버전의 첫 수가 1이라 기록만 한다 |
| E-REL-6 | 설정 화면 버전과 Gradle 버전 | `version` 1.0.3 | 없음 | `SettingsScreen.VERSION`과 같음(`SettingsScreenTest`) |
| E-REL-7 | 버전을 둔 JAR 이름 | `version` 1.0.3 | 없음 | `build/libs/planning-pet-app.jar` |

### 4. 검사하지 못한 것

- E-REL-1, 2: DMG와 MSI는 그 운영체제의 러너에서만 만든다. #682의 CI 실행 결과는 6절에 있다. 산출물을 받아 열어 보지 않아 DMG 안 `.app`에 Java가 들었는지는 R-c의 손 확인이다.
- E-REL-3: 이 컴퓨터가 macOS라 Linux에서 돌리지 못했다. `installer` 작업이 jpackage를 부르기 전에 운영체제 이름에 mac도 windows도 없으면 멈추는 것을 코드로만 보았다.
- 워크플로는 이 PR의 CI 실행에서 처음 돈다. Windows 러너가 줄 끝을 CRLF로 바꿀 수 있어 Windows job은 `./gradlew` 대신 `gradlew.bat`을 부른다(계획의 `shell: bash`와 다름).
- 설치한 앱을 열어 보는 일(실행기가 `jpackage.app-path`를 넣는지, 아이콘과 이름이 보이는 모양)은 R-c의 손 확인이다.

### 5. 이 Mac에서 돌린 결과

2026-11-29, macOS 26.4 arm64, Temurin 21.0.11의 jpackage. 앱은 열지 않았다.

- `./gradlew installer -PinstallerType=app-image`: 종료 코드 0, 19초. Finder 창은 뜨지 않았다. `build/installer/PlanningPet.app` 186MB.
- `Info.plist`: `CFBundleName` PlanningPet, `CFBundleIdentifier` com.planningpet.app, `CFBundleShortVersionString`와 `CFBundleVersion` 1.0.0, `CFBundleIconFile` PlanningPet.icns.
- 품은 Java(`Contents/runtime`)의 모듈 목록에 `java.desktop`과 `java.sql`이 있다. `Contents/app/PlanningPet.cfg`는 JAR 경로, `planningpet.app.Main`, `-Djpackage.app-version=1.0.0`이다.
- jpackage가 `.app`에 ad-hoc 서명(`codesign -dv`의 `Signature=adhoc`, 팀 없음)을 스스로 넣었다. arm64 Mac이 서명 없는 실행 파일을 돌리지 않아 넣는 것으로 안다. 신원이 있는 서명이 아니라 2절의 "서명하지 않는다"와 같다.
- 같은 입력으로 jpackage에 `--app-version 0.1.0`을 넘기면 종료 코드 1과 "The first number in an app-version cannot be zero or negative"로 멈춘다(E-REL-5).
- 아이콘 파일은 `AppWindow.icon()`과 같은 `Icons.draw(PAW, Theme.ICON)`을 창 없이 16~1024px로 그려, macOS `iconutil`로 `.icns`(16~512의 1배와 2배), PNG를 담은 `.ico`(16, 24, 32, 48, 64, 256)로 묶었다. 2026-11-30 #705에서 같은 묶음을 펫 얼굴로 다시 만들었고(D-115), 2026-12-02 #755에서 수채화풍 원본을 줄인 묶음으로 바꿨다(D-126). 지금은 macOS에서 `sh design/tools/app-icon.sh`가 원본을 줄이고 묶어 두 파일과 앱이 읽는 그림 넷을 바꾼다. 원본이 바뀌면 이 스크립트를 다시 돌린다.

### 6. PR CI에서 만든 결과 (#682)

#682의 Release 워크플로 실행 46229658858(2026-11-29, PR merge 커밋 `7c646d94`)이 통과했다. R-b(#678)가 `gh run view`, job과 산출물 API, job 기록을 읽어 적었다. 산출물은 받지 않았다.

| job | 러너 이미지 | job 시간 | Gradle 단계 | 산출물 | 묶음 크기(zip) |
|---|---|---|---|---|---|
| jar | ubuntu-latest | 1분 38초 | `./gradlew build` 91초(테스트 포함) | `planning-pet-app-jar` | 20,358,808바이트 |
| installer (macos-latest) | macos-26-arm64 20261123.0526.1, macOS 26.7.2 | 1분 28초 | `./gradlew installer -x test` 66초 | `installer-macos-latest` | 79,457,545바이트 |
| installer (windows-2022) | windows-2022 20261123.376.1, Windows Server 2022 | 1분 39초 | `gradlew.bat installer -x test` 84초 | `installer-windows-2022` | 75,666,548바이트 |

- 세 job이 같은 때(05:33:24~25) 시작했다. macOS arm64 러너가 붐벼 기다릴 수 있다는 GitHub 알림이 붙었지만 기다리지 않았다.
- 세 job 모두 Temurin 21.0.13이다.
- 파일 이름: 산출물마다 upload 기록이 "1 file uploaded"다. 기록에 이름은 없다. JAR는 경로를 이름으로 준 `planning-pet-app.jar`이고, 설치 파일은 `PlanningPet-*` 꼴에 맞은 하나라 jpackage의 `{이름}-{버전}` 규칙대로 `PlanningPet-1.0.0.dmg`, `PlanningPet-1.0.0.msi`로 본다(받아 보지 않음).
- 크기는 upload-artifact가 압축 수준 6으로 묶은 zip의 크기다. DMG와 MSI는 이미 압축된 꼴이라 파일 크기도 이와 비슷할 것으로 본다(재지 않음).
- WiX: windows-2022 이미지 20261123.376의 설치 목록(actions/runner-images의 `Windows2022-Readme.md`)에 WiX Toolset 3.14.1.8722가 있다. jpackage는 WiX를 찾지 못하면 MSI를 만들지 않고 멈추는데 MSI가 만들어졌으므로 찾았다. jpackage가 `--verbose` 없이 WiX 판을 기록에 적지 않아 기록으로는 판을 보지 못했다.
- 산출물은 2027-02-27까지 남는다(기본 90일).


## R-b GitHub Releases에 초안으로 올리기 (#678)

### 1. 릴리스 하는 차례

조직 [CONTRIBUTING.md](https://github.com/2026-2-software-system-design-11/.github/blob/main/CONTRIBUTING.md)의 "릴리스" 흐름을 그대로 쓴다. 굵게 쓴 두 승인은 사람이 하고 에이전트는 하지 않는다.

1. 버전을 올릴 때는 `build.gradle`의 `version`과 `SettingsScreen.VERSION`을 함께 고쳐 develop으로 PR을 연다(E-REL-6이 둘을 견준다).
2. develop에서 Actions 탭의 "Release" 워크플로를 수동으로 돌려 JAR, DMG, MSI를 산출물로 만들고 R-c의 손 확인 목록을 본다. 수동 실행에서는 upload job이 건너뛰어 아무것도 올리지 않는다.
3. develop에서 main으로 `release.md` 템플릿의 PR을 연다. 제목은 `release: v{버전}`이다.
4. **사람이 그 PR을 머지한다(승인 1).**
5. main push로 Release 워크플로가 돌고, jar job과 installer job이 끝나면 upload job이 `v{버전}` 초안을 만들어 세 파일을 올린다. 에이전트는 초안의 파일 목록과 크기를 읽기만 한다.
6. **사람이 초안의 글과 파일을 보고 공개한다(승인 2).** 이때 `v{버전}` 태그가 그 커밋에 생기고 누구나 받을 수 있다. 첫 릴리스의 자동 글(`--generate-notes`)은 저장소 처음부터의 PR을 모두 늘어놓으므로 공개 전에 줄인다.

### 2. 정한 것과 그 까닭

- **올리기는 초안으로만 한다(#678 범위).** 공개 전에 사람이 한 번 본다. 워크플로에 공개하는 길은 없다.
- **upload job은 main push에서만 돌고, `contents: write`는 이 job에만 둔다.** 저장소의 기본 워크플로 권한은 read이고 워크플로 전체는 `contents: read` 그대로다. PR과 수동 실행은 만들기만 한다.
- **버전은 jar job이 `./gradlew -q printVersion`으로 읽어 job 출력값으로 넘긴다.** `build.gradle` 한 곳(R-a 2절)에서 태그 이름 `v{버전}`이 나온다. 수.수.수 꼴이 아니면 멈춘다.
- **같은 버전의 릴리스가 있으면 멈춘다.** 초안은 태그가 없어 같은 태그 이름의 초안이 여럿 생길 수 있으므로, 태그가 아니라 릴리스 목록(쓰기 권한이 있으면 초안도 든다)에서 `v{버전}`을 찾는다. 목록을 읽지 못해도 멈춘다.
- **upload job은 저장소를 checkout하지 않는다.** 산출물 셋과 `gh`만 쓴다. `--target`에 그 실행의 커밋을 넘겨 공개할 때 태그가 그 커밋에 생긴다.

잠정으로 둔 것(05, 06이 정하지 않음, 페르소나 투표 전 잠정). 워크플로와 README "설치와 릴리스" 절의 그 줄에도 같은 말을 적었다.

| 선택 | 잠정 값 | 다른 선택지 | 자리 |
|---|---|---|---|
| 산출물을 남기는 날(Q2) | 7일. 공개 저장소라 로그인한 GitHub 사용자는 받을 수 있고, upload job은 같은 실행 안에서 받으므로 날 수와 상관없다 | 기본 90일, 더 짧게 | `release.yml`의 `retention-days` |
| 서명하지 않은 설치 파일(Q3) | 서명 없이 내고 README에 처음 여는 길을 적는다 | Apple 개발자 계정과 Windows 코드 서명 인증서로 서명(유료, CI 비밀 값) | README "설치와 릴리스" |
| README(Q7) | R-b가 Releases에서 받아 여는 몇 줄만 더한다 | D-108의 README 다시 쓰기에 맡김 | README "설치와 릴리스" |

Intel Mac(Q4)은 정해지지 않아 matrix를 바꾸지 않았다. macos-latest의 DMG는 arm64에서만 돈다.

### 3. 입력의 경계

| 번호 | 입력과 경계 | 넣은 값 | 프로토타입 결과 | 본 구현 |
|---|---|---|---|---|
| E-REL-8 | PR과 수동 실행 | `pull_request`, `workflow_dispatch` | 없음 | upload job은 건너뜀. PR은 #685의 Release 실행 46230819882에서 "skipped", 수동 실행은 코드로만 봄(4절) |
| E-REL-9 | 같은 버전의 릴리스(초안 포함)가 이미 있음 | 목록에 `v1.0.0` | 없음 | "v1.0.0 릴리스가 이미 있습니다. 버전을 올린 뒤 다시 릴리스하세요."로 멈추고 만들지 않음 |
| E-REL-10 | 올리는 파일 셋 | 버전 1.0.3 | 없음 | `planning-pet-app.jar`, `PlanningPet-1.0.3.dmg`, `PlanningPet-1.0.3.msi`. 하나라도 없으면 만들기 전에 멈춤 |

### 4. 검사하지 못한 것

- **main push 길은 사람이 첫 release PR을 머지할 때 처음 돈다.** 그 전에는 upload job이 한 번도 돌지 않는다. 초안을 공개하는 일도 사람이 승인해야 한다. 에이전트는 main에 push하지 않고, 워크플로를 수동으로 돌리지 않고, 태그, 릴리스, 초안을 만들지 않는다.
- E-REL-9, 10: upload job의 셸을 `gh` 대신 가짜 명령을 두고 이 Mac에서 돌렸다. 목록에 `v0.9.0`, `v1.0.0-rc`만 있으면 만들기로 가고, `v1.0.0`이 있으면 종료 코드 1과 위 글로 멈추고, 목록을 읽지 못하거나 MSI가 없으면 종료 코드 1로 멈췄다. 진짜 GitHub에서 초안이 목록에 드는지, `--generate-notes`의 글은 첫 실행에서야 보인다. 2026-11-29 저장소의 릴리스는 0개다(`gh api .../releases`를 읽기만 함).
- E-REL-8: #685의 Release 실행 46230819882(`pull_request`, 2026-11-29)에서 jar, installer 두 job이 통과하고 upload job은 "skipped"였다. 수동 실행에서 건너뛰는지는 워크플로를 수동으로 돌리지 않아 `if` 조건(`github.event_name == 'push'`)을 읽어서만 보았다.

## R-c 설치 파일로 손으로 볼 것과 앱 창 전체 비교 (#679)

### 1. 손으로 볼 것

목록은 [manual-checklist.md](../qa/manual-checklist.md) 4절(M-1~M-23)이다. 설치한 앱으로 보는 줄과 만드는 길의 줄이 있고, 결과는 사람이 본 뒤 그 칸에 적는다. 2절의 Windows와 macOS 칸도 설치한 앱으로 채운다(M-14). M-13과 M-15가 #211의 다섯 줄을 담지만 #211은 그대로 열어 둔다.

결과에 따라 여는 이슈다. 아래에 없는 줄이 기대와 다르면 [porting/README.md](README.md) 3절대로 나눈다.

- M-7이나 M-9에서 운영체제 쪽에서 끈 뒤에도 체크가 켜진 채로 보이면 고침 이슈를 연다(#532에서 찾음, [settings.md](settings.md) S10c 3절). 고르는 꼴(끔 상태 읽기, 안내 글)은 그때 선택지로 낸다.
- M-10에서 화면이 오래 멈추면 EDT 밖에서 읽는 이슈를 연다(settings.md S10c 3절).
- M-13에서 알림 누르기를 받지 못하면 05 "확인하지 않은 것"대로 트레이 아이콘을 누르게 안내하는 이슈를 연다.
- M-16에서 오른쪽 메뉴와 시각 고치기 창이 함께 뜨면 고침 이슈를 연다(#643에서 찾음).
- M-17이 05 끌어 놓기의 "금, 토, 일 칸"과 다르면 05 글을 고치는 docs 이슈를 연다(#640에서 찾음, [drag.md](drag.md)).
- M-21에서 `./gradlew`가 멈추지 않으면 R-a 4절의 까닭 글을 고친다.
- M-23에서 DMG 안 `.app`에 Java가 없거나 버전이 다르면 R-a의 `installer` 작업을 고치는 이슈를 연다.

목록에 넣지 않은 것: WiX는 R-a 6절에서 CI로 확인되었다. 산출물을 남기는 날(R-b 2절의 7일)도 #685의 Release 실행 46230819882에서 산출물 셋의 만든 때가 2026-11-29 05:51(UTC), 지우는 때가 2026-12-06이라 확인되었다(산출물 API를 읽기만 함).

아직 보지 않은 것: 만든 설치 파일 안(DMG 안 `.app`의 `Info.plist` 버전과 `Contents/runtime`의 Java, MSI 이름)은 M-23으로 남겼다. 산출물 셋이 약 175MB라 받는 일에 사람의 허락이 필요한데 아직 받지 않았다. 그래서 R-a 4절의 "DMG 안 `.app`에 Java가 들었는지"는 아직 확인되지 않았다. 이 Mac에서 만든 앱 폴더의 결과는 R-a 5절이다.

### 2. 앱 창 전체 비교

홈이 보이는 앱 창 전체를 창 없이 1000x680과 1440x810으로 그려 프로토타입과 견주었고 다른 픽셀이 0이다. 장면과 그리는 법은 [home.md](home.md) "화면 비교"다.
