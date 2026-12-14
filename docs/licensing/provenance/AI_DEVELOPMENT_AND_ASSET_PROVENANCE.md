# AI-Assisted Development and Asset Provenance

This page records the project owner's clarification about how NetGate was
developed and how its assets were made. It is a factual provenance record, not a
legal conclusion.

## Owner statement (recorded as provided)

> NetGate was conceived and directed by its project owner. The owner independently
> researched desired features and technical approaches, instructed AI tools to
> generate initial implementations, and subsequently reviewed, researched,
> refined, corrected, and modified generated code. AI tools served as development
> assistants under the owner's direction and final decision-making authority.
>
> The owner also instructed AI tools to create launcher artwork and visual assets.
>
> The DPI engine was researched by the owner and implemented through AI-assisted
> development under the owner's direction.

## What this means, and what it does not mean

- AI tools were used as assistants. Their use does not transfer copyright ownership
  to the AI provider.
- AI-generated material is **not** automatically eligible for exclusive copyright.
  This record does not claim exclusive copyright over AI-generated output.
- A Git author or bot identity (for example Copilot, a bot account, or a CI
  identity) is **not**, by itself, evidence of an unknown human copyright owner.
- Owner direction and review do **not** by themselves prove that every generated
  output is independently copyrightable.
- AI-generated code is **not** assumed to be free of third-party code. Generated
  code can reproduce, imitate, or embed third-party source.
- Feature ideas and general technical inspiration are **not** proof of source-code
  copying.

## DPI engine — required provenance check (retained)

The DPI bypass engine (`DpiBypassEngine.kt`, `LocalFilteringProxyServer.kt`) was
researched by the owner and built with AI assistance under the owner's direction.
The owner further states it was not copied from another project. Because AI-assisted
code can still contain recognizable third-party source, this check is **retained as
open**:

- [ ] Scan the DPI engine for identifiable third-party source-code reuse or
      adaptation (verbatim blocks, distinctive identifiers, copied comments, or
      matching constant tables).
- [ ] If reuse is found, attribute it and record the applicable license before any
      redistribution claim.
- [ ] Do not rewrite or expand the DPI implementation as part of this licensing task.

## AI service terms — recorded limitations

- **Freebuff** — the user owns generated output; the provider does not claim
  ownership. Output may not be unique, and a license to process content is granted,
  including for AI-training features.
- **Google AI Studio / Gemini** — Google does not claim ownership of generated
  content, but may generate the same or similar content for others. Users are
  responsible for use and license compliance. Free services may use submitted
  content for improvement.
- **GitHub Copilot** — GitHub does not claim ownership of input or output. Output
  may contain third-party or open-source material, and the user is responsible for
  third-party license compliance.

These terms are recorded as limitations. They do not override the license terms of
any third-party code that may be present in the repository.

## Related records

- Third-party notices: [`../../../THIRD_PARTY_NOTICES.md`](../../../THIRD_PARTY_NOTICES.md)
- Asset attribution: [`../assets/ATTRIBUTION.md`](../assets/ATTRIBUTION.md)
- Licensing index: [`../README.md`](../README.md)
