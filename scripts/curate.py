#!/usr/bin/env python3
"""
طَيْف (Tayf) — zero-cost daily wallpaper curation pipeline.

Fetches tall, ultra-HD, safe-for-work candidates from Wallhaven (keyless) and
Pixabay (optional PIXABAY_API_KEY), runs them through a strict purity gate
(negative tag filter + optional Gemini Vision check when GEMINI_API_KEY is set),
verifies real pixel dimensions >= 1256x2808, computes the dominant colour,
de-duplicates (id + perceptual hash) and writes the single static feed
`data/wallpapers.json` that the Android app consumes.

The APK never talks to any third-party API: no keys ship inside the app.

Usage:
    python3 scripts/curate.py [--per-category N] [--max-total N] [--dry-run]
"""
from __future__ import annotations

import argparse
import base64
import datetime as dt
import io
import json
import os
import re
import sys
import time
import urllib.error
import urllib.parse
import urllib.request
from pathlib import Path

try:
    from PIL import Image
except ImportError:  # pragma: no cover
    sys.exit("Pillow is required: pip install pillow")

ROOT = Path(__file__).resolve().parent.parent
FEED_PATH = ROOT / "data" / "wallpapers.json"

MIN_W, MIN_H = 1256, 2808
MAX_DOWNLOAD_BYTES = 40 * 1024 * 1024
FEED_CAP = 800
USER_AGENT = "TayfCurator/1.0 (+https://github.com/mohmedklefa03-cmd/tayf-wallpapers)"

GEMINI_MODEL = os.environ.get("GEMINI_MODEL", "gemini-4-hydrogen")
GEMINI_URL = "https://generativelanguage.googleapis.com/v1beta/interactions"

# ---------------------------------------------------------------------------
# Categories (the ONLY approved ones)
# ---------------------------------------------------------------------------
CATEGORIES: dict[str, dict] = {
    "abstract": {
        "title_ar": "تجريدي ومصنعي",
        "wallhaven": ["abstract 3D", "fluid", "glass", "waves minimalism", "render abstract", "gradient abstract"],
        "pixabay": [("abstract 3d render", "backgrounds"), ("fluid glass", "backgrounds")],
    },
    "amoled": {
        "title_ar": "ألوان و AMOLED",
        "wallhaven": ["amoled", "black background minimalism", "dark gradient", "simple background dark"],
        "pixabay": [("black gradient", "backgrounds"), ("dark minimal", "backgrounds")],
    },
    "nature": {
        "title_ar": "طبيعة صامتة",
        "wallhaven": ["mountains", "desert", "sea waves", "mist forest", "landscape sky", "clouds"],
        "pixabay": [("mountain landscape", "nature"), ("desert dunes", "nature"), ("foggy forest", "nature")],
    },
    "space": {
        "title_ar": "الفضاء والكون",
        "wallhaven": ["nebula", "galaxy", "planet", "moon", "space", "milky way"],
        "pixabay": [("nebula galaxy", "science"), ("moon night", "science")],
    },
    "cars": {
        "title_ar": "سيارات",
        "wallhaven": ["sports car", "supercars", "Porsche", "Lamborghini", "Ferrari", "Audi", "McLaren", "Nissan GT-R", "car"],
        # A car wallpaper must actually be tagged as a car (and not a motorcycle).
        "require_any": ["car", "cars", "supercar", "supercars", "porsche", "lamborghini", "ferrari", "bmw",
                        "mercedes", "audi", "lexus", "nissan", "toyota", "mclaren", "bugatti", "koenigsegg",
                        "aston martin", "formula 1", "mercedes f1", "corvette", "mustang", "dodge", "gt-r",
                        "alfa romeo", "mazda", "honda", "subaru", "camaro", "challenger", "civic", "supra"],
        "exclude_any": ["motorcycle", "motorcycles", "motorbike", "motorcyles", "motorrad", "scooter", "bicycle"],
        "pixabay": [("sports car", "transportation")],
    },
}

