from fastapi.testclient import TestClient

from app import extractor
from app.main import app
from app.replies import rupees

client = TestClient(app)


def test_extracts_full_profile_from_english_sentence():
    found = extractor.extract("I am a 45 year old woman farmer from a village in Telangana, SC, earning 1.5 lakh a year")
    assert found == {
        "age": 45, "gender": "FEMALE", "stateCode": "TS", "annualIncome": 150000,
        "occupation": "FARMER", "socialCategory": "SC", "areaType": "RURAL",
    }


def test_extracts_from_hindi_and_telugu():
    hindi = extractor.extract("मैं 62 साल का किसान हूँ, उत्तर प्रदेश के गांव में रहता हूँ, आय 80 हजार")
    assert hindi["age"] == 62 and hindi["occupation"] == "FARMER" and hindi["stateCode"] == "UP"
    assert hindi["annualIncome"] == 80000 and hindi["areaType"] == "RURAL"

    telugu = extractor.extract("నా వయస్సు 30, నేను రైతు, తెలంగాణ, మహిళ")
    assert telugu["age"] == 30 and telugu["occupation"] == "FARMER"
    assert telugu["stateCode"] == "TS" and telugu["gender"] == "FEMALE"


def test_monthly_income_is_converted_to_yearly_and_age_is_not_income():
    found = extractor.extract("I'm 28 years old street vendor in Hyderabad, I earn Rs 12,000 per month")
    assert found["age"] == 28
    assert found["annualIncome"] == 144000
    assert found["occupation"] == "STREET_VENDOR"
    assert found["stateCode"] == "TS"


def test_no_job_is_unemployed_not_salaried():
    assert extractor.extract("I have no job")["occupation"] == "UNEMPLOYED"


def test_indian_rupee_grouping():
    assert rupees(999) == "Rs 999"
    assert rupees(250000) == "Rs 2,50,000"
    assert rupees(12345678) == "Rs 1,23,45,678"


def test_extract_endpoint_merges_known_profile_and_lists_missing_fields():
    response = client.post("/v1/extract-profile", json={
        "text": "I am a farmer", "language": "en", "known": {"age": 40, "stateCode": "AP"}})
    assert response.status_code == 200
    body = response.json()
    assert body["profile"]["age"] == 40 and body["profile"]["occupation"] == "FARMER"
    assert body["missing"] == ["gender", "annualIncome"]


def test_reply_asks_next_question_in_requested_language():
    body = client.post("/v1/reply", json={"language": "te", "missing": ["age"], "profile": {}}).json()
    assert "మీ వయస్సు ఎంత?" in body["reply"]


def test_reply_summarises_results_without_mixing_cash_and_cover():
    body = client.post("/v1/reply", json={
        "language": "en", "missing": [],
        "summary": {"schemeCount": 2, "yearlyCash": 6000, "insuranceCover": 200000},
        "schemes": [{"name": "PM-KISAN", "benefitText": "Rs 6,000 per year"},
                    {"name": "PMSBY", "benefitText": "Rs 2 lakh accident cover"}]}).json()
    assert "2 scheme(s)" in body["reply"]
    assert "Cash support: Rs 6,000 per year" in body["reply"]
    assert "Insurance cover: Rs 2,00,000" in body["reply"]


def test_scheme_draft_extracts_rules_from_guideline_text():
    text = """Mahila Shakti Pension Scheme
    Monthly pension for widows living in rural areas of Telangana.
    Eligibility: women aged between 40 and 65 years. Annual family income should not exceed Rs 1.5 lakh.
    Benefit: pension of Rs 2,000 per month.
    Documents: Aadhaar, ration card, bank passbook, income certificate.
    Apply at https://example.gov.in/apply."""
    body = client.post("/v1/scheme-draft", json={"text": text}).json()
    draft = body["draft"]
    assert draft["name"] == "Mahila Shakti Pension Scheme"
    assert draft["code"] == "MAHILA_SHAKTI_PENSION_SCHEME"
    assert (draft["minAge"], draft["maxAge"]) == (40, 65)
    assert draft["maxAnnualIncome"] == 150000
    assert draft["benefitType"] == "PENSION_MONTHLY" and draft["benefitAmount"] == 2000
    assert draft["gender"] == "FEMALE" and draft["areaType"] == "RURAL"
    assert draft["level"] == "STATE" and draft["stateCode"] == "TS"
    assert "Aadhaar card" in draft["documents"] and "Income certificate" in draft["documents"]
    assert draft["officialUrl"] == "https://example.gov.in/apply"


def _turn(message, known, language="en"):
    """One chat turn exactly as the Java backend drives it: extract, then reply."""
    extracted = client.post("/v1/extract-profile", json={"text": message, "language": language, "known": known}).json()
    reply = client.post("/v1/reply", json={
        "language": language, "missing": extracted["missing"], "profile": extracted["profile"],
        "clarification": extracted["clarification"]}).json()["reply"]
    return extracted, reply


