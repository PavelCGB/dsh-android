"""Compose the app's look: real launcher icon plus a labelled mock of its chrome."""
import os
from PIL import Image, ImageDraw, ImageFont

HERE = os.path.dirname(os.path.abspath(__file__))
ICON = os.path.join(HERE, "res", "mipmap-xxhdpi", "ic_launcher.png")
OUT = os.path.join(HERE, "dsh-android-look.png")
FONT = "C:/Windows/Fonts/segoeui.ttf"
FONT_BOLD = "C:/Windows/Fonts/segoeuib.ttf"

BG = (250, 249, 245, 255)
PANEL = (255, 255, 255, 255)
TEXT = (31, 30, 29, 255)
MUTED = (107, 104, 98, 255)
ACCENT = (217, 119, 87, 255)
LINE = (228, 225, 216, 255)
PAGE = (15, 14, 13, 255)

W, H = 1180, 1420
img = Image.new("RGBA", (W, H), PAGE)
draw = ImageDraw.Draw(img)

title_font = ImageFont.truetype(FONT_BOLD, 34)
label_font = ImageFont.truetype(FONT, 24)
small_font = ImageFont.truetype(FONT, 21)
bar_font = ImageFont.truetype(FONT_BOLD, 31)
body_font = ImageFont.truetype(FONT, 26)

draw.text((60, 46), "DSH для Android", font=title_font, fill=BG)
draw.text((60, 92), "оболочка в палитре Claude, открывается сразу в чат", font=small_font, fill=MUTED)

icon = Image.open(ICON).convert("RGBA").resize((240, 240), Image.LANCZOS)
img.alpha_composite(icon, (64, 160))
draw.text((64, 424), "Иконка (ic_launcher.png)", font=label_font, fill=BG)
draw.text((64, 462), "терракота #D97757", font=small_font, fill=MUTED)
draw.text((64, 494), "ночью — #262624", font=small_font, fill=MUTED)

PX, PY, PW, PH = 480, 150, 600, 1080
draw.rounded_rectangle([PX, PY, PX + PW, PY + PH], radius=42, fill=(9, 10, 13, 255), outline=LINE, width=3)
s0, s1, s2, s3 = PX + 14, PY + 14, PX + PW - 14, PY + PH - 14
draw.rounded_rectangle([s0, s1, s2, s3], radius=32, fill=BG)

draw.text((s0 + 28, s1 + 16), "12:50", font=small_font, fill=MUTED)
draw.text((s2 - 118, s1 + 16), "Wi-Fi  84%", font=small_font, fill=MUTED)

bar_top = s1 + 56
draw.line([s0, bar_top, s2, bar_top], fill=LINE, width=1)
draw.text((s0 + 28, bar_top + 16), "DSH", font=bar_font, fill=TEXT)
for offset in (0, 9, 18):
    draw.ellipse([s2 - 54, bar_top + 24 + offset, s2 - 48, bar_top + 30 + offset], fill=TEXT)
draw.line([s0, bar_top + 78, s2, bar_top + 78], fill=LINE, width=1)

draw.text((s0 + 24, bar_top + 118), "веб-интерфейс DSH", font=small_font, fill=(214, 210, 201, 255))
draw.text((s0 + 24, bar_top + 148), "с компьютера", font=small_font, fill=(214, 210, 201, 255))
draw.text((s0 + 24, bar_top + 178), "не перекрашивается", font=small_font, fill=(214, 210, 201, 255))

MX1 = s2 - 16
MX0 = MX1 - 358
MY0, MY1 = bar_top + 92, bar_top + 310
draw.rounded_rectangle([MX0, MY0, MX1, MY1], radius=18, fill=PANEL, outline=LINE, width=2)
rows = [
    ("Обновить до v1.2", ACCENT),
    ("Адрес", TEXT),
    ("Перезагрузить", TEXT),
]
for index, (label, colour) in enumerate(rows):
    y = MY0 + 20 + index * 66
    if index:
        draw.line([MX0 + 24, y - 12, MX1 - 24, y - 12], fill=LINE, width=1)
    draw.text((MX0 + 26, y), label, font=body_font, fill=colour)

draw.text((MX0 - 4, MY1 + 18), "обновление — первый пункт меню", font=small_font, fill=MUTED)

nav_top = s3 - 54
draw.line([s0, nav_top, s2, nav_top], fill=LINE, width=1)
mid = PX + PW // 2
draw.polygon([(mid - 26, nav_top + 30), (mid - 8, nav_top + 18), (mid - 8, nav_top + 42)], outline=MUTED)
draw.ellipse([mid - 8, nav_top + 19, mid + 10, nav_top + 37], outline=MUTED, width=2)
draw.rounded_rectangle([mid + 26, nav_top + 20, mid + 44, nav_top + 38], radius=3, outline=MUTED, width=2)

draw.text((60, 1348), "Макет экрана, не скриншот: отрисован по коду MainActivity и styles.xml.", font=small_font, fill=MUTED)
draw.text((60, 1382), "Чат внутри — это веб-интерфейс DSH с ПК, у него своё оформление.", font=small_font, fill=MUTED)

img.convert("RGB").save(OUT, "PNG")
print("wrote", OUT)