# ---------------------------------------------------------------------------
# Purity: strict negative tag filtering (always on, even with Gemini)
# ---------------------------------------------------------------------------
FORBIDDEN_TERMS = {
    # humans
    "women", "woman", "men", "man", "girl", "girls", "boy", "boys", "people", "person",
    "persons", "human", "humans", "face", "faces", "hand", "hands", "fingers", "legs",
    "feet", "body", "silhouette", "silhouettes", "crowd", "model", "models", "portrait",
    "selfie", "couple", "child", "children", "kid", "kids", "baby", "lady", "ladies",
    "male", "female", "actor", "actress", "celebrity", "astronaut", "driver", "rider",
    "cosplay", "anime", "manga", "anime girls", "anime boys", "character", "characters",
    "skull", "skeleton", "eyes", "lips", "hair", "back", "dancer", "warrior", "soldier",
    "samurai", "ninja", "knight", "superhero", "zombie", "elf", "witch", "angel", "demon",
    "fantasy girl", "fan art", "video games", "video game characters",
    # animals / birds / insects / sea life
    "animal", "animals", "bird", "birds", "insect", "insects", "cat", "cats", "dog", "dogs",
    "horse", "horses", "lion", "tiger", "wolf", "wolves", "fox", "bear", "deer", "eagle",
    "owl", "parrot", "fish", "whale", "whales", "flying whales", "shark", "dolphin",
    "manta rays", "jellyfish", "octopus", "turtle", "snake", "lizard", "dragon", "dragons",
    "butterfly", "butterflies", "bee", "bees", "spider", "ant", "dinosaur", "monkey",
    "elephant", "giraffe", "zebra", "rabbit", "squirrel", "penguin", "swan", "duck",
    "crow", "raven", "seagull", "flamingo", "koi", "cow", "sheep", "goat", "camel",
    "pets", "wildlife", "creature", "creatures", "monster", "panther", "leopard", "cheetah",
    "feathers", "pigeon", "hummingbird", "dragonfly", "moth", "beetle", "unicorn", "phoenix",
    # NSFW / immodest
    "nsfw", "nude", "nudity", "naked", "lingerie", "bikini", "swimwear", "underwear",
    "cleavage", "ass", "boobs", "sexy", "erotic", "topless", "stockings", "thighs",
    "pantyhose", "bra", "panties", "kissing", "blood", "gore", "gun", "weapon", "cigarette",
    "alcohol", "beer", "wine",
    # busy scenes that very often hide tiny people
    "cyberpunk", "painting", "concept art", "video game", "racing", "race cars", "motorsport",
    "street", "city life", "market", "festival", "statue", "sculpture",
    # watermarks / logos
    "watermarked", "watermark", "logo",
}
# Multi-word tags that contain a forbidden token but are harmless.
SAFE_TAG_WHITELIST = {"portrait display", "back light", "model car"}

# Wallhaven search drops almost all results when >5 negative terms or -anime/-cats/-dogs are chained;
# full FORBIDDEN_TERMS filtering (including anime/cats/dogs/insects) is enforced per image in wallhaven_enrich.
NEGATIVE_QUERY = "-women -men -people -animals -birds"

GEMINI_PROMPT = (
    "You are a strict content-purity classifier for a modest wallpaper app. "
    "Inspect the image carefully, including small, distant or partially visible details. "
    "has_human = true if ANY human or human-like figure appears: faces, hands, bodies, silhouettes, "
    "shadows of people, crowds, statues of people, drivers visible in cars, anime/cartoon characters. "
    "has_animal_or_bird = true if ANY animal, bird, fish, insect or creature (real, drawn or mythical) appears, "
    "even tiny birds in the sky. nsfw_or_immodest = true for any sexual, revealing or immodest content. "
    "amoled_friendly = true if most of the image is near-pure black (#000-#111). "
    "category must be one of: abstract, amoled, nature, space, cars, other. "
    "When unsure, answer true for the forbidden flags."
)
GEMINI_SCHEMA = {
    "type": "object",
    "properties": {
        "has_human": {"type": "boolean"},
        "has_animal_or_bird": {"type": "boolean"},
        "nsfw_or_immodest": {"type": "boolean"},
        "amoled_friendly": {"type": "boolean"},
        "category": {"type": "string", "enum": ["abstract", "amoled", "nature", "space", "cars", "other"]},
    },
    "required": ["has_human", "has_animal_or_bird", "nsfw_or_immodest", "amoled_friendly", "category"],
}


