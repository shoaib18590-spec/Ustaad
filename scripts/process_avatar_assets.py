from collections import deque
from pathlib import Path
from PIL import Image, ImageChops, ImageDraw, ImageFilter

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
    'screen_all_matches.jpg',
    'screen_frame_details.jpg',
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
    # Only key neutral black/charcoal. Dark green artwork must never be mistaken
    # for a black backdrop, even when it touches the image edge.
    if not all(
        max(pixel[:3]) <= 120 and max(pixel[:3]) - min(pixel[:3]) <= 48
        for pixel in corners
    ):
        return image

    # Build a neutral-dark mask in Pillow's native code, then use a scanline
    # flood fill from the outside edge. This keeps the operation efficient for
    # large artwork and protects dark green, gold and other coloured details.
    red, green, blue = image.convert('RGB').split()
    brightest = ImageChops.lighter(ImageChops.lighter(red, green), blue)
    darkest = ImageChops.darker(ImageChops.darker(red, green), blue)
    spread = ImageChops.subtract(brightest, darkest)
    dark_brightness = brightest.point(lambda value: 255 if value <= 120 else 0)
    neutral = spread.point(lambda value: 255 if value <= 48 else 0)
    dark = ImageChops.multiply(dark_brightness, neutral).tobytes()
    visited = bytearray(width * height)
    stack = []

    def is_background(x: int, y: int) -> bool:
        index = y * width + x
        return bool(dark[index]) and not visited[index]

    def fill_span(x: int, y: int):
        if not is_background(x, y):
            return None
        left = x
        while left > 0 and is_background(left - 1, y):
            left -= 1
        right = x
        while right + 1 < width and is_background(right + 1, y):
            right += 1
        row_start = y * width
        for current_x in range(left, right + 1):
            visited[row_start + current_x] = 1
        return left, right

    for x in range(width):
        if dark[x]:
            stack.append((x, 0))
        bottom = (height - 1) * width + x
        if dark[bottom]:
            stack.append((x, height - 1))
    for y in range(1, height - 1):
        if dark[y * width]:
            stack.append((0, y))
        right_edge = y * width + width - 1
        if dark[right_edge]:
            stack.append((width - 1, y))

    while stack:
        x, y = stack.pop()
        span = fill_span(x, y)
        if span is None:
            continue
        left, right = span
        for adjacent_y in (y - 1, y + 1):
            if adjacent_y < 0 or adjacent_y >= height:
                continue
            scan_x = max(0, left - 1)
            scan_end = min(width - 1, right + 1)
            while scan_x <= scan_end:
                if is_background(scan_x, adjacent_y):
                    stack.append((scan_x, adjacent_y))
                    while scan_x <= scan_end and is_background(scan_x, adjacent_y):
                        scan_x += 1
                scan_x += 1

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