#!/usr/bin/env python3
"""Generates docs/architecture.svg for the Chocolate Factory final project."""
import sys
from xml.sax.saxutils import escape as esc

W, H = 2000, 1560
BG = "#5b3a2b"
CREAM = "#f7ede1"
BROWN = "#6d3b25"
CARAMEL = "#c98a4b"
MUTED = "#8a5a40"
PILL = "#7b4a33"
INK = "#3b2116"
GREEN = "#3f6b4a"

out = []
def add(s): out.append(s)

def text(x, y, s, size=18, color=INK, weight=400, anchor="start", mono=False, italic=False):
    fam = "DejaVu Sans Mono, monospace" if mono else "Inter, DejaVu Sans, sans-serif"
    st = ' font-style="italic"' if italic else ""
    add(f'<text x="{x}" y="{y}" font-family="{fam}" font-size="{size}" fill="{color}" '
        f'font-weight="{weight}" text-anchor="{anchor}"{st}>{esc(s)}</text>')

def rich(x, y, parts, size=17, anchor="start"):
    """parts: list of (text, mono, weight, color)"""
    spans = []
    for t, mono, weight, color in parts:
        fam = "DejaVu Sans Mono, monospace" if mono else "Inter, DejaVu Sans, sans-serif"
        sz = size - 1 if mono else size
        spans.append(f'<tspan font-family="{fam}" font-size="{sz}" font-weight="{weight}" fill="{color}">{esc(t)}</tspan>')
    add(f'<text xml:space="preserve" x="{x}" y="{y}" text-anchor="{anchor}">{"".join(spans)}</text>')

def rect(x, y, w, h, fill, rx=18, stroke=None, sw=2, dash=None):
    s = f' stroke="{stroke}" stroke-width="{sw}"' if stroke else ""
    d = f' stroke-dasharray="{dash}"' if dash else ""
    add(f'<rect x="{x}" y="{y}" width="{w}" height="{h}" rx="{rx}" fill="{fill}"{s}{d}/>')

def pill(cx, y, s, w=None, fill=PILL, color=CREAM, size=15):
    w = w or (len(s) * 9.4 + 26)
    rect(cx - w / 2, y, w, 28, fill, rx=14)
    text(cx, y + 19.5, s, size=size, color=color, anchor="middle", mono=True)

def header(cx, y, s, w):
    rect(cx - w / 2, y, w, 44, BROWN, rx=6)
    text(cx, y + 31, s, size=25, color=CREAM, weight=700, anchor="middle")

def arrow(x1, y1, x2, y2, color=CREAM, dashed=False, width=3):
    d = ' stroke-dasharray="10 7"' if dashed else ""
    add(f'<line x1="{x1}" y1="{y1}" x2="{x2}" y2="{y2}" stroke="{color}" stroke-width="{width}"{d} marker-end="url(#ah)"/>')

def path(d, color=CREAM, dashed=False, width=3):
    da = ' stroke-dasharray="10 7"' if dashed else ""
    add(f'<path d="{d}" fill="none" stroke="{color}" stroke-width="{width}"{da} marker-end="url(#ah)"/>')

def cylinder(x, y, w, h, title, lines):
    ry = 16
    add(f'<path d="M{x},{y+ry} L{x},{y+h-ry} A{w/2},{ry} 0 0 0 {x+w},{y+h-ry} L{x+w},{y+ry}" fill="{CREAM}" stroke="{BROWN}" stroke-width="2"/>')
    add(f'<ellipse cx="{x+w/2}" cy="{y+ry}" rx="{w/2}" ry="{ry}" fill="#ead8c3" stroke="{BROWN}" stroke-width="2"/>')
    text(x + w / 2, y + ry + 44, title, size=23, color=INK, weight=700, anchor="middle", mono=True)
    yy = y + ry + 76
    for ln in lines:
        rich(x + 22, yy, ln, size=16)
        yy += 25

