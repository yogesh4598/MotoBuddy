"""Generates and validates Complete_Software_Testing_Suite.xlsx (1,200 unique test cases + Summary Dashboard)."""

import sys
from pathlib import Path
from openpyxl import Workbook, load_workbook
from openpyxl.formatting.rule import CellIsRule
from openpyxl.styles import Alignment, Border, Font, PatternFill, Side
from openpyxl.utils import get_column_letter
from openpyxl.worksheet.datavalidation import DataValidation

THIS_DIR = Path(__file__).resolve().parent
sys.path.insert(0, str(THIS_DIR))

from test_catalog_data import (  # noqa: E402
    build_mobile_cases,
    build_performance_cases,
    build_security_cases,
    build_website_cases,
)

HEADERS = [
    "Test Case ID",
    "Platform",
    "Module",
    "Testing Type",
    "Test Scenario",
    "Preconditions",
    "Test Steps",
    "Test Data",
    "Expected Result",
    "Actual Result",
    "Execution Status",
    "Priority",
    "Severity",
    "Automation Status",
    "Evidence Reference",
    "Remarks",
]

COL_WIDTHS = {
    1: 14,  # Test Case ID
    2: 24,  # Platform
    3: 24,  # Module
    4: 18,  # Testing Type
    5: 44,  # Test Scenario
    6: 30,  # Preconditions
    7: 42,  # Test Steps
    8: 26,  # Test Data
    9: 40,  # Expected Result
    10: 24, # Actual Result
    11: 18, # Execution Status
    12: 14, # Priority
    13: 14, # Severity
    14: 18, # Automation Status
    15: 26, # Evidence Reference
    16: 28, # Remarks
}

THIN_BORDER = Border(
    left=Side(style="thin", color="CBD5E1"),
    right=Side(style="thin", color="CBD5E1"),
    top=Side(style="thin", color="CBD5E1"),
    bottom=Side(style="thin", color="CBD5E1"),
)

HEADER_FILL = PatternFill("solid", fgColor="0F172A")
SUBHEADER_FILL = PatternFill("solid", fgColor="1E293B")
ACCENT_FILL = PatternFill("solid", fgColor="FF6B00")
ZEBRA_FILL = PatternFill("solid", fgColor="F8FAFC")
WHITE_FILL = PatternFill("solid", fgColor="FFFFFF")
TOTAL_FILL = PatternFill("solid", fgColor="E2E8F0")

HEADER_FONT = Font(name="Calibri", size=11, bold=True, color="FFFFFF")
TITLE_FONT = Font(name="Calibri", size=16, bold=True, color="FFFFFF")
BODY_FONT = Font(name="Calibri", size=10, color="0F172A")
BOLD_FONT = Font(name="Calibri", size=10, bold=True, color="0F172A")


