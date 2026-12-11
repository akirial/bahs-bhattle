"""Makes the placeholder voice lines in src/main/resources/assets/perftweaks/sounds/voice/.

Uses the Kokoro text-to-speech model (runs offline on a CPU). Setup, once:

    python3 -m venv venv && venv/bin/pip install kokoro-onnx soundfile
    # model files from https://github.com/thewh1teagle/kokoro-onnx/releases/tag/model-files-v1.0
    #   kokoro-v1.0.onnx and voices-v1.0.bin, into a folder of your choice

Then, with ffmpeg installed:

    venv/bin/python tools/make_voice_lines.py <model folder> [voice]

The voice defaults to am_puck (a goofy guy). af_heart is a cheerful lady. Edit LINES to change what they say:
text pieces with pauses (in seconds) between them, for comic timing.
"""
import os
import subprocess
import sys
import tempfile

import numpy as np
import soundfile as sf
from kokoro_onnx import Kokoro

LINES = {
    "breathe": ["Ope! Hey! Don't forget to breathe!", 0.35, "It's E. You press E.", 0.6, "Every few seconds.", 0.55, "Forever."],
    "forgot": ["Wow.", 0.6, "You forgot to breathe.", 0.8, "Incredible."],
    "laces": ["Uh oh! Your shoe's untied!", 0.3, "Crouch, look down, and hold G!", 0.5, "Before you trip."],
    "trip": ["Oof!", 0.3, "That must have hurt."],
    "tiny": ["Whoa!", 0.25, "Why are you so tiny?", 0.45, "Build it out of real blocks, then jump in the middle to grab it!"],
}
# Lines sped up into a chipmunk voice.
CHIPMUNK = {"tiny"}

OUT = os.path.join(os.path.dirname(__file__), "..", "src", "main", "resources", "assets", "perftweaks", "sounds", "voice")


def main():
    model_dir = sys.argv[1]
    voice = sys.argv[2] if len(sys.argv) > 2 else "am_puck"
    kokoro = Kokoro(os.path.join(model_dir, "kokoro-v1.0.onnx"), os.path.join(model_dir, "voices-v1.0.bin"))
    os.makedirs(OUT, exist_ok=True)
    with tempfile.TemporaryDirectory() as tmp:
        for name, parts in LINES.items():
            pieces, rate = [], 24000
            for part in parts:
                if isinstance(part, float):
                    pieces.append(np.zeros(int(part * rate), dtype=np.float32))
                else:
                    samples, rate = kokoro.create(part, voice=voice, speed=1.0, lang="en-us")
                    pieces.append(samples.astype(np.float32))
            wav = os.path.join(tmp, name + ".wav")
            sf.write(wav, np.concatenate(pieces), rate)
            speed = f"asetrate={rate}*1.3,aresample={rate}," if name in CHIPMUNK else ""
            subprocess.run(["ffmpeg", "-y", "-loglevel", "error", "-i", wav,
                            "-af", speed + "loudnorm=I=-16:TP=-1.5:LRA=11,aresample=44100",
                            "-ac", "1", "-c:a", "libvorbis", "-q:a", "5", os.path.join(OUT, name + ".ogg")], check=True)
            print("made", name)


if __name__ == "__main__":
    main()
