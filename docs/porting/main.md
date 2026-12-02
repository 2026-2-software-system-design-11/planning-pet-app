# 단위 S2. Main 잇기

[본 구현으로 옮기기](README.md) 1절 표의 단위 S2 가운데 `Main` 잇기(#434)다. `Main`이 06 21번 `load`로 데이터를 읽고 결과에 따라 메인 창, 반려동물 고르기 창, 못 읽음 창으로 갈린다(02 UC-01). 기준은 02 UC-01과 UC-17, 06 15번, 21번, 22번, 23번, 30번, 07 실행 모드, [seq-uc01](../spec/diagrams/seq/seq-uc01.puml), [seq-uc17](../spec/diagrams/seq/seq-uc17.puml), 프로토타입 `app/Main`의 `main`과 `create`다. 프로토타입은 목 데이터만 읽어 `load`가 없으므로 읽기 갈래는 비교 기준이 없고(porting/README.md "프로토타입과 본 구현") 06 검사 줄과 아래 경계 줄이 기준이다. 갈래가 띄우는 창은 앞 단위가 만들었다. 메인 창 틀은 S1d([frame.md](frame.md)), 30초 타이머는 S1([app-window.md](app-window.md)), 고르기 창과 저장 실패 창은 S2m(#435, [pick.md](pick.md)), 못 읽음 창은 S2l([unreadable.md](unreadable.md))이다.

이 단위가 옮기지 않는 것: `--autostart`로 창 없이 트레이로 시작하기는 S11c(#537, [tray.md](tray.md))가 옮겼다. 그 전까지 `--autostart`도 창을 띄웠다. 하나만 실행(24번 `SingleInstance`)은 S11a(#522, [tray.md](tray.md))가 `main`에 이었다. 메인 창 닫기는 25번이 S11이라 S11c(#537) 전까지 앱을 끝냈다([frame.md](frame.md)). 예시로 둘러보기는 C5다.

07 안에서 정한 것과 그 까닭:

- **갈래는 `Main.start(store, folder, clock, shell, autostart)`이 한다(`autostart`는 S11c #537).** `main`은 데이터 폴더를 정하고(`dataFolder`) `Theme.install`과 `AppIcon.install`(#714, [frame.md](frame.md) 3절)을 부른 뒤 Swing 스레드에서 `start`에 `SqliteDataStore`, 컴퓨터 시계, 실제 창을 띄우는 `shell`을 넘긴다(07 실행 모드). 검사는 `start`에 `@TempDir` 폴더의 저장소나 바꿔 끼운 저장소, 고정 시계, 창을 띄우지 않고 부른 차례를 적는 `shell`을 넘긴다.
- **창을 띄우고 앱을 끝내는 일은 `Main` 안의 작은 interface `Shell` 뒤에 둔다.** 못 읽음 창, 고르기 창, 메인 창을 띄우기, 30초 타이머 켜기, 저장 실패 창, 끝내기다. 검사는 headless라 창을 만들 수 없고(D-108), `System.exit`를 부르면 검사가 끝나 버린다. 실제 구현은 `UnreadableDialog.show`, `PickDialog.dialog`, `AppWindow.frame`, `Tray.start`, `AppWindow.saveFailed`, `System.exit`를 부르기만 한다. 07은 `Main`의 정적 메서드만 그렸고 `Shell`은 `Main` 안에서만 쓰여 클래스를 더하지 않는다.
- **메인 창을 여는 차례는 프로토타입과 같다.** `AppWindow`와 `DayWatcher`를 만들고, `Theme.clear`를 데이터 변경 알림마다 다시 걸고 한 번 부른 뒤(프로토타입 `create`, [frame.md](frame.md)), 창을 띄우고, 15번 `onWindowShown`을 부르고, 30초 타이머를 켠다(프로토타입 `main`). 메인 창에 넣을 화면(홈, 일정관리 같은 것)은 S3부터 더한다.
- **S11b(#524)부터 메인 창을 여는 차례에 트레이 달기가 더해진다.** 2절 "부른 차례"의 메인 창 앞에 트레이가 붙는다. S11c(#537)가 그 앞에 Cmd+Q를, 메인 창 뒤에 앞으로를 더한다([tray.md](tray.md)).
- **첫 실행은 빈 `AppData`이고 고르기 창과 메인 창이 `AppController` 하나를 같이 쓴다.** 07 seq-uc01의 "첫 실행이면 빈 AppData"다. 프로토타입 `apply`는 고르기 창용 controller를 따로 만들지만, 본 구현은 저장소가 지난 저장 값을 기억해 바뀐 행만 쓰므로(07 저장 형식) 같은 저장소와 controller를 쓴다.
- **고르기 창을 닫으면 종료 코드 0으로 끝낸다.** 프로토타입 `Main`이 `System.exit(0)`이다. 아무것도 저장하지 않았으므로 파일은 생기지 않는다(05 반려동물 고르기 창).
- **못 읽음 창에서 확인을 누르면 종료 코드 1로 끝낸다.** 06, 07, 05가 정하지 않았고 프로토타입에도 없어 메인 에이전트가 골랐다. 못 읽음 창 뒤에 끝나는 것은 오류로 끝나는 것이고, 화면에 보이는 차이는 없으며, `Main`은 이미 `--data-dir` 오류에 0이 아닌 2로 끝낸다는 까닭이다. 명세의 규칙이 아니다. 파일 자리는 데이터 폴더의 `planningpet.db`이고, 저장소의 파일 이름 `SqliteDataStore.FILE`을 `Main`이 읽도록 연다.
- **저장 실패 창은 `AppController`의 `errors`로 넘긴다.** 07 "controller는 창을 모른다"대로 view의 `AppWindow.saveFailed`다. 그래서 고르기 창의 바로 시작(UC-17 4a)과 창이 보일 때의 연속 접속(UC-01 4a)이 저장에 실패하면 이 창이 뜬다.

## 1. 화면에서 따라 할 단계

`java -jar build/libs/planning-pet-app.jar --data-dir 폴더`로 연다([build.md](build.md)).

1. 빈 폴더로 열면 제목 "플래닝펫 시작"인 반려동물 고르기 창이 뜨고 메인 창은 뜨지 않는다. 폴더에 `planningpet.db`가 생기지 않는다(UC-01 2a, T-STORE-2).
2. 강아지 카드를 누르고 이름 칸을 비운 채 "바로 시작"을 누르면(이름 칸의 Enter도 같다) 고르기 창이 닫히고 제목 "플래닝펫 (Planning Pet)"인 메인 창이 뜬다. 연속 접속은 "1일"이고, 펫 말은 "처음 만났네! 나는 바둑이야. 수업부터 넣어 볼까?"다(T-BRF-6). 이 말을 보이는 홈 화면은 S3이다.
3. 1에서 창의 닫기 버튼을 누르면 앱이 끝나고 `planningpet.db`가 생기지 않는다. 다시 열면 고르기 창이 또 뜬다(05 반려동물 고르기 창).
4. 2의 폴더로 다음 날 다시 열면 고르기 창 없이 메인 창이 뜨고 연속 접속이 "2일"이다(UC-01 기본 흐름, T-BRF-1).
5. 폴더에 다른 프로그램의 파일을 `planningpet.db`로 두고 열면 못 읽음 창이 뜬다([unreadable.md](unreadable.md) 1절). 확인을 누르면 앱이 끝나고 파일은 바이트 하나 바뀌지 않는다(UC-01 2b, T-STORE-3).
6. 저장할 수 없을 때 1의 바로 시작을 누르면 "저장하지 못했어요" 창에 "반려동물 고르기 저장에 실패해서 바꾸기 전으로 돌렸어요."가 보이고 메인 창은 뜨지 않는다(UC-17 4a). 4에서 저장할 수 없으면 "연속 접속 저장에 실패해서 바꾸기 전으로 돌렸어요."가 보이고 메인 창은 뜬다(UC-01 4a).

## 2. 입력의 경계와 결과

프로토타입 결과는 [pick.md](pick.md)의 #435와 같은 버리는 Java 파일(프로토타입의 마지막 변경 `2ac06b6`, JDK 21.0.11, macOS)에서 얻었다. 고르기 창의 `apply` 뒤에 `Main.create`로 앱을 만들어 `windowShown`을 불렀다. 지금은 11-16(월) 10:00이다. 읽기 갈래는 프로토타입에 `load`가 없어 "없음"이고, 끝내는 줄은 프로토타입 코드를 읽은 결과다("코드"로 적는다). `build.md`의 E-MAIN-1~10(실행 인자)에 이어 번호를 붙인다. "부른 차례"는 `shell`에 온 일이다. 결과는 `MainStartTest`가 번호 이름의 테스트로 확인한다.

| 번호 | 입력과 경계 | 넣은 값 | 프로토타입 결과 | 본 구현 |
|---|---|---|---|---|
| E-MAIN-11 | 읽음 | 고양이 "나비", `lastOpenDay` 11-15, 연속 5일인 데이터를 돌려주는 저장소 | 없음 | 부른 차례 메인 창, 저장, 타이머. 15번이 불려 연속 6일, `lastOpenDay` 11-16(T-BRF-1). 창 바탕 안의 카드 밖 패널이 투명하고, 하나를 불투명하게 바꾼 뒤 데이터 변경 알림이 오면 다시 투명하다 |
| E-MAIN-12 | 읽음, 저장 실패 | E-MAIN-11의 데이터를 돌려주고 저장은 늘 실패하는 저장소 | 없음 | 부른 차례 메인 창, 저장 실패 창 "연속 접속 저장에 실패해서 바꾸기 전으로 돌렸어요.", 타이머. 연속 5일, `lastOpenDay` 11-15 그대로(UC-01 4a) |
| E-MAIN-13 | 첫 실행 | 빈 폴더 | 없음(목 데이터) | 부른 차례 고르기 창. 펫 없음, 폴더에 파일 없음 |
| E-MAIN-14 | 첫 실행, 바로 시작 | 빈 폴더, 강아지, 빈 이름, 바로 시작 | 강아지 "바둑이", "처음 만났네! 나는 바둑이야. 수업부터 넣어 볼까?", 연속 1일 | 같음. 부른 차례 고르기 창, 메인 창, 타이머. 다시 읽으면 강아지 "바둑이" 하나, 연속 1일, `lastOpenDay` 11-16. 첫 말은 15번의 `FIRST_RUN`이고 그 글은 T-BRF-6 테스트(`AppControllerShownTest`, `PetControllerTest`)가 본다 |
| E-MAIN-15 | 첫 실행, 닫기 | 빈 폴더, 고르기 창의 닫기 버튼 | `System.exit(0)`, 저장 없음(코드) | 같음. 부른 차례 고르기 창, 끝내기 0. 폴더에 파일 없음 |
| E-MAIN-16 | 첫 실행, 저장 실패 | 첫 실행을 돌려주고 저장은 늘 실패하는 저장소, 바로 시작 | 없음 | 부른 차례 고르기 창, 저장 실패 창 "반려동물 고르기 저장에 실패해서 바꾸기 전으로 돌렸어요.". 메인 창 없음, 펫 없음 |
| E-MAIN-17 | 첫 실행, 예시로 둘러보기 | 빈 폴더, 예시로 둘러보기 | 펫과 예시 일정을 넣고 메인 창(`apply(s, true)`) | 같음(C5b부터, [examples.md](examples.md)). 부른 차례 고르기 창, 메인 창, 타이머. 다시 읽으면 고양이 "나비" 하나와 일정 21개, `sampleIds` 21개 |
| E-MAIN-18 | 못 읽음 | 폴더에 sqlite가 아닌 `planningpet.db`(글 "not a db") | 없음 | 부른 차례 못 읽음 창(`NOT_DATA_FILE`, 폴더의 `planningpet.db`), 끝내기 1. 파일 바이트 그대로, 폴더에 다른 파일 없음(T-STORE-3) |
| E-MAIN-19 | 못 읽음, 높은 형식 번호 | 형식 번호 99인 빈 sqlite `planningpet.db` | 없음 | 부른 차례 못 읽음 창(`NEWER_VERSION`), 끝내기 1. 파일 바이트 그대로, 폴더에 다른 파일 없음(T-STORE-4) |
