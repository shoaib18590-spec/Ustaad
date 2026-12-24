from collections import deque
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


# Prepare clean transparent copies of the supplied button artwork. Only images with
# an opaque, dark background at all four corners are keyed. Flood fill is constrained
# to dark pixels connected to the outside edge, so dark green/gold details enclosed
# by the artwork are retained. Original supplied assets are never overwritten.
GENERATED = ROOT / 'app' / 'build' / 'generated' / 'ustaadArtworkRes' / 'drawable-nodpi'
GENERATED.mkdir(parents=True, exist_ok=True)

BUTTON_ARTWORK = (
    'live_button.jpg',
    'action_foul.png',
    'action_undo.png',
    'action_end_match.png',
    'end_frame_button.png',
    'next_frame_button.jpg',
    'career_button.png',
    'current_match_button.png',
    'shoaib_breaks_button.png',
    'naeem_breaks_button.png',
)

def clean_external_dark_background(source: Path) -> Image.Image:
    image = Image.open(source).convert('RGBA')
    width, height = image.size
    pixels = image.load()

    # Keep existing transparency untouched.
    if image.getchannel('A').getextrema() != (255, 255):
        return image

    corners = (
        pixels[0, 0], pixels[width - 1, 0],
        pixels[0, height - 1], pixels[width - 1, height - 1],
    )
    if not all(max(pixel[:3]) <= 120 for pixel in corners):
        return image

    threshold = 112
    visited = bytearray(width * height)
    queue = deque()

    def add_if_background(x: int, y: int) -> None:
        index = y * width + x
        if visited[index]:
            return
        red, green, blue, alpha = pixels[x, y]
        if alpha > 0 and max(red, green, blue) <= threshold:
            visited[index] = 1
            queue.append((x, y))

    for x in range(width):
        add_if_background(x, 0)
        add_if_background(x, height - 1)
    for y in range(height):
        add_if_background(0, y)
        add_if_background(width - 1, y)

    while queue:
        x, y = queue.popleft()
        for ny in range(max(0, y - 1), min(height, y + 2)):
            for nx in range(max(0, x - 1), min(width, x + 2)):
                add_if_background(nx, ny)

    removed = sum(visited)
    if removed == 0 or removed > width * height * 0.95:
        return image

    alpha = Image.new('L', (width, height), 255)
    alpha_pixels = alpha.load()
    for index, is_background in enumerate(visited):
        if is_background:
            alpha_pixels[index % width, index // width] = 0

    # A sub-pixel feather smooths the cut edge without applying a colour filter
    # to the supplied gold, green, white or lettering artwork.
    alpha = alpha.filter(ImageFilter.GaussianBlur(radius=0.7))
    image.putalpha(alpha)
    return image

for filename in BUTTON_ARTWORK:
    source = OUT / filename
    if not source.exists():
        raise FileNotFoundError(f'Required supplied button artwork is missing: {source}')
    cleaned = clean_external_dark_background(source)
    output = GENERATED / f'{source.stem}_clean.png'
    cleaned.save(output, optimize=True)
    print(f'Prepared {output.name} from {filename}')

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