# Apex legal documents

The current privacy policy, terms of use and security page are the pages on <https://apexcloud.app>. Their source is in `apps/site/src/privacy/`, `apps/site/src/terms/` and `apps/site/src/security/`. The `privacy.md` and `terms.md` files in this folder only link to those pages; they do not copy their text.

| Document | File | Site |
|---|---|---|
| Privacy policy | [privacy.md](en/privacy.md) | <https://apexcloud.app/privacy/> |
| Terms of use | [terms.md](en/terms.md) | <https://apexcloud.app/terms/> |
| Security | — | <https://apexcloud.app/security/> |
| Third-party notices | [third-party-notices.md](en/third-party-notices.md) | — |

The third-party notices do live here: the site’s terms and [CONTRIBUTING](../../CONTRIBUTING.md) link to them.

## Changes

Change legal text only in the site pages. If the app changes what it sends, to whom, or for how long (for example telemetry, a new service, or the relay’s logging configuration), update those pages and the privacy user guides in the same commit. If the shipped dependencies change, update the third-party notices.

`npm --prefix apps/site run deploy` refuses to publish while any `[[COMPLETAR: …]]` placeholder remains in the built site.
