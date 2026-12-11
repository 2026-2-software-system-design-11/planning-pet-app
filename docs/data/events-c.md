# 사용 기록 C: 계획을 넣기

[사용 기록](README.md)의 갈래 C다(#792). 값 목록의 글은 코드의 값을 소문자로 적은 것이다.

- `kind`: `task`(할 일), `fixed`(고정 일정)
- `field`: `kind`(종류), `title`(제목), `category`(유형), `date`(날짜), `period`(기간 안에 하기), `due`(마감일), `start`(시작 시각), `minutes`(걸리는 시간), `memo`(메모), `repeat`(반복), `repeat_end`(반복 끝나는 날)

## quick_chip_picked

홈 빠른 추가의 15분, 30분, 60분 칩을 눌러 예상 소요 시간을 바꾼 때. 이미 고른 칩을 다시 누르면 남기지 않는다. 처음 고른 칩은 30분이고 저장하지 않는다.

| 속성 | 종류 | 값이나 부호 | 빈 값 | 들어간 앱 버전 |
|---|---|---|---|---|
| `minutes` | 수 | 고른 칩의 분. 15, 30, 60 | 없음 | 1.0.3 다음 |

## task_dialog_opened

일정 추가나 수정 창이 뜬 때.

| 속성 | 종류 | 값이나 부호 | 빈 값 | 들어간 앱 버전 |
|---|---|---|---|---|
| `dialog_ref` | 가명 | 창 하나의 값. `task_dialog_closed`와 `form_error_shown`이 같은 값이다 | 없음 | 1.0.3 다음 |
| `mode` | 목록 | `add`(추가), `edit`(수정) | 없음 | 1.0.3 다음 |
| `from` | 목록 | 추가는 `home_button`, `schedule_button`, `shortcut`(N). 수정은 `pencil`, `double_click`, `menu`(오른쪽 버튼 메뉴) | 없음 | 1.0.3 다음 |
| `place` | 목록 | 수정한 일정이 보인 자리. `home`(홈 목록), `schedule_list`(일정관리 오른쪽 목록), `timetable`(일정관리 시간표) | 추가 창 | 1.0.3 다음 |
| `kind` | 목록 | 열 때의 종류 | 없음 | 1.0.3 다음 |
| `is_series`, `is_period` | 참거짓 | 반복 사본인가, 기간 할 일인가. 추가 창이면 거짓이다 | 없음 | 1.0.3 다음 |
| `is_sample` | 참거짓 | 예시로 들어온 일정인가(고친 예시도 든다) | 없음 | 1.0.3 다음 |

## task_dialog_closed

일정 추가나 수정 창이 닫힌 때. 저장에 실패하거나 검사에 걸리거나 물음에서 취소하면 창이 남아 닫힘이 없다. 창이 떠 있는 채 앱을 끝내면 남지 않는다.

| 속성 | 종류 | 값이나 부호 | 빈 값 | 들어간 앱 버전 |
|---|---|---|---|---|
| `dialog_ref` | 가명 | `task_dialog_opened`의 값 | 없음 | 1.0.3 다음 |
| `outcome` | 목록 | `saved`, `deleted`, `cancel`(취소 단추), `esc`, `window_close`(창 틀의 닫기), `app_close`(다른 앱이 처음부터 시작해 앱이 닫음) | 없음 | 1.0.3 다음 |
| `save_presses` | 수 | 저장을 누른 수(Enter도 센다). 0 이상 | 없음 | 1.0.3 다음 |
| `error_fields` | 목록 묶음 | 저장을 눌러 빨간 글이 뜬 칸 | 없으면 빈 묶음 | 1.0.3 다음 |
| `blocked_typed` | 참거짓 | 받을 수 없는 글을 친 채 저장을 눌러 막힌 적이 있는가 | 없음 | 1.0.3 다음 |
| `changed_fields` | 목록 묶음 | 닫힐 때 값이 열 때와 다른 칸 가운데 사람이 고친 것. 떠 있는 동안 다른 앱의 저장을 따라간 값은 열 때의 값으로 친다 | 없으면 빈 묶음 | 1.0.3 다음 |
| `auto_fields` | 목록 묶음 | 값이 열 때와 다른 칸 가운데 앱이 맞춘 것. 고르지 않은 마감과 반복 끝, 만지지 않은 시작 시각, "밤 4시"로 옮긴 날짜, 종류나 반복 때문에 꺼진 기간, 기간 때문에 꺼진 시작 시각이다 | 없으면 빈 묶음 | 1.0.3 다음 |
| `kind` | 목록 | 닫힐 때의 종류 | 없음 | 1.0.3 다음 |
| `is_period` | 참거짓 | 닫힐 때 기간 안에 하기가 켜져 있는가 | 없음 | 1.0.3 다음 |
| `repeat` | 목록 | 닫힐 때의 반복. `none`, `daily`(매일), `weekly`(요일) | 없음 | 1.0.3 다음 |
| `seconds` | 수 | 떠 있던 초 | 없음 | 1.0.3 다음 |

## form_error_shown

저장을 눌러 빨간 글이 뜬 때. 칸마다 한 건이다. 칸을 고칠 때마다 다시 검사해 보이는 글과 저장 앞에 보이는 마감의 글은 남기지 않는다. 친 글을 받지 않아 저장이 막힌 것은 `typed_value_read`의 `rejected`다.

| 속성 | 종류 | 값이나 부호 | 빈 값 | 들어간 앱 버전 |
|---|---|---|---|---|
| `dialog_ref` | 가명 | 그 창의 `task_dialog_opened`나 `time_editor_opened`의 값 | 빠른 추가 | 1.0.3 다음 |
| `place` | 목록 | `quick_add`(빠른 추가), `task_dialog`(추가와 수정 창), `time_editor`(시각 고치기 창) | 없음 | 1.0.3 다음 |
| `field` | 목록 | 글이 뜬 칸 | 없음 | 1.0.3 다음 |
| `message_id` | 목록 | 글의 종류. 아래 표 | 없음 | 1.0.3 다음 |
| `press_no` | 수 | 그 창에서 저장을 누른 몇 번째인가. 1 이상 | 없음 | 1.0.3 다음 |
| `after_merge` | 참거짓 | 다른 앱이 바꾼 값과 합친 뒤에 뜬 것인가 | 없음 | 1.0.3 다음 |

| `message_id` | 뜻 |
|---|---|
| `title_blank`, `title_long` | 제목이 빈 것, 100자를 넘은 것 |
| `due_fixed` | 고정 일정에 기간을 넣은 것 |
| `due_before_start`, `due_before_today`, `due_before_placed` | 마감이 시작일보다, 오늘보다, 시각을 정해 둔 날보다 전인 것 |
| `start_after_placed` | 시작일이 시각을 정해 둔 날보다 후인 것(글은 마감 칸에 뜬다) |
| `start_missing` | 고정 일정에 시작 시각이 없는 것 |
| `start_step`, `start_end`, `start_step_end` | 5분 단위가 아닌 것, 다음 날 04:00까지 끝나지 않는 것, 둘 다인 것 |
| `minutes_range` | 걸리는 시간이 10분부터 720분까지의 5분 단위가 아닌 것 |
| `memo_long` | 메모가 1000자를 넘은 것 |
| `repeat_period` | 기간 할 일에 반복을 넣은 것 |
| `repeat_no_day`, `repeat_end_before`, `repeat_no_copy`, `repeat_too_many` | 요일을 고르지 않은 것, 끝이 날짜보다 전인 것, 끝까지 반복하는 날이 없는 것, 사본이 너무 많은 것 |

## typed_value_read

시작 시각이나 걸리는 시간 칸에 친 글을 앱이 읽은 때. 칸의 값과 같은 글과 빈 글은 읽지 않는다. 받지 않은 글을 고치지 않고 다시 읽은 것은 한 건이다. 친 글은 남기지 않는다.

| 속성 | 종류 | 값이나 부호 | 빈 값 | 들어간 앱 버전 |
|---|---|---|---|---|
| `place` | 목록 | `task_dialog`, `time_editor` | 없음 | 1.0.3 다음 |
| `field` | 목록 | `start`, `minutes` | 없음 | 1.0.3 다음 |
| `result` | 목록 | `same`(알리는 글 없이 받음), `adjusted`(맞추거나 어떻게 읽었는지 알림), `rejected`(받지 않음) | 없음 | 1.0.3 다음 |
| `reason` | 목록 | `unreadable`(받지 않음), `half_hour`("반 시간"), `under_min`(10분 아래), `over_max`(720분 위), `step`(5분 단위로 맞춤), `due_limit`(마감 안으로), `next_day`(다음 날로 옮김), `day_end`(03:55로), `midnight_am`("오전 12시"), `am_dropped`(오전을 뺌), `afternoon`(1~8시를 오후로) | `same` | 1.0.3 다음 |
| `moved_day` | 참거짓 | 날을 옮겼는가("밤 4시") | 없음 | 1.0.3 다음 |
