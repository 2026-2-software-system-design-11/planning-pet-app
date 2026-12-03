# 설계 문서

교수님이 체크포인트마다 요구한 문서를 순서대로 쓴다. 팀 과제 양식은 CP1만 받았으므로, 다음 문서 목록은 개인과제 CP3 양식(`ssd_ip_checkpoint3_report_format.doc`)과 CP4 제출물 구성을 따른다.

## 폴더

```
docs/
├── README.md        이 파일. 목차와 폴더 규칙
├── decisions.md     결정 기록(D-번호). 모든 폴더의 문서가 가리킨다
├── spec/            제출 양식의 문서(01~07). 파일 이름 앞 번호가 양식 순서다
│   ├── diagrams/    spec 문서의 그림 원본(.puml)과 그림(.png)
│   │   ├── usecase/ 03의 유스케이스 다이어그램
│   │   ├── seq/     04의 시퀀스 다이어그램. 공통 꾸밈은 seq-common.iuml
│   │   ├── ui/      05의 화면 그림. 공통 부품은 ui-common.iuml
│   │   └── class/   07의 클래스 다이어그램. 공통 꾸밈은 class-common.iuml
│   └── screens/     05가 거는 지금 앱의 화면 그림. 창 없이 그렸다
├── ux/              사용자와 화면 경험. 페르소나, 유저플로우, 디자인 시스템
├── research/        결정의 근거가 된 조사와 측정
├── qa/              QA 결과, 사용성 자동 규칙, 수동 확인 목록, 결정 정리 점검
│   └── blind/       블라인드 예측 검사. 설명은 README
│       ├── prompts/ 예측, 판정, 평가에 쓴 지시문과 번호 대응
│       ├── round1/  1차 실제 동작, 판정, 잠근 예측과 결과
│       └── round2/  2차 실제 동작, 판정, 05 대조, 10원칙 평가, 잠근 예측과 결과
├── data/            기기 안에만 남는 사용 기록의 이벤트와 속성(README), 갈래마다 한 파일
└── porting/         프로토타입을 본 구현으로 옮기는 방법과 순서(README), 단위마다의 기록
```

## 새 문서를 둘 자리

- 양식에 있는 문서는 `spec/`에 `번호-이름.md`로 둔다.
- 양식에 없는 문서는 성격에 따라 `ux/`, `research/`, `qa/`, `data/`, `porting/` 가운데 한 곳에 둔다. `docs/` 바로 아래에는 README와 결정 기록만 둔다.
- 그림은 그 그림을 쓰는 문서 폴더의 `diagrams/` 아래, 파일 이름 앞머리(`usecase`, `seq`, `ui`, `class`)와 같은 이름의 폴더에 원본과 함께 둔다. 공통 꾸밈(`*-common.iuml`)은 그것을 include하는 그림과 같은 폴더에 둔다.
- 블라인드 검사를 다시 돌리면 `qa/blind/`에 `round3/`을 만든다. 잠근 파일의 이름은 sha256 기록과 맞춰야 하므로 바꾸지 않는다.
- 사용 기록의 이벤트는 갈래마다 `data/events-a.md`부터 `events-h.md`에 두고, 이벤트를 넣거나 값의 뜻을 바꾸는 PR이 코드보다 먼저 고친다.
- 본 구현으로 옮기는 단위의 기록은 `porting/`에 두고 [porting/README.md](porting/README.md) 1절 표의 "기록" 칸에 잇는다.
- `qa/prototype-flows.md`와 `qa/rules.md`는 지운 프로토타입의 검사가 만든 기록이다. 고치지 않는다.
- 문서를 옮기면 그 문서를 가리키는 링크와 함께 테스트(`ThemeTest`는 디자인 시스템을 읽는다), 자바 주석 속 경로도 고친다.

## 목차

| 순서 | 문서 | 양식의 절 |
|---|---|---|
| 01 | [개요와 요구사항](spec/01-requirements.md) | CHARACTERISTICS, REQUIREMENT LISTS |
| 02 | [유스케이스](spec/02-usecases.md) | USECASES |
| 03 | [유스케이스 다이어그램](spec/03-usecase-diagram.md) | USECASE DIAGRAM |
| 04 | [시퀀스 다이어그램](spec/04-sequence-diagram.md) | SEQUENCE DIAGRAM |
| 05 | [화면 설계](spec/05-ui-design.md) | USER INTERFACE DESIGNS |
| 06 | [함수 명세와 검사 표](spec/06-functions.md) | FUNCTION SPECIFICATION |
| 07 | [클래스 다이어그램](spec/07-class-diagram.md) | 개인과제 CP4 |
| - | [페르소나](ux/personas.md) | 양식에 없음. 사용자 열 명과 고정 데이터(D-37) |
| - | [유저플로우](ux/user-flows.md) | 양식에 없음. 페르소나별 흐름 35개, 06 커버리지 |
| - | [페르소나 선정 근거](research/persona-selection.md) | 양식에 없음. 통계, 채널, 점수 |
| - | [디자인 시스템](ux/design-system.md) | 양식에 없음. 색, 글꼴, 모양, 그림(D-30) |
| - | [디자인 방향 조사](research/design.md) | 양식에 없음. 디자인 시스템의 근거 |
| - | [결정 기록](decisions.md) | 양식에 없음. 무엇을 왜 정했는지 |
| - | [본 구현으로 옮기기](porting/README.md) | 양식에 없음. 프로토타입을 본 구현으로 옮기는 단위와 순서, 비교 기준 |
| - | [사용 기록](data/README.md) | 양식에 없음. 기기 안에만 남는 기록의 이벤트와 속성(D-159) |
| - | [저장 방식 측정](research/storage.md) | 양식에 없음. D-08과 D-111의 근거 |
| - | [QA 결과](qa/README.md) | 양식에 없음. 프로토타입 유저플로우 QA, 사용성 자동 규칙, 블라인드 검사, 수동 확인 목록 |

## 쓰는 규칙

- 설명과 화면 글자는 한국어, 식별자(클래스, 필드)는 영어로 쓴다.
- 요구사항, 유스케이스, 규칙에는 번호를 붙이고, 다른 문서는 그 번호로 가리킨다. 같은 내용을 두 곳에 쓰지 않는다.
- 정해지지 않은 것은 감추지 않고 각 문서 끝 "미정" 절에 `Q-번호`로 적고 `question` 라벨 이슈로 올린다. 정하면 [결정 기록](decisions.md)에 `D-번호`로 쓰고, 명세, 코드, QA 순서로 반영한다.
- 표기는 수업 슬라이드(`0. Diagrams`, `1. Requirements and Changes`, `0. Swing`)를 따른다.
