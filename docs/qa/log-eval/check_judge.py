#!/usr/bin/env python3
"""judge가 답을 아는 가짜 실험에서 값마다 정해진 판정을 내는지 확인한다(usage-log-experiment.md 10절).

기준선 로그를 대조군으로 두고, 같은 사람의 로그를 복사해 효과를 심은 것을 처치군으로 둔다.
심은 효과마다 값별로 나와야 할 판정이 정해져 있다(2026-12-20부터 넷을 묶지 않고 따로 본다). 하나라도 다르면 실패를 출력하고 1로 끝난다.

  python3 check_judge.py [기준선 폴더]
"""
import contextlib, copy, io, json, os, shutil, sys, tempfile
from datetime import timedelta

sys.path.insert(0, os.path.dirname(os.path.abspath(__file__)))
import eval as ev  # noqa: E402

HERE = os.path.dirname(os.path.abspath(__file__))


def stamp(base, minutes):
    return (ev.t(base) + timedelta(minutes=minutes)).strftime("%Y-%m-%d %H:%M:%S.000+09:00")


def start_of(es):
    """첫 포인트 체크 시각. judge의 시작점과 같다."""
    return next(e["시각"] for e in es if ev.gained_check(e))


def plant(es, case):
    t0 = start_of(es)
    tpl = es[0]
    out = [copy.deepcopy(e) for e in es]

    def add(minutes, kind, name, target, points=None, saved=None):
        e = copy.deepcopy(tpl)
        e.update({"시각": stamp(t0, minutes), "종류": kind, "이름": name, "대상": target, "포인트": points, "저장": saved})
        out.append(e)

    if case in ("넷이 모두 오름",):
        for d in range(2):   # 이틀 더 나의 방을 보고, 아이템 셋을 스스로 고르고, 하나를 더 산다
            add(60 * 24 * (d + 1) + 30, "화면 이동", "화면 이동", {"전": "홈", "후": "나의 방", "방법": "사이드바"})
        for i, item in enumerate((7, 8, 9)):
            add(60 * 24 + 40 + i, "상점 조작", "카드 고름과 고르기 풂", {"아이템": item, "가격": 150, "동작": "고름", "살 수 있는지": True, "보유": False})
        add(60 * 24 + 50, "저장된 행동", "아이템 사기", {"전 포인트": 500}, 380, True)
        add(60 * 24 + 50, "상점 조작", "구매 확인 창의 답과 결과", {"아이템": 7, "답": "구매하기", "결과": "샀음"})
    if case == "하나는 크게 오르고 P는 무너짐":
        for d in range(4):
            add(60 * 24 * (d + 1) + 30, "화면 이동", "화면 이동", {"전": "홈", "후": "나의 방", "방법": "사이드바"})
        out = [e for e in out if not (e["이름"] == "카드 고름과 고르기 풂" and e["대상"].get("동작") == "고름")]
    if case == "가드레일(체크 취소)이 크게 나빠짐":
        for i in range(6):
            add(120 + i, "저장된 행동", "할 일 완료 취소", {"전 포인트": 100}, 90, True)
    if case == "넷이 모두 떨어짐":
        cut = ev.t(t0)
        out = [e for e in out if not (ev.t(e["시각"]) > cut and (
            (e["종류"] == "화면 이동" and e["대상"].get("후") == "나의 방")
            or (e["이름"] == "앱 창 보임" and e["대상"].get("화면") == "나의 방")
            or e["이름"] in ("카드 고름과 고르기 풂", "아이템 사기", "되팔기", "구매 확인 창의 답과 결과")))]
    out.sort(key=lambda e: e["시각"])
    return out


FOUR = ("V", "P", "K", "D")
UP, DOWN, HOLD = "뚜렷한 좋아짐", "뚜렷한 나빠짐", "여유 안"
CASES = {
    "아무것도 바꾸지 않음": {k: HOLD for k in FOUR},
    "넷이 모두 오름": {k: UP for k in FOUR},
    "하나는 크게 오르고 P는 무너짐": {"V": UP, "P": DOWN},
    "가드레일(체크 취소)이 크게 나빠짐": {"G2": DOWN},
    "넷이 모두 떨어짐": {k: DOWN for k in FOUR},
}


def main(base):
    data = ev.load(base)
    fails = 0
    for case, want in CASES.items():
        tmp = tempfile.mkdtemp(prefix="judge-check-")
        try:
            for inst, es in data.items():
                n = int(es[0]["_dir"][1:]) % 100
                d = os.path.join(tmp, f"p{300 + n}")
                os.makedirs(d)
                with open(os.path.join(d, "events.jsonl"), "w", encoding="utf-8") as f:
                    for e in plant(es, case):
                        f.write(json.dumps({k: v for k, v in e.items() if not k.startswith("_")}, ensure_ascii=False) + "\n")
            with contextlib.redirect_stdout(io.StringIO()):
                got = ev.judge(base, tmp, base)
            bad = {k: got[k] for k, w in want.items() if got[k] != w}
            fails += bool(bad)
            print(f"{'통과' if not bad else '실패'} | {case} | 나와야 할 판정 "
                  + ", ".join(f"{k} {w}" for k, w in want.items())
                  + ("" if not bad else " | 다르게 나온 것 " + ", ".join(f"{k} {v}" for k, v in bad.items())))
        finally:
            shutil.rmtree(tmp)
    print(f"\n{len(CASES) - fails}/{len(CASES)} 통과")
    return 1 if fails else 0


if __name__ == "__main__":
    sys.exit(main(sys.argv[1] if len(sys.argv) > 1 else os.path.join(HERE, "baseline")))