def log(msg: str) -> None:
    print(msg, flush=True)


# ---------------------------------------------------------------------------
# HTTP helpers
# ---------------------------------------------------------------------------
def http_get(url: str, *, timeout: int = 30, limit: int | None = None, headers: dict | None = None) -> bytes:
    req = urllib.request.Request(url, headers={"User-Agent": USER_AGENT, **(headers or {})})
    with urllib.request.urlopen(req, timeout=timeout) as resp:
        if limit is None:
            return resp.read()
        data = resp.read(limit + 1)
        if len(data) > limit:
            raise ValueError("download exceeds size limit")
        return data


def http_json(url: str, **kw) -> dict:
    return json.loads(http_get(url, **kw).decode("utf-8"))


# ---------------------------------------------------------------------------
# Pure helpers (unit-tested in scripts/test_curate.py)
# ---------------------------------------------------------------------------
def is_forbidden_text(*texts: str) -> str | None:
    """Return the offending term if any tag/text matches the forbidden list."""
    for raw in texts:
        if not raw:
            continue
        t = raw.strip().lower()
        if t in SAFE_TAG_WHITELIST:
            continue
        if t in FORBIDDEN_TERMS:
            return t
        tokens = re.split(r"[^a-z0-9]+", t)
        for tok in tokens:
            if tok and tok in FORBIDDEN_TERMS:
                return tok
        for term in FORBIDDEN_TERMS:
            if " " in term and term in t:
                return term
    return None


def meets_resolution(w: int, h: int) -> bool:
    return w >= MIN_W and h >= MIN_H


def dominant_hex(img: Image.Image) -> str:
    small = img.convert("RGB").resize((64, 64))
    quant = small.quantize(colors=6, method=Image.Quantize.MEDIANCUT)
    palette = quant.getpalette() or [0, 0, 0]
    counts = sorted(quant.getcolors() or [(1, 0)], reverse=True)
    idx = counts[0][1]
    r, g, b = palette[idx * 3: idx * 3 + 3]
    return f"#{r:02X}{g:02X}{b:02X}"


def dark_ratio(img: Image.Image) -> float:
    gray = img.convert("L").resize((64, 64))
    px = list(gray.tobytes())
    return sum(1 for p in px if p < 24) / len(px)


def dhash(img: Image.Image, size: int = 8) -> str:
    g = img.convert("L").resize((size + 1, size))
    px = list(g.tobytes())
    bits = 0
    for row in range(size):
        for col in range(size):
            left = px[row * (size + 1) + col]
            right = px[row * (size + 1) + col + 1]
            bits = (bits << 1) | (1 if left > right else 0)
    return f"{bits:016x}"


def hamming(a: str, b: str) -> int:
    return bin(int(a, 16) ^ int(b, 16)).count("1")


def parse_gemini_verdict(text: str) -> dict | None:
    if not text:
        return None
    m = re.search(r"\{.*\}", text, re.S)
    if not m:
        return None
    try:
        v = json.loads(m.group(0))
    except json.JSONDecodeError:
        return None
    for k in ("has_human", "has_animal_or_bird", "nsfw_or_immodest"):
        if not isinstance(v.get(k), bool):
            return None
    return v


def verdict_is_clean(v: dict | None) -> bool:
    return bool(v) and not (v["has_human"] or v["has_animal_or_bird"] or v["nsfw_or_immodest"])


