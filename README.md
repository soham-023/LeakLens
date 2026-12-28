# LeakLens

**Privacy-preserving AI detection of leaked exam papers.**

LeakLens lets an exam body watch for its sealed question paper turning up in forwarded messages, **without ever handing the paper to the monitor**. The exam body registers only irreversible, keyed fingerprints of its questions. The monitor scores suspicious text against those fingerprints and raises an alert when several questions from the same paper surface together. It copes with OCR noise, reordered options, light paraphrase and Hindi written in Devanagari or Roman script.

Java 21 · Spring Boot 3 · Maven · H2 + Flyway · pure-Java AI core (no paid APIs, no external models)

> **All data in this repository is synthetic.** The sample paper, the leak variants and the training questions were written for this project. None of it comes from a real exam.

---

## The problem

Large competitive exams in India, national entrance tests and state recruitment exams alike, have repeatedly been hit by paper leaks. Leaked questions usually spread through messaging apps such as Telegram and WhatsApp. By then they are rarely clean copies: they are phone photos run through OCR, re-typed text with typos, lightly reworded versions, and translations or transliterations into Hindi, Marathi and other languages.

Spotting a leak early, before or during the exam window, means comparing that noisy text against the real paper. That creates a conflict. Whoever does the monitoring would need the sealed paper, which is the very thing that must not leak.

## Why this is open

Near-duplicate and plagiarism detection is a well-studied field: shingling, MinHash, SimHash and cross-language plagiarism detection all have a long research history. What I could not find is an **open, privacy-preserving tool built for exam-leak monitoring**: one where the paper is registered only as keyed fingerprints, scanning works on noisy multilingual chat text, and alerts are raised per paper instead of per sentence. LeakLens is a small, working reference for that design.

## How it works

```
  EXAM BODY (holds the sealed paper)                 MONITOR (sees only suspicious text)
  ----------------------------------                 ------------------------------------
  questions (plaintext, in memory only)              forwarded message / OCR dump
          |                                                     |
          v                                                     v
  +-------------------------------------------------------------------------------+
  |  TextNormalizer                                                               |
  |   NFKC -> Devanagari digits->ASCII -> Devanagari->Latin transliteration ->    |
  |   strip option labels / Q-numbers -> OCR folding (0/O, 1/l/I, rn/m) ->        |
  |   stopwords (EN + HI/MR) -> phonetic key per word ("velocity"=="वेलोसिटी")    |
  +-------------------------------------------------------------------------------+
          |                                                     |
          v                                                     v
  +-------------------------------------------------------------------------------+
  |  FingerprintVault   K_body = HMAC-SHA256(master, "leaklens/v1/"+examBody)     |
  |   every char 4-gram / word / number -> HMAC(K_body, feature) -> 64-bit        |
  |   -> MinHash (128 slots)   -> SimHash (64-bit)   -> keyed number set          |
  +-------------------------------------------------------------------------------+
          |                                                     |
          v                                                     v
   H2 (Flyway): fingerprints only          LSH (32 bands x 4 rows) candidate lookup
   no question text, ever                               |
                                                        v
                                  LeakScorer: logistic regression over
                                  [MinHash Jaccard, SimHash similarity, numeric overlap]
                                  trained at startup on synthetic pairs -> P(leak) + signals
                                                        |
                                                        v
                                  AlertPolicy: k of n questions matched -> severity
                                  NONE / WATCH / MEDIUM / HIGH / CRITICAL -> leak_alert
```

### The AI core (`com.leaklens.core`)

| Piece | What it does |
|---|---|
| `TextNormalizer` | NFKC, Devanagari digits, transliteration, option-label stripping, OCR-confusion folding, bilingual stopwords, numeric-token extraction |
| `DevanagariTransliterator` | Rule-based Devanagari to Latin: inherent schwa, virama conjuncts, matras, anusvara, word-final schwa deletion |
| `PhoneticKey` | Consonant-skeleton key so English and phonetically spelled Hindi collapse together (`displacement` and `डिस्प्लेसमेंट` both become `dsplsmnt`) |
| `Shingler` | Character 4-grams and word n-grams |
| `MinHasher` + `LshIndex` | MinHash Jaccard estimation, and banded LSH for sub-linear candidate lookup |
| `SimHasher` | 64-bit Charikar SimHash with Hamming similarity |
| `FingerprintVault` | Per-exam-body HMAC-SHA256 keyed feature hashing before any sketching |
| `LeakScorer` + `ModelTrainer` | 3-feature logistic regression trained in Java at startup on augmented synthetic pairs (OCR noise, shuffles, word drops, synonyms, chat wrappers, Hinglish respelling) |
| `AlertPolicy` | Paper-level aggregation: alert when at least k of n questions match, with severity scaled by the share matched |

## Privacy model

