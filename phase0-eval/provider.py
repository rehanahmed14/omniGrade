from __future__ import annotations

import mimetypes
import os
import re
import time
from abc import ABC, abstractmethod
from pathlib import Path
from typing import Tuple


class ProviderUnavailableError(RuntimeError):
    """Raised when the configured AI provider credentials or SDK are unavailable."""


class VisionProvider(ABC):
    provider_name: str
    model_name: str

    @abstractmethod
    def generate_json(
        self,
        prompt: str,
        image_paths: list[Path],
    ) -> Tuple[str, int, int | None, int | None]:
        """Return (raw_json_text, latency_ms, input_tokens, output_tokens)."""


class GeminiVisionProvider(VisionProvider):
    def __init__(self, model_name: str = "gemini-3.5-flash-lite", api_key: str | None = None):
        self.provider_name = "gemini"
        self.model_name = model_name
        self.api_key = api_key or os.getenv("GEMINI_API_KEY") or os.getenv("GOOGLE_API_KEY")
        if not self.api_key:
            raise ProviderUnavailableError(
                "GEMINI_API_KEY is not set. Set it in .env or environment variables to run live AI evaluation."
            )

        try:
            from google import genai
            from google.genai import types
        except ImportError as exc:
            raise ProviderUnavailableError(
                "google-genai package is not installed. Run: pip install -r requirements.txt"
            ) from exc

        self._genai = genai
        self._types = types
        self._client = genai.Client(
            api_key=self.api_key,
            http_options=types.HttpOptions(timeout=60000),
        )

    def generate_json(
        self,
        prompt: str,
        image_paths: list[Path],
    ) -> Tuple[str, int, int | None, int | None]:
        contents: list[object] = [prompt]
        for img_path in image_paths:
            mime_type, _ = mimetypes.guess_type(str(img_path))
            if not mime_type:
                mime_type = "image/png"
            data = img_path.read_bytes()
            contents.append(self._types.Part.from_bytes(data=data, mime_type=mime_type))

        max_attempts = 6
        last_exc: Exception | None = None
        for attempt in range(1, max_attempts + 1):
            start = time.perf_counter()
            try:
                response = self._client.models.generate_content(
                    model=self.model_name,
                    contents=contents,
                    config=self._types.GenerateContentConfig(
                        response_mime_type="application/json",
                        temperature=0.1,
                    ),
                )
                latency_ms = int((time.perf_counter() - start) * 1000)

                usage = getattr(response, "usage_metadata", None)
                input_tokens = getattr(usage, "prompt_token_count", None) if usage else None
                output_tokens = getattr(usage, "candidates_token_count", None) if usage else None
                raw_text = response.text or ""
                return raw_text, latency_ms, input_tokens, output_tokens
            except Exception as exc:
                last_exc = exc
                msg = str(exc)
                is_transient = any(code in msg for code in ("429", "503", "RESOURCE_EXHAUSTED", "UNAVAILABLE"))
                if not is_transient or attempt == max_attempts:
                    raise
                delay_match = re.search(r"retry in (\d+(?:\.\d+)?)s", msg, re.IGNORECASE)
                wait_s = float(delay_match.group(1)) + 1.5 if delay_match else min(60.0, 5.0 * (2 ** (attempt - 1)))
                time.sleep(wait_s)

        raise last_exc  # pragma: no cover


def create_provider(provider_name: str, model_name: str) -> VisionProvider:
    normalized = provider_name.strip().lower()
    if normalized == "gemini":
        return GeminiVisionProvider(model_name=model_name)
    raise ProviderUnavailableError(
        f"Unsupported AI_PROVIDER '{provider_name}'. Currently supported: gemini."
    )
