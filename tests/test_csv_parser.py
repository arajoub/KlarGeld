#!/usr/bin/env python3
"""Python mirror of CsvParser in Finance.kt (no Java here to run Kotlin).

Mirrors header scoring, amount/date parsing and zero-row handling so the
format cases below actually execute. Keep in sync with Finance.kt.
All names/amounts are invented.
"""
import csv
import io
import re
import sys
from datetime import datetime

# ---------- header scoring (mirrors Finance.kt) ----------

def normalize_header(raw):
    h = raw.lower()
    for a, b in [("ä", "ae"), ("ö", "oe"), ("ü", "ue"), ("ß", "ss")]:
        h = h.replace(a, b)
    return re.sub(r"\s+", " ", re.sub(r"[^a-z0-9]+", " ", h)).strip()


def date_score(h):
    if any(x in h for x in ("expiry", "faellig", "due", "geburt", "birth")):
        return 0
    if "completed" in h or "finished" in h:
        return 100
    if "buchungstag" in h or "buchungsdatum" in h or "booking" in h:
        return 100
    if h in ("date", "datum"):
        return 90
    if "transaction date" in h or "transaktionsdatum" in h:
        return 90
    if "valuta" in h or "wertstellung" in h or "value date" in h:
        return 80
    if "started" in h or "created" in h:
        return 70
    if "date" in h or "datum" in h:
        return 60
    return 0


EXCLUDED = {
    "fee", "fees", "gebuehr", "exchange", "wechselkurs", "fx", "rate",
    "balance", "saldo", "kontostand", "foreign", "fremdwaehrung",
    "original", "price", "preis", "kurs", "tax", "steuer", "shares",
    "stueck", "account", "konto", "iban", "bic", "blz", "referenz",
    "reference", "id", "number", "nummer", "limit", "available",
}
FOREIGN = {"usd", "gbp", "chf", "pln", "sek", "dkk", "nok", "czk", "huf", "try"}


def amount_score(h):
    tokens = set(h.split())
    if tokens & EXCLUDED:
        return 0
    if h in ("amount eur", "betrag eur", "umsatz in eur", "umsatz eur",
             "amount in eur", "betrag in eur", "eur amount",
             "transaction amount eur"):
        return 100
    if "eur" in tokens and tokens & {"amount", "betrag", "umsatz"}:
        return 95
    if h in ("amount", "betrag", "umsatzbetrag", "buchungsbetrag",
             "transaction amount", "net amount"):
        return 85
    if tokens & FOREIGN:
        return 30
    if tokens & {"amount", "betrag"}:
        return 75
    if h == "umsatz":
        return 65
    if "umsatz" in tokens:
        return 55
    if h in ("wert", "value"):
        return 40
    return 0


def payee_score(h):
    if "zahlungsempfaenger" in h or h == "payee" or "payee name" in h:
        return 100
    if "beguenstigter" in h or "counterparty name" in h:
        return 100
    if h == "empfaenger" or h.endswith(" empfaenger"):
        return 95
    return 0


def payer_score(h):
    if "zahlungspflichtig" in h or "payer name" in h:
        return 100
    if "auftraggeber" in h:
        return 95
    if h in ("payer", "sender") or "absender" in h:
        return 90
    return 0


def title_score(h):
    if "merchant" in h:
        return 95
    if h == "name":
        return 90
    if "description" in h or "beschreibung" in h:
        return 85
    if "buchungstext" in h:
        return 80
    if "verwendungszweck" in h:
        return 70
    if "payment reference" in h:
        return 60
    if h in ("vorgang", "type", "typ"):
        return 30
    return 0


def note_score(h):
    if "verwendungszweck" in h:
        return 90
    if "payment reference" in h or h == "reference":
        return 85
    if h in ("note", "notiz") or "beschreibung" in h or "description" in h:
        return 70
    return 0


# ---------- amount / date parsing (mirrors Finance.kt) ----------

