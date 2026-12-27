from hashlib import sha256
from pathlib import Path
import shutil
from PIL import Image, ImageChops, ImageDraw, ImageFilter

ROOT = Path(__file__).resolve().parents[1]
RES = ROOT / "app" / "src" / "main" / "res"
GENERATED_ROOT = ROOT / "app" / "build" / "generated" / "ustaadOptimizedRes"
GENERATED_NODPI = GENERATED_ROOT / "drawable-nodpi"
if GENERATED_ROOT.exists():
    shutil.rmtree(GENERATED_ROOT)
GENERATED_ROOT.mkdir(parents=True, exist_ok=True)

seen = {}
image_extensions = {".png", ".jpg", ".jpeg", ".webp"}

def max_edge_for(path):
    name = path.stem.lower()
    if "avatar" in name or "portrait" in name:
        return 900
    if name.startswith("ball_") or name.endswith("_ball"):
        return 512
    if "background" in name or "splash" in name or "club" in name:
        return 1920
    return 1440

def save_optimized(source, destination, max_edge=None):
    try:
        with Image.open(source) as original:
            image = original.copy()
    except Exception as error:
        # Retain unusual legacy texture resources byte-for-byte. They were
        # accepted by Android's resource compiler in the previous build.
        shutil.copy2(source, destination.with_suffix(source.suffix.lower()))
        print(f"Kept original resource {source.name}: {error}")
        return
    if max_edge:
        image.thumbnail((max_edge, max_edge), Image.Resampling.LANCZOS)
    if "A" in image.getbands() or "transparency" in image.info:
        image = image.convert("RGBA")
        image.save(destination, "WEBP", lossless=True, method=6)
    else:
        image = image.convert("RGB")
        image.save(destination, "WEBP", quality=88, method=6)

# Preserve all Android resource names/IDs, but compile only this optimized tree.
# Identical source artwork becomes a tiny XML alias instead of another image blob.
for source in sorted(RES.rglob("*")):
    if not source.is_file() or source.name == ".gitkeep":
        continue
    relative = source.relative_to(RES)
    target_dir = GENERATED_ROOT / relative.parent
    target_dir.mkdir(parents=True, exist_ok=True)
    if source.suffix.lower() not in image_extensions:
        # The optimized launcher foreground is generated below as WebP.
        # Do not also copy its XML drawable alias with the same resource name.
        if relative.as_posix() == "drawable/ustaad_launcher_foreground.xml":
            continue
        shutil.copy2(source, target_dir / source.name)
        continue
    resource_type = relative.parts[0]
    digest = sha256(source.read_bytes()).hexdigest()
    key = (resource_type, digest)
    if key in seen:
        canonical = seen[key]
        (target_dir / f"{source.stem}.xml").write_text(
            '<?xml version="1.0" encoding="utf-8"?>\n'
            '<bitmap xmlns:android="http://schemas.android.com/apk/res/android" '
            f'android:src="@drawable/{canonical}" />\n', encoding="utf-8")
        print(f"Deduplicated {relative} -> {canonical}")
        continue
    seen[key] = source.stem
    destination = target_dir / f"{source.stem}.webp"
    limit = max_edge_for(source) if resource_type == "drawable-nodpi" else 1200
    save_optimized(source, destination, limit)
    print(f"Optimized {relative} -> {destination.relative_to(GENERATED_ROOT)}")

DRAWABLE = RES / "drawable"
for player in ("shoaib", "naeem"):
    for mood in ("active", "seated", "crying", "grinning"):
        with Image.open(DRAWABLE / f"{player}_{mood}.jpg") as opened:
            image = opened.convert("RGBA")
        width, height = image.size
        side = min(width, height)
        diameter = int(side * 0.78)
        left = (width - diameter) // 2
        top = max(0, min(height - diameter, int((height - diameter) * 0.43)))
        image = image.crop((left, top, left + diameter, top + diameter))
        image.thumbnail((512, 512), Image.Resampling.LANCZOS)
        diameter = image.width
        mask = Image.new("L", (diameter, diameter), 0)
        draw = ImageDraw.Draw(mask)
        inset = int(diameter * 0.025)
        draw.ellipse((inset, inset, diameter - inset, diameter - inset), fill=255)
        mask = mask.filter(ImageFilter.GaussianBlur(max(1, int(diameter * 0.025))))
        image.putalpha(mask)
        image.save(GENERATED_NODPI / f"{player}_{mood}_blend.webp",
                   "WEBP", lossless=True, method=6)

