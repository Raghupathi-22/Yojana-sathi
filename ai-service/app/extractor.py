"""Rule-based understanding of what a citizen types (English, Hindi, Telugu and romanised mixes).

Works fully offline. An optional LLM (see llm.py) can improve results but is never required.
"""
from __future__ import annotations

import re
from typing import Optional

REQUIRED_FIELDS = ["age", "stateCode", "gender", "occupation", "annualIncome"]

STATES: dict[str, str] = {
    "andaman": "AN", "andhra pradesh": "AP", "andhra": "AP", "arunachal": "AR", "assam": "AS", "bihar": "BR",
    "chandigarh": "CH", "chhattisgarh": "CG", "chattisgarh": "CG", "dadra": "DN", "daman": "DN", "delhi": "DL",
    "goa": "GA", "gujarat": "GJ", "haryana": "HR", "himachal": "HP", "jammu": "JK", "kashmir": "JK",
    "jharkhand": "JH", "karnataka": "KA", "kerala": "KL", "ladakh": "LA", "lakshadweep": "LD",
    "madhya pradesh": "MP", "maharashtra": "MH", "manipur": "MN", "meghalaya": "ML", "mizoram": "MZ",
    "nagaland": "NL", "odisha": "OD", "orissa": "OD", "puducherry": "PY", "pondicherry": "PY", "punjab": "PB",
    "rajasthan": "RJ", "sikkim": "SK", "tamil nadu": "TN", "tamilnadu": "TN", "telangana": "TS", "telengana": "TS",
    "telangaana": "TS", "tripura": "TR",
    "uttar pradesh": "UP", "uttarakhand": "UK", "west bengal": "WB", "bengal": "WB",
    # Hindi
    "तेलंगाना": "TS", "आंध्र": "AP", "उत्तर प्रदेश": "UP", "बिहार": "BR", "महाराष्ट्र": "MH", "दिल्ली": "DL",
    "राजस्थान": "RJ", "मध्य प्रदेश": "MP", "गुजरात": "GJ", "कर्नाटक": "KA", "तमिलनाडु": "TN", "पंजाब": "PB",
    "हरियाणा": "HR", "ओडिशा": "OD", "झारखंड": "JH", "छत्तीसगढ़": "CG", "बंगाल": "WB", "असम": "AS", "केरल": "KL",
    # Telugu
    "తెలంగాణ": "TS", "ఆంధ్ర": "AP", "కర్ణాటక": "KA", "తమిళనాడు": "TN", "మహారాష్ట్ర": "MH", "ఒడిశా": "OD",
}

# Major cities, so "I live in Hyderabad" works too.
CITIES: dict[str, str] = {
    "hyderabad": "TS", "warangal": "TS", "karimnagar": "TS", "khammam": "TS", "nizamabad": "TS",
    "vijayawada": "AP", "visakhapatnam": "AP", "vizag": "AP", "guntur": "AP", "tirupati": "AP",
    "bengaluru": "KA", "bangalore": "KA", "chennai": "TN", "mumbai": "MH", "pune": "MH", "kolkata": "WB",
    "lucknow": "UP", "patna": "BR", "jaipur": "RJ", "bhopal": "MP", "ahmedabad": "GJ",
    "హైదరాబాద్": "TS", "వరంగల్": "TS", "విజయవాడ": "AP",
}

