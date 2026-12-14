"""
Tiện ích dùng chung cho hệ thống xử lý video spritesheet & đồng bộ Google Drive
của dự án Cây Tri Thức (100% offline trên PC, 0 token).
"""

from __future__ import annotations

import json
import logging
import os
import re
import shutil
import threading
import time
from pathlib import Path
from typing import Any

BASE_DIR = Path(__file__).resolve().parent
CONFIG_PATH = BASE_DIR / "config.json"

_REMBG_LOCK = threading.Lock()
_REMBG_SESSIONS: dict[str, Any] = {}

KNOWN_STATES = {
    "idle",
    "hop",
    "walk",
    "walk_rear34",
    "walk_side",
    "walk_front",
    "walk_front34",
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


def load_config(config_path: Path | None = None) -> dict[str, Any]:
    target = config_path or CONFIG_PATH
    with target.open("r", encoding="utf-8") as f:
        return json.load(f)


def resolve_project_path(raw_path: str | Path) -> Path:
    p = Path(raw_path)
    if p.is_absolute():
        return p.resolve()
    return (BASE_DIR / p).resolve()


def resolve_drive_paths(
    cfg: dict[str, Any],
    drive_dir_override: str | Path | None = None,
    staging_dir_override: str | Path | None = None,
    game_assets_override: str | Path | None = None,
    manifest_override: str | Path | None = None,
) -> dict[str, Path]:
    paths_cfg = cfg.get("paths", {})
    sub_cfg = cfg.get("drive_subfolders", {})

    raw_drive = (
        drive_dir_override
        if drive_dir_override is not None
        else paths_cfg.get("drive_sync_dir", "")
    )
    if not str(raw_drive).strip():
        raise ValueError(
            "Chưa cấu hình 'paths.drive_sync_dir' trong tools/sprite_pipeline/config.json."
        )
    root = resolve_project_path(str(raw_drive))

    input_name = sub_cfg.get("input_videos", "01_Input_Videos")
    processed_name = sub_cfg.get("processed_videos", "01_Input_Videos/_processed")
    pending_name = sub_cfg.get("pending_review", "04_Cho_Duyet")
    approved_name = sub_cfg.get("approved", "05_Da_Duyet")
    needs_fix_name = sub_cfg.get("needs_fix", "06_Can_Sua_Hoac_Bo")
    imported_name = sub_cfg.get("imported_to_game", "07_Da_Nhap_Game")

    staging_raw = (
        staging_dir_override
        if staging_dir_override is not None
        else paths_cfg.get("staging_data", "_staging_data")
    )
    game_assets_raw = (
        game_assets_override
        if game_assets_override is not None
        else paths_cfg.get(
            "game_assets_dir",
            paths_cfg.get("android_animals_dir", "../../app/src/main/assets/animals"),
        )
    )
    manifest_raw = (
        manifest_override
        if manifest_override is not None
        else paths_cfg.get(
            "manifest_path",
            paths_cfg.get(
                "android_manifest", "../../app/src/main/assets/animals/animals_manifest.json"
            ),
        )
    )
    grass_raw = paths_cfg.get(
        "grass_bg_image", "../../app/src/main/res/drawable-nodpi/bg_ground_meadow_center.png"
    )

    return {
        "root": root,
        "input_videos": root / input_name,
        "processed_videos": root / processed_name,
        "pending_review": root / pending_name,
        "approved": root / approved_name,
        "needs_fix": root / needs_fix_name,
        "imported_to_game": root / imported_name,
        "staging_data": resolve_project_path(staging_raw),
        "game_assets_dir": resolve_project_path(game_assets_raw),
        "manifest_path": resolve_project_path(manifest_raw),
        "grass_bg_image": resolve_project_path(grass_raw),
    }


def ensure_drive_folders(paths: dict[str, Path]) -> None:
    keys = (
        "root",
        "input_videos",
        "processed_videos",
        "pending_review",
        "approved",
        "needs_fix",
        "imported_to_game",
        "staging_data",
    )
    for k in keys:
        if k in paths:
            paths[k].mkdir(parents=True, exist_ok=True)


def resolve_ffmpeg_exe(cfg: dict[str, Any]) -> str:
    vp = cfg.get("video_pipeline", {})
    configured = str(vp.get("ffmpeg_exe", "")).strip()
    if configured:
        p = resolve_project_path(configured)
        if p.is_file():
            return str(p)
        found = shutil.which(configured)
        if found:
            return found

    system_ffmpeg = shutil.which("ffmpeg")
    if system_ffmpeg:
        return system_ffmpeg

    try:
        import imageio_ffmpeg

        exe = imageio_ffmpeg.get_ffmpeg_exe()
        if exe and Path(exe).is_file():
            return exe
    except Exception as exc:
        raise RuntimeError(
            f"Không tìm thấy ffmpeg trong PATH và không nạp được imageio-ffmpeg ({exc})."
        ) from exc

    raise RuntimeError(
        "Không tìm thấy FFmpeg. Hãy cài FFmpeg vào PATH hoặc cài imageio-ffmpeg trong .venv."
    )


def setup_logger(name: str, log_path: Path | None = None) -> logging.Logger:
    logger = logging.getLogger(name)
    logger.setLevel(logging.INFO)
    logger.propagate = False

    if logger.handlers:
        return logger

    formatter = logging.Formatter(
        fmt="%(asctime)s [%(levelname)s] %(name)s: %(message)s",
        datefmt="%Y-%m-%d %H:%M:%S",
    )

    stream_handler = logging.StreamHandler()
    stream_handler.setFormatter(formatter)
    logger.addHandler(stream_handler)

    target_log = log_path or (BASE_DIR / "pipeline.log")
    target_log.parent.mkdir(parents=True, exist_ok=True)
    file_handler = logging.FileHandler(target_log, mode="a", encoding="utf-8")
    file_handler.setFormatter(formatter)
    logger.addHandler(file_handler)

    return logger


def sanitize_slug(raw: str, fallback: str = "item") -> str:
    cleaned = re.sub(r"[^a-zA-Z0-9_-]+", "_", raw.strip())
    cleaned = re.sub(r"_+", "_", cleaned).strip("_-").lower()
    return cleaned or fallback


def split_asset_key(asset_key: str) -> tuple[str, str]:
    """
    Tách `<animal_id>_<state>` an toàn:
    - `frog_hop` -> `("frog", "hop")`
    - `white_rabbit_hop` -> `("white_rabbit", "hop")`
    - `frog` -> `("frog", "idle")`
    """
    cleaned = sanitize_slug(asset_key, fallback="animal_idle")
    parts = [p for p in cleaned.split("_") if p]
    if len(parts) <= 1:
        return (parts[0] if parts else "animal"), "idle"

    last = parts[-1]
    if last in KNOWN_STATES or re.fullmatch(r"pose\d*", last) or len(parts) == 2:
        animal_id = "_".join(parts[:-1])
        return (animal_id or "animal"), last

    return "_".join(parts[:-1]), last


def safe_move_file(src: Path, dst_dir: Path, max_retries: int = 5) -> Path:
    """
    Di chuyển file an toàn (hỗ trợ khác ổ đĩa như C: <-> G: Google Drive)
    và retry nhẹ nếu Google Drive Desktop đang giữ lock ngắn.
    """
    dst_dir.mkdir(parents=True, exist_ok=True)
    dst_path = dst_dir / src.name
    tmp_path = dst_dir / f".{src.name}.{os.getpid()}.tmp"

    last_err: Exception | None = None
    for attempt in range(max_retries):
        try:
            if tmp_path.exists():
                tmp_path.unlink()
            shutil.copy2(str(src), str(tmp_path))
            os.replace(str(tmp_path), str(dst_path))
            src.unlink()
            return dst_path
        except PermissionError as exc:
            last_err = exc
            time.sleep(0.5 * (attempt + 1))
        except Exception as exc:
            last_err = exc
            if tmp_path.exists():
                try:
                    tmp_path.unlink()
                except OSError:
                    pass
            time.sleep(0.3)

    raise RuntimeError(f"Không thể di chuyển '{src}' sang '{dst_dir}': {last_err}")


def get_rembg_session(model_name: str = "isnet-anime") -> Any:
    """Singleton lazy-load session rembg dùng chung cả batch (CPU mặc định)."""
    with _REMBG_LOCK:
        cached = _REMBG_SESSIONS.get(model_name)
        if cached is not None:
            return cached
        import rembg

        try:
            session = rembg.new_session(
                model_name, providers=["CPUExecutionProvider"]
            )
        except TypeError:
            session = rembg.new_session(model_name)
        _REMBG_SESSIONS[model_name] = session
        return session
