"""
Munin demo video: drives the emulator with adb, records each scene with screenrecord,
then composes a vertical 1080x1920 video with captions, title and end cards.

Run with the isolated venv (Pillow + imageio-ffmpeg):
  python demo/make_demo.py [--compose-only]
"""
import os, subprocess, sys, threading, time
from PIL import Image, ImageDraw, ImageFilter, ImageFont
import imageio_ffmpeg

ADB = os.path.expandvars(r"%LOCALAPPDATA%\Android\Sdk\platform-tools\adb.exe")
DEV = "emulator-5554"
FF = imageio_ffmpeg.get_ffmpeg_exe()
HERE = os.path.dirname(os.path.abspath(__file__))
WORK = os.path.join(HERE, "build")
OUT = os.path.join(HERE, "Munin-demo.mp4")
ICON = os.path.join(HERE, "..", "design", "icon-c2-512.png")
PKG = "dev.projectcro.munin"
BIRTH = ["--es", "demo_date", "1990-06-15", "--es", "demo_time", "10:30", "--es", "demo_zone", "America/New_York",
         "--es", "demo_blat", "40.71", "--es", "demo_blon", "-74.01", "--es", "demo_frame", "IAU", "--ez", "demo_welcome", "true"]

W, H = 1080, 1920
BG, PURPLE, GOLD, MUTED, WHITE = (13, 13, 13), (155, 89, 182), (212, 175, 55), (141, 135, 148), (255, 255, 255)
FONT_B = r"C:\Windows\Fonts\segoeuib.ttf"
FONT_R = r"C:\Windows\Fonts\segoeui.ttf"
FONT_I = r"C:\Windows\Fonts\segoeuii.ttf"

# Device coordinates (1080x2400 emulator)
NAV = {"moon": (98, 2232), "cycles": (319, 2232), "calendar": (540, 2232), "sky": (760, 2232), "birth": (980, 2232)}
FRAME = {"iau": (655, 211), "sidereal": (788, 211), "tropical": (953, 211)}
GOT_IT = (540, 2212)
SYNODIC_METRIC = (188, 1380)
RELATED_SIDEREAL = (192, 2134)
SLIDER_MID, SLIDER_L, SLIDER_R, SLIDER_Y = 494, 228, 762, 2059
NOW_BTN = (108, 2059)


def adb(*args, check=True):
    return subprocess.run([ADB, "-s", DEV, *args], check=check, capture_output=True, text=True).stdout


def tap(xy): adb("shell", "input", "tap", str(xy[0]), str(xy[1]))
def swipe(a, b, ms): adb("shell", "input", "swipe", str(a[0]), str(a[1]), str(b[0]), str(b[1]), str(ms))
def key(k): adb("shell", "input", "keyevent", str(k))


def record(name, seconds, actions):
    """Record `seconds` of screen while running `actions()` (which should take about that long)."""
    remote = f"/sdcard/{name}.mp4"
    rec = threading.Thread(target=lambda: adb("shell", "screenrecord", "--bit-rate", "16000000", "--time-limit", str(seconds), remote, check=False))
    rec.start()
    time.sleep(0.8)  # recorder warm-up (trimmed later)
    actions()
    rec.join()
    time.sleep(0.5)
    adb("pull", remote, os.path.join(WORK, f"{name}.mp4"))
    adb("shell", "rm", remote)


def launch_fresh():
    adb("shell", "wm", "size", "reset"); adb("shell", "wm", "density", "reset")
    adb("shell", "am", "force-stop", PKG)
    adb("shell", "am", "start", "-n", f"{PKG}/.MainActivity", *BIRTH)
    time.sleep(5)


def screencap(path):
    with open(path, "wb") as f:
        subprocess.run([ADB, "-s", DEV, "exec-out", "screencap", "-p"], stdout=f, check=True)


def capture_cover():
    """The cover glance is static, so a screenshot is used instead of a recording."""
    adb("shell", "wm", "size", "948x1048"); time.sleep(3.5)
    screencap(os.path.join(WORK, "s8.png"))


