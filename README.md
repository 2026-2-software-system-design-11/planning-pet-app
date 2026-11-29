# 플래닝펫 (Planning Pet)

일정을 끝내면 경험치와 포인트를 받아 반려동물을 키우는 일정 관리 데스크톱 앱입니다.
2026-2 소프트웨어시스템설계 11조 팀 프로젝트의 본 저장소입니다.

- 언어와 화면: Java 21, Swing (도메인별 model, view, controller, D-46)
- 상태: 설계 문서와, 그 설계대로 움직이는 Swing 프로토타입이 있습니다. 본 구현(`src/`)은 [본 구현으로 옮기기](docs/porting.md)의 단위 순서대로 옮기는 중이고, 지금은 빈 창이 뜹니다.
- [planning-pet](https://github.com/2026-2-software-system-design-11/planning-pet)은 아이디어 확인용으로 한 번에 만든 첫 저장소입니다. 이 저장소의 코드와 문서는 여기서 새로 씁니다.

## 빠른 시작

준비물은 JDK 21 하나입니다. Gradle은 따로 설치하지 않아도 저장소의 래퍼(`gradlew`)가 처음 실행할 때 받습니다. 테스트 라이브러리 JUnit도 빌드가 받습니다.

```sh
./gradlew build                                  # 빌드하고 테스트를 돌립니다(Windows는 gradlew.bat build)
java -jar build/libs/planning-pet-app.jar        # 앱을 엽니다
java -jar build/libs/planning-pet-app.jar --data-dir 폴더   # 그 폴더를 데이터 폴더로 씁니다
```

실행 인자는 [07 실행 모드](docs/07-class-diagram.md#실행-모드)에 있습니다.

## 둘러보기

| 폴더 | 내용 |
|---|---|
| [docs/](docs/README.md) | 요구사항, 유스케이스, 화면 설계, 함수 명세와 검사 표, 결정 기록, 페르소나, 유저플로우, 디자인 시스템, QA 결과 |
| [src/](src/) | 본 구현. `main/java`는 코드, `main/resources`는 그림과 글꼴, `test/java`는 JUnit 테스트(D-108) |
| [prototype/](prototype/README.md) | 05 화면 설계대로 움직이는 Swing 프로토타입과 그 검사. 홈, 일정관리, 나의 방(상점 칸, 캐릭터 창), 통계, 설정 |

## 프로토타입 실행과 검사

JDK 21이 필요합니다. 자세한 옵션은 [prototype/README.md](prototype/README.md)에 있습니다.

```sh
prototype/run.sh     # 프로토타입 창을 엽니다
prototype/check.sh   # 06 검사 표의 단위 검사와 패키지 규칙(D-46) 검사
prototype/qa.sh      # 유저플로우를 창 없이 돌려 docs/qa/에 보고서를 씁니다
```

## 쪽 안내

화면(쪽) 하나를 본 구현(`src/`)으로 옮기는 일을 쪽마다 한 절에 모았습니다.

### 캐릭터 창

본 구현(`src/`)에서 캐릭터 창을 만드는 일을 한곳에서 보는 쪽 안내다. 화면 설계는 [05 캐릭터 창](docs/05-ui-design.md), 옮기는 기록은 [docs/porting/character.md](docs/porting/character.md)에 있다.

#### 무엇인가

고른 펫을 돌보고 꾸미는 창이다(D-47, D-58). 홈 펫 카드를 누르면 상태 탭으로, 나의 방 펫 패널의 장신구 칸이나 "{이름} 꾸미기"를 누르면 꾸미기 탭으로 열린다(D-80, D-83, D-93). 메인 창 위에 뜨는 모달 `JDialog`이고 제목은 "캐릭터"다.

부분:

- 왼쪽: 펫 탭(펫마다 하나), 방 그림 위의 큰 펫과 양옆 화살표, 자세 다섯 칸(앉기, 자기, 기지개, 밥 먹기, 노래)
- 오른쪽: 이름과 "이름 변경" 단추, 레벨과 친밀도 알약, 경험치 막대, 성장 단계, 상태와 꾸미기와 정보 탭, "꾸미기 적용"
- 물음 창 둘: 꾸미기 적용 확인 창, 이름 변경 창

#### 덮는 유스케이스와 06 절

- 유스케이스: UC-21 고른 펫 바꾸기(펫 탭, 화살표), UC-22 펫 꾸미기와 자세 고르기, UC-23 펫 이름 바꾸기
- 06 절: 27번 친밀도(값을 그리는 몫), 28번 `applyWear`, 30번 `step`, `rename`, `pose`

## 정할 것과 할 일

- 명세가 아직 정하지 않은 것은 각 문서 끝 "미정" 절에 `Q-번호`로 적고, `question` 라벨 이슈로 올립니다. 정하면 [결정 기록](docs/decisions.md)에 `D-번호`로 남기고 명세, 코드, QA 순서로 반영합니다.
- 정할 것과 고칠 것은 [열린 이슈](https://github.com/2026-2-software-system-design-11/planning-pet-app/issues)에 있습니다.

## 협업 규칙

이슈, 브랜치, 커밋, PR 규칙은 조직 공통 [CONTRIBUTING.md](https://github.com/2026-2-software-system-design-11/.github/blob/main/CONTRIBUTING.md)를 따릅니다.
작업 브랜치는 `develop`에서 따고 `develop`으로 PR을 엽니다. `main`은 `develop`에서 오는 릴리스 PR로만 바뀝니다.
커밋은 줄 수가 아니라 뜻으로 나누고, 커밋마다 `./gradlew build`와 `prototype/check.sh`가 통과해야 합니다(#207).