def parse_amount(raw, comma_thousands=False):
    s = raw.strip().strip('"')
    if not s:
        return None
    negative = False
    marker_sign = None
    m = re.match(r"(?i)^(.*?)[\s]*\b(S|H|DR|CR)$", s) or \
        re.match(r"(?i)^(S|H|DR|CR)[\s]+(.*)$", s)
    if m:
        groups = m.groups()
        word = next(g for g in groups if g.upper() in ("S", "H", "DR", "CR"))
        s = next(g for g in groups if g.upper() not in ("S", "H", "DR", "CR"))
        marker_sign = word.upper() in ("S", "DR")
    s = re.sub(r"(?i)\b(EUR|USD|GBP|CHF|PLN|SEK|DKK|NOK|CZK|HUF|TRY)\b", "", s)
    for ch in ("€", "$", "£", " ", "\u00a0", "\u202f", "'"):
        s = s.replace(ch, "")
    if not s:
        return None
    if s.startswith("(") and s.endswith(")"):
        negative, s = True, s[1:-1]
    if s.endswith("-"):
        negative, s = True, s[:-1]
    if s.startswith("-"):
        negative, s = True, s[1:]
    if s.startswith("+"):
        s = s[1:]
    if not any(c.isdigit() for c in s) or not all(c.isdigit() or c in ".," for c in s):
        return None
    has_comma, has_dot = "," in s, "." in s
    if has_comma and has_dot:
        if s.rindex(",") > s.rindex("."):
            t = s.replace(".", "")
            int_part, frac = t.split(",", 1)
        else:
            t = s.replace(",", "")
            int_part, frac = t.split(".", 1)
    elif has_comma:
        if re.fullmatch(r"\d{1,3}(,\d{3})+", s) and (comma_thousands or s.count(",") > 1):
            int_part, frac = s.replace(",", ""), ""
        else:
            int_part, frac = s.split(",", 1)
    elif has_dot:
        if re.fullmatch(r"\d{1,3}(\.\d{3})+", s):
            int_part, frac = s.replace(".", ""), ""
        else:
            int_part, frac = s.split(".", 1)
    else:
        int_part, frac = s, ""
    if not int_part and not frac:
        return None
    if len(int_part) > 9 or not frac.isdigit() and frac:
        return None
    cents = int(int_part or "0") * 100 + int((frac + "00")[:2])
    if len(frac) > 2 and frac[2] >= "5":
        cents += 1
    return -cents if (marker_sign if marker_sign is not None else negative) else cents


DATE_FORMATS = ("%Y-%m-%d", "%d.%m.%Y", "%d.%m.%y", "%d/%m/%Y",
                "%Y/%m/%d", "%d-%m-%Y", "%m/%d/%Y")


def parse_date(raw):
    s = raw.strip().strip('"')
    if not s:
        return None
    m = re.search(r"\d{4}-\d{2}-\d{2}", s) or re.search(r"\d{1,2}[./-]\d{1,2}[./-]\d{2,4}", s)
    if m:
        s = m.group(0)
    for fmt in DATE_FORMATS:
        try:
            d = datetime.strptime(s, fmt).date()
            if 1990 <= d.year <= 2100:
                return d
        except ValueError:
            pass
    named = re.sub(r"\s+", " ", s.replace(",", " ")).strip()
    for fmt in ("%d %b %Y", "%d %B %Y", "%b %d %Y", "%B %d %Y"):
        try:
            d = datetime.strptime(named, fmt).date()
            if 1990 <= d.year <= 2100:
                return d
        except ValueError:
            pass
    return None


# ---------- full parse (mirrors Finance.kt) ----------

def find_header(rows):
    best = None
    for i, row in enumerate(rows[:15]):
        headers = [normalize_header(c) for c in row]

        def best_col(score_fn):
            col, top = -1, 0
            for idx, h in enumerate(headers):
                s = score_fn(h)
                if s > top:
                    col, top = idx, s
            return col, top

        date_col, date_s = best_col(date_score)
        amount_col, amount_s = best_col(amount_score)
        soll = next((j for j, h in enumerate(headers) if h == "soll" or h.startswith("soll ")), -1)
        haben = next((j for j, h in enumerate(headers) if h == "haben" or h.startswith("haben ")), -1)
        if date_col < 0 or not (amount_col >= 0 or (soll >= 0 and haben >= 0)):
            continue
        payee_col, payee_s = best_col(payee_score)
        payer_col, _ = best_col(payer_score)
        title_col, title_s = best_col(title_score)
        note_col, _ = best_col(note_score)
        sign_col = next((j for j, h in enumerate(headers)
                         if h in ("s h", "soll haben", "debit credit", "direction",
                                  "umsatztyp", "buchungsart")), -1)
        state_col = next((j for j, h in enumerate(headers) if h in ("state", "status")), -1)
        score = date_s + (amount_s if amount_col >= 0 else 85) + max(payee_s, title_s)
        cols = dict(header=i, date=date_col, payee=payee_col, payer=payer_col,
                    title=title_col, title_score=title_s, note=note_col, amount=amount_col,
                    soll=soll, haben=haben, sign=sign_col, state=state_col,
                    score=score)
        if best is None or score > best["score"]:
            best = cols
    return best


