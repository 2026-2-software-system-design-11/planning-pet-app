# 단위 S7. 나의 방

[본 구현으로 옮기기](../porting.md) 1절 표의 단위 S7(나의 방)이다. 07의 `PetScreen`, `RoomView`, `AdoptDialog`([class-pet](../diagrams/class-pet.puml))와 `ShopPanel`, `ShopController`([class-shop-stats](../diagrams/class-shop-stats.puml)), 디자인 시스템 5절의 부품 `ShopCard`, `Switch`를 옮긴다. 기준은 05 "나의 방"과 그 아래 "구매 확인 창", "펫 데려오기 창", 06 20번, 22번 T-SAVE-2, 16번의 방 몫(`PET_ROOM`, `BOUGHT`, `PETTED`, `ADOPTED`), 30번 T-PET-1의 화면 몫, 07 [seq-uc14](../diagrams/seq-uc14.puml), [seq-uc15](../diagrams/seq-uc15.puml), [seq-uc16](../diagrams/seq-uc16.puml), [seq-uc20](../diagrams/seq-uc20.puml), 디자인 시스템 5절, 6절, 9절, 10절, 프로토타입 `pet/view/PetScreen`(342줄), `RoomView`(246줄), `AdoptDialog`(301줄), `shop/view/ShopPanel`(466줄), `ShopCard`(101줄), `shop/controller/ShopController`(35줄), `common/view/Switch`(79줄)와 그것들이 쓰는 `Icons`의 열한 종, `Images`의 아이템 그림이다. 쪽 안내는 [docs/pages/room.md](../pages/room.md)다.

프로토타입 몫은 약 1,640줄이고 테스트까지 짐작하면 약 4,030줄이라 열하나로 나눈다. 기대는 몫이 없는 것부터 놓았다.

| 몫 | 이슈 | 옮기는 것 |
|---|---|---|
| S7a | #581 | 이 기록 파일, 쪽 안내, `shop.controller.ShopController`의 `buy`, `sell`, `toggle` |
| S7b | #582 | `Icons`의 열한 종, `Images`의 아이템 그림 열하나와 쇼핑백, `fitTop`, `shop.view.ShopCard` |
| S7c | #583 | `common.view.Switch`, `pet.view.RoomView`의 방 그림과 아이템 자리 |
| S7d | #584 | `RoomView`의 펫, 하트, 말풍선, 펫 누르기(06 16번 T-TALK-22) |
| S7e | #585 | `shop.view.ShopPanel`의 가운데(분류 탭, 검색 칸, 카드 줄과 화살표) |
| S7f | #586 | `ShopPanel`의 왼쪽 메뉴, 미리보기 칸, 포인트 얻는 법 |
| S7g | #587 | `ShopPanel`의 사기, 놓기, 되팔기와 구매 확인 창 |
| S7h | #588 | `pet.view.AdoptDialog`의 창 내용과 `pane`. 펫 자리의 시계는 S7i로 넘겼다 |
| S7i | #589 | `pet.view.PetScreen`의 화면 틀, 머리 카드, 펫 칩, 데려오기 잇기, `AdoptDialog` 펫 자리의 시계(S7h에서 넘김) |
| S7j | #590 | `PetScreen`의 펫 패널 |
| S7k | #591 | `Main.open`이 나의 방을 앱 창에 잇기, 화면 비교 |

이 단위가 옮기지 않는 것:

