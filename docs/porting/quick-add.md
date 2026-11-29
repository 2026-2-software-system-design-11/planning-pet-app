# 단위 C4. 빠른 추가

[본 구현으로 옮기기](../porting.md) 1절 표의 단위 C4(빠른 추가)다. 홈 목록 아래 빠른 추가 칸의 Enter와 "추가"가 07 [seq-uc04](../diagrams/seq-uc04.puml)대로 `DefaultDates.forAdd`로 날을 고르고 기본값 초안을 만들어 `TaskController.add`([class-schedule-rules](../diagrams/class-schedule-rules.puml))에 넘긴다. 기준은 02 UC-04, 05 메인 "빠른 추가"와 입력 항목 5, 06 2번 T-VAL-1, 3번, 14번 T-DEF-1, 16번 `ADDED`, 22번, D-40, D-54, 프로토타입 `home/view/MainScreen.quickAdd()`와 `schedule/controller/TaskController.quickAdd`다. 쪽 안내는 [README 홈](../../README.md#홈)이다.

칸의 모양, 100자 막기, "추가" 흐림은 S3ab, S3ac([home.md](home.md))가 옮겼고, 넣는 규칙은 S4d(#507)의 `TaskController.add(draft, ask)`가 이미 한다. 프로토타입 몫은 약 20줄이고 테스트와 문서까지 짐작하면 약 454줄이라 둘로 나눴다.

| 몫 | 이슈 | 옮기는 것 |
|---|---|---|
| C4a | #700 | README 쪽 안내 "### 홈", 이 기록 파일, `MainScreen.onQuickAdd`와 칸과 "추가"의 듣는 이, 넣었으면 칸 비우기, `Main.open` 잇기(E-MAIN-36) |
| C4b | #701 | 저장 실패(UC-04 3a), 펫 말(T-TALK-23, T-TALK-30의 빠른 추가 몫), 남은 경계 줄, 열린 선택 O1과 O2 |

이 단위가 옮기지 않는 것:

- 프로토타입 `TaskController.quickAdd`는 07에 없다(home.md S3ab "옮기지 않는 것"). 홈은 일정 입력 창과 같은 `add`를 부른다.
- 넣은 뒤 펫 말(`ADDED`)과 다시 세기는 S4d, 홈 밖에서 넣은 말을 홈 말풍선에만 남기는 일은 S5g(#692)가 옮겼다. 빠른 추가는 홈에서만 넣으므로 `fromHome`이 참이다.
- 제목 속 시각 읽기("3시 과제"를 시각 있는 할 일로)는 05와 06에 없어 옮기지 않는다([qa/blind/expectations.md](../qa/blind/expectations.md) 14줄의 예상).

07 안에서 정한 것과 그 까닭:

- **넣는 일은 `MainScreen`의 함수 필드 `onQuickAdd`(`Predicate<TaskDraft>`)로 받는다.** 07 class-home-settings의 `MainScreen ..> TaskController`를 S3ac와 S4m의 `openAdd`처럼 함수 필드로 지킨다. 생성자를 바꾸면 홈 화면 테스트 여럿이 함께 바뀐다. 처음 값은 거짓(아무것도 넣지 않음)이고 `Main.open`이 채운다.
- **초안은 `MainScreen`이 만든다.** seq-uc04가 `MainScreen`이 `forAdd(MAIN, selected, shownStart, today)`를 부르고 "선택된 날짜, 30분, 유형 기타, 시각 없음"의 값을 만든다고 그렸다. 값은 프로토타입 `book.add(TASK, title, date, null, 30, "", null)`과 같다(할 일, 기타, 시각과 마감과 반복 없음, 메모 빈 글).
- **빈 칸과 앞뒤 공백은 `validate`와 `TaskBook.add`에 맡긴다.** 칸 글을 그대로 넘기고, 빈 제목은 `validate`의 "제목을 써 주세요"로 `add`가 거짓을 돌려주어 저장도 알림도 없다(UC-04 1a). 앞뒤 공백은 `add`가 지운다(06 2번, 3번). 화면에 따로 빈 칸 판단을 두지 않는다.
- **겹침 물음은 일정 입력 창과 같은 `TaskDialog.askOverlap`을 넘긴다.** 시작 시각이 없어 `TaskBook.overlap`이 null이라 불리지 않는다(04 UC-04). `add`의 꼴을 바꾸지 않으려는 것이다.

## C4a. 빠른 추가 잇기

`MainScreen`에 `onQuickAdd`와 초안 만들기를 두고, 칸의 Enter와 "추가"에 같은 듣는 이를 단다(D-40). 함수가 참이면 칸을 비우고, 거짓이면 칸 글을 그대로 둔다(05 입력 항목 5 "저장에 실패하면 칸에 제목을 남긴다"). `Main.open`이 `TaskController.add`로 채운다. 06 줄은 T-VAL-1의 화면 몫과 T-DEF-1의 빠른 추가 몫이다.

### 1. 화면에서 따라 할 단계

1. 오늘 11-14(토)에 홈 빠른 추가 칸에 "  과제  "를 쓰고 Enter를 누르면 목록 "시각 없는 할 일" 맨 아래에 "과제" 30분이 들고 칸이 빈다. "추가"는 다시 흐려진다([UF-7-3](../user-flows.md)(1)).
2. 칸에 "새 일"을 쓰고 "추가"를 눌러도 같다.
3. 달력 20을 누르고 "과제"를 넣으면 11-20 목록에 든다.
4. 칸을 비우거나 공백만 쓰고 Enter를 누르면 아무 일도 없고 칸 글이 그대로다.

### 2. 입력의 경계와 프로토타입 결과

프로토타입 결과는 `prototype/src/planningpet/home/view/MainScreen.java`의 `quickAdd()`와 `TaskController.quickAdd`, `TaskBook.add`의 일곱 인자 꼴을 읽어 적었다(돌리지 않았다). 따로 적지 않으면 오늘은 11-14(토) 15:23이고, 11-14에 "보고서" 10:00 60분과 시각 없는 "토익 공부"가 있다. "본 구현" 칸은 `QuickAddTest`, `MainScreenTest`, `MainStartTest`의 번호 이름 테스트가 확인한다.

| 번호 | 입력과 경계 | 넣은 값 | 프로토타입 결과 | 본 구현 |
|---|---|---|---|---|
| T-VAL-1 | 화면 몫(앞뒤 공백) | "  과제  "를 쓰고 Enter | 11-14에 "과제" 30분 할 일이 들고 칸이 빈다 | 같음 |
| T-DEF-1 | 빠른 추가 몫(고른 날) | 달력 20을 고르고 "과제"를 넣음 | 11-20에 든다 | 같음 |
| E-QUICK-1 | 빈 칸과 공백뿐인 칸 | 빈 칸에서 Enter, 이어서 "   "을 쓰고 Enter | `quickAdd`가 거짓이라 아무것도 넣지 않고 칸 글 그대로. "추가"는 흐려 누를 수 없다 | 같음. 함수는 두 번 불리고 `validate`가 막아 저장 0번, 알림 0번 |
| E-QUICK-2 | 넣는 값 | "새 일"을 쓰고 Enter | 할 일, 기타, 11-14, 시각 없음, 30분, 메모 빈 글, 마감과 반복 없음 | 같음. 초안의 오늘은 11-14, 다음 날 아님, 수정 아님 |
| E-QUICK-3 | "추가"와 Enter | "새 일"을 쓰고 "추가", 다시 "새 일"을 쓰고 Enter | 둘 다 같은 `put`을 한 번씩 불러 "새 일"이 둘 든다 | 같음. 함수가 같은 초안을 한 번씩 받는다 |
| E-QUICK-4 | 넣은 뒤 | "새 일"을 쓰고 Enter | 칸이 비고 "추가"가 흐려지며 목록 "시각 없는 할 일" 맨 아래에 "새 일" | 같음. 저장 1번, 알림 1번 |
| E-QUICK-5 | 함수가 거짓 | 함수가 늘 거짓, "새 일"을 쓰고 "추가" | 프로토타입은 빈 글과 101자 이상만 거짓이고 칸 글 그대로 | 같음. 칸에 "새 일", "추가"는 진하다 |
| E-SCREEN-13 | 듣는 이 | 칸과 "추가"의 듣는 이 수. 처음 함수로 "새 일"을 쓰고 Enter | 칸과 "추가"에 하나씩 | 같음. 처음 함수는 거짓이라 칸 글과 목록이 그대로다 |
| E-MAIN-36 | 앱 창 잇기 | 앱 창 11-16 10:00에 홈 칸 "과제"를 쓰고 Enter | 11-16에 "과제"가 들고 펫이 "'과제' 넣었구나! 오늘 남은 일 1개야." | 같음. 저장 1번, 칸이 빈다 |

알게 된 것:

- 빈 칸에서 Enter를 누르면 본 구현도 함수를 부른다. 프로토타입은 `quickAdd`가, 본 구현은 `add`의 `validate`가 거짓을 돌려주어 보이는 결과(칸 글 그대로, 저장과 알림 없음)는 같다(E-QUICK-1).
- 프로토타입 `quickAdd`는 일곱 인자 `add`라 검사(`TaskCheck`)를 거치지 않고 본 구현은 `validate`를 거친다. 빠른 추가 값에서 `validate`가 막는 것은 빈 제목과 100자 넘는 제목뿐이고 칸이 먼저 100자에서 막아 보이는 결과는 같다. 이모지 제목만 E-SCREEN-11의 "일부러 다름"을 따라 100개까지 든다(C4b E-QUICK-8).
- 테스트는 새 `QuickAddTest`에 두었다. `MainScreenTest`의 `screen()`은 저장을 세지 않고 `rows()`는 private이라, 저장 횟수를 보려고 `MemoryStore`로 홈을 다시 만들고 목록 글 도우미를 짧게 다시 두었다.
