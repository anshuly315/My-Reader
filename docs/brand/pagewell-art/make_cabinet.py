"""Grows the wood of Pagewell's Cabinet, and the cloth of the books that stand in it on their side.

    python docs/brand/pagewell-art/make_cabinet.py android/core/designsystem/src/main/res/drawable-nodpi

It needs numpy and Pillow, and is run by hand when the art changes; the app and its build do not use it. Everything is
made from noise filtered on a torus, so each picture repeats without a seam. Nothing is traced or taken from another
app. The wood is pale on purpose: `ShelfLook` stains it.
"""

import sys
from pathlib import Path

import numpy as np
from PIL import Image

SIDE = 768
BOARD = 192
CLOTH = 128

# From the dark of a pore to the light between the rings.
PALE = ["#6d4420", "#94643a", "#b78853", "#cfa56e", "#e0bd8a", "#eed3a6", "#f8e6c4"]


def noise(rng: np.random.Generator, height: int, width: int, down: float, across: float) -> np.ndarray:
    """Soft noise, stretched [down] and [across] px, that wraps round at the picture's edges."""
    fy, fx = np.fft.fftfreq(height)[:, None], np.fft.fftfreq(width)[None, :]
    soft = np.exp(-2 * np.pi**2 * ((fy * down) ** 2 + (fx * across) ** 2))
    out = np.fft.ifft2(np.fft.fft2(rng.standard_normal((height, width))) * soft).real
    return (out - out.mean()) / out.std()


def smooth(low: float, high: float, x: np.ndarray) -> np.ndarray:
    t = np.clip((x - low) / (high - low), 0, 1)
    return t * t * (3 - 2 * t)


def plank(seed: int, height: int, width: int, rings: int, bow: float) -> np.ndarray:
    """A plank with its grain running down it: [rings] growth rings, bent by [bow], with fibres and pores along them."""
    rng = np.random.default_rng(seed)
    x = np.arange(width)[None, :] / width
    bend = bow * noise(rng, height, width, height * 0.22, width * 0.16)
    place = x * rings + bend + 0.16 * noise(rng, height, width, height * 0.09, width * 0.035)
    within = place - np.floor(place)
    # A ring darkens slowly as the summer ends, then starts pale again at once.
    ring = smooth(0, 0.78, within) * (1 - smooth(0.86, 1, within))
    fibre = noise(rng, height, width, 70, 0.55)
    hair = noise(rng, height, width, 26, 0.5)
    tone = noise(rng, height, width, height * 0.3, width * 0.12)
    pores = smooth(1.9, 2.7, noise(rng, height, width, 9, 0.62) + 0.55 * ring)
    return 0.70 - 0.33 * ring + 0.055 * fibre + 0.035 * hair + 0.06 * tone - 0.26 * pores


def painted(tone: np.ndarray) -> Image.Image:
    colors = np.array([[int(c[i : i + 2], 16) for i in (1, 3, 5)] for c in PALE], float)
    at = np.clip(tone, 0, 1) * (len(colors) - 1)
    low = np.minimum(at.astype(int), len(colors) - 2)
    part = (at - low)[..., None]
    return Image.fromarray((colors[low] * (1 - part) + colors[low + 1] * part).astype("uint8"))


def cloth() -> Image.Image:
    """The weave of a book's cloth, as black that is thicker between the threads."""
    rng = np.random.default_rng(4)
    weave = noise(rng, CLOTH, CLOTH, 0.6, 5) + noise(rng, CLOTH, CLOTH, 5, 0.6)
    alpha = np.clip(26 + 15 * weave, 0, 80).astype("uint8")
    black = np.zeros((CLOTH, CLOTH, 4), "uint8")
    black[..., 3] = alpha
    return Image.fromarray(black, "RGBA")


if __name__ == "__main__":
    folder = Path(sys.argv[1])
    # The back is quieter than the frame, so that the books stand out from it.
    painted(plank(5, SIDE, SIDE, 17, 0.75) * 0.66 + 0.27).save(folder / "cabinet_back.webp", quality=80, method=6)
    painted(plank(11, SIDE, BOARD, 5, 0.55).T).save(folder / "cabinet_board.webp", quality=84, method=6)
    cloth().save(folder / "cabinet_cloth.webp", quality=60, alpha_quality=70, method=6)
