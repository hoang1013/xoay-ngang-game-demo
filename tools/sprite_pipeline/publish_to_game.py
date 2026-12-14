"""
Bước 6:
Nhận file .gif được duyệt từ 05_Da_Duyet/, xử lý hậu tố bỏ frame lỗi (vd __drop_4_9),
đóng gói lại spritesheet tối ưu dung lượng PNG cho Android, copy vào app/src/main/assets/animals/,
cập nhật an toàn animals_manifest.json và chuyển GIF sang 07_Da_Nhap_Game/.
"""

from __future__ import annotations

import argparse
import io
import json
import os
import re
import shutil
import subprocess
import time
import traceback
from pathlib import Path
from typing import Any

from PIL import Image

from pipeline_common import (
    ensure_drive_folders,
    load_config,
    resolve_drive_paths,
    safe_move_file,
    sanitize_slug,
    setup_logger,
    split_asset_key,
)


def parse_approved_gif_spec(
    filename: str,
) -> tuple[str, list[int], tuple[int, int] | None]:
    """
    Phân tích tên file GIF đã duyệt (hỗ trợ đồng thời __range_start_end và __drop_...):
    - `frog_hop.gif` -> `("frog_hop", [], None)`
    - `frog_hop__drop_4_9.gif` -> `("frog_hop", [4, 9], None)`
    - `rhino_walk__range_2_15.gif` -> `("rhino_walk", [], (2, 15))`
    - `rhino_walk__range_2_15__drop_4_9.gif` -> `("rhino_walk", [4, 9], (2, 15))`
    """
    stem = Path(filename).stem.strip()
    parts = stem.split("__")
    asset_key = sanitize_slug(parts[0], fallback="animal_idle")
    dropped_set: set[int] = set()
    range_override: tuple[int, int] | None = None

    for mod in parts[1:]:
        m_range = re.fullmatch(r"range_(\d+)_(\d+)", mod.strip(), flags=re.IGNORECASE)
        if m_range:
            s = max(1, int(m_range.group(1)))
            e = max(1, int(m_range.group(2)))
            range_override = (min(s, e), max(s, e))
            continue
        m_drop = re.fullmatch(r"drop_([0-9_]+)", mod.strip(), flags=re.IGNORECASE)
        if m_drop:
            for tok in m_drop.group(1).split("_"):
                if tok.isdigit() and int(tok) >= 1:
                    dropped_set.add(int(tok))

    return asset_key, sorted(dropped_set), range_override


def parse_approved_gif_filename(filename: str) -> tuple[str, list[int]]:
    asset_key, dropped, _ = parse_approved_gif_spec(filename)
    return asset_key, dropped


def _natural_frame_sort_key(path: Path) -> tuple[int, str]:
    m = re.search(r"(\d+)$", path.stem)
    return (int(m.group(1)) if m else 0, path.name)


def optimize_and_save_png(
    rgba_img: Image.Image,
    out_path: Path,
    quantize_rgba: bool = True,
    quantize_colors: int = 256,
) -> dict[str, Any]:
    """
    Nén tối ưu PNG spritesheet cho Android:
    - Giữ nguyên kênh alpha trong suốt và kích thước frame.
    - So sánh dung lượng giữa RGBA lossless (optimize + compress_level=9) và
      RGBA FASTOCTREE palette (không dither), chọn bản nhỏ hơn.
    - Tự chạy thêm `oxipng` nếu máy có sẵn trong PATH.
    """
    out_path.parent.mkdir(parents=True, exist_ok=True)
    rgba = rgba_img.convert("RGBA")

    lossless_buf = io.BytesIO()
    rgba.save(lossless_buf, format="PNG", optimize=True, compress_level=9)
    best_bytes = lossless_buf.getvalue()
    method_used = "lossless_rgba"

    if quantize_rgba:
        try:
            q_colors = max(16, min(256, int(quantize_colors)))
            quantized = rgba.quantize(
                colors=q_colors,
                method=Image.Quantize.FASTOCTREE,
                dither=Image.Dither.NONE,
            )
            q_buf = io.BytesIO()
            quantized.save(q_buf, format="PNG", optimize=True, compress_level=9)
            q_bytes = q_buf.getvalue()
            if len(q_bytes) < len(best_bytes):
                best_bytes = q_bytes
                method_used = f"fastoctree_{q_colors}"
        except Exception:
            pass

    tmp_path = out_path.with_name(f".{out_path.name}.{os.getpid()}.tmp")
    tmp_path.write_bytes(best_bytes)
    os.replace(str(tmp_path), str(out_path))

    oxipng_exe = shutil.which("oxipng")
    if oxipng_exe:
        try:
            subprocess.run(
                [oxipng_exe, "-o", "3", "--strip", "safe", "--quiet", str(out_path)],
                check=False,
                capture_output=True,
            )
            method_used += "+oxipng"
        except Exception:
            pass

    return {
        "bytes": out_path.stat().st_size,
        "method": method_used,
    }


