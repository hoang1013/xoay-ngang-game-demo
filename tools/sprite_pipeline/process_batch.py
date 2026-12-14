"""
Bước 2 -> Bước 3 -> Bước 4 (v2):
- Trích xuất dư pool frame từ video cột bằng FFmpeg (bỏ frame 0 khởi động).
- Tách nền Lai (Hybrid Keying): Flood-Fill từ mép theo màu nền thực tế + rembg (isnet-anime)
  + vá lỗ nhỏ bên trong (bảo vệ mắt trắng) + lọc đốm nhiễu rời + gắn cờ frame nghi ngờ lỗi.
- Khóa neo chống nhảy lên xuống (Scale cố định + Ground-Line Lock y=90% + Torso-Center Lock x=50%).
- Thuật toán Auto-Loop Finder tìm vòng lặp mượt riêng cho từng con vật.
- Xuất GIF duyệt sắc nét 384x384 (không dither) vào 04_Cho_Duyet/ và PNG Soi Viền vào 04_Cho_Duyet/_soi_vien/.
"""

from __future__ import annotations

import argparse
import json
import re
import shutil
import subprocess
import time
import traceback
from dataclasses import dataclass
from pathlib import Path
from typing import Any

import cv2
import numpy as np
from PIL import Image, ImageDraw, ImageFont

from pipeline_common import (
    ensure_drive_folders,
    get_rembg_session,
    load_config,
    resolve_drive_paths,
    resolve_ffmpeg_exe,
    safe_move_file,
    sanitize_slug,
    setup_logger,
    split_asset_key,
)


@dataclass
class SlotTask:
    slot_index: int
    animal_id: str
    state: str
    asset_key: str


def _split_animal_names(names_block: str, slot_count: int) -> list[str]:
    tokens = [t for t in names_block.split("_") if t]
    if not tokens:
        return [f"animal{i + 1}" for i in range(slot_count)]
    if slot_count == 1:
        return ["_".join(tokens)]
    if len(tokens) == slot_count:
        return tokens
    if len(tokens) < slot_count:
        padded = tokens + [f"animal{i + 1}" for i in range(len(tokens), slot_count)]
        return padded[:slot_count]

    if slot_count == 2 and len(tokens) == 4:
        return ["_".join(tokens[:2]), "_".join(tokens[2:])]

    result: list[str] = []
    first_len = len(tokens) - (slot_count - 1)
    result.append("_".join(tokens[:first_len]))
    for t in tokens[first_len:]:
        result.append(t)
    return result


def parse_video_filename(filename: str) -> tuple[int, list[SlotTask]]:
    """
    Hỗ trợ 3 quy ước đặt tên file .mp4:
    1) `<N>slot__<ten1>_<ten2>...__<hanhDong>.mp4` hoặc `<N>slot__<ten1>__<ten2>...__<hanhDong>.mp4`
    2) `<ten1>_<hanhDong1>__<ten2>_<hanhDong2>.mp4`
    3) Tên tự do -> mặc định 1slot
    """
    stem = Path(filename).stem.strip()
    parts = [p.strip() for p in stem.split("__") if p.strip()]
    if len(parts) >= 3:
        m_head = re.fullmatch(r"(\d+)slot", parts[0], flags=re.IGNORECASE)
        if m_head:
            slot_count = max(1, min(6, int(m_head.group(1))))
            action = sanitize_slug(parts[-1], fallback="idle")
            mid = parts[1:-1]
            if len(mid) == slot_count:
                animal_names = [
                    sanitize_slug(x, fallback=f"animal{i + 1}")
                    for i, x in enumerate(mid)
                ]
            else:
                names_block = sanitize_slug("_".join(mid), fallback="animal")
                animal_names = _split_animal_names(names_block, slot_count)
            tasks = []
            for idx, raw_name in enumerate(animal_names):
                animal_id = sanitize_slug(raw_name, fallback=f"animal{idx + 1}")
                tasks.append(
                    SlotTask(
                        slot_index=idx,
                        animal_id=animal_id,
                        state=action,
                        asset_key=f"{animal_id}_{action}",
                    )
                )
            return slot_count, tasks

    if "__" in stem:
        segments = [seg for seg in stem.split("__") if seg.strip()]
        if segments:
            tasks = []
            for idx, seg in enumerate(segments):
                animal_id, state = split_asset_key(seg)
                tasks.append(
                    SlotTask(
                        slot_index=idx,
                        animal_id=animal_id,
                        state=state,
                        asset_key=f"{animal_id}_{state}",
                    )
                )
            return len(tasks), tasks

    animal_id, state = split_asset_key(stem)
    return 1, [
        SlotTask(
            slot_index=0,
            animal_id=animal_id,
            state=state,
            asset_key=sanitize_slug(stem, fallback=f"{animal_id}_{state}"),
        )
    ]


def get_video_dimensions(video_path: Path) -> tuple[int, int]:
    cap = cv2.VideoCapture(str(video_path))
    if not cap.isOpened():
        raise RuntimeError(f"Không mở được file video bằng OpenCV: {video_path}")
    try:
        w = int(cap.get(cv2.CAP_PROP_FRAME_WIDTH))
        h = int(cap.get(cv2.CAP_PROP_FRAME_HEIGHT))
    finally:
        cap.release()
    if w <= 0 or h <= 0:
        raise RuntimeError(f"Kích thước video không hợp lệ ({w}x{h}): {video_path}")
    return w, h


