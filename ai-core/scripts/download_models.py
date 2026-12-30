import os
from pathlib import Path

from huggingface_hub import snapshot_download
from transformers import (
    AutoModel,
    AutoTokenizer,
    WhisperForConditionalGeneration,
    WhisperProcessor,
)

WHISPER_MODEL = os.getenv("WHISPER_MODEL", "openai/whisper-small")
PHOBERT_MODEL = os.getenv("PHOBERT_MODEL", "vinai/phobert-base-v2")
CACHE_DIR = os.getenv("MODEL_CACHE_DIR") or None


def download_and_verify() -> None:
    kwargs = {}
    if CACHE_DIR:
        Path(CACHE_DIR).mkdir(parents=True, exist_ok=True)
        kwargs["cache_dir"] = CACHE_DIR

    print(f"Downloading {WHISPER_MODEL}...")
    snapshot_download(repo_id=WHISPER_MODEL, **kwargs)
    WhisperProcessor.from_pretrained(WHISPER_MODEL, local_files_only=True, **kwargs)
    WhisperForConditionalGeneration.from_pretrained(
        WHISPER_MODEL, local_files_only=True, **kwargs
    )
    print(f"OK: {WHISPER_MODEL}")

    print(f"Downloading {PHOBERT_MODEL}...")
    snapshot_download(repo_id=PHOBERT_MODEL, **kwargs)
    AutoTokenizer.from_pretrained(PHOBERT_MODEL, local_files_only=True, **kwargs)
    AutoModel.from_pretrained(PHOBERT_MODEL, local_files_only=True, **kwargs)
    print(f"OK: {PHOBERT_MODEL}")


if __name__ == "__main__":
    download_and_verify()
