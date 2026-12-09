# My Car Companion v1.6.1 — UI and entry architecture notes

## Implemented in this update

- A single floating **Add** action is available on Home, Fuel, Costs, Care and Garage.
- The searchable Universal Add sheet routes to the existing specialist forms for Fuel / Charge, Cost / Expense, Trip, Maintenance / Service, Reminder and Vehicle Document.
- Existing domain models and repositories remain separate. This deliberately avoids a risky all-in-one database rewrite.
- FASTag wallet top-ups remain visible in Costs history but are omitted from expense totals and monthly / yearly expense trends. Toll deductions remain actual expenses.
- No database schema change is introduced; schema version remains 13.

## Recommended next architecture phase

The current router is a UI entry point, not yet a complete metadata-driven registry. The next safe step is to introduce a typed `EntryDefinition` registry with stable IDs and explicit form profiles. Do not replace `ExpenseLog`, `FuelLog`, `Trip`, `MaintenanceRecord`, `ReminderItem` or `VehicleDocument` with a universal table.

Suggested layers:

1. `EntryRegistry`: stable ID, label, group, form profile, capabilities and default transaction policy.
2. `EntryRouter`: resolves a definition to an existing specialist screen / form and supplies contextual defaults (active vehicle, current odometer, active trip).
3. `EntryFormComponents`: reusable date, odometer, amount, vendor, receipt, notes and trip-link fields.
4. `TransactionPolicy`: separates transaction type (expense, income/recovery, wallet transfer, deposit) from accounting class (running, ownership, excluded, recovery).
5. `CostCalculator`: remains the single source of truth for Running Cost, Net Ownership Cost, TCO and all per-km metrics.
6. Domain repositories: continue saving to the current domain tables, with migrations only when a persisted field is genuinely required.

## Required safeguards before expanding the registry

- Preserve stable catalogue IDs and legacy category mappings.
- Wallet top-ups, refundable deposits and refunds must never silently become ordinary expenses or income.
- Every dashboard, chart, report, export and trip summary must use the same transaction policy.
- Add migration tests with populated old databases and backup round-trip tests.
- Keep the current five-tab navigation and specialist forms for complex entries.

## Visual behavior

The Universal Add sheet uses a searchable, vertically stacked list with a distinct icon tile, clear title and one-line explanation. It uses the app's Material 3 color scheme so it follows light/dark theme settings and avoids a separate visual style system.
