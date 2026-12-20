#!/usr/bin/env python3
"""사용 로그로 개선안을 고르고 판정하는 분석(docs/research/usage-log-experiment.md).

로그(events.jsonl)만 읽는다. 시뮬레이터의 정답 파일은 읽지 않으므로 실사용 로그에도 그대로 쓴다.
로그 폴더 아래 어디에 있든 events.jsonl을 모두 찾아 설치 id로 묶는다.

  python3 eval.py rank <로그 폴더>                    2절 이탈 순위표와 되돌이 세 갈래
  python3 eval.py judge <대조군> <처치군> [기준선]      4~5절: 행동 넷과 가드레일을 하나씩 비교(넷을 묶는 지수는 쓰지 않음)
"""
import json, os, sys, random, statistics
from datetime import datetime, timedelta
from collections import defaultdict

EXITS = ("앱 창 숨김", "앱 끝내기", "앱 창 내림", "앱 창 뒤로 감")
WEEK = timedelta(days=7)


def t(s): return datetime.strptime(s[:16], "%Y-%m-%d %H:%M")
def app_day(s): return (t(s) - timedelta(hours=4)).date()


def load(root):
    """설치 id → 이벤트 목록(시각, 실행, 순번 차례)."""
    by = defaultdict(list)
    for d, _, fs in os.walk(root):
        if "events.jsonl" in fs:
            for i, l in enumerate(open(os.path.join(d, "events.jsonl"), encoding="utf-8")):
                e = json.loads(l)
                e["_i"] = i
                e["_dir"] = os.path.basename(d)
                by[e["설치 id"]].append(e)
    for k in by:
        by[k].sort(key=lambda e: (e["시각"][:16], e["_i"]))
    return dict(by)


def bought(e):
    return e["종류"] == "저장된 행동" and e["이름"] == "아이템 사기" and e["저장"] and e["포인트"] < e["대상"]["전 포인트"]


def gained(e):
    return e["종류"] == "저장된 행동" and e["저장"] and e["포인트"] is not None and e["포인트"] > e["대상"].get("전 포인트", e["포인트"])


def sessions(ev):
    """앱 창 보임(또는 앱 실행)부터 떠남 이벤트나 다음 보임까지를 한 번으로 본다."""
    out, cur = [], None
    for e in ev:
        n = e["이름"]
        start = n == "앱 실행" or (n == "앱 창 보임" and not (cur and cur["pending"] and cur["run"] == e["실행 id"]))
        if start:
            cur = {"run": e["실행 id"], "pending": n == "앱 실행", "ev": [e], "exit": None,
                   "screen": e["대상"].get("화면") if n == "앱 창 보임" else None}
            out.append(cur)
            continue
        if cur is None:
            continue
        if n == "앱 창 보임" and cur["pending"]:
            cur["pending"], cur["screen"] = False, e["대상"].get("화면")
        cur["ev"].append(e)
        if n in EXITS:
            cur["exit"] = e
    return out


def reached(ev):
    """이탈 칸과 되돌이 칸([S-8])마다 처음 닿은 시각. 2절 표의 "닿았다"는 기준을 그대로 옮겼다."""
    first = {}

    def hit(k, e):
        first.setdefault(k, e["시각"][:16])

    for s in sessions(ev):
        ex = s["exit"]
        in_room = s["screen"] == "나의 방"
        went = False      # 이 번에 화면 이동으로 나의 방에 갔는가
        checked = False
        visit_card = None  # 화면 이동으로 나의 방에 온 뒤 카드를 골랐는가(None이면 방문 중이 아님)
        for e in s["ev"]:
            n = e["이름"]
            if e["종류"] == "화면 이동":
                if visit_card is False:
                    hit("[S-6a]", e)
                visit_card = None
                if e["대상"]["후"] == "나의 방":
                    went, visit_card = True, False
            if n == "할 일 완료" and e["저장"]:
                checked = True
            if n == "카드 고름과 고르기 풂" and e["대상"].get("동작") == "고름":
                if visit_card is False:
                    visit_card = True
                if not e["대상"].get("살 수 있는지") and not e["대상"].get("보유"):
                    hit("[S-8]", e)
            if n == "구매 확인 창의 답과 결과" and e["대상"].get("답") in ("취소", "창 닫기"):
                hit("[S-11]", e)
        if ex is not None:
            if visit_card is False:
                hit("[S-6a]", ex)
            if not went and not in_room:
                hit("[3-11]" if checked else "[1-8] [2-11]", ex)
    return first