# Order matters: more specific occupations are checked first.
OCCUPATIONS: list[tuple[str, str]] = [
    ("STREET_VENDOR", r"street vendor|hawker|thela|rehri|footpath|ठेला|रेहड़ी|फेरीवाला|తోపుడు"),
    ("ARTISAN", r"carpenter|blacksmith|potter|tailor|cobbler|barber|weaver|goldsmith|washerman|mason|artisan|"
                r"दर्जी|कुम्हार|बढ़ई|लोहार|నేత|దర్జీ|కుమ్మరి|వడ్రంగి"),
    ("STUDENT", r"student|studying|college|school|छात्र|विद्यार्थी|విద్యార్థి"),
    ("FARMER", r"farmer|farming|kisan|kisaan|agricultur|cultivat|rythu|raitu|किसान|खेती|రైతు|వ్యవసాయం"),
    ("WORKER", r"labou?r|worker|daily wage|coolie|mazdoor|majdoor|construction|मजदूर|मज़दूर|कूली|కూలీ|కార్మికుడు"),
    ("HOMEMAKER", r"housewife|homemaker|house wife|gruhini|गृहिणी|గృహిణి"),
    ("RETIRED", r"retired|pensioner|सेवानिवृत्त|రిటైర్"),
    ("UNEMPLOYED", r"unemployed|jobless|no job|no work|berozgar|बेरोजगार|నిరుద్యోగి"),
    ("SELF_EMPLOYED", r"self[- ]employed|business|shop|dukaan|dukan|vendor|vyapar|vyaparam|vyaparam|vyapaaram|"
                      r"दुकान|व्यापार|వ్యాపారం|షాప్"),
    ("SALARIED", r"salaried|employee|private job|government job|naukri|office job|software|developer|programmer|"
                 r"it professional|it employee|techie|udyogam|नौकरी|ఉద్యోగం"),
]

FEMALE = (r"\b(woman|women|female|lady|girl|mother|widow|wife|mahila|aurat|stree|ladki|ammayi|aadavaru|aadavallu)\b"
          r"|महिला|स्त्री|औरत|मैं लड़की|लड़की|మహిళ|స్త్రీ|అమ్మాయి")
MALE = (r"\b(man|male|boy|gent|husband|father|purush|mard|aadmi|admi|ladka|abbayi|magavaru|magavadu|purushudu)\b"
        r"|पुरुष|आदमी|मर्द|लड़का|పురుషుడు|అబ్బాయి")

CATEGORIES: list[tuple[str, str]] = [
    ("SC", r"\bsc\b|scheduled caste|dalit|अनुसूचित जाति|ఎస్సీ"),
    ("ST", r"\bst\b|scheduled tribe|tribal|adivasi|आदिवासी|अनुसूचित जनजाति|ఎస్టీ|గిరిజన"),
    ("OBC", r"\bobc\b|\bbc\b|backward class|पिछड़ा|బీసీ"),
    ("EWS", r"\bews\b"),
    ("GENERAL", r"\bgeneral\b|\boc\b|सामान्य"),
]

RURAL = r"village|gaon|gaav|\bgram\b|rural|palle|గ్రామం|పల్లె|गांव|गाँव|ग्रामीण"
URBAN = r"\bcity\b|\btown\b|urban|shahar|शहर|नगर|నగరం|పట్టణం"

UNITS = {
    "lakh": 100_000, "lakhs": 100_000, "lac": 100_000, "lacs": 100_000, "l": 100_000, "लाख": 100_000,
    "లక్ష": 100_000, "లక్షలు": 100_000, "లక్షల": 100_000,
    "k": 1_000, "thousand": 1_000, "hazar": 1_000, "hazaar": 1_000, "हजार": 1_000, "हज़ार": 1_000, "వేలు": 1_000, "వేల": 1_000,
    "crore": 10_000_000, "cr": 10_000_000, "करोड़": 10_000_000, "కోటి": 10_000_000,
}
UNIT_RE = "|".join(sorted((re.escape(u) for u in UNITS), key=len, reverse=True))
MONEY_RE = re.compile(
    rf"(?P<cur>₹|rs\.?|inr|rupees?)?\s*(?P<num>\d+(?:[.,]\d+)*)\s*(?P<unit>{UNIT_RE})?(?![\w])", re.IGNORECASE)
INCOME_WORDS = r"income|earn|salary|kamai|kamaai|aamdani|aay\b|आय|कमाई|आमदनी|ఆదాయం|సంపాదన|జీతం"
MONTHLY = r"per month|a month|monthly|/\s*month|mahina|mahine|महीना|महीने|मासिक|నెలకు|నెల"
AGE_WORDS = r"years?|yrs?|yr\b|y/o|saal|sal\b|varsh|साल|वर्ष|ఏళ్ల|ఏళ్ళ|సంవత్సరాల|సంవత్సరాలు"

