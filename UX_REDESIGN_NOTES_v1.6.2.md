# My Car Companion UX redesign — v1.6.2

## Design direction
Adaptive premium: restrained navy/slate foundation, teal secondary actions, warm gold accent, warm light background and deep-navy dark surfaces. Existing System / Light / Dark setting remains authoritative.

## Navigation
- Phone layout: five destinations remain in bottom navigation (Home, Fuel, Costs, Care, Garage).
- Expanded layout (available width >= 640dp): five destinations move to a labelled left NavigationRail.
- Add entry remains reachable on every destination. On phones it is a floating action button; on expanded layouts it is the rail header action. The sheet is shown only once.
- Costs now uses a receipt icon to distinguish financial activity from general tools.

## Preserved
No database schema change (version 13 remains); no domain model or repository rewrite. Existing specialist forms, Universal Add routes, calculator, accounting policies, backups, document storage, trip links, reminders, maintenance, Android Auto and widget code are retained.

## Validation still required
This package was source-edited and ZIP-checked, but an Android Gradle build and physical-device QA could not be run in this environment. Follow `RELEASE_CHECKLIST.md`; particularly test navigation at phone width and at >=640dp, theme contrast, quick-add routing, keyboard insets, and install-over signing identity.

## Future UX work recommended
1. Rework Home content hierarchy with a vehicle identity card, cost/km summary and attention queue while preserving current dashboard calculations.
2. Rework Costs around search, recent/favourite categories, and explicit Actual / Transfers / Income views.
3. Standardize form section spacing, sticky save actions, validation and receipt attachment affordances across existing specialist forms.
4. Add a unified chronological vehicle activity timeline with filters.
5. Conduct TalkBack, large-font, landscape, foldable, and low-width testing.