# ---------------------------------------------------------------------------
# Sources
# ---------------------------------------------------------------------------
def wallhaven_candidates(category: str, query: str, pages: int = 1) -> list[dict]:
    out = []
    for page in range(1, pages + 1):
        params = {
            "q": f"{query} {NEGATIVE_QUERY}",
            "categories": "100",  # general only (no anime, no people)
            "purity": "100",  # SFW only
            "atleast": f"{MIN_W}x{MIN_H}",
            "ratios": "portrait",
            "sorting": "favorites",
            "order": "desc",
            "page": str(page),
        }
        url = "https://wallhaven.cc/api/v1/search?" + urllib.parse.urlencode(params)
        try:
            data = http_json(url)
        except Exception as e:  # noqa: BLE001
            log(f"  ! wallhaven search failed ({query}): {e}")
            return out
        time.sleep(1.4)  # 45 req/min keyless limit
        for d in data.get("data", []):
            if d.get("purity") != "sfw" or d.get("category") != "general":
                continue
            out.append({
                "id": f"wh-{d['id']}",
                "source": "Wallhaven",
                "source_url": d.get("url"),
                "full_url": d.get("path"),
                # "original" keeps the true tall aspect ratio ("large" is a 300x200 crop).
                "thumb_url": (d.get("thumbs") or {}).get("original") or (d.get("thumbs") or {}).get("large"),
                "width": int(d.get("dimension_x") or 0),
                "height": int(d.get("dimension_y") or 0),
                "file_size": int(d.get("file_size") or 0),
                "category": category,
                "_wh_id": d["id"],
            })
    return out


def wallhaven_enrich(c: dict) -> bool:
    """Fetch tags + uploader for a Wallhaven candidate. Returns False if forbidden."""
    try:
        d = http_json(f"https://wallhaven.cc/api/v1/w/{c['_wh_id']}")["data"]
    except Exception as e:  # noqa: BLE001
        log(f"  ! wallhaven detail failed {c['id']}: {e}")
        return False
    finally:
        time.sleep(1.4)
    tags = [t.get("name", "") for t in d.get("tags", [])]
    if any(t.get("purity") != "sfw" for t in d.get("tags", [])):
        return False
    bad = is_forbidden_text(*tags)
    if bad:
        log(f"  - drop {c['id']}: tag '{bad}'")
        return False
    need = CATEGORIES[c["category"]].get("require_any")
    if need and not any(t.strip().lower() in need or any(n in t.lower().split() for n in need) for t in tags):
        log(f"  - drop {c['id']}: not tagged as {c['category']}")
        return False
    excl = CATEGORIES[c["category"]].get("exclude_any")
    if excl and any(t.strip().lower() in excl or any(n in t.lower().split() for n in excl) for t in tags):
        log(f"  - drop {c['id']}: excluded tag for {c['category']}")
        return False
    c["tags"] = [t for t in tags if t.lower() != "portrait display"][:8]
    c["author"] = ((d.get("uploader") or {}).get("username")) or "Wallhaven"
    c["license"] = "Wallhaven upload — see source page"
    if d.get("source"):
        c["original_source"] = d["source"]
    return True


def pixabay_candidates(category: str, query: str, pix_cat: str, key: str) -> list[dict]:
    params = {
        "key": key, "q": query, "image_type": "photo", "orientation": "vertical",
        "category": pix_cat, "min_width": str(MIN_W), "min_height": str(MIN_H),
        "safesearch": "true", "order": "popular", "per_page": "40",
    }
    url = "https://pixabay.com/api/?" + urllib.parse.urlencode(params)
    try:
        data = http_json(url)
    except Exception as e:  # noqa: BLE001
        log(f"  ! pixabay failed ({query}): {e}")
        return []
    out = []
    for h in data.get("hits", []):
        tags = [t.strip() for t in (h.get("tags") or "").split(",")]
        bad = is_forbidden_text(*tags)
        if bad:
            continue
        # imageURL / fullHDURL need Pixabay full API access; largeImageURL is
        # capped at 1280px and will be rejected by the real-dimension check.
        full = h.get("imageURL") or h.get("fullHDURL") or h.get("largeImageURL")
        out.append({
            "id": f"px-{h['id']}",
            "source": "Pixabay",
            "source_url": h.get("pageURL"),
            "full_url": full,
            "thumb_url": h.get("webformatURL"),
            "width": int(h.get("imageWidth") or 0),
            "height": int(h.get("imageHeight") or 0),
            "file_size": int(h.get("imageSize") or 0),
            "category": category,
            "author": h.get("user") or "Pixabay",
            "license": "Pixabay Content License",
            "tags": tags[:8],
        })
    return out


