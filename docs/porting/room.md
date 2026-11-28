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
| S7h | #588 | `pet.view.AdoptDialog`의 창 내용 |
| S7i | #589 | `pet.view.PetScreen`의 화면 틀, 머리 카드, 펫 칩, 데려오기 잇기 |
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

## S7b. 부품

나의 방(S7c~S7j)이 쓰는 부품을 더한다. `planningpet.common.view`의 `Icons` 열한 종(`CART`, `SOFA`, `BOX`, `GAMEPAD`, `SEARCH`, `BALL`, `GRID`, `DOTS`, `PLANT`, `CLOSE`, `EYE`), `Images`의 아이템 그림 열하나와 쇼핑백 `SHOP_BAG`, 위에 붙여 맞추기 `fitTop`, 상점 칸의 아이템 카드 `planningpet.shop.view.ShopCard`다. 기준은 프로토타입 `common/view/Icons`, `Images`, `shop/view/ShopCard`, 디자인 시스템 5절, 6절, 9절, 10절이다. 06에 이 부품들의 검사 줄은 없다. 그림 파일은 프로토타입 `prototype/assets`의 파일과 같고 `Images.load`가 읽는 `src/main/resources/assets`에 둔다.

07 안에서 정한 것과 그 까닭:

- **아이콘 열하나는 프로토타입 `Kind` 차례대로 둔다**([character.md](character.md) S8d2와 같은 규칙). 기준 그림 없이 `IconsTest`의 `NEW` 모음에 더해 동작으로 본다.
- **`ShopCard`는 `shop.view`에 두고 아이템을 M15의 `Item`으로 받는다.** 07 class-shop-stats의 `shop.view`이고, 가격은 `Item.price()`, 이름은 `ItemId.label()`이다. 프로토타입의 공개 필드 `item`은 `getItem()`으로 둔다(본 구현에 공개 필드가 없다).
- **그림 자리는 패키지 안 `picture`로 뗀다.** 지금은 열세 아이템에 다 그림이 있어 프로토타입의 "그림이 없으면 상자 아이콘" 갈래를 카드로는 넣어 볼 수 없다. 테스트가 그림과 `null`을 넘겨 본다.

### 1. 화면에서 따라 할 단계

상점 칸의 카드 줄(S7e)이 생긴 뒤에 따라 할 수 있다.

1. 꾸미기 상점의 카드는 흰 카드에 아이템 그림, 이름, 동전과 "200P" 같은 가격이다. 보유한 아이템은 가격 대신 체크가 붙은 연민트 알약 "보유 중"이다.
2. 카드에 마우스를 올리면 바탕이 조금 어두워지고 손 모양 커서다. 툴팁은 사지 않은 것 "누르면 미리보기에서 볼 수 있어요", 가졌지만 놓지 않은 것 "가지고 있어요. 방에 놓지 않았어요", 놓인 것 "방에 놓여 있어요"다.
3. 카드를 누르면 바탕이 연민트, 테두리가 굵은 민트가 되고 오른쪽 위에 흰 테의 체크 배지가 붙는다.

### 2. 입력의 경계와 프로토타입 결과

프로토타입 결과는 프로토타입 `Icons`, `Images`, `ShopCard`의 코드를 읽어 적었다(돌리지 않았다). 그림 크기는 저장소의 그림 파일을 읽어 잰 값이다. 카드는 104x150으로 두고 그린다. 카드 몸은 (2, 8)부터 99x138, 모서리 16이다. "본 구현" 칸은 `IconsTest`, `ImagesTest`, `ShopCardTest`가 번호 이름의 테스트로 확인한다. E-ICON-1~7, E-IMG-1~6은 [icons.md](icons.md), [character.md](character.md)가 썼다.