def test_regression_repeated_age_question_conversation():
    first, reply = _turn("32, telangana, software", {})
    assert first["profile"]["age"] == 32 and first["profile"]["stateCode"] == "TS"
    assert first["profile"]["occupation"] == "SALARIED"
    assert first["missing"] == ["gender", "annualIncome"]
    assert "How old are you?" not in reply and "man or a woman" in reply

    # Replaying the old failure: state known, age pending, user answers "32".
    known = {"stateCode": "TS"}
    second, reply = _turn("32", known)
    assert second["profile"]["age"] == 32 and second["profile"]["stateCode"] == "TS"
    assert "age" not in second["missing"]
    assert "How old are you?" not in reply


def test_full_conversation_with_short_answers():
    profile: dict = {}
    for message, expected_key in [("32, telangana, software", "age"), ("Male", "gender"), ("1000000", "annualIncome")]:
        body, _ = _turn(message, profile)
        profile = {k: v for k, v in body["profile"].items() if v is not None}
        assert expected_key in profile
    assert profile == {"age": 32, "stateCode": "TS", "occupation": "SALARIED", "gender": "MALE", "annualIncome": 1000000}
    assert extractor.missing_fields(profile) == []


def test_bare_numbers_follow_the_pending_question():
    assert extractor.extract_turn("32", {"stateCode": "TS"})[0] == {"age": 32}
    income_known = {"age": 32, "stateCode": "TS", "gender": "MALE", "occupation": "SALARIED"}
    assert extractor.extract_turn("100000", income_known)[0] == {"annualIncome": 100000}


def test_ambiguous_or_invalid_numbers_are_not_guessed():
    found, clarification, _ = extractor.extract_turn("10", {"age": 30, "stateCode": "TS", "gender": "MALE", "occupation": "FARMER"})
    assert found == {} and clarification == "income_unit"
    found, clarification, _ = extractor.extract_turn("200", {"stateCode": "TS"})
    assert found == {} and clarification == "age_invalid"
    found, clarification, _ = extractor.extract_turn("hello", {"stateCode": "TS"})
    assert found == {} and clarification == "age_unclear"


def test_abbreviated_inputs():
    assert extractor.extract("32 years, Hyderabad, software engineer") == {
        "age": 32, "stateCode": "TS", "occupation": "SALARIED"}
    assert extractor.extract("10 lakhs")["annualIncome"] == 1_000_000
    assert extractor.extract("1 lakh per month")["annualIncome"] == 1_200_000
    assert extractor.extract("Male")["gender"] == "MALE"
    assert extractor.extract("Female")["gender"] == "FEMALE"
    assert extractor.extract("Farmer")["occupation"] == "FARMER"
    assert extractor.extract("ST")["socialCategory"] == "ST"
    assert extractor.extract("Urban")["areaType"] == "URBAN"
    assert extractor.extract_turn("No", {"age": 1, "gender": "MALE", "stateCode": "TS", "occupation": "FARMER", "annualIncome": 1})[0] == {}


def test_state_codes_and_yes_no_answers_when_asked():
    assert extractor.extract_turn("TS", {"age": 30})[0] == {"stateCode": "TS"}
    assert extractor.extract_turn("m", {"age": 30, "stateCode": "TS"})[0] == {"gender": "MALE"}
    assert extractor._answer_for("hasDisability", "No", {})[0] == {"hasDisability": False}
    assert extractor._answer_for("hasDisability", "avunu", {})[0] == {"hasDisability": True}


def test_telugu_and_hindi_short_answers():
    assert extractor.extract_turn("32", {"stateCode": "TS"}, )[0] == {"age": 32}
    telugu, _, _ = extractor.extract_turn("నా వయస్సు 32, తెలంగాణ, పురుషుడు", {})
    assert telugu["age"] == 32 and telugu["stateCode"] == "TS" and telugu["gender"] == "MALE"
    hindi, _, _ = extractor.extract_turn("32 साल, तेलंगाना, पुरुष, किसान, आय 2 लाख", {})
    assert hindi == {"age": 32, "stateCode": "TS", "gender": "MALE", "occupation": "FARMER", "annualIncome": 200000}
    assert "మీ వయస్సు ఎంత?" in _turn("hello", {"stateCode": "TS"}, "te")[1]


def test_occupation_values_are_always_valid_enum_values():
    valid = {"FARMER", "STUDENT", "WORKER", "STREET_VENDOR", "ARTISAN", "SELF_EMPLOYED", "SALARIED",
             "HOMEMAKER", "UNEMPLOYED", "RETIRED"}
    for text in ["software", "software engineer", "developer", "farmer", "business", "student"]:
        assert extractor.extract(text)["occupation"] in valid