def merge_into_manifest(
    manifest_path: Path,
    animal_id: str,
    state: str,
    sheet_rel_path: str,
    frame_width: int,
    frame_height: int,
    frame_count: int,
    fps: float,
    loop: bool = True,
) -> dict[str, Any]:
    """
    Merge an toàn trạng thái mới vào `animals_manifest.json` mà tuyệt đối không
    xóa hoặc ghi đè các con vật/trạng thái sẵn có khác.
    """
    manifest_path.parent.mkdir(parents=True, exist_ok=True)
    if manifest_path.is_file():
        manifest = json.loads(manifest_path.read_text(encoding="utf-8"))
    else:
        manifest = {
            "schemaVersion": 1,
            "defaultPivot": {"x": 0.5, "y": 1.0},
            "animals": {},
        }

    manifest.setdefault("schemaVersion", 1)
    manifest.setdefault("defaultPivot", {"x": 0.5, "y": 1.0})
    animals = manifest.setdefault("animals", {})

    entry = animals.get(animal_id)
    if not isinstance(entry, dict):
        entry = {
            "displayName": animal_id.replace("_", " ").title(),
            "facingRight": True,
            "states": {},
        }
        animals[animal_id] = entry

    states = entry.setdefault("states", {})
    states[state] = {
        "sheet": sheet_rel_path.replace("\\", "/"),
        "frameWidth": int(frame_width),
        "frameHeight": int(frame_height),
        "frameCount": int(frame_count),
        "columns": int(frame_count),
        "rows": 1,
        "startFrame": 0,
        "endFrame": max(0, int(frame_count) - 1),
        "fps": int(fps) if float(fps).is_integer() else float(fps),
        "loop": bool(loop),
        "pivot": {"x": 0.5, "y": 1.0},
    }

    tmp_path = manifest_path.with_name(f".{manifest_path.name}.{os.getpid()}.tmp")
    tmp_path.write_text(
        json.dumps(manifest, ensure_ascii=False, indent=2) + "\n", encoding="utf-8"
    )
    os.replace(str(tmp_path), str(manifest_path))
    return manifest


def _apply_offset_rgba(frame_rgba: Image.Image, dx: int, dy: int) -> Image.Image:
    if dx == 0 and dy == 0:
        return frame_rgba
    w, h = frame_rgba.size
    canvas = Image.new("RGBA", (w, h), (0, 0, 0, 0))
    canvas.paste(frame_rgba, (int(dx), int(dy)), frame_rgba)
    return canvas


