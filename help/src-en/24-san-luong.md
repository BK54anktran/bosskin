---
title: Piece-rate pay (Output)
group: Administration
who: People who manage products and unit prices (Manage output permission); people who record for others and approve output (Record and approve output permission); employees on a "Piece" grade who record their own output
summary: The company defines products and unit prices by effective date, employees record output, managers approve it, and the amount feeds the payroll formula.
---

## What is piece-rate pay

For workers paid by quantity, the amount of one record = **quantity × the product's unit price on the work date × the salary grade's coefficient**. BossKin adds up the **approved** records of the period into variables for the payroll formula; the company decides how to add them to pay (the system never adds them by itself).
The feature is turned on for the company by the system administrator (*Piece-rate pay*), then the company turns on **Enable piece-rate pay for the company** in *Company settings → Output* (**off** by default). The **Output** menu is in the *Shifts & attendance* group, right after Attendance.

![The on / off card in Company settings](img:san-luong-caidat)

## Salary grade of type "Piece"

In *Payroll → Salary grades → Add salary grade* choose type **Piece** (shown only when the company has turned piece-rate pay on). It has no base rate, only a **Piece-rate coefficient** (above 0, at most 10): senior workers use a bigger coefficient, for example 1.2; helpers 0.8. Assign employees to the grade like any other. Only employees on a *Piece* grade can record output.

![Salary grade dialog, Piece type](img:san-luong-bac)

## Products and unit prices (Manage output permission)

**Output** menu → **Products & unit prices** tab → **Add product**: **Code** (capital letters, digits, underscore; cannot change later), **Name**, **Unit**, and the first unit price with **Effective from**. Open a product to **Add unit price**: the price of a day is the entry with the latest effective date not after that day, so a mid-period raise keeps the old price for earlier days. A product with recorded output cannot be deleted; turn off *Active* instead.

![Product dialog with unit price entries](img:san-luong-sp)

## Recording and approving output

**Output** tab: filter by date, status, department or employee name.
- **Record output**: choose the employee (employees only see themselves), date, product, quantity (whole number) and a note. Future dates are not allowed.
- A new record is **Pending**. People with *Record for others and approve output* press **Approve** or **Reject** (with a reason), or **Approve all pending** for the filtered date range. Nobody approves their own output.
- Employees can edit / delete their own record while it is **Pending**. When a manager edits the figures of an approved record it goes back to *Pending*.
- Once a period is locked or a payslip is approved, output for days in that period cannot be recorded, edited, deleted or approved.
- Employees get a notification when output is approved or rejected (turn on / off in *Notifications → Settings*).

![Output list](img:san-luong-ds)

![Record output dialog](img:san-luong-ghi)

## Feeding output into the payroll formula

Variables (see the *Variables* tab): `PIECE_PAY` (total piece-rate pay in the period), `PIECE_PAY_OFFDAY` (part earned on weekly days off), `PIECE_PAY_HOLIDAY` (part earned on public holidays), `PIECE_COEF` (the grade's coefficient), and for each product `PIECE_<CODE>_QTY` (quantity) and `PIECE_<CODE>_PAY` (amount). All variables always exist and are 0 when there is no output.
Example formula for a *Piece* grade: gross = `PIECE_PAY`; to pay a further 200% for holidays add `PIECE_PAY_HOLIDAY * 1`. The regional minimum wage is not checked automatically: the company ensures it in the formula (the `INSURANCE_FLOOR` variable is the regional minimum wage; it only compares correctly for a full standard month). Social insurance is still based on the insured salary in the contract.
A missing unit price on a work day makes payslip creation fail, naming the employee, product and date. The payslip stores the output, unit prices and coefficient used for reference.
