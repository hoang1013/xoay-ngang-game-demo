"""
Mini-App Cục Bộ Bước 1 — Chuẩn hóa ảnh đầu vào & Xuất khung 16:9 cho Google Flow.
Chạy 100% offline trên PC (FastAPI + HTML5 Canvas), không tốn token.
"""

from __future__ import annotations

import argparse
import io
import json
import os
import re
import socket
import subprocess
import sys
import threading
import time
import uuid
import webbrowser
from collections import OrderedDict
from pathlib import Path
from typing import Any

import cv2
import numpy as np
from fastapi import FastAPI, File, Form, HTTPException, UploadFile
from fastapi.responses import FileResponse, HTMLResponse, JSONResponse
from PIL import Image, ImageOps
from pydantic import BaseModel, Field

BASE_DIR = Path(__file__).resolve().parent
CONFIG_PATH = BASE_DIR / "config.json"
UI_HTML_PATH = BASE_DIR / "step1_ui.html"
PROMPTS_LIBRARY_PATH = BASE_DIR / "prompts_library.json"
_PROMPTS_LOCK = threading.Lock()


def load_config() -> dict[str, Any]:
    with CONFIG_PATH.open("r", encoding="utf-8") as f:
        return json.load(f)


CONFIG = load_config()
POSE_LIBRARY_DIR = (BASE_DIR / CONFIG["paths"]["pose_library"]).resolve()
POSE_ORIGINALS_DIR = (POSE_LIBRARY_DIR / "_originals").resolve()
FLOW_INPUTS_DIR = (BASE_DIR / CONFIG["paths"]["flow_inputs"]).resolve()
STAGING_DATA_DIR = (BASE_DIR / CONFIG["paths"]["staging_data"]).resolve()

for _dir in (POSE_LIBRARY_DIR, POSE_ORIGINALS_DIR, FLOW_INPUTS_DIR, STAGING_DATA_DIR):
    _dir.mkdir(parents=True, exist_ok=True)


# ---------------------------------------------------------------------------
# In-memory cache, Undo stack & lazy rembg session
# ---------------------------------------------------------------------------
_IMAGE_CACHE: OrderedDict[str, dict[str, Any]] = OrderedDict()
_IMAGE_CACHE_LOCK = threading.Lock()
_MAX_CACHE_ITEMS = 5

_UNDO_STACKS: dict[str, list[bytes]] = {}
_UNDO_LOCK = threading.Lock()
_MAX_UNDO_STEPS = 15

_REMBG_LOCK = threading.Lock()
_REMBG_SESSION: Any = None
_REMBG_ERROR: str | None = None


def get_rembg_session() -> tuple[Any | None, str | None]:
    """Lazy-load rembg session (CPU default) so startup is instant."""
    global _REMBG_SESSION, _REMBG_ERROR
    if _REMBG_SESSION is not None:
        return _REMBG_SESSION, None
    with _REMBG_LOCK:
        if _REMBG_SESSION is not None:
            return _REMBG_SESSION, None
        model_name = CONFIG["pose_normalization"].get("rembg_model", "isnet-anime")
        try:
            import rembg

            try:
                _REMBG_SESSION = rembg.new_session(
                    model_name, providers=["CPUExecutionProvider"]
                )
            except TypeError:
                _REMBG_SESSION = rembg.new_session(model_name)
            _REMBG_ERROR = None
            return _REMBG_SESSION, None
        except Exception as exc:
            _REMBG_ERROR = (
                f"Không thể nạp model tách nền '{model_name}' ({exc}). "
                "Đang chuyển sang chế độ nhận diện theo màu nền biên; "
                "bạn vẫn có thể bật 'Bỏ qua tách nền' hoặc chỉnh khung thủ công."
            )
            return None, _REMBG_ERROR


def cache_put_image(
    raw_img: Image.Image,
    cutout_img: Image.Image | None,
    filename: str,
) -> str:
    image_id = uuid.uuid4().hex
    with _IMAGE_CACHE_LOCK:
        _IMAGE_CACHE[image_id] = {
            "raw": raw_img,
            "cutout": cutout_img,
            "filename": filename,
        }
        _IMAGE_CACHE.move_to_end(image_id)
        while len(_IMAGE_CACHE) > _MAX_CACHE_ITEMS:
            _IMAGE_CACHE.popitem(last=False)
    return image_id


def cache_get_image(image_id: str) -> dict[str, Any] | None:
    with _IMAGE_CACHE_LOCK:
        item = _IMAGE_CACHE.get(image_id)
        if item is not None:
            _IMAGE_CACHE.move_to_end(image_id)
        return item


def cache_set_cutout(image_id: str, cutout_img: Image.Image) -> None:
    with _IMAGE_CACHE_LOCK:
        if image_id in _IMAGE_CACHE:
            _IMAGE_CACHE[image_id]["cutout"] = cutout_img


def _push_undo_snapshot(filename: str, png_bytes: bytes) -> int:
    with _UNDO_LOCK:
        stack = _UNDO_STACKS.setdefault(filename, [])
        stack.append(png_bytes)
        if len(stack) > _MAX_UNDO_STEPS:
            del stack[: len(stack) - _MAX_UNDO_STEPS]
        return len(stack)


def _pop_undo_snapshot(filename: str) -> tuple[bytes | None, int]:
    with _UNDO_LOCK:
        stack = _UNDO_STACKS.get(filename)
        if not stack:
            return None, 0
        snap = stack.pop()
        return snap, len(stack)


def _clear_undo_stack(filename: str) -> None:
    with _UNDO_LOCK:
        _UNDO_STACKS.pop(filename, None)


def _undo_count(filename: str) -> int:
    with _UNDO_LOCK:
        return len(_UNDO_STACKS.get(filename, []))


# ---------------------------------------------------------------------------
# Image processing helpers
# ---------------------------------------------------------------------------
def open_upload_as_rgba(raw_bytes: bytes) -> Image.Image:
    try:
        img = Image.open(io.BytesIO(raw_bytes))
        img = ImageOps.exif_transpose(img)
        return img.convert("RGBA")
    except Exception as exc:
        raise HTTPException(
            status_code=400, detail=f"Không đọc được file ảnh hợp lệ: {exc}"
        ) from exc


def run_rembg_cutout(raw_img: Image.Image) -> tuple[Image.Image, bool, str | None]:
    session, err = get_rembg_session()
    if session is None:
        return raw_img, False, err
    try:
        import rembg

        out = rembg.remove(raw_img, session=session)
        if not isinstance(out, Image.Image):
            out = Image.open(io.BytesIO(out))
        return out.convert("RGBA"), True, None
    except Exception as exc:
        return (
            raw_img,
            False,
            f"Lỗi khi tách nền bằng rembg ({exc}). Đã dùng ảnh gốc để phân tích khung.",
        )


