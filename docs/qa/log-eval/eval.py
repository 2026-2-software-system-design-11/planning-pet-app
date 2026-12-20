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


