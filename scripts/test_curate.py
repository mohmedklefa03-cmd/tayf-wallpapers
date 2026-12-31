#!/usr/bin/env python3
"""Unit tests for the Tayf curation pipeline and the starter feed contract."""
from __future__ import annotations

import json
import re
import sys
import unittest
from pathlib import Path

from PIL import Image

ROOT = Path(__file__).resolve().parent.parent
sys.path.insert(0, str(ROOT / "scripts"))
import curate  # noqa: E402


class CurateHelpersTest(unittest.TestCase):
    def test_is_forbidden_text(self) -> None:
        self.assertIsNotNone(curate.is_forbidden_text("women"))
        self.assertIsNotNone(curate.is_forbidden_text("golden retriever dog"))
        self.assertIsNotNone(curate.is_forbidden_text("tiny birds in sky"))
        self.assertIsNotNone(curate.is_forbidden_text("butterfly macro"))
        self.assertIsNotNone(curate.is_forbidden_text("watermarked"))
        self.assertIsNotNone(curate.is_forbidden_text("nsfw"))
        self.assertIsNotNone(curate.is_forbidden_text("flying whales"))
        # Harmless whitelisted multi-word tags must pass
        self.assertIsNone(curate.is_forbidden_text("portrait display"))
        self.assertIsNone(curate.is_forbidden_text("model car"))
        self.assertIsNone(curate.is_forbidden_text("nebula", "deep space", "minimalism"))

    def test_meets_resolution_boundary(self) -> None:
        self.assertTrue(curate.meets_resolution(1256, 2808))
        self.assertTrue(curate.meets_resolution(1440, 3200))
        self.assertFalse(curate.meets_resolution(1255, 2808))
        self.assertFalse(curate.meets_resolution(1256, 2807))
        self.assertFalse(curate.meets_resolution(1080, 2400))

    def test_gemini_verdict_parsing_and_gate(self) -> None:
        clean_raw = 'Here is the JSON:\n{"has_human": false, "has_animal_or_bird": false, "nsfw_or_immodest": false, "amoled_friendly": true, "category": "amoled"}'
        v = curate.parse_gemini_verdict(clean_raw)
        self.assertTrue(curate.verdict_is_clean(v))

        dirty = curate.parse_gemini_verdict(
            '{"has_human": true, "has_animal_or_bird": false, "nsfw_or_immodest": false, "amoled_friendly": false, "category": "cars"}'
        )
        self.assertFalse(curate.verdict_is_clean(dirty))
        self.assertFalse(curate.verdict_is_clean(curate.parse_gemini_verdict("not json")))
        self.assertFalse(curate.verdict_is_clean(curate.parse_gemini_verdict('{"has_human": "false"}')))

    def test_image_metrics_and_dhash(self) -> None:
        black = Image.new("RGB", (64, 64), (4, 6, 8))
        self.assertEqual(curate.dominant_hex(black), "#040608")
        self.assertGreater(curate.dark_ratio(black), 0.99)

        white = Image.new("RGB", (64, 64), (240, 245, 250))
        self.assertLess(curate.dark_ratio(white), 0.01)

        grad = Image.linear_gradient("L").convert("RGB")
        h1 = curate.dhash(grad)
        h2 = curate.dhash(grad.transpose(Image.Transpose.FLIP_TOP_BOTTOM))
        self.assertEqual(len(h1), 16)
        self.assertEqual(curate.hamming(h1, h1), 0)
        self.assertLessEqual(curate.hamming(h1, h2), 64)

    def test_title_for_produces_arabic(self) -> None:
        self.assertEqual(curate.title_for({"category": "space", "tags": ["nebula", "stars"]}), "سديم كوني")
        self.assertEqual(curate.title_for({"category": "cars", "tags": ["Porsche", "supercars"]}), "بورشه رياضية")
        self.assertEqual(curate.title_for({"category": "nature", "tags": []}), "طبيعة صامتة")


class StarterFeedContractTest(unittest.TestCase):
    def test_feed_contract(self) -> None:
        feed_path = ROOT / "data" / "wallpapers.json"
        self.assertTrue(feed_path.exists(), "data/wallpapers.json is missing")
        feed = json.loads(feed_path.read_text(encoding="utf-8"))
        wallpapers = feed.get("wallpapers", [])
        self.assertGreater(len(wallpapers), 0)

        approved = set(curate.CATEGORIES.keys())
        seen_ids: set[str] = set()
        seen_cats: set[str] = set()
        hex_re = re.compile(r"^#[0-9A-Fa-f]{6}$")

        for w in wallpapers:
            wid = w["id"]
            self.assertNotIn(wid, seen_ids, f"duplicate id {wid}")
            seen_ids.add(wid)
            self.assertIn(w["category"], approved, f"unapproved category {w['category']}")
            seen_cats.add(w["category"])
            self.assertTrue(curate.meets_resolution(w["width"], w["height"]), f"too small: {wid}")
            self.assertTrue(w["full_url"].startswith("https://"), f"non-https full_url: {wid}")
            self.assertTrue(w["thumb_url"].startswith("https://"), f"non-https thumb_url: {wid}")
            self.assertRegex(w.get("dominant_color", ""), hex_re, f"bad hex on {wid}")
            self.assertTrue(w.get("title"), f"empty title on {wid}")
            bad = curate.is_forbidden_text(*w.get("tags", []))
            self.assertIsNone(bad, f"forbidden tag '{bad}' on {wid}")
            excl = curate.CATEGORIES[w["category"]].get("exclude_any") or []
            for tag in w.get("tags", []):
                tl = tag.strip().lower()
                self.assertFalse(
                    tl in excl or any(e in tl.split() for e in excl),
                    f"excluded tag '{tag}' on {wid}",
                )

        self.assertEqual(seen_cats, approved, f"missing categories: {approved - seen_cats}")
        self.assertIn(feed.get("featured_id"), seen_ids, "featured_id must exist in wallpapers")


if __name__ == "__main__":
    unittest.main()