def apply_sign(amount, raw):
    v = raw.strip().lower()
    if v in ("s", "soll", "debit", "out", "ausgang", "lastschrift", "dr") or \
            "ausgang" in v or "outgoing" in v or "lastschrift" in v:
        return -abs(amount)
    if v in ("h", "haben", "credit", "in", "eingang", "gutschrift", "cr") or \
            "eingang" in v or "incoming" in v or "gutschrift" in v:
        return abs(amount)
    return amount


def parse(text):
    clean = text.lstrip("\ufeff")
    best_rows, best_cols, best_delim = [], None, ";"
    for delim in (";", ",", "\t"):
        rows = [r for r in csv.reader(io.StringIO(clean), delimiter=delim)
                if any(c.strip() for c in r)]
        rows = [[c.strip() for c in r] for r in rows]
        if not rows:
            continue
        cols = find_header(rows)
        score = cols["score"] if cols else -1
        best_score = best_cols["score"] if best_cols else -1
        wider = len(rows[0]) > (len(best_rows[0]) if best_rows else 0)
        if not best_rows or score > best_score or (score == best_score and wider):
            best_rows, best_cols, best_delim = rows, cols, delim
    rows, cols = best_rows, best_cols
    comma_thousands = best_delim == ","
    data = rows[cols["header"] + 1:] if cols else rows
    out, reasons = [], {}

    def skip(reason):
        reasons[reason] = reasons.get(reason, 0) + 1

    def cell(row, idx):
        return row[idx] if 0 <= idx < len(row) else ""

    for row in data:
        if len(row) < 2:
            skip("short_row")
            continue
        note = ""
        if cols:
            if cols["state"] >= 0:
                state = cell(row, cols["state"]).lower()
                if any(x in state for x in ("reverted", "declined", "failed",
                                             "cancelled", "canceled", "storniert")):
                    skip("state_skipped")
                    continue
            date = parse_date(cell(row, cols["date"]))
            if cols["amount"] >= 0:
                amount = parse_amount(cell(row, cols["amount"]), comma_thousands)
            elif cols["soll"] >= 0 and cols["haben"] >= 0:
                soll = parse_amount(cell(row, cols["soll"]), comma_thousands)
                haben = parse_amount(cell(row, cols["haben"]), comma_thousands)
                amount = None if soll is None and haben is None else \
                    abs(haben or 0) - abs(soll or 0)
            else:
                amount = None
            if amount is not None and cols["sign"] >= 0:
                amount = apply_sign(amount, cell(row, cols["sign"]))
            payee, payer, generic = cell(row, cols["payee"]), cell(row, cols["payer"]), cell(row, cols["title"])
            primary = payer if (amount is not None and amount > 0) else payee
            secondary = payee if (amount is not None and amount > 0) else payer
            if cols["title_score"] >= 70:
                title = primary or generic or secondary
            else:
                title = primary or secondary or generic
            note = cell(row, cols["note"])
            if not title:
                title, note = note, ""
        else:
            date = next((d for d in (parse_date(c) for c in row) if d), None)
            candidates = []
            for c in row:
                parsed = parse_amount(c, comma_thousands)
                if parsed is not None and abs(parsed) <= 1_000_000_000:
                    candidates.append((parsed, any(ch in c for ch in ",.")))
            with_decimal = [c for c in candidates if c[1]]
            amount = (with_decimal or candidates)[-1][0] if candidates else None
            title = max((c for c in row
                         if parse_amount(c, comma_thousands) is None and parse_date(c) is None),
                        key=len, default="")
        if date is None:
            skip("no_date")
        elif amount is None:
            skip("no_amount")
        elif amount == 0:
            skip("zero_amount")
        elif not title.strip():
            skip("no_title")
        else:
            out.append(dict(date=date.isoformat(),
                            title=re.sub(r"\s+", " ", title).strip()[:80],
                            amount=amount, note=note.strip()))
    return out, reasons


# ---------- synthetic format cases (invented data only) ----------

