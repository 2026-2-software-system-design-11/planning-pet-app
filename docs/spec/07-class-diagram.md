# 07. 클래스 다이어그램

본 구현(`src/`)의 클래스 설계다. [06 함수 명세](06-functions.md)의 1~33번 함수는 그 함수가 붙은 클래스의 메서드로, 06 "데이터" 절의 값은 그 값을 가진 클래스의 필드로 그렸다. 패키지는 도메인별로 나누고 도메인 안을 `model`, `view`, `controller`, `store` 층으로 나눈다(D-46, D-109). 표기는 수업 슬라이드 "0. Diagrams"를 따른다.

## 읽는 법

| 표기 | 뜻 |
|---|---|
| 칸 셋 | 위에서부터 클래스 이름, 필드(`이름 : 타입`), 메서드(`이름(인자 : 타입) : 돌려주는 타입`) |
| `-`, `+`, 밑줄 | private, public, static. 필드는 모두 private이고 메서드로만 바꾼다(D-109) |
| `<<record>>`, `<<enum>>`, `<<interface>>` | 값 묶음, 값 목록, 인터페이스 |
| 실선 화살표와 수 | 단방향 연관과 다중성(`1`, `0..*`, `1..2`) |
| 점선 화살표 | 의존(인자나 지역 변수로 쓴다) |
| 채운 마름모 | 합성(전체가 없어지면 부분도 없어진다) |
| 점선과 빈 삼각형 | 실현(인터페이스를 구현한다) |

- 값을 읽기만 하거나 값 하나만 바꾸는 메서드(`getTitle` 같은 것)는 그리지 않았다. view 클래스는 이름만 그렸다. 화면의 글과 동작은 05와 06에 있다. 모든 view가 쓰는 `common.view`(디자인 시스템의 색과 부품)는 둥근 입력칸 `RoundField`만 그렸고, 펫 그림은 입구 `PetRigArt`(수채화 파츠 그림, D-124. 안의 나눔은 06 34번) 상자 하나로, 앱 로고와 아이콘의 옛 도형 얼굴은 `PetArt` 상자로 그렸다.
- 함수가 돌려주는 값 묶음(`DayPlan`, `Rate` 같은 것)과 연관이 없는 값 목록은 상자 없이 타입으로만 적었다. 내용은 06의 그 함수 출력 절에 있다. 메서드를 가진 값 묶음 `TaskDraft`(2번 입력)와 `Overlap`(3번 겹침 묻기의 결과)은 상자로 그렸다.
- 다른 도메인의 클래스는 `planningpet.app.model.AppData`처럼 패키지 이름을 붙인 상자로 그렸다.

## 층과 의존 방향

D-109의 방향(view에서 controller와 model, controller에서 model, store에서 model)은 층을 건너는 의존에 쓴다. 같은 층 안의 의존은 도메인이 달라도 된다. 06 읽는 법이 이미 그렇게 쓴다. 홈 view는 다른 도메인의 view를 담고, 도메인 controller는 바꾸는 일을 22번 `AppController.change`로 감싸고, 보상 model은 일정 model의 `Task`를 바꾼다. 그래서 controller가 부르는 저장과 운영체제 일은 model 층의 인터페이스로 둔다. 저장은 `app.model.DataStore`를 `app.store.SqliteDataStore`가 구현하고(D-08, D-111의 "인터페이스 뒤"), 컴퓨터 켤 때 실행은 `settings.model.Autostart`를 `settings.store.OsAutostart`가 구현한다. 진입점 `Main`은 층 밖(`planningpet.app`)에서 이것들을 만들어 잇기만 하므로 화살표를 그리지 않았다.

## 그림

| 도메인 | 그림 |
|---|---|
| 일정 model | ![일정 model](diagrams/class/class-schedule.png) |
| 일정 규칙, controller, view | ![일정 규칙](diagrams/class/class-schedule-rules.png) |
| 보상 | ![보상](diagrams/class/class-reward.png) |
| 펫 | ![펫](diagrams/class/class-pet.png) |
| 상점, 통계 | ![상점과 통계](diagrams/class/class-shop-stats.png) |
| 앱 | ![앱](diagrams/class/class-app.png) |
| 홈, 설정, 공통 | ![홈, 설정, 공통](diagrams/class/class-home-settings.png) |

## 나눈 까닭과 버린 안

