"""Template replies in English, Hindi and Telugu. Used when no LLM is configured (and as LLM fallback)."""
from __future__ import annotations

from typing import Optional

QUESTIONS = {
    "en": {
        "age": "How old are you?",
        "stateCode": "Which state do you live in?",
        "gender": "Are you a man or a woman?",
        "occupation": "What work do you do? (farmer, student, labour/worker, street vendor, artisan, business, job, homemaker, retired, unemployed)",
        "annualIncome": "What is your family's total yearly income? (for example: 1.5 lakh)",
    },
    "hi": {
        "age": "आपकी उम्र कितनी है?",
        "stateCode": "आप किस राज्य में रहते हैं?",
        "gender": "आप पुरुष हैं या महिला?",
        "occupation": "आप क्या काम करते हैं? (किसान, छात्र, मजदूर, ठेला/फेरीवाला, कारीगर, व्यापार, नौकरी, गृहिणी, सेवानिवृत्त, बेरोजगार)",
        "annualIncome": "आपके परिवार की कुल सालाना आय कितनी है? (जैसे: 1.5 लाख)",
    },
    "te": {
        "age": "మీ వయస్సు ఎంత?",
        "stateCode": "మీరు ఏ రాష్ట్రంలో నివసిస్తున్నారు?",
        "gender": "మీరు పురుషుడా లేదా మహిళా?",
        "occupation": "మీరు ఏ పని చేస్తారు? (రైతు, విద్యార్థి, కూలీ, తోపుడు బండి, చేతివృత్తి, వ్యాపారం, ఉద్యోగం, గృహిణి, రిటైర్డ్, నిరుద్యోగి)",
        "annualIncome": "మీ కుటుంబ మొత్తం వార్షిక ఆదాయం ఎంత? (ఉదా: 1.5 లక్షలు)",
    },
}

TEXT = {
    "en": {
        "greeting": "Namaste! I'll help you find government schemes you can get.",
        "noted": "Noted",
        "found": "Good news! You may qualify for {n} scheme(s):",
        "none": "I could not find a matching scheme right now. New schemes are added regularly - please check again soon.",
        "cash": "Cash support: {amount} per year",
        "one_time": "One-time support: {amount}",
        "cover": "Insurance cover: {amount}",
        "loan": "Loans available: up to {amount}",
        "pension": "{n} pension scheme(s) for your old age",
        "next": "Tap a scheme to see the documents needed, or choose 'Apply for me' and our partner will help you.",
        "age": "{v} years",
    },
    "hi": {
        "greeting": "नमस्ते! मैं आपको सरकारी योजनाएँ खोजने में मदद करूँगा।",
        "noted": "नोट किया",
        "found": "खुशखबरी! आप {n} योजना(ओं) के लिए पात्र हो सकते हैं:",
        "none": "अभी कोई मेल खाती योजना नहीं मिली। नई योजनाएँ जुड़ती रहती हैं - कृपया बाद में फिर देखें।",
        "cash": "नकद सहायता: {amount} प्रति वर्ष",
        "one_time": "एक बार की सहायता: {amount}",
        "cover": "बीमा कवर: {amount}",
        "loan": "ऋण: {amount} तक",
        "pension": "बुढ़ापे के लिए {n} पेंशन योजना(एँ)",
        "next": "ज़रूरी दस्तावेज़ देखने के लिए योजना पर टैप करें, या 'मेरे लिए आवेदन करें' चुनें - हमारा साथी आपकी मदद करेगा।",
        "age": "{v} वर्ष",
    },
    "te": {
        "greeting": "నమస్తే! మీకు వచ్చే ప్రభుత్వ పథకాలను కనుగొనడంలో నేను సహాయం చేస్తాను.",
        "noted": "నమోదు చేశాను",
        "found": "శుభవార్త! మీరు {n} పథకం(ల)కు అర్హులు కావచ్చు:",
        "none": "ప్రస్తుతం సరిపోయే పథకం దొరకలేదు. కొత్త పథకాలు జోడిస్తూ ఉంటాము - దయచేసి మళ్ళీ చూడండి.",
        "cash": "నగదు సహాయం: సంవత్సరానికి {amount}",
        "one_time": "ఒకేసారి సహాయం: {amount}",
        "cover": "బీమా కవర్: {amount}",
        "loan": "రుణాలు: {amount} వరకు",
        "pension": "వృద్ధాప్యం కోసం {n} పెన్షన్ పథకం(లు)",
        "next": "అవసరమైన పత్రాలు చూడటానికి పథకంపై నొక్కండి, లేదా 'నా కోసం దరఖాస్తు చేయండి' ఎంచుకోండి - మా భాగస్వామి సహాయం చేస్తారు.",
        "age": "{v} సంవత్సరాలు",
    },
}


def rupees(amount: int) -> str:
    """Indian digit grouping: 250000 -> Rs 2,50,000."""
    s = str(int(amount))
    if len(s) <= 3:
        return f"Rs {s}"
    last3, rest = s[-3:], s[:-3]
    groups = []
    while len(rest) > 2:
        groups.insert(0, rest[-2:])
        rest = rest[:-2]
    if rest:
        groups.insert(0, rest)
    return "Rs " + ",".join(groups + [last3])


def _lang(language: Optional[str]) -> str:
    return language if language in TEXT else "en"


def _noted(profile: dict, lang: str) -> str:
    t = TEXT[lang]
    parts = []
    if profile.get("age") is not None:
        parts.append(t["age"].format(v=profile["age"]))
    for key in ("stateCode", "occupation"):
        if profile.get(key):
            parts.append(str(profile[key]).replace("_", " ").title() if key == "occupation" else profile[key])
    if profile.get("annualIncome") is not None:
        parts.append(rupees(profile["annualIncome"]))
    return f"{t['noted']}: " + ", ".join(parts) + "." if parts else ""


def question_reply(language: Optional[str], missing: list[str], profile: dict) -> str:
    lang = _lang(language)
    noted = _noted(profile, lang)
    question = QUESTIONS[lang].get(missing[0], "") if missing else ""
    opening = noted if noted else TEXT[lang]["greeting"]
    return f"{opening}\n{question}".strip()


def result_reply(language: Optional[str], summary: Optional[dict], schemes: list[dict]) -> str:
    lang = _lang(language)
    t = TEXT[lang]
    count = (summary or {}).get("schemeCount", len(schemes))
    if not count:
        return t["none"]
    lines = [t["found"].format(n=count)]
    lines += [f"- {s['name']}: {s.get('benefitText', '')}" for s in schemes]
    s = summary or {}
    if s.get("yearlyCash"):
        lines.append(t["cash"].format(amount=rupees(s["yearlyCash"])))
    if s.get("oneTimeCash"):
        lines.append(t["one_time"].format(amount=rupees(s["oneTimeCash"])))
    if s.get("insuranceCover"):
        lines.append(t["cover"].format(amount=rupees(s["insuranceCover"])))
    if s.get("maxLoan"):
        lines.append(t["loan"].format(amount=rupees(s["maxLoan"])))
    if s.get("pensionSchemes"):
        lines.append(t["pension"].format(n=s["pensionSchemes"]))
    lines.append(t["next"])
    return "\n".join(lines)