def capture():
    os.makedirs(WORK, exist_ok=True)
    launch_fresh()
    # 1 welcome lore -> Got it
    record("s1", 6, lambda: (time.sleep(3.4), tap(GOT_IT), time.sleep(1.5)))
    # 2 moon + lunar age
    record("s2", 5, lambda: (time.sleep(1.6), swipe((540, 1500), (540, 1150), 900), time.sleep(1.2), swipe((540, 1150), (540, 1500), 700), time.sleep(0.6)))
    # 3 tap-to-learn chain
    record("s3", 7, lambda: (time.sleep(0.4), tap(SYNODIC_METRIC), time.sleep(2.6), tap(RELATED_SIDEREAL), time.sleep(2.2), key(4), time.sleep(0.8)))
    # 4 time travel: sweep -30 d -> +30 d (two full lunations)
    record("s4", 9, lambda: (time.sleep(0.4), swipe((SLIDER_MID, SLIDER_Y), (SLIDER_L, SLIDER_Y), 500), time.sleep(0.4),
                             swipe((SLIDER_L, SLIDER_Y), (SLIDER_R, SLIDER_Y), 6000), time.sleep(0.6), tap(NOW_BTN), time.sleep(0.6)))
    # 5 cycles dial + frame toggle
    record("s5", 7, lambda: (tap(NAV["cycles"]), time.sleep(2.2), tap(FRAME["sidereal"]), time.sleep(1.6), tap(FRAME["tropical"]), time.sleep(1.6), tap(FRAME["iau"]), time.sleep(0.6)))
    # 6 calendar
    record("s6", 6, lambda: (tap(NAV["calendar"]), time.sleep(2.0), tap((540, 936)), time.sleep(1.0), swipe((540, 1700), (540, 950), 700), time.sleep(1.6)))
    # 7 sky strip + corvus watch
    record("s7", 7, lambda: (tap(NAV["sky"]), time.sleep(1.6), swipe((900, 540), (250, 540), 1400), time.sleep(0.8), swipe((540, 1800), (540, 650), 800), time.sleep(1.8)))
    # 8 cover screen glance
    tap(NAV["moon"]); time.sleep(1.5)
    capture_cover()
    # 9 unfold
    adb("shell", "wm", "size", "reset"); time.sleep(3)
    record("s9", 3, lambda: time.sleep(2.0))


# ------------------------------------------------------------------ compose

def font(path, size): return ImageFont.truetype(path, size)


def centered(d, y, text, f, fill):
    w = d.textlength(text, font=f)
    d.text(((W - w) / 2, y), text, font=f, fill=fill)


def background():
    im = Image.new("RGB", (W, H), BG)
    glow = Image.new("RGB", (W, H), BG)
    gd = ImageDraw.Draw(glow)
    gd.ellipse((W / 2 - 520, 640, W / 2 + 520, 1700), fill=(40, 20, 52))
    return Image.blend(im, glow.filter(ImageFilter.GaussianBlur(160)), 1.0)


def caption_bg(title, sub, path):
    im = background()
    d = ImageDraw.Draw(im)
    centered(d, 92, title, font(FONT_B, 60), WHITE)
    if sub:
        f = font(FONT_R, 36)
        # wrap sub to two lines if long
        words, lines, cur = sub.split(), [], ""
        for w_ in words:
            t = (cur + " " + w_).strip()
            if d.textlength(t, font=f) > W - 140: lines.append(cur); cur = w_
            else: cur = t
        lines.append(cur)
        for i, ln in enumerate(lines):
            centered(d, 182 + i * 48, ln, f, PURPLE if i == 0 else (190, 160, 210))
    im.save(path)


def bezel(path, x, y, w, h, radius, border=14):
    im = Image.new("RGBA", (W, H), (0, 0, 0, 0))
    d = ImageDraw.Draw(im)
    d.rounded_rectangle((x - border, y - border, x + w + border, y + h + border), radius + border, fill=(0, 0, 0, 255), outline=(58, 54, 64, 255), width=3)
    mask = Image.new("L", (W, H), 0)
    ImageDraw.Draw(mask).rounded_rectangle((x, y, x + w, y + h), radius, fill=255)
    alpha = im.getchannel("A")
    alpha.paste(0, mask=mask)
    im.putalpha(alpha)
    im.save(path)


