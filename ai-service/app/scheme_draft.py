"""Turns pasted scheme guideline text into a draft scheme for an admin to review."""
from __future__ import annotations

import re
from typing import Optional

from . import extractor
from .replies import rupees

DOCUMENT_KEYWORDS = [
    ("Aadhaar card", r"aadhaar|aadhar"),
    ("Ration card", r"ration card|bpl card"),
    ("Bank account details", r"bank account|passbook|bank details"),
    ("Income certificate", r"income certificate"),
    ("Caste certificate", r"caste certificate|community certificate"),
    ("Land records", r"land record|pattadar|khatauni|patta|record of rights"),
    ("Passport size photo", r"photo"),
    ("Age proof / birth certificate", r"age proof|birth certificate|date of birth"),
    ("Address proof", r"address proof|residence certificate|domicile"),
    ("Disability certificate", r"disability certificate|udid"),
    ("Mobile number", r"mobile number|phone number"),
    ("Marksheet", r"marksheet|mark sheet|marks memo"),
]

CATEGORY_HINTS = [
    ("AGRICULTURE", r"farmer|crop|agricultur|kisan"),
    ("EDUCATION", r"scholarship|student|education|school|college"),
    ("HEALTH", r"health|hospital|medical|treatment"),
    ("PENSION", r"pension"),
    ("INSURANCE", r"insurance|bima|cover"),
    ("HOUSING", r"house|housing|awas|shelter"),
    ("LOAN", r"loan|credit"),
    ("WOMEN_CHILD", r"women|girl|mother|widow|child"),
    ("EMPLOYMENT", r"employment|skill|training|job"),
]


def _money(text: str) -> Optional[int]:
    m = extractor.MONEY_RE.search(text)
    if not m:
        return None
    return extractor._to_amount(m.group("num"), m.group("unit"))


def _age_range(text: str) -> tuple[Optional[int], Optional[int]]:
    between = re.search(r"(?:between|from)\s*(\d{1,3})\s*(?:years?)?\s*(?:and|to|-)\s*(\d{1,3})\s*years?", text, re.I) \
        or re.search(r"(\d{1,3})\s*(?:-|to)\s*(\d{1,3})\s*years", text, re.I)
    if between:
        return int(between.group(1)), int(between.group(2))
    minimum = re.search(r"(?:above|over|at least|minimum(?: age)?(?: of)?|aged)\s*(\d{1,3})\s*(?:years|\+)?", text, re.I) \
        or re.search(r"(\d{1,3})\s*(?:years)?\s*(?:and above|or above|or more|\+)", text, re.I)
    maximum = re.search(r"(?:below|under|not exceeding|maximum(?: age)?(?: of)?|up to)\s*(\d{1,3})\s*years", text, re.I)
    return (int(minimum.group(1)) if minimum else None, int(maximum.group(1)) if maximum else None)


def _income_limit(text: str) -> Optional[int]:
    m = re.search(rf"income[^.\n]{{0,60}}?(?:not exceed(?:ing)?|up ?to|below|less than|within|maximum of|upto|<=?)\s*"
                  rf"(?:₹|rs\.?|inr)?\s*(\d+(?:[.,]\d+)*)\s*({extractor.UNIT_RE})?", text, re.I)
    if not m:
        return None
    return extractor._to_amount(m.group(1), m.group(2))


def _benefit(text: str) -> tuple[str, Optional[int]]:
    lowered = text.lower()
    benefit_type = "SERVICE"
    if re.search(r"pension", lowered) and re.search(r"per month|monthly", lowered):
        benefit_type = "PENSION_MONTHLY"
    elif re.search(r"insurance|cover", lowered):
        benefit_type = "INSURANCE_COVER"
    elif re.search(r"\bloan", lowered):
        benefit_type = "LOAN"
    elif re.search(r"per (?:year|annum)|annual|yearly|instalment", lowered):
        benefit_type = "CASH_YEARLY"
    elif re.search(r"one[- ]time|lump ?sum|assistance of", lowered):
        benefit_type = "ONE_TIME"

    amount = None
    m = re.search(r"(?:benefit|assistance|amount|support|cover|loan|pension|grant|incentive)[^.\n]{0,60}?"
                  r"((?:₹|rs\.?|inr)\s*\d+(?:[.,]\d+)*\s*(?:" + extractor.UNIT_RE + r")?)", text, re.I)
    if m:
        amount = _money(m.group(1))
    return benefit_type, amount


def rule_based_draft(text: str) -> tuple[dict, list[str]]:
    notes: list[str] = []
    first_line = next((line.strip() for line in text.splitlines() if line.strip()), "")
    name = first_line[:200]
    code = re.sub(r"[^A-Z0-9]+", "_", name.upper()).strip("_")[:60] or "NEW_SCHEME"

    min_age, max_age = _age_range(text)
    benefit_type, amount = _benefit(text)
    occupations = [value for value, pattern in extractor.OCCUPATIONS if re.search(pattern, text, re.I)]
    category = next((value for value, pattern in CATEGORY_HINTS if re.search(pattern, text, re.I)), "SOCIAL_WELFARE")
    url = re.search(r"https?://[^\s)\"']+", text)
    state = extractor.extract_state(text)

    draft = {
        "code": code,
        "name": name,
        "shortDescription": (text.strip().split("\n", 1)[-1].strip() or name)[:300],
        "category": category,
        "level": "STATE" if state else "CENTRAL",
        "stateCode": state,
        "benefitType": benefit_type,
        "benefitAmount": amount,
        "benefitText": rupees(amount) if amount else "",
        "documents": [label for label, pattern in DOCUMENT_KEYWORDS if re.search(pattern, text, re.I)],
        "officialUrl": url.group(0).rstrip(".,") if url else None,
        "minAge": min_age,
        "maxAge": max_age,
        "maxAnnualIncome": _income_limit(text),
        "gender": "FEMALE" if re.search(r"\b(women|woman|girls?|widows?|mothers?|female)\b", text, re.I) else "ANY",
        "occupations": occupations,
        "socialCategories": [v for v, p in extractor.CATEGORIES if v != "GENERAL" and re.search(p, text, re.I)],
        "areaType": "RURAL" if re.search(r"\brural\b|village", text, re.I) else ("URBAN" if re.search(r"\burban\b", text, re.I) else "ANY"),
        "requiresDisability": bool(re.search(r"disabilit|divyang|differently abled", text, re.I)),
    }
    if state:
        notes.append(f"Detected state {state}; scheme marked as STATE level.")
    if not amount:
        notes.append("Benefit amount not found - please fill it in.")
    if min_age is None and max_age is None:
        notes.append("No age limit found.")
    notes.append("This is an automatic draft. Check every field against the official guideline before saving.")
    return draft, notes