CASES = [
    ("N26 EN (the reported bug: foreign/exchange columns are 0.00)",
     'Date,Payee,Account number,Transaction type,Payment reference,Amount (EUR),Amount (Foreign Currency),Type Foreign Currency,Exchange Rate\n'
     '2026-11-27,Max Mustermann,DE00123456789012345678,Outgoing Transfer,To Max Mustermann,-250.00,0.00,,0.00\n'
     '2026-11-28,Arbeitgeber GmbH,DE00123456789012345678,Income,Gehalt November,"2,650.00",0.00,,0.00\n'
     '2026-11-29,REWE Markt,DE00123456789012345678,Presentment,,-52.18,0.00,,0.00\n',
     [("2026-11-27", "Max Mustermann", -25000),
      ("2026-11-28", "Arbeitgeber GmbH", 265000),
      ("2026-11-29", "REWE Markt", -5218)]),
    ("N26 DE",
     'Datum;Zahlungsempfänger;Kontonummer;Transaktionstyp;Verwendungszweck;Betrag (EUR);Betrag (Fremdwährung);Fremdwährung;Wechselkurs\n'
     '27.11.2026;Max Mustermann;DE00123456789012345678;Überweisung;Miete Anteil;-250,00;;;\n',
     [("2026-11-27", "Max Mustermann", -25000)]),
    ("Revolut (Fee and Balance must not win, Completed Date preferred)",
     'Type,Product,Started Date,Completed Date,Description,Amount,Fee,Currency,State,Balance\n'
     'CARD_PAYMENT,Current,2026-11-26 09:00:00,2026-11-27 10:11:12,REWE Markt,-52.18,0.00,EUR,COMPLETED,1234.56\n'
     'TRANSFER,Current,2026-11-27 12:00:00,2026-11-27 12:00:01,To Max Mustermann,-250.00,0.00,EUR,REVERTED,1484.56\n'
     'TOPUP,Current,2026-11-28 08:00:00,2026-11-28 08:00:05,Top-up by Visa,500.00,0.00,EUR,COMPLETED,1984.56\n',
     [("2026-11-27", "REWE Markt", -5218),
      ("2026-11-28", "Top-up by Visa", 50000)]),
    ("Wise",
     '"TransferWise ID","Date","Amount","Currency","Description","Payment Reference","Running Balance","Exchange From","Exchange To","Exchange Rate","Payer Name","Payee Name","Payee Account Number","Merchant","Total fees"\n'
     '"TRANSFER-1","27-11-2026","-250.00","EUR","Sent money to Max Mustermann","Miete","1234.56","","","","Ahmad Beispiel","Max Mustermann","DE00123456789012345678","","0.50"\n'
     '"TRANSFER-2","28-11-2026","2650.00","EUR","Received money from Arbeitgeber GmbH","Gehalt","3884.56","","","","Arbeitgeber GmbH","Ahmad Beispiel","","","0.00"\n',
     [("2026-11-27", "Max Mustermann", -25000),
      ("2026-11-28", "Arbeitgeber GmbH", 265000)]),
    ("Trade Republic",
     'date,type,asset_class,name,symbol,shares,price,amount,fee,tax,currency,original_amount,original_currency,fx_rate,description,transaction_id,counterparty_name,counterparty_iban,payment_reference,mcc_code\n'
     '2026-11-27,TRANSFER_OUT,,,,,,-250.00,0.00,0.00,EUR,,,,,tx-1,Max Mustermann,DE00123456789012345678,Miete,\n'
     '2026-11-28,BUY,STOCK,Beispiel ETF,EXMPL,2,50.25,-101.50,1.00,0.00,EUR,,,,Buy Beispiel ETF,tx-2,,,,\n',
     [("2026-11-27", "Max Mustermann", -25000),
      ("2026-11-28", "Beispiel ETF", -10150)]),
    ("DKB (preamble lines, Betrag (€), Umsatztyp)",
     'Kontonummer:;DE00123456789012345678\n'
     'Kontoinhaber:;Ahmad Beispiel\n'
     '\n'
     '"Buchungsdatum";"Wertstellung";"Status";"Zahlungspflichtige*r";"Zahlungsempfänger*in";"Verwendungszweck";"Umsatztyp";"IBAN";"Betrag (€)";"Gläubiger-ID";"Mandatsreferenz";"Kundenreferenz"\n'
     '"27.11.2026";"27.11.2026";"Gebucht";"Ahmad Beispiel";"Max Mustermann";"Miete Anteil";"Ausgang";"DE00123456789012345678";"-250,00";"";"";""\n'
     '"28.11.2026";"28.11.2026";"Gebucht";"Arbeitgeber GmbH";"Ahmad Beispiel";"Gehalt November";"Eingang";"DE00987654321098765432";"2.650,00";"";"";""\n',
     [("2026-11-27", "Max Mustermann", -25000),
      ("2026-11-28", "Arbeitgeber GmbH", 265000)]),
    ("ING (Saldo column before Betrag)",
     'Buchung;Valuta;Auftraggeber/Empfänger;Buchungstext;Verwendungszweck;Saldo;Währung;Betrag;Währung\n'
     '27.11.2026;27.11.2026;Max Mustermann;Überweisung;Miete Anteil;1.234,56;EUR;-250,00;EUR\n'
     '28.11.2026;28.11.2026;Arbeitgeber GmbH;Gutschrift;Gehalt November;3.884,56;EUR;2.650,00;EUR\n',
     [("2026-11-27", "Max Mustermann", -25000),
      ("2026-11-28", "Arbeitgeber GmbH", 265000)]),
    ("Sparkasse",
     'Auftragskonto;Buchungstag;Valutadatum;Buchungstext;Verwendungszweck;Begünstigter/Zahlungspflichtiger;Kontonummer/IBAN;BIC;Betrag;Währung;Info\n'
     'DE00123456789012345678;27.11.2026;27.11.2026;SEPA Überweisung;Miete Anteil;Max Mustermann;DE00123456789012345678;BEISPIELBIC;-250,00;EUR;Umsatz gebucht\n',
     [("2026-11-27", "Max Mustermann", -25000)]),
    ("Comdirect (Umsatz in EUR with S/H markers)",
     'Buchungstag;Wertstellung (Valuta);Vorgang;Buchungstext;Umsatz in EUR\n'
     '27.11.2026;27.11.2026;Überweisung;Empfänger: Max Mustermann Miete Anteil;250,00 S\n'
     '28.11.2026;28.11.2026;Gutschrift;Auftraggeber: Arbeitgeber GmbH Gehalt;2.650,00 H\n',
     [("2026-11-27", "Empfänger: Max Mustermann Miete Anteil", -25000),
      ("2026-11-28", "Auftraggeber: Arbeitgeber GmbH Gehalt", 265000)]),
    ("Generic German (existing sample format)",
     'Buchungstag;Verwendungszweck;Betrag\n'
     '01.12.2026;Miete Wohnung Berlin;-850,00\n'
     '28.12.2026;Gehalt Arbeitgeber GmbH;2.650,00\n',
     [("2026-12-01", "Miete Wohnung Berlin", -85000),
      ("2026-12-28", "Gehalt Arbeitgeber GmbH", 265000)]),
    ("Soll/Haben columns",
     'Datum;Name;Soll;Haben\n'
     '27.11.2026;Max Mustermann;250,00;\n'
     '28.11.2026;Arbeitgeber GmbH;;2.650,00\n',
     [("2026-11-27", "Max Mustermann", -25000),
      ("2026-11-28", "Arbeitgeber GmbH", 265000)]),
    ("Zero-amount rows are flagged, not imported",
     'Date,Payee,Amount (EUR)\n'
     '2026-11-27,Max Mustermann,0.00\n'
     '2026-11-28,REWE Markt,-52.18\n'
     'kein Datum,REWE Markt,-10.00\n',
     [("2026-11-28", "REWE Markt", -5218)]),
]