def extract_column_frames_ffmpeg(
    video_path: Path,
    ffmpeg_exe: str,
    slot_index: int,
    slot_count: int,
    video_w: int,
    video_h: int,
    raw_frames_dir: Path,
    extract_fps: int,
    pool_frames: int,
    margin_crop_px: int,
) -> list[Path]:
    if raw_frames_dir.exists():
        shutil.rmtree(raw_frames_dir, ignore_errors=True)
    raw_frames_dir.mkdir(parents=True, exist_ok=True)

    col_w = video_w // slot_count
    safe_margin = max(0, min(margin_crop_px, max(0, (col_w - 32) // 2)))
    crop_x = slot_index * col_w + safe_margin
    crop_w = max(16, col_w - 2 * safe_margin)
    crop_h = video_h

    out_pattern = str(raw_frames_dir / "raw_%04d.png")
    vf = f"crop={crop_w}:{crop_h}:{crop_x}:0,fps={extract_fps}"
    cmd = [
        ffmpeg_exe,
        "-y",
        "-hide_banner",
        "-loglevel",
        "error",
        "-i",
        str(video_path),
        "-vf",
        vf,
        out_pattern,
    ]
    proc = subprocess.run(cmd, capture_output=True, text=True, check=False)
    if proc.returncode != 0:
        raise RuntimeError(
            f"FFmpeg thất bại (code={proc.returncode}): {proc.stderr.strip()}"
        )

    all_frames = sorted(raw_frames_dir.glob("raw_*.png"))
    if not all_frames:
        raise RuntimeError(f"FFmpeg không tách được frame nào từ {video_path.name}")

    # Bỏ qua frame 0 đầu tiên nếu video có >1 frame để tránh mờ/lỗi khởi động
    candidates = all_frames[1:] if len(all_frames) > 1 else all_frames
    return candidates[: max(1, int(pool_frames))]


def _estimate_border_bg_rgb(arr_rgba: np.ndarray, border_px: int = 8) -> np.ndarray:
    h, w = arr_rgba.shape[:2]
    b = max(2, min(border_px, min(h, w) // 8))
    rgb = arr_rgba[:, :, :3]
    strips = [
        rgb[:b, :, :].reshape(-1, 3),
        rgb[-b:, :, :].reshape(-1, 3),
        rgb[:, :b, :].reshape(-1, 3),
        rgb[:, -b:, :].reshape(-1, 3),
    ]
    all_border = np.concatenate(strips, axis=0)
    return np.median(all_border, axis=0).astype(np.float32)


def _compute_border_floodfill_mask(
    arr_rgba: np.ndarray,
    bg_rgb: np.ndarray,
    tolerance: int = 28,
) -> np.ndarray:
    h, w = arr_rgba.shape[:2]
    tol = max(5, min(60, int(tolerance)))
    rgb_bgr = np.ascontiguousarray(arr_rgba[:, :, :3][:, :, ::-1], dtype=np.uint8)
    dist = np.linalg.norm(arr_rgba[:, :, :3].astype(np.float32) - bg_rgb, axis=2)
    seed_thresh = max(18.0, tol * 1.35)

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
        if dist[by, bx] <= seed_thresh:
            cv2.floodFill(
                rgb_bgr,
                ff_mask,
                (bx, by),
                (0, 0, 0),
                loDiff=(tol, tol, tol),
                upDiff=(tol, tol, tol),
                flags=flags,
            )

    return ff_mask[1:-1, 1:-1] == 255


def restore_small_interior_holes(
    raw_rgba: Image.Image,
    cutout_rgba: Image.Image,
    max_hole_area_ratio: float = 0.04,
    fg_alpha_threshold: int = 110,
) -> Image.Image:
    """
    Tìm các vùng lỗ trong suốt nhỏ (< max_hole_area_ratio diện tích nhân vật)
    nằm khép kín hoàn toàn bên trong đường bao nhân vật và khôi phục RGB + alpha=255
    từ frame video gốc (giúp bảo vệ mắt trắng, răng, đốm trắng bên trong thân).
    """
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


def _remove_small_disconnected_specks(
    alpha_mask: np.ndarray,
    fg_threshold: int,
    small_speck_ratio: float = 0.015,
) -> np.ndarray:
    binary = (alpha_mask >= fg_threshold).astype(np.uint8) * 255
    num_labels, labels, stats, _ = cv2.connectedComponentsWithStats(
        binary, connectivity=8
    )
    if num_labels <= 2:
        return alpha_mask

    areas = [int(stats[i, cv2.CC_STAT_AREA]) for i in range(1, num_labels)]
    main_area = max(areas) if areas else 0
    if main_area <= 0:
        return alpha_mask

    min_keep = max(24, int(round(main_area * float(small_speck_ratio))))
    out_alpha = alpha_mask.copy()
    for idx in range(1, num_labels):
        if int(stats[idx, cv2.CC_STAT_AREA]) < min_keep:
            out_alpha[labels == idx] = 0
    return out_alpha


def apply_hard_opaque_interior_lock(
    raw_arr: np.ndarray,
    cut_arr: np.ndarray,
    border_bg_mask: np.ndarray,
    bg_rgb: np.ndarray,
    alpha_threshold: int = 110,
    hybrid_bg_tolerance: int = 28,
    erode_alpha_px: int = 1,
) -> np.ndarray:
    """
    Khóa độ đục 100% phần thân & giữ nguyên RGB gốc (Hard-Opaque Interior Lock):
    - Bước A: Bảo vệ chống thủng mảng xám/đổ bóng nằm bên trong ~border_bg_mask
      (chỉ giữ trong suốt nếu màu gốc thực sự khớp màu nền <= min(hybrid_bg_tolerance, 20)).
    - Bước B: Tách phần thân bên trong (interior_mask, lùi 1px bằng erode 3x3) và vành 1px ngoài (rim_mask).
    - Bước C: Ép cứng alpha=255 & chép nguyên bản RGB gốc cho toàn bộ interior_mask;
      giữ alpha mượt/defringe nhẹ chỉ trên vành 1px rim_mask; ngoài fg_binary ép alpha=0.
    """
    cut_alpha = cut_arr[:, :, 3]
    fg_binary = cut_alpha >= int(alpha_threshold)
    if not np.any(fg_binary):
        return np.zeros_like(raw_arr, dtype=np.uint8)

    bg_match_tol = float(min(int(hybrid_bg_tolerance), 20))
    bg_vec = np.asarray(bg_rgb, dtype=np.float32).reshape(1, 3)

    # Bước A: Kiểm tra các vùng trong suốt nằm bên trong ~border_bg_mask
    enclosed_transparent = (~border_bg_mask) & (~fg_binary)
    if np.any(enclosed_transparent):
        num_labels, labels, stats, _ = cv2.connectedComponentsWithStats(
            enclosed_transparent.astype(np.uint8), connectivity=4
        )
        raw_rgb_f = raw_arr[:, :, :3].astype(np.float32)
        for idx in range(1, num_labels):
            if int(stats[idx, cv2.CC_STAT_AREA]) <= 0:
                continue
            region_mask = labels == idx
            region_rgb = raw_rgb_f[region_mask]
            if region_rgb.size == 0:
                continue
            mean_dist = float(np.mean(np.linalg.norm(region_rgb - bg_vec, axis=1)))
            if mean_dist > bg_match_tol:
                fg_binary[region_mask] = True

    # Bước B: Tách interior_mask (lùi vào 1px) và rim_mask (vành 1px ngoài cùng)
    kernel3 = np.ones((3, 3), dtype=np.uint8)
    interior_mask = cv2.erode(
        fg_binary.astype(np.uint8), kernel3, iterations=1
    ).astype(bool)
    rim_mask = fg_binary & (~interior_mask)

    # Bước C: Đóng gói output RGBA
    out = np.zeros_like(raw_arr, dtype=np.uint8)

    # Toàn bộ phần thân bên trong: alpha=255 cứng & giữ nguyên 100% RGB từ ảnh gốc
    if np.any(interior_mask):
        out[interior_mask, :3] = raw_arr[interior_mask, :3]
        out[interior_mask, 3] = 255

    # Phần vành 1px ngoài cùng: giữ alpha mượt / defringe nhẹ chỉ trên rim_mask
    if np.any(rim_mask):
        rim_orig_fg = rim_mask & (cut_alpha >= int(alpha_threshold))
        rim_promoted = rim_mask & (~rim_orig_fg)

        if np.any(rim_orig_fg):
            rim_alpha = cut_alpha[rim_orig_fg].copy()
            rim_rgb = cut_arr[rim_orig_fg, :3].copy()
            raw_rim_rgb = raw_arr[rim_orig_fg, :3]

            # Với các pixel vành gần đục hoàn toàn, ưu tiên giữ RGB gốc
            near_solid = rim_alpha >= 240
            if np.any(near_solid):
                rim_rgb[near_solid] = raw_rim_rgb[near_solid]

            if erode_alpha_px > 0:
                rim_dist = np.linalg.norm(
                    raw_rim_rgb.astype(np.float32) - bg_vec, axis=1
                )
                bg_halo = (rim_dist <= bg_match_tol) & (rim_alpha < 240)
                if np.any(bg_halo):
                    rim_alpha[bg_halo & (rim_alpha < 180)] = 0
                    mid_halo = bg_halo & (rim_alpha >= 180)
                    if np.any(mid_halo):
                        rim_alpha[mid_halo] = (rim_alpha[mid_halo] // 2).astype(np.uint8)

            zero_rim = rim_alpha == 0
            if np.any(zero_rim):
                rim_rgb[zero_rim] = 0

            out[rim_orig_fg, :3] = rim_rgb
            out[rim_orig_fg, 3] = rim_alpha

        if np.any(rim_promoted):
            out[rim_promoted, :3] = raw_arr[rim_promoted, :3]
            out[rim_promoted, 3] = 255

    return out


def hybrid_remove_bg_and_clean(
    frame_path: Path,
    rembg_session: Any | None,
    erode_alpha_px: int,
    alpha_threshold: int,
    hybrid_bg_tolerance: int = 28,
    use_rembg: bool = True,
    restore_small_holes: bool = True,
    max_hole_area_ratio: float = 0.04,
    small_speck_ratio: float = 0.015,
) -> tuple[Image.Image, Image.Image, dict[str, Any]]:
    """
    Tách nền Lai (Hybrid Keying):
    1. Lấy mẫu màu nền 4 mép (8px) + Flood-Fill từ mép ngoài để xác định chắc chắn nền phẳng.
    2. Chạy rembg (isnet-anime) và ép vùng flood-fill nền về alpha=0.
    3. Vá lỗ nhỏ bên trong (< 4% diện tích) để bảo vệ mắt trắng/sừng/răng.
    4. Xóa đốm nhiễu rời rạc (< 1.5% diện tích thân chính) + erode viền + alpha_threshold.
    """
    with Image.open(frame_path) as im:
        raw_rgba = im.convert("RGBA")

    raw_arr = np.array(raw_rgba, dtype=np.uint8)
    bg_rgb = _estimate_border_bg_rgb(raw_arr, border_px=8)
    border_bg_mask = _compute_border_floodfill_mask(
        raw_arr, bg_rgb=bg_rgb, tolerance=hybrid_bg_tolerance
    )

    if use_rembg and rembg_session is not None:
        import io
        import rembg

        cutout = rembg.remove(raw_rgba, session=rembg_session)
        if not isinstance(cutout, Image.Image):
            cutout = Image.open(io.BytesIO(cutout))
        cut_arr = np.array(cutout.convert("RGBA"), dtype=np.uint8)
        # Lớp Hybrid: cắt sạch mọi mảng nền ngoài liên thông mà rembg hay bỏ sót
        cut_arr[border_bg_mask, 3] = 0
        cutout_hybrid = Image.fromarray(cut_arr, mode="RGBA")
    else:
        cut_arr = raw_arr.copy()
        cut_arr[:, :, 3] = np.where(border_bg_mask, 0, 255).astype(np.uint8)
        cutout_hybrid = Image.fromarray(cut_arr, mode="RGBA")

    if restore_small_holes:
        cutout_hybrid = restore_small_interior_holes(
            raw_rgba=raw_rgba,
            cutout_rgba=cutout_hybrid,
            max_hole_area_ratio=max_hole_area_ratio,
            fg_alpha_threshold=alpha_threshold,
        )

    arr = np.array(cutout_hybrid, dtype=np.uint8)
    alpha = arr[:, :, 3]
    alpha = _remove_small_disconnected_specks(
        alpha, fg_threshold=alpha_threshold, small_speck_ratio=small_speck_ratio
    )
    arr[:, :, 3] = alpha

    arr = apply_hard_opaque_interior_lock(
        raw_arr=raw_arr,
        cut_arr=arr,
        border_bg_mask=border_bg_mask,
        bg_rgb=bg_rgb,
        alpha_threshold=alpha_threshold,
        hybrid_bg_tolerance=hybrid_bg_tolerance,
        erode_alpha_px=erode_alpha_px,
    )
    alpha = arr[:, :, 3]

    fg = alpha >= alpha_threshold
    fg_area = int(fg.sum())
    h, w = fg.shape
    strip = 3
    border_fg = (
        int(fg[:strip, :].sum())
        + int(fg[:, :strip].sum())
        + int(fg[:, -strip:].sum())
    )
    border_total = strip * w + 2 * strip * h
    edge_touch_ratio = border_fg / float(max(1, border_total))

    metrics = {
        "fg_area": fg_area,
        "edge_touch_ratio": edge_touch_ratio,
        "bg_rgb": [int(round(v)) for v in bg_rgb],
    }
    return Image.fromarray(arr, mode="RGBA"), raw_rgba, metrics


def detect_suspect_frames(
    frame_metrics: list[dict[str, Any]],
    area_deviation_threshold: float = 0.18,
) -> list[int]:
    areas = [m["fg_area"] for m in frame_metrics if m["fg_area"] > 0]
    if not areas:
        return list(range(1, len(frame_metrics) + 1))
    med_area = float(np.median(areas))
    suspects: list[int] = []
    for idx, m in enumerate(frame_metrics, start=1):
        area = m["fg_area"]
        dev = abs(area - med_area) / max(1.0, med_area)
        if area <= 0 or dev > area_deviation_threshold or m["edge_touch_ratio"] > 0.015:
            suspects.append(idx)
    return suspects


def stabilize_pool_frames(
    clean_frames: list[Image.Image],
    raw_frames: list[Image.Image],
    bg_rgbs: list[list[int]],
    work_size: int = 384,
    baseline_y_ratio: float = 0.90,
    alpha_threshold: int = 110,
) -> tuple[list[Image.Image], list[Image.Image], list[dict[str, int]]]:
    """
    Khóa neo chống nhảy lên xuống trên canvas `work_size x work_size` (384x384):
    - Bước A: Khóa 1 hệ số scale duy nhất dựa trên chiều rộng/cao trung vị toàn pool.
    - Bước B: Ground-Line Lock — đáy chân thực tế (phân vị 99.2%) chạm đúng y = 90%.
    - Bước C: Torso-Center Lock — trọng tâm ngang dải thân giữa (25%..75%) đặt ở x = 50%.
    Lưu đồng thời all_frames (RGBA) và raw_frames (RGB) khớp từng pixel 100%.
    """
    anchors: list[dict[str, Any] | None] = []
    widths: list[int] = []
    heights: list[int] = []
    raw_x_torsos: list[float] = []
    raw_y_feet: list[float] = []

    for fr in clean_frames:
        arr = np.array(fr, dtype=np.uint8)
        ys, xs = np.where(arr[:, :, 3] >= alpha_threshold)
        if len(xs) == 0 or len(ys) == 0:
            anchors.append(None)
            continue

        x_min, x_max = int(xs.min()), int(xs.max())
        y_min, y_max = int(ys.min()), int(ys.max())
        bw = x_max - x_min + 1
        bh = y_max - y_min + 1

        y_foot = float(np.percentile(ys, 99.2))
        band_y0 = y_min + 0.25 * bh
        band_y1 = y_min + 0.75 * bh
        torso_xs = xs[(ys >= band_y0) & (ys <= band_y1)]
        x_torso = float(np.median(torso_xs)) if len(torso_xs) > 0 else float(np.mean(xs))

        widths.append(bw)
        heights.append(bh)
        raw_x_torsos.append(x_torso)
        raw_y_feet.append(y_foot)
        anchors.append(
            {
                "x_min": x_min,
                "y_min": y_min,
                "x_max": x_max,
                "y_max": y_max,
                "bw": bw,
                "bh": bh,
                "x_torso": x_torso,
                "y_foot": y_foot,
            }
        )

    if not widths or not heights:
        raise ValueError("Tất cả các frame sau khi tách nền đều bị trống hoàn toàn.")

    med_w = float(np.median(widths))
    med_h = float(np.median(heights))
    max_h = float(max(heights))
    baseline_y = int(round(work_size * baseline_y_ratio))

    usable_w = max(1.0, work_size * 0.78)
    usable_h = max(1.0, baseline_y * 0.86)
    unified_scale = min(usable_w / max(1.0, med_w), usable_h / max(1.0, med_h))
    if max_h * unified_scale > (baseline_y - 6):
        unified_scale = (baseline_y - 6) / max(1.0, max_h)

    med_raw_x = float(np.median(raw_x_torsos))
    med_raw_y = float(np.median(raw_y_feet))

    stab_clean: list[Image.Image] = []
    stab_raw: list[Image.Image] = []
    raw_deltas: list[dict[str, int]] = []
    last_clean: Image.Image | None = None
    last_raw: Image.Image | None = None

    for idx, anchor in enumerate(anchors):
        bg_col = tuple(int(v) for v in (bg_rgbs[idx] if idx < len(bg_rgbs) else [128, 128, 128]))
        if anchor is None:
            c_fb = last_clean.copy() if last_clean is not None else Image.new("RGBA", (work_size, work_size), (0, 0, 0, 0))
            r_fb = last_raw.copy() if last_raw is not None else Image.new("RGB", (work_size, work_size), bg_col)
            stab_clean.append(c_fb)
            stab_raw.append(r_fb)
            raw_deltas.append({"dx": 0, "dy": 0})
            continue

        c_src = clean_frames[idx]
        r_src = raw_frames[idx]
        new_w = max(1, int(round(c_src.width * unified_scale)))
        new_h = max(1, int(round(c_src.height * unified_scale)))

        c_scaled = c_src.resize((new_w, new_h), Image.Resampling.LANCZOS)
        r_scaled = r_src.resize((new_w, new_h), Image.Resampling.LANCZOS)

        sx_torso = anchor["x_torso"] * unified_scale
        sy_foot = anchor["y_foot"] * unified_scale

        paste_x = int(round(work_size * 0.50 - sx_torso))
        paste_y = int(round(baseline_y - sy_foot))

        c_canvas = Image.new("RGBA", (work_size, work_size), (0, 0, 0, 0))
        c_canvas.paste(c_scaled, (paste_x, paste_y), c_scaled)

        r_canvas = Image.new("RGB", (work_size, work_size), bg_col)
        r_canvas.paste(r_scaled.convert("RGB"), (paste_x, paste_y))

        raw_dx = int(round((anchor["x_torso"] - med_raw_x) * unified_scale))
        raw_dy = int(round((anchor["y_foot"] - med_raw_y) * unified_scale))

        stab_clean.append(c_canvas)
        stab_raw.append(r_canvas)
        raw_deltas.append({"dx": raw_dx, "dy": raw_dy})
        last_clean = c_canvas
        last_raw = r_canvas

    return stab_clean, stab_raw, raw_deltas


def find_best_loop_window(
    stabilized_frames: list[Image.Image],
    suspect_frames: list[int],
    loop_min_frames: int = 8,
    loop_max_frames: int = 20,
) -> tuple[int, int]:
    """
    Thuật toán Auto-Loop Finder (Phase-Aware Loop Error):
    So sánh cặp 2 frame liên tiếp `(frame[start], frame[start+1])` với `(frame[end], frame[end+1])`
    để chọn điểm bắt đầu & kết thúc mượt nhất (tránh nhầm nửa chu kỳ chân trái/chân phải).
    Trả về cặp 1-based inclusive `(selected_start, selected_end)`.
    """
    total = len(stabilized_frames)
    if total <= loop_min_frames + 1:
        return 1, max(1, total)

    small_arrays: list[np.ndarray] = []
    for fr in stabilized_frames:
        thumb = fr.resize((64, 64), Image.Resampling.BILINEAR).convert("RGBA")
        small_arrays.append(np.array(thumb, dtype=np.float32) / 255.0)

    def _pair_error(idx_a: int, idx_b: int) -> float:
        a = small_arrays[idx_a]
        b = small_arrays[idx_b]
        alpha_a = a[:, :, 3]
        alpha_b = b[:, :, 3]
        alpha_l1 = float(np.mean(np.abs(alpha_a - alpha_b)))

        ma = alpha_a > 0.25
        mb = alpha_b > 0.25
        union = ma | mb
        if not np.any(union):
            return 1.0
        inter = ma & mb
        iou = float(inter.sum()) / float(union.sum())
        iou_err = 1.0 - iou

        rgb_diff = np.mean(np.abs(a[:, :, :3] - b[:, :, :3]), axis=2)
        rgb_err = float(np.mean(rgb_diff[union]))
        return 0.45 * alpha_l1 + 0.35 * iou_err + 0.20 * rgb_err

    suspect_set = set(suspect_frames)
    best_score = float("inf")
    best_pair = (0, min(total - 1, loop_min_frames))

    max_start = min(3, max(0, total - loop_min_frames - 2))
    for start in range(0, max_start + 1):
        max_len = min(loop_max_frames, (total - 2) - start)
        for length in range(loop_min_frames, max_len + 1):
            end = start + length
            if end + 1 >= total:
                continue
            err0 = _pair_error(start, end)
            err1 = _pair_error(start + 1, end + 1)
            score = 0.5 * (err0 + err1)
            if (start + 1) in suspect_set or end in suspect_set:
                score += 0.08
            if score < best_score:
                best_score = score
                best_pair = (start, end)

    # 0-based [start .. end-1] -> 1-based inclusive [start+1 .. end]
    return best_pair[0] + 1, best_pair[1]


def pack_horizontal_spritesheet(frames: list[Image.Image], frame_size: int) -> Image.Image:
    sheet = Image.new("RGBA", (frame_size * len(frames), frame_size), (0, 0, 0, 0))
    for idx, fr in enumerate(frames):
        sheet.paste(fr, (idx * frame_size, 0), fr)
    return sheet


def _create_meadow_preview_bg(preview_size: int, grass_bg_path: Path | None) -> Image.Image:
    bg = Image.new("RGBA", (preview_size, preview_size), (168, 214, 114, 255))
    if grass_bg_path and grass_bg_path.is_file():
        try:
            with Image.open(grass_bg_path) as grass:
                g_rgb = grass.convert("RGBA")
                gw, gh = g_rgb.size
                side = min(gw, gh)
                crop_box = ((gw - side) // 2, gh - side, (gw + side) // 2, gh)
                patch = g_rgb.crop(crop_box).resize(
                    (preview_size, preview_size), Image.Resampling.BILINEAR
                )
                tint = Image.new("RGBA", (preview_size, preview_size), (168, 214, 114, 115))
                bg = Image.alpha_composite(patch, tint)
        except Exception:
            pass
    else:
        arr = np.zeros((preview_size, preview_size, 4), dtype=np.uint8)
        top = np.array([168, 214, 114], dtype=np.float32)
        bot = np.array([140, 196, 84], dtype=np.float32)
        t = np.linspace(0.0, 1.0, preview_size, dtype=np.float32)[:, None, None]
        rgb = np.clip(top * (1.0 - t) + bot * t, 0, 255).astype(np.uint8)
        arr[:, :, :3] = np.broadcast_to(rgb, (preview_size, preview_size, 3))
        arr[:, :, 3] = 255
        bg = Image.fromarray(arr, mode="RGBA")

    shadow_layer = Image.new("RGBA", (preview_size, preview_size), (0, 0, 0, 0))
    draw = ImageDraw.Draw(shadow_layer)
    base_y = int(round(preview_size * 0.90))
    sw = int(round(preview_size * 0.42))
    sh = int(round(preview_size * 0.065))
    draw.ellipse(
        (
            preview_size // 2 - sw // 2,
            base_y - sh // 2,
            preview_size // 2 + sw // 2,
            base_y + sh // 2,
        ),
        fill=(48, 86, 28, 72),
    )
    return Image.alpha_composite(bg, shadow_layer)


def _load_preview_font(size: int) -> ImageFont.FreeTypeFont | ImageFont.ImageFont:
    for candidate in ("arialbd.ttf", "arial.ttf", "segoeui.ttf", "DejaVuSans-Bold.ttf"):
        try:
            return ImageFont.truetype(candidate, size=size)
        except OSError:
            continue
    return ImageFont.load_default()


def _apply_offset_to_frame(
    frame_rgba: Image.Image,
    dx: int,
    dy: int,
) -> Image.Image:
    if dx == 0 and dy == 0:
        return frame_rgba
    w, h = frame_rgba.size
    canvas = Image.new("RGBA", (w, h), (0, 0, 0, 0))
    canvas.paste(frame_rgba, (int(dx), int(dy)), frame_rgba)
    return canvas


def build_mobile_review_gif_v2(
    active_entries: list[tuple[int, Image.Image]],
    out_gif_path: Path,
    asset_key: str,
    extract_fps: int,
    grass_bg_path: Path | None,
    suspect_set: set[int],
    preview_size: int = 384,
) -> None:
    """
    Render GIF sắc nét 384x384 (LANCZOS, bảng màu adaptive chung giữ tông xám mịn,
    KHÔNG dithering dither=NONE, disposal=2).
    """
    out_gif_path.parent.mkdir(parents=True, exist_ok=True)
    bg_template = _create_meadow_preview_bg(preview_size, grass_bg_path)
    font_num = _load_preview_font(22)
    font_label = _load_preview_font(16)

    rgb_frames: list[Image.Image] = []
    for orig_idx, frame in active_entries:
        composed = bg_template.copy()
        scaled_char = (
            frame
            if frame.size == (preview_size, preview_size)
            else frame.resize((preview_size, preview_size), Image.Resampling.LANCZOS)
        )
        composed = Image.alpha_composite(composed, scaled_char)

        draw = ImageDraw.Draw(composed)
        is_suspect = orig_idx in suspect_set
        num_text = f"#{orig_idx}!" if is_suspect else f"#{orig_idx}"
        badge_fill = (185, 28, 28, 230) if is_suspect else (15, 23, 42, 210)
        badge_w = 68 if is_suspect else 58
        draw.rounded_rectangle((10, 10, 10 + badge_w, 40), radius=7, fill=badge_fill)
        draw.text((18, 13), num_text, fill=(255, 255, 255, 255), font=font_num)

        lbl_w = min(preview_size - 20, max(130, len(asset_key) * 10 + 24))
        draw.rounded_rectangle(
            (10, preview_size - 36, 10 + lbl_w, preview_size - 10),
            radius=6,
            fill=(15, 23, 42, 195),
        )
        draw.text((18, preview_size - 32), asset_key, fill=(226, 232, 240, 255), font=font_label)
        rgb_frames.append(composed.convert("RGB"))

    if not rgb_frames:
        return

    # Tạo bảng màu adaptive chung trên toàn animation để tông xám mịn, không nhấp nháy giữa các frame
    sample_count = min(8, len(rgb_frames))
    if len(rgb_frames) == 1:
        sample_indices = [0]
    else:
        sample_indices = sorted(
            {
                int(round(i * (len(rgb_frames) - 1) / max(1, sample_count - 1)))
                for i in range(sample_count)
            }
        )
    strip = Image.new("RGB", (preview_size, preview_size * len(sample_indices)))
    for row_i, f_idx in enumerate(sample_indices):
        strip.paste(rgb_frames[f_idx], (0, row_i * preview_size))

    shared_palette = strip.quantize(
        colors=256,
        method=Image.Quantize.MEDIANCUT,
        dither=Image.Dither.NONE,
    )
    # Tuyệt đối tắt dithering để giữ viền đen và tông xám phẳng mịn, không lốm đốm hạt
    gif_frames = [
        rgb_img.quantize(palette=shared_palette, dither=Image.Dither.NONE)
        for rgb_img in rgb_frames
    ]

    duration_ms = max(20, int(round(1000.0 / max(1, extract_fps))))
    gif_frames[0].save(
        out_gif_path,
        save_all=True,
        append_images=gif_frames[1:],
        duration=duration_ms,
        loop=0,
        optimize=False,
        disposal=2,
    )


def build_edge_check_grid_png(
    all_entries: list[tuple[int, Image.Image, bool]],
    out_png_path: Path,
    asset_key: str,
    suspect_set: set[int],
    cell_size: int = 256,
    cols: int = 5,
    baseline_y_ratio: float = 0.90,
) -> None:
    """
    Xuất ảnh PNG Soi Viền 32-bit RGBA không nén màu (04_Cho_Duyet/_soi_vien/<asset_key>_check.png):
    - Nền tối #262626 làm lộ rõ 100% lỗi viền trắng/xám.
    - Kẻ vạch sàn xanh lá nhạt tại y=90% để kiểm tra chân thẳng hàng.
    - Badge số thứ tự (đỏ kèm ! nếu nghi ngờ lỗi).
    """
    out_png_path.parent.mkdir(parents=True, exist_ok=True)
    if not all_entries:
        return

    safe_cols = max(1, min(int(cols), len(all_entries)))
    rows = (len(all_entries) + safe_cols - 1) // safe_cols
    header_h = 38
    sheet_w = safe_cols * cell_size
    sheet_h = header_h + rows * cell_size

    canvas = Image.new("RGBA", (sheet_w, sheet_h), (38, 38, 38, 255))
    draw = ImageDraw.Draw(canvas)
    font_hdr = _load_preview_font(18)
    font_num = _load_preview_font(18)

    draw.rectangle((0, 0, sheet_w, header_h), fill=(24, 24, 27, 255))
    draw.text(
        (12, 9),
        f"{asset_key} | Soi vien (#262626) | Vach san y={int(round(baseline_y_ratio * 100))}%",
        fill=(226, 232, 240, 255),
        font=font_hdr,
    )

    floor_offset_y = int(round(cell_size * baseline_y_ratio))
    for pos, (orig_idx, frame, is_active) in enumerate(all_entries):
        col = pos % safe_cols
        row = pos // safe_cols
        cx0 = col * cell_size
        cy0 = header_h + row * cell_size

        # Viền ô lưới nhẹ
        draw.rectangle(
            (cx0, cy0, cx0 + cell_size - 1, cy0 + cell_size - 1),
            outline=(68, 68, 68, 255),
            width=1,
        )
        # Vạch sàn ngang xanh lá nhạt tại y=90%
        fy = cy0 + floor_offset_y
        draw.line((cx0 + 6, fy, cx0 + cell_size - 6, fy), fill=(74, 222, 128, 190), width=2)

        scaled = frame.resize((cell_size, cell_size), Image.Resampling.LANCZOS)
        if not is_active:
            arr_s = np.array(scaled, dtype=np.uint8)
            arr_s[:, :, 3] = (arr_s[:, :, 3].astype(np.float32) * 0.35).astype(np.uint8)
            scaled = Image.fromarray(arr_s, mode="RGBA")
        canvas.alpha_composite(scaled, dest=(cx0, cy0))

        is_suspect = orig_idx in suspect_set
        num_text = f"#{orig_idx}!" if is_suspect else f"#{orig_idx}"
        if is_suspect:
            badge_bg = (220, 38, 38, 240)
        elif is_active:
            badge_bg = (16, 185, 129, 220)
        else:
            badge_bg = (71, 85, 105, 200)
        bw = 56 if is_suspect else 46
        draw.rounded_rectangle((cx0 + 6, cy0 + 6, cx0 + 6 + bw, cy0 + 32), radius=5, fill=badge_bg)
        draw.text((cx0 + 12, cy0 + 9), num_text, fill=(255, 255, 255, 255), font=font_num)

    canvas.save(out_png_path, format="PNG", compress_level=6)


def _natural_frame_sort_key(path: Path) -> tuple[int, str]:
    m = re.search(r"(\d+)$", path.stem)
    return (int(m.group(1)) if m else 0, path.name)


def rebuild_asset_outputs(
    stage_dir: Path,
    cfg: dict[str, Any],
    pending_review_dir: Path,
    grass_bg_path: Path | None = None,
) -> dict[str, Any]:
    """
    Đọc `meta.json` + `all_frames/` trong `_staging_data/<asset_key>/` và tái tạo:
    - `frames/` (160x160) & `<asset_key>.png` + `<asset_key>.json`
    - `04_Cho_Duyet/<asset_key>.gif` (384x384 sắc nét không dither)
    - `04_Cho_Duyet/_soi_vien/<asset_key>_check.png` (256x256 mỗi ô trên nền #262626)
    """
    vp = cfg["video_pipeline"]
    target_size = int(vp.get("target_frame_size", 160))
    work_size = int(vp.get("gif_preview_size", 384))
    check_cell = int(vp.get("check_grid_cell_size", 256))
    check_cols = int(vp.get("check_grid_cols", 5))
    baseline_ratio = float(vp.get("baseline_y_ratio", 0.90))

    meta_path = stage_dir / "meta.json"
    if not meta_path.is_file():
        raise FileNotFoundError(f"Không tìm thấy meta.json trong {stage_dir}")
    meta = json.loads(meta_path.read_text(encoding="utf-8"))

    all_frames_dir = stage_dir / "all_frames"
    all_paths = sorted(all_frames_dir.glob("frame_*.png"), key=_natural_frame_sort_key)
    if not all_paths:
        raise FileNotFoundError(f"Không có frame nào trong {all_frames_dir}")

    total = len(all_paths)
    asset_key = str(meta["assetKey"])
    animal_id = str(meta["animalId"])
    state = str(meta["state"])
    fps = int(meta.get("fps", vp.get("extract_fps", 10)))
    stabilize_mode = str(meta.get("stabilizeMode", vp.get("stabilize_mode", "foot_lock")))
    start_1b = max(1, min(total, int(meta.get("selectedStart", 1))))
    end_1b = max(start_1b, min(total, int(meta.get("selectedEnd", total))))
    dropped = {int(x) for x in (meta.get("droppedFrames") or [])}
    suspects = {int(x) for x in (meta.get("suspectFrames") or [])}
    offsets = meta.get("frameOffsets") or {}
    raw_deltas = meta.get("rawDeltas") or []

    all_entries_for_check: list[tuple[int, Image.Image, bool]] = []
    active_work_entries: list[tuple[int, Image.Image]] = []
    active_160_frames: list[Image.Image] = []

    frames_dir = stage_dir / "frames"
    if frames_dir.exists():
        shutil.rmtree(frames_dir, ignore_errors=True)
    frames_dir.mkdir(parents=True, exist_ok=True)

    for idx_1b, fpath in enumerate(all_paths, start=1):
        with Image.open(fpath) as im:
            work_fr = im.convert("RGBA")

        off = offsets.get(str(idx_1b), {})
        dx = int(off.get("dx", 0))
        dy = int(off.get("dy", 0))
        if stabilize_mode == "raw_anchor" and (idx_1b - 1) < len(raw_deltas):
            rd = raw_deltas[idx_1b - 1]
            dx += int(rd.get("dx", 0))
            dy += int(rd.get("dy", 0))

        shifted_work = _apply_offset_to_frame(work_fr, dx=dx, dy=dy)
        is_active = (start_1b <= idx_1b <= end_1b) and (idx_1b not in dropped)
        all_entries_for_check.append((idx_1b, shifted_work, is_active))
        if is_active:
            active_work_entries.append((idx_1b, shifted_work))

    if not active_work_entries:
        raise ValueError(
            f"Khoảng chọn [{start_1b}..{end_1b}] trừ drop {sorted(dropped)} không còn frame nào!"
        )

    frame_files: list[str] = []
    for out_i, (_, work_fr) in enumerate(active_work_entries, start=1):
        small_fr = work_fr.resize((target_size, target_size), Image.Resampling.LANCZOS)
        fn = f"frame_{out_i:02d}.png"
        small_fr.save(frames_dir / fn, format="PNG", optimize=True)
        active_160_frames.append(small_fr)
        frame_files.append(fn)

    sheet_img = pack_horizontal_spritesheet(active_160_frames, target_size)
    sheet_path = stage_dir / f"{asset_key}.png"
    sheet_img.save(sheet_path, format="PNG", optimize=True)

    legacy_meta = {
        "assetKey": asset_key,
        "animalId": animal_id,
        "state": state,
        "frameWidth": target_size,
        "frameHeight": target_size,
        "frameCount": len(active_160_frames),
        "columns": len(active_160_frames),
        "rows": 1,
        "startFrame": 0,
        "endFrame": len(active_160_frames) - 1,
        "fps": fps,
        "loop": True,
        "pivot": {"x": 0.5, "y": 1.0},
        "baselineYRatio": baseline_ratio,
        "sourceVideo": meta.get("sourceVideo", ""),
        "selectedStart": start_1b,
        "selectedEnd": end_1b,
        "droppedFrames": sorted(dropped),
        "frames": frame_files,
    }
    legacy_meta_path = stage_dir / f"{asset_key}.json"
    legacy_meta_path.write_text(
        json.dumps(legacy_meta, ensure_ascii=False, indent=2), encoding="utf-8"
    )

    gif_path = pending_review_dir / f"{asset_key}.gif"
    build_mobile_review_gif_v2(
        active_entries=active_work_entries,
        out_gif_path=gif_path,
        asset_key=asset_key,
        extract_fps=fps,
        grass_bg_path=grass_bg_path,
        suspect_set=suspects,
        preview_size=work_size,
    )

    check_dir = pending_review_dir / "_soi_vien"
    check_png_path = check_dir / f"{asset_key}_check.png"
    build_edge_check_grid_png(
        all_entries=all_entries_for_check,
        out_png_path=check_png_path,
        asset_key=asset_key,
        suspect_set=suspects,
        cell_size=check_cell,
        cols=check_cols,
        baseline_y_ratio=baseline_ratio,
    )

    return {
        "asset_key": asset_key,
        "frame_count": len(active_160_frames),
        "selected_start": start_1b,
        "selected_end": end_1b,
        "suspect_frames": sorted(suspects),
        "sheet_path": str(sheet_path),
        "meta_path": str(meta_path),
        "gif_path": str(gif_path),
        "check_png_path": str(check_png_path),
    }


def process_video_file(
    video_path: Path,
    cfg: dict[str, Any] | None = None,
    drive_dir_override: str | Path | None = None,
    staging_dir_override: str | Path | None = None,
    use_rembg: bool = True,
    logger: Any | None = None,
) -> list[dict[str, Any]]:
    """
    Xử lý trọn vẹn 1 video .mp4 từ 01_Input_Videos/ (v2):
    - Cắt cột, tách dư pool 28 frames (bỏ frame 0).
    - Hybrid Keying (Flood-Fill nền 4 mép + rembg + vá mắt trắng + lọc đốm rời + suspect_frames).
    - Khóa neo chống nhảy lên xuống (Scale cố định + Foot-Lock + Torso-Lock) ở 384x384.
    - Auto-Loop Finder chọn vòng lặp mượt riêng cho từng con vật.
    - Xuất GIF 384x384 (không dither) vào 04_Cho_Duyet/ + PNG Soi Viền vào _soi_vien/.
    """
    cfg = cfg or load_config()
    log = logger or setup_logger("process_batch")
    paths = resolve_drive_paths(
        cfg,
        drive_dir_override=drive_dir_override,
        staging_dir_override=staging_dir_override,
    )
    ensure_drive_folders(paths)

    vp = cfg["video_pipeline"]
    extract_fps = int(vp.get("extract_fps", 10))
    pool_frames = int(vp.get("extract_pool_frames", 28))
    loop_min = int(vp.get("loop_min_frames", 8))
    loop_max = int(vp.get("loop_max_frames", 20))
    target_size = int(vp.get("target_frame_size", 160))
    work_size = int(vp.get("gif_preview_size", 384))
    erode_px = int(vp.get("erode_alpha_px", 1))
    alpha_threshold = int(vp.get("alpha_threshold", 110))
    margin_crop = int(vp.get("column_margin_crop_px", 10))
    baseline_ratio = float(vp.get("baseline_y_ratio", 0.90))
    rembg_model = str(vp.get("rembg_model", "isnet-anime"))
    restore_small_holes = bool(vp.get("restore_small_interior_holes", True))
    max_hole_area_ratio = float(vp.get("max_hole_area_ratio", 0.04))
    hybrid_tol = int(vp.get("hybrid_bg_tolerance", 28))
    stabilize_mode = str(vp.get("stabilize_mode", "foot_lock"))
    suspect_dev = float(vp.get("suspect_area_deviation", 0.18))
    small_speck_ratio = float(vp.get("small_speck_ratio", 0.015))

    if not video_path.is_file():
        raise FileNotFoundError(f"Không tìm thấy video: {video_path}")

    log.info(f"Bắt đầu xử lý video (v2): {video_path.name}")
    results: list[dict[str, Any]] = []

    try:
        ffmpeg_exe = resolve_ffmpeg_exe(cfg)
        slot_count, slot_tasks = parse_video_filename(video_path.name)
        video_w, video_h = get_video_dimensions(video_path)
        rembg_session = get_rembg_session(rembg_model) if use_rembg else None

        log.info(
            f"Cấu trúc '{video_path.name}': {slot_count} cột ({video_w}x{video_h}) -> "
            + ", ".join(t.asset_key for t in slot_tasks)
        )

        for task in slot_tasks:
            asset_stage_dir = paths["staging_data"] / task.asset_key
            temp_extract_dir = asset_stage_dir / "_ffmpeg_extract"
            all_frames_dir = asset_stage_dir / "all_frames"
            raw_frames_dir = asset_stage_dir / "raw_frames"
            for d in (all_frames_dir, raw_frames_dir):
                if d.exists():
                    shutil.rmtree(d, ignore_errors=True)
                d.mkdir(parents=True, exist_ok=True)

            extracted_paths = extract_column_frames_ffmpeg(
                video_path=video_path,
                ffmpeg_exe=ffmpeg_exe,
                slot_index=task.slot_index,
                slot_count=slot_count,
                video_w=video_w,
                video_h=video_h,
                raw_frames_dir=temp_extract_dir,
                extract_fps=extract_fps,
                pool_frames=pool_frames,
                margin_crop_px=margin_crop,
            )

            clean_list: list[Image.Image] = []
            raw_list: list[Image.Image] = []
            metrics_list: list[dict[str, Any]] = []
            for fp in extracted_paths:
                c_img, r_img, met = hybrid_remove_bg_and_clean(
                    frame_path=fp,
                    rembg_session=rembg_session,
                    erode_alpha_px=erode_px,
                    alpha_threshold=alpha_threshold,
                    hybrid_bg_tolerance=hybrid_tol,
                    use_rembg=use_rembg,
                    restore_small_holes=restore_small_holes,
                    max_hole_area_ratio=max_hole_area_ratio,
                    small_speck_ratio=small_speck_ratio,
                )
                clean_list.append(c_img)
                raw_list.append(r_img)
                metrics_list.append(met)

            suspects = detect_suspect_frames(
                metrics_list, area_deviation_threshold=suspect_dev
            )

            stab_clean, stab_raw, raw_deltas = stabilize_pool_frames(
                clean_frames=clean_list,
                raw_frames=raw_list,
                bg_rgbs=[m["bg_rgb"] for m in metrics_list],
                work_size=work_size,
                baseline_y_ratio=baseline_ratio,
                alpha_threshold=alpha_threshold,
            )

            for idx, (c_fr, r_fr) in enumerate(zip(stab_clean, stab_raw), start=1):
                fn = f"frame_{idx:02d}.png"
                c_fr.save(all_frames_dir / fn, format="PNG", optimize=True)
                r_fr.save(raw_frames_dir / fn, format="PNG", optimize=True)

            sel_start, sel_end = find_best_loop_window(
                stabilized_frames=stab_clean,
                suspect_frames=suspects,
                loop_min_frames=loop_min,
                loop_max_frames=loop_max,
            )

            meta = {
                "assetKey": task.asset_key,
                "animalId": task.animal_id,
                "state": task.state,
                "totalFrames": len(stab_clean),
                "workSize": work_size,
                "targetFrameSize": target_size,
                "fps": extract_fps,
                "stabilizeMode": stabilize_mode,
                "selectedStart": sel_start,
                "selectedEnd": sel_end,
                "droppedFrames": [],
                "suspectFrames": suspects,
                "frameOffsets": {},
                "rawDeltas": raw_deltas,
                "baselineYRatio": baseline_ratio,
                "sourceVideo": video_path.name,
            }
            (asset_stage_dir / "meta.json").write_text(
                json.dumps(meta, ensure_ascii=False, indent=2), encoding="utf-8"
            )

            rebuilt = rebuild_asset_outputs(
                stage_dir=asset_stage_dir,
                cfg=cfg,
                pending_review_dir=paths["pending_review"],
                grass_bg_path=paths.get("grass_bg_image"),
            )

            shutil.rmtree(temp_extract_dir, ignore_errors=True)
            log.info(
                f"Đã xuất '{task.asset_key}': pool={len(stab_clean)}, loop=[{sel_start}..{sel_end}] "
                f"({rebuilt['frame_count']} frames), suspect={suspects}"
            )
            results.append(rebuilt)

        moved_video = safe_move_file(video_path, paths["processed_videos"])
        log.info(f"Hoàn tất video '{video_path.name}', đã chuyển vào {moved_video}")
        return results

    except Exception as exc:
        err_msg = (
            f"Thời điểm: {time.strftime('%Y-%m-%d %H:%M:%S')}\n"
            f"Video: {video_path.name}\n"
            f"Lỗi: {exc}\n\n"
            f"Chi tiết:\n{traceback.format_exc()}"
        )
        log.error(f"Lỗi khi xử lý '{video_path.name}': {exc}")
        try:
            paths["needs_fix"].mkdir(parents=True, exist_ok=True)
            err_file = paths["needs_fix"] / f"{video_path.stem}_error.txt"
            err_file.write_text(err_msg, encoding="utf-8")
            if video_path.exists():
                safe_move_file(video_path, paths["needs_fix"])
        except Exception as move_exc:
            log.error(f"Không chuyển được video lỗi sang 06_Can_Sua_Hoac_Bo: {move_exc}")
        raise


def main() -> None:
    parser = argparse.ArgumentParser(
        description="Xử lý video .mp4 thành spritesheet & GIF duyệt trên điện thoại."
    )
    parser.add_argument("video", nargs="?", help="Đường dẫn file .mp4 cần xử lý.")
    parser.add_argument(
        "--all",
        action="store_true",
        help="Xử lý tất cả các file .mp4 hiện có trong 01_Input_Videos/.",
    )
    parser.add_argument(
        "--no-rembg",
        action="store_true",
        help="Tắt rembg (chỉ dùng cho test offline không tải model).",
    )
    args = parser.parse_args()

    cfg = load_config()
    paths = resolve_drive_paths(cfg)
    ensure_drive_folders(paths)
    logger = setup_logger(
        "process_batch",
        log_path=paths["staging_data"].parent / cfg["watcher"]["log_file"],
    )

    if args.all:
        videos = sorted(paths["input_videos"].glob("*.mp4"))
        if not videos:
            logger.info("Không có file .mp4 nào trong 01_Input_Videos/.")
            return
        for vid in videos:
            try:
                process_video_file(
                    vid, cfg=cfg, use_rembg=not args.no_rembg, logger=logger
                )
            except Exception:
                pass
        return

    if not args.video:
        parser.error("Hãy truyền đường dẫn file .mp4 hoặc dùng --all.")

    target = Path(args.video)
    if not target.is_file():
        candidate = paths["input_videos"] / args.video
        if candidate.is_file():
            target = candidate
    process_video_file(target, cfg=cfg, use_rembg=not args.no_rembg, logger=logger)


if __name__ == "__main__":
    main()