# ---------------------------------------------------------------- canvas
add(f'<svg xmlns="http://www.w3.org/2000/svg" viewBox="0 0 {W} {H}" width="{W}" height="{H}">')
add('<defs><marker id="ah" viewBox="0 0 10 10" refX="8" refY="5" markerWidth="7" markerHeight="7" orient="auto-start-reverse">'
    f'<path d="M0,0 L10,5 L0,10 z" fill="{CREAM}"/></marker>'
    '<marker id="ahd" viewBox="0 0 10 10" refX="8" refY="5" markerWidth="7" markerHeight="7" orient="auto-start-reverse">'
    f'<path d="M0,0 L10,5 L0,10 z" fill="{BROWN}"/></marker></defs>')
rect(0, 0, W, H, BG, rx=0)

text(1000, 70, "CHOCOLATE FACTORY", size=58, color="#e9cfae", weight=800, anchor="middle")
text(1000, 108, "data-intensive architecture · Spring Boot 3.5 · Apache Kafka · PostgreSQL 16",
     size=21, color="#e9cfae", anchor="middle")

# ---------------------------------------------------------------- Kafka band
KX, KY, KW, KH = 250, 140, 1720, 250
rect(KX, KY, KW, KH, CREAM, rx=26)
header(KX + KW / 2, KY + 16, "Apache Kafka — message broker", 470)
text(KX + KW / 2, KY + 88, "every topic: 3 partitions · key = orderId (per-order ordering) · value = JSON string · "
     "headers: eventId, eventType, schemaVersion", size=17, color=MUTED, anchor="middle")
topics = ["order.placed", "ingredients.reserved", "ingredients.shortage", "production.completed", "production.failed"]
step = KW / 5
for i, t in enumerate(topics):
    cx = KX + step * i + step / 2
    pill(cx, KY + 112, t, w=290, fill=BROWN, size=16)
    for p in range(3):
        rect(cx - 66 + p * 46, KY + 150, 40, 22, "#ead8c3", rx=4, stroke=MUTED, sw=1)
        text(cx - 46 + p * 46, KY + 166, f"P{p}", size=13, color=INK, anchor="middle", mono=True)
    pill(cx, KY + 184, t + ".DLT", w=290, fill="#b9a08a", color=INK, size=14)
text(KX + KW / 2, KY + 238, "consumer error → 10 retries × 200 ms (FixedBackOff) → dead-letter topic .DLT · bad JSON goes to DLT at once (not retryable)",
     size=16, color=MUTED, anchor="middle", italic=True)

# ---------------------------------------------------------------- services
SY, SH, SWID = 480, 390, 410
cols = [250, 687, 1124, 1561]