def _foreground_mask_from_rgba(rgba_img: Image.Image) -> np.ndarray:
    arr = np.array(rgba_img, dtype=np.uint8)
    alpha = arr[:, :, 3]
    if int(alpha.min()) < 245:
        return (alpha > 20).astype(np.uint8) * 255

    # Opaque background fallback: estimate background color from 4 corners
    h, w = arr.shape[:2]
    rgb = arr[:, :, :3].astype(np.int16)
    pad = max(4, min(16, min(h, w) // 20))
    corners = np.concatenate(
        [
            rgb[:pad, :pad].reshape(-1, 3),
            rgb[:pad, -pad:].reshape(-1, 3),
            rgb[-pad:, :pad].reshape(-1, 3),
            rgb[-pad:, -pad:].reshape(-1, 3),
        ],
        axis=0,
    )
    bg_color = np.median(corners, axis=0)
    dist = np.linalg.norm(rgb - bg_color, axis=2)
    return (dist > 28.0).astype(np.uint8) * 255


def _boxes_overlap_or_close(
    a: tuple[int, int, int, int], b: tuple[int, int, int, int], margin: int
) -> bool:
    ax1, ay1, ax2, ay2 = a
    bx1, by1, bx2, by2 = b
    return not (
        ax2 + margin < bx1
        or bx2 + margin < ax1
        or ay2 + margin < by1
        or by2 + margin < ay1
    )


def _sort_boxes_reading_order(
    boxes: list[tuple[int, int, int, int]], img_h: int
) -> list[tuple[int, int, int, int]]:
    if len(boxes) <= 1:
        return boxes
    avg_h = sum(y2 - y1 for _, y1, _, y2 in boxes) / len(boxes)
    row_tol = max(24, int(max(avg_h * 0.45, img_h * 0.12)))
    sorted_by_y = sorted(boxes, key=lambda b: b[1])
    rows: list[list[tuple[int, int, int, int]]] = []
    for box in sorted_by_y:
        cy = (box[1] + box[3]) * 0.5
        placed = False
        for row in rows:
            row_cy = sum((b[1] + b[3]) * 0.5 for b in row) / len(row)
            if abs(cy - row_cy) <= row_tol:
                row.append(box)
                placed = True
                break
        if not placed:
            rows.append([box])
    ordered: list[tuple[int, int, int, int]] = []
    for row in rows:
        ordered.extend(sorted(row, key=lambda b: b[0]))
    return ordered


def _resolve_bg_mode(bg_mode: str | None, skip_rembg: bool) -> str:
    if bg_mode is not None:
        cleaned = bg_mode.strip().lower()
        if cleaned in {"floodfill", "rembg", "keep"}:
            return cleaned
    return "keep" if skip_rembg else "floodfill"


def _estimate_corner_bg_rgb(rgba_img: Image.Image) -> np.ndarray:
    arr = np.array(rgba_img.convert("RGBA"), dtype=np.uint8)
    h, w = arr.shape[:2]
    rgb = arr[:, :, :3].astype(np.int16)
    pad = max(3, min(14, min(h, w) // 20))
    corners = np.concatenate(
        [
            rgb[:pad, :pad].reshape(-1, 3),
            rgb[:pad, -pad:].reshape(-1, 3),
            rgb[-pad:, :pad].reshape(-1, 3),
            rgb[-pad:, -pad:].reshape(-1, 3),
        ],
        axis=0,
    )
    return np.median(corners, axis=0)


def remove_bg_floodfill_edge(
    rgba_img: Image.Image,
    tolerance: int = 25,
    anti_alias_edge: bool = True,
) -> Image.Image:
    """
    Tách nền bằng OpenCV floodFill (4-connectivity) từ các điểm viền ngoài trùng màu
    nền 4 góc, dừng lại tại nét viền đen để bảo vệ mắt trắng & chi tiết sáng bên trong thân.
    """
    arr = np.array(rgba_img.convert("RGBA"), dtype=np.uint8)
    h, w = arr.shape[:2]
    tol = max(5, min(60, int(tolerance)))
    rgb_bgr = np.ascontiguousarray(arr[:, :, :3][:, :, ::-1], dtype=np.uint8)

    bg_rgb = _estimate_corner_bg_rgb(rgba_img)
    dist_to_bg = np.linalg.norm(arr[:, :, :3].astype(np.float32) - bg_rgb.astype(np.float32), axis=2)
    seed_thresh = max(18.0, tol * 1.45)

    ff_mask = np.zeros((h + 2, w + 2), dtype=np.uint8)
    flags = 4 | (255 << 8) | cv2.FLOODFILL_MASK_ONLY | cv2.FLOODFILL_FIXED_RANGE

    border_coords: list[tuple[int, int]] = []
    for x in range(w):
        border_coords.append((x, 0))
        if h > 1:
            border_coords.append((x, h - 1))
    for y in range(1, h - 1):
        border_coords.append((0, y))
        if w > 1:
            border_coords.append((w - 1, y))

    for bx, by in border_coords:
        if ff_mask[by + 1, bx + 1] != 0:
            continue
        if dist_to_bg[by, bx] <= seed_thresh or arr[by, bx, 3] < 20:
            cv2.floodFill(
                rgb_bgr,
                ff_mask,
                (bx, by),
                (0, 0, 0),
                loDiff=(tol, tol, tol),
                upDiff=(tol, tol, tol),
                flags=flags,
            )

    bg_mask = ff_mask[1:-1, 1:-1] == 255
    # Giữ nguyên vùng vốn đã trong suốt trên ảnh đầu vào
    bg_mask = bg_mask | (arr[:, :, 3] < 16)

    new_alpha = np.where(bg_mask, 0, 255).astype(np.uint8)
    if anti_alias_edge and w >= 3 and h >= 3:
        kernel = np.ones((3, 3), dtype=np.uint8)
        dilated_bg = cv2.dilate(bg_mask.astype(np.uint8), kernel, iterations=1).astype(bool)
        edge_ring = (~bg_mask) & dilated_bg
        if np.any(edge_ring):
            # Chỉ làm mềm nhẹ các pixel rìa sáng tiếp giáp nền ngoài, giữ nguyên viền tối đậm
            edge_dist = dist_to_bg[edge_ring]
            soft_thresh = max(30.0, tol * 2.2)
            soft_ratio = np.clip(edge_dist / soft_thresh, 0.35, 1.0)
            new_alpha[edge_ring] = np.round(soft_ratio * 255.0).astype(np.uint8)

    out = arr.copy()
    out[:, :, 3] = new_alpha
    out[new_alpha == 0, :3] = 0
    return Image.fromarray(out, mode="RGBA")


def restore_small_interior_holes_rgba(
    raw_rgba: Image.Image,
    cutout_rgba: Image.Image,
    max_hole_area_ratio: float = 0.04,
    fg_alpha_threshold: int = 110,
) -> Image.Image:
    """Vá lại các lỗ trong suốt nhỏ nằm khép kín bên trong nhân vật từ ảnh gốc."""
    raw_arr = np.array(raw_rgba.convert("RGBA"), dtype=np.uint8)
    cut_arr = np.array(cutout_rgba.convert("RGBA"), dtype=np.uint8)
    h, w = cut_arr.shape[:2]

    fg_mask = cut_arr[:, :, 3] >= fg_alpha_threshold
    fg_area = int(fg_mask.sum())
    if fg_area <= 0:
        return cutout_rgba

    max_hole_px = max(12, int(round(fg_area * float(max_hole_area_ratio))))
    hole_candidates = (~fg_mask).astype(np.uint8) * 255
    num_labels, labels, stats, _ = cv2.connectedComponentsWithStats(
        hole_candidates, connectivity=4
    )

    restore_mask = np.zeros((h, w), dtype=bool)
    for idx in range(1, num_labels):
        x = int(stats[idx, cv2.CC_STAT_LEFT])
        y = int(stats[idx, cv2.CC_STAT_TOP])
        bw = int(stats[idx, cv2.CC_STAT_WIDTH])
        bh = int(stats[idx, cv2.CC_STAT_HEIGHT])
        area = int(stats[idx, cv2.CC_STAT_AREA])
        if x == 0 or y == 0 or (x + bw) >= w or (y + bh) >= h:
            continue
        if area <= max_hole_px:
            restore_mask |= labels == idx

    if np.any(restore_mask):
        cut_arr[restore_mask, :3] = raw_arr[restore_mask, :3]
        cut_arr[restore_mask, 3] = 255

    return Image.fromarray(cut_arr, mode="RGBA")


def detect_pose_boxes(
    raw_img: Image.Image,
    bg_mode: str = "floodfill",
    tolerance: int = 25,
    anti_alias_edge: bool = True,
    fill_interior_holes: bool = True,
) -> tuple[list[dict[str, int]], Image.Image | None, bool, str | None]:
    w, h = raw_img.size
    cutout_img: Image.Image | None = None
    rembg_applied = False
    warning: str | None = None

    if bg_mode == "rembg":
        cutout_img, rembg_applied, warning = run_rembg_cutout(raw_img)
        if rembg_applied and fill_interior_holes:
            cutout_img = restore_small_interior_holes_rgba(raw_img, cutout_img)
        mask = _foreground_mask_from_rgba(cutout_img if rembg_applied else raw_img)
    elif bg_mode == "floodfill":
        ff_cutout = remove_bg_floodfill_edge(
            raw_img, tolerance=tolerance, anti_alias_edge=anti_alias_edge
        )
        mask = _foreground_mask_from_rgba(ff_cutout)
    else:
        mask = _foreground_mask_from_rgba(raw_img)

    short_edge = min(w, h)
    k = max(5, min(25, int(round(short_edge * 0.015))))
    if k % 2 == 0:
        k += 1
    kernel = cv2.getStructuringElement(cv2.MORPH_ELLIPSE, (k, k))
    closed = cv2.morphologyEx(mask, cv2.MORPH_CLOSE, kernel)

    num_labels, _, stats, _ = cv2.connectedComponentsWithStats(closed, connectivity=8)
    min_area = max(400, int(w * h * 0.008))
    min_side = 24

    raw_boxes: list[tuple[int, int, int, int]] = []
    for idx in range(1, num_labels):
        x = int(stats[idx, cv2.CC_STAT_LEFT])
        y = int(stats[idx, cv2.CC_STAT_TOP])
        bw = int(stats[idx, cv2.CC_STAT_WIDTH])
        bh = int(stats[idx, cv2.CC_STAT_HEIGHT])
        area = int(stats[idx, cv2.CC_STAT_AREA])
        if area < min_area or bw < min_side or bh < min_side:
            continue
        raw_boxes.append((x, y, x + bw, y + bh))

    # Merge overlapping or nearly touching fragments (ears, tails, antennas)
    merge_margin = max(6, min(20, int(short_edge * 0.012)))
    merged: list[tuple[int, int, int, int]] = []
    for box in raw_boxes:
        cur = box
        changed = True
        while changed:
            changed = False
            next_merged: list[tuple[int, int, int, int]] = []
            for other in merged:
                if _boxes_overlap_or_close(cur, other, merge_margin):
                    cur = (
                        min(cur[0], other[0]),
                        min(cur[1], other[1]),
                        max(cur[2], other[2]),
                        max(cur[3], other[3]),
                    )
                    changed = True
                else:
                    next_merged.append(other)
            merged = next_merged
        merged.append(cur)

    # Pad safely around each detected character
    pad = max(8, min(28, int(short_edge * 0.025)))
    padded: list[tuple[int, int, int, int]] = []
    for x1, y1, x2, y2 in merged:
        px1 = max(0, x1 - pad)
        py1 = max(0, y1 - pad)
        px2 = min(w, x2 + pad)
        py2 = min(h, y2 + pad)
        if px2 - px1 >= min_side and py2 - py1 >= min_side:
            padded.append((px1, py1, px2, py2))

    padded = _sort_boxes_reading_order(padded, h)

    if not padded:
        padded = [
            (
                int(round(w * 0.05)),
                int(round(h * 0.05)),
                max(1, int(round(w * 0.95))),
                max(1, int(round(h * 0.95))),
            )
        ]

    box_dicts = [
        {"x": x1, "y": y1, "w": max(1, x2 - x1), "h": max(1, y2 - y1)}
        for x1, y1, x2, y2 in padded
    ]
    return box_dicts, cutout_img, rembg_applied, warning


def sanitize_filename_stem(raw_name: str, fallback: str) -> str:
    cleaned = re.sub(r"\.png$", "", raw_name.strip(), flags=re.IGNORECASE)
    cleaned = re.sub(r"[^a-zA-Z0-9_-]+", "_", cleaned)
    cleaned = re.sub(r"_+", "_", cleaned).strip("_-")
    return cleaned.lower() if cleaned else fallback


def normalize_pose_pair(
    crop_cutout_rgba: Image.Image,
    crop_raw_rgba: Image.Image,
) -> tuple[Image.Image, Image.Image]:
    """
    Chuẩn hóa đồng thời bản RGBA đã tách nền và bản RGB gốc trên canvas 1024x1024
    khớp 100% từng pixel (auto-scale 70%, căn giữa ngang x=50%, chân đáy chạm y=85%).
    """
    cfg = CONFIG["pose_normalization"]
    canvas_size = int(cfg["canvas_size"])
    fill_ratio = float(cfg["fill_ratio"])
    baseline_y_ratio = float(cfg["baseline_y_ratio"])
    alpha_threshold = int(cfg.get("alpha_threshold", 16))

    arr = np.array(crop_cutout_rgba.convert("RGBA"), dtype=np.uint8)
    alpha = arr[:, :, 3]
    arr[alpha < alpha_threshold, 3] = 0
    ys, xs = np.where(arr[:, :, 3] >= alpha_threshold)
    if len(xs) == 0 or len(ys) == 0:
        raise ValueError("Khung cắt không chứa pixel nhân vật (toàn bộ trong suốt).")

    x1, x2 = int(xs.min()), int(xs.max()) + 1
    y1, y2 = int(ys.min()), int(ys.max()) + 1
    tight_cutout = Image.fromarray(arr[y1:y2, x1:x2], mode="RGBA")
    tight_raw = crop_raw_rgba.convert("RGBA").crop((x1, y1, x2, y2))

    cw, ch = tight_cutout.size
    target_max_side = max(1, int(round(canvas_size * fill_ratio)))
    scale = target_max_side / float(max(cw, ch))
    new_w = max(1, int(round(cw * scale)))
    new_h = max(1, int(round(ch * scale)))

    resized_cutout = tight_cutout.resize((new_w, new_h), Image.Resampling.LANCZOS)
    resized_raw = tight_raw.resize((new_w, new_h), Image.Resampling.LANCZOS)

    paste_x = int(round((canvas_size - new_w) / 2.0))
    baseline_y = int(round(canvas_size * baseline_y_ratio))
    paste_y = baseline_y - new_h

    canvas_cutout = Image.new("RGBA", (canvas_size, canvas_size), (0, 0, 0, 0))
    canvas_cutout.paste(resized_cutout, (paste_x, paste_y), resized_cutout)

    # Nền cho bản gốc dùng màu trung vị 4 góc ảnh gốc để chống loang khi lỡ bấm ra ngoài
    bg_rgb = tuple(int(v) for v in np.clip(np.round(_estimate_corner_bg_rgb(crop_raw_rgba)), 0, 255))
    canvas_orig = Image.new("RGBA", (canvas_size, canvas_size), (*bg_rgb, 255))
    canvas_orig.paste(resized_raw, (paste_x, paste_y), resized_raw)

    return canvas_cutout, canvas_orig.convert("RGB")


def normalize_pose_image(crop_rgba: Image.Image) -> Image.Image:
    cutout_1024, _ = normalize_pose_pair(crop_rgba, crop_rgba)
    return cutout_1024


def validate_safe_filename(filename: str) -> str:
    if not filename or Path(filename).name != filename:
        raise HTTPException(status_code=400, detail="Tên file không hợp lệ.")
    if ".." in filename or "/" in filename or "\\" in filename:
        raise HTTPException(status_code=400, detail="Tên file không hợp lệ.")
    return filename


_KNOWN_POSE_SUFFIXES = {
    "idle",
    "hop",
    "walk",
    "run",
    "happy",
    "fly",
    "eat",
    "jump",
    "attack",
    "swim",
    "knock",
    "sit",
    "stand",
    "sleep",
}


def extract_animal_name(filename: str, action_slug: str) -> str:
    stem = Path(filename).stem.lower()
    if action_slug and stem.endswith(f"_{action_slug}"):
        candidate = stem[: -(len(action_slug) + 1)].strip("_-")
        if candidate:
            return candidate

    parts = [p for p in stem.split("_") if p]
    if len(parts) >= 2:
        last = parts[-1]
        if last in _KNOWN_POSE_SUFFIXES or re.fullmatch(r"pose\d*", last) or len(parts) == 2:
            return "_".join(parts[:-1])
    return stem or "animal"


def parse_hex_rgb(hex_str: str) -> tuple[int, int, int]:
    cleaned = hex_str.strip().lstrip("#")
    if len(cleaned) != 6:
        return (128, 128, 128)
    return (int(cleaned[0:2], 16), int(cleaned[2:4], 16), int(cleaned[4:6], 16))


DEFAULT_PROMPTS_LIBRARY: dict[str, Any] = {
    "animal_descriptions": {
        "boar": "the wild boar",
        "rhino": "the sturdy plump chubby cartoon rhinoceros",
        "beaver": "the plump chubby cartoon beaver",
        "frog": "the cute plump green cartoon frog",
        "spider": "the cute chubby purple cartoon spider",
    },
    "templates": [
        {
            "id": "walk_rear_34",
            "label": "Đi bộ - Góc chéo hướng về sau (3/4 Rear Back-View)",
            "action_code": "walk_rear34",
            "template": (
                "Wide full-body shot showing {count_animals} completely from head to paws, aligned on a single invisible horizontal baseline with generous empty {bg_margin} above and below, strictly zero cropping.\n"
                "Flat 2D cartoon sprite animation loop. Strictly preserve {exact_count_animals} ({animals_positioned}), their exact positions, proportions, flat cel-shaded colors, uniform thick black outlines, and {bg_color} from the start and end frames.\n"
                "Locked static 2D orthographic camera, zero zoom, zero pan, no forest, no ground line, no floor shadows, no lighting changes, no motion blur, silent video.\n"
                "Maintain a strict 3/4 rear back-view angle for {count_animals} facing diagonally away toward the upper-left; do NOT turn any head toward the camera, and do NOT shrink or move away into the distance.\n"
                "{column_rule}, walking smoothly IN-PLACE simultaneously on an invisible treadmill toward the upper-left: each animal's hind and front legs alternate steadily in a clean walking-away cycle, rumps sway gently side to side, bodies bob lightly, and tails swish softly behind, looping seamlessly back to the exact start pose."
            ),
        },
        {
            "id": "walk_side",
            "label": "Đi bộ - Góc nhìn phía ngang (Side Profile Left)",
            "action_code": "walk_side",
            "template": (
                "Wide full-body shot showing {count_animals} completely from head to paws, aligned on a single invisible horizontal baseline with generous empty {bg_margin} above and below, strictly zero cropping.\n"
                "Flat 2D cartoon sprite animation loop. Strictly preserve {exact_count_animals} ({animals_positioned}), their exact positions, proportions, flat cel-shaded colors, uniform thick black outlines, and {bg_color} from the start and end frames.\n"
                "Locked static 2D orthographic camera, zero zoom, zero pan, no forest, no ground line, no floor shadows, no lighting changes, no motion blur, silent video.\n"
                "Maintain a strict flat side-profile angle for {count_animals} facing completely left; do NOT rotate their bodies, do NOT turn any head toward the camera, and do NOT slide left or drift forward across the frame.\n"
                "{column_rule}, walking smoothly IN-PLACE simultaneously on an invisible treadmill facing left: front and hind legs swing forward and backward steadily in a crisp alternating 2D side-walk cycle, bodies bob softly up and down, heads nod gently in rhythm, and tails sway naturally behind, looping seamlessly back to the exact start pose."
            ),
        },
        {
            "id": "walk_front",
            "label": "Đi bộ - Góc nhìn phía đằng trước (Direct Front View)",
            "action_code": "walk_front",
            "template": (
                "Wide full-body shot showing {count_animals} completely from head to paws, aligned on a single invisible horizontal baseline with generous empty {bg_margin} above and below, strictly zero cropping.\n"
                "Flat 2D cartoon sprite animation loop. Strictly preserve {exact_count_animals} ({animals_positioned}), their exact positions, proportions, flat cel-shaded colors, uniform thick black outlines, and {bg_color} from the start and end frames.\n"
                "Locked static 2D orthographic camera, zero zoom, zero pan, no forest, no ground line, no floor shadows, no lighting changes, no motion blur, silent video.\n"
                "Maintain a strict straight front-facing view for {count_animals} looking forward toward the camera; keep their scale completely constant, do NOT walk closer, do NOT grow larger, and do NOT turn sideways.\n"
                "{column_rule}, walking smoothly IN-PLACE simultaneously toward the viewer: left and right front legs lift and step alternately forward and down while hind legs alternate subtly behind, plump bodies bob lightly with a cute gentle left-to-right waddle, and ears bounce softly in rhythm, looping seamlessly back to the exact start pose."
            ),
        },
        {
            "id": "walk_front_34",
            "label": "Đi bộ - Góc chéo hướng lên trước (3/4 Front View)",
            "action_code": "walk_front34",
            "template": (
                "Wide full-body shot showing {count_animals} completely from head to paws, aligned on a single invisible horizontal baseline with generous empty {bg_margin} above and below, strictly zero cropping.\n"
                "Flat 2D cartoon sprite animation loop. Strictly preserve {exact_count_animals} ({animals_positioned}), their exact positions, proportions, flat cel-shaded colors, uniform thick black outlines, and {bg_color} from the start and end frames.\n"
                "Locked static 2D orthographic camera, zero zoom, zero pan, no forest, no ground line, no floor shadows, no lighting changes, no motion blur, silent video.\n"
                "Maintain a strict 3/4 front-view angle for {count_animals} facing diagonally forward toward the lower-left; keep their scale completely constant, do NOT walk closer, do NOT grow larger, do NOT turn straight toward the camera, and do NOT drift left or downward.\n"
                "{column_rule}, walking smoothly IN-PLACE simultaneously on an invisible treadmill toward the lower-left: front and hind legs alternate steadily in a clean diagonal walking-forward cycle, bodies bob softly with a light natural waddle, heads nod gently, and ears and tails bounce lightly in rhythm, looping seamlessly back to the exact start pose."
            ),
        },
        {
            "id": "idle",
            "label": "Đứng thở tại chỗ (Idle Breathing & Blinking)",
            "action_code": "idle",
            "template": (
                "Wide full-body shot showing {count_animals} completely from head to paws, aligned on a single invisible horizontal baseline with generous empty {bg_margin} above and below, strictly zero cropping.\n"
                "Flat 2D cartoon sprite animation loop. Strictly preserve {exact_count_animals} ({animals_positioned}), their exact positions, proportions, flat cel-shaded colors, uniform thick black outlines, and {bg_color} from the start and end frames.\n"
                "Locked static 2D orthographic camera, zero zoom, zero pan, no forest, no ground line, no floor shadows, no lighting changes, no motion blur, silent video.\n"
                "Maintain the exact initial facing angle for {count_animals}; keep feet planted firmly in place without sliding or rotating.\n"
                "{column_rule}, performing a gentle calm idle breathing motion in place: chests rise and fall softly, bodies settle with subtle squash and stretch, ears twitch gently, and eyes blink naturally once, looping seamlessly back to the exact start pose."
            ),
        },
        {
            "id": "hop",
            "label": "Nhảy tại chỗ (In-Place Hopping)",
            "action_code": "hop",
            "template": (
                "Wide full-body shot showing {count_animals} completely from head to paws, aligned on a single invisible horizontal baseline with generous empty {bg_margin} above and below, strictly zero cropping.\n"
                "Flat 2D cartoon sprite animation loop. Strictly preserve {exact_count_animals} ({animals_positioned}), their exact positions, proportions, flat cel-shaded colors, uniform thick black outlines, and {bg_color} from the start and end frames.\n"
                "Locked static 2D orthographic camera, zero zoom, zero pan, no forest, no ground line, no floor shadows, no lighting changes, no motion blur, silent video.\n"
                "Maintain the exact initial facing angle for {count_animals}; do NOT drift sideways, do NOT move closer or farther, and keep each jump inside its generous vertical margin.\n"
                "{column_rule}, performing a cheerful rhythmic hop straight up and down IN-PLACE: crouching slightly with light squash before takeoff, springing cheerfully upward with lively ear/tail follow-through, and landing softly back onto the exact starting baseline, looping seamlessly back to the exact start pose."
            ),
        },
    ],
}


def save_prompts_library(data: dict[str, Any]) -> dict[str, Any]:
    clean_desc: dict[str, str] = {}
    for k, v in (data.get("animal_descriptions") or {}).items():
        key = sanitize_filename_stem(str(k), fallback="")
        val = str(v or "").strip()
        if key and val:
            clean_desc[key] = val

    clean_templates: list[dict[str, str]] = []
    seen_ids: set[str] = set()
    for item in data.get("templates") or []:
        if not isinstance(item, dict):
            continue
        tid = sanitize_filename_stem(str(item.get("id") or ""), fallback="")
        label = str(item.get("label") or "").strip()
        action_code = sanitize_filename_stem(
            str(item.get("action_code") or tid or "idle"), fallback="idle"
        )
        tpl = str(item.get("template") or "").strip()
        if not tid or not label or not tpl or tid in seen_ids:
            continue
        seen_ids.add(tid)
        clean_templates.append(
            {
                "id": tid,
                "label": label,
                "action_code": action_code,
                "template": tpl,
            }
        )

    normalized = {
        "animal_descriptions": clean_desc,
        "templates": clean_templates,
    }
    tmp_path = PROMPTS_LIBRARY_PATH.with_name(
        f".{PROMPTS_LIBRARY_PATH.name}.{os.getpid()}.tmp"
    )
    tmp_path.write_text(
        json.dumps(normalized, ensure_ascii=False, indent=2) + "\n", encoding="utf-8"
    )
    os.replace(str(tmp_path), str(PROMPTS_LIBRARY_PATH))
    return normalized


def load_prompts_library() -> dict[str, Any]:
    with _PROMPTS_LOCK:
        if not PROMPTS_LIBRARY_PATH.is_file():
            return save_prompts_library(DEFAULT_PROMPTS_LIBRARY)
        try:
            raw = json.loads(PROMPTS_LIBRARY_PATH.read_text(encoding="utf-8"))
            if not isinstance(raw, dict):
                raise ValueError("Invalid JSON root")
            return {
                "animal_descriptions": dict(raw.get("animal_descriptions") or {}),
                "templates": list(raw.get("templates") or []),
            }
        except Exception:
            return save_prompts_library(DEFAULT_PROMPTS_LIBRARY)


def render_prompt_template(
    template_text: str,
    slot_count: int,
    animal_names: list[str],
    animal_descriptions: dict[str, str],
    slot_descriptions: list[str | None] | None = None,
    white_bg: bool = False,
) -> str:
    n = max(1, min(3, int(slot_count)))
    if n == 1:
        count_animals = "the cartoon animal"
        exact_count_animals = "the exact cartoon animal"
        column_rule = "The animal stays strictly centered in place without drifting"
    elif n == 2:
        count_animals = "both cartoon animals"
        exact_count_animals = "the exact two cartoon animals"
        column_rule = (
            "Both animals stay strictly separated in their own columns without touching or drifting"
        )
    else:
        count_animals = "all three cartoon animals"
        exact_count_animals = "the exact three cartoon animals"
        column_rule = (
            "All three animals stay strictly separated in their own columns without touching or drifting"
        )

    resolved_descs: list[str] = []
    for idx in range(n):
        explicit = (
            slot_descriptions[idx].strip()
            if slot_descriptions and idx < len(slot_descriptions) and slot_descriptions[idx]
            else ""
        )
        if explicit:
            resolved_descs.append(explicit)
            continue
        key = animal_names[idx] if idx < len(animal_names) else f"animal{idx + 1}"
        mapped = animal_descriptions.get(key)
        if mapped:
            resolved_descs.append(mapped)
        else:
            resolved_descs.append(f"the cute cartoon {key.replace('_', ' ')}")

    if n == 1:
        animals_positioned = f"{resolved_descs[0]} in the center"
    elif n == 2:
        animals_positioned = f"{resolved_descs[0]} on the left, {resolved_descs[1]} on the right"
    else:
        animals_positioned = (
            f"{resolved_descs[0]} on the left, {resolved_descs[1]} in the center, {resolved_descs[2]} on the right"
        )

    bg_color = (
        "pure solid flat white background #FFFFFF"
        if white_bg
        else "solid flat neutral gray background #808080"
    )
    bg_margin = "white margins" if white_bg else "neutral gray margins"

    return (
        template_text.replace("{count_animals}", count_animals)
        .replace("{exact_count_animals}", exact_count_animals)
        .replace("{animals_positioned}", animals_positioned)
        .replace("{column_rule}", column_rule)
        .replace("{bg_color}", bg_color)
        .replace("{bg_margin}", bg_margin)
    )


def generate_flow_prompt(
    mode: str, animal_names: list[str], action_slug: str, custom_action: str
) -> str:
    action_key = action_slug.strip().lower()
    readable_names = [name.replace("_", " ") for name in animal_names]

    if len(readable_names) == 1:
        subject = f"the cute 2D cartoon {readable_names[0]}"
        subject_cap = f"The cute 2D cartoon {readable_names[0]}"
        stay_phrase = "stays centered in place"
    elif len(readable_names) == 2:
        subject = f"the two cute 2D cartoon animals ({readable_names[0]} on the left and {readable_names[1]} on the right)"
        subject_cap = f"The {readable_names[0]} on the left and the {readable_names[1]} on the right"
        stay_phrase = "each stay inside their own half without crossing paths"
    else:
        subject = f"the three cute 2D cartoon animals ({readable_names[0]} on the left, {readable_names[1]} in the center, and {readable_names[2]} on the right)"
        subject_cap = f"The {readable_names[0]}, {readable_names[1]}, and {readable_names[2]}"
        stay_phrase = "each stay inside their own separate column without overlapping"

    action_descriptions = {
        "idle": "perform a gentle idle breathing and subtle blinking motion in place",
        "hop": "perform a cheerful rhythmic hop in place with natural squash and stretch",
        "walk": "perform a smooth looping walk cycle in place facing the same direction",
        "happy": "bounce happily in place with joyful body movement and cheerful expressions",
        "fly": "flap wings smoothly and hover steadily in place",
        "eat": "nod gently and perform a cute pecking or nibbling eating motion in place",
    }
    if custom_action.strip():
        motion_desc = f"perform a '{custom_action.strip()}' motion in place"
    else:
        motion_desc = action_descriptions.get(
            action_key, f"perform a '{action_key}' motion in place"
        )

    return (
        f"Animate {subject} to {motion_desc}; {subject_cap} {stay_phrase}. "
        f"Keep a flat 2D children's book cartoon style with a completely static locked camera, "
        f"no zoom, no pan, solid flat mid-gray #808080 background, and zero ground shadows. "
        f"Create a clean seamless loop that returns smoothly to the exact starting pose."
    )


# ---------------------------------------------------------------------------
# Pydantic request models
# ---------------------------------------------------------------------------
class FlowSlotInput(BaseModel):
    filename: str | None = None
    scale: float = Field(default=1.0, ge=0.5, le=1.5)
    offset_y: float = Field(default=0.0, ge=-400.0, le=400.0)
    description: str | None = None


class FlowExportRequest(BaseModel):
    mode: str = "2slot"
    action: str = "hop"
    custom_action: str = ""
    template_id: str | None = None
    white_bg: bool = False
    slots: list[FlowSlotInput] = Field(default_factory=list)


class MagicClickRequest(BaseModel):
    x: int
    y: int
    tolerance: int = Field(default=28, ge=5, le=60)


class PromptTemplateUpsert(BaseModel):
    id: str = ""
    label: str
    action_code: str
    template: str


class AnimalDescriptionUpsert(BaseModel):
    animal_key: str
    description: str = ""
    delete: bool = False


class StagingMetaUpdate(BaseModel):
    selected_start: int | None = None
    selected_end: int | None = None
    dropped_frames: list[int] | None = None
    fps: int | None = Field(default=None, ge=1, le=60)
    stabilize_mode: str | None = None
    frame_offsets: dict[str, dict[str, int]] | None = None


class RefillFloodFillRequest(BaseModel):
    tolerance: int = Field(default=25, ge=5, le=60)
    anti_alias_edge: bool = True


# ---------------------------------------------------------------------------
# FastAPI app & routes
# ---------------------------------------------------------------------------
app = FastAPI(title="Cây Tri Thức — Sprite Pipeline Step 1", version="1.0.0")


@app.get("/", response_class=HTMLResponse)
def serve_ui() -> HTMLResponse:
    if not UI_HTML_PATH.exists():
        raise HTTPException(status_code=404, detail="Không tìm thấy step1_ui.html")
    return HTMLResponse(content=UI_HTML_PATH.read_text(encoding="utf-8"))


@app.get("/api/health")
def api_health() -> dict[str, Any]:
    poses = sorted(POSE_LIBRARY_DIR.glob("*.png"))
    flows = sorted(FLOW_INPUTS_DIR.glob("*.png"))
    return {
        "status": "ok",
        "pose_count": len(poses),
        "flow_count": len(flows),
        "pose_library_dir": str(POSE_LIBRARY_DIR),
        "flow_inputs_dir": str(FLOW_INPUTS_DIR),
    }


@app.get("/api/config")
def api_config() -> dict[str, Any]:
    return CONFIG


@app.post("/api/analyze-image")
async def api_analyze_image(
    file: UploadFile = File(...),
    skip_rembg: bool = Form(False),
    bg_mode: str | None = Form(None),
    tolerance: int = Form(25),
    anti_alias_edge: bool = Form(True),
    fill_interior_holes: bool = Form(True),
) -> dict[str, Any]:
    raw_bytes = await file.read()
    raw_img = open_upload_as_rgba(raw_bytes)
    effective_mode = _resolve_bg_mode(bg_mode, skip_rembg)
    boxes, cutout_img, rembg_applied, warning = detect_pose_boxes(
        raw_img,
        bg_mode=effective_mode,
        tolerance=tolerance,
        anti_alias_edge=anti_alias_edge,
        fill_interior_holes=fill_interior_holes,
    )
    image_id = cache_put_image(
        raw_img=raw_img,
        cutout_img=cutout_img if rembg_applied else None,
        filename=file.filename or "upload.png",
    )
    return {
        "image_id": image_id,
        "width": raw_img.width,
        "height": raw_img.height,
        "boxes": boxes,
        "bg_mode": effective_mode,
        "rembg_applied": rembg_applied,
        "warning": warning,
    }


@app.post("/api/save-poses")
async def api_save_poses(
    boxes: str = Form(...),
    skip_rembg: bool = Form(False),
    bg_mode: str | None = Form(None),
    tolerance: int = Form(25),
    anti_alias_edge: bool = Form(True),
    fill_interior_holes: bool = Form(True),
    image_id: str | None = Form(None),
    file: UploadFile | None = File(None),
) -> dict[str, Any]:
    try:
        box_list = json.loads(boxes)
    except json.JSONDecodeError as exc:
        raise HTTPException(
            status_code=400, detail=f"Dữ liệu danh sách khung không hợp lệ: {exc}"
        ) from exc

    if not isinstance(box_list, list) or len(box_list) == 0:
        raise HTTPException(
            status_code=400, detail="Cần ít nhất 1 khung cắt để lưu vào Kho Tư Thế."
        )

    raw_img: Image.Image | None = None
    cutout_img: Image.Image | None = None
    if image_id:
        cached = cache_get_image(image_id)
        if cached is not None:
            raw_img = cached["raw"]
            cutout_img = cached.get("cutout")

    if raw_img is None:
        if file is None:
            raise HTTPException(
                status_code=400,
                detail="Ảnh đã hết hạn trong bộ nhớ đệm. Vui lòng chọn lại file ảnh.",
            )
        raw_bytes = await file.read()
        raw_img = open_upload_as_rgba(raw_bytes)

    effective_mode = _resolve_bg_mode(bg_mode, skip_rembg)
    rembg_warning: str | None = None
    rembg_full_cutout: Image.Image | None = None
    if effective_mode == "rembg":
        if cutout_img is None:
            cutout_img, rembg_ok, rembg_warning = run_rembg_cutout(raw_img)
            if rembg_ok and image_id:
                cache_set_cutout(image_id, cutout_img)
            rembg_full_cutout = cutout_img if rembg_ok else raw_img
        else:
            rembg_full_cutout = cutout_img

    img_w, img_h = raw_img.size
    saved_items: list[dict[str, Any]] = []
    errors: list[str] = []

    for idx, item in enumerate(box_list, start=1):
        try:
            bx = int(round(float(item["x"])))
            by = int(round(float(item["y"])))
            bw = int(round(float(item["w"])))
            bh = int(round(float(item["h"])))
        except (KeyError, TypeError, ValueError):
            errors.append(f"Khung #{idx}: tọa độ không hợp lệ.")
            continue

        x1 = max(0, min(img_w - 1, bx))
        y1 = max(0, min(img_h - 1, by))
        x2 = max(x1 + 1, min(img_w, bx + bw))
        y2 = max(y1 + 1, min(img_h, by + bh))

        raw_label = str(item.get("name") or f"animal_pose{idx}")
        stem = sanitize_filename_stem(raw_label, fallback=f"animal_pose{idx}")
        out_filename = f"{stem}.png"
        out_path = POSE_LIBRARY_DIR / out_filename
        orig_path = POSE_ORIGINALS_DIR / out_filename

        crop_raw = raw_img.crop((x1, y1, x2, y2))
        if effective_mode == "floodfill":
            crop_cutout = remove_bg_floodfill_edge(
                crop_raw,
                tolerance=tolerance,
                anti_alias_edge=anti_alias_edge,
            )
        elif effective_mode == "rembg":
            from process_batch import (
                _compute_border_floodfill_mask,
                _estimate_border_bg_rgb,
                apply_hard_opaque_interior_lock,
            )

            assert rembg_full_cutout is not None
            crop_cutout = rembg_full_cutout.crop((x1, y1, x2, y2))
            if fill_interior_holes:
                crop_cutout = restore_small_interior_holes_rgba(crop_raw, crop_cutout)

            raw_arr = np.array(crop_raw.convert("RGBA"), dtype=np.uint8)
            cut_arr = np.array(crop_cutout.convert("RGBA"), dtype=np.uint8)
            bg_rgb = _estimate_border_bg_rgb(raw_arr, border_px=8)
            border_bg_mask = _compute_border_floodfill_mask(
                raw_arr, bg_rgb=bg_rgb, tolerance=tolerance
            )
            border_bg_mask = border_bg_mask | (raw_arr[:, :, 3] < 128)
            locked_arr = apply_hard_opaque_interior_lock(
                raw_arr=raw_arr,
                cut_arr=cut_arr,
                border_bg_mask=border_bg_mask,
                bg_rgb=bg_rgb,
                alpha_threshold=110,
                hybrid_bg_tolerance=tolerance,
                erode_alpha_px=0,
            )
            crop_cutout = Image.fromarray(locked_arr, mode="RGBA")
        else:
            crop_cutout = crop_raw

        try:
            norm_cutout, norm_orig = normalize_pose_pair(crop_cutout, crop_raw)
        except ValueError as exc:
            errors.append(f"Khung #{idx} ({out_filename}): {exc}")
            continue

        norm_cutout.save(out_path, format="PNG", optimize=True)
        POSE_ORIGINALS_DIR.mkdir(parents=True, exist_ok=True)
        norm_orig.save(orig_path, format="PNG", optimize=True)
        _clear_undo_stack(out_filename)

        saved_items.append(
            {
                "filename": out_filename,
                "url": f"/poses/{out_filename}?t={int(time.time() * 1000)}",
                "width": norm_cutout.width,
                "height": norm_cutout.height,
                "has_original": True,
            }
        )

    if not saved_items:
        raise HTTPException(
            status_code=400,
            detail="Không lưu được tư thế nào: " + "; ".join(errors),
        )

    return {
        "saved": saved_items,
        "errors": errors,
        "bg_mode": effective_mode,
        "warning": rembg_warning,
    }


@app.get("/api/poses")
def api_list_poses() -> dict[str, Any]:
    items = []
    for path in sorted(
        POSE_LIBRARY_DIR.glob("*.png"), key=lambda p: p.stat().st_mtime, reverse=True
    ):
        stat = path.stat()
        items.append(
            {
                "filename": path.name,
                "stem": path.stem,
                "url": f"/poses/{path.name}?t={int(stat.st_mtime * 1000)}",
                "size_kb": round(stat.st_size / 1024.0, 1),
                "has_original": (POSE_ORIGINALS_DIR / path.name).is_file(),
                "undo_count": _undo_count(path.name),
            }
        )
    return {"poses": items}


@app.get("/poses/{filename}")
def api_get_pose(filename: str) -> FileResponse:
    safe_name = validate_safe_filename(filename)
    target = (POSE_LIBRARY_DIR / safe_name).resolve()
    if target.parent != POSE_LIBRARY_DIR or not target.is_file():
        raise HTTPException(status_code=404, detail="Không tìm thấy ảnh tư thế.")
    return FileResponse(target, media_type="image/png")


@app.delete("/api/poses/{filename}")
def api_delete_pose(filename: str) -> dict[str, Any]:
    safe_name = validate_safe_filename(filename)
    target = (POSE_LIBRARY_DIR / safe_name).resolve()
    if target.parent != POSE_LIBRARY_DIR or not target.is_file():
        raise HTTPException(status_code=404, detail="Không tìm thấy ảnh để xóa.")
    target.unlink()
    orig_target = (POSE_ORIGINALS_DIR / safe_name).resolve()
    if orig_target.parent == POSE_ORIGINALS_DIR and orig_target.is_file():
        orig_target.unlink()
    _clear_undo_stack(safe_name)
    return {"deleted": safe_name}


def _atomic_save_rgba(img_arr: np.ndarray, target_path: Path) -> None:
    tmp_path = target_path.with_name(f".{target_path.name}.{os.getpid()}.tmp")
    Image.fromarray(img_arr, mode="RGBA").save(tmp_path, format="PNG", optimize=True)
    os.replace(str(tmp_path), str(target_path))


def _perform_magic_restore(
    target_path: Path,
    orig_path: Path,
    req: MagicClickRequest,
    undo_key: str,
    url_base: str,
    missing_orig_msg: str,
) -> dict[str, Any]:
    with Image.open(target_path) as im_pose:
        pose_arr = np.array(im_pose.convert("RGBA"), dtype=np.uint8)
    h, w = pose_arr.shape[:2]

    if req.x < 0 or req.x >= w or req.y < 0 or req.y >= h:
        raise HTTPException(status_code=400, detail="Tọa độ bấm nằm ngoài khung ảnh.")

    if int(pose_arr[req.y, req.x, 3]) >= 128:
        return {
            "ok": True,
            "noop": True,
            "filename": target_path.name,
            "url": f"{url_base}?t={int(time.time() * 1000)}",
            "restored_pixels": 0,
            "undo_remaining": _undo_count(undo_key),
            "message": "Vùng này đã hiển thị rõ (không bị xóa lẹm).",
        }

    if not orig_path.is_file():
        raise HTTPException(status_code=400, detail=missing_orig_msg)

    with Image.open(orig_path) as im_orig:
        if im_orig.size != (w, h):
            im_orig = im_orig.resize((w, h), Image.Resampling.LANCZOS)
        orig_arr = np.array(im_orig.convert("RGB"), dtype=np.uint8)

    orig_bgr = np.ascontiguousarray(orig_arr[:, :, ::-1], dtype=np.uint8)
    ff_mask = np.zeros((h + 2, w + 2), dtype=np.uint8)
    ff_mask[1:-1, 1:-1][pose_arr[:, :, 3] >= 128] = 1
    ff_mask[req.y + 1, req.x + 1] = 0

    tol = max(5, min(60, int(req.tolerance)))
    flags = 4 | (255 << 8) | cv2.FLOODFILL_MASK_ONLY | cv2.FLOODFILL_FIXED_RANGE
    cv2.floodFill(
        orig_bgr,
        ff_mask,
        (req.x, req.y),
        (0, 0, 0),
        loDiff=(tol, tol, tol),
        upDiff=(tol, tol, tol),
        flags=flags,
    )

    region = ff_mask[1:-1, 1:-1] == 255
    restored_pixels = int(region.sum())
    if restored_pixels == 0:
        return {
            "ok": True,
            "noop": True,
            "filename": target_path.name,
            "url": f"{url_base}?t={int(time.time() * 1000)}",
            "restored_pixels": 0,
            "undo_remaining": _undo_count(undo_key),
            "message": "Không có pixel nào cần khôi phục tại điểm vừa bấm.",
        }

    if (restored_pixels / float(w * h)) > 0.35:
        raise HTTPException(
            status_code=400,
            detail="Vùng khôi phục vượt quá 35% khung ảnh (có thể bạn bấm nhầm ra ngoài nền). Thao tác đã tự hủy!",
        )

    undo_remaining = _push_undo_snapshot(undo_key, target_path.read_bytes())
    pose_arr[region, :3] = orig_arr[region]
    pose_arr[region, 3] = 255
    _atomic_save_rgba(pose_arr, target_path)

    return {
        "ok": True,
        "noop": False,
        "filename": target_path.name,
        "url": f"{url_base}?t={int(time.time() * 1000)}",
        "restored_pixels": restored_pixels,
        "undo_remaining": undo_remaining,
        "message": f"Đã khôi phục {restored_pixels} px từ ảnh gốc.",
    }


def _perform_magic_erase(
    target_path: Path,
    req: MagicClickRequest,
    undo_key: str,
    url_base: str,
) -> dict[str, Any]:
    with Image.open(target_path) as im_pose:
        pose_arr = np.array(im_pose.convert("RGBA"), dtype=np.uint8)
    h, w = pose_arr.shape[:2]

    if req.x < 0 or req.x >= w or req.y < 0 or req.y >= h:
        raise HTTPException(status_code=400, detail="Tọa độ bấm nằm ngoài khung ảnh.")

    if int(pose_arr[req.y, req.x, 3]) < 16:
        return {
            "ok": True,
            "noop": True,
            "filename": target_path.name,
            "url": f"{url_base}?t={int(time.time() * 1000)}",
            "erased_pixels": 0,
            "undo_remaining": _undo_count(undo_key),
            "message": "Vùng này đã trong suốt sẵn.",
        }

    pose_bgr = np.ascontiguousarray(pose_arr[:, :, :3][:, :, ::-1], dtype=np.uint8)
    ff_mask = np.zeros((h + 2, w + 2), dtype=np.uint8)
    ff_mask[1:-1, 1:-1][pose_arr[:, :, 3] < 16] = 1
    ff_mask[req.y + 1, req.x + 1] = 0

    tol = max(5, min(60, int(req.tolerance)))
    flags = 4 | (255 << 8) | cv2.FLOODFILL_MASK_ONLY | cv2.FLOODFILL_FIXED_RANGE
    cv2.floodFill(
        pose_bgr,
        ff_mask,
        (req.x, req.y),
        (0, 0, 0),
        loDiff=(tol, tol, tol),
        upDiff=(tol, tol, tol),
        flags=flags,
    )

    region = ff_mask[1:-1, 1:-1] == 255
    erased_pixels = int(region.sum())
    if erased_pixels == 0:
        return {
            "ok": True,
            "noop": True,
            "filename": target_path.name,
            "url": f"{url_base}?t={int(time.time() * 1000)}",
            "erased_pixels": 0,
            "undo_remaining": _undo_count(undo_key),
            "message": "Không tìm thấy vùng màu đồng nhất để xóa.",
        }

    if (erased_pixels / float(w * h)) > 0.50:
        raise HTTPException(
            status_code=400,
            detail="Vùng xóa vượt quá 50% khung ảnh (có thể viền bị hở). Thao tác đã tự hủy!",
        )

    undo_remaining = _push_undo_snapshot(undo_key, target_path.read_bytes())
    pose_arr[region] = 0
    _atomic_save_rgba(pose_arr, target_path)

    return {
        "ok": True,
        "noop": False,
        "filename": target_path.name,
        "url": f"{url_base}?t={int(time.time() * 1000)}",
        "erased_pixels": erased_pixels,
        "undo_remaining": undo_remaining,
        "message": f"Đã xóa trong suốt {erased_pixels} px lỗ nền kín.",
    }


@app.post("/api/poses/{filename}/magic-restore")
def api_magic_restore(filename: str, req: MagicClickRequest) -> dict[str, Any]:
    safe_name = validate_safe_filename(filename)
    pose_path = (POSE_LIBRARY_DIR / safe_name).resolve()
    if pose_path.parent != POSE_LIBRARY_DIR or not pose_path.is_file():
        raise HTTPException(status_code=404, detail="Không tìm thấy ảnh tư thế.")

    orig_path = (POSE_ORIGINALS_DIR / safe_name).resolve()
    if orig_path.parent != POSE_ORIGINALS_DIR:
        raise HTTPException(status_code=400, detail="Đường dẫn bản gốc không hợp lệ.")
    return _perform_magic_restore(
        target_path=pose_path,
        orig_path=orig_path,
        req=req,
        undo_key=safe_name,
        url_base=f"/poses/{safe_name}",
        missing_orig_msg="Ảnh cũ này chưa có bản gốc trong _originals/. Hãy lưu lại ảnh qua Tab 1 để dùng Khôi phục 1-Click.",
    )


@app.post("/api/poses/{filename}/magic-erase")
def api_magic_erase(filename: str, req: MagicClickRequest) -> dict[str, Any]:
    safe_name = validate_safe_filename(filename)
    pose_path = (POSE_LIBRARY_DIR / safe_name).resolve()
    if pose_path.parent != POSE_LIBRARY_DIR or not pose_path.is_file():
        raise HTTPException(status_code=404, detail="Không tìm thấy ảnh tư thế.")
    return _perform_magic_erase(
        target_path=pose_path,
        req=req,
        undo_key=safe_name,
        url_base=f"/poses/{safe_name}",
    )


@app.post("/api/poses/{filename}/undo")
def api_undo_pose(filename: str) -> dict[str, Any]:
    safe_name = validate_safe_filename(filename)
    pose_path = (POSE_LIBRARY_DIR / safe_name).resolve()
    if pose_path.parent != POSE_LIBRARY_DIR or not pose_path.is_file():
        raise HTTPException(status_code=404, detail="Không tìm thấy ảnh tư thế.")

    snap_bytes, remaining = _pop_undo_snapshot(safe_name)
    if snap_bytes is None:
        raise HTTPException(
            status_code=400, detail="Không còn bước nào để hoàn tác cho ảnh này."
        )

    tmp_path = pose_path.with_name(f".{pose_path.name}.{os.getpid()}.tmp")
    tmp_path.write_bytes(snap_bytes)
    os.replace(str(tmp_path), str(pose_path))

    return {
        "ok": True,
        "filename": safe_name,
        "url": f"/poses/{safe_name}?t={int(time.time() * 1000)}",
        "undo_remaining": remaining,
        "message": f"Đã hoàn tác ({remaining} bước còn lại).",
    }


@app.get("/api/prompts")
def api_get_prompts() -> dict[str, Any]:
    return load_prompts_library()


@app.post("/api/prompts/template")
def api_upsert_prompt_template(req: PromptTemplateUpsert) -> dict[str, Any]:
    label = req.label.strip()
    template_text = req.template.strip()
    action_code = sanitize_filename_stem(req.action_code, fallback="")
    if not label or not action_code or not template_text:
        raise HTTPException(
            status_code=400,
            detail="Vui lòng nhập đầy đủ Tên hiển thị, Mã đặt tên file và Nội dung prompt.",
        )

    tid = sanitize_filename_stem(req.id or action_code, fallback=action_code)
    new_entry = {
        "id": tid,
        "label": label,
        "action_code": action_code,
        "template": template_text,
    }

    with _PROMPTS_LOCK:
        lib = (
            json.loads(PROMPTS_LIBRARY_PATH.read_text(encoding="utf-8"))
            if PROMPTS_LIBRARY_PATH.is_file()
            else json.loads(json.dumps(DEFAULT_PROMPTS_LIBRARY))
        )
        templates = list(lib.get("templates") or [])
        replaced = False
        for idx, item in enumerate(templates):
            if str(item.get("id", "")).strip().lower() == tid:
                templates[idx] = new_entry
                replaced = True
                break
        if not replaced:
            templates.append(new_entry)
        lib["templates"] = templates
        saved = save_prompts_library(lib)

    return {"ok": True, "template": new_entry, "library": saved}


@app.delete("/api/prompts/template/{template_id}")
def api_delete_prompt_template(template_id: str) -> dict[str, Any]:
    tid = sanitize_filename_stem(template_id, fallback="")
    if not tid:
        raise HTTPException(status_code=400, detail="Mã template không hợp lệ.")

    with _PROMPTS_LOCK:
        lib = (
            json.loads(PROMPTS_LIBRARY_PATH.read_text(encoding="utf-8"))
            if PROMPTS_LIBRARY_PATH.is_file()
            else json.loads(json.dumps(DEFAULT_PROMPTS_LIBRARY))
        )
        templates = list(lib.get("templates") or [])
        kept = [t for t in templates if str(t.get("id", "")).strip().lower() != tid]
        if len(kept) == len(templates):
            raise HTTPException(status_code=404, detail="Không tìm thấy mẫu prompt để xóa.")
        lib["templates"] = kept
        saved = save_prompts_library(lib)

    return {"ok": True, "deleted": tid, "library": saved}


@app.post("/api/prompts/animal-description")
def api_upsert_animal_description(req: AnimalDescriptionUpsert) -> dict[str, Any]:
    key = sanitize_filename_stem(req.animal_key, fallback="")
    if not key:
        raise HTTPException(status_code=400, detail="Mã con vật không hợp lệ.")
    desc = req.description.strip()

    with _PROMPTS_LOCK:
        lib = (
            json.loads(PROMPTS_LIBRARY_PATH.read_text(encoding="utf-8"))
            if PROMPTS_LIBRARY_PATH.is_file()
            else json.loads(json.dumps(DEFAULT_PROMPTS_LIBRARY))
        )
        descs = dict(lib.get("animal_descriptions") or {})
        if req.delete or not desc:
            descs.pop(key, None)
        else:
            descs[key] = desc
        lib["animal_descriptions"] = descs
        saved = save_prompts_library(lib)

    return {
        "ok": True,
        "animal_key": key,
        "description": saved["animal_descriptions"].get(key, ""),
        "library": saved,
    }


@app.post("/api/export-flow")
def api_export_flow(req: FlowExportRequest) -> dict[str, Any]:
    flow_cfg = CONFIG["flow_export"]
    modes = flow_cfg["modes"]
    if req.mode not in modes:
        raise HTTPException(status_code=400, detail=f"Chế độ không hợp lệ: {req.mode}")

    mode_cfg = modes[req.mode]
    slot_count = int(mode_cfg["count"])
    slot_w = int(mode_cfg["slot_width"])
    slot_h = int(mode_cfg["slot_height"])
    block_size = int(mode_cfg["block_size"])

    canvas_w = int(flow_cfg["width"])
    canvas_h = int(flow_cfg["height"])
    bg_rgb = (
        (255, 255, 255)
        if req.white_bg
        else parse_hex_rgb(flow_cfg.get("background_hex", "#808080"))
    )
    scale_min = float(flow_cfg.get("scale_min", 0.75))
    scale_max = float(flow_cfg.get("scale_max", 1.20))
    off_min = float(flow_cfg.get("offset_y_min", -220))
    off_max = float(flow_cfg.get("offset_y_max", 220))

    raw_action = req.custom_action.strip() if req.custom_action.strip() else req.action
    action_slug = sanitize_filename_stem(raw_action, fallback="idle")

    selected_slots = req.slots[:slot_count]
    if len(selected_slots) < slot_count or any(
        not (s.filename and s.filename.strip()) for s in selected_slots
    ):
        raise HTTPException(
            status_code=400,
            detail=f"Vui lòng chọn đủ {slot_count} ảnh tư thế cho chế độ {req.mode}.",
        )

    # Solid flat background ONLY — never draw dashed lines onto exported PNG
    canvas = Image.new("RGBA", (canvas_w, canvas_h), (*bg_rgb, 255))
    animal_names: list[str] = []
    slot_descs: list[str | None] = []

    for idx, slot in enumerate(selected_slots):
        safe_name = validate_safe_filename(slot.filename.strip())
        pose_path = (POSE_LIBRARY_DIR / safe_name).resolve()
        if pose_path.parent != POSE_LIBRARY_DIR or not pose_path.is_file():
            raise HTTPException(
                status_code=404, detail=f"Không tìm thấy ảnh tư thế: {safe_name}"
            )

        animal_names.append(extract_animal_name(safe_name, action_slug))
        slot_descs.append(slot.description)
        scale = max(scale_min, min(scale_max, float(slot.scale)))
        offset_y = max(off_min, min(off_max, float(slot.offset_y)))

        with Image.open(pose_path) as im:
            pose_rgba = im.convert("RGBA")

        target_size = max(1, int(round(block_size * scale)))
        resized = pose_rgba.resize((target_size, target_size), Image.Resampling.LANCZOS)

        slot_x0 = idx * slot_w
        slot_x1 = slot_x0 + slot_w
        slot_cx = slot_x0 + slot_w / 2.0
        slot_cy = slot_h / 2.0 + offset_y

        paste_x = int(round(slot_cx - target_size / 2.0))
        paste_y = int(round(slot_cy - target_size / 2.0))

        # Clip horizontally to each slot so animals never bleed into neighboring slots
        crop_left = max(0, slot_x0 - paste_x)
        crop_top = max(0, -paste_y)
        crop_right = min(target_size, slot_x1 - paste_x)
        crop_bottom = min(target_size, canvas_h - paste_y)

        if crop_right > crop_left and crop_bottom > crop_top:
            clipped = resized.crop((crop_left, crop_top, crop_right, crop_bottom))
            dst_x = paste_x + crop_left
            dst_y = paste_y + crop_top
            canvas.alpha_composite(clipped, dest=(dst_x, dst_y))

    names_part = "_".join(animal_names)
    out_filename = f"{slot_count}slot__{names_part}__{action_slug}.png"
    out_path = FLOW_INPUTS_DIR / out_filename
    canvas.convert("RGB").save(out_path, format="PNG", optimize=True)

    prompts_lib = load_prompts_library()
    matched_tpl = None
    if req.template_id:
        tid = sanitize_filename_stem(req.template_id, fallback="")
        matched_tpl = next(
            (t for t in prompts_lib["templates"] if t.get("id") == tid), None
        )
    if matched_tpl is None and not req.custom_action.strip():
        matched_tpl = next(
            (
                t
                for t in prompts_lib["templates"]
                if t.get("action_code") == action_slug or t.get("id") == action_slug
            ),
            None,
        )

    if matched_tpl is not None:
        prompt = render_prompt_template(
            template_text=str(matched_tpl["template"]),
            slot_count=slot_count,
            animal_names=animal_names,
            animal_descriptions=prompts_lib["animal_descriptions"],
            slot_descriptions=slot_descs,
            white_bg=req.white_bg,
        )
    else:
        prompt = generate_flow_prompt(
            mode=req.mode,
            animal_names=animal_names,
            action_slug=action_slug,
            custom_action=req.custom_action,
        )

    return {
        "filename": out_filename,
        "path": str(out_path),
        "url": f"/flow-inputs/{out_filename}?t={int(time.time() * 1000)}",
        "width": canvas_w,
        "height": canvas_h,
        "prompt": prompt,
    }


@app.get("/flow-inputs/{filename}")
def api_get_flow_input(filename: str) -> FileResponse:
    safe_name = validate_safe_filename(filename)
    target = (FLOW_INPUTS_DIR / safe_name).resolve()
    if target.parent != FLOW_INPUTS_DIR or not target.is_file():
        raise HTTPException(status_code=404, detail="Không tìm thấy ảnh Flow input.")
    return FileResponse(target, media_type="image/png")


@app.post("/api/open-flow-folder")
def api_open_flow_folder() -> JSONResponse:
    FLOW_INPUTS_DIR.mkdir(parents=True, exist_ok=True)
    try:
        if os.name == "nt":
            os.startfile(str(FLOW_INPUTS_DIR))  # type: ignore[attr-defined]
        elif sys.platform == "darwin":
            subprocess.Popen(["open", str(FLOW_INPUTS_DIR)])
        else:
            subprocess.Popen(["xdg-open", str(FLOW_INPUTS_DIR)])
        return JSONResponse(
            {"opened": True, "path": str(FLOW_INPUTS_DIR)}
        )
    except Exception as exc:
        return JSONResponse(
            status_code=500,
            content={"opened": False, "path": str(FLOW_INPUTS_DIR), "detail": str(exc)},
        )


# ---------------------------------------------------------------------------
# Tab 4: Duyệt & Sửa Frame Video (_staging_data/)
# ---------------------------------------------------------------------------
def _natural_sort_key(path: Path) -> tuple[int, str]:
    m = re.search(r"(\d+)$", path.stem)
    return (int(m.group(1)) if m else 0, path.name)


def _resolve_staging_asset_dir(asset_key: str) -> Path:
    safe_key = validate_safe_filename(asset_key)
    stage_dir = (STAGING_DATA_DIR / safe_key).resolve()
    if stage_dir.parent != STAGING_DATA_DIR or not stage_dir.is_dir():
        raise HTTPException(
            status_code=404, detail=f"Không tìm thấy dữ liệu staging cho '{safe_key}'."
        )
    return stage_dir


def _resolve_staging_frame_pair(
    stage_dir: Path, frame_idx: int
) -> tuple[Path, Path, int]:
    all_dir = stage_dir / "all_frames"
    raw_dir = stage_dir / "raw_frames"
    all_paths = sorted(all_dir.glob("frame_*.png"), key=_natural_sort_key)
    if not all_paths:
        raise HTTPException(
            status_code=404, detail="Không có frame nào trong all_frames/."
        )
    if frame_idx < 1 or frame_idx > len(all_paths):
        raise HTTPException(
            status_code=400,
            detail=f"Số thứ tự frame #{frame_idx} nằm ngoài phạm vi 1..{len(all_paths)}.",
        )
    target_all = all_paths[frame_idx - 1]
    target_raw = raw_dir / target_all.name
    return target_all, target_raw, len(all_paths)


def _apply_staging_meta_patch(stage_dir: Path, patch: StagingMetaUpdate | None) -> dict[str, Any]:
    meta_path = stage_dir / "meta.json"
    if not meta_path.is_file():
        raise HTTPException(status_code=404, detail="Không tìm thấy meta.json.")
    meta = json.loads(meta_path.read_text(encoding="utf-8"))
    if patch is None:
        return meta

    total = max(1, int(meta.get("totalFrames", 1)))
    if patch.selected_start is not None:
        meta["selectedStart"] = max(1, min(total, int(patch.selected_start)))
    if patch.selected_end is not None:
        s_val = int(meta.get("selectedStart", 1))
        meta["selectedEnd"] = max(s_val, min(total, int(patch.selected_end)))
    elif int(meta.get("selectedEnd", total)) < int(meta.get("selectedStart", 1)):
        meta["selectedEnd"] = int(meta.get("selectedStart", 1))

    if patch.dropped_frames is not None:
        meta["droppedFrames"] = sorted(
            {int(x) for x in patch.dropped_frames if 1 <= int(x) <= total}
        )
    if patch.fps is not None:
        meta["fps"] = int(patch.fps)
    if patch.stabilize_mode is not None and patch.stabilize_mode in {"foot_lock", "raw_anchor"}:
        meta["stabilizeMode"] = patch.stabilize_mode
    if patch.frame_offsets is not None:
        clean_off: dict[str, dict[str, int]] = {}
        for k, v in patch.frame_offsets.items():
            if not isinstance(v, dict):
                continue
            dx = int(v.get("dx", 0))
            dy = int(v.get("dy", 0))
            if dx != 0 or dy != 0:
                clean_off[str(k)] = {"dx": dx, "dy": dy}
        meta["frameOffsets"] = clean_off

    tmp_path = meta_path.with_name(f".meta.{os.getpid()}.tmp")
    tmp_path.write_text(
        json.dumps(meta, ensure_ascii=False, indent=2), encoding="utf-8"
    )
    os.replace(str(tmp_path), str(meta_path))
    return meta


@app.get("/api/staging/assets")
def api_list_staging_assets() -> dict[str, Any]:
    assets: list[dict[str, Any]] = []
    if not STAGING_DATA_DIR.is_dir():
        return {"assets": assets}

    candidates = [
        d
        for d in STAGING_DATA_DIR.iterdir()
        if d.is_dir() and (d / "meta.json").is_file() and (d / "all_frames").is_dir()
    ]
    candidates.sort(key=lambda d: (d / "meta.json").stat().st_mtime, reverse=True)

    for stage_dir in candidates:
        try:
            meta = json.loads((stage_dir / "meta.json").read_text(encoding="utf-8"))
            assets.append(
                {
                    "asset_key": meta.get("assetKey", stage_dir.name),
                    "animal_id": meta.get("animalId", ""),
                    "state": meta.get("state", ""),
                    "total_frames": int(meta.get("totalFrames", 0)),
                    "selected_start": int(meta.get("selectedStart", 1)),
                    "selected_end": int(meta.get("selectedEnd", 1)),
                    "dropped_frames": list(meta.get("droppedFrames") or []),
                    "suspect_frames": list(meta.get("suspectFrames") or []),
                    "fps": int(meta.get("fps", 10)),
                    "stabilize_mode": str(meta.get("stabilizeMode", "foot_lock")),
                }
            )
        except Exception:
            continue
    return {"assets": assets}


@app.get("/api/staging/{asset_key}")
def api_get_staging_asset(asset_key: str) -> dict[str, Any]:
    stage_dir = _resolve_staging_asset_dir(asset_key)
    meta_path = stage_dir / "meta.json"
    if not meta_path.is_file():
        raise HTTPException(status_code=404, detail="Không tìm thấy meta.json.")
    meta = json.loads(meta_path.read_text(encoding="utf-8"))

    all_paths = sorted((stage_dir / "all_frames").glob("frame_*.png"), key=_natural_sort_key)
    suspects = {int(x) for x in (meta.get("suspectFrames") or [])}
    frames_info = []
    for idx_1b, fp in enumerate(all_paths, start=1):
        mtime_ms = int(fp.stat().st_mtime * 1000)
        raw_fp = stage_dir / "raw_frames" / fp.name
        undo_key = f"staging::{stage_dir.name}::{idx_1b}"
        frames_info.append(
            {
                "index": idx_1b,
                "filename": fp.name,
                "url": f"/staging-file/{stage_dir.name}/all_frames/{fp.name}?t={mtime_ms}",
                "raw_url": (
                    f"/staging-file/{stage_dir.name}/raw_frames/{fp.name}?t={mtime_ms}"
                    if raw_fp.is_file()
                    else None
                ),
                "is_suspect": idx_1b in suspects,
                "undo_count": _undo_count(undo_key),
            }
        )

    return {
        "meta": meta,
        "frames": frames_info,
    }


@app.get("/staging-file/{asset_key}/{folder}/{filename}")
def api_get_staging_file(asset_key: str, folder: str, filename: str) -> FileResponse:
    if folder not in {"all_frames", "raw_frames"}:
        raise HTTPException(status_code=400, detail="Thư mục staging không hợp lệ.")
    stage_dir = _resolve_staging_asset_dir(asset_key)
    safe_fn = validate_safe_filename(filename)
    target = (stage_dir / folder / safe_fn).resolve()
    expected_parent = (stage_dir / folder).resolve()
    if target.parent != expected_parent or not target.is_file():
        raise HTTPException(status_code=404, detail="Không tìm thấy file frame.")
    return FileResponse(target, media_type="image/png")


@app.post("/api/staging/{asset_key}/update-meta")
def api_update_staging_meta(asset_key: str, patch: StagingMetaUpdate) -> dict[str, Any]:
    stage_dir = _resolve_staging_asset_dir(asset_key)
    meta = _apply_staging_meta_patch(stage_dir, patch)
    return {"ok": True, "meta": meta}


@app.post("/api/staging/{asset_key}/frame/{frame_idx}/refill-floodfill")
def api_staging_refill_floodfill(
    asset_key: str, frame_idx: int, req: RefillFloodFillRequest
) -> dict[str, Any]:
    stage_dir = _resolve_staging_asset_dir(asset_key)
    target_all, target_raw, _ = _resolve_staging_frame_pair(stage_dir, frame_idx)
    if not target_raw.is_file():
        raise HTTPException(
            status_code=400, detail="Không tìm thấy bản gốc raw_frames cho frame này."
        )

    undo_key = f"staging::{stage_dir.name}::{frame_idx}"
    undo_remaining = _push_undo_snapshot(undo_key, target_all.read_bytes())

    with Image.open(target_raw) as im_raw:
        raw_rgba = im_raw.convert("RGBA")
    refilled = remove_bg_floodfill_edge(
        raw_rgba,
        tolerance=req.tolerance,
        anti_alias_edge=req.anti_alias_edge,
    )
    arr = np.array(refilled, dtype=np.uint8)
    _atomic_save_rgba(arr, target_all)

    return {
        "ok": True,
        "frame_idx": frame_idx,
        "url": f"/staging-file/{stage_dir.name}/all_frames/{target_all.name}?t={int(time.time() * 1000)}",
        "undo_remaining": undo_remaining,
        "message": f"Đã tách lại frame #{frame_idx} bằng Viền đen (Tolerance={req.tolerance}).",
    }


@app.post("/api/staging/{asset_key}/frame/{frame_idx}/magic-erase")
def api_staging_magic_erase(
    asset_key: str, frame_idx: int, req: MagicClickRequest
) -> dict[str, Any]:
    stage_dir = _resolve_staging_asset_dir(asset_key)
    target_all, _, _ = _resolve_staging_frame_pair(stage_dir, frame_idx)
    undo_key = f"staging::{stage_dir.name}::{frame_idx}"
    res = _perform_magic_erase(
        target_path=target_all,
        req=req,
        undo_key=undo_key,
        url_base=f"/staging-file/{stage_dir.name}/all_frames/{target_all.name}",
    )
    res["frame_idx"] = frame_idx
    return res


@app.post("/api/staging/{asset_key}/frame/{frame_idx}/magic-restore")
def api_staging_magic_restore(
    asset_key: str, frame_idx: int, req: MagicClickRequest
) -> dict[str, Any]:
    stage_dir = _resolve_staging_asset_dir(asset_key)
    target_all, target_raw, _ = _resolve_staging_frame_pair(stage_dir, frame_idx)
    undo_key = f"staging::{stage_dir.name}::{frame_idx}"
    res = _perform_magic_restore(
        target_path=target_all,
        orig_path=target_raw,
        req=req,
        undo_key=undo_key,
        url_base=f"/staging-file/{stage_dir.name}/all_frames/{target_all.name}",
        missing_orig_msg="Không tìm thấy bản gốc raw_frames cho frame này.",
    )
    res["frame_idx"] = frame_idx
    return res


@app.post("/api/staging/{asset_key}/frame/{frame_idx}/undo")
def api_staging_frame_undo(asset_key: str, frame_idx: int) -> dict[str, Any]:
    stage_dir = _resolve_staging_asset_dir(asset_key)
    target_all, _, _ = _resolve_staging_frame_pair(stage_dir, frame_idx)
    undo_key = f"staging::{stage_dir.name}::{frame_idx}"
    snap_bytes, remaining = _pop_undo_snapshot(undo_key)
    if snap_bytes is None:
        raise HTTPException(
            status_code=400, detail=f"Không còn bước hoàn tác cho frame #{frame_idx}."
        )

    tmp_path = target_all.with_name(f".{target_all.name}.{os.getpid()}.tmp")
    tmp_path.write_bytes(snap_bytes)
    os.replace(str(tmp_path), str(target_all))

    return {
        "ok": True,
        "frame_idx": frame_idx,
        "url": f"/staging-file/{stage_dir.name}/all_frames/{target_all.name}?t={int(time.time() * 1000)}",
        "undo_remaining": remaining,
        "message": f"Đã hoàn tác frame #{frame_idx} ({remaining} bước còn lại).",
    }


def _resolve_pending_review_dir(cfg: dict[str, Any]) -> Path:
    from pipeline_common import resolve_drive_paths

    try:
        paths = resolve_drive_paths(cfg)
        paths["pending_review"].mkdir(parents=True, exist_ok=True)
        return paths["pending_review"]
    except Exception:
        fallback = BASE_DIR / "04_Cho_Duyet"
        fallback.mkdir(parents=True, exist_ok=True)
        return fallback


@app.post("/api/staging/{asset_key}/rebuild-preview")
def api_staging_rebuild_preview(
    asset_key: str, patch: StagingMetaUpdate | None = None
) -> dict[str, Any]:
    from pipeline_common import resolve_project_path
    from process_batch import rebuild_asset_outputs

    stage_dir = _resolve_staging_asset_dir(asset_key)
    if patch is not None:
        _apply_staging_meta_patch(stage_dir, patch)

    cfg = load_config()
    pending_dir = _resolve_pending_review_dir(cfg)
    grass_raw = cfg.get("paths", {}).get("grass_bg_image", "")
    grass_path = resolve_project_path(grass_raw) if grass_raw else None

    result = rebuild_asset_outputs(
        stage_dir=stage_dir,
        cfg=cfg,
        pending_review_dir=pending_dir,
        grass_bg_path=grass_path,
    )
    return {
        "ok": True,
        "result": result,
        "message": f"Đã xuất lại GIF ({result['frame_count']} frames) & PNG Soi Viền!",
    }


@app.post("/api/staging/{asset_key}/publish")
def api_staging_publish_to_game(
    asset_key: str, patch: StagingMetaUpdate | None = None
) -> dict[str, Any]:
    from pipeline_common import resolve_project_path
    from process_batch import rebuild_asset_outputs
    from publish_to_game import publish_staging_asset_direct

    stage_dir = _resolve_staging_asset_dir(asset_key)
    if patch is not None:
        _apply_staging_meta_patch(stage_dir, patch)

    cfg = load_config()
    pending_dir = _resolve_pending_review_dir(cfg)
    grass_raw = cfg.get("paths", {}).get("grass_bg_image", "")
    grass_path = resolve_project_path(grass_raw) if grass_raw else None

    rebuild_asset_outputs(
        stage_dir=stage_dir,
        cfg=cfg,
        pending_review_dir=pending_dir,
        grass_bg_path=grass_path,
    )
    pub_res = publish_staging_asset_direct(asset_key=stage_dir.name, cfg=cfg)
    return {
        "ok": True,
        "result": pub_res,
        "message": (
            f"Đã nạp thẳng '{pub_res['animal_id']}.{pub_res['state']}' "
            f"({pub_res['frame_count']} frames, {round(pub_res['png_bytes'] / 1024.0, 1)}KB) vào game & animals_manifest.json!"
        ),
    }


def _open_browser_when_ready(host: str, port: int) -> None:
    url = f"http://{host}:{port}"
    for _ in range(40):
        try:
            with socket.create_connection((host, port), timeout=0.25):
                break
        except OSError:
            time.sleep(0.25)
    webbrowser.open(url)


def main() -> None:
    parser = argparse.ArgumentParser(
        description="Cây Tri Thức — Mini-App Bước 1 chuẩn hóa ảnh đầu vào."
    )
    parser.add_argument("--host", default=CONFIG["server"].get("host", "127.0.0.1"))
    parser.add_argument(
        "--port", type=int, default=int(CONFIG["server"].get("port", 8765))
    )
    parser.add_argument(
        "--open-browser",
        action="store_true",
        help="Tự động mở trình duyệt khi server sẵn sàng.",
    )
    args = parser.parse_args()

    if args.open_browser:
        threading.Thread(
            target=_open_browser_when_ready,
            args=(args.host, args.port),
            daemon=True,
        ).start()

    import uvicorn

    uvicorn.run(app, host=args.host, port=args.port, log_level="info")


if __name__ == "__main__":
    main()
