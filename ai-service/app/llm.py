"""Optional LLM support through any OpenAI-compatible Chat Completions API (OpenAI, Azure OpenAI, Ollama, vLLM...).

Enabled only when LLM_API_KEY is set. Every LLM call has a rule-based fallback, so the service never depends on it.
"""
from __future__ import annotations

import json
import logging
import os
from typing import Optional

import httpx

log = logging.getLogger("yojanasathi.llm")

LLM_BASE_URL = os.getenv("LLM_BASE_URL", "https://api.openai.com/v1").rstrip("/")
LLM_API_KEY = os.getenv("LLM_API_KEY", "")
LLM_MODEL = os.getenv("LLM_MODEL", "gpt-4o-mini")
LLM_TIMEOUT = float(os.getenv("LLM_TIMEOUT_SECONDS", "12"))


def enabled() -> bool:
    return bool(LLM_API_KEY)


def _chat(system: str, user: str, json_mode: bool) -> Optional[str]:
    if not enabled():
        return None
    body = {
        "model": LLM_MODEL,
        "temperature": 0.1,
        "messages": [{"role": "system", "content": system}, {"role": "user", "content": user}],
    }
    if json_mode:
        body["response_format"] = {"type": "json_object"}
    try:
        response = httpx.post(f"{LLM_BASE_URL}/chat/completions", json=body, timeout=LLM_TIMEOUT,
                              headers={"Authorization": f"Bearer {LLM_API_KEY}"})
        response.raise_for_status()
        return response.json()["choices"][0]["message"]["content"]
    except (httpx.HTTPError, KeyError, IndexError, ValueError) as exc:
        log.warning("LLM call failed, using rule-based fallback: %s", exc)
        return None


def complete_json(system: str, user: str) -> Optional[dict]:
    content = _chat(system, user, json_mode=True)
    if not content:
        return None
    try:
        parsed = json.loads(content)
        return parsed if isinstance(parsed, dict) else None
    except json.JSONDecodeError:
        log.warning("LLM returned invalid JSON")
        return None


def complete_text(system: str, user: str) -> Optional[str]:
    content = _chat(system, user, json_mode=False)
    return content.strip() if content else None