- **No plaintext at rest.** `POST /api/papers` normalizes and fingerprints the questions in memory and persists only MinHash signatures, a SimHash and keyed number hashes. Tests check the database for question words after registration.
- **Keyed, not just hashed.** Each feature goes through HMAC-SHA256 with a per-exam-body key derived from a master secret. A stolen fingerprint table cannot be dictionary-attacked without the key, and fingerprints of the same text under two exam bodies can't be linked (tested).
- **Sketches are lossy.** MinHash keeps 128 minimum values out of hundreds of keyed shingles, and SimHash keeps 64 bits. Neither can be inverted to text.
- **Scan output never echoes questions.** Matches are reported as `paperId` + `Q<n>` + scores + fired signals.
- **Honest limit:** whoever holds the key *and* a guess of a question can confirm that guess (that is what matching is). In production the key belongs in a KMS/HSM controlled by the exam body, and the scanning service runs under its authority. `LEAKLENS_MASTER_SECRET` must be set. The bundled default is for development only.

## Run it

Requires JDK 21 and Maven.

```bash
mvn test                      # 125 tests
mvn spring-boot:run           # http://localhost:8080, seeds the SYNTHETIC sample paper
# production-ish:
LEAKLENS_MASTER_SECRET='use-a-long-random-secret' java -jar target/leaklens-0.1.0-SNAPSHOT.jar
# or in a container:
docker build -t leaklens . && docker run -p 8080:8080 -e LEAKLENS_MASTER_SECRET='use-a-long-random-secret' leaklens
```

Startup fails fast on bad settings: the master secret must be at least 16 characters, `lsh-bands * lsh-rows` must fit in `minhash-size`, and `leak-threshold` must be strictly between 0 and 1. Running with the bundled `dev-only-...` secret logs a warning.

### Endpoints

| Method | Path | Purpose |
|---|---|---|
| `POST` | `/api/papers` | Register a sealed paper `{examBody, title, questions[], minMatches}` and get back a `paperId`. Only fingerprints are stored. |
| `POST` | `/api/scan` | Scan suspicious text `{text, source, threshold}` and get per-question matches, probabilities, fired signals, per-paper severity and an explanation. `threshold` (optional, strictly between 0 and 1) overrides `leaklens.leak-threshold` for this scan |
| `GET` | `/api/papers` | Registered papers (metadata only, newest first); `?examBody=` filters by exam body |
| `GET` | `/api/papers/{id}` | One paper's metadata; `404` ProblemDetail when unknown |
| `GET` | `/api/alerts` | Persisted alerts (newest first); `?limit=` (1–500, default 50), `?offset=` (default 0) for paging, and `?minSeverity=medium\|high\|critical` |
| `GET` | `/api/stats` | Counts, model weights and training accuracy, LSH settings |
| `GET` | `/actuator/health` | Health, plus `/liveness` and `/readiness` probes; `/actuator/info` for app info |

Scan responses include `tookMs` and the `threshold` used, and a single scan scores at most 200 segments (plus the whole message).

A paper is rejected if a question is empty after normalisation or two questions are the same after normalisation; the error names the question positions (for example `question 3 duplicates question 1`).

### Errors

Every error is an RFC 9457 `ProblemDetail` JSON body:

| Status | `title` | When |
|---|---|---|
| `400` | `Invalid request` | A field fails validation (the `detail` lists each `field: message`), a query parameter has the wrong type (`limit: 'ten' is not a valid int`), or the service rejects the input (unknown severity, negative offset, duplicate question) |
| `400` | `Malformed request body` | The body is not valid JSON or does not match the request shape |
| `404` | `Paper not found` | `GET /api/papers/{id}` with an unknown id |

### Sample request