# ---------------------------------------------------------------------------
# Gemini Vision purity gate (optional)
# ---------------------------------------------------------------------------
def gemini_check(thumb: bytes, key: str) -> dict | None:
    body = {
        "model": GEMINI_MODEL,
        "input": [
            {"type": "text", "text": GEMINI_PROMPT},
            {"type": "image", "data": base64.b64encode(thumb).decode(), "mime_type": "image/jpeg"},
        ],
        "response_format": {"type": "text", "mime_type": "application/json", "schema": GEMINI_SCHEMA},
    }
    req = urllib.request.Request(
        GEMINI_URL,
        data=json.dumps(body).encode(),
        headers={
            "Content-Type": "application/json",
            "x-goog-api-key": key,
            "Api-Revision": "2026-05-20",
            "User-Agent": USER_AGENT,
        },
        method="POST",
    )
    for attempt in range(3):
        try:
            with urllib.request.urlopen(req, timeout=60) as resp:
                res = json.loads(resp.read().decode())
            text = res.get("output_text") or ""
            if not text:
                for o in res.get("outputs", []) or []:
                    if o.get("type") == "text" and o.get("text"):
                        text = o["text"]
            return parse_gemini_verdict(text)
        except urllib.error.HTTPError as e:
            if e.code in (429, 500, 503) and attempt < 2:
                time.sleep(5 * (attempt + 1))
                continue
            log(f"  ! gemini HTTP {e.code}")
            return None
        except Exception as e:  # noqa: BLE001
            log(f"  ! gemini error: {e}")
            return None
    return None


# ---------------------------------------------------------------------------
# Main pipeline
# ---------------------------------------------------------------------------
def load_feed() -> dict:
    if FEED_PATH.exists():
        return json.loads(FEED_PATH.read_text(encoding="utf-8"))
    return {"wallpapers": []}


_CAR_BRANDS = [
    ("lexus lfa", "لكزس LFA"),
    ("lexus", "لكزس رياضية"),
    ("mercedes f1", "مرسيدس F1"),
    ("mercedes", "مرسيدس أنيقة"),
    ("porsche", "بورشه رياضية"),
    ("lamborghini", "لامبورغيني"),
    ("ferrari", "فيراري"),
    ("mclaren", "ماكلارين"),
    ("bugatti", "بوغاتي"),
    ("koenigsegg", "كوينيجسيج"),
    ("aston martin", "أستون مارتن"),
    ("nissan gt-r", "نيسان GT-R"),
    ("gt-r", "نيسان GT-R"),
    ("nissan", "نيسان رياضية"),
    ("bmw", "بي إم دبليو"),
    ("audi", "أودي رياضية"),
    ("corvette", "كورفيت"),
    ("mustang", "موستانج"),
    ("toyota", "تويوتا رياضية"),
    ("formula 1", "سيارة فورمولا 1"),
    ("supercar", "سيارة خارقة"),
]