services = [
    ("Order Service", ":8081", [
        [("REST ", False, 700, INK), ("POST /api/orders", True, 400, INK), (" (+priority)", False, 400, INK)],
        [("POST /api/orders/burst", True, 400, INK), (" — race demo", False, 400, INK)],
        [("1 TX: ", False, 700, INK), ("candy_orders + outbox_events", True, 400, INK)],
        [("returns ", False, 400, INK), ("X-Commit-LSN", True, 400, INK), (" header", False, 400, INK)],
        [("reports → ", False, 400, INK), ("replica", False, 700, GREEN), (" (fallback: primary)", False, 400, INK)],
        [("listener: status state machine", False, 400, INK)],
        [("publishes ", False, 700, INK), ("order.placed v2", True, 400, INK)],
        [("consumes ", False, 700, INK), ("reserved · shortage ·", True, 400, INK)],
        [("completed · failed", True, 400, INK)],
    ]),
    ("Warehouse Service", ":8082", [
        [("reserve ingredients by recipe", False, 400, INK)],
        [("locking: ", False, 700, INK), ("PESSIMISTIC", True, 400, INK), (" (FOR UPDATE", False, 400, INK)],
        [("ORDER BY id) · OPTIMISTIC (version)", False, 400, INK)],
        [("· SERIALIZABLE · NAIVE (demo)", False, 400, INK)],
        [("1 TX: ", False, 700, INK), ("stock + movements + outbox", True, 400, INK)],
        [("reads OrderPlaced as v1 (ignores", False, 400, INK)],
        [("unknown fields) — forward compat", False, 400, INK)],
        [("publishes ", False, 700, INK), ("reserved · shortage", True, 400, INK)],
        [("consumes ", False, 700, INK), ("placed · completed · failed", True, 400, INK)],
    ]),
    ("Production Service", ":8083", [
        [("cooks candy batches", False, 400, INK)],
        [("atomic: ", False, 700, INK), ("UPDATE … SET remaining =", True, 400, INK)],
        [("remaining - :qty WHERE", True, 400, INK)],
        [("remaining >= :qty", True, 400, INK)],
        [("1 TX: ", False, 700, INK), ("production_lines + outbox", True, 400, INK)],
        [("listener concurrency 3 = 3 partitions", False, 400, INK)],
        [("idempotent via processed_events", False, 400, INK)],
        [("publishes ", False, 700, INK), ("completed · failed", True, 400, INK)],
        [("consumes ", False, 700, INK), ("ingredients.reserved", True, 400, INK)],
    ]),
    ("Notification Service", ":8084", [
        [("consumer only — customer messages", False, 400, INK)],
        [("@Transactional NotificationService:", True, 400, INK)],
        [("notification + processed_events", False, 400, INK)],
        [("in one transaction", False, 400, INK)],
        [("reads OrderPlaced v1 and v2", False, 400, INK)],
        [("(no priority → NORMAL)", False, 400, INK)],
        [("— backward compatibility", False, 400, INK)],
        [("consumes ", False, 700, INK), ("all 5 topics", True, 400, INK)],
        [("", False, 400, INK)],
    ]),
]
for (name, port, lines), x in zip(services, cols):
    rect(x, SY, SWID, SH, CREAM, rx=26)
    header(x + SWID / 2, SY + 18, name, 330)
    text(x + SWID / 2, SY + 88, port, size=17, color=MUTED, anchor="middle", mono=True)
    yy = SY + 122
    for ln in lines:
        rich(x + 24, yy, ln, size=17)
        yy += 29
    # publish/consume arrows between Kafka and service
    cx = x + SWID / 2
    if name != "Notification Service":
        arrow(cx - 60, SY - 4, cx - 60, KY + KH + 6)
        text(cx - 72, SY - 34, "publish", size=15, color=CREAM, anchor="end", weight=700)
    arrow(cx + 60, KY + KH + 6, cx + 60, SY - 4, dashed=True)
    text(cx + 72, SY - 34, "consume", size=15, color=CREAM, weight=700)

# outbox publisher note (between services and DB)
# ---------------------------------------------------------------- client
rect(30, 560, 190, 120, CREAM, rx=18)
text(125, 600, "Client", size=24, color=INK, weight=700, anchor="middle")
text(125, 628, "Postman /", size=16, color=MUTED, anchor="middle")
text(125, 650, "HTTP JSON", size=16, color=MUTED, anchor="middle")
arrow(222, 620, cols[0] - 4, 620)

# ---------------------------------------------------------------- PostgreSQL primary
PX, PY, PW, PH = 250, 955, 1720, 360
rect(PX, PY, PW, PH, "#4a2e22", rx=26, stroke="#e9cfae", sw=2, dash="8 6")
text(PX + 24, PY + PH - 18, "PostgreSQL primary :5432 — database per service · schema by Flyway (V1…V6) · "
     "Hibernate ddl-auto: none", size=19, color="#e9cfae", weight=700)
