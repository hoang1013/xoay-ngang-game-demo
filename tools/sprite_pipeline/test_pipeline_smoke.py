"""
Tự kiểm thử khép kín (End-to-End Dry Run) cho toàn bộ pipeline Spritesheet 2D:
1. Tạo video giả lập `2slot__testfrog_testspider__idle.mp4` trên nền xám #808080
   và thả trực tiếp vào `01_Input_Videos/` trong Google DriveSync.
2. Chạy `process_batch.py` -> xác nhận 2 file GIF được tạo trong `04_Cho_Duyet/`
   và video gốc chuyển vào `01_Input_Videos/_processed/`.
3. Copy 1 GIF sang `05_Da_Duyet/testfrog_idle__drop_1.gif` -> chạy `publish_to_game.py`
   -> xác nhận PNG tối ưu vào `app/src/main/assets/animals/testfrog/idle.png`,
   `animals_manifest.json` được merge đúng và GIF chuyển sang `07_Da_Nhap_Game/`.
4. Tự động dọn sạch toàn bộ file test (`testfrog`, `testspider`) và khôi phục
   nguyên vẹn `animals_manifest.json` trong khối `finally`.
"""

from __future__ import annotations

import argparse
import json
import shutil
import subprocess
import sys
import time
from pathlib import Path

import cv2
import numpy as np
from PIL import Image

from pipeline_common import (
    BASE_DIR,
    ensure_drive_folders,
    load_config,
    resolve_drive_paths,
)


def _draw_cartoon_frog(frame: np.ndarray, cx: int, cy: int, bob: int) -> None:
    y = cy - bob
    # Hai chân sau
    cv2.ellipse(frame, (cx - 120, y + 115), (58, 34), -15, 0, 360, (35, 165, 55), -1)
    cv2.ellipse(frame, (cx - 120, y + 115), (58, 34), -15, 0, 360, (20, 80, 25), 5)
    cv2.ellipse(frame, (cx + 120, y + 115), (58, 34), 15, 0, 360, (35, 165, 55), -1)
    cv2.ellipse(frame, (cx + 120, y + 115), (58, 34), 15, 0, 360, (20, 80, 25), 5)

    # Thân ếch xanh tròn + bụng kem
    cv2.ellipse(frame, (cx, y + 30), (145, 125), 0, 0, 360, (55, 200, 75), -1)
    cv2.ellipse(frame, (cx, y + 30), (145, 125), 0, 0, 360, (20, 80, 25), 6)
    cv2.ellipse(frame, (cx, y + 58), (92, 72), 0, 0, 360, (180, 242, 185), -1)

    # Hai mắt lồi to
    for ex in (cx - 65, cx + 65):
        cv2.circle(frame, (ex, y - 92), 48, (55, 200, 75), -1)
        cv2.circle(frame, (ex, y - 92), 48, (20, 80, 25), 5)
        cv2.circle(frame, (ex, y - 92), 34, (255, 255, 255), -1)
        cv2.circle(frame, (ex, y - 90), 16, (20, 20, 20), -1)
        cv2.circle(frame, (ex - 6, y - 98), 6, (255, 255, 255), -1)

    # Má hồng & miệng cười
    cv2.circle(frame, (cx - 95, y + 12), 20, (145, 145, 245), -1)
    cv2.circle(frame, (cx + 95, y + 12), 20, (145, 145, 245), -1)
    cv2.ellipse(frame, (cx, y + 5), (55, 25), 0, 10, 170, (20, 80, 25), 5)


def _draw_cartoon_spider(frame: np.ndarray, cx: int, cy: int, bob: int) -> None:
    y = cy - bob
    # 6 chân nhện đậm rõ nét
    for side in (-1, 1):
        for dy_leg, spread in ((-20, 195), (20, 210), (65, 185)):
            pts = np.array(
                [
                    [cx + side * 80, y + dy_leg],
                    [cx + side * (spread - 35), y + dy_leg - 45],
                    [cx + side * spread, y + dy_leg + 40],
                ],
                dtype=np.int32,
            )
            cv2.polylines(frame, [pts], False, (45, 22, 65), 16)

    # Thân nhện tím đậm có viền tối
    cv2.circle(frame, (cx, y + 15), 125, (145, 75, 165), -1)
    cv2.circle(frame, (cx, y + 15), 125, (45, 22, 65), 6)

    # Hai mắt to dễ thương
    for ex in (cx - 42, cx + 42):
        cv2.circle(frame, (ex, y - 10), 30, (255, 255, 255), -1)
        cv2.circle(frame, (ex, y - 10), 30, (35, 15, 45), 4)
        cv2.circle(frame, (ex, y - 8), 14, (20, 20, 20), -1)
        cv2.circle(frame, (ex - 5, y - 14), 5, (255, 255, 255), -1)

    cv2.ellipse(frame, (cx, y + 48), (36, 16), 0, 10, 170, (35, 15, 45), 5)


