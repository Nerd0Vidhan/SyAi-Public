"""Train a compact class-conditional sketch codebook from Quick, Draw! (CC BY 4.0).

Run with Python 3 and NumPy from the repository root. Each class is fitted to
five prototypes in a 16x16 ink-occupancy space. Store the closest real stroke
sequence to each cluster center to preserve pen lifts and corner detail.
"""
import concurrent.futures
import json
from pathlib import Path
import urllib.parse
import urllib.request

import numpy as np

SUBJECTS = ("airplane apple bicycle bird book butterfly cactus cake car cat chair cloud "
            "coffee_cup dog fish flower guitar house mountain rabbit sailboat star sun tree umbrella").split()
DEST = Path("app/src/main/assets/models/sketches.json")


def descriptor(drawing):
    ink = np.zeros((16, 16), dtype=np.float32)
    for xs, ys in drawing:
        for x, y, xx, yy in zip(xs, ys, xs[1:], ys[1:]):
            steps = 1 + max(abs(xx - x), abs(yy - y)) // 8
            dx = np.linspace(x, xx, steps + 1).astype(int) // 16
            dy = np.linspace(y, yy, steps + 1).astype(int) // 16
            ink[dy, dx] = 1
    return ink.ravel()


def fit(subject):
    name = subject.replace("_", " ")
    url = "https://storage.googleapis.com/quickdraw_dataset/full/simplified/" + urllib.parse.quote(name) + ".ndjson"
    request = urllib.request.Request(url, headers={"Range": "bytes=0-1048575"})
    examples = []
    with urllib.request.urlopen(request, timeout=60) as response:
        for line in response:
            row = json.loads(line)
            if row["recognized"] and row["drawing"]:
                examples.append(row["drawing"])
            if len(examples) == 256:
                break
    assert len(examples) == 256
    features = np.stack([descriptor(example) for example in examples])
    centers = features[::51][:5].copy()
    for _ in range(15):
        distances = ((features[:, None] - centers) ** 2).sum(axis=2)
        labels = distances.argmin(axis=1)
        for k in range(len(centers)):
            if np.any(labels == k):
                centers[k] = features[labels == k].mean(axis=0)
    prototypes = [examples[((features - c) ** 2).sum(axis=1).argmin()] for c in centers]
    return name, prototypes


if __name__ == "__main__":
    with concurrent.futures.ThreadPoolExecutor(4) as pool:
        catalogue = dict(pool.map(fit, SUBJECTS))
    DEST.write_text(json.dumps(catalogue, separators=(",", ":")), encoding="utf-8")