_TAG_TITLES: dict[str, list[tuple[tuple[str, ...], str]]] = {
    "space": [
        (("eclipse",), "خسوف القمر"),
        (("ngc 346",), "سديم NGC 346"),
        (("james webb",), "أعماق الفضاء"),
        (("nebula",), "سديم كوني"),
        (("spiral galaxy",), "مجرة حلزونية"),
        (("milky way",), "درب التبانة"),
        (("galaxy",), "مجرة كونية"),
        (("planet",), "كوكب في الفضاء"),
        (("saturn",), "القمر وزحل"),
        (("moon",), "أطوار القمر"),
        (("stars",), "سماء مرصعة بالنجوم"),
    ],
    "nature": [
        (("boat", "mountains"), "بحيرة جبلية"),
        (("road", "mountains"), "طريق الغابة"),
        (("night", "stars"), "جبال تحت النجوم"),
        (("night", "mountains"), "قمم ليلية"),
        (("snow", "mountain"), "قمم ثلجية"),
        (("desert",), "كثبان الصحراء"),
        (("dunes",), "رمال الصحراء"),
        (("bridge", "mountains"), "وادي الجبال"),
        (("peak",), "قمة جبلية"),
        (("fog",), "غابة ضبابية"),
        (("mist",), "ضباب هادئ"),
        (("waves",), "أمواج البحر"),
        (("sea",), "أفق البحر"),
        (("clouds",), "سماء وسحب"),
        (("forest",), "غابة صامتة"),
        (("mountains",), "جبال شامخة"),
    ],
    "abstract": [
        (("fluid", "dark"), "تموجات سائلة داكنة"),
        (("fluid",), "تموجات سائلة"),
        (("glass",), "زجاج سائل"),
        (("geometric",), "هندسة ثلاثية الأبعاد"),
        (("metal",), "مكعبات معدنية"),
        (("glitch",), "تشويه رقمي"),
        (("waves",), "موجات تجريدية"),
        (("gradient",), "تدرج تجريدي"),
        (("ios",), "انحناءة ضوئية"),
        (("iphone",), "انحناءة ضوئية"),
        (("orange", "3d"), "منحنيات مضيئة"),
        (("3d abstract",), "تكوين ثلاثي الأبعاد"),
    ],
    "amoled": [
        (("eclipse",), "خسوف AMOLED"),
        (("moon",), "قمر في السواد"),
        (("architecture",), "هندسة معمارية داكنة"),
        (("building",), "هندسة معمارية داكنة"),
        (("binary",), "نبض رقمي داكن"),
        (("lines", "circle"), "مدارات هادئة"),
        (("lines",), "خطوط ضوئية"),
        (("circle",), "تكوين داكن نقي"),
        (("red",), "أفق أحمر داكن"),
        (("purple",), "طيف بنفسجي داكن"),
        (("monochrome",), "تباين أحادي داكن"),
    ],
    "cars": [
        (("dark",), "سيارة في الظلام"),
        (("sports car",), "سيارة رياضية"),
    ],
}


def title_for(c: dict) -> str:
    cat = c["category"]
    tags_text = " | ".join(t.strip().lower() for t in c.get("tags", []))
    if cat == "cars":
        for needle, title in _CAR_BRANDS:
            if needle in tags_text:
                return title
    for keywords, title in _TAG_TITLES.get(cat, []):
        if all(k in tags_text for k in keywords):
            return title
    return CATEGORIES[cat]["title_ar"]


def process(c: dict, gemini_key: str | None, existing_hashes: list[str]) -> dict | None:
    if not c.get("full_url") or not c.get("thumb_url"):
        return None
    if c["width"] and c["height"] and not meets_resolution(c["width"], c["height"]):
        return None
    try:
        thumb = http_get(c["thumb_url"], limit=5 * 1024 * 1024)
        timg = Image.open(io.BytesIO(thumb))
        timg.load()
    except Exception as e:  # noqa: BLE001
        log(f"  ! thumb failed {c['id']}: {e}")
        return None

    h = dhash(timg)
    if any(hamming(h, e) <= 6 for e in existing_hashes):
        log(f"  - drop {c['id']}: near-duplicate")
        return None

    amoled = dark_ratio(timg) >= 0.45
    if gemini_key:
        jpeg = io.BytesIO()
        timg.convert("RGB").save(jpeg, "JPEG", quality=88)
        v = gemini_check(jpeg.getvalue(), gemini_key)
        if not verdict_is_clean(v):
            log(f"  - drop {c['id']}: gemini verdict {v}")
            return None
        amoled = bool(v.get("amoled_friendly", amoled))
        if v.get("category") == "other":
            log(f"  - drop {c['id']}: off-category")
            return None

    # Verify REAL dimensions + size on the full original.
    try:
        full = http_get(c["full_url"], timeout=90, limit=MAX_DOWNLOAD_BYTES)
        with Image.open(io.BytesIO(full)) as fimg:
            w, hgt = fimg.size
            mime = Image.MIME.get(fimg.format or "", "image/jpeg")
    except Exception as e:  # noqa: BLE001
        log(f"  ! full download failed {c['id']}: {e}")
        return None
    if not meets_resolution(w, hgt):
        log(f"  - drop {c['id']}: real size {w}x{hgt} too small")
        return None

    existing_hashes.append(h)
    return {
        "id": c["id"],
        "title": title_for(c),
        "category": c["category"],
        "full_url": c["full_url"],
        "thumb_url": c["thumb_url"],
        "width": w,
        "height": hgt,
        "file_size": len(full),
        "mime": mime,
        "dominant_color": dominant_hex(timg),
        "amoled": amoled,
        "source": c["source"],
        "source_url": c.get("source_url"),
        "author": c.get("author") or c["source"],
        "license": c.get("license", ""),
        "tags": c.get("tags", []),
        "dhash": h,
        "ai_checked": bool(gemini_key),
        "date_added": dt.date.today().isoformat(),
    }