db = [
    ("orders_db", [
        [("candy_orders", True, 700, INK)],
        [("  idx (customer_name), priority", False, 400, INK)],
        [("outbox_events", True, 700, INK)],
        [("  partial idx WHERE not published", False, 400, INK)],
        [("processed_events", True, 700, INK), (" (eventId PK)", False, 400, INK)],
    ]),
    ("warehouse_db", [
        [("ingredients", True, 700, INK), (" · recipe_items · reservations", False, 400, INK)],
        [("stock_movements", True, 700, INK)],
        [("  RANGE by month + default", False, 400, INK)],
        [("candy_catalog", True, 700, INK), (" JSONB + GIN", False, 400, INK)],
        [("outbox_events · processed_events", False, 400, INK)],
    ]),
    ("production_db", [
        [("production_lines", True, 700, INK)],
        [("  remaining_capacity", False, 400, INK)],
        [("batches", True, 700, INK)],
        [("outbox_events", True, 700, INK)],
        [("processed_events", True, 700, INK)],
    ]),
    ("notification_db", [
        [("notifications", True, 700, INK)],
        [("  HASH(order_id) × 4 partitions", False, 400, INK)],
        [("processed_events", True, 700, INK)],
        [("", False, 400, INK)],
        [("", False, 400, INK)],
    ]),
]
for (name, lines), x in zip(db, cols):
    cylinder(x + 15, PY + 22, SWID - 30, 280, name, lines)
    arrow(x + SWID / 2, SY + SH + 4, x + SWID / 2, PY + 18)
    text(x + SWID / 2 + 12, SY + SH + 50, "JPA / JDBC", size=14, color=CREAM, weight=700)

# OutboxPublisher label on producing services
for x in cols[:3]:
    pass

# ---------------------------------------------------------------- replica
RX, RY, RW, RH = 250, 1375, 980, 160
rect(RX, RY, RW, RH, "#e3efe3", rx=24, stroke=GREEN, sw=3)
text(RX + 24, RY + 38, "PostgreSQL hot standby :5433 (read-only replica)", size=22, color=GREEN, weight=700)
rich(RX + 24, RY + 72, [("streaming replication of WAL · slot ", False, 400, INK), ("replica_slot", True, 400, INK),
                        (" · async", False, 400, INK)], size=17)
rich(RX + 24, RY + 100, [("read-your-writes: replica only if ", False, 400, INK), ("replay_lsn >= minLsn", True, 400, INK), (", else primary", False, 400, INK)], size=17)
rich(RX + 24, RY + 128, [("demo: ", False, 700, INK), ("pause / resume replay", False, 400, INK),
                         (" · failover: ", False, 700, INK), ("promote-replica.sh", True, 400, INK)], size=17)
# WAL arrow from primary to replica
arrow(740, PY + PH + 2, 740, RY - 4)
text(752, PY + PH + 40, "WAL stream", size=15, color=CREAM, weight=700)
# reports read path: Order service -> left gutter -> replica
path(f"M{cols[0]},{SY + 300} L232,{SY + 300} L232,{RY + 80} L{RX - 4},{RY + 80}", color="#9fd3a8", dashed=True)
text(120, SY + 290, "GET /api/reports", size=15, color="#9fd3a8", weight=700, anchor="middle")
text(120, SY + 310, "(read replica)", size=15, color="#9fd3a8", anchor="middle")

# ---------------------------------------------------------------- legend
LX = 1260
rect(LX, RY, 710, RH, CREAM, rx=24)
text(LX + 24, RY + 36, "How one order flows", size=20, color=INK, weight=700)
rich(LX + 24, RY + 66, [("Order → ", False, 400, INK), ("order.placed", True, 400, INK), (" → Warehouse → ", False, 400, INK),
                        ("ingredients.reserved", True, 400, INK)], size=16)
rich(LX + 24, RY + 91, [("→ Production → ", False, 400, INK), ("production.completed", True, 400, INK),
                        (" → Order (DONE)", False, 400, INK)], size=16)
rich(LX + 24, RY + 120, [("Every producer: business row + outbox row in ONE TX;", False, 400, INK)], size=16)
rich(LX + 24, RY + 144, [("OutboxPublisher", True, 700, INK), (" (@Scheduled, SKIP LOCKED) sends to Kafka", False, 400, INK)], size=16)

add('</svg>')
open(sys.argv[1], "w").write("\n".join(out))
