# ORALAI AI Core

## Requirements

- Python 3.12+
- Hugging Face account (required for `vinai/phobert-base-v2`, which is gated)

## Setup

```powershell
cd ai-core
python -m venv .venv
.\.venv\Scripts\Activate.ps1
python -m pip install --upgrade pip
pip install -r requirements.txt
```

## Download Model Weights

`vinai/phobert-base-v2` is a gated model on Hugging Face:
1. Open https://huggingface.co/vinai/phobert-base-v2 and click **Agree and access repository**.
2. Create a **Read** access token at https://huggingface.co/settings/tokens.
3. Log in once: `hf auth login`

Then run:

```powershell
python scripts/download_models.py
```

Optional environment variables: `MODEL_CACHE_DIR`, `WHISPER_MODEL`, `PHOBERT_MODEL`.

## Tests

```powershell
python -m pytest
```