def main() -> int:
    ap = argparse.ArgumentParser()
    ap.add_argument("--per-category", type=int, default=4, help="new wallpapers to add per category")
    ap.add_argument("--max-total", type=int, default=FEED_CAP)
    ap.add_argument("--wallhaven-pages", type=int, default=1)
    ap.add_argument("--only", default="", help="comma-separated category ids to curate")
    ap.add_argument("--dry-run", action="store_true")
    args = ap.parse_args()

    gemini_key = os.environ.get("GEMINI_API_KEY", "").strip() or None
    pixabay_key = os.environ.get("PIXABAY_API_KEY", "").strip() or None
    log(f"Gemini purity gate: {'ON (' + GEMINI_MODEL + ')' if gemini_key else 'OFF (strict tag filter only)'}")
    log(f"Pixabay source: {'ON' if pixabay_key else 'OFF (no PIXABAY_API_KEY)'}")

    feed = load_feed()
    items: list[dict] = feed.get("wallpapers", [])
    known_ids = {w["id"] for w in items}
    known_urls = {w["full_url"] for w in items}
    hashes = [w["dhash"] for w in items if w.get("dhash")]

    added = 0
    only = {x.strip() for x in args.only.split(",") if x.strip()}
    for cat, spec in CATEGORIES.items():
        if only and cat not in only:
            continue
        log(f"\n== {cat} ({spec['title_ar']}) ==")
        cands: list[dict] = []
        for q in spec["wallhaven"]:
            cands += wallhaven_candidates(cat, q, args.wallhaven_pages)
        if pixabay_key:
            for q, pc in spec["pixabay"]:
                cands += pixabay_candidates(cat, q, pc, pixabay_key)
        got = 0
        seen = set()
        for c in cands:
            if got >= args.per_category:
                break
            if c["id"] in known_ids or c["id"] in seen or c.get("full_url") in known_urls:
                continue
            seen.add(c["id"])
            if c["source"] == "Wallhaven" and not wallhaven_enrich(c):
                continue
            item = process(c, gemini_key, hashes)
            if item:
                items.insert(0, item)
                known_ids.add(item["id"])
                known_urls.add(item["full_url"])
                got += 1
                added += 1
                log(f"  + {item['id']} {item['width']}x{item['height']} {item['dominant_color']}")

    items = items[: args.max_total]
    today = dt.date.today().isoformat()
    # Featured "خلفية اليوم": rotate deterministically through the newest items.
    featured = items[(dt.date.today().toordinal()) % max(1, min(len(items), 30))]["id"] if items else None
    out = {
        "version": 1,
        "generated_at": dt.datetime.now(dt.timezone.utc).replace(microsecond=0).isoformat(),
        "min_width": MIN_W,
        "min_height": MIN_H,
        "featured_id": featured,
        "featured_date": today,
        "categories": [{"id": k, "title": v["title_ar"]} for k, v in CATEGORIES.items()],
        "wallpapers": items,
    }
    log(f"\nAdded {added} new wallpapers. Feed size: {len(items)}")
    if args.dry_run:
        return 0
    FEED_PATH.parent.mkdir(parents=True, exist_ok=True)
    FEED_PATH.write_text(json.dumps(out, ensure_ascii=False, indent=1) + "\n", encoding="utf-8")
    return 0


if __name__ == "__main__":
    sys.exit(main())
