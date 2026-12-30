# YojanaSathi: App Guide

> **YojanaSathi** (योजना साथी, "Scheme Companion") helps every Indian family find and claim the government benefits they are entitled to, in their own language, for free.

---

## 1. What is YojanaSathi?

India runs **1,000+ central and state welfare schemes**: farmer income support, pensions, scholarships, free health insurance, housing help, cheap insurance, business loans and more. Many families who qualify **never claim them**, because:

- they don't know the scheme exists,
- the rules are written in complex government language,
- they don't know which documents are needed, or
- they depend on middlemen who overcharge.

YojanaSathi fixes this. A citizen answers a few simple questions (or just types or says them in their own words), and the app shows:

1. **Which schemes they qualify for** and **why** (in plain language).
2. **How much they can get**: yearly cash, one-time support, insurance cover, loans and pensions, shown separately so nothing is exaggerated.
3. **Which documents to keep ready** and **how to apply**, with a link to the official site.
4. An **"Apply for me"** option: a trained partner (a Common Service Centre operator or field agent) calls back and helps with the application.

---

## 2. Who is it for?

| User | What they get |
|---|---|
| Farmers | PM-KISAN, Kisan Maandhan pension, crop and land-linked schemes |
| Women | Ujjwala gas connection, marriage assistance, women-specific state schemes |
| Students | Scholarships (SC/ST/OBC/minority), education support |
| Workers & street vendors | Shram Yogi pension, SVANidhi loans, insurance |
| Artisans & small businesses | PM Vishwakarma, Mudra loans |
| Senior citizens | Old-age pension, Ayushman health cover for 70+ |
| Every adult with a bank account | ₹2 lakh insurance for ₹20/₹436 a year (PMSBY / PMJJBY) |
| **Admins / NGO / CSR partners** | Admin panel to manage schemes, handle applications and see impact numbers |

---

## 3. Why use YojanaSathi? (Why people trust it)

- ✅ **Free to check.** No payment, ever, to see your schemes.
- ✅ **No Aadhaar, OTP or bank details needed** to check eligibility.
- ✅ **Never handles your money.** Benefits go directly from the government to your bank account.
- ✅ **Explains "why".** Every result lists the exact reasons you qualify, plus anything you should confirm.
- ✅ **Official sources.** Each scheme links to the official government website.
- ✅ **Your language.** English, हिन्दी (Hindi) and తెలుగు (Telugu).
- ✅ **Privacy first.** Eligibility checks are anonymous. Name and phone are asked **only** if you choose "Apply for me", and **only with your consent**.
- ✅ **Honest totals.** Cash, insurance cover and loans are never added together into one inflated number.

---

## 4. Features

### For citizens (Android app + website)
| Feature | Description |
|---|---|
| **Eligibility check** | 8 simple questions → list of matching central + state schemes |
| **"Ask in your words" (AI chat)** | Type naturally, e.g. *"I am a 45 year old farmer from a village in Telangana, income 1 lakh"* or in Hindi/Telugu. The assistant understands and asks only what is missing. |
| **Benefit summary** | Yearly cash, one-time support, insurance cover, maximum loan, pension schemes |
| **Why you qualify** | Plain-language reasons for every scheme |
| **Documents & how to apply** | Checklist + steps + official link |
| **Apply for me** | Request a callback from a partner; get a tracking code like `YS-7K2M9QXA` |
| **Track application** | Enter the tracking code to see status (no personal data shown) |
| **Browse all schemes** | Search and filter by category and state |
| **3 languages** | English, Hindi, Telugu (website switcher; Android follows phone language) |

### For admins (web admin panel)
| Feature | Description |
|---|---|
| **Secure login** | Admin username/password (set on the server) |
| **Dashboard** | Active schemes, applications by status, top schemes, checks by state & channel (web / Android / chat) |
| **Scheme management** | Create, edit, activate/deactivate schemes; set eligibility rules (age, income, gender, occupation, category, rural/urban, disability); record "last verified on" date |
| **Application desk** | See all "Apply for me" requests, call the citizen, update status (NEW → CONTACTED → SUBMITTED → APPROVED/REJECTED → CLOSED) and add notes |
| **AI import** | Paste a scheme guideline or notification → AI drafts the scheme with rules and documents → admin reviews and saves. Drafts are saved **inactive** until verified. |

---

## 5. How to use: citizen

