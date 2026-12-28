# /// script
# requires-python = ">=3.10"
# dependencies = ["sherpa-onnx==2.0.4", "numpy"]
# ///
"""Uji transcript offline. Letak audio dalam audio/, kemudian: uv run transcribe.py

Selepas betulkan salinan transcript: uv run transcribe.py --banding hasil/x.txt hasil/x-betul.txt
"""
import re
import subprocess
import sys
import time
from pathlib import Path

SINI = Path(__file__).parent
KADAR = 16_000


def perkataan(teks: str) -> list[str]:
    teks = re.sub(r"^\[[\d:]+\]", " ", teks, flags=re.M).lower().replace("’", "'")
    return re.findall(r"[^\W_]+(?:'[^\W_]+)*", teks)


def kadar_salah(betul: list[str], hasil: list[str]) -> float:
    """WER: bilangan perkataan tersalah, tertinggal atau terlebih, dibahagi perkataan sebenar."""
    baris = list(range(len(hasil) + 1))
    for i, b in enumerate(betul, 1):
        sudut, baris[0] = baris[0], i
        for j, h in enumerate(hasil, 1):
            sudut, baris[j] = baris[j], min(baris[j] + 1, baris[j - 1] + 1, sudut + (b != h))
    return baris[-1] / max(len(betul), 1)


def baca_audio(fail: Path):
    import numpy as np

    r = subprocess.run(["ffmpeg", "-v", "error", "-i", str(fail), "-ac", "1", "-ar", str(KADAR), "-f", "f32le", "-"], capture_output=True)
    if r.returncode or not r.stdout:
        sys.exit(f"Tak dapat baca {fail.name}: {r.stderr.decode(errors='replace').strip() or 'tiada audio'}")
    return np.frombuffer(r.stdout, np.float32)


def muat():
    import sherpa_onnx as so

    m = SINI / "model"
    # satu thread, supaya kelajuan lebih dekat dengan phone
    return so.OfflineRecognizer.from_transducer(
        encoder=str(m / "encoder.int8.onnx"), decoder=str(m / "decoder.int8.onnx"), joiner=str(m / "joiner.int8.onnx"),
        tokens=str(m / "tokens.txt"), num_threads=1, sample_rate=KADAR, feature_dim=80, decoding_method="greedy_search")


def potong(audio, paling_pendek=8, paling_panjang=20):
    """Potong pada saat paling senyap. Tiada audio dibuang: VAD Silero hilangkan suara perlahan (WER 26.9% lawan 15.0%)."""
    import numpy as np

    mula, bingkai = 0, KADAR // 10
    while len(audio) - mula > paling_panjang * KADAR:
        dari = mula + paling_pendek * KADAR
        tenaga = (audio[dari : mula + paling_panjang * KADAR].reshape(-1, bingkai) ** 2).mean(1)
        akhir = dari + int(np.convolve(tenaga, np.ones(5), "same").argmin()) * bingkai + bingkai // 2
        yield mula, audio[mula:akhir]
        mula = akhir
    yield mula, audio[mula:]


def transcribe(audio, kenal):
    for mula, bahagian in potong(audio):
        s = kenal.create_stream()
        s.accept_waveform(KADAR, bahagian)
        kenal.decode_stream(s)
        if s.result.text.strip():
            yield mula / KADAR, s.result.text.strip()


def main():
    sys.stdout.reconfigure(encoding="utf-8")
    if sys.argv[1:2] == ["--banding"]:
        if len(sys.argv) != 4:
            sys.exit("Guna: uv run transcribe.py --banding <hasil.txt> <betul.txt>")
        hasil, betul = (perkataan(Path(p).read_text(encoding="utf-8-sig")) for p in sys.argv[2:])
        print(f"Kadar salah: {kadar_salah(betul, hasil):.1%} daripada {len(betul)} perkataan")
        return
    fail = [Path(p) for p in sys.argv[1:]] or sorted(p for p in (SINI / "audio").glob("*") if p.is_file())
    if not fail:
        sys.exit("Letak fail audio dalam folder audio/ dulu.")
    (SINI / "hasil").mkdir(exist_ok=True)
    kenal = muat()
    for f in fail:
        audio, t = baca_audio(f), time.perf_counter()
        baris = [f"[{int(m) // 60:02d}:{int(m) % 60:02d}] {teks}" for m, teks in transcribe(audio, kenal)]
        lama, panjang = time.perf_counter() - t, len(audio) / KADAR
        keluar = SINI / "hasil" / f"{f.name}.txt"
        keluar.write_text("\n".join(baris) + "\n", encoding="utf-8")
        print("\n".join(baris))
        print(f"\n{f.name}: {panjang / 60:.1f} minit audio, siap dalam {lama:.1f} saat. Disimpan di {keluar}\n")


if __name__ == "__main__":
    assert kadar_salah("saya nak pergi meeting".split(), "saya pergi mating".split()) == 0.5
    assert perkataan("[01:05] Okay, kita don't tunggu.") == ["okay", "kita", "don't", "tunggu"]
    main()