AGE_PATTERNS = [
    re.compile(rf"(\d{{1,3}})\s*-?\s*(?:{AGE_WORDS})", re.IGNORECASE),
    re.compile(r"(?:\bage\b|\baged\b|\bi am|\bi'm|\bim\b|umar|umra|उम्र|आयु|వయస్సు|వయసు)\s*(?:is|:|-)?\s*(\d{1,3})\b", re.IGNORECASE),
]


def _search(pattern: str, text: str) -> bool:
    return re.search(pattern, text, re.IGNORECASE) is not None


def extract_age(text: str) -> Optional[int]:
    for pattern in AGE_PATTERNS:
        for m in pattern.finditer(text):
            value = int(m.group(1))
            if 1 <= value <= 120:
                return value
    return None


def _to_amount(num: str, unit: Optional[str]) -> Optional[int]:
    cleaned = num.replace(",", "")
    try:
        value = float(cleaned)
    except ValueError:
        return None
    if unit:
        value *= UNITS.get(unit.lower(), UNITS.get(unit, 1))
    return int(round(value))


def extract_income(text: str) -> Optional[int]:
    """Finds a yearly family income. Numbers need a currency sign, a unit (lakh/k) or an income word nearby."""
    has_income_word = _search(INCOME_WORDS, text)
    for m in MONEY_RE.finditer(text):
        cur, num, unit = m.group("cur"), m.group("num"), m.group("unit")
        after = text[m.end():m.end() + 25]
        before = text[max(0, m.start() - 30):m.start()]
        if re.match(rf"\s*-?\s*(?:{AGE_WORDS})", after, re.IGNORECASE):
            continue  # this number is an age
        near_income = re.search(INCOME_WORDS, before + after, re.IGNORECASE) is not None
        if not (cur or unit or near_income or (has_income_word and len(num.replace(",", "")) >= 4)):
            continue
        amount = _to_amount(num, unit)
        if amount is None or amount < 100:
            continue
        if re.search(MONTHLY, after, re.IGNORECASE) or re.search(MONTHLY, before[-12:], re.IGNORECASE):
            amount *= 12
        return amount
    if re.search(r"no income|zero income|कोई आय नहीं|ఆదాయం లేదు", text, re.IGNORECASE):
        return 0
    return None


def extract_state(text: str) -> Optional[str]:
    lowered = text.lower()
    for name in sorted(STATES, key=len, reverse=True):
        # Whole-word match for Latin names so short names never match inside other words.
        pattern = rf"\b{re.escape(name)}\b" if name.isascii() else re.escape(name)
        if re.search(pattern, lowered):
            return STATES[name]
    for city, code in CITIES.items():
        pattern = rf"\b{re.escape(city)}\b" if city.isascii() else re.escape(city)
        if re.search(pattern, lowered):
            return code
    return None


def extract_gender(text: str) -> Optional[str]:
    if _search(FEMALE, text):
        return "FEMALE"
    if _search(MALE, text):
        return "MALE"
    return None


def extract_occupation(text: str) -> Optional[str]:
    for value, pattern in OCCUPATIONS:
        if _search(pattern, text):
            return value
    return None


def extract_category(text: str) -> Optional[str]:
    for value, pattern in CATEGORIES:
        if _search(pattern, text):
            return value
    return None


def extract_area(text: str) -> Optional[str]:
    if _search(RURAL, text):
        return "RURAL"
    if _search(URBAN, text):
        return "URBAN"
    return None


def extract_disability(text: str) -> Optional[bool]:
    if _search(r"not disabled|no disability|विकलांग नहीं", text):
        return False
    if _search(r"disabled|disability|handicap|divyang|दिव्यांग|विकलांग|వికలాంగ|దివ్యాంగ", text):
        return True
    return None


def extract(text: str) -> dict:
    """Returns only the fields found in this message."""
    found = {
        "age": extract_age(text),
        "gender": extract_gender(text),
        "stateCode": extract_state(text),
        "annualIncome": extract_income(text),
        "occupation": extract_occupation(text),
        "socialCategory": extract_category(text),
        "areaType": extract_area(text),
        "hasDisability": extract_disability(text),
    }
    return {k: v for k, v in found.items() if v is not None}