### Website
1. Open the site (e.g. `http://localhost:3000` or your domain).
2. Choose your language (top-right).
3. **Check eligibility** tab → fill age, gender, state, family yearly income, work, category, area, disability → **Show my schemes**.
4. Read the summary and the scheme cards. Open **Documents & How to apply** on any scheme.
5. Want help? Tap **Apply for me**, enter name, mobile number, state and district, tick consent and **Submit**. Save the tracking code.
6. Later, open **Track application** and enter the code.

**Or** use **Ask in your words**: type about yourself in any of the 3 languages. The assistant asks follow-up questions and then shows your schemes.

### Android app
1. Install the APK (or the Play Store build).
2. Home screen → **Check eligibility**, **Ask in your words**, **All schemes** or **Track application**.
3. Tap any scheme for details, documents, the official website and **Apply for me**.

> ⚠️ YojanaSathi will **never** ask for your OTP, PIN or bank password. Anyone asking for these is not from YojanaSathi.

---

## 6. How to use: admin

1. Open `/admin/` (e.g. `http://localhost:3000/admin/`) and log in.
2. **Dashboard**: daily overview.
3. **Schemes**:
   - **+ New scheme** to add one manually, or **Edit** an existing scheme.
   - Leave a rule empty to mean "no restriction".
   - Set **Last verified on** whenever you check the scheme against the official source.
   - **Deactivate** a scheme that has closed (it disappears for citizens but history is kept).
4. **Applications**: filter by status, call the citizen, change status, add notes, **Save**.
5. **AI import**: paste official text → **Create draft** → review every field → enable **Active** only after verification → **Save**.

---

## 7. How eligibility works

Each scheme stores simple rules. A citizen matches a scheme when **no rule rejects them**:

| Rule | Example |
|---|---|
| State | Telangana-only scheme → only `TS` residents |
| Age range | PMJJBY: 18-50 |
| Max family income/year | PM-JAY sample rule: ≤ ₹2,50,000 |
| Gender | Ujjwala: women only |
| Occupations | PM-KISAN: farmers |
| Social category | Post-matric scholarship: SC |
| Area | PM Awas Gramin: rural |
| Disability | Disability-specific schemes |

If the citizen didn't give some detail (for example in chat), the scheme is **still shown** with a **"Please confirm"** note instead of being hidden, so nobody misses a benefit because of a skipped question.

---

## 8. Data & privacy

| Data | When collected | Why |
|---|---|---|
| Age, state, income, work, category… | Eligibility check | Matching only; stored **anonymously** (state, work, age band, match count) for statistics |
| Name, mobile, district | Only on "Apply for me" + explicit consent | So a partner can call back |
| Tracking code | On application | Lets the citizen check status without logging in |

- The public tracking page never shows name or phone.
- Admin access is password protected; use HTTPS in production.
- Designed to align with India's **Digital Personal Data Protection Act, 2023**: purpose-limited, consent-based, no selling of data.

---

## 9. Scheme data: important note

The included schemes are **sample data** for development and demos. Amounts and eligibility are simplified. **Before going live, verify every scheme against its official source** (scheme guidelines, myScheme.gov.in, ministry and state portals) and set the "Last verified on" date in the admin panel.

---

## 10. Business model (how YojanaSathi sustains itself)

1. **Lead partnerships**: banks, NBFCs and insurers pay per approved Mudra/KCC/education loan or PMJJBY/PMSBY enrolment.
2. **Assisted applications**: a small service fee (₹49-199) shared with partner operators.
3. **CSR & NGO programmes**: paid drives to enrol a target number of families in a district, with dashboard-backed impact reports.
4. **Government & bank partnerships**: financial inclusion and scheme saturation campaigns.
5. **Premium (optional)**: family profiles, new-scheme alerts and deadline reminders.

Checking eligibility always stays **free**.

---

## 11. Roadmap

- Voice input/output in regional languages
- WhatsApp bot using the same `/api/chat` endpoint
- More states (AP, KA, TN, MH…) and 500+ verified schemes
- SMS/WhatsApp status updates for applications
- Partner (field agent) role with district-level access
- Daily automated monitoring of official sources (PIB, Gazette, state portals) feeding the AI import queue

---

## 12. FAQ

**Is YojanaSathi a government app?**
No. It is an independent helper that points you to official government sources. Always confirm on the official website.

**Do I have to pay?**
No. Checking schemes is free. YojanaSathi never asks for money to check.

**Why does it say "Please confirm"?**
You skipped a detail that the scheme depends on (for example income). Check that point yourself before applying.

**I submitted "Apply for me". What next?**
A partner will call you on the number you gave. Keep your documents ready and track status with your code.
