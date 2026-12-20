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


def judge(croot, xroot, broot=None, n_boot=4000, seed=7):
    """행동 넷(V, P, K, D)과 가드레일(G1~G7)을 하나씩 비교한다. 검사마다 판정 낱말을 담은 dict를 돌려준다."""
    C = [u for u in (desire_values(ev) for ev in load(croot).values()) if u]
    X = [u for u in (desire_values(ev) for ev in load(xroot).values()) if u]
    B = [u for u in (desire_values(ev) for ev in load(broot).values()) if u] if broot else C
    ref = "기준선" if broot else "대조군"
    checks = {k: (DESIRE[k], +1) for k in DESIRE}
    checks.update(GUARDS)
    # 참는 나빠짐 δ와 표준편차 단위의 자는 기준 군(기준선이 있으면 기준선, 없으면 대조군)에서 낸다
    base = {k: _mean(u[k] for u in B) for k in checks}
    delta = {k: (DELTA_RATE if k in RATES else DELTA_SHARE * abs(base[k] or 0.0)) for k in checks}
    a1 = ALPHA / len(checks)   # 뚜렷함은 검사 수만큼 엄하게 본다

    def diffs(cs, xs):
        out = {}
        for k, (_, way) in checks.items():
            mc, mx = _mean(u[k] for u in cs), _mean(u[k] for u in xs)
            out[k] = None if mc is None or mx is None else (mx - mc) * way + 0.0   # 좋은 쪽이 +가 되게 맞춘 차이
        return out

    est = diffs(C, X)
    # 신뢰구간: 같은 사람의 짝(폴더 번호 끝 두 자리)이 모두 있으면 짝을 함께 뽑고, 아니면 군마다 사용자를 다시 뽑는다
    key = lambda u: int(u["_dir"][1:]) % 100 if u["_dir"][1:].isdigit() else u["_dir"]
    cm, xm = {key(u): u for u in C}, {key(u): u for u in X}
    pairs = sorted(set(cm) & set(xm))
    paired = len(pairs) == len(C) == len(X)
    rnd = random.Random(seed)
    boots = defaultdict(list)
    for _ in range(n_boot):
        if paired:
            pick = [rnd.choice(pairs) for _ in pairs]
            bc, bx = [cm[p] for p in pick], [xm[p] for p in pick]
        else:
            bc, bx = [rnd.choice(C) for _ in C], [rnd.choice(X) for _ in X]
        for k, d in diffs(bc, bx).items():
            if d is not None:
                boots[k].append(d)

    lo90 = {k: _q(v, 0.05) for k, v in boots.items()}
    hi90 = {k: _q(v, 0.95) for k, v in boots.items()}
    lo_strict = {k: _q(v, a1) for k, v in boots.items()}
    hi_strict = {k: _q(v, 1 - a1) for k, v in boots.items()}
    marks = {k: (mark(k, lo90, lo_strict, hi_strict, delta) if est[k] is not None else "셀 수 없음") for k in checks}

    unit = lambda k: k in RATES
    f = lambda k, v: "없음" if v is None else (f"{v * 100:.1f}%" if unit(k) else f"{v:.2f}")
    fd = lambda k, v: "없음" if v is None else (f"{v * 100:+.1f}%p" if unit(k) else f"{v:+.2f}")
    print(f"센 사용자: 대조군 {len(C)}명, 처치군 {len(X)}명, {'짝 ' + str(len(pairs)) + '쌍' if paired else '짝 없음'}. "
          f"참는 나빠짐 δ와 표준편차 단위는 {ref} {len(B)}명에서 냈다")
    print(f"\n넷을 하나로 묶는 지수와 채택 결정은 쓰지 않는다(2026-12-20). 값마다 따로 본다. "
          f"차이와 신뢰구간은 좋은 쪽이 +가 되게 맞췄다(낮을수록 좋은 G1, G2, G3, G5, G6은 처치군이 낮으면 +). "
          f"뚜렷한 나빠짐과 뚜렷한 좋아짐은 한쪽 유의수준 {ALPHA}/{len(checks)}에서 신뢰구간 전체가 0의 한쪽에 있는 것이다.")
    print("\n| 검사 | 이름 | 대조군 | 처치군 | 차이(좋은 쪽 +) | 90% 신뢰구간 | 표준편차 단위 | 참는 나빠짐 δ | 판정 |\n|---|---|---|---|---|---|---|---|---|")
    for k, (name, way) in checks.items():
        mc, mx = _mean(u[k] for u in C), _mean(u[k] for u in X)
        if marks[k] == "셀 수 없음":
            print(f"| {k} | {name} | {f(k, mc)} | {f(k, mx)} | 없음 | 없음 | 없음 | {fd(k, -delta[k])} | 셀 수 없음 |")
            continue
        sd = _sd(u[k] for u in B)
        z = f"{est[k] / sd:+.2f}" if sd > 0 else "없음"
        print(f"| {k} | {name} | {f(k, mc)} | {f(k, mx)} | {fd(k, est[k])} | {fd(k, lo90[k])} ~ {fd(k, hi90[k])} | {z} | {fd(k, -delta[k])} | {marks[k]} |")
    print(f"\n앱이 사용자 대신 고른 카드: 대조군 {sum(u['_auto'] for u in C)}번, 처치군 {sum(u['_auto'] for u in X)}번(P에서 뺐다)")
    names = sorted({n for u in X for n in u["_exp"]})
    if names:
        print("처치가 닿았나(처치군 7일 안 실험 이벤트): " + ", ".join(
            f"{n} {sum(u['_exp'][n] for u in X)}번(사용자 {sum(1 for u in X if u['_exp'][n])}명)" for n in names))
    return marks


if __name__ == "__main__":
    if len(sys.argv) >= 3 and sys.argv[1] == "rank":
        rank(sys.argv[2])
    elif len(sys.argv) >= 4 and sys.argv[1] == "judge":
        judge(sys.argv[2], sys.argv[3], sys.argv[4] if len(sys.argv) >= 5 else None)
    else:
        print(__doc__)
