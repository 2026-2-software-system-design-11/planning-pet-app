# 단위 C2. 끌어 놓기와 되돌리기

[본 구현으로 옮기기](../porting.md) 1절 표의 단위 C2(끌어 놓기와 되돌리기)다. 07의 `TaskBook.placeAt`, `dropRange`, `dropStart`([class-schedule](../diagrams/class-schedule.puml))와 `TaskController.placeAt`, `undoPlace`([class-schedule-rules](../diagrams/class-schedule-rules.puml))를 옮기고, 일정관리 목록 줄과 시간표의 끌기 몫을 더한다. 기준은 05 일정관리 "끌어 놓기", 06 4번의 끌어 놓기와 T-EDIT-17~T-EDIT-28, 40, 50~53, D-42, D-87, D-99, 07 [seq-uc05-drag](../diagrams/seq-uc05-drag.puml), 프로토타입 `schedule/model/TaskBook`의 `dropStart`, `dropRange`, `keep`, `placeAt`, `schedule/controller/TaskController`의 `Drop`, `blocked`, `drop`, `schedule/view`의 `DropNote`(86줄), `DragReturn`(75줄), `DragCursors`(57줄), `TimetablePanel`과 `TaskRows`의 끌기 줄이다. 쪽 안내는 [docs/pages/schedule.md](../pages/schedule.md)다.

C2는 05 일정관리 안의 일이라 일정관리 쪽 안내를 잇는다. 프로토타입 몫은 약 535줄이고 테스트까지 짐작하면 약 1,860줄이라 여섯으로 나눴다. `TaskController`(#507)에 기대는 몫은 C2b 하나에 모아 맨 뒤에 둔다.

| 몫 | 이슈 | 옮기는 것 |
|---|---|---|
| C2a | #637 | 이 기록 파일, `TaskBook.dropStart`(30분 내림과 당김), `dropRange`(놓을 날), `placeAt`(놓기), 패키지 안 `span`을 public으로 |
| C2c | #638 | 놓은 자리 옆 글 상자 `DropNote`(글, "되돌리기", 5초와 3초 타이머, 마우스를 올린 동안 멈춤, 자리 고르기), `TimetablePanel`의 `note`, 주를 옮기거나 다른 화면으로 가면 닫힘 |
| C2d | #639 | 끄는 동안의 시간표(`Spot`, `spotAt`, `drag`, `dragTo`, `dragText`, 흐린 날, 따라오는 상자, 끝 띠의 굴리기)와 마우스 모양 `DragCursors` |
| C2e | #640 | 놓은 뒤 글 상자 자리(`dropped`, `blockRect`)와 시간표 밖에 놓을 때 돌아가는 상자 `DragReturn` |
| C2f | #641 | 목록 줄 끌기(`TaskRows`의 `lifted`, `draggable`, `onTable`), `ScheduleScreen`이 목록에 시간표를 넘기고 놓기 함수 필드 둘을 둠 |
| C2b | #642 | `TaskController.placeAt`, `undoPlace`, `Main.open`이 놓기 함수 필드를 채움. #507(`TaskController`)과 S4 O1(저장에 실패했을 때 돌려줄 값)을 기다리고, 아래 "C2b 전에 정할 것" 둘이 정해져야 한다 |

이 단위가 옮기지 않는 것:

- 시각 고치기 창으로 시각 정하기는 S5e, S5f([schedule.md](schedule.md))다. 끌어 놓기는 그 핵심 길에 더한 짧은 길이다(porting.md 1절 "편의 기능은 끝이다").
- 겹침 묻기 `TaskBook.overlap`은 M4([task-add.md](task-add.md)), 뒤 사본 고르기 `laterCopies`는 M6([task-edit.md](task-edit.md))이 옮겼다. C2b는 놓을 날과 시각으로 만든 `TaskDraft`를 `overlap`에 넘긴다.
- 끌기를 키보드로 하는 길은 프로토타입과 05에 없다. 같은 결과는 시각 단추와 시각 고치기 창으로 낸다.

07 안에서 정한 것과 그 까닭:

- **`dropRange(task, today)`는 07의 `List<LocalDate>`라 기간 할 일이면 [첫날, 마감] 둘, 아니면 [첫날] 하나를 돌려준다.** 프로토타입은 끝날 자리에 null을 둔 배열이었다. 마감이 지난 기간 할 일은 프로토타입처럼 첫날이 끝날보다 뒤인 둘이다.
- **`dropStart`는 인스턴스 메서드다.** 07은 static 메서드에 `{static}`을 붙이는데(class-schedule-rules의 `DefaultDates`, `AutoPlacer`) `dropStart`에는 없다. develop의 `timeText`도 같은 꼴이다. 프로토타입은 static이었다.
- **끄는 동안 상자에 보이는 짧은 까닭("지난 날", "{월}/{일}~{월}/{일}만 돼요")은 view의 `TimetablePanel`이 만든다(C2d).** 07에 이 글을 만드는 메서드가 없고, `TaskController`(#507)가 없어도 끌기 화면이 써야 한다. 05 일정관리 "끌어 놓기"의 화면 글이라 view에 두고 `dropRange`와 앱의 오늘로 만든다. 프로토타입은 `TaskController.blocked`였다. 놓은 뒤의 글은 07 seq-uc05-drag 1f대로 `TaskController.placeAt`이 돌려준다(C2b).

C2b 전에 정할 것:

- **`TaskController.placeAt`이 받는 분.** 07은 `TaskRows`가 `dropStart`로 당긴 시작을 넘긴다. 06 4번의 당긴 글("다음 날 04:00까지 끝나야 해서 {시작}에 놓았어요")을 고르려면 손을 놓은 자리의 분이 있어야 하는데, 당긴 시작만으로는 당겼는지 알 수 없다. 60분 일을 03:00(다음 날) 자리에 놓으면 당기지 않은 03:00이고 03:40 자리에 놓으면 당긴 03:00이다(T-EDIT-18). 프로토타입 `drop`은 손 자리의 분을 받았다. 07을 고쳐 손 자리의 분을 받을지, 07대로 두고 당긴 글을 view가 만들지 정한다. 어느 쪽이어도 `TaskBook.placeAt`은 당긴 시작을 받으므로 C2a의 꼴은 바뀌지 않는다.
- **놓기 전 값을 들고 있는 곳.** 07 `undoPlace()`는 인자가 없고, `Task`의 세터는 `schedule.model` 패키지 안이라 controller가 부를 수 없다. `TaskBook`에 놓기 전 값을 적고 돌리는 메서드를 더해 07에 그릴지(프로토타입 `keep` 꼴), 07대로 두고 `undoPlace`가 `update(task, draft, ONLY_THIS)`를 사본마다 부를지 정한다. C2a는 07이 지금 그린 대로 옮겨 되돌리는 메서드를 두지 않는다.
