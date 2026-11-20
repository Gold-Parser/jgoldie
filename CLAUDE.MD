# Project Overview

A Java 21 port of **Goldie**, a GOLD Parser engine originally written in D, plus:
- a grammar compiler (`.grm` → parse tables, no GOLD Parser Builder needed) in `goldie.grmc`,
- a `.pgt` program-template engine (`goldie.template`) and a Pebble-template engine (`goldie.pebble`),
- a `goldie` CLI (`parse`, `dumpcgt`, `grmc`, `skeleton`, `pebble`, `pgt2pebble`).

# Original Code

- docs/reference-code/original-gold-template-parser — the decompiled C# source of GOLD Parser Builder itself. This is the single most valuable
asset for continuing this work: it is the actual reference implementation, not a guess. It was supplied by
the user partway through the project and is what the "Checked against the real GOLD Parser Builder source"
README section is based on. If you don't have it anymore, ask the user for it again before doing more
"match the real tool" work — don't guess at C#/.NET Builder behaviour from memory or from the `.pgt` format
description docs alone; those turned out to have gaps and at least one outright wrong guess
(`SpecialCharacterNames`'s punctuation spellings) that `src.zip` caught.

if needed again: `template-description-extended.md` and `template-description-short.md` (the two versions of the `.pgt` format description,
already read and reflected in the code and `docs/template-desc*.md` inside the project), 
and `docs/reference-code/original-goldie-code` (the original D source Goldie was ported from
already fully consumed; the Java project is the complete port).

## Essential Commands
Always run formatting and type checks before finishing a task:
- `pnpm dev` — Start the local development server
- `pnpm test <path/to/file>` — Run a single test file (prefer this over the full suite for speed)
- `pnpm format` — Format code with Prettier/Biome
- `pnpm check` — Run linter and TypeScript type-checking (`tsc --noEmit`)

## Architecture & Key Directories
- `src/app/` — Next.js App Router pages and layouts
- `src/app/api/` — REST API route handlers (use Server Actions in `src/actions/` for mutations when possible)
- `src/db/schema.ts` — Drizzle database schema definitions
- `src/components/ui/` — Reusable primitive UI components

## Code Conventions & Rules
- Use **named exports** for all components and utilities (except Next.js `page.tsx` and `layout.tsx`).
- Keep files concise; extract business logic out of React components into `src/lib/`.
- Validate all external inputs and API payloads with Zod.
- **Do not** modify files inside `src/db/migrations/` manually; generate them via `pnpm db:generate`.
- **Do not** commit `.env` files or hardcode API keys.

## Additional Context
For deeper domain-specific guidelines, read the relevant doc before starting work:
- `docs/auth-flow.md` — Authentication and session handling
- `docs/api-patterns.md` — Error codes and pagination standards
