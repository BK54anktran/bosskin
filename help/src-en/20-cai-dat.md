---
title: Company settings
group: Administration
who: Company administrator
summary: Attendance, leave, request approvers, contract alerts, payroll and insurance, check-in location, weekly work calendar, holidays.
---

Open **Company settings** (bottom of the menu). Two tabs: **General** and **Work calendar**.

## Quick setup (new companies)

**Quick setup** in the *System* group helps you enter your starting data in 5 steps: **Company info → Departments → Positions → Salary grades and shifts → Employees**. Work in order so later steps can use the codes from earlier ones, but any step can be skipped.

Each step offers three ways to enter data:

- **Table**: type straight into the table, or click **Paste from Excel** to paste a whole table copied from Excel / Google Sheets (columns separated by tabs). Click **Preview** to check, then **Confirm** to save. Reference columns (**Department**, **Parent department code**, **Position**, **Salary grade**, **Pay type**) are drop-downs filled from what already exists, and date columns have a calendar button, so you do not have to type codes.
- **One by one**: open the matching management screen to add items with a form.
- **Excel file**: download the template, fill it in and pick the file; there is still a preview step.

The table always starts empty and is only for adding / updating; if the company already has data, a line above the table says *N rows already in the system*. Entering an existing code updates that row instead of creating a duplicate. To view or edit existing data, use the matching management screen.

Employees do **not** have to be given a department or position: leave the department empty and the employee goes to the **Unassigned** department (move them later in the edit form). Only people who can see the whole company can create employees this way.

The **Overview** screen shows a *Finish setup* card to people who can import Excel; it shows progress and disappears when all 5 steps are done. Click **Hide** to turn the card off on that device.

## General tab

The settings are grouped into collapsible sections: **Region & currency**, **Work hours & time bands**, **How employees check in**, **Location & device**, **Check-in/out time window**, **Shifts & scheduling**, **Leave settings**, **Request approval**, **Payroll**. Click a section name to open or close it; several can be open at once. The **Save** button stays pinned to the bottom of the screen and saves the changes in all sections, including closed ones.

![Attendance, leave and approver settings](img:settings-general)

| Item | Meaning |
|---|---|
| Day / night mode, Enable OT mode | Separates night-shift hours; allows overtime registration |
| Leave settings | How many hours equal 1 leave day (for hourly leave requests) |
| **Request approval** | *By permission and scope* (default) or *Direct manager approves first, then HR* |
| Schedule registration | On: employees get the *Schedule registration* menu, and Shifts gets a *Registration* tab where managers open / close rounds and approve them into shift assignments |
| Pay time bands | Visible to **Admins** only. On: define the bands of the day (variable name, from – to, may cross midnight, no overlaps; created bands can only be deactivated, not deleted). When attendance is approved, worked hours are split by band; each band's rate is entered in *Payroll → Salary grades*; formulas use variables named after the bands. Attendance approved before enabling has no band hours |
| Pay time bands | Visible to **Admins** only. On: define the bands of the day (variable name, from – to, may cross midnight, no overlaps; created bands can only be deactivated, not deleted). When attendance is approved, worked hours are split by band; each band's rate is entered in *Payroll → Salary grades*; formulas use variables named after the bands. Attendance approved before enabling has no band hours |
| Work locations | On: Shifts gets a *Locations* tab (home, warehouse, store, site A / B / C…), a location picker when assigning shifts, and location info in timesheets and reports. Off: hides them; existing data is kept |
| Contract expiry warning | Number of days (default 30) — contracts / documents expiring within this many days show a warning |
| **Time zone** | The company's local time (default Asia/Ho_Chi_Minh). Attendance, shifts, "today", work dates and shift reminders are all computed in this time zone — a company in Thailand, Japan, etc. should pick the right time zone to avoid shifted dates / false late marks. Changing it when data already exists only applies from the moment of the change. Daily background jobs (leave accrual, contract / document reminders) still run on Vietnam time |
| **Currency** | The unit used to display amounts (VND, USD, THB, JPY…): symbol and decimals in payroll, costs and the Dashboard. This only changes the display and **does not convert** entered amounts; tax and insurance default to Vietnamese regulations |

![Payroll and insurance](img:settings-general-2)

| Item | Meaning |
|---|---|
| Standard days from work calendar | On: the standard working days of each period are counted from the department's weekly calendar and holidays. Off: use the fixed number below |
| Standard working days / month | Default 22 |
| Payroll cutoff day | The day a period starts (1–28). E.g. 25 → the May period is 25/4–24/5 |
| Minimum wage region | Region I–IV, used to compute the unemployment insurance (BHTN) cap and the insured-salary floor |
| Employer insurance rates | Social insurance (BHXH) 17.5% · health insurance (BHYT) 3% · BHTN 1% (shown in cost reports, not deducted from pay) |

![Check-in location and devices](img:settings-general-3)