def rank(root):
    data = load(root)
    rows = defaultdict(lambda: [0, 0])
    s8_users = []
    for inst, ev in data.items():
        buys = [t(e["시각"]) for e in ev if bought(e)]
        for k, when in reached(ev).items():
            w = t(when)
            # [S-8] 포인트 모자람은 이탈이 아니다. 카드를 골라 사려는 마음은 이미 보였고,
            # 포인트를 모아 돌아오는 되돌이라 순위표에 넣지 않고 아래 세 갈래로만 본다.
            if k == "[S-8]":
                s8_users.append((inst, w))
                continue
            rows[k][0] += 1
            if not any(w <= b <= w + WEEK for b in buys):
                rows[k][1] += 1
    names = {"[1-8] [2-11]": "나의 방에 가지 않음", "[3-11]": "체크만 하고 떠남", "[S-6a]": "고르지 않음",
             "[S-11]": "확인 창에서 물러남"}
    order = sorted(names, key=lambda k: (-rows[k][1], -rows[k][0]))
    print(f"설치 {len(data)}개\n")
    print("| 순위 | 이탈 | 닿은 사용자 수 | 놓친 사용자 수 |\n|---|---|---|---|")
    for i, k in enumerate(order, 1):
        print(f"| {i} | {k} {names[k]} | {rows[k][0]} | {rows[k][1]} |")
    # 되돌이 세 갈래: [S-8]에 닿은 사용자가 포인트를 모아 돌아오는 길이 어디까지 이어지나
    g = [0, 0, 0]
    for inst, w in s8_users:
        ev = data[inst]
        after = [e for e in ev if w < t(e["시각"]) <= w + WEEK]
        got = next((t(e["시각"]) for e in after if gained(e)), None)
        back = got and any(t(e["시각"]) > got and (e["대상"].get("후") == "나의 방" or e["대상"].get("화면") == "나의 방")
                           for e in after if e["이름"] in ("화면 이동", "앱 창 보임"))
        if back and any(bought(e) for e in after):
            g[0] += 1
        elif back:
            g[1] += 1
        else:
            g[2] += 1
    print(f"\n되돌이 [S-8] 포인트 모자람(이탈 아님)에 닿은 사용자 {len(s8_users)}명: 모아 돌아와 삼 {g[0]}, 돌아왔지만 안 삼 {g[1]}, 7일 안에 안 돌아옴 {g[2]}")
    return order, rows


def gained_check(e):
    return e["이름"] == "할 일 완료" and e["저장"] and e["포인트"] > e["대상"]["전 포인트"]



# ---------------- 4~5절: 행동 넷과 가드레일을 하나씩 본다 ----------------
# 사고 싶은 마음을 보이는 행동 넷. 사용자마다 첫 포인트 체크부터 7일 값을 낸다.
# 2026-12-20 사용자가 넷을 하나의 지수로 묶지 않고 따로 보기로 했다. 묶는 식과 채택 결정 규칙은 정하지 않았다.
DESIRE = {
    "V": "나의 방을 본 날 수",
    "P": "스스로 고른 서로 다른 아이템 수",
    "K": "산 횟수",
    "D": "순 사용 포인트",
}
# 가드레일. 행동 넷과 같은 규칙으로 본다. 방향 +1은 높을수록 좋음, -1은 낮을수록 좋음.
GUARDS = {
    "G1": ("미리 체크 비율", -1),
    "G2": ("체크 취소 비율", -1),
    "G3": ("상한 도달", -1),
    "G4": ("체크한 할 일 수", +1),
    "G5": ("되판 횟수 ÷ 산 횟수", -1),
    "G6": ("구매 확인 창에서 물러난 비율", -1),
    "G7": ("앱을 연 날 수", +1),
}
RATES = {"G1", "G2", "G3", "G5", "G6"}
DELTA_SHARE = 0.20   # 참는 나빠짐: 기준 군 평균의 20%
DELTA_RATE = 0.05    # 비율 가드레일은 평균이 0 가까이라 20%가 뜻이 없어 5%p로 둔다
ALPHA = 0.05


