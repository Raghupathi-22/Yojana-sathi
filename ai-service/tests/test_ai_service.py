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
