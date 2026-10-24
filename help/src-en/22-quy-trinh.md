---
title: Custom workflows (request templates and approval chains)
group: Administration
who: Whoever builds workflows (permission "Build request templates and workflows"); every employee submits requests
summary: The company builds its own request templates (fields, file / photo attachments) and approval chains; employees submit, approvers process them in the app.
---

## What custom workflows are

Besides the built-in requests (leave, attendance corrections, shift swaps…), a company creates **its own kinds of request**: expense claims,
purchase proposals, equipment requests, business trips, feedback… Each kind is a **workflow** made of a **form** (the fields to fill in) and an
**approval chain** (who approves, in order). The system administrator turns the feature on for the company (*Custom workflows*); the
**Workflows** menu sits in the *Requests & approvals* group.

## Building a workflow (people with the build permission)

Menu **Request templates & workflows** (*System* group) → **Add workflow**:

1. **Name, description, In use** — turning *In use* off hides the template when employees create requests (submitted requests keep running).
2. **Form** — add fields and reorder them with the arrows: *Short text*, *Long text*, *Number*, *Money*, *Date*, *Choose one* (**Options source**: *Type my own list* — one option per line — or take them from the company's existing lists: *Departments*, *Positions*, *Salary grades*, *Leave types*, *Shifts*, *Work locations*),
   *Yes / no*, *File / photo* (up to 10 files per field, PDF / image / Word, each ≤ 10 MB) and *Employee*. Turn on **Required** for fields that must be filled.
3. **Approval chain** — add approval steps in order; each step names its approver:
   - the requester's **direct manager**,
   - the **manager's manager** (level 2 to 5),
   - **a role** (anyone with that role can approve; one approval completes the step),
   - **a specific person**.
   Requesters never approve their own requests. If a step has no suitable approver (for example the requester has no direct manager) the system tells the requester when submitting.
![Workflow builder: form and approval chain](img:workflow-builder)

4. Click **Save**. Editing a workflow later **does not affect requests already submitted** (each request keeps the template as it was). Deleting a workflow only hides it; old requests stay viewable.

## Submitting a request

Menu **Workflows** → **New request** → choose a template → fill in the fields (choice fields open a box with a **search field**, accent-insensitive; the *Employee* field lists people within your viewing scope, always including yourself and your direct reports), **Add file / photo** if needed (on a phone pick from the gallery) → **Submit**.
The **My requests** tab shows which step each request is at. Open a request to see its **path** (who approved, who it is waiting for) and history.

![My requests and the current step](img:workflow-requests)

- If an approver asks for **more information**, the request becomes *Needs info*; open it and **Resubmit** after editing.
- Until it is fully approved you can **Cancel** the request. Approved or rejected requests no longer change.

## Approving

The approver of the current step gets a notification and the request appears in **Waiting for me**. Open it and choose **Approve** (next step or done),
**Reject** or **Request more info** (you must say what is needed). Every action is added to the request history and to the audit log.
![An approver sees the request, its path and the action buttons](img:workflow-approve)

People with the build permission also see the **All requests** tab for the whole company.

## Permissions and notifications

- **Workflows menu (submit requests)**: granted to the default *Employee* role. Approvers need it to see the menu; remember to tick it for custom roles.
- **Build request templates and workflows**: granted to *Admin*.
- The **Workflow requests** notification (a request waits for you, results of requests you submitted) is switched on or off at Notifications → Settings → *Mine*.

> This first release only stores and approves requests. Approval does not yet change other data automatically (such as raising a salary grade); those actions will come in later releases.