def desire_values(ev):
    """사용자 한 명의 7일 값. 포인트를 받은 체크가 없으면 None(세지 않는 사용자)."""
    checks = [e for e in ev if gained_check(e)]
    if not checks:
        return None
    t0 = t(checks[0]["시각"])
    w = [e for e in ev if t0 <= t(e["시각"]) < t0 + WEEK]
    # V: 나의 방이 새로 뜬 달력 날짜(자정 기준, 2026-12-20 정함). 띄워 둔 채 날짜만 바뀐 날은 이벤트가 없어 세지 않는다
    room_days = {t(e["시각"]).date() for e in w
                 if (e["종류"] == "화면 이동" and e["대상"].get("후") == "나의 방")
                 or (e["이름"] == "앱 창 보임" and e["대상"].get("화면") == "나의 방")}
    # P: 아직 안 가진 아이템 카드를 스스로 고른 것만 센다(보유 거짓, 경로 없음)
    own = {e["대상"].get("아이템") for e in w
           if e["이름"] == "카드 고름과 고르기 풂" and e["대상"].get("동작") == "고름"
           and e["대상"].get("보유") is False and not e["대상"].get("경로")}
    # K: 구매 확인 창에서 구매하기를 눌러 결과가 "샀음"인 횟수
    bought_ok = [e for e in w if e["이름"] == "구매 확인 창의 답과 결과" and e["대상"].get("결과") == "샀음"]
    buys = [e for e in w if bought(e)]
    sells = [e for e in w if e["이름"] == "되팔기" and e["저장"]]
    spend = sum(e["대상"]["전 포인트"] - e["포인트"] for e in buys)
    back = sum(e["포인트"] - e["대상"]["전 포인트"] for e in sells)
    done = [e for e in w if e["이름"] == "할 일 완료" and e["저장"]]
    undo = [e for e in w if e["이름"] == "할 일 완료 취소" and e["저장"]]
    answers = [e for e in w if e["이름"] == "구매 확인 창의 답과 결과"]
    days = {app_day(e["시각"]) for e in w}
    v = {
        "V": float(len(room_days)),
        "P": float(len(own)),
        "K": float(len(bought_ok)),
        "D": float(spend - back),
        "G1": sum(1 for e in done if e["대상"].get("시작 시각 전")) / len(done) if done else None,
        "G2": len(undo) / len(done) if done else None,
        "G3": 1.0 if any(e["포인트"] == e["대상"]["전 포인트"] for e in done) else 0.0,
        "G4": float(len(done)),
        "G5": len(sells) / len(buys) if buys else None,
        "G6": sum(1 for e in answers if e["대상"].get("답") in ("취소", "창 닫기")) / len(answers) if answers else None,
        "G7": float(len(days)),
    }
    v["_auto"] = sum(1 for e in w if e["이름"] == "카드 고름과 고르기 풂" and e["대상"].get("경로"))
    v["_exp"] = defaultdict(int)
    for e in w:
        if e["종류"] == "실험":
            v["_exp"][e["이름"]] += 1
    v["_dir"] = ev[0]["_dir"]
    return v


def _mean(xs):
    xs = [x for x in xs if x is not None]
    return statistics.mean(xs) if xs else None


def _sd(xs):
    xs = [x for x in xs if x is not None]
    return statistics.stdev(xs) if len(xs) >= 2 else 0.0


def _q(xs, p):
    xs = sorted(xs)
    return xs[min(len(xs) - 1, max(0, int(p * len(xs))))]


def mark(k, lo90, lo_strict, hi_strict, delta):
    """검사 하나의 판정 낱말. 뚜렷함은 한쪽 유의수준 ALPHA/검사 수로 본다."""
    if k not in lo90:
        return "셀 수 없음"
    if hi_strict[k] < 0:
        return "뚜렷한 나빠짐"
    if lo_strict[k] > 0:
        return "뚜렷한 좋아짐"
    return "여유 안" if lo90[k] > -delta[k] else "여유를 못 막음"


