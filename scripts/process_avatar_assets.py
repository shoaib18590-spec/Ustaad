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

# Keep the original crest artwork, but replace the white outside-corners with transparency.
logo = Image.open(DRAWABLE / 'ustaad_logo_original.jpg').convert('RGBA')
pixels = logo.load()
for y in range(logo.height):
    for x in range(logo.width):
        red, green, blue, alpha = pixels[x, y]
        if red > 242 and green > 242 and blue > 242:
            pixels[x, y] = (red, green, blue, 0)
# Adaptive icons are masked by Android. Scale the complete crest well inside the safe zone.
canvas_size = max(logo.size)
logo.thumbnail((int(canvas_size * 0.60), int(canvas_size * 0.60)), Image.Resampling.LANCZOS)
foreground = Image.new('RGBA', (canvas_size, canvas_size), (0, 0, 0, 0))
foreground.alpha_composite(logo, ((canvas_size - logo.width) // 2, (canvas_size - logo.height) // 2))
foreground.save(OUT / 'ustaad_launcher_foreground.png', optimize=True)
print('Prepared 8 feathered avatars and the adaptive launcher foreground.')