- **데이터는 `AppData` 하나에 모은다.** 06 "데이터" 표의 `AppData` 값을 필드로 갖고, 일정은 `TaskBook`, 펫은 `PetState`로 담는다. sqlite 파일 하나(D-111)를 그대로 옮긴 꼴이라 저장은 `AppData` 하나를 쓰고 읽는다. 22번의 되돌리기는 `copy`와 `restore`가 한다. 버린 안: 도메인마다 데이터 클래스를 두기. 06 표의 대상과 달라지고, 저장할 때 다시 모아야 한다.
- **규칙 클래스는 `AppData`를 받는다.** `Rewards`, `Visits`, `Shop`, `Room`, `Stats`는 포인트, 출석, 아이템처럼 펫 둘이 함께 쓰는 값을 바꾸거나 센다(D-48). 그래서 이 도메인 model과 `app.model`은 서로를 안다. 버린 안: 값마다 좁은 인터페이스를 두어 끊기. 클래스가 값의 수만큼 늘고 얻는 것이 그림의 화살표 몇 개뿐이다.
- **펫 말풍선 `Bubble`은 `AppData` 밖에 둔다.** 펫 말은 저장할 데이터가 아니다(06 읽는 법). `AppController`가 22번에서 다시 세기(D-106)를 판단하고, 홈과 나의 방 view가 읽는다. 나의 방 말풍선에 한 번 하는 말(`BOUGHT`, `ADOPTED`)도 `roomLine`에 두어 창 없이 검사한다(D-109). controller가 `AppController.sayInRoom`으로 넣고 다음 변경 때 비우며, `RoomView`는 그 말이 없으면 하트를 그린다. 일정관리에서 넣은 일의 `ADDED`(D-94)도 controller가 `AppController.sayAtHome`으로 넣는다. 홈 말풍선에만 다시 쓴 말로 두고(06 16번 다시 세기 3), 그 변경의 다시 세기가 그 말을 덮지 않는다.
- **controller는 창을 모른다.** 확인을 묻는 일은 인자로 받는다. `TaskController.add`, `update`, `placeAt`의 `ask`(3번 겹침 묻기)와 `update`, `placeAt`의 `chooseScope`(반복 사본일 때만 부르는 범위 물음, 취소면 null. 3번이 겹침을 먼저, 범위를 나중에 묻는다), `clearSamples`의 `confirm`(31번 확인 창), `AppController`의 `errors`(22번 저장 실패 창)는 view가 넘긴 함수다. 버린 안: controller가 `JOptionPane`을 부르기. controller에서 view로 가는 의존이 생기고 창 없이 검사할 수 없다.
- **끌어 놓기는 손을 놓은 자리의 분을 받고, 되돌릴 값은 `TaskBook`이 든다.** `TaskController.placeAt`은 그 분을 받아 안에서 `dropStart`를 부른다. 4번의 당긴 글을 고르려면 내린 분과 당긴 시작을 견주어야 하기 때문이다. 변경 안에서 `TaskBook.keep(task, scope)`가 놓을 날마다 `id`와 놓기 전 날짜, 시작 시각, 다음 날, 걸리는 시간(이후 반복 모두면 함께 바뀌는 끝내지 않은 뒤 사본까지)을 `PlaceUndo`에 적고 `placeAt`이 놓은 값을 더한다. `undoPlace()`가 놓은 값 그대로인 날만 돌리고 되돌린 뒤의 글을 돌려준다(D-138). 저장에 실패하면 적은 것을 버려야 하고 이 앱의 변경인지는 변경 안에서만 알 수 있어, `AppController.change`가 변경을 `watchUndo`로 감싸고 저장한 뒤 돌려받은 함수를 부른다. `Task`의 세터는 model 패키지 안이라 controller가 부를 수 없고, 돌릴 값은 4번이 정한 규칙이라 model에 둔다(D-109). `TaskBook.placeAt`은 놓인 일을 돌려준다. 그 날이 지워졌거나 끝나 뒤 사본만 놓였으면 그 첫 사본이고 놓인 것이 없으면 null이다(D-137). 버린 안: 당긴 시작을 받고 당긴 글은 view가 만들기. 4번의 글이 두 곳에 나뉜다. `undoPlace`가 사본마다 `update(task, draft, ONLY_THIS)`를 부르기. 기간 할 일의 날짜와 첫날, 마감을 사본마다 따로 보아야 한다. `AppData.copy`로 앱 데이터 전체를 적어 두기. 놓은 뒤 5초 안에 한 다른 일(체크와 포인트)까지 되돌린다.
- **일정 model은 앱의 오늘을 값으로 받는다.** `TaskBook`은 생성자에서 일정 목록, 넣은 순 번호를 주는 `nextSeq`, 앱의 오늘을 주는 `today`(`AppData.today()`를 부르는 함수)를 받는다. 겹침(`overlap`), 그날 목록(`dayPlan`), 주의 목록(`untimedOfWeek`)은 시간표에 놓인 일정을 `Task.onTimetable(today)`로 고르는데, `overlap(draft, self)`에는 오늘 인자가 없고 `TaskDraft.today`는 끝낸 일과 마감이 지난 일을 고칠 때 `null`이기 때문이다(D-99). `onTimetable`의 인자는 보는 날이 아니라 앱의 오늘이다. 못 끝낸 계획(D-67)은 오늘에 따라 시간표에서 빠진다. 까닭은 [porting/task-add.md](../porting/task-add.md)에 있다.
- **`TaskDraft`는 검사에 쓰는 값을 모두 갖는다.** 06 2번의 입력에 더해 시각을 정해 둔 날 `placed`, 앱의 오늘 `today`, 수정 창의 값인지 `editing`(반복 칸을 검사하지 않는다, D-42), 시각 고치기 창의 값인지 `timeOnly`를 값으로 둔다. 검사에 쓰지 않는 것은 `seen`(창을 열 때 기간 할 일이 놓여 있던 시작) 하나이고 덮은 칸(D-148)을 잴 때만 본다. 기간 할 일의 수정 창은 시작 시각 없이 열려 `opened`만으로는 다른 앱이 시각을 바꿨는지 알 수 없다. 버린 안: `opened`의 시작 시각에 넣기. 기간을 켠 채 저장하는 것이 시각을 뺀 것이 되어 저장되는 값이 바뀐다. 06 2번이 `validate()`를 인자 없이 적었고, `update`는 07 시퀀스(seq-uc05)대로 두 창을 같은 `update(task, draft, scope)`로 받아 `timeOnly`로 가른다. 까닭은 [porting/task-check.md](../porting/task-check.md), [porting/repeat.md](../porting/repeat.md), [porting/task-edit.md](../porting/task-edit.md)에 있다.
- **창의 저장은 창을 열 때의 값을 함께 넘긴다.** `TaskController.update`의 `opened`와 `applyWear`의 `worn`이다(D-131). 최신 값은 변경 안에서만 알 수 있어, 창이 저장 값을 다시 비교하지 않고 `TaskBook.save` 한 곳에서 고른다. 버린 안: 창이 건드린 칸의 이름을 모아 넘기기. 자동으로 바뀐 칸(기간을 켜면 꺼지는 시각)까지 칸마다 적어야 한다. 덮은 칸(D-148)도 변경 안에서만 알 수 있어 `save`가 `Covered`를 돌려주고, `TaskController`는 저장에 성공한 뒤에만 `setOnCovered`로 받은 곳에 넘긴다. 짧은 글과 되돌리는 단추의 글도 `Covered`가 만든다. 재는 규칙과 글의 규칙이 같은 칸을 보고, 화면 없이 검사할 수 있다. 버린 안: `update`가 덮은 칸을 돌려주기. 저장했는지를 뜻하는 지금의 반환값과 섞인다. 되돌리기는 `CoveredUndo`가 끌어 놓기의 `PlaceUndo`처럼 저장한 값을 적어 견주고, 저장에 성공한 뒤에만 `TaskBook`이 든다. 이 앱이 바꾼 것과 다른 앱이 바꾼 것은 `watchUndo`가 변경의 앞뒤 값으로 가린다. 글은 `schedule.view`의 `CoveredNotes`가 창을 띄우고 닫힌 뒤 보인다. 창이 떠 있는 동안 받은 것을 적기만 해, 알리다 난 예외로 저장한 창이 남지 않고 글이 창보다 먼저 보이지 않는다. 버린 안: 창이 글을 보이기. 창은 앱 창의 짧은 글을 알지 못한다. 버린 안: `Covered`가 끝냄과 자리까지 들기. 글을 만드는 값과 되돌릴 때만 쓰는 값이 섞인다. 저장할 때 있던 일과 겹치면 묻지 않으므로(S429) 그때 시간표의 자리도 `CoveredUndo`가 적는다.
- **짧은 글(D-147)은 `common.view`의 `ShortNotes` 하나가 창의 `JLayeredPane`에 둔다.** 앱 창에 하나이고 `Main`이 만들어 띄우는 쪽에 넘긴다. 어느 화면의 배치도 바꾸지 않고 다섯 화면 위에 같은 자리로 보인다. 여러 줄 글만 홈에서 달력 카드 쪽이고, 카드의 자리는 `Supplier<Rectangle>`로 받아 글이 화면을 알지 못한다. 시간은 나노초 시계로 세고, 시간을 멈추는 창은 `Main`과 `ShopPanel`이 `hold`로 감싸 띄운다. 단추 있는 글의 손잡이는 `Runnable`이라 부르는 쪽이 글 상자를 알지 못한다. 버린 안: 열린 모달 창이 있는지 보고 멈추기. 묻지 않은 창(저장 실패, 겹침 물음, 예시 지우기 물음)까지 멈춘다. 화면마다 자리를 두기. 화면을 옮기면 글을 옮겨야 한다. 자동 배치가 닫힌 까닭의 글은 Swing을 쓰지 않아 `AutoPlacer.goneText`가 고르고, 결과 창이 닫힌 것을 아는 `Main`이 보인다(D-150).
- **겹침 결과 `Overlap`.** 겹친 일정 `other`, 겹친 분 `minutes`, 그 일정이 들어갈 날과 같은 앱 날짜의 일인지 `sameDay`다. `question()`이 3번의 물음 글 "{날}{시각 글} '{제목}'{과/와} {분}분 겹쳐요. 그래도 넣을까요?"를 만들고, `sameDay`가 아니면 앞에 "11/20(금) "을 붙인다(D-94). 시각 글은 6번 `timeText`와 같은 꼴이다. 한 날만 보는 겹침(시각 고치기 창과 끌어 놓기가 쓸 것)은 S5와 C2를 옮길 때 정하므로 그리지 않았다([porting/task-add.md](../porting/task-add.md), [porting/task-lists.md](../porting/task-lists.md)).
- **30초 타이머와 0.5초 타이머는 `app.view.Tray`에 둔다.** 0.5초 타이머는 `DayWatcher.tick`만 불러 앱 날짜만 견준다(D-136). 30초 타이머가 `DayWatcher.tick`(23번)과 일정관리의 지금 시각선 옮기기(19번), `AppController.dueReminders`(17번)를 부르고, 받은 알림을 운영체제 알림으로 띄운다. 알림을 띄우는 일이 화면 쪽이라 controller가 view를 부르지 않게 하려는 것이다.
- **못 산 까닭의 글(D-149)은 `Shop.spentText`가 확인 창을 띄울 때의 사본과 지금 값을 견줘 고른다.** 다른 앱이 무엇을 했는지 저장하지 않으므로 보유 목록, 일정마다 받은 포인트, 출석한 날의 차이로 안다. `ShopPanel`이 `onNote`로 넘기고 `Main`이 `ShortNotes`에 잇는다. 버린 안: `buy`의 변경 안에서 견주기. 확인 창이 떠 있는 사이 새 값을 읽었으면 변경 앞의 값이 이미 새 값이다. 다른 앱이 같은 아이템을 산 까닭은 `BuyResult`만으로 알아 `Shop.boughtText`가 아이템만 받는다.
- **끄는 동안에는 지워졌는지만 사본에 읽어 본다(D-157).** 누르고 있는 동안 화면을 다시 채우면 잡은 줄이 없어지므로 `peek`을 부르지 않고 `AppController.deleted`가 데이터의 사본으로 본다. 글은 시간표 밖에서 끌 때도 보이게 시간표가 아니라 창의 떠 있는 층에 `DropNote`를 하나 더 둔다. 버린 안: 저장소에 일 하나만 묻는 함수를 더하기. 있는 `refreshNow`로 된다.
- **자동 배치 결과 창도 떠 있는 동안 자기 타이머로 읽는다(D-157).** 일정 삭제 창의 `TaskDialog.watch`와 `watched`(D-145)를 함께 쓰고 `Main`이 창을 띄우는 곳을 `during`으로 감싼다. 다시 계산할지는 적용과 같은 `AutoPlacer.fits`로 보되 표를 만든 때의 시각을 넘긴다. 지금 시각을 넘기면 앱이 하나여도 시각이 지난 줄 때문에 표가 스스로 바뀌고 다른 앱이 바꾸었다는 글이 보인다.
- **구매 확인 창은 떠 있는 동안 자기 타이머로 읽는다(D-157).** `TourWatch`는 막는 창이 떠 있으면 읽지 않으므로 그 규칙을 바꾸지 않고 창이 `ShopController.latest`를 0.5초마다 부르고 닫히면 멈춘다. 일정 삭제 창(D-145)과 같은 길이다. 글과 단추만 바꾸고 창을 새로 만들지 않아 초점과 자리가 남는다. 버린 안: `TourWatch`가 구매 확인 창만 가려 읽기. 앱 전체의 읽기가 창 하나의 종류를 알아야 한다.
- **일정 수정 창과 시각 고치기 창도 떠 있는 동안 자기 타이머로 읽는다(D-157).** 구매 확인 창과 같이 `TourWatch`는 그대로이고 `Main`이 두 창의 `during`(같은 상위 `LiveWindow`)으로 띄우기를 감싼다. 바꿀 칸은 `TaskDraft.follow`가 고르고 창은 보이기만 한다. 저장의 합치기(D-131)는 그대로라 저장되는 값이 바뀌지 않는다. 버린 안: 새 값을 창의 값에만 넣기. 열 때의 값이 앞의 값이면 건드리지 않은 칸이 건드린 칸이 된다.
- **캐릭터 창도 떠 있는 동안 자기 타이머로 읽는다(D-157).** 창이 `PetController.latest`를 0.5초마다 부르고 닫히면 멈춘다. 입혀 보지 않은 칸은 `CharacterScreen.refresh`가 전부터 저장된 것을 따라가므로(D-131) 읽기만 더했다. 창의 펫은 고른 펫과 따로 든다. 다른 앱이 고른 펫을 바꾸면 창의 펫과 갈리기 때문이다(S267). 이름 변경 창의 칸은 읽은 뒤 `CharacterScreen.follow`가 열 때의 이름과 견줘 건드리지 않았을 때만 바꾼다(S249).
- **마우스 아래의 구매하기는 `ShopPanel`이 "구매하기"를 보이던 아이템을 적어 붙잡는다(D-157).** 이 앱이 산 것은 확인 창부터 사는 동안 붙잡지 않는 것으로 가른다. 버린 안: 앞 값의 보유 목록과 견주기. 다른 저장을 또 읽으면 앞 값도 이미 가진 값이라 붙잡던 것을 놓친다.
- **처음부터 시작하면 앱 창을 버리고 새로 만든다(D-153).** `AppController`가 변경이나 새로 읽기 뒤 앱 창이 있는데 펫이 없는 것을 보면 화면에 알리지 않고 데이터를 앞의 값으로 되돌려 둔 뒤 최신 값의 사본으로 `ended`를 한 번 부른다. 펫이 없는 값을 화면이 그리지 않게 하려는 것이다. `TourWatch`가 지금 사건이 끝난 뒤 떠 있는 창을 보고(06 31번) `Main`이 타이머를 멈추고 앱 창을 버리고, 듣는 곳이 없는 그 사본과 새 `AppController`로 고르기 창을 띄운다. 트레이 아이콘은 떼지 않고 사건을 받는 `Tray`만 바꾼다. 첫 화면의 `Tray`는 30초 타이머로 일정 시작 알림만 보낸다. 버린 안: 앱 창을 숨겼다가 다시 보이기. 고른 날, 거르기, 주, 상점, 통계, 말풍선을 하나씩 처음으로 돌려야 하고 빠뜨린 것이 남는다. 아이콘을 떼고 다시 달기. 떼고 다는 사이 운영체제가 자리를 바꾸거나 다는 데 실패할 수 있다.
- **다른 앱의 저장과 둘러보기 끝내기는 `app.TourWatch`가 따라간다(D-157, D-153).** 이미 있는 0.5초 타이머와 `AppController.peek`를 써서 저장하는 칸도 타이머도 늘지 않는다. 누르는 동안과 메뉴가 떠 있는 동안은 `app.view.Busy`가 마우스 사건마다 눌린 단추를 다시 적어 안다. 창을 알아야 하고 창을 버리는 일이라 controller가 아니라 `Main` 옆에 둔다. 0.5초 타이머는 `Main`의 `Shell`에 하나이고 앱 창과 첫 화면이 부를 일을 바꾼다. 첫 화면은 트레이가 없을 때도 있어 `Tray`의 타이머를 쓰지 않는다. 타이머는 일을 사건 차례의 뒤로 넘긴다. 일 안에서 막는 창을 띄우면 그 창이 닫힐 때까지 Swing 타이머가 멎기 때문이다. 홈 목록의 줄은 `schedule.view.TaskRows`가 지난번에 그린 묶음을 들고 있다가, 다른 앱의 값을 읽은 때(`AppController.setRead`) 마우스가 목록 위이고 이 앱이 누르지 않은 줄의 묶음이 달라지면 그린 줄은 제자리에 두고 새 줄은 감춘다. 놓는 때는 `TourWatch`가 읽은 뒤 부르는 `MainScreen.follow`가 본다. 앱이 하나면 그린 묶음과 지금 묶음이 늘 같아 붙잡는 것이 없다.
- **데이터 파일을 못 읽음 창은 `app.view.UnreadableDialog`가 만든다.** `pane(reason, file)`이 05 "그 밖의 창과 알림"의 창 내용을 담은 `JOptionPane`을 돌려주고, `show(parent, reason, file)`가 그것을 제목 "데이터를 읽지 못했어요"인 창으로 띄운다. `Main`이 21번 `load`가 `UNREADABLE`이면 데이터 폴더의 `planningpet.db` 자리를 넘겨 `show`를 부르고 창이 닫히면 끝낸다(UC-01 2b). 원인 글과 다음에 할 일은 이 창만 쓰는 고정된 표라 창과 함께 view에 두고, 창 내용을 창 없이 만들어 검사한다. 버린 안: `LoadResult.Reason`에 화면 글을 두기. 저장 코드가 쓰지 않는 화면 글이 저장의 결과 값에 붙는다.
- **이미 켜져 있는지 확인하지 못함 창은 `app.view.LockDialog`가 만든다(D-129).** `Main`이 24번 `failure()`가 있고 21번 `load`가 `UNREADABLE`이 아니면 잠금 파일 자리와 함께 `show`를 부른다. 켜는 일이 첫 창을 띄운 뒤에 불리도록 Swing 사건 차례의 뒤에 넣는다. 고르기 창은 막는 창이라 그 뒤의 문장은 고르기가 끝나야 돌기 때문이다. `show`는 막지 않는 창을 띄우고 바로 돌아온다. 까닭은 예외의 종류로 이 창이 고른다. 파일 자리 칸은 `UnreadableDialog`와 같은 함수로 만든다. 1초의 다시 하기는 검사가 `SingleInstance` 생성자로 기다리는 함수를 바꿔 끼워 바로 지나가게 한다.
- **06에 없는 메서드.** `Task.finish`와 `unfinish`는 `Rewards`가 끝냄과 보상을 적는 길이다(D-109, 필드를 열지 않는다). `AppController.onClose`와 `quit`는 25번, `SettingsController.setAutostart`와 `Autostart`는 25번의 컴퓨터 켤 때 실행이다. `TaskBook`의 `deletedRewarded`는 5번이 남기는 보상 기록이고 06 "데이터" 표에도 있다. `TaskBook`이 갖고 `delete`가 채우며 바꿀 수 없는 목록으로 읽힌다. 생성자는 이 값을 받지 않아 `TaskBook`은 늘 빈 기록으로 시작한다. 저장(M8)이 `task` 표의 `deleted` 열에서 읽은 일정을 넣을 길(생성자 인자나 메서드)은 아직 정하지 않았고 M8이 정한다([porting/task-edit.md](../porting/task-edit.md)).
- **고르기 창, 데려오기 창, 로고의 부품.** 반려동물 고르기 창 `PickDialog`는 동물 카드 `PickCard` 둘과 이름 칸 `RoundField`를 갖는다. `PickCard`는 05 입력 항목 1대로 `JRadioButton`이고 카드 모양으로 그린다. `RoundField`는 홈 빠른 추가와 같은 둥근 입력칸이고, 이름 칸에서는 칸 안 오른쪽에 친 글자 수를 "0 / 10"처럼 보인다(05 입력 항목 2, D-113). 하늘 언덕 바탕, 리본, 카드 안 덤불과 데이지는 `PickScene`이 그린다. 펫 데려오기 창은 기본 물음 창 대신 `AdoptDialog`가 `JOptionPane` 안을 채우고, 나의 방의 "+"가 열며, 데려오기를 누르면 `PetController.adopt`(30번)를 부른다. 사이드바(`AppWindow`)와 고르기 창 머리의 로고 고양이 얼굴은 옛 도형 얼굴 `PetArt`가 그린다(D-124, 아이콘과 같게 둠)([디자인 시스템](../ux/design-system.md) 10절).
- **이름이 같은 `Slot` 둘.** `schedule.model.Slot`은 19번 시간표 칸, `pet.model.Slot`은 28번 장신구 칸이다. 06의 이름을 그대로 두었고 패키지가 달라 겹치지 않는다.
- **프로토타입에서 옮긴 것.** 프로토타입은 옮길 동작의 비교 기준이고, 옮기는 방법은 본 구현으로 옮기기 문서(porting/README.md, D-107)를 따른다. `Store`의 public 필드는 `AppData`의 private 필드로, `TaskController`가 하던 제목 길이와 지난 날 판단은 `TaskDraft.validate`로 옮긴다(D-109). `Typed`(32번)와 `PetKind`는 Swing을 쓰지 않는 규칙과 값이라 view에서 model로 옮긴다. 18번의 까닭 고르기는 `AutoPlacer.reason`이다. 적용할 때 다시 보기는 `AutoPlacer.fits`이고, `applyPlacement`는 저장했는지, 다시 계산한 안, 닫는 까닭을 `Applied`로 돌려준다(D-139). 지난 자리의 5분은 `AutoPlacer.GRACE_MINUTES`, 새 표 뒤의 1초는 `AutoPlaceDialog.HOLD_MILLIS`다(D-143). 표를 만들 때의 날짜, 시작 시각, 걸리는 시간은 `Placement.Placed`가 값으로 든다. 최신 값을 읽으면 할 일 객체의 값이 새 값으로 바뀌기 때문이다.