| 번호 | 입력과 경계 | 넣은 값 | 프로토타입 결과 | 본 구현 |
|---|---|---|---|---|
| E-ICON-8 | 새 아이콘 열하나 | 열한 종을 (2, 2)에 크기 24, 7, 1, 0으로 빨강 | 24 칸 격자의 선과 채움(카트 바퀴, 게임패드 단추, 격자, 점 셋)을 크기만큼 늘려 상자 안에 그리고 넘긴 색만 쓴다. 0은 아무것도 그리지 않는다 | 같음. E-ICON-7과 같은 테스트가 본다 |
| E-IMG-7 | 아이템 그림 열셋 | 열세 아이템을 두 번씩 | 그림을 잘라 담아 두며 다시 부르면 같은 그림이다 | 같음. 자른 그림은 가장자리 네 줄마다 알파 24를 넘는 픽셀이 있다. 소파 461x279, 우드 침대 98x82 |
| E-IMG-8 | 쇼핑백 | `SHOP_BAG` | 자르지 않고 읽는다 | 같음. 152x97 |
| E-IMG-9 | 위에 붙여 맞추기 | 20x10을 (0, 0)의 30x30에, (5, 4)의 25x32에, 10x20을 (0, 0)의 30x30에 | 가로는 가운데, 세로는 위에 붙인다. 맞춘 크기와 남는 몫은 버림한다 | 같음. 칠한 상자 0 0 29 14, 5 4 29 15, 7 0 21 29 |
| E-SCARD-1 | 크기와 한 줄 글 | 책장을 사지 않음, 쿠션을 가짐, 가지고 놓음, 사지 않고 놓임 | 바라는 크기 104x150. 글은 "책장 200P", "쿠션 보유 중", "쿠션 보유 중 ✓", "쿠션 50P"(가지지 않으면 놓임을 보지 않는다) | 같음 |
| E-SCARD-2 | 툴팁 셋 | E-SCARD-1의 앞 셋 | "누르면 미리보기에서 볼 수 있어요", "가지고 있어요. 방에 놓지 않았어요", "방에 놓여 있어요" | 같음 |
| E-SCARD-3 | 고른 카드 | 고른 책장 카드 | 바탕 `MINT_PALE`, 테두리 `MINT` 굵기 2.2, 오른쪽 위 (83, 0)부터 26x26 흰 원과 그 안 (85, 2)의 22 `CHECK` 아이콘(`MINT_DEEP`). 고르지 않으면 바탕 `CARD_TOP`, 테두리 `CARD_EDGE` 굵기 1, 배지 없음 | 같음 |
| E-SCARD-4 | 마우스 올림 | 고르지 않은 것과 고른 것에 마우스 올림 | 고르지 않으면 바탕 `CARD_BOTTOM`, 테두리는 그대로다. 고르면 `MINT_PALE` 그대로다 | 바탕은 같음. 고르지 않은 카드의 테두리는 프로토타입과 일부러 다름([porting.md](../porting.md) 4절, 명세와 다름): 디자인 시스템 1절 `MINT_LINE` 줄대로 `MINT_LINE`이다. 05, 06이 정하지 않음, 페르소나 투표 전 잠정(상수 `HOVER_EDGE`, [쪽 안내](../pages/room.md) O7) |
| E-SCARD-5 | 가격 줄과 알약 | 책장(200P)과 가진 쿠션 | 가격은 아주 굵은 14의 `INK` 글과 그 앞 16 동전(`COIN`)을 함께 가운데에 둔다. 줄의 위 끝은 몸 아래 끝에서 26 위(104x150이면 120)이고 동전은 그 2 아래다. 보유 중은 굵은 12 글 폭 + 36, 높이 20의 `MINT_SOFT` 알약을 가운데에 두고 앞에 `ICON` 선 체크(1.8)다 | 같음 |
| E-SCARD-6 | 부품 성질 | 새 카드 | 불투명하지 않음, 내용 칸을 채우지 않음, 테두리와 초점을 그리지 않음, 마우스 올림 켬, 손 커서 | 같음 |
| E-SCARD-7 | 그림 자리 | 카드 몸 99x138, 195x138, 75x138에 10x20 그림과 `null` | 그림 칸은 폭 - 24와 높이 - 66 가운데 작은 쪽의 네모이고 가로 가운데, 몸 위에서 10이다. 그림은 그 안에 가운데 맞춘다. 그림이 없으면 그 칸 가운데에 반 크기의 `BOX` 아이콘(`ICON`)이다 | 같음. 99x138이면 72 칸이라 그림은 (33, 18)부터 36x72 |

### 3. 알게 된 것

- 디자인 시스템 6절 그림 표의 "캣타워와 우드 침대는 파일이 없다"는 옛 글이다. 지금 프로토타입 `assets/items`에 `cat-tower.png`, `bed.png`가 있고 본 구현도 열세 아이템에 다 그림이 있다. 글은 디자인 시스템을 고치는 일과 함께 고친다(아래 O8과 같은 때).
- 디자인 시스템 1절 색 표의 `MINT_LINE` 줄은 "마우스를 올린 버튼과 아이템 카드의 테두리"다. 프로토타입 카드는 마우스를 올려도 테두리가 `CARD_EDGE`다. 읽는 법이 둘이라 [쪽 안내](../pages/room.md) O7로 두고, 마우스를 올린 카드의 테두리를 `MINT_LINE`으로 고쳤다(E-SCARD-4, 잠정).
- 색 표의 `CHECK` 줄은 "방에 놓인 아이템 카드의 테두리와 체크 배지"인데, D-53, 디자인 시스템 5절, 10절과 프로토타입은 고른 카드에 `MINT` 테두리와 배지(`MINT_DEEP`)를 붙이고 놓인 카드는 그림에 표시가 없다(글과 툴팁뿐). [쪽 안내](../pages/room.md) O8로 두고 프로토타입대로 옮겼다. 색 표 글을 고치는 일은 페르소나 투표를 기다린다.
