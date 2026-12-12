---
name: Interactive Learning Studio
colors:
  background: '#141223'
  surface: '#242138'
  surface-variant: '#37334b'
  on-surface: '#faf8ff'
  on-surface-variant: '#cec8e1'
  outline-variant: '#504964'
  primary: '#d5fb70'
  on-primary: '#161123'
  ink: '#1a1237'
  lavender: '#b7a2ff'
  cyan: '#80e4e4'
  apricot: '#ffab76'
  rose: '#ffaccf'
  sky: '#88beff'
  yellow: '#fff09d'
---

# Interactive Learning Studio

The product owner approved Direction B for Phase 10. This replaces Contemporary Clinical as the v1 visual identity. The [approved source, tokens, boards and prototype](https://drive.google.com/drive/folders/1Au7jA4CkX1_Qhx-iFRujbZHZ29yOUpwn) establish the visual reference. Press 2 in the downloaded interactive prototype. The numbered product documents and accepted decisions continue to govern behavior, privacy and architecture, including ADR-0012 and ADR-0018.

## Visual language

Use the shared properties in `frontend/src/styles/tokens.css` and existing UI primitives. Place light text on midnight surfaces. Reserve bright panels for the central task, activity identity and specific learning context. Use dark ink on bright surfaces, lime for actions on midnight and dark buttons on bright panels. Keep long explanations on quiet surfaces.

Use Hanken Grotesk with heavy, tightly spaced headings, occasional italic emphasis, sentence case questions and relaxed body text. Group related content on a four-pixel spacing scale. Use generous rounded corners, pill actions, subtle dots and offset shadows on illustrated objects. Keep illustrations clear of text as titles wrap. Use decorative SVG art from the approved prototype separately from authorized educational media.

## Learning journey

- Home prioritizes the current mission or quick start in lavender. Lime highlights reviews. The rose Daily Inspiration panel uses the existing 370-message local calendar rotation independently of server state. Recent topics use alternating accents without encoding mastery.
- Topic groups subject context, mission action, mapped materials, qualitative evidence and review opportunities. Keep readiness, limitations and unavailable data explicit.
- Use cyan for Understanding, lavender for Retrieval, sky for Connection, apricot for Application, yellow for Visual identification and rose for Reflection. Pair each color with text and a recognizable symbol. Keep one question and one response group. A selected radio shows the student's choice only.
- Show feedback after confirmation. Preserve the submitted response, evaluated reasoning and available continuation. Completion summarizes recorded practice and future review opportunities. Keep unavailable and insufficient evidence distinct.
- Review emphasizes reasons and availability. Progress pairs qualitative labels with accents. Use the shared dark surfaces for authentication, settings, organization, material browsing and recovery states.

The Learning Engine controls sequencing. Server responses supply state, evidence, review eligibility and source access. Never import prototype simulations, invented recommendations, avatar data or scores. Decorative art has no assessment meaning. Keep original figures clear of overlays and withhold identifying captions until authorized feedback.

## Interaction and reflow

Use a desktop navigation rail and compact bottom navigation with persistent access to account controls. Stack mission panels at narrow widths, keep the question close to its response and expose sources in a named, dismissible drawer. Maintain a single interaction state when resizing. Allow text wrapping and enough space to scroll focused controls above fixed navigation at 320px.

Use visible focus rings, native controls, meaningful names and explicit error text. Keep decorative icons and option letters out of accessible names. Use short entrance and press transitions only when motion preferences permit. Avoid delays, looping decoration and token-by-token announcements. Verify keyboard, zoom, contrast, screen reader and reduced-motion behavior with the [Phase 10 gate](../testing/phase-10-ux-gate.md).