## 저장 형식

데이터는 데이터 폴더(06 21번)의 sqlite 파일 `planningpet.db` 하나다(D-111). `app.store.SqliteDataStore`가 `DataStore`를 구현하고, 표를 만들고 옮기는 일은 `Schema`가 한다.

| 표 | 한 행 | 열 |
|---|---|---|
| `app` | 앱 하나(행 하나) | `AppData`의 하나뿐인 값: `points`, `rewardCountDay`, `rewardCount`, `attendanceDay`, `lastOpenDay`, `streak`, `activeKind`, `trayNoticeShown`, `calendarFixed`, `listClickTime`, `weekStart`, `nextSeq`, `reduceMotion`, `tourDay` |
| `task` | 일정 하나 | `Task`의 값 스무 개(`id`가 기본 키)와 `deleted`(`TaskBook.deletedRewarded`에 든 일정이면 1. 읽은 일정을 `TaskBook`에 넣는 길은 M8이 정한다) |
| `pet` | 펫 하나 | `kind`(기본 키), `name`, `exp`, `pose`, `ord`(`pets` 안의 순서) |
| `wear` | 펫의 장신구 칸 하나 | `petKind`, `slot`, `wearId` |
| `attend_day` | 출석한 날 하나 | `day`(`attendDays`) |
| `item` | 산 아이템 하나 | `itemId`(`ownedItems`), `placed`(`placedItems`에 들면 1) |
| `sample` | 예시 일정 하나 | `taskId`(`sampleIds`)와 `sampleLooks`의 제목, 시작 시각, `nextDay`, 메모, 날짜 |

