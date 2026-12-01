"""설치 아이콘(D-126, #755): 원본 1024 PNG를 Lanczos로 줄여 PlanningPet.iconset/, PNG를 담은 PlanningPet.ico,
앱이 실행 중에 읽는 app-icon-{32,48,64,512}.png를 쓴다.

쓰는 법은 app-icon.sh. 인자는 원본 PNG와 출력 폴더다. Pillow가 필요하다.
"""
import os
import sys

from PIL import Image

src, out = sys.argv[1], sys.argv[2]
master = Image.open(src).convert("RGBA")
iconset = os.path.join(out, "PlanningPet.iconset")
os.makedirs(iconset, exist_ok=True)
for s in (16, 32, 128, 256, 512):
    master.resize((s, s), Image.LANCZOS).save(os.path.join(iconset, f"icon_{s}x{s}.png"))
    master.resize((2 * s, 2 * s), Image.LANCZOS).save(os.path.join(iconset, f"icon_{s}x{s}@2x.png"))
master.save(os.path.join(out, "PlanningPet.ico"), sizes=[(s, s) for s in (16, 24, 32, 48, 64, 256)])
for s in (32, 48, 64, 512):
    master.resize((s, s), Image.LANCZOS).save(os.path.join(out, f"app-icon-{s}.png"))
