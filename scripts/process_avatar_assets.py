from pathlib import Path
from PIL import Image, ImageDraw, ImageFilter

ROOT = Path(__file__).resolve().parents[1]
RES = ROOT / 'app' / 'src' / 'main' / 'res'
DRAWABLE = RES / 'drawable'
OUT = RES / 'drawable-nodpi'
OUT.mkdir(parents=True, exist_ok=True)

# Feathered circular cut-outs remove the baked-in square panels and gold avatar rims.
for player in ('shoaib', 'naeem'):
    for mood in ('active', 'seated', 'crying', 'grinning'):
        source = DRAWABLE / f'{player}_{mood}.jpg'
        image = Image.open(source).convert('RGBA')
        width, height = image.size
        side = min(width, height)
        diameter = int(side * 0.78)
        left = (width - diameter) // 2
        top = int((height - diameter) * 0.43)
        top = max(0, min(height - diameter, top))
        image = image.crop((left, top, left + diameter, top + diameter))
        mask = Image.new('L', (diameter, diameter), 0)
        draw = ImageDraw.Draw(mask)
        inset = int(diameter * 0.025)
        draw.ellipse((inset, inset, diameter - inset, diameter - inset), fill=255)
        mask = mask.filter(ImageFilter.GaussianBlur(max(2, int(diameter * 0.025))))
        image.putalpha(mask)
        image.save(OUT / f'{player}_{mood}_blend.png', optimize=True)

# Use the current, explicitly supplied app icon artwork. Do not regenerate the launcher
# from the older ustaad_logo_original.jpg crest. Android applies the adaptive mask,
# so keep the supplied artwork centred within the safe foreground area.
logo = Image.open(OUT / 'ustaad_app_icon.png').convert('RGBA')
canvas_size = max(logo.size)
logo.thumbnail((int(canvas_size * 0.60), int(canvas_size * 0.60)), Image.Resampling.LANCZOS)
foreground = Image.new('RGBA', (canvas_size, canvas_size), (0, 0, 0, 0))
foreground.alpha_composite(logo, ((canvas_size - logo.width) // 2, (canvas_size - logo.height) // 2))
foreground.save(OUT / 'ustaad_launcher_foreground.png', optimize=True)
print('Prepared 8 feathered avatars and the supplied adaptive launcher icon.')