def _load_sprite_frames(sheet_path: Path, cols: int, rows: int, target_h: int = 560) -> list[Image.Image]:
    if not sheet_path.is_file():
        return []
    with Image.open(sheet_path) as im:
        rgba = im.convert("RGBA")
    cw = rgba.width // cols
    ch = rgba.height // rows
    frames: list[Image.Image] = []
    for r in range(rows):
        for c in range(cols):
            cell = rgba.crop((c * cw, r * ch, (c + 1) * cw, (r + 1) * ch))
            scale = target_h / float(max(1, ch))
            nw = max(1, int(round(cw * scale)))
            nh = max(1, int(round(ch * scale)))
            frames.append(cell.resize((nw, nh), Image.Resampling.LANCZOS))
    return frames


def generate_mock_2slot_video(out_mp4: Path) -> None:
    out_mp4.parent.mkdir(parents=True, exist_ok=True)
    writer = cv2.VideoWriter(
        str(out_mp4),
        cv2.VideoWriter_fourcc(*"mp4v"),
        20.0,
        (1920, 1080),
    )
    if not writer.isOpened():
        raise RuntimeError(f"Không thể tạo video giả lập: {out_mp4}")

    repo_root = BASE_DIR.parent.parent
    left_frames = _load_sprite_frames(repo_root / "public" / "assets" / "Frog" / "Jump.png", 5, 5, target_h=560)
    right_frames = _load_sprite_frames(repo_root / "public" / "assets" / "Squirl" / "Jump.png", 2, 2, target_h=520)

    try:
        for idx in range(30):
            if left_frames and right_frames:
                canvas = Image.new("RGBA", (1920, 1080), (128, 128, 128, 255))
                lf = left_frames[idx % len(left_frames)]
                rf = right_frames[(idx // 2) % len(right_frames)]
                bob_l = int(round(24 * abs(np.sin(idx / 4.2))))
                bob_r = int(round(22 * abs(np.cos(idx / 4.2))))
                canvas.alpha_composite(lf, (480 - lf.width // 2, 860 - lf.height - bob_l))
                canvas.alpha_composite(rf, (1440 - rf.width // 2, 860 - rf.height - bob_r))
                frame = np.array(canvas.convert("RGB"))[:, :, ::-1].copy()
            else:
                frame = np.full((1080, 1920, 3), 128, dtype=np.uint8)  # #808080
                bob_left = int(round(36 * abs(np.sin(idx / 4.2))))
                bob_right = int(round(32 * abs(np.cos(idx / 4.2))))
                _draw_cartoon_frog(frame, cx=480, cy=640, bob=bob_left)
                _draw_cartoon_spider(frame, cx=1440, cy=630, bob=bob_right)
            writer.write(frame)
    finally:
        writer.release()


def _safe_remove(target: Path) -> None:
    for attempt in range(5):
        try:
            if target.is_dir():
                shutil.rmtree(target)
            elif target.exists():
                target.unlink()
            return
        except OSError:
            time.sleep(0.35 * (attempt + 1))


def run_smoke_test(use_rembg: bool = True) -> None:
    cfg = load_config()
    paths = resolve_drive_paths(cfg)
    ensure_drive_folders(paths)

    manifest_path = paths["manifest_path"]
    original_manifest_bytes = (
        manifest_path.read_bytes() if manifest_path.is_file() else None
    )

    video_name = "2slot__testfrog_testspider__idle.mp4"
    input_video = paths["input_videos"] / video_name
    processed_video = paths["processed_videos"] / video_name
    gif_frog = paths["pending_review"] / "testfrog_idle.gif"
    gif_spider = paths["pending_review"] / "testspider_idle.gif"
    approved_gif = paths["approved"] / "testfrog_idle__drop_1.gif"
    imported_gif = paths["imported_to_game"] / "testfrog_idle__drop_1.gif"

    stage_frog = paths["staging_data"] / "testfrog_idle"
    stage_spider = paths["staging_data"] / "testspider_idle"
    game_frog_dir = paths["game_assets_dir"] / "testfrog"
    game_spider_dir = paths["game_assets_dir"] / "testspider"

    try:
        print(f"[1/4] Tạo video giả lập -> {input_video}")
        generate_mock_2slot_video(input_video)
        assert input_video.is_file(), "Không tìm thấy video giả lập vừa tạo."

        print("[2/4] Chạy process_batch.py ...")
        cmd_batch = [sys.executable, str(BASE_DIR / "process_batch.py"), str(input_video)]
        if not use_rembg:
            cmd_batch.append("--no-rembg")
        res_batch = subprocess.run(
            cmd_batch,
            cwd=str(BASE_DIR),
            capture_output=True,
            text=True,
            check=False,
        )
        if res_batch.returncode != 0:
            raise AssertionError(
                f"process_batch.py thất bại (code={res_batch.returncode}):\n"
                f"{res_batch.stdout}\n{res_batch.stderr}"
            )

        assert gif_frog.is_file(), f"Thiếu GIF duyệt: {gif_frog}"
        assert gif_spider.is_file(), f"Thiếu GIF duyệt: {gif_spider}"
        assert processed_video.is_file(), f"Video gốc chưa chuyển vào _processed: {processed_video}"
        assert not input_video.exists(), "Video gốc vẫn còn trong 01_Input_Videos/"

        with Image.open(gif_frog) as gim:
            orig_frames = getattr(gim, "n_frames", 1)
            assert gim.size == (320, 320), f"GIF sai kích thước: {gim.size}"
            assert orig_frames > 1, f"GIF phải có nhiều hơn 1 frame (hiện có {orig_frames})"

        frog_frames = sorted((stage_frog / "frames").glob("frame_*.png"))
        spider_frames = sorted((stage_spider / "frames").glob("frame_*.png"))
        assert len(frog_frames) == orig_frames and len(spider_frames) > 1
        print(f"    -> OK: 2 GIF đã xuất ({orig_frames} frames mỗi con), video đã vào _processed/")

        print("[3/4] Giả lập duyệt & bỏ frame #1 -> chạy publish_to_game.py ...")
        shutil.copy2(gif_frog, approved_gif)
        cmd_pub = [sys.executable, str(BASE_DIR / "publish_to_game.py"), str(approved_gif)]
        res_pub = subprocess.run(
            cmd_pub,
            cwd=str(BASE_DIR),
            capture_output=True,
            text=True,
            check=False,
        )
        if res_pub.returncode != 0:
            raise AssertionError(
                f"publish_to_game.py thất bại (code={res_pub.returncode}):\n"
                f"{res_pub.stdout}\n{res_pub.stderr}"
            )

        game_png = game_frog_dir / "idle.png"
        assert game_png.is_file(), f"Thiếu spritesheet game: {game_png}"
        expected_frames = orig_frames - 1
        with Image.open(game_png) as out_im:
            assert out_im.size == (160 * expected_frames, 160), f"Sai kích thước PNG: {out_im.size}"
            arr = np.array(out_im.convert("RGBA"))
            assert int(arr[:, :, 3].min()) == 0, "Spritesheet phải giữ nền trong suốt."
            assert int((arr[:, :, 3] >= 110).sum()) > 100, "Spritesheet không có pixel nhân vật."

        updated_manifest = json.loads(manifest_path.read_text(encoding="utf-8"))
        for legacy in ("frog_green", "sparrow", "wild_boar", "squirrel", "woodpecker"):
            assert legacy in updated_manifest["animals"], f"Mất loài cũ '{legacy}' khỏi manifest!"

        clip_entry = updated_manifest["animals"]["testfrog"]["states"]["idle"]
        assert clip_entry["sheet"] == "testfrog/idle.png"
        assert clip_entry["frameWidth"] == 160 and clip_entry["frameHeight"] == 160
        assert clip_entry["frameCount"] == expected_frames
        assert clip_entry["pivot"] == {"x": 0.5, "y": 1.0}

        assert imported_gif.is_file(), f"GIF chưa chuyển sang 07_Da_Nhap_Game: {imported_gif}"
        assert not approved_gif.exists(), "GIF vẫn còn trong 05_Da_Duyet/"
        print(
            f"    -> OK: Đã nhập testfrog.idle ({expected_frames} frames), "
            f"cập nhật animals_manifest.json và chuyển GIF sang 07_Da_Nhap_Game/"
        )

    finally:
        print("[4/4] Dọn sạch toàn bộ dữ liệu test và khôi phục animals_manifest.json ...")
        for p in (
            input_video,
            processed_video,
            gif_frog,
            gif_spider,
            approved_gif,
            imported_gif,
            paths["needs_fix"] / video_name,
            paths["needs_fix"] / "2slot__testfrog_testspider__idle_error.txt",
            paths["needs_fix"] / "testfrog_idle__drop_1.gif",
            paths["needs_fix"] / "testfrog_idle__drop_1_error.txt",
            stage_frog,
            stage_spider,
            game_frog_dir,
            game_spider_dir,
        ):
            _safe_remove(p)

        if original_manifest_bytes is not None:
            manifest_path.write_bytes(original_manifest_bytes)
        elif manifest_path.exists():
            _safe_remove(manifest_path)

    print("SMOKE TEST KHÉP KÍN ĐẠT 100% VÀ ĐÃ DỌN SẠCH HIỆN TRẠNG!")


def main() -> None:
    parser = argparse.ArgumentParser(
        description="End-to-end smoke test cho pipeline Spritesheet 2D."
    )
    parser.add_argument(
        "--no-rembg",
        action="store_true",
        help="Tắt rembg (chỉ dùng nếu máy hoàn toàn offline chưa tải weight isnet-anime).",
    )
    args = parser.parse_args()
    run_smoke_test(use_rembg=not args.no_rembg)


if __name__ == "__main__":
    main()