STATE_CODES = set(STATES.values())
BARE_NUMBER_RE = re.compile(r"^\s*(?:₹|rs\.?)?\s*(\d[\d,]*)\s*[.!]?\s*$", re.IGNORECASE)
YES_RE = r"^\s*(yes|y|yeah|yep|haan|han|ha|avunu|అవును|हाँ|हां|जी हाँ)\s*[.!]?\s*$"
NO_RE = r"^\s*(no|n|nope|nahi|nahin|kaadu|kadu|లేదు|కాదు|नहीं|नही)\s*[.!]?\s*$"


def _bare_number(segment: str) -> Optional[int]:
    m = BARE_NUMBER_RE.match(segment)
    if not m:
        return None
    try:
        return int(m.group(1).replace(",", ""))
    except ValueError:
        return None


def _answer_for(expecting: str, text: str, found: dict) -> tuple[dict, Optional[str]]:
    """Interprets a short reply as the answer to the question that was just asked."""
    stripped = text.strip()
    if expecting == "age":
        n = _bare_number(stripped)
        if n is None:
            return {}, None
        return ({"age": n}, None) if 1 <= n <= 120 else ({}, "age_invalid")
    if expecting == "annualIncome":
        n = _bare_number(stripped)
        if n is None:
            return {}, None
        if n == 0 or n >= 1000:
            return {"annualIncome": n}, None
        # "10" could mean 10 thousand or 10 lakh: never guess.
        return {}, "income_unit"
    if expecting == "gender":
        token = stripped.lower().rstrip(".!")
        if token in ("m", "he", "him"):
            return {"gender": "MALE"}, None
        if token in ("f", "she", "her"):
            return {"gender": "FEMALE"}, None
        return {}, None
    if expecting == "stateCode":
        token = stripped.upper().rstrip(".!")
        if token == "TG":
            return {"stateCode": "TS"}, None
        if token in STATE_CODES:
            return {"stateCode": token}, None
        return {}, None
    if expecting == "hasDisability":
        if re.match(YES_RE, stripped, re.IGNORECASE):
            return {"hasDisability": True}, None
        if re.match(NO_RE, stripped, re.IGNORECASE):
            return {"hasDisability": False}, None
    return {}, None


def _loose_numbers(text: str, known: dict, found: dict) -> dict:
    """Comma separated bare numbers, e.g. '32, telangana, software': 1-120 is an age, 1000+ is an income."""
    result: dict = {}
    for segment in re.split(r"[,;\n]+", text):
        n = _bare_number(segment)
        if n is None:
            continue
        have_age = "age" in known or "age" in found or "age" in result
        have_income = "annualIncome" in known or "annualIncome" in found or "annualIncome" in result
        if not have_age and 1 <= n <= 120:
            result["age"] = n
        elif not have_income and n >= 1000:
            result["annualIncome"] = n
    return result


def extract_turn(text: str, known: Optional[dict] = None) -> tuple[dict, Optional[str], Optional[str]]:
    """Understands one chat message given what is already known.

    Returns (new fields, clarification key or None, field that was being asked about).
    The question being answered is always the first missing field, so a bare "32" after
    "How old are you?" is an age, and a bare "100000" after the income question is an income.
    """
    known = {k: v for k, v in (known or {}).items() if v is not None}
    pending = (missing_fields(known) or [None])[0]
    found = extract(text)
    clarification: Optional[str] = None

    if pending and pending not in found:
        answer, clarification = _answer_for(pending, text, found)
        found.update(answer)
        if answer:
            clarification = None
    for key, value in _loose_numbers(text, known, found).items():
        found.setdefault(key, value)
    if clarification is None and pending and not found:
        # Nothing usable at all in this message.
        clarification = f"{pending}_unclear"
    return found, clarification, pending


def merge(known: dict, found: dict) -> dict:
    merged = {k: v for k, v in (known or {}).items() if v is not None}
    merged.update(found)
    return merged


def missing_fields(profile: dict) -> list[str]:
    return [f for f in REQUIRED_FIELDS if profile.get(f) is None]
