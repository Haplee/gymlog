import cv2
import os

video = r"C:\Users\franc\proyectos\apps\gymlog\artifacts\e2e-android\2026-12-11\F3_animations.mp4"
outdir = r"C:\Users\franc\proyectos\apps\gymlog\artifacts\e2e-android\2026-12-11"
cap = cv2.VideoCapture(video)
fps = cap.get(cv2.CAP_PROP_FPS)
n = int(cap.get(cv2.CAP_PROP_FRAME_COUNT))
w = int(cap.get(cv2.CAP_PROP_FRAME_WIDTH))
h = int(cap.get(cv2.CAP_PROP_FRAME_HEIGHT))
print(f"fps={fps} frames={n} dur={n/fps if fps else 0:.2f}s size={w}x{h}")

times = [1.5 + 0.3 * i for i in range(24)]
thumbs = []
for t in times:
    cap.set(cv2.CAP_PROP_POS_MSEC, t * 1000)
    ok, frame = cap.read()
    if not ok:
        continue
    tw = 270
    th = int(frame.shape[0] * tw / frame.shape[1])
    thumb = cv2.resize(frame, (tw, th))
    cv2.putText(thumb, f"{t:.1f}s", (8, 24), cv2.FONT_HERSHEY_SIMPLEX, 0.7, (0, 255, 0), 2)
    thumbs.append(thumb)

cols = 4
rows = (len(thumbs) + cols - 1) // cols
cell = thumbs[0].shape
import numpy as np
sheet = np.zeros((rows * cell[0], cols * cell[1], 3), dtype=np.uint8)
for idx, th in enumerate(thumbs):
    r, c = divmod(idx, cols)
    sheet[r * cell[0]:(r + 1) * cell[0], c * cell[1]:(c + 1) * cell[1]] = th
path = os.path.join(outdir, "F3_contact_sheet.png")
cv2.imwrite(path, sheet)
print("wrote", path, sheet.shape)
cap.release()
