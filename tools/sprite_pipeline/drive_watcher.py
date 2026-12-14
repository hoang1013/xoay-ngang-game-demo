"""
Trình theo dõi nền Google Drive (chạy 100% offline trên PC, 0 token):
- Tự tạo đủ 5 thư mục đồng bộ + 01_Input_Videos/_processed khi khởi động.
- Quét 01_Input_Videos/ (.mp4) và 05_Da_Duyet/ (.gif) định kỳ mỗi 5 giây.
- Chống lỗi đồng bộ dở dang: chỉ xử lý khi kích thước file giữ nguyên >= 3 giây liên tiếp.
- Ghi log ra terminal và tools/sprite_pipeline/pipeline.log; bọc try/except chống văng tắt.
"""

from __future__ import annotations

import argparse
import time
from pathlib import Path
from typing import Any

from pipeline_common import (
    BASE_DIR,
    ensure_drive_folders,
    load_config,
    resolve_drive_paths,
    resolve_ffmpeg_exe,
    setup_logger,
)
from process_batch import process_video_file
from publish_to_game import publish_approved_gif

TEMP_EXTENSIONS = {".tmp", ".part", ".crdownload", ".partial"}


def _is_candidate_file(path: Path, expected_ext: str) -> bool:
    if not path.is_file():
        return False
    name = path.name
    if name.startswith(".") or name.startswith("~"):
        return False
    suffix = path.suffix.lower()
    if suffix in TEMP_EXTENSIONS:
        return False
    return suffix == expected_ext


def _can_open_for_read(path: Path) -> bool:
    try:
        with path.open("rb") as f:
            f.read(16)
        return True
    except OSError:
        return False


class FileStabilityTracker:
    """Theo dõi kích thước file qua nhiều chu kỳ quét để đảm bảo Drive đã sync xong."""

    def __init__(self, required_stable_sec: float = 3.0) -> None:
        self.required_stable_sec = max(0.0, float(required_stable_sec))
        self._records: dict[str, tuple[int, float]] = {}

    def update_and_check_ready(
        self, path: Path, now: float | None = None
    ) -> bool:
        ts = time.monotonic() if now is None else now
        key = str(path)
        try:
            size = path.stat().st_size
        except OSError:
            self._records.pop(key, None)
            return False

        if size <= 0:
            self._records.pop(key, None)
            return False

        prev = self._records.get(key)
        if prev is None or prev[0] != size:
            self._records[key] = (size, ts)
            return False

        elapsed = ts - prev[1]
        if elapsed < self.required_stable_sec:
            return False

        return _can_open_for_read(path)

    def forget(self, path: Path) -> None:
        self._records.pop(str(path), None)

    def prune_missing(self, active_keys: set[str]) -> None:
        for k in list(self._records.keys()):
            if k not in active_keys:
                self._records.pop(k, None)


def scan_once(
    cfg: dict[str, Any],
    paths: dict[str, Path],
    tracker: FileStabilityTracker,
    logger: Any,
    use_rembg: bool = True,
) -> dict[str, int]:
    ensure_drive_folders(paths)
    active_keys: set[str] = set()
    videos_processed = 0
    gifs_published = 0

    # 1. Quét 01_Input_Videos/ cho .mp4
    mp4_files = sorted(
        p for p in paths["input_videos"].iterdir() if _is_candidate_file(p, ".mp4")
    )
    for mp4 in mp4_files:
        active_keys.add(str(mp4))
        if tracker.update_and_check_ready(mp4):
            try:
                process_video_file(
                    mp4,
                    cfg=cfg,
                    drive_dir_override=paths["root"],
                    staging_dir_override=paths["staging_data"],
                    use_rembg=use_rembg,
                    logger=logger,
                )
                videos_processed += 1
            except Exception as exc:
                logger.error(f"Xử lý video '{mp4.name}' thất bại: {exc}")
            finally:
                tracker.forget(mp4)

    # 2. Quét 05_Da_Duyet/ cho .gif
    gif_files = sorted(
        p for p in paths["approved"].iterdir() if _is_candidate_file(p, ".gif")
    )
    for gif in gif_files:
        active_keys.add(str(gif))
        if tracker.update_and_check_ready(gif):
            try:
                publish_approved_gif(
                    gif,
                    cfg=cfg,
                    drive_dir_override=paths["root"],
                    staging_dir_override=paths["staging_data"],
                    game_assets_override=paths["game_assets_dir"],
                    manifest_override=paths["manifest_path"],
                    logger=logger,
                )
                gifs_published += 1
            except Exception as exc:
                logger.error(f"Nạp GIF '{gif.name}' thất bại: {exc}")
            finally:
                tracker.forget(gif)

    tracker.prune_missing(active_keys)
    return {
        "videos_processed": videos_processed,
        "gifs_published": gifs_published,
    }


def main() -> None:
    parser = argparse.ArgumentParser(
        description="Watcher chạy nền canh thư mục Google Drive cho pipeline Spritesheet 2D."
    )
    parser.add_argument(
        "--once",
        action="store_true",
        help="Khởi tạo thư mục, quét 1 lượt rồi thoát.",
    )
    parser.add_argument(
        "--drive-dir",
        default=None,
        help="Ghi đè đường dẫn thư mục gốc Google Drive Sync.",
    )
    args = parser.parse_args()

    cfg = load_config()
    watcher_cfg = cfg.get("watcher", {})
    poll_interval = float(watcher_cfg.get("poll_interval_sec", 5.0))
    stable_sec = float(watcher_cfg.get("stable_size_sec", 3.0))
    log_path = BASE_DIR / str(watcher_cfg.get("log_file", "pipeline.log"))
    logger = setup_logger("drive_watcher", log_path=log_path)

    paths = resolve_drive_paths(cfg, drive_dir_override=args.drive_dir)
    ensure_drive_folders(paths)

    try:
        ffmpeg_exe = resolve_ffmpeg_exe(cfg)
    except Exception as exc:
        ffmpeg_exe = f"CHƯA TÌM THẤY ({exc})"

    logger.info("=== KHỞI ĐỘNG DRIVE WATCHER (CÂY TRI THỨC) ===")
    logger.info(f"Google Drive Sync : {paths['root']}")
    logger.info(f"Game Assets Dir   : {paths['game_assets_dir']}")
    logger.info(f"Manifest Path     : {paths['manifest_path']}")
    logger.info(f"FFmpeg Binary     : {ffmpeg_exe}")
    logger.info(f"Chu kỳ quét       : {poll_interval}s | Chờ ổn định file: {stable_sec}s")
    logger.info("Nhấn Ctrl+C để dừng watcher.")

    tracker = FileStabilityTracker(required_stable_sec=stable_sec)

    if args.once:
        summary = scan_once(cfg=cfg, paths=paths, tracker=tracker, logger=logger)
        logger.info(f"Hoàn tất quét 1 lượt: {summary}")
        return

    while True:
        try:
            scan_once(cfg=cfg, paths=paths, tracker=tracker, logger=logger)
        except KeyboardInterrupt:
            logger.info("Đã nhận Ctrl+C — dừng Drive Watcher.")
            break
        except Exception as loop_exc:
            logger.error(f"Lỗi vòng lặp watcher (tiếp tục chạy): {loop_exc}")

        try:
            time.sleep(poll_interval)
        except KeyboardInterrupt:
            logger.info("Đã nhận Ctrl+C — dừng Drive Watcher.")
            break


if __name__ == "__main__":
    main()