- 열 이름은 06의 값 이름을 밑줄로 잇는다(`durationMinutes`는 `duration_minutes`). 날짜는 `2026-11-16`, 시각은 `14:30`, 반복은 `DAILY`나 `MON,WED` 같은 글이고, 값이 없으면 NULL이다.
- `change`는 IMMEDIATE 트랜잭션 하나로 쓰기 잠금을 잡고, 파일을 모두 읽어 데이터에 넣고, 변경을 적용한 뒤, 읽은 값과 달라진 행만 쓴다(D-130). 체크 하나에 일정 10만 개를 다시 쓰지 않으려는 것이다. 저장소는 지난 값을 들지 않는다. 잠금은 3초까지 기다린다. 달라진 행은 달라진 칸만 고치고, `task`와 `sample`은 모든 칸을 쓴다. 저널은 sqlite 기본(rollback 저널, synchronous FULL)이고, 강제 종료 20번을 잰 설정이다([research/storage.md](../research/storage.md)).
- 저장 하나의 시간은 할 일 2000개 7ms, 2만 개 76ms, 10만 개 450ms다(읽지 않던 때 1.3, 9.7, 104ms). 버린 안: 바꾼 뒤 쓸 때 견주어 다시 하기(변경을 두 번 불러 펫 말과 결과를 되돌릴 곳이 는다), 쓸 때 합치기(끝낸 일, 모자란 포인트 같은 조건을 SQL에도 적어야 한다), 한 일을 줄로 쌓기(저장 형식이 바뀐다), 앱 하나가 모두 저장하기(그 앱이 멈추면 나머지도 저장하지 못한다), 연결을 켜 두고 바뀐 때만 읽기(켠 동안 파일을 바꿔 놓으면 옛 파일에 쓴다), 파일 시각으로 알아보기(시각 눈금 안의 저장을 놓친다). 자바로 데이터 파일을 열면 닫을 때 POSIX에서 sqlite의 잠금이 풀리므로 트랜잭션 안에서 열지 않는다.
- `load`는 파일이 없으면 파일을 만들지 않고 `FIRST_RUN`이다. 첫 저장이 표를 만든다. 읽기는 트랜잭션 하나다. 파일은 먼저 읽기 전용으로 열어 형식 번호를 보고, sqlite 파일이 아니면 건드리지 않고 `UNREADABLE`이다(T-STORE-3).

