# Contributing to LeakLens

Thanks for helping. LeakLens handles exam papers that must never leak, so the bar for changes is mostly about privacy.

## Ground rules

- **No plaintext questions, ever.** Nothing that stores, logs or returns question text, or scanned message text, will be merged. Persist and log ids, counts and scores only. `LeakLensIntegrationTest` checks the database for question words; extend it when you add storage.
- **Synthetic data only.** Test fixtures and samples under `src/main/resources/synthetic` are made up. Never commit questions from a real paper, even an old or public one.
- **Keyed before sketched.** Any new feature that goes into a fingerprint must pass through the per-exam-body HMAC in `FingerprintVault` first.

## Building

Requires JDK 21 and Maven.

```bash
mvn verify            # compile, run every test, build the jar (same as CI)
mvn spring-boot:run   # http://localhost:8080 with the synthetic sample paper seeded
```

CI runs `mvn -B verify` on every pull request to `main`; a red build is not merged.

## Making a change

1. Branch from `main` (`feat/...`, `fix/...`, `docs/...`).
2. Keep each commit small and self-contained, and make sure every commit builds and passes tests.
3. Write commit messages in [Conventional Commits](https://www.conventionalcommits.org/) style:
   `feat(api): ...`, `fix(scan): ...`, `test(service): ...`, `docs: ...`, `chore(deps): ...`.
4. Add or update tests with the code: core algorithms get plain JUnit tests, controllers get `@WebMvcTest` slices,
   and end-to-end behaviour goes in `LeakLensIntegrationTest`.
5. Update the endpoint table in `README.md` when you change the API.
6. Open a pull request against `main` describing what changed and why.

## Code style

- Follow `.editorconfig` (4 spaces for Java, LF line endings).
- Prefer records for DTOs and immutable values.
- Reject bad input with a clear message: request validation via `jakarta.validation`, domain checks via
  `IllegalArgumentException`. Both become `400` ProblemDetail responses in `ApiExceptionHandler`.

## Reporting a security issue

Please don't open a public issue for anything that could expose fingerprints, keys or question text. Contact the
maintainer privately through GitHub instead.