def _populate_test_sheet(ws, rows, tab_color: str):
    ws.sheet_properties.tabColor = tab_color
    ws.freeze_panes = "A2"
    ws.auto_filter.ref = f"A1:P{len(rows) + 1}"

    for col_idx, header in enumerate(HEADERS, start=1):
        cell = ws.cell(row=1, column=col_idx, value=header)
        cell.fill = HEADER_FILL
        cell.font = HEADER_FONT
        cell.alignment = Alignment(horizontal="center", vertical="center", wrap_text=True)
        cell.border = THIN_BORDER
        ws.column_dimensions[get_column_letter(col_idx)].width = COL_WIDTHS[col_idx]
    ws.row_dimensions[1].height = 28

    for r_idx, row_dict in enumerate(rows, start=2):
        row_fill = ZEBRA_FILL if r_idx % 2 == 0 else WHITE_FILL
        for c_idx, col_name in enumerate(HEADERS, start=1):
            cell = ws.cell(row=r_idx, column=c_idx, value=row_dict[col_name])
            cell.fill = row_fill
            cell.font = BOLD_FONT if c_idx == 1 else BODY_FONT
            horiz = "center" if c_idx in (1, 11, 12, 13, 14) else "left"
            cell.alignment = Alignment(horizontal=horiz, vertical="top", wrap_text=True)
            cell.border = THIN_BORDER
        ws.row_dimensions[r_idx].height = 42

    max_row = len(rows) + 1

    # Dropdown Validations
    dv_status = DataValidation(type="list", formula1='"Not Executed,Passed,Failed,Blocked,Skipped"', allow_blank=False)
    dv_priority = DataValidation(type="list", formula1='"Critical,High,Medium,Low"', allow_blank=False)
    dv_severity = DataValidation(type="list", formula1='"Critical,High,Medium,Low,Info"', allow_blank=False)
    dv_auto = DataValidation(type="list", formula1='"Automated,Semi-Automated,Manual"', allow_blank=False)
    for dv in (dv_status, dv_priority, dv_severity, dv_auto):
        ws.add_data_validation(dv)
    dv_status.add(f"K2:K{max_row}")
    dv_priority.add(f"L2:L{max_row}")
    dv_severity.add(f"M2:M{max_row}")
    dv_auto.add(f"N2:N{max_row}")

    # Conditional Formatting
    ws.conditional_formatting.add(
        f"K2:K{max_row}",
        CellIsRule(operator="equal", formula=['"Passed"'], fill=PatternFill("solid", fgColor="DCFCE7"), font=Font(bold=True, color="166534")),
    )
    ws.conditional_formatting.add(
        f"K2:K{max_row}",
        CellIsRule(operator="equal", formula=['"Failed"'], fill=PatternFill("solid", fgColor="FEE2E2"), font=Font(bold=True, color="991B1B")),
    )
    ws.conditional_formatting.add(
        f"K2:K{max_row}",
        CellIsRule(operator="equal", formula=['"Blocked"'], fill=PatternFill("solid", fgColor="FEF3C7"), font=Font(bold=True, color="92400E")),
    )
    ws.conditional_formatting.add(
        f"K2:K{max_row}",
        CellIsRule(operator="equal", formula=['"Not Executed"'], fill=PatternFill("solid", fgColor="F1F5F9"), font=Font(bold=True, color="475569")),
    )
    for col_range in (f"L2:L{max_row}", f"M2:M{max_row}"):
        ws.conditional_formatting.add(
            col_range,
            CellIsRule(operator="equal", formula=['"Critical"'], fill=PatternFill("solid", fgColor="FEE2E2"), font=Font(bold=True, color="991B1B")),
        )
        ws.conditional_formatting.add(
            col_range,
            CellIsRule(operator="equal", formula=['"High"'], fill=PatternFill("solid", fgColor="FFEDD5"), font=Font(bold=True, color="9A3412")),
        )


