"""Draw the launcher icon in Claude's palette: terracotta tile, cream chat bubble."""
import os
from PIL import Image, ImageDraw

OUT = os.path.join(os.path.dirname(__file__), "res", "mipmap-xxhdpi")
os.makedirs(OUT, exist_ok=True)
SIZE = 144
S = SIZE * 4

BG = (217, 119, 87, 255)      # claude_accent
INK = (250, 249, 245, 255)    # claude_bg
DEEP = (36, 28, 24, 255)      # bubble dots

img = Image.new("RGBA", (S, S), (0, 0, 0, 0))
draw = ImageDraw.Draw(img)

draw.rounded_rectangle([0, 0, S - 1, S - 1], radius=int(S * 0.24), fill=BG)

bubble = [int(S * 0.19), int(S * 0.25), int(S * 0.81), int(S * 0.66)]
draw.rounded_rectangle(bubble, radius=int(S * 0.12), fill=INK)
draw.polygon(
    [
        (int(S * 0.33), int(S * 0.63)),
        (int(S * 0.33), int(S * 0.80)),
        (int(S * 0.51), int(S * 0.63)),
    ],
    fill=INK,
)

for cx in (0.36, 0.50, 0.64):
    r = int(S * 0.037)
    draw.ellipse(
        [int(S * cx) - r, int(S * 0.455) - r, int(S * cx) + r, int(S * 0.455) + r],
        fill=DEEP,
    )

img.resize((SIZE, SIZE), Image.LANCZOS).save(os.path.join(OUT, "ic_launcher.png"), "PNG")
print("wrote", os.path.join(OUT, "ic_launcher.png"))
