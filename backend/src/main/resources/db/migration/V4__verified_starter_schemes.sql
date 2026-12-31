-- Review of three starter catalogue records against the official sources on 2026-12-31.
-- Preserve any prior administrator edits with an existing verification date, and preserve active status.
UPDATE schemes SET
  short_description='Renewable one-year term life insurance for eligible bank account holders aged 18 to 50.',
  details='Rs 2 lakh is payable upon death of the insured person, subject to policy terms. Annual premium Rs 436; official rules provide pro-rata entry premiums for some new members. Consent and auto-debit are required, and renewal and claim conditions apply.',
  benefit_amount=200000, benefit_text='Life cover Rs 2 lakh; annual premium Rs 436 (subject to official policy terms)',
  min_age=18,max_age=50,max_annual_income=NULL,gender='ANY',occupations=NULL,social_categories=NULL,area_type='ANY',requires_disability=FALSE,
  how_to_apply='Check the official rules, then enrol through a participating bank. Confirm account eligibility, consent and renewal terms.',
  official_url='https://financialservices.gov.in/pradhan-mantri-jeevan-jyoti-bima-yojana-pmjjby',
  last_verified_on='2026-12-31',updated_at=CURRENT_TIMESTAMP
WHERE code='PMJJBY' AND last_verified_on IS NULL;

UPDATE schemes SET
  short_description='One-year renewable personal accident insurance for eligible bank account holders aged 18 to 70.',
  details='Rs 2 lakh is payable on accidental death or specified permanent total disability; Rs 1 lakh for specified partial disability. Annual premium Rs 20. Requires consent and auto-debit, subject to official policy terms.',
  benefit_amount=200000,benefit_text='Accident cover up to Rs 2 lakh; annual premium Rs 20',
  min_age=18,max_age=70,max_annual_income=NULL,gender='ANY',occupations=NULL,social_categories=NULL,area_type='ANY',requires_disability=FALSE,
  how_to_apply='Check the official rules and enrol through a participating bank. Confirm consent, auto-debit and policy conditions.',
  official_url='https://financialservices.gov.in/pradhan-mantri-suraksha-bima-yojana-pmsby',
  last_verified_on='2026-12-31',updated_at=CURRENT_TIMESTAMP
WHERE code='PMSBY' AND last_verified_on IS NULL;

UPDATE schemes SET
  short_description='Hospital-treatment cover for Indian senior citizens aged 70 or above, irrespective of income.',
  details='Up to Rs 5 lakh per year on a family basis under official rules. Age is determined from Aadhaar, and official e-KYC is required. Some existing public health scheme beneficiaries must choose one scheme; family and top-up rules apply.',
  benefit_amount=500000,benefit_text='Health cover up to Rs 5 lakh per year on a family basis, subject to official rules',
  min_age=70,max_age=NULL,max_annual_income=NULL,gender='ANY',occupations=NULL,social_categories=NULL,area_type='ANY',requires_disability=FALSE,
  documents='Aadhaar card (for official age verification and e-KYC)',
  how_to_apply='Read the National Health Authority FAQ, then enrol on https://beneficiary.nha.gov.in or the official Ayushman app.',
  official_url='https://nha.gov.in/img/resources/English_FAQs_related_to_the_benefits_for_senior_citizens.pdf',
  last_verified_on='2026-12-31',updated_at=CURRENT_TIMESTAMP
WHERE code='PM_JAY_70' AND last_verified_on IS NULL;