**형식 번호와 변환.** 형식 번호는 1부터 세는 정수이고 파일의 `PRAGMA user_version`에 적는다. 표나 열이 바뀔 때만 올리고 앱 버전과는 따로 센다(D-111).

- 파일 번호가 `Schema.VERSION`보다 크면 `UNREADABLE`, "새 버전의 플래닝펫에서 만든 파일이에요"다(T-STORE-4).
- 작으면 옮기기 전에 파일을 같은 폴더의 `planningpet.v{파일 번호}.db`로 복사한다. 그 이름이 이미 있으면 덮어쓰지 않는다. 그다음 `Schema.upgrade`가 1에서 2, 2에서 3처럼 한 단계씩 트랜잭션 하나 안에서 옮기고 `user_version`을 올린다. 쓰기 잠금을 잡은 뒤 번호를 다시 보아, 다른 실행이 먼저 옮겼으면 읽기만 하고, 이 앱보다 높은 번호로 옮겼으면 처음부터 높은 파일을 연 것과 같다. 켠 동안 파일의 번호가 달라졌으면 쓰지 않는다. 새로 생긴 값은 06 데이터 절의 처음 값으로 채운다(T-STORE-7).
- 형식 2(D-122)는 `app` 표 끝에 `reduce_motion` 열을 더했다. 형식 1 파일은 0(06 처음 값 false)으로 채운다.
- 형식 3(D-153)은 `app` 표 끝에 `tour_day` 열을 더했다. 형식 1과 2 파일은 NULL(06 처음 값 `null`)로 채운다. 1.0.2 이하의 앱은 형식 3 파일을 열지 않는다(T-STORE-4).
- 옮기다 실패하면 트랜잭션이 되돌려 파일은 옮기기 전 그대로이고 `UNREADABLE`이다. 옛 앱으로 돌아가면 사본을 열 수 있다.
- 버린 안: 앱 버전 문자열(형식이 그대로인 릴리스에도 번호가 바뀐다), 사본 없이 옮기기(옛 앱으로 돌아가면 열 수 없다), 파일 형식을 손으로 짜기와 h2(D-111).

