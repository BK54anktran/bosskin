---
title: Custom data tables
group: Administration
who: People who manage tables (Manage data tables permission); people who view / enter rows by the table's permissions; employees who enter their own rows
summary: The company builds its own tables (columns, data types, employee / department links), fills them by hand or from Excel, filters by column and adds them to the menu.
---

## What a data table is

A data table is a small spreadsheet of your company: you name the table and choose its columns (text, number, money, date, time, yes / no, choice, **employee**, **department**) to record things BossKin does not cover — for example business trips, technician timesheets or an equipment loan book.
The system administrator turns the feature on for the company (*Data tables*). The maximum number of tables is set per company by the system administrator (default 20); each table has up to 30 columns and 50,000 rows.

## Create a table

1. Go to **Settings → Data tables → Add table**.
2. Fill in **Table name** and **Table code** (capital letters, digits, underscores — cannot be changed later).
3. *Add button label*: the text on the add-row button (empty = "Add row"). Turn on **Show in menu** to give the table its own entry in the **Data** group (up to 8 tables).
4. *Employees enter their own*: None / View and enter own rows. Roles allowed to open the table and to enter rows: pick roles, **empty = every role that has the permission**.
5. Add columns: name, type, required or not. The *first* **Employee** / **Department** / **Date** column decides whose row it is, which department and which date — used for filtering and for limiting who sees what.

**Header group:** each column has an optional *Header group* field. **Adjacent** columns with the same group name appear under one merged header cell — for example a "Time" group above "Planned" and "Actual"; columns without a group span both header rows. The exported Excel file has the same two merged header rows and can be imported back. On phones it reads "Time – Planned".

**Column description:** each column has an optional *Description* field (up to 200 characters). A column with a description shows a small ⓘ next to its name: hover it in the table header, tap it on phone cards and in the entry form. In the Excel template the description appears on the Guide sheet.

Once a table has data, the type of a column that holds data cannot change, and the first Employee, Department and Date columns cannot be changed or removed.

## View and enter rows

Open the table from the **Data** menu.

- **From date / To date** are required and default to today; pick another date to see that day's rows.
- **Columns** button (column icon, next to the ⋮ button): tick / untick to show or hide each column on screen; at least one column always stays, and your choice is remembered per table on the device you use. A table wider than the screen has a horizontal scrollbar at its bottom, and the column headers stay in place while you scroll down.
- **Department** field (shown when the table has an Employee or Department column): filters by the department of the row's employee.
- **Filters**: tick the columns to filter by (only this table's columns: employee, department, choice, yes / no, text). The filter field appears below; click it to search and pick.
- The **Add** button (named by the company) opens the form; the pencil edits, the bin deletes.
- Employees see and edit only their own rows when the table allows *Employees enter their own*; people with the edit permission see rows within their role's department scope.

## Excel export / import

Click the three dots at the top right:

Data tables use the system's shared **Import / Export** screen (each table is a data type in the **Data tables** group), so they have the same export / import history as other types.

- **Export Excel**: the rows you may view, **matching the search, dates, department and filters currently selected on screen** (the ⋮ button on the table screen). To pick employees / a date range / departments yourself, use the *Excel export / import* screen → Export options; with a **Command** column, an **ID** column and reference name columns for employees / departments. The sheet is named after the table.
- **Download template**: an empty file with the table's columns + a Guide sheet.
- **Import Excel**: choose the file, preview (new / changed / error rows), then confirm. **Command** column: `MERGE` (empty ID = add a new row, an ID = edit that row), `CREATE` (add, no ID), `UPDATE` (edit, needs ID), `DELETE` (delete the row). A row with an empty Command is skipped. Employees / departments are written as **codes**. Rows with errors are reported separately and the valid rows are still imported. Importing needs the *Edit data tables* permission (people who only have self-entry cannot import Excel).

## Permissions

| Permission | Can do |
|---|---|
| View data tables | View rows within scope |
| Edit data tables | Add / edit / delete rows |
| Enter my own data | Enter own rows |
| Manage data tables | Create / edit / delete table definitions |

## Using MCP

An MCP key with the matching permissions can read / write tables; enter many rows at once with `POST /api/v1/custom-tables/{code}/records/bulk` (up to 500 rows, one confirmation for the whole batch).