A synthetic "forward" mixing an OCR-noisy copy, a Devanagari Hinglish version and a reordered version of three questions from the seeded synthetic paper (`questionLabel` is the question's position in the *sealed* paper, not in the message):

```bash
curl -s -X POST localhost:8080/api/scan -H 'Content-Type: application/json' -d '{
  "source": "synthetic-telegram-forward",
  "text": "bhai kal ka paper, 100% real\n\nQ1. A b1ock of rnass 4 kg rests 0n a frictionIess horizonta1 surface. A horizontal f0rce of 12 N is app1ied to it. What is the acce1eration of the b1ock?\n\nQ2. २ मोल मीथेन के कम्प्लीट कम्बशन के लिए ऑक्सीजन गैस के कितने मोल रिक्वायर्ड हैं?\n\nQ3. Where is the image formed? An object is placed 30 cm in front of the lens. A convex lens has a focal length of 15 cm."
}'
```

Output (real run, IDs will differ):

```json
{
  "scanId": "0eb5e013-d0a8-4975-878b-c470e9041cff",
  "segments": 5,
  "candidateMode": "lsh+exhaustive",
  "matches": [
    { "paperId": "92082a08-…", "questionLabel": "Q2", "probability": 0.9993,
      "jaccard": 0.9375, "simhash": 0.7344, "numericOverlap": 0.4,
      "signals": ["minhash_jaccard=0.94 (shingle overlap)"] },
    { "paperId": "92082a08-…", "questionLabel": "Q3", "probability": 0.9991,
      "jaccard": 0.7266, "simhash": 0.8281, "numericOverlap": 0.6667,
      "signals": ["minhash_jaccard=0.73 (shingle overlap)",
                  "simhash_similarity=0.83 (near-duplicate wording)",
                  "numeric_overlap=0.67 (same numbers)"] },
    { "paperId": "92082a08-…", "questionLabel": "Q4", "probability": 0.5875,
      "jaccard": 0.375, "simhash": 0.7031, "numericOverlap": 0.25,
      "signals": ["minhash_jaccard=0.38 (shingle overlap)"] }
  ],
  "papers": [
    { "paperId": "92082a08-…", "examBody": "DEMO-BOARD",
      "title": "SYNTHETIC Sample Paper - Physics/Chemistry/Biology MCQs",
      "matched": 3, "total": 8, "minMatches": 2, "severity": "HIGH", "alertRaised": true }
  ],
  "explanation": "3 question(s) matched. Paper 92082a08-…: 3 of 8 questions matched (alert at 2) -> HIGH. Strongest: Q2 p=1.00 via minhash_jaccard=0.94 (shingle overlap)."
}
```

`GET /api/stats` reports the model trained at startup, for example weights `[10.346, 2.704, 6.539]`, bias `-7.062`, 265 synthetic training pairs, training accuracy 0.996.

## Web dashboard

Open http://localhost:8080/ after `mvn spring-boot:run`. The dashboard lets you paste a suspicious message (or load an example: OCR-noisy, Hindi re-type, mixed forward, unrelated). It shows the leak probability per question, the signals that fired, the paper-level severity, live stats, the trained model's weights and recent alerts. The API lives under `/api`.

## Tests

125 JUnit 5 tests (`mvn test`), covering:

- normalizer: NFKC, Devanagari digits, OCR folding, option labels, numbers, stopwords
- transliteration, and the English/Hindi phonetic bridge
- MinHash accuracy within tolerance; LSH recall at J≈0.82 (≥95%) and its false-candidate rate at J≈0.03
- SimHash distances
- vault: different keys give different fingerprints, output is deterministic, no plaintext is stored
- scorer: every synthetic leak variant (exact, OCR, reordered, paraphrased, Hindi/Hinglish) is flagged against the right question, and all negatives (including same-topic hard negatives) pass
- aggregation thresholds
- logistic regression training, L2 shrinkage and input checks; phonetic key folding; LSH banding and threshold
- message segmentation and the per-scan segment cap
- `FingerprintIndex` lookups (fingerprint by ref, question count, per-body refs) and the fingerprint column encodings
- `LeakLensService` with a mocked repository: registration, duplicate and empty questions, scan thresholds, alert paging and severity filters, stats
- configuration validation and the dev-secret warning
- `@WebMvcTest` controller slices, including validation details and malformed-JSON / bad-parameter errors
- a full `@SpringBootTest` covering register, scan, alert filters and paging, actuator health and the no-plaintext checks

## Limitations

- **Images need OCR upstream.** LeakLens takes text. Photos and PDFs must go through an OCR engine (e.g. Tesseract with `hin`+`eng`) first. The OCR folding only absorbs common character confusions.
- **Translation isn't solved.** Transliterated Hinglish (English technical terms in Devanagari) matches well. A full, idiomatic Hindi or Marathi *translation* shares few tokens with the English original and will often be missed. Cross-lingual embeddings would be the next step.
- **Heavy paraphrase** that rewrites the stem and drops the numbers can slip under the threshold.
- **Synthetic evaluation only.** The model is trained and tested on made-up data. Real thresholds need tuning on real (authorised) leak samples.
- **Small-index shortcut.** When an index holds 5,000 questions or fewer, scans also score every question exhaustively on top of LSH candidates, for recall. Larger indexes rely on LSH alone.
- **Key custody** is a deployment concern (KMS/HSM), not solved by this repo. In-memory H2 is for demos; point Flyway at PostgreSQL for persistence.

## Resume bullets

- Built **LeakLens**, a privacy-preserving exam-leak detector in Java 21 / Spring Boot 3. Sealed papers are stored only as HMAC-keyed MinHash/SimHash fingerprints, so the monitoring service never holds question text.
- Implemented a pure-Java NLP and similarity pipeline: NFKC + OCR-confusion folding, rule-based Devanagari→Latin transliteration with phonetic keys, shingling, MinHash with LSH banding, and SimHash. It matches OCR-noisy, reordered, paraphrased and Hinglish leak variants.
- Trained a logistic-regression combiner in Java at startup on augmented synthetic data (training accuracy 0.996), added k-of-n paper-level alerting with severity levels and REST APIs, and shipped it with 125 JUnit tests and GitHub Actions CI.

## Project layout

```
src/main/java/com/leaklens/
  core/text     normalizer, transliterator, phonetic key, shingles
  core/hash     MinHash, LSH, SimHash
  core/vault    keyed fingerprint vault
  core/model    logistic regression, augmenter, trainer, scorer
  core/alert    k-of-n aggregation + severity
  persistence   JdbcTemplate repository (fingerprints + alerts)
  service       index + scan orchestration
  web           REST controllers + DTOs
src/main/resources/synthetic   SYNTHETIC paper, leak variants, training questions
```

## License

MIT
