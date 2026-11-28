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
