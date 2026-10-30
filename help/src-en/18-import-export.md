---
title: Import / Export Excel
group: Administration
who: Administrators, HR
summary: Export data from several modules into one file, edit it and import it back with a preview step; import initial data when you start using the app.
---

Open **Import / Export**.

![Import / Export screen](img:excel)

## Export data

1. Tick the modules to export (employees, departments, positions, shifts, shift assignments, attendance, salary grades, formulas, variables, payroll,
   leave types, leave balances). Leave all unticked = export everything.
2. Click **Select & Export**. The Excel file has one sheet per module; the first column is **Command**.

Text columns (phone, ID card number (CCCD), bank account, etc.) are formatted as Text, so leading zeros are kept.

## Download the template (first-time import)

A new company has no data to export as a sample: click **Download template** in the **Import Data** panel.

![Download template button in the Import Data panel](img:excel-template)

- One sheet per data type, **with only a header row** containing exactly the importable columns.
- The last sheet, **Instructions**, lists each column: required or not, an **example** and notes (date format `dd/MM/yyyy`, time `HH:mm`,
  where to find reference codes, etc.). The file opens on this sheet.
- Fill in from row 2 and write `MERGE` in the **Command** column for each row to import. For new employees leave **Employee code** empty and the system assigns one
  from the company code; if you enter one yourself it must start with the company code (company `TH` → `TH0123`), and the email must use the company email domain —
  otherwise the preview reports an error on that row.
- You can fill in departments and the employees in them in the **same file**: the preview understands that the department will be created first.

The **Contracts** screen and **Company settings → Work calendar** (holidays) also have their own **Download template** button next to **Import Excel**.

## Import data

1. Open the exported (or template) file and edit / add rows. In the **Command** column write `CREATE` (add), `UPDATE` (edit), `MERGE` (add or update by code) or `DELETE` (remove).
   Rows with an empty **Command** cell are skipped.
2. In the **Import Data** panel, choose the `.xlsx` file.
3. BossKin shows a row-by-row **preview**: new, updated (old value → new value), deleted, warnings, errors.
4. Review, then **confirm**. Download the **result file** to see error rows, fix them and import again — importing the same file again does not create duplicates.

The preview shows **only rows that changed**: importing the file you just exported reports that nothing changed. A file exported in the English UI
or the Vietnamese UI can be imported back either way.

The import order is automatic, based on dependencies: departments → positions → salary grades → shifts → leave types → variables → formulas → employees → leave balances → shift assignments →
attendance → payroll.

> **Note:** Employee accounts created from Excel get random passwords. After importing, go to **Roles → User → Export temporary passwords**
> to get the password file to hand out to employees.

The **History** section at the bottom of the page records exports / imports, filterable by type, module and date.

### What can be exported / imported

Besides employees, departments, positions, shifts, shift assignments, locations, attendance, salary grades, formulas, variables, leave types, leave balances (and payroll — export only), this screen also exports / imports:
**Company settings** (one setting per row: the Setting Key and Value columns; blank = keep, `-` = clear the value), **Work calendars**, **Shift rotations**, **Leave accrual rules**, **Document types**,
**Pay time bands** and **Time band rates** (when the time-band feature is on) and **Time clocks** (name, serial number and enabled flag only; addresses and passwords are set on the Time Clocks screen, and devices created from a file are always disabled).

Additional types: **Holidays**, **Dependents** (tax code / ID are masked unless you may view sensitive data), **Job history** (only new entries can be added, or entries that have not started yet removed; existing entries cannot be edited),
**Labor contracts** and **Contract allowances** (rows with the same contract number form the new allowance set; appendices, termination and deleting contracts are done on the Contracts screen),
**Products**, **Product prices** and **Output** for piece-rate pay (new output is always pending — approval is done on the Output screen), **KPI sets** (the spec is one JSON cell), **KPI assignments**, **KPI targets**
and **Workflow templates** (form fields and approval steps are JSON; approvers are written as a role name or email), **KPI entries** (Entry ID column: with an ID = edit / delete, blank = add) and **Shift registration rounds** (departments by code; employee registrations and approval are done on the Registration screen). Contract allowances are merged: each row adds / edits only the allowance with that code, blank cells keep the old value, a DELETE row removes that allowance. The AI pack always masks ID / tax code / bank account numbers.
**Roles** and **Account roles** exist in Excel only (not in the AI pack) and follow the permission rules: you need the role / user management permission, can only grant permissions you hold,
cannot edit your own role or system roles, cannot assign roles to yourself, and cannot delete roles via file. The AI pack accepts at most 500 rows per type per import.
Each type shows only when your company has the feature and you have the permission. A few sensitive settings (payroll, insurance, time zone…) can only be changed with Excel, never by AI.

## Using AI to set up or convert data

When your company has the **AI pack** feature, this screen has two extra buttons: **Create pack for AI** (next to **Select & Export**) and **Import the AI's result** (next to **Download template**).

1. In **Export data**, select the items to give the AI (none = all), then click **Create pack for AI**.
2. Choose **New setup** or **Adjust**, type **your request**, read the risk warning and tick **I understand and agree**, then click **Create pack**. Download the `.md` file (or **Copy**).
   If you select employees, shift assignments, attendance, payroll or leave balances, the pack includes real data for the **current month** (untick **Include personal data** to keep it out).
3. Give the file to your AI assistant (attach an old Excel file if you want it converted). The AI asks about anything missing, then returns one JSON block — or a `bosskin-ai-result.json` file.
4. Click **Import the AI's result** and paste the JSON, or choose the `.json` file in **Import data**. BossKin shows a **preview** like an Excel import, with the payroll formula **effective date**: check carefully, tick the confirmation and click **Confirm import**.

> **Note:** AI can invent variables or misread the business rules; a syntactically valid formula can still calculate pay wrongly. Always preview, check against real numbers and have accounting / HR review it.
> The pack contains company configuration and amounts — give it only to AI services you trust. AI results are never applied automatically, only when you confirm. The AI can only **add or edit** by code, never delete data.

Other screens (Employees, Contracts, Shifts, Attendance, Holidays, etc.) also have their own **Export Excel / Import Excel** buttons that work the same way: you always
get a preview before importing.