def compose_active_frames_from_staging(
    stage_dir: Path,
    asset_key: str,
    target_size: int,
    default_fps: int,
    range_override: tuple[int, int] | None = None,
    extra_drops: list[int] | None = None,
) -> tuple[list[Image.Image], dict[str, Any]]:
    """
    Đọc frame từ `_staging_data/<asset_key>/`:
    - Ưu tiên chuẩn v2 (`all_frames/` + `meta.json`), hỗ trợ `__range_<start>_<end>` và `__drop_...`.
    - Fallback tương thích ngược hoàn toàn với staging v1 (`frames/` + `<asset_key>.json`).
    """
    all_frames_dir = stage_dir / "all_frames"
    v2_meta_path = stage_dir / "meta.json"
    legacy_frames_dir = stage_dir / "frames"
    legacy_meta_path = stage_dir / f"{asset_key}.json"

    drop_set = set(extra_drops or [])

    if all_frames_dir.is_dir() and v2_meta_path.is_file():
        all_paths = sorted(all_frames_dir.glob("frame_*.png"), key=_natural_frame_sort_key)
        if not all_paths:
            raise FileNotFoundError(f"Không có frame PNG nào trong '{all_frames_dir}'.")
        meta = json.loads(v2_meta_path.read_text(encoding="utf-8"))
        total = len(all_paths)

        if range_override is not None:
            start_1b = max(1, min(total, range_override[0]))
            end_1b = max(start_1b, min(total, range_override[1]))
        else:
            start_1b = max(1, min(total, int(meta.get("selectedStart", 1))))
            end_1b = max(start_1b, min(total, int(meta.get("selectedEnd", total))))

        merged_drops = {int(x) for x in (meta.get("droppedFrames") or [])} | drop_set
        stabilize_mode = str(meta.get("stabilizeMode", "foot_lock"))
        offsets = meta.get("frameOffsets") or {}
        raw_deltas = meta.get("rawDeltas") or []

        selected_frames: list[Image.Image] = []
        for idx_1b in range(start_1b, end_1b + 1):
            if idx_1b in merged_drops:
                continue
            with Image.open(all_paths[idx_1b - 1]) as im:
                fr = im.convert("RGBA")
            off = offsets.get(str(idx_1b), {})
            dx = int(off.get("dx", 0))
            dy = int(off.get("dy", 0))
            if stabilize_mode == "raw_anchor" and (idx_1b - 1) < len(raw_deltas):
                rd = raw_deltas[idx_1b - 1]
                dx += int(rd.get("dx", 0))
                dy += int(rd.get("dy", 0))
            shifted = _apply_offset_rgba(fr, dx=dx, dy=dy)
            if shifted.size != (target_size, target_size):
                shifted = shifted.resize(
                    (target_size, target_size), Image.Resampling.LANCZOS
                )
            selected_frames.append(shifted)

        if not selected_frames:
            raise ValueError(
                f"Dải [{start_1b}..{end_1b}] sau khi loại bỏ {sorted(merged_drops)} không còn frame nào!"
            )

        meta["selectedStart"] = start_1b
        meta["selectedEnd"] = end_1b
        meta["droppedFrames"] = sorted(merged_drops)
        v2_meta_path.write_text(
            json.dumps(meta, ensure_ascii=False, indent=2), encoding="utf-8"
        )
        return selected_frames, meta

    # Fallback v1: đọc từ `frames/`
    if not legacy_frames_dir.is_dir():
        raise FileNotFoundError(
            f"Không tìm thấy thư mục frame tạm '{legacy_frames_dir}' cho '{asset_key}'."
        )
    frame_paths = sorted(
        legacy_frames_dir.glob("frame_*.png"), key=_natural_frame_sort_key
    )
    if not frame_paths:
        raise FileNotFoundError(
            f"Không có frame PNG nào trong '{legacy_frames_dir}' cho '{asset_key}'."
        )

    if legacy_meta_path.is_file():
        meta = json.loads(legacy_meta_path.read_text(encoding="utf-8"))
    else:
        animal_id_fb, state_fb = split_asset_key(asset_key)
        meta = {
            "assetKey": asset_key,
            "animalId": animal_id_fb,
            "state": state_fb,
            "fps": default_fps,
            "loop": True,
        }

    total = len(frame_paths)
    if range_override is not None:
        s_idx = max(1, min(total, range_override[0]))
        e_idx = max(s_idx, min(total, range_override[1]))
        indexed = [(i, frame_paths[i - 1]) for i in range(s_idx, e_idx + 1)]
    else:
        indexed = list(enumerate(frame_paths, start=1))

    kept_paths = [fp for idx, fp in indexed if idx not in drop_set]
    if not kept_paths:
        raise ValueError(
            f"Danh sách drop {sorted(drop_set)} đã loại bỏ toàn bộ {total} frame!"
        )

    loaded_frames: list[Image.Image] = []
    for kp in kept_paths:
        with Image.open(kp) as im:
            fr = im.convert("RGBA")
        if fr.size != (target_size, target_size):
            fr = fr.resize((target_size, target_size), Image.Resampling.LANCZOS)
        loaded_frames.append(fr)

    return loaded_frames, meta