def card(path, lines, icon=True):
    im = background()
    d = ImageDraw.Draw(im)
    y = 560
    if icon and os.path.exists(ICON):
        ic = Image.open(ICON).convert("RGBA").resize((300, 300), Image.LANCZOS)
        m = Image.new("L", ic.size, 0); ImageDraw.Draw(m).rounded_rectangle((0, 0, 300, 300), 70, fill=255)
        im.paste(ic, ((W - 300) // 2, y), m)
        y += 360
    for text, fpath, size, color, gap in lines:
        centered(d, y, text, font(fpath, size), color)
        y += gap
    im.save(path)


def ff(*args):
    subprocess.run([FF, "-hide_banner", "-loglevel", "error", "-y", *args], check=True)


SCENES = [
    # name, duration (s), trim start, title, subtitle
    ("s1", 4.6, 0.9, "Named for Odin's raven of memory", "Munin · “MOO-nin”"),
    ("s2", 4.0, 0.9, "Your age, counted in moons", "Born 15 June 1990"),
    ("s3", 5.8, 0.9, "Tap anything to learn what it means", "40+ definitions, linked together"),
    ("s4", 7.6, 0.9, "Travel through time", "Drag ±30 days and watch the Moon change"),
    ("s5", 5.8, 0.9, "Synodic & sidereal cycles", "Three sky frames: IAU · Sidereal · Tropical"),
    ("s6", 4.8, 0.9, "A calendar kept by the Moon", "Lunar birthdays, moon returns, every phase"),
    ("s7", 5.8, 0.9, "Planets, constellations… and the Crow", "Corvus watch: the Moon visits Corvus only 5 times in 200 years"),
    ("s8", 2.8, 0.9, "Fold it", "A glance on the Galaxy Z Flip cover screen"),
    ("s9", 1.8, 0.7, "Unfold for the full Munin", ""),
]
FADE = 0.35


def compose():
    os.makedirs(WORK, exist_ok=True)
    # phone geometry: 1080x2400 recording scaled to 675x1500
    PW, PH, PX, PY = 675, 1500, (W - 675) // 2, 345
    bezel(os.path.join(WORK, "bezel_phone.png"), PX, PY, PW, PH, 46)
    # cover geometry: 948x1048 recording scaled to 760x840
    CW, CH, CX, CY = 760, 840, (W - 760) // 2, 620
    bezel(os.path.join(WORK, "bezel_cover.png"), CX, CY, CW, CH, 60, border=26)

    parts = []
    card(os.path.join(WORK, "title.png"), [
        ("MUNIN", FONT_B, 120, WHITE, 150),
        ("“MOO-nin” · Odin's raven of memory", FONT_I, 40, PURPLE, 70),
        ("a Project CRO lunar calendar", FONT_R, 36, MUTED, 60),
    ])
    ff("-loop", "1", "-i", os.path.join(WORK, "title.png"), "-t", "2.8", "-r", "30", "-vf", "format=yuv420p", os.path.join(WORK, "p_title.mp4"))
    parts.append(("p_title.mp4", 2.8))

    for name, dur, trim, title, sub in SCENES:
        bg = os.path.join(WORK, f"cap_{name}.png")
        caption_bg(title, sub, bg)
        cover = name == "s8"
        w, h, x, y = (CW, CH, CX, CY) if cover else (PW, PH, PX, PY)
        bz = os.path.join(WORK, "bezel_cover.png" if cover else "bezel_phone.png")
        out = f"p_{name}.mp4"
        # screenrecord only emits frames when the screen changes: fill gaps at 30 fps and hold the
        # last frame before trimming the recorder warm-up, so static scenes keep their length.
        src = ["-loop", "1", "-i", os.path.join(WORK, f"{name}.png")] if cover else ["-i", os.path.join(WORK, f"{name}.mp4")]
        ff("-loop", "1", "-i", bg, *src, "-i", bz,
           "-filter_complex",
           f"[1:v]fps=30,tpad=stop_mode=clone:stop_duration=15,trim=start={trim},setpts=PTS-STARTPTS,scale={w}:{h}[v];"
           f"[0:v][v]overlay={x}:{y}[a];[a][2:v]overlay=0:0,format=yuv420p",
           "-t", str(dur), "-r", "30", os.path.join(WORK, out))
        parts.append((out, dur))

    card(os.path.join(WORK, "end.png"), [
        ("Your age, kept by the Moon.", FONT_B, 58, WHITE, 90),
        ("Fully offline · No permissions · No tracking", FONT_R, 36, PURPLE, 70),
        ("Munin · Project CRO · Curiosity Rejecting Orthodoxy", FONT_R, 34, MUTED, 60),
    ])
    ff("-loop", "1", "-i", os.path.join(WORK, "end.png"), "-t", "3.2", "-r", "30", "-vf", "format=yuv420p", os.path.join(WORK, "p_end.mp4"))
    parts.append(("p_end.mp4", 3.2))

    # crossfade chain
    inputs, chain, offset, last = [], [], 0.0, "0:v"
    for i, (p, _) in enumerate(parts):
        inputs += ["-i", os.path.join(WORK, p)]
    for i in range(1, len(parts)):
        offset += parts[i - 1][1] - FADE
        label = f"x{i}"
        chain.append(f"[{last}][{i}:v]xfade=transition=fade:duration={FADE}:offset={offset:.3f}[{label}]")
        last = label
    total = sum(d for _, d in parts) - FADE * (len(parts) - 1)
    ff(*inputs, "-f", "lavfi", "-t", f"{total:.2f}", "-i", "anullsrc=channel_layout=stereo:sample_rate=48000",
       "-filter_complex", ";".join(chain), "-map", f"[{last}]", "-map", f"{len(parts)}:a",
       "-c:v", "libx264", "-preset", "slow", "-crf", "18", "-pix_fmt", "yuv420p", "-c:a", "aac", "-shortest", "-movflags", "+faststart", OUT)
    print(f"wrote {OUT} ({total:.1f}s)")


if __name__ == "__main__":
    if "--cover-only" in sys.argv:
        os.makedirs(WORK, exist_ok=True)
        adb("shell", "am", "start", "-n", f"{PKG}/.MainActivity"); time.sleep(2)
        tap(NAV["moon"]); time.sleep(1.5)
        capture_cover()
        adb("shell", "wm", "size", "reset")
    elif "--compose-only" not in sys.argv:
        capture()
    compose()
