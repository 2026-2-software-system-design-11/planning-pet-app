# 단위 C5. 예시로 둘러보기

[본 구현으로 옮기기](../porting.md) 1절 표의 단위 C5(예시로 둘러보기)다. 07의 `Examples`([class-app](../diagrams/class-app.puml))를 `planningpet.app.model`에, `TaskController.clearSamples`([class-schedule-rules](../diagrams/class-schedule-rules.puml))를 `planningpet.schedule.controller`에 두고, `PetController.choose`의 `examples` 인자([class-pet](../diagrams/class-pet.puml), [seq-uc17](../diagrams/seq-uc17.puml))를 더한다. 기준은 05 반려동물 고르기 창 3번, 메인 "예시 지우기"와 입력 항목 10, 설정 6번, 그 밖의 창 "예시 지우기", 06 31번과 데이터 절 `sampleIds`, `sampleLooks`, 16번 `FIRST_RUN`, D-19, D-74, D-94, 프로토타입 `app/model/Examples`(64줄), `TaskController`의 `samples`, `clearSamples`, `PetController.choose`다.

C5는 화면 하나가 아니라 고르기 창, 홈, 설정에 걸친 편의 기능이고 손대는 화면에 쪽 안내가 없어 쪽 안내를 만들지 않는다. 프로토타입 몫은 약 95줄이고 테스트까지 짐작하면 약 730줄이라 셋으로 나눴다.

| 몫 | 이슈 | 옮기는 것 |
|---|---|---|
| C5a | #644 | 이 기록 파일, `Examples.fill`(수업 둘의 요일 반복 4주, 오늘 할 일 셋, 내일 할 일 하나, 기간 할 일 하나, `sampleIds`와 `sampleLooks`) |
| C5b | #645 | `Examples`의 고친 예시 판단과 남은 예시 세기, `PetController.choose(kind, name, examples)`, 고르기 창 "예시로 둘러보기" 단추, `Main.open`이 홈과 설정에 남은 예시를 넣기 |
| C5c | #646 | `TaskController.clearSamples(confirm)`, "예시 지우기" 확인 창, `Main.open`이 홈과 설정의 "예시 지우기"를 잇기. #507(`TaskController`)과 S4 O1(저장에 실패했을 때 돌려줄 수)을 기다린다 |

이 단위가 옮기지 않는 것:

- `AppData`의 `sampleIds`, `sampleLooks`, `setSamples`와 `SampleLook`은 M7([app-data.md](app-data.md)), 저장의 `sample` 표는 M8([store.md](store.md))이 옮겼다.
- 홈 예시 띠와 그 함수 필드는 S3ac, S3ad([home.md](home.md)), 설정 "예시 지우기" 줄과 함수 필드는 S10b([settings.md](settings.md)), 고르기 창의 "예시로 둘러보기" 단추는 S2j와 S2m([pick.md](pick.md))이 듣는 이 없이 옮겼다. 이 단위는 그 필드를 채우고 단추에 듣는 이를 단다.
- 펫 말 `FIRST_RUN`의 예시 갈래와 `SAMPLES_CLEARED`는 M10([pet-talk.md](pet-talk.md))이 옮겼다.
- T-EX-2 처음 상태의 "빠른 추가로 넣고"는 C4다. C5c는 `TaskBook.add`로 넣는다.

07 안에서 정한 것과 그 까닭:

- **끝낸 예시는 `Task.finish(오늘, 0, 0, null)`로 끝낸다.** `Examples`는 `app.model`이라 `Task`의 패키지 안 세터를 부를 수 없다. `finish`는 받은 포인트와 경험치가 0이면 받은 날을 null로 둔다(M9 [rewards.md](rewards.md)). 06 31번 "끝낸 예시에도 보상은 없다"와 같고, 프로토타입이 `done`과 `doneDay`만 바꾼 것과 같은 값이다. 보상 규칙 `Rewards.complete`를 부르지 않으므로 포인트, 경험치, 하루 상한 횟수가 그대로다.
- **유형과 메모는 `TaskDraft`에 넣는다.** 같은 까닭으로 넣은 뒤 바꿀 수 없다. 프로토타입은 넣은 뒤 `category`와 `memo`를 바꿨다. 넣는 값은 같다.
- **남은 예시와 고친 예시 세기는 `Examples`의 읽기만 하는 static 함수로 둔다(C5b).** 07에 없다. 홈의 예시 띠와 설정의 "예시 일정 {수}개"는 `TaskController`(#507) 없이 세어야 하고, `clearSamples`도 같은 셈을 쓴다. 07 읽는 법은 값을 읽기만 하는 메서드를 그리지 않는다(task-dialog.md S4j의 `seriesEnd`와 같은 꼴). 프로토타입은 `TaskController.samples()`와 `Examples.edited`에 나눠 두었다.