BUTTON_ARTWORK = (
    "live_button.jpg", "action_foul.png", "action_undo.png",
    "action_end_match.png", "end_frame_button.png", "next_frame_button.jpg",
    "career_button.png", "current_match_button.png", "shoaib_breaks_button.png",
    "naeem_breaks_button.png", "screen_all_matches.jpg", "screen_frame_details.jpg",
)

def clean_external_dark_background(source):
    image = Image.open(source).convert("RGBA")
    width, height = image.size
    pixels = image.load()
    if image.getchannel("A").getextrema() != (255, 255):
        return image
    corners = (pixels[0, 0], pixels[width - 1, 0],
               pixels[0, height - 1], pixels[width - 1, height - 1])
    if not all(max(pixel[:3]) <= 120 and
               max(pixel[:3]) - min(pixel[:3]) <= 48 for pixel in corners):
        return image
    red, green, blue = image.convert("RGB").split()
    brightest = ImageChops.lighter(ImageChops.lighter(red, green), blue)
    darkest = ImageChops.darker(ImageChops.darker(red, green), blue)
    spread = ImageChops.subtract(brightest, darkest)
    dark_brightness = brightest.point(lambda v: 255 if v <= 120 else 0)
    neutral = spread.point(lambda v: 255 if v <= 48 else 0)
    dark = ImageChops.multiply(dark_brightness, neutral).tobytes()
    visited = bytearray(width * height)
    stack = []
    def is_background(x, y):
        index = y * width + x
        return bool(dark[index]) and not visited[index]
    def fill_span(x, y):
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
        edge = y * width + width - 1
        if dark[edge]:
            stack.append((width - 1, y))
    while stack:
        x, y = stack.pop()
        span = fill_span(x, y)
        if span is None:
            continue
        left, right = span
        for adjacent_y in (y - 1, y + 1):
            if not 0 <= adjacent_y < height:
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
    alpha = Image.new("L", (width, height), 255)
    alpha_pixels = alpha.load()
    for index, is_background in enumerate(visited):
        if is_background:
            alpha_pixels[index % width, index // width] = 0
    image.putalpha(alpha.filter(ImageFilter.GaussianBlur(radius=0.7)))
    return image

for filename in BUTTON_ARTWORK:
    source = RES / "drawable-nodpi" / filename
    if not source.exists():
        raise FileNotFoundError(f"Required button artwork missing: {source}")
    cleaned = clean_external_dark_background(source)
    cleaned.thumbnail((1440, 1440), Image.Resampling.LANCZOS)
    cleaned.save(GENERATED_NODPI / f"{source.stem}_clean.webp",
                 "WEBP", lossless=True, method=6)

with Image.open(RES / "drawable-nodpi" / "ustaad_app_icon.png") as opened:
    logo = opened.convert("RGBA")
canvas_size = max(logo.size)
logo.thumbnail((int(canvas_size * 0.60), int(canvas_size * 0.60)),
               Image.Resampling.LANCZOS)
foreground = Image.new("RGBA", (canvas_size, canvas_size), (0, 0, 0, 0))
foreground.alpha_composite(logo, ((canvas_size - logo.width) // 2,
                                  (canvas_size - logo.height) // 2))
foreground.thumbnail((768, 768), Image.Resampling.LANCZOS)
foreground.save(GENERATED_ROOT / "drawable" / "ustaad_launcher_foreground.webp",
                "WEBP", lossless=True, method=6)
print(f"Optimized Android resources ready: {GENERATED_ROOT}")