## 사용 기록

사용 기록은 앱 데이터와 다른 파일이다(D-160). 데이터 폴더의 `usage/`에 실행마다 파일 하나(`run-{UTC 시작}-{실행 값}.jsonl`)를 만들고 한 줄에 이벤트 하나를 적는다. `planningpet.db`의 표와 형식 번호는 그대로다. `usage.model`이 이벤트의 모양과 부르는 길을, `usage.store`가 파일을 안다(D-109). 무엇을 적고 무엇을 남기지 않는지는 [사용 기록](../data/README.md)에 둔다.

- 쓰는 스레드 하나("사용 기록")가 파일을 쓴다. 이벤트를 만든 쪽은 순번을 매겨 넘기기만 하고 기다리지 않는다. 앱을 끝낼 때 밀린 것을 1초까지 쓰고 끝 줄을 적는다.
- 커밋한 뒤 파일에 쓰기 앞에 꺼지면 그 이벤트는 빠지고 빈 번호로도 보이지 않는다. 다음 실행의 머리에 앞 실행이 갑자기 꺼졌다고 남는다. 디스크로 내리는 일은 창을 숨긴 뒤, 끝낼 때, 30초 동안 새 이벤트가 없을 때만 해서(임시) 전원이 꺼지면 그만큼 빠질 수 있다.
- 첫 줄은 설치 값, 실행 값, 앱 버전, 운영체제, 앞 실행이 어떻게 끝났는지를 적는다. 설치 값은 `usage/install.json`에 한 번만 만든다. 앞 실행이 켜져 있는지는 실행마다 자기 파일에 건 잠금으로 본다.
- 쓸 수 없거나 남은 자리가 64MB(임시)보다 적으면 메모리에 10,000개(임시)까지 들고 5초마다 다시 쓴다. 그래도 쓰지 못하면 실행이 끝날 때 없어지고, 못 적은 수를 끝 줄에 적는다.
- 끝난 실행의 파일은 다음에 켤 때 gzip으로 줄인다. 다시 풀어 같은지 본 뒤에만 원본을 지우므로 기록은 지우지 않는다. 폴더가 200MB(임시), 실행 하나의 파일이 16MB(임시)를 넘으면 새 이벤트를 적지 않고 못 적은 수를 센다.
- 버린 안: 앱 데이터와 같은 파일(표가 늘면 형식 번호를 올려야 해 1.0.3이 못 열고, 저장의 잠금을 더 쥔다), 따로 된 sqlite 파일(쓰기 잠금으로 앱끼리 기다리고, 디스크가 모자라면 저널을 만들지 못한다), 이벤트를 만든 스레드가 씀(디스크가 멈추면 화면이 멈춘다), 오래된 것을 지움(잃음 없이 남긴다), 끝낼 때 한 번에 씀(강제 종료에서 모두 빠진다).