def _build_dashboard(ws, sheet_names):
    ws.sheet_properties.tabColor = "FF6B00"
    ws.views.sheetView[0].showGridLines = True

    ws.merge_cells("A1:J1")
    title_cell = ws["A1"]
    title_cell.value = "MotoBuddy Complete Software Testing Suite — Summary Dashboard (1,200 Test Cases)"
    title_cell.fill = HEADER_FILL
    title_cell.font = TITLE_FONT
    title_cell.alignment = Alignment(horizontal="left", vertical="center", indent=1)
    ws.row_dimensions[1].height = 36

    ws.merge_cells("A2:J2")
    sub_cell = ws["A2"]
    sub_cell.value = "Project: MotoBuddy (Android Jetpack Compose + React/Vite Web + PHP/MySQL REST + FastAPI AI Engine) | Dynamic Formula Driven"
    sub_cell.fill = SUBHEADER_FILL
    sub_cell.font = Font(name="Calibri", size=10, italic=True, color="38BDF8")
    sub_cell.alignment = Alignment(horizontal="left", vertical="center", indent=1)
    ws.row_dimensions[2].height = 22

    # Section 1: Suite Execution Summary
    ws["A4"] = "1. CATEGORY-WISE EXECUTION SUMMARY"
    ws["A4"].font = Font(name="Calibri", size=12, bold=True, color="0F172A")

    dash_headers = [
        "Testing Category",
        "Total Cases",
        "Executed",
        "Passed",
        "Failed",
        "Blocked",
        "Not Executed",
        "Pass % (Executed)",
        "Progress %",
        "Progress Bar",
    ]
    for col_idx, h in enumerate(dash_headers, start=1):
        c = ws.cell(row=5, column=col_idx, value=h)
        c.fill = HEADER_FILL
        c.font = HEADER_FONT
        c.alignment = Alignment(horizontal="center", vertical="center", wrap_text=True)
        c.border = THIN_BORDER
    ws.row_dimensions[5].height = 26

    for idx, sname in enumerate(sheet_names, start=6):
        qname = f"'{sname}'"
        ws.cell(row=idx, column=1, value=sname)
        ws.cell(row=idx, column=2, value=f"=COUNTA({qname}!A2:A301)")
        ws.cell(row=idx, column=3, value=f'=COUNTA({qname}!K2:K301)-COUNTIF({qname}!K2:K301,"Not Executed")-COUNTIF({qname}!K2:K301,"Skipped")')
        ws.cell(row=idx, column=4, value=f'=COUNTIF({qname}!K2:K301,"Passed")')
        ws.cell(row=idx, column=5, value=f'=COUNTIF({qname}!K2:K301,"Failed")')
        ws.cell(row=idx, column=6, value=f'=COUNTIF({qname}!K2:K301,"Blocked")')
        ws.cell(row=idx, column=7, value=f'=COUNTIF({qname}!K2:K301,"Not Executed")')
        ws.cell(row=idx, column=8, value=f"=IFERROR(D{idx}/C{idx},0)")
        ws.cell(row=idx, column=9, value=f"=IFERROR(C{idx}/B{idx},0)")
        ws.cell(row=idx, column=10, value=f'=REPT("█",ROUND(I{idx}*10,0))&REPT("░",10-ROUND(I{idx}*10,0))')

        for c_idx in range(1, 11):
            cell = ws.cell(row=idx, column=c_idx)
            cell.border = THIN_BORDER
            cell.fill = ZEBRA_FILL if idx % 2 == 0 else WHITE_FILL
            cell.font = BOLD_FONT if c_idx == 1 else BODY_FONT
            cell.alignment = Alignment(horizontal="left" if c_idx == 1 else "center", vertical="center")
            if c_idx in (8, 9):
                cell.number_format = "0.0%"
            elif c_idx in (2, 3, 4, 5, 6, 7):
                cell.number_format = "#,##0"

    total_row = 10
    ws.cell(row=total_row, column=1, value="GRAND TOTAL")
    for c_idx in range(2, 8):
        col_let = get_column_letter(c_idx)
        ws.cell(row=total_row, column=c_idx, value=f"=SUM({col_let}6:{col_let}9)")
        ws.cell(row=total_row, column=c_idx).number_format = "#,##0"
    ws.cell(row=total_row, column=8, value=f"=IFERROR(D{total_row}/C{total_row},0)").number_format = "0.0%"
    ws.cell(row=total_row, column=9, value=f"=IFERROR(C{total_row}/B{total_row},0)").number_format = "0.0%"
    ws.cell(row=total_row, column=10, value=f'=REPT("█",ROUND(I{total_row}*10,0))&REPT("░",10-ROUND(I{total_row}*10,0))')
    for c_idx in range(1, 11):
        c = ws.cell(row=total_row, column=c_idx)
        c.fill = TOTAL_FILL
        c.font = BOLD_FONT
        c.border = THIN_BORDER
        c.alignment = Alignment(horizontal="left" if c_idx == 1 else "center", vertical="center")

    # Section 2: Automation Breakdown
    ws["A12"] = "2. AUTOMATION COVERAGE BREAKDOWN"
    ws["A12"].font = Font(name="Calibri", size=12, bold=True, color="0F172A")
    auto_headers = ["Testing Category", "Automated", "Semi-Automated", "Manual", "Total", "Automation % (Full+Semi)"]
    for col_idx, h in enumerate(auto_headers, start=1):
        c = ws.cell(row=13, column=col_idx, value=h)
        c.fill = HEADER_FILL
        c.font = HEADER_FONT
        c.alignment = Alignment(horizontal="center", vertical="center")
        c.border = THIN_BORDER

    for offset, sname in enumerate(sheet_names):
        r = 14 + offset
        qname = f"'{sname}'"
        ws.cell(row=r, column=1, value=sname)
        ws.cell(row=r, column=2, value=f'=COUNTIF({qname}!N2:N301,"Automated")')
        ws.cell(row=r, column=3, value=f'=COUNTIF({qname}!N2:N301,"Semi-Automated")')
        ws.cell(row=r, column=4, value=f'=COUNTIF({qname}!N2:N301,"Manual")')
        ws.cell(row=r, column=5, value=f"=SUM(B{r}:D{r})")
        ws.cell(row=r, column=6, value=f"=IFERROR((B{r}+C{r})/E{r},0)")
        for c_idx in range(1, 7):
            cell = ws.cell(row=r, column=c_idx)
            cell.border = THIN_BORDER
            cell.fill = ZEBRA_FILL if r % 2 == 0 else WHITE_FILL
            cell.font = BOLD_FONT if c_idx == 1 else BODY_FONT
            cell.alignment = Alignment(horizontal="left" if c_idx == 1 else "center", vertical="center")
            if c_idx == 6:
                cell.number_format = "0.0%"

    r_tot_auto = 18
    ws.cell(row=r_tot_auto, column=1, value="TOTAL AUTOMATION")
    for c_idx in range(2, 6):
        cl = get_column_letter(c_idx)
        ws.cell(row=r_tot_auto, column=c_idx, value=f"=SUM({cl}14:{cl}17)")
    ws.cell(row=r_tot_auto, column=6, value=f"=IFERROR((B{r_tot_auto}+C{r_tot_auto})/E{r_tot_auto},0)")
    for c_idx in range(1, 7):
        cell = ws.cell(row=r_tot_auto, column=c_idx)
        cell.fill = TOTAL_FILL
        cell.font = BOLD_FONT
        cell.border = THIN_BORDER
        cell.alignment = Alignment(horizontal="left" if c_idx == 1 else "center", vertical="center")
        if c_idx == 6:
            cell.number_format = "0.0%"

    # Section 3: Priority & Severity Breakdown
    ws["A20"] = "3. PRIORITY & SEVERITY DISTRIBUTION"
    ws["A20"].font = Font(name="Calibri", size=12, bold=True, color="0F172A")
    prio_headers = ["Testing Category", "Critical Priority", "High Priority", "Medium Priority", "Low Priority", "Critical Severity", "High Severity"]
    for col_idx, h in enumerate(prio_headers, start=1):
        c = ws.cell(row=21, column=col_idx, value=h)
        c.fill = HEADER_FILL
        c.font = HEADER_FONT
        c.alignment = Alignment(horizontal="center", vertical="center", wrap_text=True)
        c.border = THIN_BORDER

    for offset, sname in enumerate(sheet_names):
        r = 22 + offset
        qname = f"'{sname}'"
        ws.cell(row=r, column=1, value=sname)
        ws.cell(row=r, column=2, value=f'=COUNTIF({qname}!L2:L301,"Critical")')
        ws.cell(row=r, column=3, value=f'=COUNTIF({qname}!L2:L301,"High")')
        ws.cell(row=r, column=4, value=f'=COUNTIF({qname}!L2:L301,"Medium")')
        ws.cell(row=r, column=5, value=f'=COUNTIF({qname}!L2:L301,"Low")')
        ws.cell(row=r, column=6, value=f'=COUNTIF({qname}!M2:M301,"Critical")')
        ws.cell(row=r, column=7, value=f'=COUNTIF({qname}!M2:M301,"High")')
        for c_idx in range(1, 8):
            cell = ws.cell(row=r, column=c_idx)
            cell.border = THIN_BORDER
            cell.fill = ZEBRA_FILL if r % 2 == 0 else WHITE_FILL
            cell.font = BOLD_FONT if c_idx == 1 else BODY_FONT
            cell.alignment = Alignment(horizontal="left" if c_idx == 1 else "center", vertical="center")

    r_tot_p = 26
    ws.cell(row=r_tot_p, column=1, value="TOTAL DISTRIBUTION")
    for c_idx in range(2, 8):
        cl = get_column_letter(c_idx)
        ws.cell(row=r_tot_p, column=c_idx, value=f"=SUM({cl}22:{cl}25)")
    for c_idx in range(1, 8):
        cell = ws.cell(row=r_tot_p, column=c_idx)
        cell.fill = TOTAL_FILL
        cell.font = BOLD_FONT
        cell.border = THIN_BORDER
        cell.alignment = Alignment(horizontal="left" if c_idx == 1 else "center", vertical="center")

    dash_widths = {1: 30, 2: 14, 3: 14, 4: 14, 5: 14, 6: 16, 7: 16, 8: 18, 9: 14, 10: 16}
    for c_idx, width in dash_widths.items():
        ws.column_dimensions[get_column_letter(c_idx)].width = width