- 상점과 방의 규칙 `Shop`, `Item`, `BuyResult`, `Room`은 M15([shop.md](shop.md))가 옮겼다. 이 단위는 그것을 `change`로 감싸고 화면에 보인다.
- `adopt`, `select`는 S2k([pet-controller.md](pet-controller.md))가 옮겼다. 펫 칩, 펫 탭, 데려오기 창이 부르기만 한다.
- 캐릭터 창은 S8([character.md](character.md))이다. 장신구 칸과 "{이름} 꾸미기"는 꾸미기 탭으로 여는 함수를 필드로 받고, S7k가 S8h(#547)의 함수로 채운다.
- 펫 말의 글(`BOUGHT`, `ADOPTED`, `PETTED`)과 방 말풍선의 한 번 말 `Bubble.roomLine`, `sayInRoom`은 M10([pet-talk.md](pet-talk.md))이 옮겼다.
- 프로토타입 `ShopPanel`의 `thanks` 인자와 `PetScreen.sayOnce`, `said`. 산 뒤 말은 `ShopController.buy`가 `sayInRoom`으로 한다(07 seq-uc15).
- 프로토타입이 갈아 끼우는 물음 창 `Ask`. 구매 확인 창은 내용을 돌려주는 함수와 답을 바꾸는 함수로 나눈다(S4a [task-dialog.md](task-dialog.md)의 꼴).

## S7a. 상점 controller

06 20번의 `buy`, `sell`, `toggle`을 감싸는 `planningpet.shop.controller.ShopController`를 더한다. 06 줄은 T-SHOP-1, T-SHOP-6, T-SHOP-11의 controller 몫(저장 한 번)과 22번 T-SAVE-2다. 화면 몫은 S7g가 본다.

07 안에서 정한 것과 그 까닭:

- **`ShopController`는 생성자로 `AppData`와 `AppController`를 받고 `Shop`, `Room`, `PetTalk`를 만든다.** 07의 `ShopController --> Shop`, `--> Room`, `--> AppController`, `..> PetTalk`이고 `PetController`와 같은 꼴이다.
- **`buy`는 `change` 안에서 `Shop.buy`를 부르고 `BOUGHT`이면 `PetTalk.say(BOUGHT, item)`을 `sayInRoom`에 넣는다**(07 seq-uc15, D-56). 메인 말풍선에는 말하지 않는다(프로토타입과 같다).
- **`toggle`은 `change` 안에서 `Room.toggle`을, `sell`은 `Shop.sell`을 부른다**([shop.md](shop.md), 07 seq-uc16). 프로토타입은 놓기와 치우기를 `PetController.toggle`에 두었다.
- **저장 실패 창의 이름**은 `buy`가 UC-15 "아이템 사기"다(S2k의 꼴). `toggle`과 `sell`은 둘 다 UC-16이라 함수마다 나눠 "아이템 놓기와 치우기", "되팔기"로 둔다. 05, 06이 정하지 않음, 페르소나 투표 전 잠정이다([쪽 안내](../pages/room.md) O1). 상수 `TOGGLE`, `SELL`이다.
- **돌려주는 값은 `change` 안에서 `Shop`이 낸 값이다.** `buy`는 `BuyResult`, `sell`은 07대로 돌려준 포인트나 -1이다(프로토타입은 둘 다 참 거짓). 저장에 실패해 되돌렸을 때 돌려줄 값은 저장 실패를 controller가 아는 길(S4 O1)이 정해지지 않아 정하지 않았다(E-SHOPC-7, E-SHOPC-9).

### 1. 화면에서 따라 할 단계

미리보기 칸의 단추는 S7g 뒤에 누를 수 있다. 이 몫의 규칙이 드러나는 곳이다.

1. 120P로 쿠션 카드를 고르고 구매하기, 확인 창의 구매하기를 누르면 70P, 쿠션이 방에 놓이고 방 말풍선이 "쿠션 고마워!"다. 홈 말풍선은 그대로다(T-SHOP-1, UC-15 8번).
2. 이어서 "방에서 치우기"를 누르면 쿠션이 치워지고 방 말풍선이 하트로 돌아간다(T-SHOP-6, D-56).
3. 보유한 아이템 탭에서 쿠션을 고르고 "되팔기 +50P"를 누르면 50P를 돌려받는다(T-SHOP-11).
4. 저장할 수 없을 때 구매하기를 누르면 "저장하지 못했어요" 창에 "아이템 사기 저장에 실패해서 바꾸기 전으로 돌렸어요."가 보이고 포인트와 보유 목록이 그대로, 방 말풍선은 하트다(T-SAVE-2, UC-15 7a). 놓기와 치우기면 "아이템 놓기와 치우기", 되팔기면 "되팔기"로 시작한다(UC-16 4a, 잠정).

### 2. 입력의 경계와 프로토타입 결과

프로토타입 결과는 프로토타입 `ShopController.buy`, `sell`, `PetController.toggle`, `AppController.change`, `ShopPanel.buy`, `PetScreen.sayOnce`와 데이터 변경 때 방 말풍선을 비우는 줄을 읽어 적었다(돌리지 않았다). 프로토타입에는 저장이 없어 저장 실패 줄의 프로토타입 결과는 "없음"이다. 따로 적지 않으면 지금은 11-16(월) 10:00, 고양이 나비만 있고 일정과 아이템은 없다. "알림"은 데이터 변경 알림의 수다. "본 구현" 칸의 결과는 `ShopControllerTest`가 번호 이름의 테스트로 확인한다.

| 번호 | 입력과 경계 | 넣은 값 | 프로토타입 결과 | 본 구현 |
|---|---|---|---|---|
| T-SHOP-1 | 사면 저장 한 번 | 120P. `buy(쿠션)` | true. 70P, 쿠션 보유하고 놓임, 알림 1번 | `BOUGHT`. 나머지 같음. 저장 1번 |
| T-SHOP-6 | 놓고 치우기 | 0P, 쿠션 보유하고 놓임. `toggle(쿠션)` 두 번 | 치워졌다 다시 놓임. 알림 한 번씩 | 같음. 저장 한 번씩 |
| T-SHOP-11 | 되팔기 | 100P, 쿠션 보유하고 놓임. `sell(쿠션)` | true. 150P, 쿠션 보유와 놓임 없음 | 50. 나머지 같음. 저장 1번 |
| T-SAVE-2 | 사기 저장 실패 | 늘 실패하는 저장소, 120P. `buy(쿠션)` | 없음 | 120P, 쿠션 보유와 놓임 없음. 창 내용 "아이템 사기 저장에 실패해서 바꾸기 전으로 돌렸어요." 알림 1번 |
| E-SHOPC-1 | 산 뒤 방 말 | 120P. `buy(쿠션)` | 방 말풍선 "쿠션 고마워!". 메인 말풍선 그대로 | 같음(`roomLine`) |
| E-SHOPC-2 | 모자람과 이미 가짐 | 40P. `buy(쿠션)`, 이어서 200P에 쿠션 보유하고 놓인 채 `buy(쿠션)` | false 둘. 포인트 그대로, 방 말 없음, `change`를 거쳐 알림 한 번씩 | `NOT_ENOUGH` 10, `ALREADY_OWNED`. 나머지 같음. 저장 한 번씩 |
| E-SHOPC-3 | 사기 저장 실패의 방 말 | T-SAVE-2 | 없음. 말을 `change` 밖의 `PetScreen.said`에 두는 짜임이라 되돌려도 "쿠션 고마워!"가 남는다 | 프로토타입과 일부러 다름([porting.md](../porting.md) 4절, 3절의 문제: 사용자가 무슨 일인지 모름). 말을 `change` 안에서 하고 `change`가 말풍선도 되돌려, 고치는 코드 없이 방 말이 없다(하트) |
| E-SHOPC-4 | 놓기와 치우기 저장 실패 | 늘 실패하는 저장소, 쿠션 보유하고 놓임. `toggle(쿠션)` | 없음 | 쿠션 놓인 채. 창 내용 "아이템 놓기와 치우기 저장에 실패해서 바꾸기 전으로 돌렸어요."(잠정) |
| E-SHOPC-5 | 사지 않은 아이템 놓기 | `toggle(쿠션)` | 쿠션이 보유 없이 놓임 | `IllegalStateException`. 놓인 것 없음, 저장과 창 없음, 알림 1번(E-ROOM-1의 고침 그대로) |
| E-SHOPC-6 | 가지지 않은 것 되팔기 | 100P, 쿠션 보유하고 놓임. `sell(소파)` | false. 100P 그대로, 알림 1번 | -1(T-SHOP-12의 controller 몫). 나머지 같음. 저장 1번 |
| E-SHOPC-7 | 되팔기 저장 실패 | 늘 실패하는 저장소, 100P, 쿠션 보유하고 놓임. `sell(쿠션)` | 없음 | 100P, 쿠션 보유하고 놓인 채. 창 내용 "되팔기 저장에 실패해서 바꾸기 전으로 돌렸어요."(잠정). 돌려주는 값은 S4 O1을 기다린다 |
| E-SHOPC-8 | 다음 변경이 방 말을 비움 | 120P. `buy(쿠션)`, 이어서 `toggle(쿠션)` | 방 말풍선이 하트로 돌아감 | 같음(`roomLine` 없음) |
| E-SHOPC-9 | 사기 저장 실패 때 돌려주는 값 | T-SAVE-2 | 없음 | 정하지 않음. S4 O1을 기다린다. 테스트 없음 |

### 3. 알게 된 것

- 모자라거나 이미 가진 아이템을 사도 저장하고 알린다(E-SHOPC-2). 프로토타입과 같고, 화면은 구매하기가 흐리거나 단추가 놓기로 바뀌어 화면 밖 길이다.
- 사기 저장 실패 뒤의 방 말(E-SHOPC-3)은 07 seq-uc15대로 말을 `change` 안에 두어 고쳐졌다. 화면 몫은 S7g가 본다.

## S7h. 펫 데려오기 창 내용

05 "펫 데려오기 창"과 디자인 시스템 10절의 `planningpet.pet.view.AdoptDialog` 창 내용과 `pane`을 옮긴다. 06 줄은 없다. 창을 띄우고 답으로 `adopt`를 부르는 일, 펫 자리의 시계(붙으면 돌고 떼면 멈춤, 뜰 때 한 번 튐, E-ADOPT-7)는 S7i(#589)다. 시계는 PR 크기 때문에 넘겼다.

07 안에서 정한 것과 그 까닭:

- **`AdoptDialog`는 종류를 받는 객체다.** 07의 `AdoptDialog *-- RoundField : name`, `--> PetKind`대로 생성자가 `PetKind`를 받고 이름 칸 `name`, 취소 `cancel`, 데려오기 `ok`, 창 내용 `panel`을 필드로 둔다(`PickDialog`와 같은 꼴). 프로토타입은 static `content(dog, field, cancel, ok)`였다.
- **`pane()`은 창 내용을 담은 `JOptionPane`을 돌려준다.** 창을 만들고 띄우는 일, 기본 단추, 초점은 S7i가 한다(headless에서 창을 만들 수 없다).
- **가운데 맞춤은 `PickDialog.center`를 패키지 안으로 열어 같이 쓴다.** 프로토타입 두 클래스의 `center`가 같은 코드다.
- **종류 글은 `PetKind.label()`이다.** 물음의 "를"은 프로토타입대로 붙인다(강아지, 고양이 둘 다 받침이 없다).
- **펫 자리의 장신구는 `new PetState(kind, "")`의 기본 목걸이다**(`PickCard`와 같다).

### 1. 화면에서 따라 할 단계

창은 S7i 뒤에 나의 방의 "+"로 열 수 있다.

1. 고양이만 있을 때 "+"를 누르면 "강아지 데려오기" 창이 뜬다. 위에서 아래로 하늘빛 머리 띠(발자국과 "강아지 데려오기"), 앉은 강아지와 기본 목걸이, 왼쪽 위 강조선, "강아지를 데려올까요?", 연필과 "이름", 빈 이름 칸, "비워 두면 바둑이로 불러요", 좁은 취소와 넓은 데려오기다.
2. 이름 칸에 "가나다라마바사아자차카"(11자)를 쓰면 "가나다라마바사아자차"까지만 들어간다. 칸 안에 글자 수는 없다.
3. 강아지만 있을 때 "+"를 누르면 "고양이 데려오기", "고양이를 데려올까요?", "비워 두면 나비로 불러요"다. 창 크기는 강아지 창과 같다.

### 2. 입력의 경계와 프로토타입 결과

프로토타입 결과는 프로토타입 `AdoptDialog.content`, `pane`, `nameRow`, `Backdrop`, `Head`, `Stage`를 읽어 적었다. 크기는 글꼴 높이에 따라 코드로 알 수 없어서 E-ADOPT-3의 배치와 E-ADOPT-4의 크기만 `work/impl/proto-kit`으로 창 없이 재었다. "본 구현" 칸의 결과는 `AdoptDialogTest`가 번호 이름의 테스트로 확인한다.

| 번호 | 입력과 경계 | 넣은 값 | 프로토타입 결과 | 본 구현 |
|---|---|---|---|---|
| E-ADOPT-1 | 제목과 물음 | 강아지, 고양이 | "강아지 데려오기"와 "강아지를 데려올까요?", "고양이 데려오기"와 "고양이를 데려올까요?". 머리 글 아주 굵은 19와 `PAW` 24, 물음 아주 굵은 22 `INK` | 같음 |
| E-ADOPT-2 | 이름 줄 | 강아지. 이름 칸에 11자, 이어서 고양이 | "이름"(연필 20, 굵은 15, 이름 칸의 라벨), 칸 글 15와 12열, 접근 이름 "반려동물 이름", 처음 빈 칸, 10자까지 들어감. 안내 "비워 두면 바둑이로 불러요", 고양이는 "나비로". 글자 수 없음 | 같음 |
| E-ADOPT-3 | 단추 줄 | 고양이. 내용을 알맞은 크기로 배치 | 취소, 데려오기 차례, 알맞은 크기 120x50과 180x50, 굵은 18, 데려오기만 주 행동. 줄이 본문 안 폭 312가 아니라 311로 놓여 `GridBagLayout`이 가장 작은 크기로 떨어져 취소 121x48, 데려오기 177x48 | 프로토타입과 일부러 다름([porting.md](../porting.md) 4절, 3절의 문제: 명세와 다름). 줄의 최대 폭을 본문에 맡겨 줄 312x50, 취소 (0, 0) 120x50, 데려오기 (132, 0) 180x50(디자인 시스템 10절 "높이 50") |
| E-ADOPT-4 | 창 안 크기와 머리 띠, 본문 아래 색 | 강아지, 고양이 | 내용 356x416, `pane` 356x419(디자인 시스템 10절의 356x419). 머리 띠 (0, 0) 356x52, `COOL_BOTTOM` 바탕과 맨 아래 `CARD_EDGE` 선, 띠 아래 흰색, 맨 아래 `#F5FAFD` | 같음 |
| E-ADOPT-5 | 펫 자리 | 강아지, 고양이 | 둘 다 312x162이고 본문 맨 위. 가운데 아래에 펫(강아지와 고양이 색이 다름), 모서리는 비어 있음 | 같음 |
| E-ADOPT-6 | `pane`의 둘레 | 강아지 | 단추 없음, 빈 테, 바탕 `#F5FAFD`, 빈 단추 줄을 없앰, 둘레 패널은 투명, 내용은 불투명 | 같음 |
| E-ADOPT-7 | 펫 자리의 시계 | 붙이기와 떼기 | 40밀리초 시계가 붙으면 돌고 떼면 멈춤, 처음 0.35초 동안 튐 | S7i로 넘김(#589). 이 몫에는 시계가 없어 펫은 처음 모습(시각 0, 튀지 않음)이다 |

### 3. 알게 된 것

- 디자인 시스템 10절의 "창 안 크기 356x419"는 `pane`의 크기이고, 내용(`panel`)은 356x416이다(E-ADOPT-4).
- 이름 칸의 글자 수 "0 / 10": 05는 "이름 칸은 고르기 창과 같고"라 적었고 고르기 창의 칸은 글자 수를 보인다(D-113, 07). 프로토타입 데려오기 창과 디자인 시스템 10절의 이름 줄에는 글자 수가 없어 프로토타입대로 없이 옮겼다.