## 오류 기록

데이터 변경 알림(06 22번)을 받는 화면이 낸 오류는 데이터 폴더의 글 파일 `planningpet-errors.log`에 남긴다(D-128). `AppData.changed`가 알림을 받는 곳마다 예외를 받아 `onError`로 넣은 함수에 넘기고 다음 곳을 부른다. `Main`이 `app.store.ErrorLog.record`를 넣는다. 넣지 않은 `AppData`는 예외를 그대로 던져, 화면 하나만 세운 검사가 오류를 놓치지 않는다.

- 한 오류에 적는 것은 시각, 앱 버전, 운영체제와 Java 버전, 예외의 클래스 이름과 난 자리(위에서 20줄), 원인 예외 다섯까지의 같은 것이다. 예외 글(`getMessage`)은 일정 제목이나 친 글이 섞일 수 있어 적지 않는다.
- 같은 오류를 사용 기록에도 `app_error`로 남긴다. 알림을 받는 화면 밖에서 잡히지 않은 오류는 `planningpet-errors.log`에는 적지 않고 사용 기록에만 남긴다. `Main`이 켤 때 잡히지 않은 오류의 처리기를 걸고, 처리기는 적은 뒤 Java가 하던 대로 터미널에 찍는다. 창을 띄우거나 앱을 끝내지 않는다.
- 시각 말고 모두 같은 오류가 파일에 이미 있으면 적지 않는다. 앱을 다시 켜도 같다. 더하면 64KB를 넘을 때는 지우고 그 오류부터 새로 적는다.
- 파일을 읽거나 쓰지 못하거나 기록하다 오류가 나면 적지 않고 넘어간다.
- 버린 안: 예외 글까지 적고 제목만 지우기(무엇이 제목인지 예외 글에서 알 수 없다), `java.util.logging`의 `FileHandler`(잠금 파일이 더 생기고 같은 오류를 거르지 못한다).