def generate_and_validate():
    mobile_rows = build_mobile_cases()
    website_rows = build_website_cases()
    security_rows = build_security_cases()
    perf_rows = build_performance_cases()

    all_sets = [
        ("Mobile Application Testing", mobile_rows, "2563EB"),
        ("Website Testing", website_rows, "0891B2"),
        ("Security Testing", security_rows, "DC2626"),
        ("Load and Performance Testing", perf_rows, "7C3AED"),
    ]

    all_ids = []
    all_scenarios = []
    for title, rows, _ in all_sets:
        assert len(rows) == 300, f"{title} has {len(rows)} rows, expected 300"
        for r in rows:
            assert r["Execution Status"] == "Not Executed", f"{r['Test Case ID']} must start Not Executed"
            all_ids.append(r["Test Case ID"])
            all_scenarios.append(r["Test Scenario"])

    assert len(set(all_ids)) == 1200, "Duplicate Test Case IDs detected!"
    assert len(set(all_scenarios)) == 1200, "Duplicate Test Scenarios detected!"

    wb = Workbook()
    # Replace default sheet cleanly
    first = True
    for title, rows, color in all_sets:
        ws = wb.active if first else wb.create_sheet(title=title)
        if first:
            ws.title = title
            first = False
        _populate_test_sheet(ws, rows, color)

    dash = wb.create_sheet(title="Summary Dashboard")
    _build_dashboard(dash, [s[0] for s in all_sets])

    out_path = THIS_DIR / "Complete_Software_Testing_Suite.xlsx"
    wb.save(out_path)

    # Re-open and verify workbook integrity
    check_wb = load_workbook(out_path, data_only=False)
    expected_sheets = [
        "Mobile Application Testing",
        "Website Testing",
        "Security Testing",
        "Load and Performance Testing",
        "Summary Dashboard",
    ]
    assert check_wb.sheetnames == expected_sheets, f"Unexpected sheets: {check_wb.sheetnames}"
    for s in expected_sheets[:4]:
        ws = check_wb[s]
        assert ws.max_row == 301, f"{s} max_row={ws.max_row}"
        assert ws.max_column == 16, f"{s} max_col={ws.max_column}"
    assert str(check_wb["Summary Dashboard"]["B10"].value).startswith("=SUM(")

    print(f"OK: Generated {out_path}")
    print(f"Sheets: {check_wb.sheetnames}")
    print(f"Total unique IDs: {len(set(all_ids))} | Unique scenarios: {len(set(all_scenarios))}")


if __name__ == "__main__":
    generate_and_validate()
