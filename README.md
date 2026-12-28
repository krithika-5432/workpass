# WORKPASS

**A fair, verified record of how contractors deliver public works.**

**[Open the live website](https://workpass.up.railway.app)** &nbsp;|&nbsp; **[Read the documentation (PDF)](docs/WORKPASS-Documentation.pdf)** &nbsp;|&nbsp; **[Watch the demo video](video/WORKPASS-demo.mp4)**

WORKPASS gives every contractor a digital passport. It shows the works they
finished, delays, defects, penalties and a score out of 100. Every lost point has
a reason and links to the verified record behind it. An officer can open the
passport by scanning a QR code.

It is designed for a District Rural Development Agency (DRDA), the office that
looks after roads, drains, water supply and buildings in rural areas.

> WORKPASS informs officials. It does not ban, reject or select any contractor.

This is a working prototype. All contractors, works and records in it are made-up
examples, not government records.

## App preview

<table>
  <tr>
    <td width="50%"><img src="docs/images/home.jpg" alt="Home page of WORKPASS"><br><b>Home page</b></td>
    <td width="50%"><img src="docs/images/passport.jpg" alt="Contractor passport with score, grade and QR code"><br><b>Contractor passport with QR code</b></td>
  </tr>
  <tr>
    <td width="50%"><img src="docs/images/alerts.jpg" alt="List of risk alerts"><br><b>Risk alerts</b></td>
    <td width="50%"><img src="docs/images/analytics.jpg" alt="Charts that compare blocks"><br><b>Block analytics</b></td>
  </tr>
</table>

## Why it is needed

Before giving a new work to a contractor, officials need to know how earlier works
went. That information is often spread over files and spreadsheets, without proof,
and the contractor may never get a chance to answer. WORKPASS keeps it in one
place, checks it, explains it and lets the contractor respond.

## Main features

| Feature | What it does |
|---|---|
| **QR contractor passport** | Opens a contractor's record from a printed card. The code holds no name or score, and officers must sign in to see the record. |
| **Explained score** | Starts at 100 and lists every lost point with its reason and evidence. |
| **Risk alerts** | Points out patterns such as repeated delays, abandoned works or one photo used twice. An official reviews each alert. |
| **Record trail** | Shows who submitted, verified, disputed and decided each record, and when. |
| **Block analytics** | Compares areas by delays, defects, completed works and scores, with charts. |
| **Fair disputes** | A disputed record does not lower the score until the decision is final. |

It also has role dashboards, search and filters, contractor comparison,
notifications, printable reports, CSV export and versions of the scoring rules.

## What makes it different

- **Two people check every record.** One reports, and another verifies.
- **The cause matters.** Floods, design changes and late payments do not reduce the score.
- **Another officer decides a dispute**, never the one who verified the record.
- **The rules are public.** Everyone can read how the score is calculated.
- **People decide.** The website shows facts and reasons, not a verdict.

## How it works

```mermaid
flowchart LR
    A[Engineer records<br>with evidence] --> B{Officer checks}
    B -- Not clear --> A
    B -- Verified --> C[Score is<br>recalculated]
    C --> D{Contractor agrees?}
    D -- Yes --> E[Officials scan the QR<br>and read the passport]
    D -- No --> F[Dispute: record<br>is put on hold]
    F --> G[Another officer decides]
    G --> C
```

## Who uses it

| Role | What they do |
|---|---|
| Field engineer | Reports progress, inspections, delays and other events with photos or PDF files |
| Reviewing officer | Verifies or returns reports, and decides disputes about records verified by others |
| Contractor | Sees their own passport, replies to records and raises disputes |
| Decision officer | Reads passports, compares contractors and studies reports |
| Admin | Manages users, blocks, contractors, works and scoring rules |

## Security

Hashed passwords, sign-in lockout, rate limits, role and record access checks, form
protection (CSRF), safe page output, a strict content policy, checked uploads and
HTTPS. Passwords for the database are kept outside the code.
