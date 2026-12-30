"""YojanaSathi AI service: understands citizen messages, writes replies and drafts schemes from guideline text."""
from __future__ import annotations

import json
import logging
from typing import Literal, Optional

from fastapi import FastAPI
from pydantic import BaseModel, Field

from . import extractor, llm, replies, scheme_draft

logging.basicConfig(level=logging.INFO)

app = FastAPI(title="YojanaSathi AI Service", version="1.0.0")

Language = Literal["en", "hi", "te"]

ALLOWED = {
    "gender": {"FEMALE", "MALE", "OTHER"},
    "occupation": {v for v, _ in extractor.OCCUPATIONS},
    "socialCategory": {v for v, _ in extractor.CATEGORIES},
    "areaType": {"RURAL", "URBAN"},
    "stateCode": set(extractor.STATES.values()),
}


class Profile(BaseModel):
    age: Optional[int] = Field(default=None, ge=0, le=120)
    gender: Optional[str] = None
    stateCode: Optional[str] = None
    annualIncome: Optional[int] = Field(default=None, ge=0)
    occupation: Optional[str] = None
    socialCategory: Optional[str] = None
    areaType: Optional[str] = None
    hasDisability: Optional[bool] = None


class ExtractRequest(BaseModel):
    text: str = Field(min_length=1, max_length=2000)
    language: Language = "en"
    known: Optional[Profile] = None


class ExtractResponse(BaseModel):
    profile: Profile
    missing: list[str]
    engine: str
    pending: Optional[str] = None
    completed: list[str] = []
    clarification: Optional[str] = None


class ReplyScheme(BaseModel):
    name: str
    benefitText: str = ""


class Summary(BaseModel):
    schemeCount: int = 0
    yearlyCash: int = 0
    oneTimeCash: int = 0
    insuranceCover: int = 0
    maxLoan: int = 0
    pensionSchemes: int = 0


class ReplyRequest(BaseModel):
    language: Language = "en"
    missing: list[str] = []
    profile: Optional[Profile] = None
    summary: Optional[Summary] = None
    schemes: list[ReplyScheme] = []
    clarification: Optional[str] = None


class ReplyResponse(BaseModel):
    reply: str
    engine: str


class DraftRequest(BaseModel):
    text: str = Field(min_length=20, max_length=20000)


class DraftResponse(BaseModel):
    draft: dict
    notes: list[str]
    engine: str


def _clean_llm_profile(raw: dict) -> dict:
    """Keeps only valid values from the LLM, so it can never inject unknown enum values."""
    clean: dict = {}
    for key, allowed in ALLOWED.items():
        value = raw.get(key)
        if isinstance(value, str) and value.upper() in allowed:
            clean[key] = value.upper()
    age, income = raw.get("age"), raw.get("annualIncome")
    if isinstance(age, int) and 0 < age <= 120:
        clean["age"] = age
    if isinstance(income, (int, float)) and income >= 0:
        clean["annualIncome"] = int(income)
    if isinstance(raw.get("hasDisability"), bool):
        clean["hasDisability"] = raw["hasDisability"]
    return clean


@app.get("/health")
def health() -> dict:
    return {"status": "UP", "llm": llm.enabled()}


@app.post("/v1/extract-profile", response_model=ExtractResponse)
def extract_profile(request: ExtractRequest) -> ExtractResponse:
    known = request.known.model_dump(exclude_none=True) if request.known else {}
    found, clarification, pending = extractor.extract_turn(request.text, known)
    engine = "rules"

    if llm.enabled():
        system = ("Extract an Indian citizen's details from their message (any language). Reply with JSON only, keys: "
                  "age (int), gender (FEMALE|MALE|OTHER), stateCode (2-letter Indian state code, e.g. TS, AP, UP), "
                  "annualIncome (yearly family income in rupees, int; convert monthly to yearly), "
                  "occupation (" + "|".join(sorted(ALLOWED["occupation"])) + "), "
                  "socialCategory (GENERAL|OBC|SC|ST|EWS), areaType (RURAL|URBAN), hasDisability (bool). "
                  "Omit keys that are not mentioned. Never guess.")
        raw = llm.complete_json(system, request.text)
        if raw:
            engine = "llm+rules"
            for key, value in _clean_llm_profile(raw).items():
                found.setdefault(key, value)
            if found:
                clarification = None

    profile = extractor.merge(known, found)
    missing = extractor.missing_fields(profile)
    return ExtractResponse(
        profile=Profile(**profile), missing=missing, engine=engine,
        pending=missing[0] if missing else None, completed=sorted(profile), clarification=clarification)


@app.post("/v1/reply", response_model=ReplyResponse)
def reply(request: ReplyRequest) -> ReplyResponse:
    profile = request.profile.model_dump(exclude_none=True) if request.profile else {}
    if request.missing:
        fallback = replies.question_reply(request.language, request.missing, profile, request.clarification)
    else:
        fallback = replies.result_reply(request.language, request.summary.model_dump() if request.summary else None,
                                        [s.model_dump() for s in request.schemes])

    if llm.enabled():
        language_name = {"en": "simple English", "hi": "simple Hindi", "te": "simple Telugu"}[request.language]
        system = (f"You are YojanaSathi, a kind assistant helping poor and rural Indian citizens find government schemes. "
                  f"Rewrite the draft reply in {language_name}, warm and short (max 8 lines). "
                  f"Use ONLY the facts in the draft. Never invent schemes, amounts or eligibility. Keep scheme names as-is.")
        text = llm.complete_text(system, json.dumps({"draft": fallback}, ensure_ascii=False))
        if text:
            return ReplyResponse(reply=text, engine="llm")
    return ReplyResponse(reply=fallback, engine="rules")


@app.post("/v1/scheme-draft", response_model=DraftResponse)
def draft_scheme(request: DraftRequest) -> DraftResponse:
    draft, notes = scheme_draft.rule_based_draft(request.text)
    engine = "rules"
    if llm.enabled():
        system = ("Convert this Indian government scheme guideline into JSON with keys: name, shortDescription, "
                  "benefitText, benefitAmount (int rupees), minAge, maxAge, maxAnnualIncome (int rupees per year), "
                  "documents (list of strings), howToApply. Use null when not stated. Do not guess.")
        raw = llm.complete_json(system, request.text[:12000])
        if raw:
            engine = "llm+rules"
            for key in ("name", "shortDescription", "benefitText", "howToApply"):
                if isinstance(raw.get(key), str) and raw[key].strip():
                    draft[key] = raw[key].strip()[:500]
            for key in ("benefitAmount", "minAge", "maxAge", "maxAnnualIncome"):
                if isinstance(raw.get(key), int) and raw[key] >= 0:
                    draft[key] = raw[key]
            if isinstance(raw.get("documents"), list):
                docs = [d.strip()[:200] for d in raw["documents"] if isinstance(d, str) and d.strip()]
                draft["documents"] = docs or draft["documents"]
    return DraftResponse(draft=draft, notes=notes, engine=engine)