| Item | Meaning |
|---|---|
| Enable location-based check-in | Requires employees to be within a radius of the company location (or the department's own location). Set the location on the map, with the **Use current location** button, the **Paste Google Maps link** button (paste a place link, including shortened links, and the system extracts the coordinates) or enter latitude / longitude |
| Only allow check-in from the bound device | The first check-in binds the device; other devices are blocked. To switch devices, HR removes the device in the employee's profile |
| Allow check-in / check-out without a scheduled shift | On days with no shift, employees can still check in / out multiple times (each pair is one attendance row; a new pass cannot start until the previous one is checked out): attendance is not tied to a shift, lateness is not evaluated, hours follow actual time, and approval is still required. On days with a shift, check-in still follows the shift window |
| Let employees add a note when checking in / out | On (default): the Check-in screen has a note field and Attendance has a **Notes** tab. Off: the note field and the tab are hidden; notes saved earlier are kept, notes sent after turning it off are ignored |
| Show check-in location to managers | On (default): the check-in / check-out cells of the timesheet and daily view show a 📍 pin; tap it to see the map and open Google Maps. Off: the server returns no coordinates to managers; employees still see their own location |
| Network IP check on check-in (flag only) | List IPs or ranges (e.g. `203.0.113.0/24`, one per line) of the company network; **Add current IP** fills in the IP of the device you are using. By default check-ins from outside the list are still accepted and managers see an "outside company network" flag in the punch details; turn on **Block check-in when IP does not match** to reject them (employees submit an attendance request for a manager to approve). A department can have its own list (edit department); empty means inherit from the parent, then the company. An individual employee can also have their own list in the employee form (highest priority) |
| Max hours per punch (no shift) | Shown when the option above is on. Past this many hours after check-in, the employee can no longer check out — the punch counts as having no check-out (they submit a timesheet correction; a new punch can still start). Empty = 24 hours (max 48) |
| Max counted hours per punch | Later check-outs still count at most this many hours, e.g. set 8: in at 8:00, out at 19:00 still counts 8 hours. Empty = no limit (max 24) |
| Check-in / out time range | How many minutes early / late employees may check in around the shift time |

Remember to click **Save** at the bottom of the page.

## Work calendar tab

![Weekly work calendar and holidays](img:settings-calendar)

### Weekly calendar

Each calendar defines, for every weekday, a **full day**, a **half day** or a **day off**. The *default calendar* applies to every department without its own calendar.

1. Click **Add calendar** and name it (e.g. "Workshop: Sat morning").
2. Click each weekday to cycle full day → half day → day off.
3. Tick the **departments** that use this calendar → **Save**. Child departments without a calendar use their parent's calendar.

![Add a work calendar](img:calendar-new)

### Holidays

A list by year (arrows change the year). By default the company uses the **system template** (New Year, Lunar New Year, Hung Kings' Day, 30/4, 1/5, 2/9…).
The first time you add / edit / delete a day in a given year, that year's template is copied into the company's own list.

- **Add holiday**: date, name, type (*Holiday*, *Compensatory day off*, *Swapped workday*), and whether it is paid.
- **Export / Import Excel** to import the Tet holiday schedule from the yearly announcement (with preview); **Download template** gives a blank file with instructions.

Effects: leave requests do not count holidays, the shift grid and attendance sheet colour holidays, and payroll gets `HOLIDAY_DAYS` (paid holidays) and
`HOLIDAY_OT_HOURS` (hours worked on holidays).

## Sample data

At the bottom of the **General** tab there is a **Sample data** card (requires permission to manage company settings). Trial companies are created with sample data: a few departments, shifts, 8 sample employees with attendance, leave, contracts, draft payslips and (if the company has the features enabled) KPI, output, locations, time bands, request templates and a time clock — so you can see every screen before entering real data.

- **Add sample data**: creates the sample set (runs in the background for a few tens of seconds). Only available when there is no sample data yet.
- **Delete sample data**: deletes the sample employees and everything attached to them. The confirmation shows how many rows will be deleted. Data you entered yourself is kept; sample departments, shifts, etc. that you have used or edited are also kept.

Sample employees have locked accounts and cannot sign in.

## Face (punching)

The **Face** group on the General tab (shown when the system admin enables the feature for the company):

| Item | Meaning |
|---|---|
| Face punch | On: employees enrol their face in *My profile* and the camera opens at Check-in / Check-out. Off by default |
| Require face when punching | On: employees who have not enrolled cannot punch themselves. Let everyone enrol first, then turn it on |
| Store a photo when punching by face | On: the photo taken when the employee presses Capture is stored in the private file store; managers with the face-management permission press the arrow next to the face result in the punch details to view it. Keep for 7 – 365 days (default 90); older photos are deleted automatically |
| Match threshold | 0.30 – 0.80, lower is stricter (default 0.50) |
| When the face does not match | *Allow and flag* or *Block punch*. The match / no-match result shows in the punch details under Attendance |

A face template is biometric data: stored encrypted, only with the employee's consent, and deleted automatically when the employee resigns.