AMOUNT_CASES = [
    ("1.234,56", False, 123456), ("1,234.56", True, 123456),
    ("-45,99", False, -4599), ("1234.56", True, 123456),
    ("45,99 EUR", False, 4599), ("(12,00)", False, -1200),
    ("12,00 S", False, -1200), ("500,00 H", False, 50000),
    ("12,00-", False, -1200), ("1'234.56", True, 123456),
    ("1.234", False, 123400), ("1,234", True, 123400),
    ("0.00", True, 0), ("DE00123456789012345678", True, None),
    ("", False, None), ("abc", False, None),
]


def main():
    failures = 0
    for name, text, expected in CASES:
        got, reasons = parse(text)
        got_tuples = [(t["date"], t["title"], t["amount"]) for t in got]
        if got_tuples == expected:
            print(f"PASS {name}  reasons={reasons}")
        else:
            failures += 1
            print(f"FAIL {name}\n  expected {expected}\n  got      {got_tuples} reasons={reasons}")
    # zero-row case must report the reason
    _, reasons = parse(CASES[-1][1])
    if reasons.get("zero_amount") == 1 and reasons.get("no_date") == 1:
        print(f"PASS zero/no-date reasons reported  reasons={reasons}")
    else:
        failures += 1
        print(f"FAIL zero/no-date reasons  reasons={reasons}")
    for raw, comma_thousands, expected in AMOUNT_CASES:
        got = parse_amount(raw, comma_thousands)
        if got == expected:
            print(f"PASS amount {raw!r} -> {got}")
        else:
            failures += 1
            print(f"FAIL amount {raw!r}: expected {expected}, got {got}")
    print("ALL PASS" if failures == 0 else f"{failures} FAILURES")
    return 1 if failures else 0


if __name__ == "__main__":
    sys.exit(main())