## 실행 모드

`Main`이 실행 인자로 데이터 폴더를 정하고 클래스들을 만들어 잇는다. 시계는 늘 컴퓨터 시계(`Clock.systemDefaultZone()`)이고 `AppData`에 넘긴다.

| 인자 | 하는 일 |
|---|---|
| 없음 | 운영체제 데이터 폴더(06 21번)로 뜬다 |
| `--autostart` | 컴퓨터 켤 때 실행으로 뜬다. 메인 창을 띄우지 않는다(15번, 25번) |
| `--data-dir 경로` | 그 폴더를 데이터 폴더로 쓴다. `planningpet.db`와 24번의 잠금 파일 `planningpet.lock`, 사용 기록의 `usage/`가 그 폴더에 생기고, 빈 폴더면 첫 실행이다 |

- `--data-dir`은 시연과 손 확인을 실제 데이터와 떼어 놓고, 다른 프로세스로 띄워야 하는 검사(T-ONE-2, T-ONE-3)가 실행 JAR를 그대로 쓰게 한다.
- 정한 시각에서 도는 시계와 프로토타입의 목 데이터, `--sample-clock`, `--first-run`은 두지 않는다. 프로토타입은 멈춘 시계 때문에 실제 오늘로 바뀌지 않는 문제를 검사가 놓쳤다(2026-11-24까지 띄운 프로토타입에서 일정관리와 홈 달력의 "오늘"이 실제 오늘로 가지 않았다). 첫 실행은 빈 폴더, 예시는 31번 "예시로 둘러보기"다.
- 검사(JUnit)는 생성자로 바꿔 끼운다. `AppData`에는 고정 시계나 검사가 옮기는 `Clock`을, `SqliteDataStore`와 `SingleInstance`에는 `@TempDir` 폴더를, `AppController`에는 늘 실패하는 `DataStore`(T-SAVE-1~3)를 넘긴다. T-STORE-6은 검사가 새 JVM에서 `SqliteDataStore`로 저장을 되풀이하다 강제 종료한다.

## 바깥 서비스 자리

글을 일정 값으로 읽는 `ScheduleParser`(33번)는 일정 model 층에 있고, 바깥 서비스 없이 저장소 `libs/`의 ko-chrono-java(D-117)를 부른다. 화면과 저장을 모르므로 model에 둔다(D-109). 홈 빠른 추가가 부르고(D-118), 읽은 값 `Parsed`가 초안 `TaskDraft`를 만든다. UC-12 URL에서 일정 가져오기(다음 단계, D-26)가 들어오면 일정 model 층에 interface(주소를 받아 글을 돌려준다)를 두고, 웹에서 읽는 구현은 `schedule.store`에 두며, 가져온 글은 `ScheduleParser`로 읽는다. 지금은 그 interface를 만들지 않는다.

## 다시 그리기

원본은 [diagrams/class/](diagrams/class/) 아래 `class-*.puml`이고 공통 꾸밈은 `class-common.iuml`이다. PlantUML로 그린다.

```sh
cd docs/spec/diagrams/class && plantuml -tpng class-*.puml
```

한글 글꼴은 `Apple SD Gothic Neo`로 정해 두었다. macOS가 아니면 `class-common.iuml`의 `skinparam defaultFontName`을 그 컴퓨터에 있는 한글 글꼴로 바꿔서 그린다.