def _publish_frames_to_game(
    asset_key: str,
    loaded_frames: list[Image.Image],
    meta: dict[str, Any],
    paths: dict[str, Path],
    vp: dict[str, Any],
    dropped_frames: list[int],
    log: Any,
) -> dict[str, Any]:
    stage_dir = paths["staging_data"] / asset_key
    frame_w, frame_h = loaded_frames[0].size
    sheet = Image.new("RGBA", (frame_w * len(loaded_frames), frame_h), (0, 0, 0, 0))
    for idx, fr in enumerate(loaded_frames):
        sheet.paste(fr, (idx * frame_w, 0), fr)

    staged_sheet_path = stage_dir / f"{asset_key}.png"
    sheet.save(staged_sheet_path, format="PNG", optimize=True)

    animal_id = str(meta.get("animalId") or split_asset_key(asset_key)[0])
    state = str(meta.get("state") or split_asset_key(asset_key)[1])
    fps = float(meta.get("fps", vp.get("extract_fps", 10)))
    loop = bool(meta.get("loop", True))

    legacy_meta_path = stage_dir / f"{asset_key}.json"
    legacy_meta = (
        json.loads(legacy_meta_path.read_text(encoding="utf-8"))
        if legacy_meta_path.is_file()
        else dict(meta)
    )
    legacy_meta.update(
        {
            "frameWidth": frame_w,
            "frameHeight": frame_h,
            "frameCount": len(loaded_frames),
            "columns": len(loaded_frames),
            "rows": 1,
            "startFrame": 0,
            "endFrame": len(loaded_frames) - 1,
            "droppedFrames": dropped_frames,
        }
    )
    legacy_meta_path.write_text(
        json.dumps(legacy_meta, ensure_ascii=False, indent=2), encoding="utf-8"
    )

    quantize_rgba = bool(vp.get("png_quantize_rgba", True))
    quantize_colors = int(vp.get("png_quantize_colors", 256))
    sheet_rel_path = f"{animal_id}/{state}.png"
    game_sheet_path = paths["game_assets_dir"] / animal_id / f"{state}.png"
    opt_info = optimize_and_save_png(
        rgba_img=sheet,
        out_path=game_sheet_path,
        quantize_rgba=quantize_rgba,
        quantize_colors=quantize_colors,
    )

    merge_into_manifest(
        manifest_path=paths["manifest_path"],
        animal_id=animal_id,
        state=state,
        sheet_rel_path=sheet_rel_path,
        frame_width=frame_w,
        frame_height=frame_h,
        frame_count=len(loaded_frames),
        fps=fps,
        loop=loop,
    )

    log.info(
        f"Đã nhập '{animal_id}.{state}' ({len(loaded_frames)} frames, "
        f"{round(opt_info['bytes'] / 1024.0, 1)}KB, {opt_info['method']}) -> {game_sheet_path}"
    )

    return {
        "asset_key": asset_key,
        "animal_id": animal_id,
        "state": state,
        "frame_count": len(loaded_frames),
        "dropped_frames": dropped_frames,
        "game_sheet_path": str(game_sheet_path),
        "manifest_path": str(paths["manifest_path"]),
        "png_bytes": opt_info["bytes"],
        "png_method": opt_info["method"],
    }


def publish_staging_asset_direct(
    asset_key: str,
    cfg: dict[str, Any] | None = None,
    drive_dir_override: str | Path | None = None,
    staging_dir_override: str | Path | None = None,
    game_assets_override: str | Path | None = None,
    manifest_override: str | Path | None = None,
    logger: Any | None = None,
) -> dict[str, Any]:
    """Nạp thẳng từ `_staging_data/<asset_key>/` vào game Android (dùng trên Tab 4)."""
    cfg = cfg or load_config()
    log = logger or setup_logger("publish_to_game")
    paths = resolve_drive_paths(
        cfg,
        drive_dir_override=drive_dir_override,
        staging_dir_override=staging_dir_override,
        game_assets_override=game_assets_override,
        manifest_override=manifest_override,
    )
    ensure_drive_folders(paths)
    vp = cfg["video_pipeline"]
    target_size = int(vp.get("target_frame_size", 160))
    default_fps = int(vp.get("extract_fps", 10))

    stage_dir = paths["staging_data"] / asset_key
    loaded_frames, meta = compose_active_frames_from_staging(
        stage_dir=stage_dir,
        asset_key=asset_key,
        target_size=target_size,
        default_fps=default_fps,
    )
    res = _publish_frames_to_game(
        asset_key=asset_key,
        loaded_frames=loaded_frames,
        meta=meta,
        paths=paths,
        vp=vp,
        dropped_frames=[int(x) for x in (meta.get("droppedFrames") or [])],
        log=log,
    )

    # Nếu đang có GIF tương ứng ở 04_Cho_Duyet hoặc 05_Da_Duyet thì chuyển vào 07_Da_Nhap_Game
    for folder_key in ("approved", "pending_review"):
        cand_gif = paths[folder_key] / f"{asset_key}.gif"
        if cand_gif.is_file():
            moved = safe_move_file(cand_gif, paths["imported_to_game"])
            res["moved_gif"] = str(moved)
            break

    return res


def publish_approved_gif(
    gif_path: Path,
    cfg: dict[str, Any] | None = None,
    drive_dir_override: str | Path | None = None,
    staging_dir_override: str | Path | None = None,
    game_assets_override: str | Path | None = None,
    manifest_override: str | Path | None = None,
    logger: Any | None = None,
) -> dict[str, Any]:
    """
    Nạp 1 GIF từ 05_Da_Duyet/ vào dự án Android:
    - Tách `<asset_key>`, hậu tố `__range_<start>_<end>` và `__drop_...` nếu có.
    - Đóng gói lại spritesheet sạch từ `_staging_data/<asset_key>/`.
    - Tối ưu PNG và copy vào `<game_assets_dir>/<animal_id>/<state>.png`.
    - Merge an toàn vào `animals_manifest.json`.
    - Di chuyển GIF sang `07_Da_Nhap_Game/`.
    """
    cfg = cfg or load_config()
    log = logger or setup_logger("publish_to_game")
    paths = resolve_drive_paths(
        cfg,
        drive_dir_override=drive_dir_override,
        staging_dir_override=staging_dir_override,
        game_assets_override=game_assets_override,
        manifest_override=manifest_override,
    )
    ensure_drive_folders(paths)

    if not gif_path.is_file():
        raise FileNotFoundError(f"Không tìm thấy file GIF: {gif_path}")

    vp = cfg["video_pipeline"]
    target_size = int(vp.get("target_frame_size", 160))
    default_fps = int(vp.get("extract_fps", 10))

    asset_key, dropped_frames, range_override = parse_approved_gif_spec(gif_path.name)
    log.info(
        f"Bắt đầu nạp GIF '{gif_path.name}' -> asset_key='{asset_key}', "
        f"range={range_override}, drop={dropped_frames}"
    )

    try:
        stage_dir = paths["staging_data"] / asset_key
        loaded_frames, meta = compose_active_frames_from_staging(
            stage_dir=stage_dir,
            asset_key=asset_key,
            target_size=target_size,
            default_fps=default_fps,
            range_override=range_override,
            extra_drops=dropped_frames,
        )
        res = _publish_frames_to_game(
            asset_key=asset_key,
            loaded_frames=loaded_frames,
            meta=meta,
            paths=paths,
            vp=vp,
            dropped_frames=[int(x) for x in (meta.get("droppedFrames") or dropped_frames)],
            log=log,
        )

        moved_gif = safe_move_file(gif_path, paths["imported_to_game"])
        res["moved_gif"] = str(moved_gif)
        return res

    except Exception as exc:
        err_msg = (
            f"Thời điểm: {time.strftime('%Y-%m-%d %H:%M:%S')}\n"
            f"GIF duyệt: {gif_path.name}\n"
            f"Asset Key: {asset_key}\n"
            f"Lỗi: {exc}\n\n"
            f"Chi tiết:\n{traceback.format_exc()}"
        )
        log.error(f"Lỗi khi nạp GIF '{gif_path.name}': {exc}")
        try:
            paths["needs_fix"].mkdir(parents=True, exist_ok=True)
            err_file = paths["needs_fix"] / f"{gif_path.stem}_error.txt"
            err_file.write_text(err_msg, encoding="utf-8")
            if gif_path.exists():
                safe_move_file(gif_path, paths["needs_fix"])
        except Exception as move_exc:
            log.error(f"Không chuyển được GIF lỗi sang 06_Can_Sua_Hoac_Bo: {move_exc}")
        raise


def main() -> None:
    parser = argparse.ArgumentParser(
        description="Nạp spritesheet từ GIF đã duyệt trong 05_Da_Duyet/ vào game Android."
    )
    parser.add_argument("gif", nargs="?", help="Đường dẫn file .gif cần nạp vào game.")
    parser.add_argument(
        "--all",
        action="store_true",
        help="Nạp tất cả các file .gif hiện có trong 05_Da_Duyet/.",
    )
    args = parser.parse_args()

    cfg = load_config()
    paths = resolve_drive_paths(cfg)
    ensure_drive_folders(paths)
    logger = setup_logger(
        "publish_to_game",
        log_path=paths["staging_data"].parent / cfg["watcher"]["log_file"],
    )

    if args.all:
        gifs = sorted(paths["approved"].glob("*.gif"))
        if not gifs:
            logger.info("Không có file .gif nào trong 05_Da_Duyet/.")
            return
        for gf in gifs:
            try:
                publish_approved_gif(gf, cfg=cfg, logger=logger)
            except Exception:
                pass
        return

    if not args.gif:
        parser.error("Hãy truyền đường dẫn file .gif hoặc dùng --all.")

    target = Path(args.gif)
    if not target.is_file():
        candidate = paths["approved"] / args.gif
        if candidate.is_file():
            target = candidate
    publish_approved_gif(target, cfg=cfg, logger=logger)


if __name__ == "__main__":
    main()
